package com.promyth74.armax.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxThemeConfig
import com.promyth74.armax.core.TacticalFontOption
import java.io.File

/**
 * BGMI Tactical Gold default tokens (user-customizable in Settings -> Interface & Theme).
 */
object ArmaxColors {
    val Background = BgmiColors.Obsidian
    val Surface = BgmiColors.GlassPanel
    val SurfaceElevated = Color(0xFF1E222A)
    val CoralPrimary = BgmiColors.BattlegroundGold
    val CrimsonDeep = BgmiColors.HangarHaze
    val GoldAccent = BgmiColors.GoldHighlight
    val DiamondCyan = BgmiColors.RareBlue
    val OnlineGreen = BgmiColors.TokenEmerald
    val TextPrimary = BgmiColors.TextPrimary
    val TextSecondary = BgmiColors.TextSecondary
    val Hairline = BgmiColors.PanelBorder
    val TopographicLine = Color(0xFF1E222B)
}

@Immutable
data class ArmaxPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val crimsonDeep: Color,
    val diamondCyan: Color,
    val tokenGreen: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val hairline: Color,
    val crosshair: Color,
    val hitmarker: Color,
    val headshot: Color,
    val hudOpacity: Float,
)

val DefaultArmaxPalette = ArmaxPalette(
    background = BgmiColors.Obsidian,
    surface = BgmiColors.GlassPanel,
    surfaceElevated = Color(0xFF1E222A),
    primaryAccent = BgmiColors.BattlegroundGold,
    secondaryAccent = BgmiColors.GoldHighlight,
    crimsonDeep = BgmiColors.HangarHaze,
    diamondCyan = BgmiColors.RareBlue,
    tokenGreen = BgmiColors.TokenEmerald,
    textPrimary = BgmiColors.TextPrimary,
    textSecondary = BgmiColors.TextSecondary,
    hairline = BgmiColors.PanelBorder,
    crosshair = BgmiColors.TextPrimary,
    hitmarker = Color.White,
    headshot = BgmiColors.MythicCrimson,
    hudOpacity = 0.88f,
)

val LocalArmaxPalette = staticCompositionLocalOf { DefaultArmaxPalette }
val LocalArmaxThemeConfig = staticCompositionLocalOf { ArmaxThemeConfig() }

fun resolveFontFamily(option: TacticalFontOption, customFontPath: String?): FontFamily {
    if (option == TacticalFontOption.CUSTOM_FILE && !customFontPath.isNullOrBlank()) {
        val file = File(customFontPath)
        if (file.isFile && file.length() > 0L) {
            val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
            if (loaded != null) {
                return FontFamily(loaded)
            }
        }
    }
    return when (option) {
        TacticalFontOption.TACTICAL_SANS -> ArmaxFonts.HudChakra
        TacticalFontOption.MILITARY_MONO -> ArmaxFonts.TechOxanium
        TacticalFontOption.CONDENSED_BOLD -> ArmaxFonts.DisplayTeko
        TacticalFontOption.CYBER_SERIF -> ArmaxFonts.BodyRajdhani
        TacticalFontOption.CUSTOM_FILE -> ArmaxFonts.HudChakra
    }
}

private fun buildTypography(fontFamily: FontFamily): Typography {
    val useCustom = fontFamily != ArmaxFonts.HudChakra
    val displayFamily = if (useCustom) fontFamily else ArmaxFonts.DisplayTeko
    val hudFamily = if (useCustom) fontFamily else ArmaxFonts.HudChakra
    val bodyFamily = if (useCustom) fontFamily else ArmaxFonts.BodyRajdhani
    return Typography(
        displaySmall = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = 2.sp),
        headlineSmall = TextStyle(fontFamily = displayFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 1.6.sp),
        titleMedium = TextStyle(fontFamily = hudFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Medium, fontSize = 10.sp),
        labelMedium = TextStyle(fontFamily = hudFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.8.sp),
    )
}

@Composable
fun ArmaxTheme(
    themeConfig: ArmaxThemeConfig = ArmaxThemeConfig(),
    content: @Composable () -> Unit,
) {
    val palette = remember(themeConfig) {
        val panelTint = Color(themeConfig.panelTintHex)
        ArmaxPalette(
            background = Color(
                red = (panelTint.red * 0.55f).coerceIn(0.03f, 0.25f),
                green = (panelTint.green * 0.55f).coerceIn(0.03f, 0.25f),
                blue = (panelTint.blue * 0.55f).coerceIn(0.04f, 0.28f),
                alpha = 1f,
            ),
            surface = panelTint.copy(alpha = 0.96f),
            surfaceElevated = Color(
                red = (panelTint.red + 0.05f).coerceAtMost(1f),
                green = (panelTint.green + 0.05f).coerceAtMost(1f),
                blue = (panelTint.blue + 0.06f).coerceAtMost(1f),
                alpha = 1f,
            ),
            primaryAccent = Color(themeConfig.primaryAccentHex),
            secondaryAccent = Color(themeConfig.secondaryAccentHex),
            crimsonDeep = Color(themeConfig.primaryAccentHex).copy(alpha = 0.45f),
            diamondCyan = ArmaxColors.DiamondCyan,
            tokenGreen = ArmaxColors.OnlineGreen,
            textPrimary = ArmaxColors.TextPrimary,
            textSecondary = ArmaxColors.TextSecondary,
            hairline = Color(
                red = (panelTint.red + 0.12f).coerceAtMost(1f),
                green = (panelTint.green + 0.12f).coerceAtMost(1f),
                blue = (panelTint.blue + 0.14f).coerceAtMost(1f),
                alpha = 1f,
            ),
            crosshair = Color(themeConfig.crosshairColorHex),
            hitmarker = Color(themeConfig.hitmarkerColorHex),
            headshot = Color(themeConfig.headshotColorHex),
            hudOpacity = themeConfig.hudOpacity.coerceIn(0.25f, 1.0f),
        )
    }

    val fontFamily = remember(themeConfig.fontOption, themeConfig.customFontPath) {
        resolveFontFamily(themeConfig.fontOption, themeConfig.customFontPath)
    }

    val colorScheme = remember(palette) {
        darkColorScheme(
            primary = palette.primaryAccent,
            onPrimary = Color.White,
            secondary = palette.secondaryAccent,
            onSecondary = Color(0xFF111318),
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.hairline,
        )
    }

    val typography = remember(fontFamily) { buildTypography(fontFamily) }

    CompositionLocalProvider(
        LocalArmaxPalette provides palette,
        LocalArmaxThemeConfig provides themeConfig,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
