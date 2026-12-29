package com.promyth74.armax.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.promyth74.armax.core.ArmaxAudioEngine
import com.promyth74.armax.core.AudioEventType
import com.promyth74.armax.core.CustomAudioEntry
import com.promyth74.armax.core.CustomModelBinding
import com.promyth74.armax.core.CustomModelSlot
import com.promyth74.armax.core.ModelTransform
import com.promyth74.armax.render.RenderGpuCapability
import com.promyth74.armax.ui.components.SettingsSliderRow
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.CustomAssetsManager
import com.promyth74.armax.ui.theme.LocalArmaxPalette

/**
 * Custom 3D Model Manager supporting SAF-imported .glb files (Meshy AI & CC0 libraries)
 * saved under filesDir/custom_models/, with live Scale/Position/Rotation Transform Calibrator
 * and an in-app "Meshy AI & CC0 Model Guide" modal.
 */
@Composable
fun Custom3dModelManagerPanel(
    customModels: Map<String, CustomModelBinding>,
    onUpdateModels: (Map<String, CustomModelBinding>) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current
    val hasGlEs30 = remember { RenderGpuCapability.isOpenGlEs30Supported(context) }

    var selectedSlot by remember { mutableStateOf(CustomModelSlot.GUN) }
    var showGuideModal by remember { mutableStateOf(false) }

    val activeBinding = customModels[selectedSlot.name]
    var transform by remember(selectedSlot, activeBinding) {
        mutableStateOf(activeBinding?.transform ?: ModelTransform())
    }

    val glbPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val copied = CustomAssetsManager.copyUriToSubfolder(
                context = context,
                uri = uri,
                subfolder = "custom_models",
                targetBaseName = "slot_${selectedSlot.name.lowercase()}",
            )
            if (copied != null) {
                val updated = customModels.toMutableMap()
                updated[selectedSlot.name] = CustomModelBinding(
                    slot = selectedSlot,
                    targetId = selectedSlot.name.lowercase(),
                    filePath = copied.first,
                    displayName = copied.second,
                    transform = transform,
                )
                onUpdateModels(updated)
                onNotify("Imported ${copied.second} into ${selectedSlot.label}")
            } else {
                onNotify("Failed to copy .glb file.")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (hasGlEs30) "GPU: GLES 3.0+ (GLB READY)" else "GPU: 2.5D CANVAS FALLBACK",
                color = if (hasGlEs30) palette.tokenGreen else palette.secondaryAccent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
            )
            TacticalButton(
                text = "MESHY AI & CC0 GUIDE",
                filled = false,
                onClick = { showGuideModal = true },
            )
        }

        // Slot Selector
        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            items(CustomModelSlot.entries) { slot ->
                val active = slot == selectedSlot
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) palette.primaryAccent else palette.background)
                        .border(1.dp, if (active) palette.primaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                        .clickable { selectedSlot = slot }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = slot.label.uppercase(),
                        color = if (active) Color.White else palette.textSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }

        // Imported file row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(palette.background.copy(alpha = 0.65f))
                .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeBinding?.displayName ?: "Default bundled asset (${selectedSlot.guidePolyLimit})",
                    color = palette.textPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activeBinding?.filePath?.substringAfterLast('/') ?: "filesDir/custom_models/ — Tap Import to pick .glb",
                    color = palette.textSecondary,
                    fontSize = 8.sp,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            TacticalButton(
                text = "IMPORT .GLB",
                accentColor = palette.secondaryAccent,
                onClick = { glbPicker.launch(arrayOf("model/gltf-binary", "application/octet-stream", "*/*")) },
            )
            if (activeBinding != null) {
                Spacer(modifier = Modifier.width(4.dp))
                TacticalButton(
                    text = "CLEAR",
                    filled = false,
                    onClick = {
                        CustomAssetsManager.clearSubfolderSlot(context, "custom_models", "slot_${selectedSlot.name.lowercase()}")
                        onUpdateModels(customModels - selectedSlot.name)
                        transform = ModelTransform()
                        onNotify("Reset ${selectedSlot.label} to default mesh.")
                    },
                )
            }
        }

        // Live 3D Transform Calibrator (Scale, X/Y/Z Position, Pitch/Yaw/Roll) + Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(126.dp)
                    .height(140.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.background)
                    .border(1.dp, palette.hairline, RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(86.dp)
                        .graphicsLayer {
                            scaleX = transform.scale
                            scaleY = transform.scale
                            translationX = transform.posX * 36f
                            translationY = -transform.posY * 36f
                            rotationX = transform.pitchDeg
                            rotationY = transform.yawDeg
                            rotationZ = transform.rollDeg
                            cameraDistance = 12f * density
                        },
                ) {
                    val w = size.width
                    val h = size.height
                    drawRect(palette.primaryAccent.copy(alpha = 0.25f))
                    drawRect(palette.secondaryAccent, style = Stroke(3f))
                    drawLine(palette.tokenGreen, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.9f, h * 0.5f), 2.5f)
                    drawLine(palette.diamondCyan, Offset(w * 0.5f, h * 0.1f), Offset(w * 0.5f, h * 0.9f), 2.5f)
                }
                Text(
                    text = "TRANSFORM PREVIEW",
                    color = palette.textSecondary,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp),
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsSliderRow("Scale", transform.scale, 0.3f..2.5f, "${"%.2f".format(transform.scale)}x") {
                    transform = transform.copy(scale = it)
                }
                SettingsSliderRow("Position X", transform.posX, -1f..1f, "${"%.2f".format(transform.posX)}") {
                    transform = transform.copy(posX = it)
                }
                SettingsSliderRow("Position Y", transform.posY, -1f..1f, "${"%.2f".format(transform.posY)}") {
                    transform = transform.copy(posY = it)
                }
                SettingsSliderRow("Position Z", transform.posZ, -1f..1f, "${"%.2f".format(transform.posZ)}") {
                    transform = transform.copy(posZ = it)
                }
                SettingsSliderRow("Pitch / Yaw", transform.yawDeg, -90f..90f, "${transform.yawDeg.toInt()}°") {
                    transform = transform.copy(yawDeg = it)
                }
                SettingsSliderRow("Roll", transform.rollDeg, -90f..90f, "${transform.rollDeg.toInt()}°") {
                    transform = transform.copy(rollDeg = it)
                }
            }
        }

        if (activeBinding != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TacticalButton(
                    text = "APPLY TRANSFORM",
                    accentColor = palette.tokenGreen,
                    onClick = {
                        val updated = customModels.toMutableMap()
                        updated[selectedSlot.name] = activeBinding.copy(transform = transform)
                        onUpdateModels(updated)
                        onNotify("Saved ${selectedSlot.label} 3D transform!")
                    },
                )
            }
        }
    }

    if (showGuideModal) {
        Dialog(onDismissRequest = { showGuideModal = false }) {
            Column(
                modifier = Modifier
                    .width(460.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surface)
                    .border(1.5.dp, palette.secondaryAccent, RoundedCornerShape(8.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = "MESHY AI & CC0 3D MODEL GUIDE",
                    color = palette.secondaryAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                GuideRow("Format", "Binary .glb (single self-contained file with embedded PBR maps)")
                GuideRow("Guns & Drones", "Remesh under 4,000–8,000 triangles (keep attachments ≤ 3,000 tris)")
                GuideRow("Zombies / Boss", "Remesh under 10,000 triangles (A-pose or T-pose for rigging)")
                GuideRow("Textures", "512×512 mobile default · 1024×1024 hero weapons max")
                GuideRow("Orientation", "1 unit = 1 meter · pivot at grip/base · forward axis -Z")
                GuideRow("Free CC0 Sources", "Kenney.nl · Quaternius.com · Poly Pizza · OpenGameArt.org")
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TacticalButton(text = "GOT IT", accentColor = palette.primaryAccent, onClick = { showGuideModal = false })
                }
            }
        }
    }
}

@Composable
private fun GuideRow(label: String, detail: String) {
    val palette = LocalArmaxPalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label.uppercase(), color = palette.primaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(104.dp))
        Text(text = detail, color = palette.textPrimary, fontSize = 9.sp, modifier = Modifier.weight(1f))
    }
}

/**
 * Per-Event Custom Audio Manager using SAF OpenDocument -> filesDir/custom_audio/.
 * Covers all 3 BGM slots (Lobby, Loading, Combat) + 15 combat/UI SFX events with
 * independent upload, volume slider, instant preview, and Reset to Default.
 */
@Composable
fun CustomAudioManagerPanel(
    customAudio: Map<String, CustomAudioEntry>,
    onUpdateAudio: (Map<String, CustomAudioEntry>) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current
    val previewEngine = remember { ArmaxAudioEngine(context) }

    DisposableEffect(Unit) {
        onDispose { previewEngine.release() }
    }

    var pendingEvent by remember { mutableStateOf<AudioEventType?>(null) }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val ev = pendingEvent
        if (uri != null && ev != null) {
            val copied = CustomAssetsManager.copyUriToSubfolder(
                context = context,
                uri = uri,
                subfolder = "custom_audio",
                targetBaseName = "ev_${ev.name.lowercase()}",
            )
            if (copied != null) {
                val updated = customAudio.toMutableMap()
                val oldVol = customAudio[ev.name]?.volume ?: 0.85f
                updated[ev.name] = CustomAudioEntry(ev.name, copied.first, copied.second, oldVol)
                onUpdateAudio(updated)
                onNotify("Mapped ${copied.second} → ${ev.label}")
            } else {
                onNotify("Failed to import audio file.")
            }
        }
        pendingEvent = null
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "121 SFX + 10 HORROR/SCORE STEMS · CUSTOM .MP3/.WAV/.OGG OVERRIDES",
                color = palette.textSecondary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
            )
            TacticalButton(text = "AUTO SCORE", filled = false, onClick = { previewEngine.stopBgm() })
        }

        AudioEventType.entries.forEach { ev ->
            val entry = customAudio[ev.name]
            val vol = entry?.volume ?: if (ev.isBgm) 0.55f else 0.85f
            val isStinger = ev in setOf(
                AudioEventType.HEARTBEAT_SFX,
                AudioEventType.VICTORY_STINGER,
                AudioEventType.DEFEAT_STINGER,
                AudioEventType.ZONE_SIREN,
                AudioEventType.ELIM_SUBDROP,
                AudioEventType.TINNITUS_STING,
                AudioEventType.BOSS_WARNING,
            )
            val prefix = when {
                ev.isBgm -> "STEM · "
                isStinger -> "STINGER · "
                else -> "SFX · "
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.background.copy(alpha = 0.60f))
                    .border(1.dp, if (entry?.filePath != null) palette.secondaryAccent.copy(alpha = 0.6f) else palette.hairline, RoundedCornerShape(4.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prefix + ev.label,
                            color = if (ev.isBgm || isStinger) palette.secondaryAccent else palette.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = entry?.displayName ?: ev.defaultAssetPath.substringAfterLast('/'),
                            color = palette.textSecondary,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TacticalButton(
                            text = "PLAY",
                            accentColor = palette.tokenGreen,
                            onClick = { previewEngine.playPreview(ev, customAudio, vol) },
                        )
                        TacticalButton(
                            text = "UPLOAD",
                            accentColor = palette.secondaryAccent,
                            onClick = {
                                pendingEvent = ev
                                audioPicker.launch(arrayOf("audio/*"))
                            },
                        )
                        if (entry?.filePath != null) {
                            TacticalButton(
                                text = "RESET",
                                filled = false,
                                onClick = {
                                    CustomAssetsManager.clearSubfolderSlot(context, "custom_audio", "ev_${ev.name.lowercase()}")
                                    onUpdateAudio(customAudio - ev.name)
                                    onNotify("Reset ${ev.label} to default clip.")
                                },
                            )
                        }
                    }
                }
                SettingsSliderRow(
                    label = "Level",
                    value = vol,
                    valueRange = 0f..1f,
                    valueLabel = "${(vol * 100).toInt()}%",
                ) { nextVol ->
                    val updated = customAudio.toMutableMap()
                    updated[ev.name] = (entry ?: CustomAudioEntry(ev.name)).copy(volume = nextVol)
                    onUpdateAudio(updated)
                }
            }
        }
    }
}
