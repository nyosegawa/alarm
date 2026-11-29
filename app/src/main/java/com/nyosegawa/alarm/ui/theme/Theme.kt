package com.nyosegawa.alarm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.nyosegawa.alarm.R

/** App palette, including colors that the Material ColorScheme has no slot for. */
@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val outline: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val heroBackground: Color,
    val heroInk: Color,
    val heroMuted: Color,
    val heroAccent: Color,
    val heroOutline: Color,
    val okContainer: Color,
    val onOkContainer: Color,
    val warnContainer: Color,
    val onWarnContainer: Color,
)

val LightAppColors = AppColors(
    background = Color(0xFFEEF1F6),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF10131A),
    muted = Color(0xFF5B6270),
    outline = Color(0xFF8A91A0),
    divider = Color(0xFFE3E7EE),
    accent = Color(0xFFC2410C),
    onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFFFE8DC),
    onAccentContainer = Color(0xFF7C2D12),
    heroBackground = Color(0xFF10131A),
    heroInk = Color(0xFFFFFFFF),
    heroMuted = Color(0xFFC9CED8),
    heroAccent = Color(0xFFFFB38A),
    heroOutline = Color(0xFF5B6270),
    okContainer = Color(0xFFE3F4E8),
    onOkContainer = Color(0xFF1E6B3A),
    warnContainer = Color(0xFFFFE8DC),
    onWarnContainer = Color(0xFF7C2D12),
)

val DarkAppColors = AppColors(
    background = Color(0xFF0E1117),
    surface = Color(0xFF1A1F29),
    ink = Color(0xFFF2F4F8),
    muted = Color(0xFFA7AEBB),
    outline = Color(0xFF6B7280),
    divider = Color(0xFF2A303C),
    accent = Color(0xFFFF8A5B),
    onAccent = Color(0xFF0E1117),
    accentContainer = Color(0xFF4A1F0E),
    onAccentContainer = Color(0xFFFFD2BF),
    heroBackground = Color(0xFF2A303C),
    heroInk = Color(0xFFFFFFFF),
    heroMuted = Color(0xFFC9CED8),
    heroAccent = Color(0xFFFFB38A),
    heroOutline = Color(0xFF6B7280),
    okContainer = Color(0xFF16351F),
    onOkContainer = Color(0xFF8FD6A4),
    warnContainer = Color(0xFF4A1F0E),
    onWarnContainer = Color(0xFFFFD2BF),
)

/** The ringing screen is always dark because it shows over the lock screen. */
val RingingAppColors = DarkAppColors.copy(surface = Color(0xFF1A1F29))

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

val MPlusRounded = FontFamily(
    Font(R.font.mplus_rounded_regular, FontWeight.Normal),
    Font(R.font.mplus_rounded_medium, FontWeight.Medium),
    Font(R.font.mplus_rounded_bold, FontWeight.Bold),
    Font(R.font.mplus_rounded_extrabold, FontWeight.ExtraBold),
)

private fun TextStyle.rounded() = copy(fontFamily = MPlusRounded)

private val AppTypography = Typography().run {
    Typography(
        displayLarge = displayLarge.rounded(),
        displayMedium = displayMedium.rounded(),
        displaySmall = displaySmall.rounded(),
        headlineLarge = headlineLarge.rounded(),
        headlineMedium = headlineMedium.rounded(),
        headlineSmall = headlineSmall.rounded(),
        titleLarge = titleLarge.rounded(),
        titleMedium = titleMedium.rounded(),
        titleSmall = titleSmall.rounded(),
        bodyLarge = bodyLarge.rounded(),
        bodyMedium = bodyMedium.rounded(),
        bodySmall = bodySmall.rounded(),
        labelLarge = labelLarge.rounded(),
        labelMedium = labelMedium.rounded(),
        labelSmall = labelSmall.rounded(),
    )
}

private fun AppColors.toColorScheme(dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        secondaryContainer = accentContainer,
        onSecondaryContainer = onAccentContainer,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = divider,
        onSurfaceVariant = muted,
        surfaceContainerHighest = divider,
        surfaceContainer = surface,
        outline = outline,
        outlineVariant = divider,
    )
} else {
    lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        secondaryContainer = accentContainer,
        onSecondaryContainer = onAccentContainer,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = divider,
        onSurfaceVariant = muted,
        surfaceContainerHighest = divider,
        surfaceContainer = surface,
        outline = outline,
        outlineVariant = divider,
    )
}

@Composable
fun AlarmTheme(
    dark: Boolean = isSystemInDarkTheme(),
    colors: AppColors = if (dark) DarkAppColors else LightAppColors,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(dark),
            typography = AppTypography,
            content = content,
        )
    }
}

object AppTheme {
    val colors: AppColors
        @Composable get() = LocalAppColors.current
}
