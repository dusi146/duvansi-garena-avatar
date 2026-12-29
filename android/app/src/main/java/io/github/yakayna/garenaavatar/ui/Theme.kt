package io.github.yakayna.garenaavatar.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.yakayna.garenaavatar.R

object AppFonts {
    val Display: FontFamily = FontFamily(
        Font(R.font.unbounded_medium, FontWeight.Medium),
    )

    val Body: FontFamily = FontFamily(
        Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
        Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
        Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
        Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
    )
}

@Immutable
data class DuvansiPalette(
    val isDark: Boolean,
    val headerBg: Color,
    val headerGlow1: Color,
    val headerGlow2: Color,
    val litAccent: Color,
    val sheetBg: Color,
    val auroraBlob1: Color,
    val auroraBlob2: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassFillSubtle: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassInnerSheen: Color,
    val primary: Color,
    val primaryEnd: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val fieldBg: Color,
    val error: Color,
    val errorBg: Color,
    val errorText: Color,
    val success: Color,
    val successBg: Color,
    val shadowColor: Color,
    val scrim: Color,
    val divider: Color,
)

// Matches the DUVANSI intro HTML palette seamlessly.
val LightDuvansiPalette = DuvansiPalette(
    isDark = false,
    headerBg = Color(0xFF1D2FD1),
    headerGlow1 = Color(0xFF8445FF),
    headerGlow2 = Color(0xFF00A8FF),
    litAccent = Color(0xFF8FF0FF),
    sheetBg = Color(0xFFEEF1FC),
    auroraBlob1 = Color(0xFF00A8FF).copy(alpha = 0.22f),
    auroraBlob2 = Color(0xFF8445FF).copy(alpha = 0.18f),
    glassFill = Color.White.copy(alpha = 0.68f),
    glassFillStrong = Color.White.copy(alpha = 0.88f),
    glassFillSubtle = Color.White.copy(alpha = 0.50f),
    glassBorderTop = Color.White.copy(alpha = 0.96f),
    glassBorderBottom = Color(0xFFB5C0F0).copy(alpha = 0.42f),
    glassInnerSheen = Color.White.copy(alpha = 0.58f),
    primary = Color(0xFF1D2FD1),
    primaryEnd = Color(0xFF5340EC),
    onPrimary = Color.White,
    textPrimary = Color(0xFF11163F),
    textSecondary = Color(0xFF525A87),
    textTertiary = Color(0xFF7D86B0),
    fieldBg = Color.White.copy(alpha = 0.62f),
    error = Color(0xFFD02F4C),
    errorBg = Color(0xFFFDE9EE).copy(alpha = 0.90f),
    errorText = Color(0xFF8F162E),
    success = Color(0xFF0E9F6E),
    successBg = Color(0xFFE3F9F0).copy(alpha = 0.92f),
    shadowColor = Color(0xFF1D2FD1).copy(alpha = 0.12f),
    scrim = Color(0xFF0D133C).copy(alpha = 0.42f),
    divider = Color(0xFF1D2FD1).copy(alpha = 0.10f),
)

// Soft dark burgundy ("đỏ đô hơi tối") — warm and gentle on the eyes, never harsh black.
val DarkBurgundyPalette = DuvansiPalette(
    isDark = true,
    headerBg = Color(0xFF471324),
    headerGlow1 = Color(0xFFA3264F),
    headerGlow2 = Color(0xFF5F1C46),
    litAccent = Color(0xFFFFB3C7),
    sheetBg = Color(0xFF260F17),
    auroraBlob1 = Color(0xFF9C254B).copy(alpha = 0.34f),
    auroraBlob2 = Color(0xFF632145).copy(alpha = 0.30f),
    glassFill = Color(0xFF4E1F30).copy(alpha = 0.52f),
    glassFillStrong = Color(0xFF3E1725).copy(alpha = 0.92f),
    glassFillSubtle = Color(0xFF61283C).copy(alpha = 0.44f),
    glassBorderTop = Color(0xFFFFD9E4).copy(alpha = 0.30f),
    glassBorderBottom = Color(0xFFFFB3C7).copy(alpha = 0.06f),
    glassInnerSheen = Color(0xFFFFE5EE).copy(alpha = 0.11f),
    primary = Color(0xFFC9446C),
    primaryEnd = Color(0xFF8E2B53),
    onPrimary = Color(0xFFFFF8FA),
    textPrimary = Color(0xFFFBF1F4),
    textSecondary = Color(0xFFCFAAB7),
    textTertiary = Color(0xFF9F7A87),
    fieldBg = Color(0xFF381521).copy(alpha = 0.62f),
    error = Color(0xFFFF93A9),
    errorBg = Color(0xFF61192B).copy(alpha = 0.88f),
    errorText = Color(0xFFFFDCE3),
    success = Color(0xFF6EE7B7),
    successBg = Color(0xFF1A4338).copy(alpha = 0.85f),
    shadowColor = Color(0xFF16040A).copy(alpha = 0.42f),
    scrim = Color(0xFF1A060D).copy(alpha = 0.58f),
    divider = Color(0xFFFFD6E2).copy(alpha = 0.11f),
)

private val LocalDuvansiPalette = staticCompositionLocalOf { LightDuvansiPalette }

object DuvansiTheme {
    val palette: DuvansiPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalDuvansiPalette.current
}

@Composable
fun AvatarTheme(
    isDark: Boolean,
    content: @Composable () -> Unit,
) {
    val target = if (isDark) DarkBurgundyPalette else LightDuvansiPalette
    val animSpec = tween<Color>(durationMillis = 360)

    val headerBg by animateColorAsState(target.headerBg, animSpec, label = "headerBg")
    val headerGlow1 by animateColorAsState(target.headerGlow1, animSpec, label = "headerGlow1")
    val headerGlow2 by animateColorAsState(target.headerGlow2, animSpec, label = "headerGlow2")
    val litAccent by animateColorAsState(target.litAccent, animSpec, label = "litAccent")
    val sheetBg by animateColorAsState(target.sheetBg, animSpec, label = "sheetBg")
    val auroraBlob1 by animateColorAsState(target.auroraBlob1, animSpec, label = "auroraBlob1")
    val auroraBlob2 by animateColorAsState(target.auroraBlob2, animSpec, label = "auroraBlob2")
    val glassFill by animateColorAsState(target.glassFill, animSpec, label = "glassFill")
    val glassFillStrong by animateColorAsState(target.glassFillStrong, animSpec, label = "glassFillStrong")
    val glassFillSubtle by animateColorAsState(target.glassFillSubtle, animSpec, label = "glassFillSubtle")
    val glassBorderTop by animateColorAsState(target.glassBorderTop, animSpec, label = "glassBorderTop")
    val glassBorderBottom by animateColorAsState(target.glassBorderBottom, animSpec, label = "glassBorderBottom")
    val glassInnerSheen by animateColorAsState(target.glassInnerSheen, animSpec, label = "glassInnerSheen")
    val primary by animateColorAsState(target.primary, animSpec, label = "primary")
    val primaryEnd by animateColorAsState(target.primaryEnd, animSpec, label = "primaryEnd")
    val onPrimary by animateColorAsState(target.onPrimary, animSpec, label = "onPrimary")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "textSecondary")
    val textTertiary by animateColorAsState(target.textTertiary, animSpec, label = "textTertiary")
    val fieldBg by animateColorAsState(target.fieldBg, animSpec, label = "fieldBg")
    val error by animateColorAsState(target.error, animSpec, label = "error")
    val errorBg by animateColorAsState(target.errorBg, animSpec, label = "errorBg")
    val errorText by animateColorAsState(target.errorText, animSpec, label = "errorText")
    val success by animateColorAsState(target.success, animSpec, label = "success")
    val successBg by animateColorAsState(target.successBg, animSpec, label = "successBg")
    val shadowColor by animateColorAsState(target.shadowColor, animSpec, label = "shadowColor")
    val scrim by animateColorAsState(target.scrim, animSpec, label = "scrim")
    val divider by animateColorAsState(target.divider, animSpec, label = "divider")

    val animated = DuvansiPalette(
        isDark = isDark,
        headerBg = headerBg,
        headerGlow1 = headerGlow1,
        headerGlow2 = headerGlow2,
        litAccent = litAccent,
        sheetBg = sheetBg,
        auroraBlob1 = auroraBlob1,
        auroraBlob2 = auroraBlob2,
        glassFill = glassFill,
        glassFillStrong = glassFillStrong,
        glassFillSubtle = glassFillSubtle,
        glassBorderTop = glassBorderTop,
        glassBorderBottom = glassBorderBottom,
        glassInnerSheen = glassInnerSheen,
        primary = primary,
        primaryEnd = primaryEnd,
        onPrimary = onPrimary,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textTertiary = textTertiary,
        fieldBg = fieldBg,
        error = error,
        errorBg = errorBg,
        errorText = errorText,
        success = success,
        successBg = successBg,
        shadowColor = shadowColor,
        scrim = scrim,
        divider = divider,
    )

    CompositionLocalProvider(LocalDuvansiPalette provides animated, content = content)
}
