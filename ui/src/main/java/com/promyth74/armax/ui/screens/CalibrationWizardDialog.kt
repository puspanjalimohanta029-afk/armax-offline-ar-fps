package com.promyth74.armax.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.promyth74.armax.core.ArmaxSettings
import com.promyth74.armax.core.TeamColor
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import com.promyth74.armax.vision.GyroScopeSensorController
import com.promyth74.armax.vision.TeamColorClassifier
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * 15-Second Pre-Match Sensor Calibration Wizard (strict landscape):
 * - Phase 1 (0-10s): Rotate 360 degrees to calibrate compass/gyro north across OPPO F11 & iQOO Z10x
 * - Phase 2 (10-15s): Sample team jersey color to lock lighting-resilient HSV Hue thresholds
 */
@Composable
fun CalibrationWizardDialog(
    currentSettings: ArmaxSettings,
    onSaveCalibration: (ArmaxSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current

    var secondsLeft by remember { mutableIntStateOf(15) }
    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var sweptDegrees by remember { mutableFloatStateOf(0f) }
    var lastAzimuth by remember { mutableFloatStateOf(-1f) }
    var selectedTeam by remember { mutableStateOf(currentSettings.myTeamColor.takeIf { it != TeamColor.NONE } ?: TeamColor.RED) }
    var sampledRedHue by remember { mutableFloatStateOf(currentSettings.calibratedRedHueDeg) }
    var sampledBlueHue by remember { mutableFloatStateOf(currentSettings.calibratedBlueHueDeg) }
    var hueSampleStatus by remember { mutableStateOf("Tap a lighting sample or use live camera feed") }

    val sensorController = remember {
        GyroScopeSensorController(context) { state ->
            azimuthDeg = state.azimuthDeg
            if (lastAzimuth >= 0f) {
                val delta = kotlin.math.abs((state.azimuthDeg - lastAzimuth + 540f) % 360f - 180f)
                sweptDegrees = (sweptDegrees + delta).coerceAtMost(360f)
            }
            lastAzimuth = state.azimuthDeg
        }
    }

    DisposableEffect(Unit) {
        sensorController.start()
        onDispose { sensorController.stop() }
    }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    val isPhase2 = secondsLeft <= 5 || sweptDegrees >= 320f
    val compassProgress = (sweptDegrees / 360f).coerceIn(0f, 1f)

    Dialog(onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface)
                .border(1.5.dp, palette.secondaryAccent, RoundedCornerShape(8.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: 360-degree Compass Sweep Radar
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension / 2f - 10f
                    drawCircle(palette.background, r, c)
                    drawCircle(palette.hairline, r, c, style = Stroke(4f))
                    // Swept arc
                    drawArc(
                        color = palette.tokenGreen,
                        startAngle = -90f,
                        sweepAngle = compassProgress * 360f,
                        useCenter = false,
                        topLeft = Offset(c.x - r, c.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(8f),
                    )
                    // Heading needle
                    val rad = Math.toRadians((azimuthDeg - 90f).toDouble())
                    val tip = Offset(
                        c.x + (cos(rad) * (r - 12f)).toFloat(),
                        c.y + (sin(rad) * (r - 12f)).toFloat(),
                    )
                    drawLine(palette.primaryAccent, c, tip, strokeWidth = 5f)
                    drawCircle(palette.secondaryAccent, 6f, c)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${azimuthDeg.toInt()}°",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "${(compassProgress * 100).toInt()}% SWEPT",
                        color = palette.tokenGreen,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Right: Guided 2-Phase Controls
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "15s SENSOR CALIBRATION",
                        color = palette.secondaryAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "${secondsLeft}s",
                        color = palette.primaryAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                LinearProgressIndicator(
                    progress = { (15 - secondsLeft) / 15f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = palette.primaryAccent,
                    trackColor = palette.hairline,
                )

                Text(
                    text = if (!isPhase2) {
                        "STEP 1: Rotate 360° slowly to sync gyro/compass north across OPPO F11 & iQOO Z10x."
                    } else {
                        "STEP 2: Lock your team jersey HSV hue for your current lighting."
                    },
                    color = palette.textPrimary,
                    fontSize = 10.sp,
                )

                // Team Jersey Color Selector & Quick Lighting Samples
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TeamColor.RED, TeamColor.BLUE).forEach { team ->
                        val active = team == selectedTeam
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) Color(team.colorHex).copy(alpha = 0.25f) else palette.background)
                                .border(1.5.dp, if (active) Color(team.colorHex) else palette.hairline, RoundedCornerShape(4.dp))
                                .clickable { selectedTeam = team }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = team.label,
                                color = Color(team.colorHex),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }

                Text(text = "QUICK HSV JERSEY LIGHTING LOCK", color = palette.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val samples = listOf(
                        "Bright Red" to Triple(235, 42, 48),
                        "Indoor Red" to Triple(165, 34, 42),
                        "Bright Blue" to Triple(32, 118, 240),
                        "Indoor Blue" to Triple(28, 72, 165),
                    )
                    samples.forEach { (label, rgb) ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(rgb.first, rgb.second, rgb.third))
                                .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                .clickable {
                                    val hsv = TeamColorClassifier.rgbToHsv(rgb.first, rgb.second, rgb.third)
                                    if (label.contains("Red")) {
                                        sampledRedHue = hsv.hueDeg
                                        hueSampleStatus = "Locked RED hue ${hsv.hueDeg.toInt()}° ($label)"
                                    } else {
                                        sampledBlueHue = hsv.hueDeg
                                        hueSampleStatus = "Locked BLUE hue ${hsv.hueDeg.toInt()}° ($label)"
                                    }
                                },
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = hueSampleStatus,
                        color = palette.tokenGreen,
                        fontSize = 8.sp,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TacticalButton(text = "CANCEL", filled = false, onClick = onDismiss)
                    Spacer(modifier = Modifier.width(8.dp))
                    TacticalButton(
                        text = "LOCK CALIBRATION",
                        accentColor = palette.secondaryAccent,
                        onClick = {
                            onSaveCalibration(
                                currentSettings.copy(
                                    myTeamColor = selectedTeam,
                                    calibratedCompassOffsetDeg = azimuthDeg,
                                    calibratedRedHueDeg = sampledRedHue,
                                    calibratedBlueHueDeg = sampledBlueHue,
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}
