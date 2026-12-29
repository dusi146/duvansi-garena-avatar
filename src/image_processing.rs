//! Turns any photo Android hands to us into a square, upload-ready avatar.

use crate::error::{AvatarError, CoreResult};
use image::codecs::jpeg::JpegEncoder;
use image::imageops::FilterType;
use image::{DynamicImage, ImageDecoder, ImageError, ImageFormat, ImageReader};
use std::io::Cursor;

pub const TARGET_SIZE: u32 = 512;
pub const TARGET_SIZE_USIZE: usize = TARGET_SIZE as usize;
pub const MAX_INPUT_BYTES: usize = 32 * 1024 * 1024;
const MAX_INPUT_PIXELS: u64 = 48_000_000;
const JPEG_QUALITY: u8 = 96;
const DOWNSCALE_SHARPEN_SIGMA: f32 = 0.50;
const DOWNSCALE_SHARPEN_THRESHOLD: i32 = 3;

/// Normalized crop region in `[0.0, 1.0]` relative to the EXIF- and
/// rotation-corrected source image.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct CropSpec {
    pub x: f32,
    pub y: f32,
    pub w: f32,
    pub h: f32,
    pub rotation_degrees: i32,
    pub force_png: bool,
}

impl Default for CropSpec {
    fn default() -> Self {
        Self {
            x: 0.0,
            y: 0.0,
            w: 1.0,
            h: 1.0,
            rotation_degrees: 0,
            force_png: false,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum PreparedFormat {
    Jpeg,
    Png,
}

impl PreparedFormat {
    pub fn mime(self) -> &'static str {
        match self {
            Self::Jpeg => "image/jpeg",
            Self::Png => "image/png",
        }
    }
}

#[derive(Debug, Clone)]
pub struct PreparedImage {
    pub bytes: Vec<u8>,
    pub format: PreparedFormat,
}

/// Decodes, auto-rotates, center-crops to a square, resizes to 512x512 using
/// Lanczos3 + gentle edge-aware sharpening, and re-encodes in a format accepted
/// by Garena.
pub fn prepare_avatar(input: &[u8]) -> CoreResult<PreparedImage> {
    prepare_avatar_inner(input, None)
}

/// Decodes the original full-resolution image once, applies EXIF orientation
/// plus an extra clockwise rotation (`0`, `90`, `180`, `270`), crops the exact
/// normalized rectangle chosen by the user, resizes with Lanczos3 + gentle
/// edge-aware unsharp masking, and encodes as lossless PNG (by default) for
/// maximum sharpness.
pub fn prepare_avatar_cropped(input: &[u8], crop: CropSpec) -> CoreResult<PreparedImage> {
    prepare_avatar_inner(input, Some(crop))
}

fn prepare_avatar_inner(input: &[u8], crop_spec: Option<CropSpec>) -> CoreResult<PreparedImage> {
    if input.is_empty() {
        return Err(AvatarError::UnsupportedFormat);
    }
    if input.len() > MAX_INPUT_BYTES {
        return Err(AvatarError::ImageTooLarge);
    }

    let reader = reader_for(input)?;
    let source_format = reader.format().ok_or(AvatarError::UnsupportedFormat)?;
    if !is_supported_format(source_format) {
        return Err(AvatarError::UnsupportedFormat);
    }
    let (source_width, source_height) = reader.into_dimensions().map_err(map_decode_error)?;
    let pixels = u64::from(source_width) * u64::from(source_height);
    if source_width == 0 || source_height == 0 || pixels > MAX_INPUT_PIXELS {
        return Err(if pixels > MAX_INPUT_PIXELS {
            AvatarError::ImageTooLarge
        } else {
            AvatarError::InvalidImage
        });
    }

    // Decode a second time so we can ask the decoder for its EXIF orientation.
    let reader = reader_for(input)?;
    let mut decoder = reader.into_decoder().map_err(map_decode_error)?;
    let orientation = decoder
        .orientation()
        .unwrap_or(image::metadata::Orientation::NoTransforms);
    let mut image = DynamicImage::from_decoder(decoder).map_err(map_decode_error)?;
    image.apply_orientation(orientation);

    if let Some(spec) = crop_spec {
        let turns = ((spec.rotation_degrees % 360) + 360) % 360;
        image = match turns {
            90 => image.rotate90(),
            180 => image.rotate180(),
            270 => image.rotate270(),
            _ => image,
        };
    }

    let width = image.width();
    let height = image.height();
    if width == 0 || height == 0 {
        return Err(AvatarError::InvalidImage);
    }

    let (left, top, crop_w, crop_h) = match crop_spec {
        Some(spec) if spec.w.is_finite() && spec.h.is_finite() && spec.w > 0.0 && spec.h > 0.0 => {
            let cw = ((spec.w.clamp(0.01, 1.0) * width as f32).round() as u32)
                .max(1)
                .min(width);
            let ch = ((spec.h.clamp(0.01, 1.0) * height as f32).round() as u32)
                .max(1)
                .min(height);
            let max_left = width.saturating_sub(cw);
            let max_top = height.saturating_sub(ch);
            let lx = if spec.x.is_finite() {
                ((spec.x.clamp(0.0, 1.0) * width as f32).round() as u32).min(max_left)
            } else {
                max_left / 2
            };
            let ty = if spec.y.is_finite() {
                ((spec.y.clamp(0.0, 1.0) * height as f32).round() as u32).min(max_top)
            } else {
                max_top / 2
            };
            (lx, ty, cw, ch)
        }
        _ => {
            let side = width.min(height);
            ((width - side) / 2, (height - side) / 2, side, side)
        }
    };

    let cropped = image.crop_imm(left, top, crop_w, crop_h);
    let was_downscaled = crop_w > TARGET_SIZE || crop_h > TARGET_SIZE;
    let mut resized = cropped.resize_exact(TARGET_SIZE, TARGET_SIZE, FilterType::Lanczos3);

    // Subtle edge-aware unsharp mask recovers fine detail lost when downscaling
    // without introducing noise or visible halos on flat regions.
    if was_downscaled {
        resized = resized.unsharpen(DOWNSCALE_SHARPEN_SIGMA, DOWNSCALE_SHARPEN_THRESHOLD);
    }

    let force_png = crop_spec.is_some_and(|spec| spec.force_png);
    let keep_alpha = image.color().has_alpha() && source_format != ImageFormat::Jpeg;
    let use_png = force_png || source_format == ImageFormat::Png || keep_alpha;
    if use_png {
        let mut output = Cursor::new(Vec::new());
        resized
            .write_to(&mut output, ImageFormat::Png)
            .map_err(map_encode_error)?;
        let bytes = output.into_inner();
        if bytes.len() > MAX_INPUT_BYTES {
            return Err(AvatarError::ImageTooLarge);
        }
        Ok(PreparedImage {
            bytes,
            format: PreparedFormat::Png,
        })
    } else {
        let mut bytes = Vec::new();
        let mut encoder = JpegEncoder::new_with_quality(&mut bytes, JPEG_QUALITY);
        encoder.encode_image(&resized).map_err(map_encode_error)?;
        if bytes.len() > MAX_INPUT_BYTES {
            return Err(AvatarError::ImageTooLarge);
        }
        Ok(PreparedImage {
            bytes,
            format: PreparedFormat::Jpeg,
        })
    }
}

fn reader_for(input: &[u8]) -> CoreResult<ImageReader<Cursor<&[u8]>>> {
    ImageReader::new(Cursor::new(input))
        .with_guessed_format()
        .map_err(|_| AvatarError::InvalidImage)
}

fn is_supported_format(format: ImageFormat) -> bool {
    matches!(
        format,
        ImageFormat::Jpeg
            | ImageFormat::Png
            | ImageFormat::WebP
            | ImageFormat::Gif
            | ImageFormat::Bmp
    )
}

fn map_decode_error(error: ImageError) -> AvatarError {
    match error {
        ImageError::Unsupported(_) => AvatarError::UnsupportedFormat,
        ImageError::Limits(_) => AvatarError::ImageTooLarge,
        ImageError::IoError(_) | ImageError::Decoding(_) | ImageError::Parameter(_) => {
            AvatarError::InvalidImage
        }
        ImageError::Encoding(_) => AvatarError::InvalidImage,
    }
}

fn map_encode_error(error: ImageError) -> AvatarError {
    AvatarError::Internal(format!("could not encode avatar: {error}"))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn assert_square(image: &PreparedImage) {
        let decoded = image::load_from_memory(&image.bytes).expect("decode output");
        assert_eq!(
            (decoded.width(), decoded.height()),
            (TARGET_SIZE, TARGET_SIZE)
        );
    }

    #[test]
    fn square_png_stays_png() {
        let prepared = prepare_avatar(include_bytes!("../tests/fixtures/avatar_512.png")).unwrap();
        assert_eq!(prepared.format, PreparedFormat::Png);
        assert_square(&prepared);
    }

    #[test]
    fn landscape_jpeg_is_center_cropped_and_becomes_square() {
        let prepared =
            prepare_avatar(include_bytes!("../tests/fixtures/photo_800x600.jpg")).unwrap();
        assert_eq!(prepared.format, PreparedFormat::Jpeg);
        assert_square(&prepared);
    }

    #[test]
    fn png_with_alpha_keeps_png_and_alpha() {
        let prepared = prepare_avatar(include_bytes!("../tests/fixtures/alpha_512.png")).unwrap();
        assert_eq!(prepared.format, PreparedFormat::Png);
        let decoded = image::load_from_memory(&prepared.bytes).unwrap();
        assert!(decoded.color().has_alpha());
    }

    #[test]
    fn rejects_non_image_input() {
        assert_eq!(
            prepare_avatar(b"this is definitely not an image").unwrap_err(),
            AvatarError::UnsupportedFormat
        );
    }

    #[test]
    fn custom_crop_rotates_and_outputs_lossless_png() {
        let prepared = prepare_avatar_cropped(
            include_bytes!("../tests/fixtures/photo_800x600.jpg"),
            CropSpec {
                x: 0.1,
                y: 0.05,
                w: 0.5,
                h: 0.6,
                rotation_degrees: 90,
                force_png: true,
            },
        )
        .unwrap();
        assert_eq!(prepared.format, PreparedFormat::Png);
        assert_square(&prepared);
    }
}
