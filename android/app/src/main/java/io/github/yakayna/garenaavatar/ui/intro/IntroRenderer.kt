package io.github.yakayna.garenaavatar.ui.intro

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class IntroPalette(
    val bgR: Float, val bgG: Float, val bgB: Float,
    val glow1R: Float, val glow1G: Float, val glow1B: Float,
    val glow2R: Float, val glow2G: Float, val glow2B: Float,
    val tintAR: Float, val tintAG: Float, val tintAB: Float,
    val tintBR: Float, val tintBG: Float, val tintBB: Float,
    val letterLowR: Float, val letterLowG: Float, val letterLowB: Float,
    val letterHighR: Float, val letterHighG: Float, val letterHighB: Float,
    val shadowR: Float, val shadowG: Float, val shadowB: Float,
) {
    companion object {
        // Exact palette from the supplied DUVANSI HTML intro.
        val Light = IntroPalette(
            bgR = 0x1D / 255f, bgG = 0x2F / 255f, bgB = 0xD1 / 255f,
            glow1R = 0.52f, glow1G = 0.27f, glow1B = 1.00f,
            glow2R = 0.00f, glow2G = 0.66f, glow2B = 1.00f,
            tintAR = 0.45f, tintAG = 0.93f, tintAB = 1.00f,
            tintBR = 1.00f, tintBG = 0.63f, tintBB = 0.90f,
            letterLowR = 0.82f, letterLowG = 0.86f, letterLowB = 1.00f,
            letterHighR = 1.00f, letterHighG = 1.00f, letterHighB = 1.00f,
            shadowR = 0.00f, shadowG = 0.00f, shadowB = 0.14f,
        )

        // Soft velvet burgundy dark mode palette matching the app's eye-friendly theme.
        val DarkBurgundy = IntroPalette(
            bgR = 0x3A / 255f, bgG = 0x11 / 255f, bgB = 0x1F / 255f,
            glow1R = 0.62f, glow1G = 0.14f, glow1B = 0.30f,
            glow2R = 0.36f, glow2G = 0.11f, glow2B = 0.28f,
            tintAR = 1.00f, tintAG = 0.68f, tintAB = 0.78f,
            tintBR = 0.95f, tintBG = 0.75f, tintBB = 0.62f,
            letterLowR = 0.92f, letterLowG = 0.78f, letterLowB = 0.84f,
            letterHighR = 1.00f, letterHighG = 0.96f, letterHighB = 0.98f,
            shadowR = 0.10f, shadowG = 0.00f, shadowB = 0.04f,
        )
    }
}

/**
 * Native OpenGL ES 2.0 port of the supplied DUVANSI WebGL intro.
 *
 * Keeps the exact D and S Bezier geometry, C2 B-spline weave coordinates,
 * chromatic glass-refraction fragment shader, ambient aurora glows, and timing.
 */
class IntroRenderer(
    initialPalette: IntroPalette,
    private val reducedMotion: Boolean,
    private val onTimelineEvent: (wordOn: Boolean, wordLit: Boolean, enter: Boolean) -> Unit,
) : GLSurfaceView.Renderer {

    @Volatile
    var palette: IntroPalette = initialPalette
        set(value) {
            if (field != value) {
                field = value
                maskDirty = true
            }
        }

    // Target pixel position of the "v" character in the "duvansi" wordmark.
    @Volatile
    private var targetVx: Float = Float.NaN

    @Volatile
    private var targetVy: Float = Float.NaN

    @Volatile
    private var startTimeMs: Long = 0L

    @Volatile
    private var enterRequestedAtMs: Long = 0L

    @Volatile
    private var finished: Boolean = false

    @Volatile
    private var maskDirty: Boolean = true

    @Volatile
    private var lastWordOn: Boolean = false

    @Volatile
    private var lastWordLit: Boolean = false

    @Volatile
    private var lastEntered: Boolean = false

    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var maskWidth = 0
    private var maskHeight = 0
    private var maskScale = 1f
    private var designScale = 1f
    private var offsetX = 0f
    private var offsetY = 0f

    private var bgProgram = 0
    private var ribProgram = 0
    private var quadBufferId = 0
    private var ribBufferId = 0
    private var textureId = 0

    // Uniform locations cached for zero per-frame string allocations.
    private var bgLocR = -1
    private var bgLocC = -1
    private var bgLocG1 = -1
    private var bgLocG2 = -1
    private var bgLocLLow = -1
    private var bgLocLHigh = -1
    private var bgLocT = -1
    private var bgLocK = -1
    private var bgLocTex = -1

    private var ribLocR = -1
    private var ribLocC = -1
    private var ribLocG1 = -1
    private var ribLocG2 = -1
    private var ribLocTintA = -1
    private var ribLocTintB = -1
    private var ribLocShad = -1
    private var ribLocT = -1
    private var ribLocW = -1
    private var ribLocO = -1
    private var ribLocTex = -1

    private var maskBitmap: Bitmap? = null
    private var maskCanvas: Canvas? = null

    private val pathD = buildPathD()
    private val pathS = buildPathS()
    private val measureD = PathMeasure(pathD, false)
    private val measureS = PathMeasure(pathS, false)
    private val segmentPath = Path()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 44f
        color = Color.rgb(0, 255, 0)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }

    private val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 44f
        color = Color.rgb(255, 0, 0)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }

    // Pre-allocated arrays for spline + ribbon geometry (zero GC per frame).
    private val ribData = FloatArray(M * 14)
    private val ribBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(M * 14 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    // Cached B-spline curve points (updated only when viewport or "v" target changes).
    private var cachedSplineTargetKey = Float.NaN
    private var denseX = FloatArray(0)
    private var denseY = FloatArray(0)
    private var denseZ = FloatArray(0)
    private var denseLen = FloatArray(0)
    private var denseCount = 0
    private var weaveLength = 0f
    private var totalLength = 0f

    private val ptsX = FloatArray(M)
    private val ptsY = FloatArray(M)
    private val ptsZ = FloatArray(M)

    private var currentBlurRadius = -1f

    fun setPourTarget(vxPx: Float, vyPx: Float) {
        if (vxPx.isFinite() && vyPx.isFinite()) {
            targetVx = vxPx
            targetVy = vyPx
        }
    }

    fun skipToEnter() {
        val now = System.nanoTime() / 1_000_000L
        if (enterRequestedAtMs == 0L) {
            startTimeMs = min(startTimeMs, now - 5600L)
            enterRequestedAtMs = now
            maskDirty = true
            dispatchTimeline(wordOn = true, wordLit = true, enter = true)
        }
    }

    fun markFinished() {
        finished = true
    }

    fun release() {
        maskCanvas = null
        maskBitmap?.recycle()
        maskBitmap = null
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        bgProgram = createProgram(BG_VERTEX, BG_FRAGMENT, arrayOf("c"))
        ribProgram = createProgram(RIB_VERTEX, RIB_FRAGMENT, arrayOf("c", "n", "a"))

        if (bgProgram != 0) {
            bgLocR = GLES20.glGetUniformLocation(bgProgram, "R")
            bgLocC = GLES20.glGetUniformLocation(bgProgram, "C")
            bgLocG1 = GLES20.glGetUniformLocation(bgProgram, "G1")
            bgLocG2 = GLES20.glGetUniformLocation(bgProgram, "G2")
            bgLocLLow = GLES20.glGetUniformLocation(bgProgram, "LLow")
            bgLocLHigh = GLES20.glGetUniformLocation(bgProgram, "LHigh")
            bgLocT = GLES20.glGetUniformLocation(bgProgram, "t")
            bgLocK = GLES20.glGetUniformLocation(bgProgram, "K")
            bgLocTex = GLES20.glGetUniformLocation(bgProgram, "T")
        }

        if (ribProgram != 0) {
            ribLocR = GLES20.glGetUniformLocation(ribProgram, "R")
            ribLocC = GLES20.glGetUniformLocation(ribProgram, "C")
            ribLocG1 = GLES20.glGetUniformLocation(ribProgram, "G1")
            ribLocG2 = GLES20.glGetUniformLocation(ribProgram, "G2")
            ribLocTintA = GLES20.glGetUniformLocation(ribProgram, "TintA")
            ribLocTintB = GLES20.glGetUniformLocation(ribProgram, "TintB")
            ribLocShad = GLES20.glGetUniformLocation(ribProgram, "Shad")
            ribLocT = GLES20.glGetUniformLocation(ribProgram, "t")
            ribLocW = GLES20.glGetUniformLocation(ribProgram, "W")
            ribLocO = GLES20.glGetUniformLocation(ribProgram, "O")
            ribLocTex = GLES20.glGetUniformLocation(ribProgram, "T")
        }

        val buffers = IntArray(2)
        GLES20.glGenBuffers(2, buffers, 0)
        quadBufferId = buffers[0]
        ribBufferId = buffers[1]

        val quad = floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f)
        val quadBuf = ByteBuffer.allocateDirect(quad.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        quadBuf.put(quad).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadBufferId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, quad.size * 4, quadBuf, GLES20.GL_STATIC_DRAW)

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        textureId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)

        startTimeMs = System.nanoTime() / 1_000_000L
        maskDirty = true
        cachedSplineTargetKey = Float.NaN
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        surfaceWidth = width
        surfaceHeight = height

        designScale = min(width / 610f, height * 0.55f / 400f)
        offsetX = width / 2f - 378f * designScale
        offsetY = height * 0.44f - 480f * designScale

        // Keep mask texture crisp while capping memory/upload time on 1440p screens.
        val maxDim = max(width, height).toFloat()
        maskScale = if (maxDim > 1080f) 1080f / maxDim else 1f
        val newMaskW = max(1, (width * maskScale).toInt())
        val newMaskH = max(1, (height * maskScale).toInt())
        if (maskBitmap == null || newMaskW != maskWidth || newMaskH != maskHeight) {
            maskBitmap?.recycle()
            maskWidth = newMaskW
            maskHeight = newMaskH
            val bmp = Bitmap.createBitmap(maskWidth, maskHeight, Bitmap.Config.ARGB_8888)
            maskBitmap = bmp
            maskCanvas = Canvas(bmp)
        }

        // Local-space BlurMaskFilter sigma = 13 matches HTML shadowBlur = 26 * s
        // because Skia scales BlurMaskFilter radius by the canvas scale matrix.
        if (currentBlurRadius < 0f) {
            currentBlurRadius = 13f
            shadowPaint.maskFilter = BlurMaskFilter(13f, BlurMaskFilter.Blur.NORMAL)
        }

        maskDirty = true
        cachedSplineTargetKey = Float.NaN
    }

    override fun onDrawFrame(gl: GL10?) {
        if (finished || surfaceWidth <= 0 || surfaceHeight <= 0 || bgProgram == 0 || ribProgram == 0) {
            val p = palette
            GLES20.glClearColor(p.bgR, p.bgG, p.bgB, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            return
        }

        val nowMs = System.nanoTime() / 1_000_000L
        if (startTimeMs == 0L) startTimeMs = nowMs
        val elapsed = (nowMs - startTimeMs) / 1000f + if (reducedMotion) 5f else 0f

        val wordOn = elapsed > 2.5f
        val wordLit = elapsed > 4.7f
        val shouldEnter = elapsed > 5.6f
        if (shouldEnter && enterRequestedAtMs == 0L) {
            enterRequestedAtMs = nowMs
        }
        dispatchTimeline(
            wordOn = wordOn || enterRequestedAtMs != 0L,
            wordLit = wordLit || enterRequestedAtMs != 0L,
            enter = enterRequestedAtMs != 0L,
        )

        val p = palette
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)

        if (maskDirty || elapsed < 1.85f) {
            renderLettersMask(elapsed)
            val bmp = maskBitmap
            if (bmp != null) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            }
            maskDirty = false
        }

        // 1. Background + aurora glows + D/S letter mask + drop shadow.
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(bgProgram)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(bgLocTex, 0)
        GLES20.glUniform2f(bgLocR, surfaceWidth.toFloat(), surfaceHeight.toFloat())
        GLES20.glUniform3f(bgLocC, p.bgR, p.bgG, p.bgB)
        GLES20.glUniform3f(bgLocG1, p.glow1R, p.glow1G, p.glow1B)
        GLES20.glUniform3f(bgLocG2, p.glow2R, p.glow2G, p.glow2B)
        GLES20.glUniform3f(bgLocLLow, p.letterLowR, p.letterLowG, p.letterLowB)
        GLES20.glUniform3f(bgLocLHigh, p.letterHighR, p.letterHighG, p.letterHighB)
        GLES20.glUniform1f(bgLocT, elapsed)
        GLES20.glUniform1f(bgLocK, designScale)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadBufferId)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glDisableVertexAttribArray(1)
        GLES20.glDisableVertexAttribArray(2)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)

        // 2. 3D-weaving liquid glass ribbon + soft shadow beneath it.
        if (!buildRibbonGeometry(elapsed)) return

        GLES20.glUseProgram(ribProgram)
        GLES20.glUniform1i(ribLocTex, 0)
        GLES20.glUniform2f(ribLocR, surfaceWidth.toFloat(), surfaceHeight.toFloat())
        GLES20.glUniform3f(ribLocC, p.bgR, p.bgG, p.bgB)
        GLES20.glUniform3f(ribLocG1, p.glow1R, p.glow1G, p.glow1B)
        GLES20.glUniform3f(ribLocG2, p.glow2R, p.glow2G, p.glow2B)
        GLES20.glUniform3f(ribLocTintA, p.tintAR, p.tintAG, p.tintAB)
        GLES20.glUniform3f(ribLocTintB, p.tintBR, p.tintBG, p.tintBB)
        GLES20.glUniform3f(ribLocShad, p.shadowR, p.shadowG, p.shadowB)
        GLES20.glUniform1f(ribLocT, elapsed)

        ribBuffer.position(0)
        ribBuffer.put(ribData, 0, M * 14)
        ribBuffer.position(0)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ribBufferId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, M * 14 * 4, ribBuffer, GLES20.GL_DYNAMIC_DRAW)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glEnableVertexAttribArray(1)
        GLES20.glEnableVertexAttribArray(2)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 28, 0)
        GLES20.glVertexAttribPointer(1, 2, GLES20.GL_FLOAT, false, 28, 8)
        GLES20.glVertexAttribPointer(2, 3, GLES20.GL_FLOAT, false, 28, 16)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        // Ribbon shadow pass.
        GLES20.glUniform1f(ribLocW, 2f)
        GLES20.glUniform2f(ribLocO, 4f * designScale, 16f * designScale)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, M * 2)

        // Ribbon liquid glass refraction pass.
        GLES20.glUniform1f(ribLocW, 1f)
        GLES20.glUniform2f(ribLocO, 0f, 0f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, M * 2)
    }

    private fun dispatchTimeline(wordOn: Boolean, wordLit: Boolean, enter: Boolean) {
        if (wordOn != lastWordOn || wordLit != lastWordLit || enter != lastEntered) {
            lastWordOn = wordOn
            lastWordLit = wordLit
            lastEntered = enter
            onTimelineEvent(wordOn, wordLit, enter)
        }
    }

    private fun renderLettersMask(elapsed: Float) {
        val canvas = maskCanvas ?: return
        canvas.setMatrix(null)
        canvas.drawColor(Color.BLACK)

        val ms = designScale * maskScale
        val ox = offsetX * maskScale
        val oy = offsetY * maskScale

        val pD = easeQuint(clamp01((elapsed - 0.15f) / 1.0f))
        val pS = easeQuint(clamp01((elapsed - 0.60f) / 0.95f))

        // Green channel: blurred drop shadow offset by (6*s, 18*s).
        canvas.save()
        canvas.translate(ox + 6f * ms, oy + 18f * ms)
        canvas.scale(ms, ms)
        drawLetterSegment(canvas, pathD, measureD, pD, shadowPaint)
        drawLetterSegment(canvas, pathS, measureS, pS, shadowPaint)
        canvas.restore()

        // Red channel: crisp letter mask added on top so R and G remain independent.
        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(ms, ms)
        drawLetterSegment(canvas, pathD, measureD, pD, letterPaint)
        drawLetterSegment(canvas, pathS, measureS, pS, letterPaint)
        canvas.restore()
    }

    private fun drawLetterSegment(
        canvas: Canvas,
        fullPath: Path,
        measure: PathMeasure,
        progress: Float,
        paint: Paint,
    ) {
        if (progress <= 0f) return
        if (progress >= 1f) {
            canvas.drawPath(fullPath, paint)
        } else {
            segmentPath.reset()
            measure.getSegment(0f, measure.length * progress, segmentPath, true)
            canvas.drawPath(segmentPath, paint)
        }
    }

    private fun ensureSpline() {
        val fallbackVx = 310f
        val fallbackVy = 638f
        val vx = if (targetVx.isFinite()) (targetVx - offsetX) / designScale else fallbackVx
        val vy = if (targetVy.isFinite()) (targetVy - offsetY) / designScale else fallbackVy
        val key = vx * 7.13f + vy * 19.31f + designScale * 3.7f
        if (denseCount > 0 && cachedSplineTargetKey == key) return
        cachedSplineTargetKey = key

        val allCount = CONTROL_POINTS.size + 3
        val all = Array(allCount) { i ->
            when {
                i < CONTROL_POINTS.size -> CONTROL_POINTS[i]
                i == CONTROL_POINTS.size -> floatArrayOf(505f, 618f, 1f)
                i == CONTROL_POINTS.size + 1 -> floatArrayOf(vx + 36f, vy - 36f, 1f)
                else -> floatArrayOf(vx, vy, 1f)
            }
        }
        val first = all[0]
        val last = all[allCount - 1]
        val pCount = allCount + 4
        val padded = Array(pCount) { i ->
            when {
                i < 2 -> first
                i >= allCount + 2 -> last
                else -> all[i - 2]
            }
        }

        val capacity = (pCount - 3) * STEP + 1
        if (denseX.size < capacity) {
            denseX = FloatArray(capacity)
            denseY = FloatArray(capacity)
            denseZ = FloatArray(capacity)
            denseLen = FloatArray(capacity)
        }

        var idx = 0
        for (j in 0 until pCount - 3) {
            val p0 = padded[j]
            val p1 = padded[j + 1]
            val p2 = padded[j + 2]
            val p3 = padded[j + 3]
            for (i in 0 until STEP) {
                val uT = i.toFloat() / STEP
                val u = 1f - uT
                val t2 = uT * uT
                val t3 = t2 * uT
                val w0 = u * u * u
                val w1 = 3f * t3 - 6f * t2 + 4f
                val w2 = -3f * t3 + 3f * t2 + 3f * uT + 1f
                val w3 = t3
                denseX[idx] = (w0 * p0[0] + w1 * p1[0] + w2 * p2[0] + w3 * p3[0]) / 6f
                denseY[idx] = (w0 * p0[1] + w1 * p1[1] + w2 * p2[1] + w3 * p3[1]) / 6f
                denseZ[idx] = (w0 * p0[2] + w1 * p1[2] + w2 * p2[2] + w3 * p3[2]) / 6f
                idx++
            }
        }
        denseX[idx] = last[0]
        denseY[idx] = last[1]
        denseZ[idx] = last[2]
        denseCount = idx + 1

        denseLen[0] = 0f
        for (i in 1 until denseCount) {
            denseLen[i] = denseLen[i - 1] + hypot(
                denseX[i] - denseX[i - 1],
                denseY[i] - denseY[i - 1],
            )
        }
        totalLength = denseLen[denseCount - 1]
        val weaveIdx = min(CONTROL_POINTS.size * STEP, denseCount - 1)
        weaveLength = denseLen[weaveIdx]
    }

    private fun buildRibbonGeometry(elapsed: Float): Boolean {
        ensureSpline()
        if (denseCount < 2 || totalLength <= 0f) return false

        val head = weaveLength * easeQuint(clamp01((elapsed - 1.2f) / 2.2f)) +
            (totalLength - weaveLength) * easeQuint(clamp01((elapsed - 3.8f) / 0.8f))
        val tail = totalLength * easeQuint(clamp01((elapsed - 3.85f) / 1.05f))
        val span = head - tail
        if (span < 3f) return false

        val amp = (1.5f + 9f * exp(-max(0f, elapsed - 1.2f) * 0.9f)) *
            (1f - clamp01((elapsed - 3.6f) / 0.5f))

        var j = 1
        for (i in 0 until M) {
            val lPos = tail + span * i / (M - 1)
            while (j < denseCount - 1 && denseLen[j] < lPos) j++
            val seg = denseLen[j] - denseLen[j - 1]
            val invSeg = if (seg != 0f) seg else 1f
            val f = clamp01((lPos - denseLen[j - 1]) / invSeg)
            val dx = denseX[j] - denseX[j - 1]
            val dy = denseY[j] - denseY[j - 1]
            val dz = denseZ[j] - denseZ[j - 1]
            val wave = sin(lPos * 0.022f - elapsed * 2.6f) * amp *
                sin(PI.toFloat() * clamp01(lPos / max(1f, weaveLength)))
            ptsX[i] = denseX[j - 1] + dx * f - (dy / invSeg) * wave
            ptsY[i] = denseY[j - 1] + dy * f + (dx / invSeg) * wave
            ptsZ[i] = denseZ[j - 1] + dz * f
        }

        val grow = min(1f, span / 160f)
        val s = designScale
        var nx = 0f
        var ny = 1f
        for (i in 0 until M) {
            val aIdx = max(0, i - 2)
            val bIdx = min(M - 1, i + 2)
            val dx = ptsX[bIdx] - ptsX[aIdx]
            val dy = ptsY[bIdx] - ptsY[aIdx]
            val len = hypot(dx, dy)
            if (len > 0.01f) {
                nx = -dy / len
                ny = dx / len
            }
            val taper = max(0f, sin(PI.toFloat() * i / (M - 1))).toDouble().pow(0.65).toFloat()
            val radius = (0.4f + 13.6f * taper) * (1f + 0.18f * ptsZ[i]) * grow * s
            val px = offsetX + ptsX[i] * s
            val py = offsetY + ptsY[i] * s
            val pz = ptsZ[i]
            val base = i * 14
            // Side -1
            ribData[base] = px
            ribData[base + 1] = py
            ribData[base + 2] = nx
            ribData[base + 3] = ny
            ribData[base + 4] = -1f
            ribData[base + 5] = radius
            ribData[base + 6] = pz
            // Side +1
            ribData[base + 7] = px
            ribData[base + 8] = py
            ribData[base + 9] = nx
            ribData[base + 10] = ny
            ribData[base + 11] = 1f
            ribData[base + 12] = radius
            ribData[base + 13] = pz
        }
        return true
    }

    private fun createProgram(vsSource: String, fsSource: String, attributes: Array<String>): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSource)
        if (vs == 0 || fs == 0) return 0
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        attributes.forEachIndexed { index, name ->
            GLES20.glBindAttribLocation(program, index, name)
        }
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val STEP = 30
        private const val M = 420

        // Exact D/S weave control points: (x, y, depth 1=front / -1=behind).
        private val CONTROL_POINTS = arrayOf(
            floatArrayOf(88f, 404f, 1f),
            floatArrayOf(130f, 383f, 1f),
            floatArrayOf(178f, 381f, 1f),
            floatArrayOf(224f, 402f, 0f),
            floatArrayOf(262f, 455f, -1f),
            floatArrayOf(298f, 516f, -1f),
            floatArrayOf(326f, 562f, -1f),
            floatArrayOf(362f, 592f, 0f),
            floatArrayOf(399f, 578f, 1f),
            floatArrayOf(427f, 546f, 1f),
            floatArrayOf(454f, 508f, 0f),
            floatArrayOf(488f, 468f, -1f),
            floatArrayOf(520f, 427f, -1f),
            floatArrayOf(562f, 389f, 0f),
            floatArrayOf(615f, 374f, 1f),
            floatArrayOf(657f, 406f, 1f),
            floatArrayOf(661f, 472f, 1f),
            floatArrayOf(624f, 538f, 1f),
            floatArrayOf(562f, 579f, 1f),
        )

        private fun clamp01(v: Float): Float = min(1f, max(0f, v))

        private fun easeQuint(v: Float): Float = v * v * v * (v * (v * 6f - 15f) + 10f)

        private fun buildPathD(): Path = Path().apply {
            moveTo(175f, 350f)
            lineTo(222f, 350f)
            cubicTo(292f, 350f, 335f, 394f, 335f, 457.5f)
            cubicTo(335f, 521f, 292f, 565f, 222f, 565f)
            lineTo(175f, 565f)
            close()
        }

        private fun buildPathS(): Path = Path().apply {
            moveTo(525f, 378f)
            cubicTo(515f, 359f, 495f, 350f, 468f, 350f)
            cubicTo(433f, 350f, 410f, 370f, 410f, 400f)
            cubicTo(410f, 435f, 440f, 445f, 470f, 455f)
            cubicTo(508f, 467f, 532f, 482f, 532f, 515f)
            cubicTo(532f, 546f, 505f, 565f, 468f, 565f)
            cubicTo(438f, 565f, 415f, 553f, 405f, 532f)
        }

        private const val SHADER_HEAD = """
precision highp float;
uniform sampler2D T;
uniform vec2 R;
uniform vec3 C, G1, G2;
uniform float t;
vec4 tx(vec2 p){ return texture2D(T, clamp(p / R, 0.0, 1.0)); }
float glow(vec2 p, vec2 c){
  float v = max(0.0, 1.0 - length(p - c * R) / (max(max(R.x, R.y), 1.0) * 0.5));
  return v * v * (3.0 - 2.0 * v);
}
vec3 bg(vec2 p){
  vec3 c = mix(C, G1, 0.75 * glow(p, vec2(0.92 + 0.05 * sin(t * 0.7), 0.20 + 0.04 * cos(t * 0.5))));
  return mix(c, G2, 0.60 * glow(p, vec2(0.06 + 0.05 * cos(t * 0.6), 0.68 + 0.04 * sin(t * 0.8))));
}
"""

        private const val BG_VERTEX = """
attribute vec2 c;
void main(){ gl_Position = vec4(c, 0.0, 1.0); }
"""

        private const val BG_FRAGMENT = SHADER_HEAD + """
uniform float K;
uniform vec3 LLow, LHigh;
void main(){
  vec2 p = vec2(gl_FragCoord.x, R.y - gl_FragCoord.y);
  vec4 m = tx(p);
  vec3 col = bg(p) * (1.0 - 0.42 * m.g);
  col = mix(col, mix(LLow, LHigh, tx(p + vec2(5.0, 6.0) * K).r), m.r);
  col += (fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
  gl_FragColor = vec4(col, 1.0);
}
"""

        private const val RIB_VERTEX = """
attribute vec2 c, n;
attribute vec3 a;
uniform vec2 R, O;
uniform float W;
varying vec2 vn;
varying float vd, vr, vz;
void main(){
  vd = a.x * (a.y * W + 1.5);
  vr = a.y;
  vz = a.z;
  vn = n;
  vec2 p = c + n * vd + O;
  gl_Position = vec4(p.x / R.x * 2.0 - 1.0, 1.0 - p.y / R.y * 2.0, 0.0, 1.0);
}
"""

        private const val RIB_FRAGMENT = SHADER_HEAD + """
uniform float W;
uniform vec3 TintA, TintB, Shad, LHigh;
varying vec2 vn;
varying float vd, vr, vz;
vec3 see(vec2 q, float k){
  return mix(bg(q), mix(LHigh, vec3(0.97, 0.98, 1.0), 0.5), tx(q).r * k);
}
void main(){
  vec2 p = vec2(gl_FragCoord.x, R.y - gl_FragCoord.y);
  vec4 m = tx(p);
  float under = step(vz, 0.0);
  float k = 1.0 - under;
  float d = abs(vd);
  if (W > 1.0) {
    gl_FragColor = vec4(Shad, 0.30 * (1.0 - smoothstep(vr * 0.1, vr * W, d)) * (1.0 - under * m.r));
    return;
  }
  float e = clamp(d / max(vr, 1.0), 0.0, 1.0);
  float sgn = vd >= 0.0 ? 1.0 : -1.0;
  vec2 nn = vn * sgn;
  vec2 o = -nn * e * e * e * e * vr * 1.2;
  vec3 g = vec3(see(p + o * 1.2, k).r, see(p + o, k).g, see(p + o * 0.8, k).b);
  vec3 tint = mix(TintA, TintB, smoothstep(0.25, 0.80, p.x / R.x));
  g = mix(g, tint, 0.30 + 0.12 * m.r * k);
  vec2 L = vec2(-0.5, -0.866);
  float lit = max(dot(nn, L), 0.0);
  float bk = max(dot(nn, -L), 0.0);
  g *= 1.0 - 0.30 * e * e * (1.0 - lit);
  g = mix(g, tint * 0.60, e * e * 0.40 * m.r * k);
  g += smoothstep(0.60, 1.0, e) * (0.14 + 0.80 * lit * lit + 0.50 * bk * bk * bk);
  float spec = (e - 0.45) / 0.14;
  g += 0.55 * lit * exp(-spec * spec);
  g *= 1.0 - 0.50 * m.g * under;
  gl_FragColor = vec4(g, clamp(vr - d + 0.5, 0.0, 1.0) * (1.0 - under * m.r));
}
"""
    }
}
