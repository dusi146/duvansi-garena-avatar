package io.github.yakayna.garenaavatar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Soft drifting aurora backdrop sitting behind the Liquid Glass surfaces so
 * translucent cards visibly refract subtle color shifts.
 */
@Composable
fun LiquidBackdrop(modifier: Modifier = Modifier) {
    val p = DuvansiTheme.palette
    val transition = rememberInfiniteTransition(label = "liquid_backdrop")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aurora_phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(p.sheetBg),
    ) {
        val w = size.width
        val h = size.height
        val radiusA = max(w, h) * 0.62f
        val radiusB = max(w, h) * 0.56f

        val centerA = Offset(
            x = w * (0.86f + 0.08f * sin(phase)),
            y = h * (0.28f + 0.06f * cos(phase * 0.8f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.auroraBlob1, Color.Transparent),
                center = centerA,
                radius = radiusA,
            ),
            radius = radiusA,
            center = centerA,
        )

        val centerB = Offset(
            x = w * (0.14f + 0.08f * cos(phase * 0.9f)),
            y = h * (0.78f + 0.06f * sin(phase)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.auroraBlob2, Color.Transparent),
                center = centerB,
                radius = radiusB,
            ),
            radius = radiusB,
            center = centerB,
        )
    }
}

/**
 * Rounded liquid glass header mirroring the intro HTML header shape and glow.
 */
@Composable
fun GlassHeaderBar(
    wordmarkAlpha: Float,
    onWordmarkPositioned: (topPx: Float) -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DuvansiTheme.palette
    val transition = rememberInfiniteTransition(label = "header_glow")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "header_phase",
    )

    val shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = p.headerBg.copy(alpha = 0.35f),
                spotColor = p.headerBg.copy(alpha = 0.35f),
            )
            .clip(shape)
            .drawBehind {
                drawRect(p.headerBg)
                val maxR = max(size.width, size.height) * 0.85f
                val c1 = Offset(
                    size.width * (0.90f + 0.06f * sin(phase)),
                    size.height * (0.18f + 0.08f * cos(phase)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.headerGlow1.copy(alpha = 0.65f), Color.Transparent),
                        center = c1,
                        radius = maxR,
                    ),
                    radius = maxR,
                    center = c1,
                )
                val c2 = Offset(
                    size.width * (0.08f + 0.06f * cos(phase)),
                    size.height * (0.85f + 0.06f * sin(phase)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(p.headerGlow2.copy(alpha = 0.52f), Color.Transparent),
                        center = c2,
                        radius = maxR,
                    ),
                    radius = maxR,
                    center = c2,
                )
                // Bottom glass hairline highlight along the curved header edge.
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.28f),
                            Color.Transparent,
                        ),
                    ),
                    start = Offset(24.dp.toPx(), size.height - 1f),
                    end = Offset(size.width - 24.dp.toPx(), size.height - 1f),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        val wordmark = remember(p.litAccent) {
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White)) { append("du") }
                withStyle(SpanStyle(color = p.litAccent)) { append("v") }
                withStyle(SpanStyle(color = Color.White)) { append("ansi") }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = wordmark,
                style = TextStyle(
                    fontFamily = AppFonts.Display,
                    fontWeight = FontWeight.Medium,
                    fontSize = 21.sp,
                    letterSpacing = 0.9.sp,
                ),
                modifier = Modifier
                    .onGloballyPositioned { coords ->
                        onWordmarkPositioned(coords.positionInRoot().y)
                    }
                    .graphicsLayer { alpha = wordmarkAlpha },
            )

            // Minimal translucent glass menu button on the right.
            GlassHeaderIconButton(
                icon = AppIcons.Menu,
                contentDescription = "Menu",
                onClick = onMenuClick,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun GlassHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "header_btn_scale",
    )

    Box(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.12f)),
                ),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = icon,
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(Color.White),
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Core Liquid Glass container with translucent fill, diagonal inner sheen,
 * luminous top-to-bottom border rim, and tinted elevation shadow.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    strong: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = DuvansiTheme.palette
    val shape = RoundedCornerShape(cornerRadius)
    val fill = if (strong) p.glassFillStrong else p.glassFill

    Column(
        modifier = modifier
            .shadow(
                elevation = if (strong) 24.dp else 14.dp,
                shape = shape,
                ambientColor = p.shadowColor,
                spotColor = p.shadowColor,
            )
            .clip(shape)
            .background(fill)
            .drawBehind {
                // Diagonal inner liquid sheen from upper-left light source.
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(p.glassInnerSheen, Color.Transparent, Color.Transparent),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.85f, size.height * 0.72f),
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(p.glassBorderTop, p.glassBorderBottom),
                ),
                shape = shape,
            )
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String = text,
    cornerRadius: Dp = 22.dp,
    height: Dp = 54.dp,
) {
    val p = DuvansiTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(cornerRadius)
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "primary_btn_scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.55f,
        animationSpec = tween(220),
        label = "primary_btn_alpha",
    )

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .shadow(
                elevation = if (enabled) 14.dp else 4.dp,
                shape = shape,
                ambientColor = p.primary.copy(alpha = 0.42f),
                spotColor = p.primary.copy(alpha = 0.42f),
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(p.primary, p.primaryEnd),
                ),
            )
            .drawBehind {
                // Liquid glass specular top highlight.
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.52f,
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.08f)),
                ),
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (loading) {
                LiquidSpinner(color = p.onPrimary, size = 19.dp)
                Spacer(Modifier.width(10.dp))
            }
            BasicText(
                text = if (loading) loadingText else text,
                style = TextStyle(
                    fontFamily = AppFonts.Body,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp,
                    color = p.onPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tint: Color? = null,
    cornerRadius: Dp = 20.dp,
    height: Dp = 48.dp,
) {
    val p = DuvansiTheme.palette
    val resolvedTint = tint ?: p.textPrimary
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(cornerRadius)
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "secondary_btn_scale",
    )

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .clip(shape)
            .background(p.glassFillSubtle)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom)),
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Image(
                    imageVector = icon,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(resolvedTint),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(7.dp))
            }
            BasicText(
                text = text,
                style = TextStyle(
                    fontFamily = AppFonts.Body,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = resolvedTint,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    val p = DuvansiTheme.palette
    val resolvedTint = tint ?: p.textPrimary
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "icon_btn_scale",
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(CircleShape)
            .background(p.glassFillSubtle)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom)),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = icon,
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(resolvedTint),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val p = DuvansiTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderWidth by animateDpAsState(
        targetValue = if (focused) 1.5.dp else 1.dp,
        animationSpec = tween(200),
        label = "field_border_w",
    )
    val shape = RoundedCornerShape(20.dp)
    val borderBrush = if (focused) {
        Brush.linearGradient(listOf(p.primary, p.primaryEnd))
    } else {
        Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(p.fieldBg)
            .border(borderWidth, borderBrush, shape)
            .padding(start = 16.dp, end = if (trailing != null) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Image(
                imageVector = leadingIcon,
                contentDescription = null,
                colorFilter = ColorFilter.tint(if (focused) p.primary else p.textTertiary),
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(12.dp))
        }
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                BasicText(
                    text = placeholder,
                    style = TextStyle(
                        fontFamily = AppFonts.Body,
                        fontWeight = FontWeight.Normal,
                        fontSize = 15.sp,
                        color = p.textTertiary,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = AppFonts.Body,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = p.textPrimary,
                ),
                cursorBrush = SolidColor(p.primary),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                interactionSource = interaction,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

/**
 * Smooth spring-sliding liquid glass segmented switch (Sáng / Tối).
 */
@Composable
fun GlassThemeToggle(
    isDark: Boolean,
    onSelectDark: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DuvansiTheme.palette
    val pillShape = CircleShape
    val thumbProgress by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "theme_thumb",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(pillShape)
            .background(p.glassFillSubtle)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom)),
                shape = pillShape,
            )
            .padding(4.dp),
    ) {
        val halfWidth = maxWidth / 2f
        Box(
            modifier = Modifier
                .width(halfWidth)
                .fillMaxHeight()
                .offset(x = halfWidth * thumbProgress)
                .shadow(
                    elevation = 8.dp,
                    shape = pillShape,
                    ambientColor = p.primary.copy(alpha = 0.25f),
                    spotColor = p.primary.copy(alpha = 0.25f),
                )
                .clip(pillShape)
                .background(Brush.linearGradient(listOf(p.primary, p.primaryEnd)))
                .border(
                    width = 0.8.dp,
                    color = Color.White.copy(alpha = 0.35f),
                    shape = pillShape,
                ),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            ThemeSegmentOption(
                icon = AppIcons.Sun,
                label = "Sáng",
                selected = !isDark,
                onClick = { onSelectDark(false) },
                modifier = Modifier.weight(1f),
            )
            ThemeSegmentOption(
                icon = AppIcons.Moon,
                label = "Tối",
                selected = isDark,
                onClick = { onSelectDark(true) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ThemeSegmentOption(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = DuvansiTheme.palette
    val contentColor = if (selected) p.onPrimary else p.textSecondary
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(7.dp))
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = AppFonts.Body,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.sp,
                color = contentColor,
            ),
        )
    }
}

@Composable
fun LiquidSpinner(
    color: Color,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "liquid_spinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
        ),
        label = "spinner_angle",
    )

    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = color.copy(alpha = 0.25f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 250f,
            useCenter = false,
            style = stroke,
        )
    }
}

/**
 * Centered spring-animated Liquid Glass modal overlay used for Menu, Captcha, and Success.
 */
@Composable
fun GlassModalOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = DuvansiTheme.palette
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.90f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) + fadeIn(tween(180)),
                        exit = scaleOut(targetScale = 0.93f, animationSpec = tween(160)) + fadeOut(tween(150)),
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                content = content,
            )
        }
    }
}
