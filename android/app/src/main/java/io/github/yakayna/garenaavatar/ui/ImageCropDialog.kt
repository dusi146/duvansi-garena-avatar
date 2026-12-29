package io.github.yakayna.garenaavatar.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect as AndroidRect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yakayna.garenaavatar.CropResult
import io.github.yakayna.garenaavatar.CropSession
import io.github.yakayna.garenaavatar.R
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Interactive Liquid Glass image cropper supporting:
 * - Free 1-finger pan, 2-finger pinch-to-zoom, and double-tap zoom
 * - Fill (tight lossless crop from original full-res bytes) vs Fit (blurred backdrop)
 * - Circle / Square preview guide mask
 * - 90° clockwise rotation and quick reset
 */
@Composable
fun ImageCropDialogContent(
    session: CropSession,
    initialCircular: Boolean,
    onCancel: () -> Unit,
    onConfirm: (CropResult) -> Unit,
) {
    val p = DuvansiTheme.palette
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val srcW = session.sourceWidth.toFloat().coerceAtLeast(1f)
    val srcH = session.sourceHeight.toFloat().coerceAtLeast(1f)

    var rotationDegrees by remember(session) { mutableIntStateOf(0) }
    var fitMode by remember(session) { mutableStateOf(false) }
    var circularGuide by remember(session) { mutableStateOf(initialCircular) }
    var zoom by remember(session) { mutableFloatStateOf(1f) }
    var panX by remember(session) { mutableFloatStateOf(0f) }
    var panY by remember(session) { mutableFloatStateOf(0f) }
    var interacting by remember { mutableStateOf(false) }

    val gridAlpha by animateFloatAsState(
        targetValue = if (interacting) 0.52f else 0.16f,
        animationSpec = tween(220),
        label = "crop_grid_alpha",
    )

    val orientedW = if (rotationDegrees % 180 == 0) srcW else srcH
    val orientedH = if (rotationDegrees % 180 == 0) srcH else srcW

    // Soft blurred preview thumbnail for FIT mode (matches Android's exact saved backdrop).
    val blurredBackdrop: ImageBitmap? = remember(session.previewBitmap) {
        buildBlurredBackdropPreview(session.previewBitmap)
    }

    var viewportPx by remember { mutableFloatStateOf(0f) }

    val clampPan: (Float, Float, Float, Boolean) -> Pair<Float, Float> = { px, py, z, isFit ->
        if (viewportPx <= 0f) {
            0f to 0f
        } else {
            val baseScale = if (isFit) {
                min(viewportPx / orientedW, viewportPx / orientedH)
            } else {
                max(viewportPx / orientedW, viewportPx / orientedH)
            }
            val scale = baseScale * z
            val dispW = orientedW * scale
            val dispH = orientedH * scale
            val maxX = if (isFit) {
                max(0f, (dispW - viewportPx) / 2f).coerceAtLeast((viewportPx - dispW) * 0.25f)
            } else {
                max(0f, (dispW - viewportPx) / 2f)
            }
            val maxY = if (isFit) {
                max(0f, (dispH - viewportPx) / 2f).coerceAtLeast((viewportPx - dispH) * 0.25f)
            } else {
                max(0f, (dispH - viewportPx) / 2f)
            }
            px.coerceIn(-maxX, maxX) to py.coerceIn(-maxY, maxY)
        }
    }

    val resetTransform: () -> Unit = {
        zoom = 1f
        panX = 0f
        panY = 0f
    }

    GlassCard(
        cornerRadius = 30.dp,
        strong = true,
        contentPadding = PaddingValues(18.dp),
    ) {
        // Header row.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = stringResource(R.string.crop_title),
                style = TextStyle(
                    fontFamily = AppFonts.Display,
                    fontWeight = FontWeight.Medium,
                    fontSize = 19.sp,
                    color = p.textPrimary,
                ),
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                icon = AppIcons.Close,
                contentDescription = stringResource(R.string.action_close),
                onClick = onCancel,
                size = 36.dp,
            )
        }

        Spacer(Modifier.height(14.dp))

        // Interactive 1:1 crop viewport.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(if (p.isDark) Color(0xFF18080D) else Color(0xFF0E1334)),
        ) {
            val cropPx = with(density) { maxWidth.toPx() }
            viewportPx = cropPx

            val baseScale = if (fitMode) {
                min(cropPx / orientedW, cropPx / orientedH)
            } else {
                max(cropPx / orientedW, cropPx / orientedH)
            }
            val scale = baseScale * zoom
            val maxZoom = if (fitMode) 4f else 5f

            val gestureModifier = Modifier
                .fillMaxSize()
                .pointerInput(rotationDegrees, fitMode, cropPx) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (zoom > 1.2f) {
                                zoom = 1f
                                panX = 0f
                                panY = 0f
                            } else {
                                zoom = 2f
                                val clamped = clampPan(panX, panY, 2f, fitMode)
                                panX = clamped.first
                                panY = clamped.second
                            }
                        },
                    )
                }
                .pointerInput(rotationDegrees, fitMode, cropPx) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        interacting = true
                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, maxZoom)
                        val nextPan = clampPan(
                            panX + pan.x,
                            panY + pan.y,
                            nextZoom,
                            fitMode,
                        )
                        zoom = nextZoom
                        panX = nextPan.first
                        panY = nextPan.second
                    }
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            interacting = event.changes.any { it.pressed }
                        }
                    }
                }

            val smoothRot by animateFloatAsState(
                targetValue = rotationDegrees.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "crop_rot",
            )

            Canvas(modifier = gestureModifier) {
                val cw = size.width
                val ch = size.height

                // Blurred square backdrop behind FIT mode matching exported output.
                if (fitMode && blurredBackdrop != null) {
                    withTransform({
                        translate(left = cw / 2f, top = ch / 2f)
                        rotate(degrees = smoothRot, pivot = Offset.Zero)
                    }) {
                        drawImage(
                            image = blurredBackdrop,
                            dstOffset = IntOffset(
                                (-cw / 2f).roundToInt(),
                                (-ch / 2f).roundToInt(),
                            ),
                            dstSize = IntSize(
                                cw.roundToInt().coerceAtLeast(1),
                                ch.roundToInt().coerceAtLeast(1),
                            ),
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                    drawRect(Color.Black.copy(alpha = 0.19f))
                }

                // Crisp main image transformed with zero constraint clamping.
                val unrotW = srcW * scale
                val unrotH = srcH * scale
                withTransform({
                    translate(left = cw / 2f + panX, top = ch / 2f + panY)
                    rotate(degrees = smoothRot, pivot = Offset.Zero)
                }) {
                    drawImage(
                        image = session.previewBitmap,
                        dstOffset = IntOffset(
                            (-unrotW / 2f).roundToInt(),
                            (-unrotH / 2f).roundToInt(),
                        ),
                        dstSize = IntSize(
                            unrotW.roundToInt().coerceAtLeast(1),
                            unrotH.roundToInt().coerceAtLeast(1),
                        ),
                        filterQuality = FilterQuality.High,
                    )
                }

                // Circular or rounded-square cutout guide veil.
                val inset = 0f
                val guidePath = Path().apply {
                    if (circularGuide) {
                        addOval(Rect(inset, inset, cw - inset, ch - inset))
                    } else {
                        val cr = 24.dp.toPx()
                        addRoundRect(
                            RoundRect(
                                rect = Rect(inset, inset, cw - inset, ch - inset),
                                cornerRadius = CornerRadius(cr, cr),
                            ),
                        )
                    }
                }
                clipPath(guidePath, clipOp = ClipOp.Difference) {
                    drawRect(Color.Black.copy(alpha = 0.46f))
                }

                // Rule-of-thirds grid fading smoothly during drag/zoom.
                if (gridAlpha > 0.01f) {
                    clipPath(guidePath) {
                        val gridColor = Color.White.copy(alpha = gridAlpha)
                        val strokePx = 0.9.dp.toPx()
                        for (i in 1..2) {
                            val gx = cw * i / 3f
                            val gy = ch * i / 3f
                            drawLine(gridColor, Offset(gx, 0f), Offset(gx, ch), strokeWidth = strokePx)
                            drawLine(gridColor, Offset(0f, gy), Offset(cw, gy), strokeWidth = strokePx)
                        }
                    }
                }

                // Crisp optical rim around the cutout frame.
                drawPath(
                    path = guidePath,
                    color = Color.White.copy(alpha = 0.72f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Compact single-row crop controls (zero clutter).
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CropChip(
                text = stringResource(if (fitMode) R.string.crop_fit else R.string.crop_fill),
                active = fitMode,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    fitMode = !fitMode
                    resetTransform()
                },
                modifier = Modifier.weight(1f),
            )
            CropChip(
                text = stringResource(if (circularGuide) R.string.crop_circle else R.string.crop_square),
                active = circularGuide,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    circularGuide = !circularGuide
                },
                modifier = Modifier.weight(1f),
            )
            CropIconChip(
                icon = AppIcons.RotateCw,
                contentDescription = stringResource(R.string.crop_rotate),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    rotationDegrees = (rotationDegrees + 90) % 360
                    resetTransform()
                },
            )
            CropChip(
                text = stringResource(R.string.crop_reset),
                active = false,
                enabled = zoom != 1f || panX != 0f || panY != 0f || rotationDegrees != 0,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    rotationDegrees = 0
                    resetTransform()
                },
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassSecondaryButton(
                text = stringResource(R.string.action_cancel),
                onClick = onCancel,
                modifier = Modifier.weight(1f),
            )
            GlassPrimaryButton(
                text = stringResource(R.string.crop_apply),
                onClick = {
                    if (viewportPx <= 0f) return@GlassPrimaryButton
                    val baseScale = if (fitMode) {
                        min(viewportPx / orientedW, viewportPx / orientedH)
                    } else {
                        max(viewportPx / orientedW, viewportPx / orientedH)
                    }
                    val scale = baseScale * zoom

                    val result = if (fitMode) {
                        CropResult(
                            x = 0f,
                            y = 0f,
                            w = 1f,
                            h = 1f,
                            rotationDegrees = rotationDegrees,
                            fitMode = true,
                            fitCenterX = (viewportPx / 2f + panX) / viewportPx,
                            fitCenterY = (viewportPx / 2f + panY) / viewportPx,
                            fitWidth = (orientedW * scale) / viewportPx,
                            fitHeight = (orientedH * scale) / viewportPx,
                        )
                    } else {
                        val srcSize = viewportPx / scale
                        val centerX = orientedW / 2f - panX / scale
                        val centerY = orientedH / 2f - panY / scale
                        val srcLeft = (centerX - srcSize / 2f)
                            .coerceIn(0f, (orientedW - srcSize).coerceAtLeast(0f))
                        val srcTop = (centerY - srcSize / 2f)
                            .coerceIn(0f, (orientedH - srcSize).coerceAtLeast(0f))
                        CropResult(
                            x = (srcLeft / orientedW).coerceIn(0f, 1f),
                            y = (srcTop / orientedH).coerceIn(0f, 1f),
                            w = (srcSize / orientedW).coerceIn(0.01f, 1f),
                            h = (srcSize / orientedH).coerceIn(0.01f, 1f),
                            rotationDegrees = rotationDegrees,
                            fitMode = false,
                            fitCenterX = 0.5f,
                            fitCenterY = 0.5f,
                            fitWidth = 1f,
                            fitHeight = 1f,
                        )
                    }
                    onConfirm(result)
                },
                height = 48.dp,
                cornerRadius = 20.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CropChip(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val p = DuvansiTheme.palette
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(
                if (active) {
                    Brush.linearGradient(listOf(p.primary.copy(alpha = 0.22f), p.primaryEnd.copy(alpha = 0.18f)))
                } else {
                    Brush.linearGradient(listOf(p.glassFillSubtle, p.glassFillSubtle))
                },
            )
            .border(
                width = 1.dp,
                color = if (active) p.primary.copy(alpha = 0.55f) else p.glassBorderTop,
                shape = shape,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                fontFamily = AppFonts.Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = when {
                    !enabled -> p.textTertiary.copy(alpha = 0.55f)
                    active -> p.primary
                    else -> p.textPrimary
                },
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CropIconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val p = DuvansiTheme.palette
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(shape)
            .background(p.glassFillSubtle)
            .border(width = 1.dp, color = p.glassBorderTop, shape = shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = icon,
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(p.textPrimary),
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Generates a lightweight 32x32 blurred thumbnail so the FIT-mode live preview
 * matches the exported avatar backdrop on every Android 9+ device.
 */
private fun buildBlurredBackdropPreview(source: ImageBitmap): ImageBitmap? {
    return runCatching {
        val src = source.asAndroidBitmap()
        val side = min(src.width, src.height)
        val left = (src.width - side) / 2
        val top = (src.height - side) / 2
        val tiny = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(tiny)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(
            src,
            AndroidRect(left, top, left + side, top + side),
            AndroidRect(0, 0, 32, 32),
            paint,
        )
        tiny.asImageBitmap()
    }.getOrNull()
}
