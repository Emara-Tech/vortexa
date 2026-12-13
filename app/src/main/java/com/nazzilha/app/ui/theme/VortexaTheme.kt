package com.nazzilha.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.nazzilha.app.data.settings.ThemeMode

/**
 * نظام التصميم بتاع Vortexa: "زجاج سائل" داكن (أو فاتح) بتدرّج سماوي/بنفسجي.
 * كل ألوان الواجهة بتيجي من هنا، مفيش لون متكتب جوه الشاشات.
 */
@Immutable
data class VortexaColors(
    val isDark: Boolean,
    val background: Color,
    val backgroundGlowA: Color,
    val backgroundGlowB: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val cyan: Color,
    val purple: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
) {
    val accent: Brush get() = Brush.linearGradient(listOf(cyan, purple))
    val accentBorder: Brush get() = Brush.linearGradient(listOf(cyan.copy(alpha = 0.75f), purple.copy(alpha = 0.75f)))
    val glassBorderBrush: Brush get() = Brush.linearGradient(listOf(glassBorder, glassBorder.copy(alpha = glassBorder.alpha * 0.35f)))
}

private val DarkVortexa = VortexaColors(
    isDark = true,
    background = Color(0xFF0B0E14),
    backgroundGlowA = Color(0xFF0E4C5C),
    backgroundGlowB = Color(0xFF3B1F6E),
    glass = Color(0x1AFFFFFF),
    glassStrong = Color(0x29FFFFFF),
    glassBorder = Color(0x33FFFFFF),
    textPrimary = Color(0xFFF2F5FA),
    textSecondary = Color(0xFFB4BCCB),
    textMuted = Color(0xFF7D879A),
    cyan = Color(0xFF22D3EE),
    purple = Color(0xFFA78BFA),
    onAccent = Color(0xFF061018),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    error = Color(0xFFF87171),
)

private val LightVortexa = VortexaColors(
    isDark = false,
    background = Color(0xFFF3F5FB),
    backgroundGlowA = Color(0xFFB9F1FA),
    backgroundGlowB = Color(0xFFE2D6FF),
    glass = Color(0x99FFFFFF),
    glassStrong = Color(0xCCFFFFFF),
    glassBorder = Color(0x1F1E293B),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF8391A7),
    cyan = Color(0xFF0891B2),
    purple = Color(0xFF7C3AED),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF059669),
    warning = Color(0xFFB45309),
    error = Color(0xFFDC2626),
)

val LocalVortexa = staticCompositionLocalOf { DarkVortexa }

object Vortexa {
    val colors: VortexaColors
        @Composable get() = LocalVortexa.current
}

@Composable
fun VortexaTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val v = if (dark) DarkVortexa else LightVortexa
    // Material 3 بيتظبط على نفس الألوان، عشان أي مكوّن جاهز (حوار، مفتاح، راديو) يطلع متناسق
    val scheme = if (dark) {
        darkColorScheme(
            primary = v.cyan, onPrimary = v.onAccent, secondary = v.purple,
            background = v.background, surface = Color(0xFF151A24), onSurface = v.textPrimary,
            onSurfaceVariant = v.textSecondary, surfaceVariant = Color(0xFF1E2532),
            surfaceContainerHigh = Color(0xFF1A202C), outline = v.glassBorder, error = v.error,
        )
    } else {
        lightColorScheme(
            primary = v.cyan, onPrimary = v.onAccent, secondary = v.purple,
            background = v.background, surface = Color.White, onSurface = v.textPrimary,
            onSurfaceVariant = v.textSecondary, surfaceVariant = Color(0xFFE8ECF4),
            surfaceContainerHigh = Color(0xFFF7F8FC), outline = v.glassBorder, error = v.error,
        )
    }
    CompositionLocalProvider(LocalVortexa provides v) {
        MaterialTheme(colorScheme = scheme, typography = VortexaTypography, content = content)
    }
}
