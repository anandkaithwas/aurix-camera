package com.aurix.camera

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Barlow Semi Condensed: close to the lettering engraved on lens barrels, and narrow enough for a camera screen. */
internal val AurixFont = FontFamily(
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_medium, FontWeight.Normal),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)

/** The iris: the colours a coated lens reflects. Used only for the logo and the shutter button. */
internal val IrisColors = listOf(
    Color(0xFFFFB25E), Color(0xFFFF7A6B), Color(0xFFE85FA6), Color(0xFF9A6BFF), Color(0xFF4F7BFF), Color(0xFF35C2C9)
)

@Immutable
internal data class AurixColors(
    val isDark: Boolean, val chassis: Color, val panel: Color, val raised: Color, val line: Color,
    val text: Color, val muted: Color, val accent: Color, val onAccent: Color, val good: Color, val record: Color
)

private val Dark = AurixColors(
    isDark = true, chassis = Color(0xFF10131C), panel = Color(0xFF1A1F2C), raised = Color(0xFF262D3E), line = Color(0x24FFFFFF),
    text = Color(0xFFF4F1EA), muted = Color(0xFFAEB6C6), accent = Color(0xFFFFB25E), onAccent = Color(0xFF23160A),
    good = Color(0xFF6FDCC8), record = Color(0xFFFF4D57)
)
private val Light = AurixColors(
    isDark = false, chassis = Color(0xFFF1F3F8), panel = Color(0xFFFFFFFF), raised = Color(0xFFE3E7F0), line = Color(0x1F10131C),
    text = Color(0xFF10131C), muted = Color(0xFF576075), accent = Color(0xFFA34E00), onAccent = Color(0xFFFFFFFF),
    good = Color(0xFF00695C), record = Color(0xFFC4212C)
)

private val LocalColors = staticCompositionLocalOf { Dark }

internal object Aurix {
    val colors: AurixColors
        @Composable @ReadOnlyComposable get() = LocalColors.current
}

/** The viewfinder passes dark = true: a bright frame around a picture makes its exposure hard to judge. */
@Composable
internal fun AurixTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) Dark else Light
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, secondary = c.good, background = c.chassis, onBackground = c.text,
        surface = c.panel, onSurface = c.text, surfaceVariant = c.raised, onSurfaceVariant = c.muted, secondaryContainer = c.raised
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, secondary = c.good, background = c.chassis, onBackground = c.text,
        surface = c.panel, onSurface = c.text, surfaceVariant = c.raised, onSurfaceVariant = c.muted, secondaryContainer = c.raised
    )
    val base = Typography()
    val type = base.copy(
        bodyLarge = base.bodyLarge.copy(fontFamily = AurixFont, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified),
        bodyMedium = base.bodyMedium.copy(fontFamily = AurixFont),
        labelLarge = base.labelLarge.copy(fontFamily = AurixFont),
        titleLarge = base.titleLarge.copy(fontFamily = AurixFont)
    )
    CompositionLocalProvider(LocalColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
