package com.nulldpi.client.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.nulldpi.client.core.Prefs
import com.nulldpi.client.core.rtl

/**
 * Sarv: a golden cedar leaf pressed into warm paper, with cedar green as the
 * live colour. Light by design, so the orb reads as a lit window instead of a
 * dark button, and the status bar stays easy to read outdoors.
 */
private val SarvLight = lightColorScheme(
    primary = Color(0xFF1D5A3B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCBE5CB),
    onPrimaryContainer = Color(0xFF08351F),
    secondary = Color(0xFF5F875C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E9CE),
    onSecondaryContainer = Color(0xFF233D24),
    tertiary = Color(0xFFA77A3F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF1E4C9),
    onTertiaryContainer = Color(0xFF402D11),
    background = Color(0xFFE8F2DD),
    onBackground = Color(0xFF163325),
    surface = Color(0xFFF5FAED),
    onSurface = Color(0xFF163325),
    surfaceVariant = Color(0xFFDDEBD1),
    onSurfaceVariant = Color(0xFF4C6653),
    outline = Color(0xFFB9CCB4),
    outlineVariant = Color(0xFFD5E4CB),
    error = Color(0xFFA94434),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF8DDD7),
    onErrorContainer = Color(0xFF4A140D)
)

/** Soft display type: the same system face, opened up for a calmer screen. */
private val SarvType = Typography().run {
    copy(
        displaySmall = displaySmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Light,
            letterSpacing = (-0.5).sp
        ),
        headlineSmall = headlineSmall.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp
        ),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
        labelSmall = labelSmall.copy(letterSpacing = 0.7.sp)
    )
}

/** Shared gradients so every screen sits under the same warm sky. */
object Sarv {
    val background = Brush.verticalGradient(
        listOf(Color(0xFFEEF7E4), Color(0xFFE7F2DA), Color(0xFFE0EED2))
    )
    val idle = Color(0xFF2D6344)
    val halo = Brush.radialGradient(
        listOf(Color(0xFF5F875C).copy(alpha = 0.18f), Color.Transparent)
    )
    val glowTop = Brush.radialGradient(
        listOf(Color(0xFFBFDCAF).copy(alpha = 0.24f), Color.Transparent)
    )
    val glowBottom = Brush.radialGradient(
        listOf(Color(0xFF8FB489).copy(alpha = 0.18f), Color.Transparent)
    )
    val card = Brush.verticalGradient(
        listOf(Color(0xFFF8FCF0), Color(0xFFEAF3DE))
    )
}

@Composable
fun SarvTheme(content: @Composable () -> Unit) {
    // A trailing "…" is a bidirectional neutral: it takes the paragraph's
    // direction, so the direction is pinned here rather than left to the
    // Activity configuration, which the text does not always inherit.
    val direction = if (Prefs.language.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(colorScheme = SarvLight, typography = SarvType) {
            ProvideAppTextToolbar(content)
        }
    }
}
