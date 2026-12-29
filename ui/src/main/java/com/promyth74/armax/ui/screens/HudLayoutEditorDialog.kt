package com.promyth74.armax.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.promyth74.armax.core.HudElementId
import com.promyth74.armax.core.HudLayoutConfig
import com.promyth74.armax.core.HudLayoutProfileType
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import kotlin.math.roundToInt

/**
 * Full-screen strict-landscape BGMI-style Custom HUD Layout Editor.
 * - Drag-and-drop repositioning for all 14 combat controls
 * - Per-element Scale (50%-180%), Opacity (20%-100%), and Visibility toggles
 * - 3 Saveable HUD Layout Profiles (Thumb 2-Finger, Claw 4-Finger, Custom) + one-tap Reset
 */
@Composable
fun HudLayoutEditorDialog(
    initialLayout: HudLayoutConfig,
    onSave: (HudLayoutConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalArmaxPalette.current
    val density = LocalDensity.current

    var draft by remember(initialLayout) { mutableStateOf(initialLayout) }
    var selectedId by remember { mutableStateOf(HudElementId.RIGHT_FIRE) }

    val selectedPlacement = draft.placementOf(selectedId)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0D12)),
        ) {
            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            // Alignment grid backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 48f
                var x = 0f
                while (x < size.width) {
                    drawLine(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
                drawLine(palette.secondaryAccent.copy(alpha = 0.16f), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.5f)
                drawLine(palette.secondaryAccent.copy(alpha = 0.16f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.5f)
            }

            // Draggable HUD Elements (all 14 controls)
            HudElementId.entries.forEach { elementId ->
                val p = draft.placementOf(elementId)
                val isSelected = elementId == selectedId
                val isCircle = elementId in listOf(
                    HudElementId.LEFT_FIRE,
                    HudElementId.RIGHT_FIRE,
                    HudElementId.ADS_SCOPE,
                    HudElementId.RELOAD,
                    HudElementId.HEALING_WHEEL,
                    HudElementId.GRENADE_GADGET,
                )
                val baseW = when (elementId) {
                    HudElementId.COMPASS_RADAR -> 150.dp
                    HudElementId.KILL_FEED -> 118.dp
                    HudElementId.RIGHT_FIRE, HudElementId.LEFT_FIRE -> 62.dp
                    HudElementId.ADS_SCOPE -> 52.dp
                    HudElementId.WEAPON_SLOT_1, HudElementId.WEAPON_SLOT_2, HudElementId.WEAPON_SIDEARM -> 68.dp
                    HudElementId.REVIVE_RECALL -> 86.dp
                    else -> 48.dp
                }
                val baseH = when (elementId) {
                    HudElementId.COMPASS_RADAR, HudElementId.KILL_FEED, HudElementId.WEAPON_SLOT_1,
                    HudElementId.WEAPON_SLOT_2, HudElementId.WEAPON_SIDEARM, HudElementId.REVIVE_RECALL,
                    -> 32.dp
                    else -> baseW
                }

                val scaledW = baseW * p.scale
                val scaledH = baseH * p.scale
                val itemWPx = with(density) { scaledW.toPx() }
                val itemHPx = with(density) { scaledH.toPx() }
                val centerX = (p.xNorm * widthPx - itemWPx / 2f).roundToInt()
                val centerY = (p.yNorm * heightPx - itemHPx / 2f).roundToInt()

                Box(
                    modifier = Modifier
                        .offset { IntOffset(centerX, centerY) }
                        .size(width = scaledW, height = scaledH)
                        .alpha(if (p.visible) p.opacity else 0.25f)
                        .clip(if (isCircle) CircleShape else RoundedCornerShape(6.dp))
                        .background(
                            if (isSelected) palette.primaryAccent.copy(alpha = 0.70f)
                            else palette.surface.copy(alpha = 0.85f),
                        )
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) palette.secondaryAccent else if (p.visible) Color.White.copy(alpha = 0.65f) else palette.primaryAccent,
                            shape = if (isCircle) CircleShape else RoundedCornerShape(6.dp),
                        )
                        .pointerInput(elementId) {
                            detectTapGestures { selectedId = elementId }
                        }
                        .pointerInput(elementId, widthPx, heightPx) {
                            detectDragGestures(
                                onDragStart = { selectedId = elementId },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val latest = draft.placementOf(elementId)
                                    val nextX = latest.xNorm + (dragAmount.x / widthPx)
                                    val nextY = latest.yNorm + (dragAmount.y / heightPx)
                                    draft = draft.updateElement(elementId, latest.copy(xNorm = nextX, yNorm = nextY))
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (p.visible) elementId.shortLabel else "${elementId.shortLabel}\n(OFF)",
                        color = Color.White,
                        fontSize = (9f * p.scale).coerceIn(7f, 13f).sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // Top Profile Bar (Thumb 2-Finger, Claw 4-Finger, Custom) + Reset / Save / Exit
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("HUD EDITOR", color = palette.secondaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    HudLayoutProfileType.entries.forEach { profile ->
                        val active = draft.activeProfile == profile
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) palette.secondaryAccent else palette.surface)
                                .border(1.dp, if (active) palette.secondaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                                .clickable { draft = draft.copy(activeProfile = profile) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = profile.label,
                                color = if (active) Color(0xFF111318) else palette.textPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TacticalButton(
                        text = "RESET",
                        filled = false,
                        onClick = { draft = draft.resetActiveProfile() },
                    )
                    TacticalButton(text = "CANCEL", filled = false, onClick = onDismiss)
                    TacticalButton(
                        text = "SAVE LAYOUT",
                        accentColor = palette.tokenGreen,
                        contentColor = Color(0xFF111318),
                        onClick = { onSave(draft) },
                    )
                }
            }

            // Floating Selected Element Inspector Dock (Scale 50%-180%, Opacity 20%-100%, Visible Toggle)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(310.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF12161E).copy(alpha = 0.90f))
                    .border(1.5.dp, palette.secondaryAccent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedId.label.uppercase(),
                        color = palette.secondaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selectedPlacement.visible) palette.tokenGreen else palette.primaryAccent)
                            .clickable {
                                draft = draft.updateElement(
                                    selectedId,
                                    selectedPlacement.copy(visible = !selectedPlacement.visible),
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = if (selectedPlacement.visible) "VISIBLE" else "HIDDEN",
                            color = if (selectedPlacement.visible) Color(0xFF111318) else Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }

                // Scale Slider (50% - 180%)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "SCALE ${(selectedPlacement.scale * 100).toInt()}%",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(86.dp),
                    )
                    Slider(
                        value = selectedPlacement.scale,
                        onValueChange = { v ->
                            draft = draft.updateElement(selectedId, selectedPlacement.copy(scale = v))
                        },
                        valueRange = 0.50f..1.80f,
                        modifier = Modifier.weight(1f).height(24.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.secondaryAccent,
                            activeTrackColor = palette.secondaryAccent,
                        ),
                    )
                }

                // Opacity Slider (20% - 100%)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "OPACITY ${(selectedPlacement.opacity * 100).toInt()}%",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(86.dp),
                    )
                    Slider(
                        value = selectedPlacement.opacity,
                        onValueChange = { v ->
                            draft = draft.updateElement(selectedId, selectedPlacement.copy(opacity = v))
                        },
                        valueRange = 0.20f..1.00f,
                        modifier = Modifier.weight(1f).height(24.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.tokenGreen,
                            activeTrackColor = palette.tokenGreen,
                        ),
                    )
                }
            }
        }
    }
}
