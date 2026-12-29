package com.promyth74.armax.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Armax visual system synthesized from the 7 UI reference screenshots:
 * - Matte Obsidian & Slate Charcoal backdrop (topographic lines)
 * - Electric Coral-Crimson (#FF4655) active mode & combat accent
 * - Tactical Amber-Gold (#FFD426) currency & PLAY/STORE highlight
 */
object ArmaxColors {
    val Background = Color(0xFF0E1014)
    val Surface = Color(0xFF161920)
    val SurfaceElevated = Color(0xFF1E222B)
    val CoralPrimary = Color(0xFFFF4655)
    val CrimsonDeep = Color(0xFF8E1324)
    val GoldAccent = Color(0xFFFFD426)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFF9EA6B5)
    val Hairline = Color(0xFF2B313E)
    val TopographicLine = Color(0xFF1E222B)
    val OnlineGreen = Color(0xFF2CE59B)
}

private val ArmaxDarkColorScheme = darkColorScheme(
    primary = ArmaxColors.CoralPrimary,
    onPrimary = Color.White,
    secondary = ArmaxColors.GoldAccent,
    onSecondary = Color(0xFF111318),
    background = ArmaxColors.Background,
    onBackground = ArmaxColors.TextPrimary,
    surface = ArmaxColors.Surface,
    onSurface = ArmaxColors.TextPrimary,
    surfaceVariant = ArmaxColors.SurfaceElevated,
    onSurfaceVariant = ArmaxColors.TextSecondary,
    outline = ArmaxColors.Hairline,
)

@Composable
fun ArmaxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArmaxDarkColorScheme,
        content = content,
    )
}
