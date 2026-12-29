package com.promyth74.armax.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.network.QuickChatCode
import com.promyth74.armax.radar.DamageDirectionCalculator
import com.promyth74.armax.radar.GpsRadarMode
import com.promyth74.armax.radar.RadarBlip
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * BGMI-style Top Compass Bar (N/E/S/W + degree ticks + target icons).
 * Gracefully shows COMPASS ONLY badge when GPS is disabled or indoors without fix.
 */
@Composable
fun TopCompassBar(
    headingDeg: Float,
    gpsMode: GpsRadarMode,
    blips: List<RadarBlip>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val normalized = ((headingDeg % 360f) + 360f) % 360f

    Column(
        modifier = modifier.width(320.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFF090907).copy(alpha = 0.72f),
                            Color(0xFF090907).copy(alpha = 0.78f),
                            Color(0xFF090907).copy(alpha = 0.72f),
                            Color.Transparent,
                        ),
                    ),
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val pxPerDeg = size.width / 140f

                for (degOffset in -65..65 step 5) {
                    val x = cx + degOffset * pxPerDeg
                    val absDeg = ((normalized.toInt() + degOffset) % 360 + 360) % 360
                    val isCardinal = absDeg % 90 < 4 || absDeg % 90 > 86
                    val isMajor = absDeg % 15 < 4 || absDeg % 15 > 11
                    drawLine(
                        color = when {
                            isCardinal -> Color(0xFFFFDE40)
                            isMajor -> Color(0xFFF4F6F8).copy(alpha = 0.85f)
                            else -> Color(0xFFF4F6F8).copy(alpha = 0.35f)
                        },
                        start = Offset(x, size.height),
                        end = Offset(x, if (isCardinal) size.height * 0.38f else if (isMajor) size.height * 0.58f else size.height * 0.78f),
                        strokeWidth = if (isCardinal) 2.2f else if (isMajor) 1.4f else 0.9f,
                    )
                }

                // Target blip pips projected onto compass ribbon
                blips.forEach { blip ->
                    val rel = DamageDirectionCalculator.relativeBearingDeg(normalized, blip.absoluteBearingDeg)
                    if (rel in -64f..64f) {
                        val bx = cx + rel * pxPerDeg
                        drawCircle(Color(blip.type.colorHex), radius = 3.8f, center = Offset(bx, 5.5f))
                    }
                }

                // Center amber heading chevron pointer ▼
                val chevron = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, 8f)
                    lineTo(cx - 5f, 0f)
                    lineTo(cx + 5f, 0f)
                    close()
                }
                drawPath(chevron, color = Color(0xFFEBB014))
            }

            val cardinal = when {
                normalized < 22.5f || normalized >= 337.5f -> "N"
                normalized < 67.5f -> "NE"
                normalized < 112.5f -> "E"
                normalized < 157.5f -> "SE"
                normalized < 202.5f -> "S"
                normalized < 247.5f -> "SW"
                normalized < 292.5f -> "W"
                else -> "NW"
            }

            Text(
                text = "$cardinal ${normalized.toInt()}°",
                color = Color(0xFFFFDE40),
                fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.HudChakra,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 6.dp),
            )
        }
        if (gpsMode == GpsRadarMode.GPS_LOCKED) {
            Text(
                text = "GPS LOCK",
                color = palette.tokenGreen,
                fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.HudChakra,
                fontSize = 6.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
        }
    }
}

/**
 * Toggleable corner Mini UAV Sweep Radar showing teammates, enemies, knocked squadmates,
 * airdrops, Recall Towers, and Battle Royale safe zone circle.
 */
@Composable
fun MiniUavSweepRadar(
    headingDeg: Float,
    blips: List<RadarBlip>,
    zoneRadiusNormalized: Float = 0.72f,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val sweepAnim = rememberInfiniteTransition(label = "uav_sweep")
    val sweepAngle by sweepAnim.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep_angle",
    )

    Box(
        modifier = modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(Color(0xFF0A1118).copy(alpha = 0.84f))
            .border(1.5.dp, palette.tokenGreen.copy(alpha = 0.75f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f - 4f

            // Range rings
            drawCircle(palette.hairline.copy(alpha = 0.5f), r * 0.35f, c, style = Stroke(1f))
            drawCircle(palette.hairline.copy(alpha = 0.5f), r * 0.68f, c, style = Stroke(1f))
            // BR Safe zone circle
            drawCircle(palette.diamondCyan.copy(alpha = 0.65f), r * zoneRadiusNormalized.coerceIn(0.2f, 0.95f), c, style = Stroke(1.8f))

            // Rotating radar sweep line
            val rad = Math.toRadians((sweepAngle - 90f).toDouble())
            val sweepEnd = Offset(c.x + (cos(rad) * r).toFloat(), c.y + (sin(rad) * r).toFloat())
            drawLine(
                brush = Brush.linearGradient(listOf(palette.tokenGreen.copy(alpha = 0.1f), palette.tokenGreen.copy(alpha = 0.85f)), c, sweepEnd),
                start = c,
                end = sweepEnd,
                strokeWidth = 3f,
            )

            // Target blips
            blips.forEach { blip ->
                val p = DamageDirectionCalculator.projectToRadar(headingDeg, blip, 45f)
                drawCircle(
                    color = Color(blip.type.colorHex),
                    radius = if (blip.type == RadarBlipTypeOrZone.AIRDROP) 4.5f else 3.5f,
                    center = Offset(c.x + p.x * r, c.y + p.y * r),
                )
            }

            // Self dot
            drawCircle(Color.White, radius = 3f, center = c)
        }
        Text(
            text = "UAV",
            color = palette.tokenGreen.copy(alpha = 0.8f),
            fontSize = 7.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 5.dp),
        )
    }
}

private object RadarBlipTypeOrZone {
    val AIRDROP = com.promyth74.armax.radar.RadarBlipType.AIRDROP
}

/**
 * BGMI-style Radial Quick-Chat Tactical Wheel synced over LAN.
 */
@Composable
fun QuickChatRadialWheel(
    onPick: (QuickChatCode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val codes = QuickChatCode.entries

    val density = androidx.compose.ui.platform.LocalDensity.current
    val radiusPx = with(density) { 74.dp.toPx() }

    Box(
        modifier = modifier
            .size(216.dp)
            .clip(CircleShape)
            .background(palette.surface.copy(alpha = 0.88f))
            .border(1.5.dp, palette.secondaryAccent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        codes.forEachIndexed { idx, code ->
            val angleDeg = idx * (360f / codes.size) - 90f
            val rad = Math.toRadians(angleDeg.toDouble())
            val ox = (cos(rad) * radiusPx).roundToInt()
            val oy = (sin(rad) * radiusPx).roundToInt()

            Box(
                modifier = Modifier
                    .offset { IntOffset(ox, oy) }
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.background)
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .clickable {
                        onPick(code)
                        onDismiss()
                    }
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                Text(
                    text = code.shortLabel,
                    color = palette.textPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(palette.primaryAccent)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "✕", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
        }
    }
}
