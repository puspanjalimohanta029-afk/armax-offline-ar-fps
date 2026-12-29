package com.promyth74.armax.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.ui.theme.ArmaxFonts
import com.promyth74.armax.ui.theme.BgmiColors
import com.promyth74.armax.ui.theme.ChamferedTacticalShape
import com.promyth74.armax.vision.ScopeZoomTier

enum class BgmiHudIconType { ADS, RELOAD, HEAL, CHAT, PTT, HOLD_BREATH, LOOT }

/**
 * Iconic BGMI translucent circular Fire button with crisp bullet-cluster vector icon
 * and live radial #EBB014 Battleground Gold ammo depletion ring.
 */
@Composable
fun BgmiFireButton(
    ammoFraction: Float,
    size: Dp = 76.dp,
    opacity: Float = 0.88f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.52f),
        label = "fire_scale",
    )
    val ringColor = when {
        pressed -> BgmiColors.GoldHighlight
        ammoFraction < 0.25f -> BgmiColors.MythicCrimson
        else -> BgmiColors.BattlegroundGold
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = opacity
            }
            .clip(CircleShape)
            .background(
                if (pressed) BgmiColors.BattlegroundGold.copy(alpha = 0.34f)
                else BgmiColors.Obsidian.copy(alpha = 0.44f),
            )
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val strokeOuter = 3.dp.toPx()
            // Frosted tactical white rim
            drawCircle(
                color = BgmiColors.TextPrimary.copy(alpha = 0.72f),
                style = Stroke(width = 1.6.dp.toPx()),
            )
            // Radial ammo depletion arc
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * ammoFraction.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
            )
            // Crisp bullet-cluster vector icon inside
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val iconCol = if (pressed) BgmiColors.GoldHighlight else BgmiColors.TextPrimary
            val offsets = listOf(-11f to 4f, 0f to -3f, 11f to 4f)
            offsets.forEach { (ox, oy) ->
                val bx = cx + ox * density * 0.52f
                val by = cy + oy * density * 0.52f
                val bw = 4.6.dp.toPx()
                val bh = 12.dp.toPx()
                // Bullet body + tip
                drawRoundRect(
                    color = iconCol,
                    topLeft = Offset(bx - bw / 2f, by - bh * 0.25f),
                    size = Size(bw, bh * 0.78f),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                )
                val tip = Path().apply {
                    moveTo(bx, by - bh * 0.72f)
                    lineTo(bx + bw / 2f, by - bh * 0.25f)
                    lineTo(bx - bw / 2f, by - bh * 0.25f)
                    close()
                }
                drawPath(tip, color = iconCol)
            }
        }
    }
}

/**
 * Semi-transparent BGMI circular tactical control button with crisp custom vector icon.
 * Flashes #EBB014 Battleground Gold when active or pressed.
 */
@Composable
fun BgmiTacticalIconButton(
    icon: BgmiHudIconType,
    active: Boolean = false,
    size: Dp = 48.dp,
    opacity: Float = 0.88f,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.55f),
        label = "hud_btn_scale",
    )
    val highlighted = active || pressed
    val strokeCol = if (highlighted) BgmiColors.BattlegroundGold else BgmiColors.TextPrimary.copy(alpha = 0.76f)
    val iconCol = if (highlighted) BgmiColors.GoldHighlight else BgmiColors.TextPrimary

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = opacity
            }
            .clip(CircleShape)
            .background(
                if (highlighted) BgmiColors.BattlegroundGold.copy(alpha = 0.26f)
                else BgmiColors.Obsidian.copy(alpha = 0.42f),
            )
            .border(1.6.dp, strokeCol, CircleShape)
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(modifier = Modifier.size(size * 0.44f)) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val cy = h / 2f
                val st = 1.9.dp.toPx()
                when (icon) {
                    BgmiHudIconType.ADS -> {
                        drawCircle(iconCol, radius = w * 0.34f, center = Offset(cx, cy), style = Stroke(st))
                        drawCircle(iconCol, radius = 2.dp.toPx(), center = Offset(cx, cy))
                        drawLine(iconCol, Offset(cx, 0f), Offset(cx, h * 0.28f), st, StrokeCap.Round)
                        drawLine(iconCol, Offset(cx, h * 0.72f), Offset(cx, h), st, StrokeCap.Round)
                        drawLine(iconCol, Offset(0f, cy), Offset(w * 0.28f, cy), st, StrokeCap.Round)
                        drawLine(iconCol, Offset(w * 0.72f, cy), Offset(w, cy), st, StrokeCap.Round)
                    }
                    BgmiHudIconType.RELOAD -> {
                        drawArc(
                            color = iconCol,
                            startAngle = 30f,
                            sweepAngle = 290f,
                            useCenter = false,
                            style = Stroke(st, cap = StrokeCap.Round),
                        )
                        val tip = Path().apply {
                            moveTo(w * 0.90f, h * 0.48f)
                            lineTo(w * 0.68f, h * 0.32f)
                            lineTo(w * 0.64f, h * 0.56f)
                            close()
                        }
                        drawPath(tip, color = iconCol)
                    }
                    BgmiHudIconType.HEAL -> {
                        val bar = w * 0.28f
                        drawRoundRect(
                            color = iconCol,
                            topLeft = Offset(cx - bar / 2f, h * 0.12f),
                            size = Size(bar, h * 0.76f),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                        )
                        drawRoundRect(
                            color = iconCol,
                            topLeft = Offset(w * 0.12f, cy - bar / 2f),
                            size = Size(w * 0.76f, bar),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                        )
                    }
                    BgmiHudIconType.CHAT -> {
                        drawRoundRect(
                            color = iconCol,
                            topLeft = Offset(w * 0.08f, h * 0.14f),
                            size = Size(w * 0.84f, h * 0.56f),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                            style = Stroke(st),
                        )
                        val tail = Path().apply {
                            moveTo(w * 0.28f, h * 0.70f)
                            lineTo(w * 0.22f, h * 0.92f)
                            lineTo(w * 0.48f, h * 0.70f)
                            close()
                        }
                        drawPath(tail, color = iconCol)
                    }
                    BgmiHudIconType.PTT -> {
                        drawRoundRect(
                            color = iconCol,
                            topLeft = Offset(cx - w * 0.14f, h * 0.10f),
                            size = Size(w * 0.28f, h * 0.46f),
                            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                        )
                        drawArc(
                            color = iconCol,
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(cx - w * 0.28f, h * 0.22f),
                            size = Size(w * 0.56f, h * 0.48f),
                            style = Stroke(st, cap = StrokeCap.Round),
                        )
                        drawLine(iconCol, Offset(cx, h * 0.70f), Offset(cx, h * 0.90f), st, StrokeCap.Round)
                    }
                    BgmiHudIconType.HOLD_BREATH -> {
                        drawCircle(iconCol, radius = w * 0.36f, center = Offset(cx, cy), style = Stroke(st))
                        drawLine(iconCol, Offset(cx - w * 0.2f, cy), Offset(cx + w * 0.2f, cy), st, StrokeCap.Round)
                    }
                    BgmiHudIconType.LOOT -> {
                        drawRect(iconCol, topLeft = Offset(w * 0.14f, h * 0.22f), size = Size(w * 0.72f, h * 0.58f), style = Stroke(st))
                        drawLine(iconCol, Offset(w * 0.14f, h * 0.48f), Offset(w * 0.86f, h * 0.48f), st)
                    }
                }
            }
            if (!label.isNullOrBlank()) {
                Text(
                    text = label,
                    color = iconCol,
                    fontFamily = ArmaxFonts.HudChakra,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Authentic BGMI bottom-center vitals cluster:
 * - Thin 4-segment Adrenaline Boost Bar (#FF9800 -> #FFDE40) directly above HP
 * - White Segmented Health Bar (#F4F6F8) smoothly pulsing Combat Crimson (#E53935) below 25% HP
 * - Compact Vest & Helmet durability armor icons (#29B6F6 / #F4F6F8)
 */
@Composable
fun BgmiVitalsBar(
    hp: Int,
    shield: Int,
    boost: Int,
    modifier: Modifier = Modifier,
) {
    val lowHp = hp <= 25
    val pulseAnim = rememberInfiniteTransition(label = "low_hp_pulse")
    val pulseAlpha by pulseAnim.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_a",
    )
    val hpFrac = (hp / 100f).coerceIn(0f, 1f)
    val boostFrac = (boost / 100f).coerceIn(0f, 1f)
    val shieldFrac = (shield / 100f).coerceIn(0f, 1f)

    Row(
        modifier = modifier
            .clip(ChamferedTacticalShape(5.dp))
            .background(BgmiColors.Obsidian.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), ChamferedTacticalShape(5.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Vest / Helmet durability icon badge
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val vestCol = if (shield > 0) BgmiColors.RareBlue else BgmiColors.TextSecondary.copy(alpha = 0.45f)
                val p = Path().apply {
                    moveTo(size.width * 0.2f, size.height * 0.1f)
                    lineTo(size.width * 0.8f, size.height * 0.1f)
                    lineTo(size.width * 0.92f, size.height * 0.45f)
                    lineTo(size.width * 0.82f, size.height * 0.92f)
                    lineTo(size.width * 0.18f, size.height * 0.92f)
                    lineTo(size.width * 0.08f, size.height * 0.45f)
                    close()
                }
                drawPath(p, color = vestCol.copy(alpha = 0.25f + shieldFrac * 0.55f))
                drawPath(p, color = vestCol, style = Stroke(1.3.dp.toPx()))
            }
            Text(
                text = "$shield",
                color = if (shield > 0) BgmiColors.RareBlue else BgmiColors.TextSecondary,
                fontFamily = ArmaxFonts.HudChakra,
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // 4-Segment Adrenaline Boost Bar (#FF9800 -> #FFDE40)
            Row(
                modifier = Modifier.width(156.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val segThresholds = listOf(0.15f, 0.45f, 0.72f, 1.0f)
                segThresholds.forEachIndexed { idx, th ->
                    val filled = (boostFrac / th).coerceIn(0f, 1f)
                    val segWeight = if (idx == 0) 0.7f else if (idx == 1) 1.1f else 0.9f
                    Box(
                        modifier = Modifier
                            .weight(segWeight)
                            .height(3.5.dp)
                            .background(Color.White.copy(alpha = 0.15f)),
                    ) {
                        if (filled > 0f && boost > idx * 25) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(BgmiColors.BoostOrange, BgmiColors.GoldHighlight),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }

            // Segmented White Health Bar (pulses Combat Crimson #E53935 below 25% HP)
            Box(
                modifier = Modifier
                    .width(156.dp)
                    .height(10.dp)
                    .background(Color.White.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .width(156.dp * hpFrac)
                        .height(10.dp)
                        .background(
                            if (lowHp) BgmiColors.MythicCrimson.copy(alpha = pulseAlpha)
                            else BgmiColors.TextPrimary,
                        ),
                )
                // Fine vertical segment dividers
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (i in 1..3) {
                        val x = size.width * (i / 4f)
                        drawLine(BgmiColors.Obsidian.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, size.height), 1.5f)
                    }
                }
            }
        }

        Text(
            text = "$hp",
            color = if (lowHp) BgmiColors.MythicCrimson else BgmiColors.TextPrimary,
            fontFamily = ArmaxFonts.HudChakra,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Compact BGMI-style expandable Scope Switcher pill:
 * Shows only the active optic by default and expands smoothly on tap.
 */
@Composable
fun BgmiExpandableScopePill(
    selectedScope: ScopeZoomTier,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectScope: (ScopeZoomTier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(ChamferedTacticalShape(4.dp))
            .background(BgmiColors.Obsidian.copy(alpha = 0.65f))
            .border(1.dp, BgmiColors.BattlegroundGold.copy(alpha = 0.65f), ChamferedTacticalShape(4.dp))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(ChamferedTacticalShape(3.dp))
                .background(BgmiColors.BattlegroundGold.copy(alpha = 0.24f))
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (expanded) "${selectedScope.label} ▾" else "${selectedScope.label} ▸",
                color = BgmiColors.GoldHighlight,
                fontFamily = ArmaxFonts.HudChakra,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut(),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ScopeZoomTier.entries.forEach { tier ->
                    val active = tier == selectedScope
                    Box(
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(3.dp))
                            .background(if (active) BgmiColors.BattlegroundGold else Color.Transparent)
                            .clickable {
                                onSelectScope(tier)
                                onToggleExpanded()
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = tier.label,
                            color = if (active) BgmiColors.Obsidian else BgmiColors.TextPrimary,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
