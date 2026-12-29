package com.promyth74.armax.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.ui.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * Authentic BGMI (Battlegrounds Mobile India) Tactical Gold color tokens.
 */
object BgmiColors {
    val Obsidian = Color(0xFF090907)
    val HangarHaze = Color(0xFF2A1F0D)
    val GlassPanel = Color(0xFF14171D)
    val PanelBorder = Color(0xFF2E3540)
    val GoldHighlight = Color(0xFFFFDE40)
    val BattlegroundGold = Color(0xFFEBB014)
    val HarvestAmber = Color(0xFFDE8D00)
    val GoldBevelShadow = Color(0xFF9C4100)
    val TextPrimary = Color(0xFFF4F6F8)
    val TextSecondary = Color(0xFF9BA3B0)
    val RareBlue = Color(0xFF29B6F6)
    val EpicPurple = Color(0xFFAB47BC)
    val LegendaryPink = Color(0xFFEC407A)
    val MythicCrimson = Color(0xFFE53935)
    val BoostOrange = Color(0xFFFF9800)
    val TokenEmerald = Color(0xFF2CE59B)

    val GoldCtaGradient = Brush.verticalGradient(
        listOf(GoldHighlight, BattlegroundGold, HarvestAmber),
    )
}

/**
 * Bundled offline tactical Google Fonts (zero plain Roboto!).
 */
object ArmaxFonts {
    val DisplayTeko: FontFamily = FontFamily(
        Font(R.font.teko_semibold, FontWeight.SemiBold),
        Font(R.font.teko_bold, FontWeight.Bold),
        Font(R.font.teko_bold, FontWeight.Black),
    )
    val HudChakra: FontFamily = FontFamily(
        Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
        Font(R.font.chakra_petch_bold, FontWeight.Bold),
        Font(R.font.chakra_petch_bold, FontWeight.Black),
    )
    val TechOxanium: FontFamily = FontFamily(
        Font(R.font.oxanium_bold, FontWeight.Bold),
        Font(R.font.oxanium_bold, FontWeight.Black),
    )
    val BodyRajdhani: FontFamily = FontFamily(
        Font(R.font.rajdhani_semibold, FontWeight.Normal),
        Font(R.font.rajdhani_semibold, FontWeight.Medium),
        Font(R.font.rajdhani_semibold, FontWeight.SemiBold),
        Font(R.font.rajdhani_semibold, FontWeight.Bold),
    )
}

/**
 * 45-degree chamfered military-tactical polygon shape replacing generic rounded boxes.
 */
class ChamferedTacticalShape(private val cut: Dp = 8.dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val c = with(density) { cut.toPx() }.coerceAtMost(minOf(size.width, size.height) * 0.45f)
        val path = Path().apply {
            moveTo(c, 0f)
            lineTo(size.width - c, 0f)
            lineTo(size.width, c)
            lineTo(size.width, size.height - c)
            lineTo(size.width - c, size.height)
            lineTo(c, size.height)
            lineTo(0f, size.height - c)
            lineTo(0f, c)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Procedural tactical gunmetal surface texture with faint diagonal carbon-fiber hatching,
 * subtle top specular edge highlight, and optional BGMI gold corner reticle brackets.
 */
fun Modifier.tacticalGlassPanel(
    cut: Dp = 6.dp,
    alpha: Float = 0.78f,
    activeGoldCorners: Boolean = false,
    borderColor: Color = BgmiColors.PanelBorder,
): Modifier = this
    .clip(ChamferedTacticalShape(cut))
    .background(
        Brush.verticalGradient(
            listOf(
                Color(0xFF1A1E26).copy(alpha = alpha),
                BgmiColors.GlassPanel.copy(alpha = alpha),
                BgmiColors.Obsidian.copy(alpha = (alpha + 0.08f).coerceAtMost(0.95f)),
            ),
        ),
    )
    .drawBehind {
        // Subtle diagonal carbon-fiber sheen lines
        val step = 14f
        var x = -size.height
        val lineCol = Color.White.copy(alpha = 0.025f)
        while (x < size.width + size.height) {
            drawLine(lineCol, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 1f)
            x += step
        }
        // Crisp 1px top specular highlight
        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(0f, 1f),
            end = Offset(size.width, 1f),
            strokeWidth = 1.2f,
        )
        // Optional gold corner reticle brackets ┌ ┐ └ ┘
        if (activeGoldCorners) {
            val g = BgmiColors.BattlegroundGold
            val arm = 12f
            val t = 2.2f
            drawLine(g, Offset(0f, 0f), Offset(arm, 0f), t)
            drawLine(g, Offset(0f, 0f), Offset(0f, arm), t)
            drawLine(g, Offset(size.width - arm, 0f), Offset(size.width, 0f), t)
            drawLine(g, Offset(size.width, 0f), Offset(size.width, arm), t)
            drawLine(g, Offset(0f, size.height), Offset(arm, size.height), t)
            drawLine(g, Offset(0f, size.height - arm), Offset(0f, size.height), t)
            drawLine(g, Offset(size.width - arm, size.height), Offset(size.width, size.height), t)
            drawLine(g, Offset(size.width, size.height - arm), Offset(size.width, size.height), t)
        }
    }
    .border(1.dp, borderColor, ChamferedTacticalShape(cut))

/**
 * Full-bleed atmospheric BGMI Hangar backdrop (#090907 Obsidian + warm #2A1F0D spotlight haze,
 * subtle volumetric shafts, faint scanlines, and slow floating dust motes).
 */
@Composable
fun BgmiHangarBackdrop(
    modifier: Modifier = Modifier,
) {
    val anim = rememberInfiniteTransition(label = "hangar_dust")
    val phase by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "dust_phase",
    )

    Canvas(modifier = modifier.background(BgmiColors.Obsidian)) {
        val w = size.width
        val h = size.height

        // Warm hangar center spotlight haze behind 3D weapon stage
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BgmiColors.HangarHaze.copy(alpha = 0.52f),
                    BgmiColors.BattlegroundGold.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.48f, h * 0.48f),
                radius = maxOf(w, h) * 0.46f,
            ),
            center = Offset(w * 0.48f, h * 0.48f),
            radius = maxOf(w, h) * 0.46f,
        )

        // Subtle cool steel counter-rim from top-right
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1A2838).copy(alpha = 0.35f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.14f),
                radius = maxOf(w, h) * 0.36f,
            ),
            center = Offset(w * 0.88f, h * 0.14f),
            radius = maxOf(w, h) * 0.36f,
        )

        // Diagonal volumetric light beam
        val beamPath = Path().apply {
            moveTo(w * 0.34f, 0f)
            lineTo(w * 0.62f, 0f)
            lineTo(w * 0.78f, h)
            lineTo(w * 0.24f, h)
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.verticalGradient(
                listOf(
                    BgmiColors.GoldHighlight.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
            ),
        )

        // Subtle horizontal hangar floor grid perspective
        val horizonY = h * 0.74f
        drawLine(BgmiColors.BattlegroundGold.copy(alpha = 0.16f), Offset(0f, horizonY), Offset(w, horizonY), 1f)
        for (i in 0..4) {
            val y = horizonY + i * ((h - horizonY) / 4f)
            drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, y), Offset(w, y), 1f)
        }

        // Faint HUD scanlines
        var sy = 0f
        while (sy < h) {
            drawLine(Color.Black.copy(alpha = 0.08f), Offset(0f, sy), Offset(w, sy), 1f)
            sy += 6f
        }

        // Subtle floating golden hangar dust motes
        for (i in 0..14) {
            val seed = i * 73.17f
            val x = ((seed * 19f + phase * 40f * (if (i % 2 == 0) 1f else -1f)) % w + w) % w
            val y = ((seed * 11f - phase * h * 0.35f) % h + h) % h
            val r = 1.4f + (i % 3) * 0.8f
            val a = 0.12f + 0.16f * sin((phase * 2f * Math.PI + i).toDouble()).toFloat().coerceAtLeast(0f)
            drawCircle(BgmiColors.GoldHighlight.copy(alpha = a), r, Offset(x, y))
        }
    }
}

/**
 * Iconic Battleground Gold primary CTA button (START / DEPLOY / SAVE / CLAIM):
 * - Vertical metallic gradient (#FFDE40 -> #EBB014 -> #DE8D00)
 * - #9C4100 bottom bevel shadow
 * - Animated diagonal sheen sweep
 * - Spring press-down scale (0.93f) + micro-haptic tick
 * - Crisp dark #090907 bold uppercase Teko typography
 */
@Composable
fun BgmiPrimaryCtaButton(
    text: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.55f),
        label = "cta_scale",
    )
    val sheenAnim = rememberInfiniteTransition(label = "cta_sheen")
    val sheenX by sheenAnim.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "sheen_pos",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ChamferedTacticalShape(6.dp))
            .background(BgmiColors.GoldBevelShadow)
            .padding(bottom = 3.dp)
            .clip(ChamferedTacticalShape(6.dp))
            .background(BgmiColors.GoldCtaGradient)
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        // Animated diagonal specular sheen sweep
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width * sheenX
            val sweepW = size.width * 0.16f
            val path = Path().apply {
                moveTo(sx, 0f)
                lineTo(sx + sweepW, 0f)
                lineTo(sx + sweepW - size.height * 0.4f, size.height)
                lineTo(sx - size.height * 0.4f, size.height)
                close()
            }
            drawPath(path, color = Color.White.copy(alpha = 0.24f))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = BgmiColors.Obsidian.copy(alpha = 0.80f),
                    fontFamily = ArmaxFonts.HudChakra,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    maxLines = 1,
                )
            }
            Text(
                text = text,
                color = BgmiColors.Obsidian,
                fontFamily = ArmaxFonts.DisplayTeko,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                maxLines = 1,
            )
        }
    }
}

/**
 * Strictly horizontal, non-wrapping currency pill with custom vector coin / diamond / token glyph.
 */
@Composable
fun BgmiCurrencyPill(
    code: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .widthIn(min = 58.dp)
            .clip(ChamferedTacticalShape(4.dp))
            .background(BgmiColors.Obsidian.copy(alpha = 0.76f))
            .border(1.dp, accent.copy(alpha = 0.55f), ChamferedTacticalShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(modifier = Modifier.size(12.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            when (code) {
                "AC" -> {
                    drawCircle(accent, radius = r, center = c)
                    drawCircle(BgmiColors.Obsidian.copy(alpha = 0.35f), radius = r * 0.58f, center = c, style = Stroke(1.3f))
                }
                "AD" -> {
                    val p = Path().apply {
                        moveTo(c.x, 0f)
                        lineTo(size.width, c.y)
                        lineTo(c.x, size.height)
                        lineTo(0f, c.y)
                        close()
                    }
                    drawPath(p, color = accent)
                }
                else -> {
                    val p = Path().apply {
                        for (i in 0 until 6) {
                            val ang = Math.toRadians((i * 60.0) - 30.0)
                            val px = c.x + (cos(ang) * r).toFloat()
                            val py = c.y + (sin(ang) * r).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(p, color = accent)
                }
            }
        }
        Text(
            text = value,
            color = BgmiColors.TextPrimary,
            fontFamily = ArmaxFonts.HudChakra,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
