package io.github.yakayna.garenaavatar

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class AppScreen {
    LOGIN,
    CHANGER,
}

data class CaptchaPrompt(
    val handle: Long,
    val image: ImageBitmap,
    val errorCode: String? = null,
)

data class CropSession(
    val previewBitmap: ImageBitmap,
    val sourceWidth: Int,
    val sourceHeight: Int,
)

data class CropResult(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val rotationDegrees: Int,
    val fitMode: Boolean,
    val fitCenterX: Float,
    val fitCenterY: Float,
    val fitWidth: Float,
    val fitHeight: Float,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SecureAccountStore(application)

    var isDark by mutableStateOf(store.loadDarkMode())
        private set

    var showIntro by mutableStateOf(true)
        private set

    var screen by mutableStateOf(AppScreen.LOGIN)
        private set

    var menuVisible by mutableStateOf(false)
        private set

    var savedAccounts by mutableStateOf(store.loadAccounts())
        private set

    var rememberAccount by mutableStateOf(true)
        private set

    var username by mutableStateOf("")
        private set

    var password by mutableStateOf("")
        private set

    var activeAccount by mutableStateOf("")
        private set

    var previewImage by mutableStateOf<ImageBitmap?>(null)
        private set

    var imageReady by mutableStateOf(false)
        private set

    var imageBusy by mutableStateOf(false)
        private set

    var previewCircular by mutableStateOf(true)
        private set

    var cropSession by mutableStateOf<CropSession?>(null)
        private set

    var canRecrop by mutableStateOf(false)
        private set

    var busy by mutableStateOf(false)
        private set

    var errorCode by mutableStateOf<String?>(null)
        private set

    var captcha by mutableStateOf<CaptchaPrompt?>(null)
        private set

    var captchaBusy by mutableStateOf(false)
        private set

    var successVisible by mutableStateOf(false)
        private set

    private var rawImageBytes: ByteArray? = null
    private var cropPreviewBitmap: ImageBitmap? = null
    private var cropPreviewWidth: Int = 0
    private var cropPreviewHeight: Int = 0
    private var imageBytes: ByteArray? = null
    private var sessionHandle: Long = 0L
    private var pendingCaptchaHandle: Long = 0L
    private var sessionPassword: String = ""
    private var pendingAvatarRetry: Boolean = false
    private var pendingLoginAccount: String = ""
    private var pendingLoginPassword: String = ""

    fun onIntroComplete() {
        showIntro = false
    }

    fun setDarkMode(dark: Boolean) {
        if (isDark == dark) return
        isDark = dark
        store.saveDarkMode(dark)
    }

    fun openMenu() {
        menuVisible = true
    }

    fun closeMenu() {
        menuVisible = false
    }

    fun toggleRememberAccount() {
        if (busy) return
        rememberAccount = !rememberAccount
    }

    fun togglePreviewShape() {
        previewCircular = !previewCircular
    }

    fun onUsernameChange(value: String) {
        if (busy) return
        username = value
        if (errorCode != null) errorCode = null
    }

    fun onPasswordChange(value: String) {
        if (busy) return
        password = value
        if (errorCode != null) errorCode = null
    }

    fun fillSavedAccount(account: SavedAccount) {
        if (busy) return
        username = account.username
        password = account.password
        errorCode = null
    }

    fun loginWithSavedAccount(account: SavedAccount) {
        if (busy) return
        username = account.username
        password = account.password
        errorCode = null
        submitLogin()
    }

    fun removeSavedAccount(account: SavedAccount) {
        if (busy) return
        savedAccounts = store.removeAccount(account.username)
    }

    fun reportPickerError() {
        if (!busy) errorCode = "image_picker_unavailable"
    }

    fun onImagePicked(uri: Uri) {
        if (busy || imageBusy) return
        imageBusy = true
        errorCode = null
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { loadRawForCrop(uri) }
            imageBusy = false
            when (loaded) {
                is RawLoadResult.Ready -> {
                    rawImageBytes = loaded.raw
                    cropPreviewBitmap = loaded.preview
                    cropPreviewWidth = loaded.previewWidth
                    cropPreviewHeight = loaded.previewHeight
                    canRecrop = true
                    cropSession = CropSession(
                        previewBitmap = loaded.preview,
                        sourceWidth = loaded.previewWidth,
                        sourceHeight = loaded.previewHeight,
                    )
                }
                is RawLoadResult.Failed -> {
                    errorCode = loaded.code
                }
            }
        }
    }

    fun reopenCrop() {
        if (busy || imageBusy) return
        val preview = cropPreviewBitmap ?: return
        if (rawImageBytes == null || cropPreviewWidth <= 0 || cropPreviewHeight <= 0) return
        errorCode = null
        cropSession = CropSession(
            previewBitmap = preview,
            sourceWidth = cropPreviewWidth,
            sourceHeight = cropPreviewHeight,
        )
    }

    fun dismissCrop() {
        cropSession = null
    }

    fun confirmCrop(result: CropResult) {
        val raw = rawImageBytes ?: run {
            cropSession = null
            return
        }
        cropSession = null
        imageBusy = true
        errorCode = null
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) { renderCroppedAvatar(raw, result) }
            when (outcome) {
                is ImageLoadResult.Ready -> {
                    imageBytes = outcome.bytes
                    previewImage = outcome.preview
                    imageReady = true
                    errorCode = null
                }
                is ImageLoadResult.Failed -> {
                    errorCode = outcome.code
                }
            }
            imageBusy = false
        }
    }

    fun submitLogin() {
        if (busy) return
        val account = username.trim()
        val pass = password
        if (account.isEmpty()) {
            errorCode = "missing_username"
            return
        }
        if (pass.isEmpty()) {
            errorCode = "missing_password"
            return
        }

        errorCode = null
        busy = true
        pendingAvatarRetry = false
        pendingLoginAccount = account
        pendingLoginPassword = pass

        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) {
                safeNativeCall { Native.login(account, pass) }
            }
            handleLoginResponse(json, fromCaptcha = false)
        }
    }

    fun submitAvatar() {
        if (busy || imageBusy) return
        val image = imageBytes
        if (image == null || !imageReady) {
            errorCode = "missing_image"
            return
        }
        val handle = sessionHandle
        val model = Build.MODEL.ifBlank { "Android" }

        errorCode = null
        busy = true
        pendingAvatarRetry = false

        viewModelScope.launch {
            var updatedHandle = handle
            val resultJson = withContext(Dispatchers.IO) {
                if (handle > 0L) {
                    val first = safeNativeCall {
                        Native.changeAvatarSession(handle, image, model)
                    }
                    val firstParsed = parseResponse(first)
                    if (firstParsed.ok || !shouldRelogin(firstParsed.code) || sessionPassword.isEmpty()) {
                        first
                    } else {
                        // Silently re-authenticate once if Garena closed the idle GXX socket.
                        val relogin = safeNativeCall {
                            Native.login(activeAccount, sessionPassword)
                        }
                        val reloginParsed = parseResponse(relogin)
                        if (reloginParsed.ok && reloginParsed.handle > 0L) {
                            updatedHandle = reloginParsed.handle
                            safeNativeCall {
                                Native.changeAvatarSession(reloginParsed.handle, image, model)
                            }
                        } else {
                            relogin
                        }
                    }
                } else if (activeAccount.isNotEmpty() && sessionPassword.isNotEmpty()) {
                    val relogin = safeNativeCall { Native.login(activeAccount, sessionPassword) }
                    val reloginParsed = parseResponse(relogin)
                    if (reloginParsed.ok && reloginParsed.handle > 0L) {
                        updatedHandle = reloginParsed.handle
                        safeNativeCall {
                            Native.changeAvatarSession(reloginParsed.handle, image, model)
                        }
                    } else {
                        relogin
                    }
                } else {
                    INTERNAL_NOT_LOGGED_IN_JSON
                }
            }

            sessionHandle = updatedHandle
            val parsed = parseResponse(resultJson)
            if (parsed.ok && parsed.code == "done") {
                if (parsed.handle > 0L) sessionHandle = parsed.handle
                busy = false
                errorCode = null
                successVisible = true
                return@launch
            }

            if (parsed.code == "captcha_required" && parsed.handle > 0L && parsed.captchaBase64 != null) {
                val bmp = decodeBase64Bitmap(parsed.captchaBase64)
                if (bmp != null) {
                    pendingCaptchaHandle = parsed.handle
                    pendingAvatarRetry = true
                    busy = true
                    captcha = CaptchaPrompt(
                        handle = parsed.handle,
                        image = bmp.asImageBitmap(),
                        errorCode = null,
                    )
                    return@launch
                }
            }

            busy = false
            errorCode = parsed.code.ifBlank { "internal_error" }
            if (parsed.code == "not_logged_in" || parsed.code == "invalid_state") {
                sessionHandle = 0L
            }
        }
    }

    fun submitCaptcha(answer: String) {
        val prompt = captcha ?: return
        if (captchaBusy) return
        val trimmed = answer.trim()
        if (trimmed.isEmpty()) {
            captcha = prompt.copy(errorCode = "captcha_empty")
            return
        }
        captchaBusy = true
        captcha = prompt.copy(errorCode = null)
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) {
                safeNativeCall { Native.continueCaptcha(prompt.handle, trimmed) }
            }
            captchaBusy = false
            if (pendingAvatarRetry) {
                handleRetryAvatarAfterCaptcha(json)
            } else {
                handleLoginResponse(json, fromCaptcha = true)
            }
        }
    }

    fun clearCaptchaInputError() {
        val prompt = captcha ?: return
        if (prompt.errorCode == "captcha_empty") {
            captcha = prompt.copy(errorCode = null)
        }
    }

    fun cancelCaptcha() {
        if (captchaBusy) return
        val handle = captcha?.handle ?: pendingCaptchaHandle
        captcha = null
        pendingCaptchaHandle = 0L
        pendingAvatarRetry = false
        busy = false
        captchaBusy = false
        errorCode = null
        if (handle > 0L && handle != sessionHandle) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { Native.cancel(handle) }
            }
        }
    }

    fun logout() {
        menuVisible = false
        val handle = sessionHandle
        val pending = pendingCaptchaHandle
        sessionHandle = 0L
        pendingCaptchaHandle = 0L
        pendingAvatarRetry = false
        activeAccount = ""
        sessionPassword = ""
        password = ""
        previewImage = null
        imageBytes = null
        rawImageBytes = null
        cropPreviewBitmap = null
        cropPreviewWidth = 0
        cropPreviewHeight = 0
        cropSession = null
        canRecrop = false
        imageReady = false
        errorCode = null
        busy = false
        captcha = null
        captchaBusy = false
        successVisible = false
        screen = AppScreen.LOGIN

        viewModelScope.launch(Dispatchers.IO) {
            if (handle > 0L) runCatching { Native.logout(handle) }
            if (pending > 0L && pending != handle) runCatching { Native.cancel(pending) }
        }
    }

    fun dismissSuccess() {
        successVisible = false
    }

    private fun handleLoginResponse(json: String, fromCaptcha: Boolean) {
        val parsed = parseResponse(json)
        if (parsed.ok && parsed.handle > 0L) {
            val loggedAccount = pendingLoginAccount.ifBlank { username.trim() }
            val loggedPass = pendingLoginPassword.ifEmpty { password }

            if (sessionHandle > 0L && sessionHandle != parsed.handle) {
                val oldHandle = sessionHandle
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { Native.logout(oldHandle) }
                }
            }
            sessionHandle = parsed.handle
            activeAccount = loggedAccount
            sessionPassword = loggedPass
            if (rememberAccount) {
                savedAccounts = store.saveAccount(loggedAccount, loggedPass)
            }
            pendingLoginAccount = ""
            pendingLoginPassword = ""
            pendingCaptchaHandle = 0L
            captcha = null
            captchaBusy = false
            busy = false
            errorCode = null
            password = ""
            screen = AppScreen.CHANGER
            return
        }

        if (parsed.code == "captcha_required" && parsed.handle > 0L && parsed.captchaBase64 != null) {
            val captchaBitmap = decodeBase64Bitmap(parsed.captchaBase64)
            if (captchaBitmap != null) {
                pendingCaptchaHandle = parsed.handle
                busy = true
                captcha = CaptchaPrompt(
                    handle = parsed.handle,
                    image = captchaBitmap.asImageBitmap(),
                    errorCode = if (fromCaptcha) "captcha_wrong" else null,
                )
                return
            }
        }

        pendingCaptchaHandle = 0L
        pendingLoginAccount = ""
        pendingLoginPassword = ""
        captcha = null
        busy = false
        captchaBusy = false
        errorCode = if (parsed.code == "captcha_required" && parsed.captchaBase64 != null) {
            "captcha_fetch_failed"
        } else {
            parsed.code.ifBlank { "internal_error" }
        }
    }

    private fun handleRetryAvatarAfterCaptcha(json: String) {
        val parsed = parseResponse(json)
        if (parsed.ok && parsed.handle > 0L) {
            sessionHandle = parsed.handle
            pendingCaptchaHandle = 0L
            pendingAvatarRetry = false
            captcha = null
            captchaBusy = false
            busy = false
            submitAvatar()
            return
        }
        if (parsed.code == "captcha_required" && parsed.handle > 0L && parsed.captchaBase64 != null) {
            val bmp = decodeBase64Bitmap(parsed.captchaBase64)
            if (bmp != null) {
                pendingCaptchaHandle = parsed.handle
                captcha = CaptchaPrompt(
                    handle = parsed.handle,
                    image = bmp.asImageBitmap(),
                    errorCode = "captcha_wrong",
                )
                return
            }
        }
        pendingCaptchaHandle = 0L
        pendingAvatarRetry = false
        captcha = null
        captchaBusy = false
        busy = false
        errorCode = parsed.code.ifBlank { "internal_error" }
    }

    private fun shouldRelogin(code: String): Boolean =
        code == "invalid_state" || code == "not_logged_in" || code == "network_error"

    override fun onCleared() {
        val handle = sessionHandle
        val pending = pendingCaptchaHandle
        sessionHandle = 0L
        pendingCaptchaHandle = 0L
        sessionPassword = ""
        if (handle > 0L) runCatching { Native.logout(handle) }
        if (pending > 0L && pending != handle) runCatching { Native.cancel(pending) }
        super.onCleared()
    }

    private fun loadRawForCrop(uri: Uri): RawLoadResult {
        val raw = try {
            readImageBytes(uri)
        } catch (_: ImageTooLargeException) {
            return RawLoadResult.Failed("image_too_large")
        } catch (_: IOException) {
            return RawLoadResult.Failed("image_unreadable")
        } catch (_: SecurityException) {
            return RawLoadResult.Failed("image_unreadable")
        } catch (_: Exception) {
            return RawLoadResult.Failed("image_unreadable")
        }

        val bitmap = decodePreviewBitmap(raw, maxDim = 1600)
            ?: return RawLoadResult.Failed("image_loading")
        return RawLoadResult.Ready(
            raw = raw,
            preview = bitmap.asImageBitmap(),
            previewWidth = bitmap.width,
            previewHeight = bitmap.height,
        )
    }

    private fun renderCroppedAvatar(raw: ByteArray, crop: CropResult): ImageLoadResult {
        val prepared = try {
            if (crop.fitMode) {
                val fitted = renderFitCanvasWithAndroid(raw, crop)
                    ?: return ImageLoadResult.Failed("image_loading")
                Native.prepareImageCropped(fitted, 0f, 0f, 1f, 1f, 0, true)
            } else {
                try {
                    // Single-pass crop straight from the original full-resolution bytes
                    // using Lanczos3 + gentle edge-aware unsharp + lossless PNG.
                    Native.prepareImageCropped(
                        raw,
                        crop.x,
                        crop.y,
                        crop.w,
                        crop.h,
                        crop.rotationDegrees,
                        true,
                    )
                } catch (first: IllegalArgumentException) {
                    // Fallback for HEIC/HEIF or >48MP images decoded via Android ImageDecoder.
                    val fallback = cropFillWithAndroid(raw, crop) ?: throw first
                    Native.prepareImageCropped(fallback, 0f, 0f, 1f, 1f, 0, true)
                }
            }
        } catch (_: IllegalArgumentException) {
            return ImageLoadResult.Failed("image_loading")
        } catch (_: RuntimeException) {
            return ImageLoadResult.Failed("internal_error")
        } catch (_: UnsatisfiedLinkError) {
            return ImageLoadResult.Failed("internal_error")
        }

        val bitmap = try {
            BitmapFactory.decodeByteArray(prepared, 0, prepared.size)
        } catch (_: OutOfMemoryError) {
            null
        }
        if (bitmap == null) return ImageLoadResult.Failed("image_loading")
        return ImageLoadResult.Ready(prepared, bitmap.asImageBitmap())
    }

    private fun decodePreviewBitmap(raw: ByteArray, maxDim: Int): Bitmap? {
        return try {
            val source = ImageDecoder.createSource(ByteBuffer.wrap(raw))
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                if (width > 0 && height > 0) {
                    val largest = max(width, height)
                    if (largest > maxDim) {
                        val scale = maxDim.toFloat() / largest
                        decoder.setTargetSize(
                            max(1, (width * scale).roundToInt()),
                            max(1, (height * scale).roundToInt()),
                        )
                    }
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val turns = ((degrees % 360) + 360) % 360
        if (turns == 0) return source
        val matrix = Matrix().apply { postRotate(turns.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source) source.recycle()
        return rotated
    }

    private fun cropFillWithAndroid(raw: ByteArray, crop: CropResult): ByteArray? {
        return try {
            val decoded = decodePreviewBitmap(raw, maxDim = 4096) ?: return null
            val oriented = rotateBitmap(decoded, crop.rotationDegrees)
            val cw = (crop.w.coerceIn(0.01f, 1f) * oriented.width).roundToInt().coerceIn(1, oriented.width)
            val ch = (crop.h.coerceIn(0.01f, 1f) * oriented.height).roundToInt().coerceIn(1, oriented.height)
            val maxLeft = max(0, oriented.width - cw)
            val maxTop = max(0, oriented.height - ch)
            val left = (crop.x.coerceIn(0f, 1f) * oriented.width).roundToInt().coerceIn(0, maxLeft)
            val top = (crop.y.coerceIn(0f, 1f) * oriented.height).roundToInt().coerceIn(0, maxTop)

            // Supersample at 1024px so Rust Lanczos3 downsamples to a razor-sharp 512px PNG.
            val outSize = if (max(cw, ch) >= 1024) 1024 else max(cw, ch).coerceAtLeast(512)
            val output = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(
                oriented,
                Rect(left, top, left + cw, top + ch),
                Rect(0, 0, outSize, outSize),
                paint,
            )
            oriented.recycle()
            val stream = ByteArrayOutputStream()
            output.compress(Bitmap.CompressFormat.PNG, 100, stream)
            output.recycle()
            stream.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun renderFitCanvasWithAndroid(raw: ByteArray, crop: CropResult): ByteArray? {
        return try {
            val decoded = decodePreviewBitmap(raw, maxDim = 2048) ?: return null
            val oriented = rotateBitmap(decoded, crop.rotationDegrees)
            val outSize = 1024
            val output = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            // Soft blurred backdrop created via clean downscale/upscale pass (works on API 28+).
            val side = min(oriented.width, oriented.height)
            val bgLeft = (oriented.width - side) / 2
            val bgTop = (oriented.height - side) / 2
            val tiny = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            val tinyCanvas = Canvas(tiny)
            tinyCanvas.drawBitmap(
                oriented,
                Rect(bgLeft, bgTop, bgLeft + side, bgTop + side),
                Rect(0, 0, 32, 32),
                paint,
            )
            canvas.drawBitmap(tiny, null, Rect(0, 0, outSize, outSize), paint)
            tiny.recycle()
            // Subtle dim veil keeps the sharp foreground photo popping cleanly.
            canvas.drawColor(android.graphics.Color.argb(48, 0, 0, 0))

            // Draw the full crisp oriented photo at the user's exact framed rect.
            val dstW = (crop.fitWidth * outSize).coerceAtLeast(1f)
            val dstH = (crop.fitHeight * outSize).coerceAtLeast(1f)
            val cx = crop.fitCenterX * outSize
            val cy = crop.fitCenterY * outSize
            val dstRect = RectF(cx - dstW / 2f, cy - dstH / 2f, cx + dstW / 2f, cy + dstH / 2f)
            canvas.drawBitmap(oriented, null, dstRect, paint)
            oriented.recycle()

            val stream = ByteArrayOutputStream()
            output.compress(Bitmap.CompressFormat.PNG, 100, stream)
            output.recycle()
            stream.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun readImageBytes(uri: Uri): ByteArray {
        val resolver = getApplication<Application>().contentResolver
        val input = resolver.openInputStream(uri) ?: throw IOException("empty stream")
        input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_IMAGE_BYTES) throw ImageTooLargeException()
                output.write(buffer, 0, read)
            }
            if (total == 0) throw IOException("empty image")
            return output.toByteArray()
        }
    }

    private fun parseResponse(json: String): ParsedResponse {
        return try {
            val obj = JSONObject(json)
            ParsedResponse(
                ok = obj.optBoolean("ok", false),
                code = obj.optString("code", "internal_error"),
                handle = obj.optLong("handle", 0L),
                captchaBase64 = if (obj.has("captcha_image")) obj.optString("captcha_image") else null,
            )
        } catch (_: Exception) {
            ParsedResponse(ok = false, code = "internal_error", handle = 0L, captchaBase64 = null)
        }
    }

    private fun decodeBase64Bitmap(value: String): Bitmap? {
        return try {
            val bytes = Base64.decode(value, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun safeNativeCall(block: () -> String?): String {
        return try {
            block() ?: INTERNAL_ERROR_JSON
        } catch (_: Throwable) {
            INTERNAL_ERROR_JSON
        }
    }

    private data class ParsedResponse(
        val ok: Boolean,
        val code: String,
        val handle: Long,
        val captchaBase64: String?,
    )

    private sealed interface RawLoadResult {
        data class Ready(
            val raw: ByteArray,
            val preview: ImageBitmap,
            val previewWidth: Int,
            val previewHeight: Int,
        ) : RawLoadResult
        data class Failed(val code: String) : RawLoadResult
    }

    private sealed interface ImageLoadResult {
        data class Ready(val bytes: ByteArray, val preview: ImageBitmap) : ImageLoadResult
        data class Failed(val code: String) : ImageLoadResult
    }

    private class ImageTooLargeException : Exception()

    private companion object {
        const val MAX_IMAGE_BYTES = 32 * 1024 * 1024
        const val INTERNAL_ERROR_JSON = "{\"ok\":false,\"code\":\"internal_error\"}"
        const val INTERNAL_NOT_LOGGED_IN_JSON = "{\"ok\":false,\"code\":\"not_logged_in\"}"
    }
}
