package io.github.yakayna.garenaavatar.ui.intro

import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.yakayna.garenaavatar.ui.AppFonts
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private val RevealEasing = CubicBezierEasing(0.76f, 0f, 0.24f, 1f)
private val WordEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private const val WORDMARK = "duvansi"
private const val REVEAL_DURATION_MS = 1100

/**
 * Circular reveal clip matching CSS `clip-path: circle(r at 50% 58%)`.
 */
private class CircularRevealShape(private val progress: Float) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val cx = size.width * 0.5f
        val cy = size.height * 0.58f
        val maxRadius = hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 1.02f
        val radius = maxRadius * progress.coerceIn(0f, 1f)
        val path = Path().apply {
            addOval(Rect(cx - radius, cy - radius, cx + radius, cy + radius))
        }
        return Outline.Generic(path)
    }
}

/**
 * Full-screen DUVANSI splash intro overlaying the real app UI.
 *
 * - Draws D & S, weaves the 3D liquid glass ribbon, pours into the "v" of "duvansi".
 * - Tap anywhere to skip straight into the circular reveal.
 * - After the reveal finishes, `onIntroComplete()` removes the GL surface cleanly.
 */
@Composable
fun DuvansiIntroOverlay(
    isDark: Boolean,
    headerSlotTopPx: Float,
    modifier: Modifier = Modifier,
    onRevealStart: () -> Unit,
    onIntroComplete: () -> Unit,
    content: @Composable (revealProgress: Float) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    var wordOn by remember { mutableStateOf(false) }
    var wordLit by remember { mutableStateOf(false) }
    var entering by remember { mutableStateOf(false) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    val revealProgress = remember { Animatable(0f) }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val renderer = remember {
        IntroRenderer(
            initialPalette = if (isDark) IntroPalette.DarkBurgundy else IntroPalette.Light,
            reducedMotion = reducedMotion,
            onTimelineEvent = { on, lit, enter ->
                mainHandler.post {
                    if (on) wordOn = true
                    if (lit) wordLit = true
                    if (enter) entering = true
                }
            },
        )
    }

    LaunchedEffect(isDark) {
        renderer.palette = if (isDark) IntroPalette.DarkBurgundy else IntroPalette.Light
    }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewRef?.onPause()
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            renderer.release()
        }
    }

    LaunchedEffect(entering) {
        if (!entering) return@LaunchedEffect
        onRevealStart()
        if (reducedMotion) {
            revealProgress.snapTo(1f)
            renderer.markFinished()
            onIntroComplete()
        } else {
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = REVEAL_DURATION_MS, easing = RevealEasing),
            )
            // Keep one tiny tick so the app's resting header wordmark cross-fades cleanly.
            delay(40)
            renderer.markFinished()
            onIntroComplete()
        }
    }

    val canvasScale = 1f + 0.30f * revealProgress.value
    val litColor = if (isDark) Color(0xFFFFB3C7) else Color(0xFF8FF0FF)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val designScale = min(widthPx / 610f, heightPx * 0.55f / 400f)
        val offsetY = heightPx * 0.44f - 480f * designScale
        val introWordTopPx = offsetY + 602f * designScale
        val wordFontPx = (min(widthPx, heightPx) * 0.09f)
            .coerceIn(with(density) { 28.sp.toPx() }, with(density) { 44.sp.toPx() })
        val wordFontSp = with(density) { wordFontPx.toSp() }

        // 1. Live WebGL-ported OpenGL ES 2.0 DUVANSI canvas.
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = canvasScale
                    scaleY = canvasScale
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { renderer.skipToEnter() },
                ),
        )

        // 2. Real app content revealed through the expanding circular portal.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (revealProgress.value < 1f) {
                        clip = true
                        shape = CircularRevealShape(revealProgress.value)
                    }
                },
        ) {
            content(revealProgress.value)
        }

        // Intercept taps during the intro so users always skip cleanly and
        // never accidentally tap hidden fields behind the circular mask.
        if (revealProgress.value < 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { renderer.skipToEnter() },
                    ),
            )
        }

        // 3. Animated "duvansi" wordmark that receives the pouring ribbon then glides into the header.
        val wordTargetTopPx = if (headerSlotTopPx > 0f) {
            headerSlotTopPx
        } else {
            with(density) { 52.dp.toPx() }
        }
        val currentWordTranslateY = (wordTargetTopPx - introWordTopPx) * revealProgress.value
        val currentWordScale = 1f - 0.40f * revealProgress.value
        val wordAlpha = if (revealProgress.value > 0.92f) {
            (1f - (revealProgress.value - 0.92f) / 0.08f).coerceIn(0f, 1f)
        } else {
            1f
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, introWordTopPx.roundToInt()) }
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    translationY = currentWordTranslateY
                    scaleX = currentWordScale
                    scaleY = currentWordScale
                    alpha = wordAlpha
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(modifier = Modifier.clipToBounds()) {
                WORDMARK.forEachIndexed { index, ch ->
                    var started by remember { mutableStateOf(false) }
                    LaunchedEffect(wordOn) {
                        if (wordOn) {
                            delay(index * 55L)
                            started = true
                        }
                    }
                    val charOffset by animateFloatAsState(
                        targetValue = if (started || entering) 0f else 1.15f,
                        animationSpec = tween(durationMillis = 900, easing = WordEase),
                        label = "word_y_$index",
                    )
                    val charAlpha by animateFloatAsState(
                        targetValue = if (started || entering) 1f else 0f,
                        animationSpec = tween(durationMillis = 600),
                        label = "word_a_$index",
                    )
                    val charColor by animateColorAsState(
                        targetValue = if (index == 2 && (wordLit || entering)) litColor else Color.White,
                        animationSpec = tween(durationMillis = 500),
                        label = "word_c_$index",
                    )

                    BasicText(
                        text = ch.toString(),
                        style = TextStyle(
                            fontFamily = AppFonts.Display,
                            fontWeight = FontWeight.Medium,
                            fontSize = wordFontSp,
                            lineHeight = wordFontSp * 1.4f,
                            letterSpacing = wordFontSp * 0.04f,
                            color = charColor,
                        ),
                        modifier = Modifier
                            .padding(vertical = 2.dp)
                            .graphicsLayer {
                                translationY = size.height * charOffset
                                alpha = charAlpha
                            }
                            .onGloballyPositioned { coords ->
                                if (index == 2) {
                                    val pos = coords.positionInRoot()
                                    renderer.setPourTarget(
                                        vxPx = pos.x + coords.size.width * 0.5f,
                                        vyPx = pos.y + coords.size.height * 0.55f,
                                    )
                                }
                            },
                    )
                }
            }
        }
    }
}
