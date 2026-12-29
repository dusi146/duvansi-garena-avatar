//! change AVT liqi — standalone REST API & embedded Web UI.
//!
//! Powered directly by `garena-avatar-core`, guaranteeing 100% identical
//! Garena protocol handling, domain allowlist, session/captcha behavior, and
//! Lanczos3 + unsharp lossless PNG image processing as the Android APK.
//!
//! Credentials are never logged or persisted by the server.

use axum::body::Body;
use axum::extract::{DefaultBodyLimit, Multipart, Path, Request};
use axum::http::{header, HeaderValue, Method, StatusCode};
use axum::middleware::{self, Next};
use axum::response::{Html, IntoResponse, Response};
use axum::routing::{delete, get, post};
use axum::{Json, Router};
use garena_avatar_core::image_processing::{
    self, CropSpec, MAX_INPUT_BYTES, TARGET_SIZE,
};
use garena_avatar_core::{
    cancel, change_avatar, change_avatar_session, continue_captcha, login, logout, ChangeResponse,
    CORE_VERSION,
};
use image::imageops::{self, FilterType};
use image::{DynamicImage, ImageDecoder, ImageFormat, ImageReader, RgbaImage};
use serde::{Deserialize, Serialize};
use std::io::Cursor;
use std::net::SocketAddr;
use std::sync::Arc;
use tokio::net::TcpListener;

const APP_NAME: &str = "change AVT liqi API";
const API_VERSION: &str = env!("CARGO_PKG_VERSION");
const MAX_UPLOAD_BODY_BYTES: usize = MAX_INPUT_BYTES + 2 * 1024 * 1024;
const ALLOWED_HOSTS: &[&str] = &[
    "mconnect.gxx.garenanow.com",
    "f.gxx.garenanow.com",
    "captcha.garena.com",
];

const INDEX_HTML: &str = include_str!("../static/index.html");
const OPENAPI_JSON: &str = include_str!("openapi.json");
const DONATE_QR_PNG: &[u8] =
    include_bytes!("../../android/app/src/main/res/drawable-nodpi/donate_vietqr.png");
const APP_LOGO_JPG: &[u8] =
    include_bytes!("../../android/app/src/main/res/drawable-nodpi/app_avatar.jpg");

#[derive(Clone)]
struct AppState {
    cors_origin: HeaderValue,
}

#[derive(Debug, Serialize)]
struct HealthResponse {
    ok: bool,
    name: &'static str,
    version: &'static str,
    core_version: &'static str,
    target_size: u32,
    max_image_bytes: usize,
    allowed_hosts: &'static [&'static str],
}

#[derive(Debug, Serialize)]
struct SimpleOkResponse {
    ok: bool,
    code: &'static str,
}

#[derive(Debug, Deserialize)]
struct LoginRequest {
    account: String,
    password: String,
}

#[derive(Debug, Deserialize)]
struct CaptchaRequest {
    handle: u64,
    answer: String,
}

#[derive(Debug, Deserialize)]
struct LogoutRequest {
    handle: u64,
}

#[derive(Debug, Default)]
struct ImageOptions {
    crop_x: Option<f32>,
    crop_y: Option<f32>,
    crop_w: Option<f32>,
    crop_h: Option<f32>,
    rotation: i32,
    fit_mode: bool,
    fit_center_x: f32,
    fit_center_y: f32,
    fit_width: f32,
    fit_height: f32,
    force_png: bool,
}

impl ImageOptions {
    fn new() -> Self {
        Self {
            fit_center_x: 0.5,
            fit_center_y: 0.5,
            fit_width: 1.0,
            fit_height: 1.0,
            force_png: true,
            ..Self::default()
        }
    }

    fn has_crop(&self) -> bool {
        self.crop_x.is_some()
            || self.crop_y.is_some()
            || self.crop_w.is_some()
            || self.crop_h.is_some()
            || self.rotation != 0
            || self.fit_mode
    }
}

#[tokio::main]
async fn main() {
    let host = std::env::var("HOST").unwrap_or_else(|_| "0.0.0.0".to_string());
    let port: u16 = std::env::var("PORT")
        .ok()
        .and_then(|v| v.parse().ok())
        .unwrap_or(8080);
    let cors_raw = std::env::var("CORS_ORIGIN").unwrap_or_else(|_| "*".to_string());
    let cors_origin =
        HeaderValue::from_str(&cors_raw).unwrap_or_else(|_| HeaderValue::from_static("*"));

    let state = Arc::new(AppState { cors_origin });

    let app = Router::new()
        .route("/", get(serve_index))
        .route("/api/v1/health", get(health))
        .route("/api/v1/openapi.json", get(serve_openapi))
        .route("/api/v1/donate-qr", get(serve_donate_qr))
        .route("/api/v1/logo", get(serve_logo))
        .route("/api/v1/login", post(api_login))
        .route("/api/v1/captcha", post(api_captcha))
        .route("/api/v1/captcha/{handle}", delete(api_cancel_captcha))
        .route("/api/v1/logout", post(api_logout))
        .route("/api/v1/avatar/session", post(api_avatar_session))
        .route("/api/v1/avatar", post(api_avatar_oneshot))
        .route("/api/v1/image/prepare", post(api_image_prepare))
        .layer(DefaultBodyLimit::max(MAX_UPLOAD_BODY_BYTES))
        .layer(middleware::from_fn_with_state(state.clone(), cors_middleware));

    let addr: SocketAddr = format!("{host}:{port}")
        .parse()
        .expect("invalid HOST:PORT bind address");
    let listener = TcpListener::bind(addr)
        .await
        .unwrap_or_else(|err| panic!("failed to bind {addr}: {err}"));

    println!("{APP_NAME} v{API_VERSION} (core {CORE_VERSION}) listening on http://{addr}");
    println!("Web UI:  http://localhost:{port}/");
    println!("OpenAPI: http://localhost:{port}/api/v1/openapi.json");
    println!("Allowed outbound hosts: {}", ALLOWED_HOSTS.join(", "));

    axum::serve(listener, app)
        .with_graceful_shutdown(shutdown_signal())
        .await
        .expect("server error");
}

async fn shutdown_signal() {
    let _ = tokio::signal::ctrl_c().await;
    println!("Shutting down...");
}

async fn cors_middleware(
    axum::extract::State(state): axum::extract::State<Arc<AppState>>,
    req: Request,
    next: Next,
) -> Response {
    if req.method() == Method::OPTIONS {
        let mut resp = Response::new(Body::empty());
        *resp.status_mut() = StatusCode::NO_CONTENT;
        attach_cors_headers(resp.headers_mut(), &state.cors_origin);
        return resp;
    }
    let mut resp = next.run(req).await;
    attach_cors_headers(resp.headers_mut(), &state.cors_origin);
    resp
}

fn attach_cors_headers(headers: &mut axum::http::HeaderMap, origin: &HeaderValue) {
    headers.insert(header::ACCESS_CONTROL_ALLOW_ORIGIN, origin.clone());
    headers.insert(
        header::ACCESS_CONTROL_ALLOW_METHODS,
        HeaderValue::from_static("GET, POST, DELETE, OPTIONS"),
    );
    headers.insert(
        header::ACCESS_CONTROL_ALLOW_HEADERS,
        HeaderValue::from_static("Content-Type, Accept"),
    );
}

async fn serve_index() -> Html<&'static str> {
    Html(INDEX_HTML)
}

async fn serve_openapi() -> Response {
    (
        StatusCode::OK,
        [(header::CONTENT_TYPE, "application/json; charset=utf-8")],
        OPENAPI_JSON,
    )
        .into_response()
}

async fn serve_donate_qr() -> Response {
    (
        StatusCode::OK,
        [
            (header::CONTENT_TYPE, "image/png"),
            (header::CACHE_CONTROL, "public, max-age=86400"),
        ],
        DONATE_QR_PNG,
    )
        .into_response()
}

async fn serve_logo() -> Response {
    (
        StatusCode::OK,
        [
            (header::CONTENT_TYPE, "image/jpeg"),
            (header::CACHE_CONTROL, "public, max-age=86400"),
        ],
        APP_LOGO_JPG,
    )
        .into_response()
}

async fn health() -> Json<HealthResponse> {
    Json(HealthResponse {
        ok: true,
        name: APP_NAME,
        version: API_VERSION,
        core_version: CORE_VERSION,
        target_size: TARGET_SIZE,
        max_image_bytes: MAX_INPUT_BYTES,
        allowed_hosts: ALLOWED_HOSTS,
    })
}

async fn api_login(Json(req): Json<LoginRequest>) -> Json<ChangeResponse> {
    let result = tokio::task::spawn_blocking(move || login(&req.account, &req.password))
        .await
        .unwrap_or_else(|_| internal_error_response());
    Json(result)
}

async fn api_captcha(Json(req): Json<CaptchaRequest>) -> Json<ChangeResponse> {
    let result = tokio::task::spawn_blocking(move || continue_captcha(req.handle, &req.answer))
        .await
        .unwrap_or_else(|_| internal_error_response());
    Json(result)
}

async fn api_cancel_captcha(Path(handle): Path<u64>) -> Json<SimpleOkResponse> {
    let _ = tokio::task::spawn_blocking(move || cancel(handle)).await;
    Json(SimpleOkResponse {
        ok: true,
        code: "cancelled",
    })
}

async fn api_logout(Json(req): Json<LogoutRequest>) -> Json<SimpleOkResponse> {
    let _ = tokio::task::spawn_blocking(move || logout(req.handle)).await;
    Json(SimpleOkResponse {
        ok: true,
        code: "logged_out",
    })
}

async fn api_avatar_session(multipart: Multipart) -> Response {
    let parsed = match parse_avatar_multipart(multipart).await {
        Ok(value) => value,
        Err(code) => return error_json(StatusCode::BAD_REQUEST, code),
    };
    let Some(handle) = parsed.handle.filter(|h| *h > 0) else {
        return error_json(StatusCode::BAD_REQUEST, "invalid_state");
    };
    let Some(raw_image) = parsed.image.filter(|b| !b.is_empty()) else {
        return error_json(StatusCode::BAD_REQUEST, "invalid_argument");
    };
    let model = parsed.model.unwrap_or_else(|| "API".to_string());
    let opts = parsed.options;

    let result = tokio::task::spawn_blocking(move || {
        let prepared = match prepare_image_bytes(&raw_image, &opts) {
            Ok(bytes) => bytes,
            Err(code) => return ChangeResponse::from_code(code),
        };
        change_avatar_session(handle, &prepared, &model)
    })
    .await
    .unwrap_or_else(|_| internal_error_response());

    Json(result).into_response()
}

async fn api_avatar_oneshot(multipart: Multipart) -> Response {
    let parsed = match parse_avatar_multipart(multipart).await {
        Ok(value) => value,
        Err(code) => return error_json(StatusCode::BAD_REQUEST, code),
    };
    let Some(account) = parsed.account.filter(|s| !s.trim().is_empty()) else {
        return error_json(StatusCode::BAD_REQUEST, "invalid_argument");
    };
    let Some(password) = parsed.password.filter(|s| !s.is_empty()) else {
        return error_json(StatusCode::BAD_REQUEST, "invalid_argument");
    };
    let Some(raw_image) = parsed.image.filter(|b| !b.is_empty()) else {
        return error_json(StatusCode::BAD_REQUEST, "invalid_argument");
    };
    let model = parsed.model.unwrap_or_else(|| "API".to_string());
    let opts = parsed.options;

    let result = tokio::task::spawn_blocking(move || {
        let prepared = match prepare_image_bytes(&raw_image, &opts) {
            Ok(bytes) => bytes,
            Err(code) => return ChangeResponse::from_code(code),
        };
        change_avatar(&account, &password, &prepared, &model)
    })
    .await
    .unwrap_or_else(|_| internal_error_response());

    Json(result).into_response()
}

async fn api_image_prepare(multipart: Multipart) -> Response {
    let parsed = match parse_avatar_multipart(multipart).await {
        Ok(value) => value,
        Err(code) => return error_json(StatusCode::BAD_REQUEST, code),
    };
    let Some(raw_image) = parsed.image.filter(|b| !b.is_empty()) else {
        return error_json(StatusCode::BAD_REQUEST, "invalid_argument");
    };
    let opts = parsed.options;

    let prepared = tokio::task::spawn_blocking(move || prepare_image_bytes(&raw_image, &opts))
        .await
        .unwrap_or(Err("internal_error"));

    match prepared {
        Ok(bytes) => (
            StatusCode::OK,
            [(header::CONTENT_TYPE, "image/png")],
            bytes,
        )
            .into_response(),
        Err(code) => error_json(StatusCode::BAD_REQUEST, code),
    }
}

trait ResponseExt {
    fn from_code(code: &str) -> ChangeResponse;
}

impl ResponseExt for ChangeResponse {
    fn from_code(code: &str) -> ChangeResponse {
        ChangeResponse {
            ok: false,
            code: code.to_string(),
            handle: None,
            captcha_image: None,
        }
    }
}

fn internal_error_response() -> ChangeResponse {
    ChangeResponse::from_code("internal_error")
}

fn error_json(status: StatusCode, code: &str) -> Response {
    (
        status,
        Json(ChangeResponse {
            ok: false,
            code: code.to_string(),
            handle: None,
            captcha_image: None,
        }),
    )
        .into_response()
}

struct ParsedAvatarForm {
    account: Option<String>,
    password: Option<String>,
    handle: Option<u64>,
    model: Option<String>,
    image: Option<Vec<u8>>,
    options: ImageOptions,
}

async fn parse_avatar_multipart(mut multipart: Multipart) -> Result<ParsedAvatarForm, &'static str> {
    let mut form = ParsedAvatarForm {
        account: None,
        password: None,
        handle: None,
        model: None,
        image: None,
        options: ImageOptions::new(),
    };

    while let Some(field) = multipart.next_field().await.map_err(|_| "invalid_argument")? {
        let name = field.name().unwrap_or("").to_string();
        if name == "image" {
            let bytes = field.bytes().await.map_err(|_| "image_unreadable")?;
            if bytes.len() > MAX_INPUT_BYTES {
                return Err("image_too_large");
            }
            form.image = Some(bytes.to_vec());
            continue;
        }
        let text = field.text().await.map_err(|_| "invalid_argument")?;
        let trimmed = text.trim();
        match name.as_str() {
            "account" => form.account = Some(trimmed.to_string()),
            "password" => form.password = Some(text),
            "handle" => form.handle = trimmed.parse::<u64>().ok(),
            "model" => {
                if !trimmed.is_empty() {
                    form.model = Some(trimmed.to_string());
                }
            }
            "crop_x" => form.options.crop_x = trimmed.parse::<f32>().ok(),
            "crop_y" => form.options.crop_y = trimmed.parse::<f32>().ok(),
            "crop_w" => form.options.crop_w = trimmed.parse::<f32>().ok(),
            "crop_h" => form.options.crop_h = trimmed.parse::<f32>().ok(),
            "rotation" => form.options.rotation = trimmed.parse::<i32>().unwrap_or(0),
            "fit_mode" => {
                form.options.fit_mode = matches!(trimmed, "1" | "true" | "yes");
            }
            "fit_center_x" => {
                if let Ok(v) = trimmed.parse::<f32>() {
                    if v.is_finite() {
                        form.options.fit_center_x = v;
                    }
                }
            }
            "fit_center_y" => {
                if let Ok(v) = trimmed.parse::<f32>() {
                    if v.is_finite() {
                        form.options.fit_center_y = v;
                    }
                }
            }
            "fit_width" => {
                if let Ok(v) = trimmed.parse::<f32>() {
                    if v.is_finite() && v > 0.01 {
                        form.options.fit_width = v;
                    }
                }
            }
            "fit_height" => {
                if let Ok(v) = trimmed.parse::<f32>() {
                    if v.is_finite() && v > 0.01 {
                        form.options.fit_height = v;
                    }
                }
            }
            "force_png" => {
                form.options.force_png = !matches!(trimmed, "0" | "false" | "no");
            }
            _ => {}
        }
    }

    Ok(form)
}

/// Runs the exact same sharp image pipeline as the Android APK:
/// - FILL mode: single-pass crop straight from the original full-res bytes,
///   Lanczos3 resample to 512x512, subtle edge-aware unsharp(0.50, 3), lossless PNG.
/// - FIT mode: 2x supersampled 1024x1024 canvas with soft Gaussian-blurred
///   center backdrop + sharp framed full photo, then Lanczos3 downscale to 512x512.
fn prepare_image_bytes(raw: &[u8], opts: &ImageOptions) -> Result<Vec<u8>, &'static str> {
    if opts.fit_mode {
        let fitted = render_fit_canvas(raw, opts)?;
        let spec = CropSpec {
            x: 0.0,
            y: 0.0,
            w: 1.0,
            h: 1.0,
            rotation_degrees: 0,
            force_png: true,
        };
        image_processing::prepare_avatar_cropped(&fitted, spec)
            .map(|p| p.bytes)
            .map_err(|e| e.code())
    } else if opts.has_crop() {
        let spec = CropSpec {
            x: opts.crop_x.unwrap_or(0.0),
            y: opts.crop_y.unwrap_or(0.0),
            w: opts.crop_w.unwrap_or(1.0),
            h: opts.crop_h.unwrap_or(1.0),
            rotation_degrees: opts.rotation,
            force_png: opts.force_png,
        };
        image_processing::prepare_avatar_cropped(raw, spec)
            .map(|p| p.bytes)
            .map_err(|e| e.code())
    } else {
        // Default center crop using lossless PNG + Lanczos3 + unsharp matching APK sharpness.
        let spec = CropSpec {
            x: 0.0,
            y: 0.0,
            w: 1.0,
            h: 1.0,
            rotation_degrees: 0,
            force_png: opts.force_png,
        };
        let reader = ImageReader::new(Cursor::new(raw))
            .with_guessed_format()
            .map_err(|_| "invalid_image")?;
        let (w, h) = reader.into_dimensions().map_err(|_| "unsupported_format")?;
        if w == 0 || h == 0 {
            return Err("invalid_image");
        }
        // Compute EXIF-safe square inside core by passing default None when no crop
        // if already square, or center crop via prepare_avatar with force_png.
        let mut s = spec;
        if w != h {
            let reader2 = ImageReader::new(Cursor::new(raw))
                .with_guessed_format()
                .map_err(|_| "invalid_image")?;
            let mut dec = reader2.into_decoder().map_err(|_| "invalid_image")?;
            let orient = dec
                .orientation()
                .unwrap_or(image::metadata::Orientation::NoTransforms);
            let mut img = DynamicImage::from_decoder(dec).map_err(|_| "invalid_image")?;
            img.apply_orientation(orient);
            let iw = img.width().max(1) as f32;
            let ih = img.height().max(1) as f32;
            let side = iw.min(ih);
            s.x = (iw - side) / (2.0 * iw);
            s.y = (ih - side) / (2.0 * ih);
            s.w = side / iw;
            s.h = side / ih;
        }
        image_processing::prepare_avatar_cropped(raw, s)
            .map(|p| p.bytes)
            .map_err(|e| e.code())
    }
}

fn render_fit_canvas(raw: &[u8], opts: &ImageOptions) -> Result<Vec<u8>, &'static str> {
    if raw.len() > MAX_INPUT_BYTES {
        return Err("image_too_large");
    }
    let reader = ImageReader::new(Cursor::new(raw))
        .with_guessed_format()
        .map_err(|_| "invalid_image")?;
    let mut decoder = reader.into_decoder().map_err(|_| "unsupported_format")?;
    let orientation = decoder
        .orientation()
        .unwrap_or(image::metadata::Orientation::NoTransforms);
    let mut image = DynamicImage::from_decoder(decoder).map_err(|_| "invalid_image")?;
    image.apply_orientation(orientation);

    let turns = ((opts.rotation % 360) + 360) % 360;
    image = match turns {
        90 => image.rotate90(),
        180 => image.rotate180(),
        270 => image.rotate270(),
        _ => image,
    };

    let iw = image.width();
    let ih = image.height();
    if iw == 0 || ih == 0 {
        return Err("invalid_image");
    }

    let out_size: u32 = 1024;
    let side = iw.min(ih);
    let bg_left = (iw - side) / 2;
    let bg_top = (ih - side) / 2;
    let bg_crop = image.crop_imm(bg_left, bg_top, side, side);
    let bg_small = bg_crop
        .resize_exact(128, 128, FilterType::Triangle)
        .blur(8.0);
    let mut canvas: RgbaImage = bg_small
        .resize_exact(out_size, out_size, FilterType::Triangle)
        .to_rgba8();

    // Subtle dark veil keeps the crisp foreground photo popping cleanly.
    for px in canvas.pixels_mut() {
        px[0] = (u16::from(px[0]) * 207 / 255) as u8;
        px[1] = (u16::from(px[1]) * 207 / 255) as u8;
        px[2] = (u16::from(px[2]) * 207 / 255) as u8;
        px[3] = 255;
    }

    let dst_w = (opts.fit_width.clamp(0.05, 8.0) * out_size as f32)
        .round()
        .max(1.0) as u32;
    let dst_h = (opts.fit_height.clamp(0.05, 8.0) * out_size as f32)
        .round()
        .max(1.0) as u32;
    let fg = image
        .resize_exact(dst_w, dst_h, FilterType::Lanczos3)
        .to_rgba8();

    let cx = (opts.fit_center_x.clamp(-2.0, 3.0) * out_size as f32).round() as i64;
    let cy = (opts.fit_center_y.clamp(-2.0, 3.0) * out_size as f32).round() as i64;
    let x = cx - i64::from(dst_w) / 2;
    let y = cy - i64::from(dst_h) / 2;

    imageops::overlay(&mut canvas, &fg, x, y);

    let mut out = Cursor::new(Vec::new());
    DynamicImage::ImageRgba8(canvas)
        .write_to(&mut out, ImageFormat::Png)
        .map_err(|_| "internal_error")?;
    Ok(out.into_inner())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn prepare_image_fill_and_fit_produce_sharp_512_png() {
        let fixture = include_bytes!("../../tests/fixtures/photo_800x600.jpg");

        let default_out = prepare_image_bytes(fixture, &ImageOptions::new()).unwrap();
        let img1 = image::load_from_memory(&default_out).unwrap();
        assert_eq!((img1.width(), img1.height()), (512, 512));

        let mut fit_opts = ImageOptions::new();
        fit_opts.fit_mode = true;
        fit_opts.fit_width = 1.0;
        fit_opts.fit_height = 0.75;
        let fit_out = prepare_image_bytes(fixture, &fit_opts).unwrap();
        let img2 = image::load_from_memory(&fit_out).unwrap();
        assert_eq!((img2.width(), img2.height()), (512, 512));
    }
}
