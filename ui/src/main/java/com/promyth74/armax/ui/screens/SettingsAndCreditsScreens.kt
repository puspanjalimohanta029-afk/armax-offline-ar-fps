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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.ArmaxCrashGuard
import com.promyth74.armax.core.ArmaxHapticsEngine
import com.promyth74.armax.core.ArmaxSettings
import com.promyth74.armax.core.ControlLayoutPreset
import com.promyth74.armax.core.FpsLimit
import com.promyth74.armax.core.GraphicsPreset
import com.promyth74.armax.core.HapticProfile
import com.promyth74.armax.core.TacticalFontOption
import com.promyth74.armax.core.TeamColor
import com.promyth74.armax.core.VibrationIntensity
import com.promyth74.armax.render.RenderBackend
import com.promyth74.armax.ui.components.SettingsSliderRow
import com.promyth74.armax.ui.components.SettingsStepperRow
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.CustomAssetsManager
import com.promyth74.armax.ui.theme.LocalArmaxPalette

enum class SettingsTab(val label: String) {
    GAMEPLAY("Gameplay"),
    GRAPHICS("Graphics"),
    AUDIO("Audio"),
    CONTROLS("Controls"),
    THEME("Interface & Theme"),
    SENSORS("Sensors (ARCore/GPS)"),
    CUSTOM_ASSETS("Custom Assets"),
    CREDITS("Credits"),
}

private val SWATCH_COLORS = listOf(
    0xFFFF4655L, // Coral Crimson
    0xFFFFD426L, // Amber Gold
    0xFF2CE59BL, // Tactical Mint
    0xFF4FC3F7L, // Diamond Cyan
    0xFFAB47BCL, // Plasma Violet
    0xFFFF7043L, // Ember Orange
    0xFFFFFFFFL, // Stark White
    0xFF161920L, // Obsidian Panel
    0xFF101924L, // Slate Navy Panel
    0xFF1C1418L, // Deep Crimson Panel
)

/**
 * Multi-tab Settings screen inspired by BGMI, Free Fire, IMG_b57c5a5c & IMG_6ec3b032:
 * Left vertical rail (8 tabs), hairline steppers & tick sliders, SAF custom asset pickers,
 * dynamic color/font theme engine, SAVE CHANGES & RESET TO DEFAULT.
 */
@Composable
fun SettingsContent(
    currentSettings: ArmaxSettings,
    renderBackend: RenderBackend,
    onSaveSettings: (ArmaxSettings) -> Unit,
    onResetSettings: () -> Unit,
    onOpenCalibration: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current

    var activeTab by remember { mutableStateOf(SettingsTab.GRAPHICS) }
    var draft by remember(currentSettings) { mutableStateOf(currentSettings) }

    val bundledFonts = remember { CustomAssetsManager.listBundledFonts(context) }

    // SAF OpenDocument launchers saving files under filesDir/custom_ui/
    val bgImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val copied = CustomAssetsManager.copyUriToCustomUi(context, uri, "loading_bg")
            if (copied != null) {
                draft = draft.copy(loading = draft.loading.copy(customBgImagePath = copied.first))
                onNotify("Imported loading background: ${copied.second}")
            } else {
                onNotify("Failed to import image.")
            }
        }
    }

    val loadingMusicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val copied = CustomAssetsManager.copyUriToCustomUi(context, uri, "loading_bgm")
            if (copied != null) {
                draft = draft.copy(loading = draft.loading.copy(customMusicPath = copied.first))
                onNotify("Imported loading music: ${copied.second}")
            } else {
                onNotify("Failed to import audio.")
            }
        }
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val copied = CustomAssetsManager.copyUriToCustomUi(context, uri, "custom_font")
            if (copied != null) {
                draft = draft.copy(
                    theme = draft.theme.copy(
                        fontOption = TacticalFontOption.CUSTOM_FILE,
                        customFontPath = copied.first,
                        customFontName = copied.second,
                    ),
                )
                onNotify("Loaded custom font: ${copied.second}")
            } else {
                onNotify("Failed to import font file.")
            }
        }
    }

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Left Vertical Tab Rail (IMG_b57c5a5c + IMG_6ec3b032 style)
        Column(
            modifier = Modifier
                .width(172.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(palette.surface.copy(alpha = 0.85f))
                .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            SettingsTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) palette.secondaryAccent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable { activeTab = tab }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = tab.label.uppercase(),
                        color = if (selected) palette.secondaryAccent else palette.textPrimary.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Right Content Panel + Persistent Save/Reset Footer
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.surface.copy(alpha = 0.88f))
                    .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    Text(
                        text = activeTab.label.uppercase(),
                        color = palette.secondaryAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }

                when (activeTab) {
                    SettingsTab.GAMEPLAY -> {
                        item {
                            ToggleStepper("Show Hitbox Debug Overlay", draft.showHitboxDebugOverlay) {
                                draft = draft.copy(showHitboxDebugOverlay = it)
                            }
                        }
                        item {
                            ToggleStepper("AI Bots Enabled (FFA / TDM / BR)", draft.aiBotsEnabled) {
                                draft = draft.copy(aiBotsEnabled = it)
                            }
                        }
                        item {
                            ToggleStepper("0.6s Hit-Stun Frames", draft.hitStunEnabled) {
                                draft = draft.copy(hitStunEnabled = it)
                            }
                        }
                        item {
                            ToggleStepper("Safety Boundary Alerts", draft.safetyBoundaryAlerts) {
                                draft = draft.copy(safetyBoundaryAlerts = it)
                            }
                        }
                        item {
                            ToggleStepper("Directional Damage Arrows", draft.directionalDamageArrows) {
                                draft = draft.copy(directionalDamageArrows = it)
                            }
                        }
                        item {
                            ToggleStepper("Auto-Reload Empty Mag", draft.autoReloadEnabled) {
                                draft = draft.copy(autoReloadEnabled = it)
                            }
                        }
                        item {
                            SettingsSliderRow(
                                label = "Safe Play Radius",
                                value = draft.safeRadiusMeters.toFloat(),
                                valueRange = 10f..100f,
                                valueLabel = "${draft.safeRadiusMeters} m",
                                onValueChange = { draft = draft.copy(safeRadiusMeters = it.toInt()) },
                            )
                        }
                        item {
                            SettingsSliderRow(
                                label = "BR Arena Radius",
                                value = draft.brArenaRadiusMeters.toFloat(),
                                valueRange = 30f..300f,
                                valueLabel = "${draft.brArenaRadiusMeters} m",
                                onValueChange = { draft = draft.copy(brArenaRadiusMeters = it.toInt()) },
                            )
                        }
                        item {
                            ToggleStepper("Indoor Timer-Only BR Zone", draft.indoorZoneTimerOnly) {
                                draft = draft.copy(indoorZoneTimerOnly = it)
                            }
                        }
                        item {
                            SettingsSliderRow(
                                label = "FFA Kill Target",
                                value = draft.ffaKillTarget.toFloat(),
                                valueRange = 5f..40f,
                                valueLabel = "${draft.ffaKillTarget} kills",
                                onValueChange = { draft = draft.copy(ffaKillTarget = it.toInt()) },
                            )
                        }
                        item {
                            ToggleStepper("Auto-Highlight Clip Recorder (10s .mp4)", draft.highlightRecorderEnabled) {
                                draft = draft.copy(highlightRecorderEnabled = it)
                            }
                            Text(
                                text = "Saves Headshot, Multi-Kill & Boss/BR Victory clips to Movies/Armax/. OFF by default in OPPO F11 Smooth preset.",
                                color = palette.textSecondary,
                                fontSize = 8.sp,
                            )
                        }
                        item {
                            var showStationGen by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("Tactical QR Station Generator", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("Print Medkit, Airdrop & Recall Tower QR cards (optional BR bonus)", color = palette.textSecondary, fontSize = 8.5.sp)
                                }
                                TacticalButton(
                                    text = "OPEN GENERATOR",
                                    accentColor = palette.secondaryAccent,
                                    contentColor = Color(0xFF111318),
                                    onClick = { showStationGen = true },
                                )
                            }
                            if (showStationGen) {
                                QrStationGeneratorDialog(
                                    onNotify = onNotify,
                                    onDismiss = { showStationGen = false },
                                )
                            }
                        }
                    }

                    SettingsTab.GRAPHICS -> {
                        item {
                            val presets = GraphicsPreset.entries
                            val idx = presets.indexOf(draft.graphicsPreset).coerceAtLeast(0)
                            SettingsStepperRow(
                                label = "Device Preset",
                                value = draft.graphicsPreset.label,
                                onPrevious = {
                                    val p = presets[(idx - 1 + presets.size) % presets.size]
                                    draft = applyPreset(draft, p)
                                },
                                onNext = {
                                    val p = presets[(idx + 1) % presets.size]
                                    draft = applyPreset(draft, p)
                                },
                            )
                            Text(
                                text = draft.graphicsPreset.description,
                                color = palette.textSecondary,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        item {
                            SettingsSliderRow(
                                label = "Resolution Scale",
                                value = draft.resolutionScale,
                                valueRange = 0.50f..1.00f,
                                valueLabel = "${(draft.resolutionScale * 100).toInt()}%",
                                onValueChange = { draft = draft.copy(resolutionScale = it) },
                            )
                        }
                        item {
                            val fpsList = FpsLimit.entries
                            val idx = fpsList.indexOf(draft.fpsLimit).coerceAtLeast(0)
                            SettingsStepperRow(
                                label = "FPS Limit",
                                value = draft.fpsLimit.label,
                                onPrevious = { draft = draft.copy(fpsLimit = fpsList[(idx - 1 + fpsList.size) % fpsList.size]) },
                                onNext = { draft = draft.copy(fpsLimit = fpsList[(idx + 1) % fpsList.size]) },
                            )
                        }
                        item { ToggleStepper("Global Shadows", draft.shadowsEnabled) { draft = draft.copy(shadowsEnabled = it) } }
                        item { ToggleStepper("Weapon Sparks & Tracers", draft.sparksEnabled) { draft = draft.copy(sparksEnabled = it) } }
                        item { ToggleStepper("Post-Process Bloom", draft.postProcessEnabled) { draft = draft.copy(postProcessEnabled = it) } }
                        item { ToggleStepper("Motion Blur", draft.motionBlurEnabled) { draft = draft.copy(motionBlurEnabled = it) } }
                        item {
                            ToggleStepper("Thermal Saver (OPPO F11 · 15/30 FPS)", draft.oppoF11ThermalSaverEnabled) {
                                draft = draft.copy(oppoF11ThermalSaverEnabled = it)
                            }
                        }
                    }

                    SettingsTab.AUDIO -> {
                        item {
                            val director = remember { com.promyth74.armax.core.ArmaxEmotionalAudioDirector.getInstance(context) }
                            val activeState by director.currentState.collectAsState()
                            LaunchedEffect(draft.masterVolume, draft.emotionalScoreVolume, draft.horrorTensionVolume, draft.sfxVolume, draft.uiVolume) {
                                director.updateSettings(draft)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(palette.background.copy(alpha = 0.72f))
                                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = "HORROR-INSPIRED EMOTIONAL SCORE · ACTIVE: ${activeState.label.uppercase()}",
                                    color = palette.secondaryAccent,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    items(
                                        listOf(
                                            null to "AUTO",
                                            com.promyth74.armax.core.EmotionalAudioState.STATE_LOBBY to "LOBBY",
                                            com.promyth74.armax.core.EmotionalAudioState.STATE_STEALTH to "STEALTH",
                                            com.promyth74.armax.core.EmotionalAudioState.STATE_TENSION_RISING to "TENSION",
                                            com.promyth74.armax.core.EmotionalAudioState.STATE_COMBAT to "COMBAT",
                                            com.promyth74.armax.core.EmotionalAudioState.STATE_PANIC_CLUTCH to "PANIC",
                                        ),
                                    ) { (st, lbl) ->
                                        val isCurrent = st != null && st == activeState
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (isCurrent) palette.primaryAccent else palette.surface)
                                                .border(1.dp, if (isCurrent) palette.secondaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                                                .clickable {
                                                    director.auditionEmotionalState(st)
                                                    onNotify(if (st == null) "Score returned to automatic tracking." else "Auditioning ${st.label}")
                                                }
                                                .padding(horizontal = 9.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = lbl,
                                                color = if (isCurrent) Color(0xFF090907) else palette.textPrimary,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Black,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            SettingsSliderRow("Master Volume", draft.masterVolume, valueLabel = "${(draft.masterVolume * 100).toInt()}%") {
                                draft = draft.copy(masterVolume = it)
                            }
                        }
                        item {
                            SettingsSliderRow("Emotional Score (3-Stem BGM)", draft.emotionalScoreVolume, valueLabel = "${(draft.emotionalScoreVolume * 100).toInt()}%") {
                                draft = draft.copy(emotionalScoreVolume = it, musicVolume = it)
                            }
                        }
                        item {
                            SettingsSliderRow("Weapon & Combat SFX", draft.sfxVolume, valueLabel = "${(draft.sfxVolume * 100).toInt()}%") {
                                draft = draft.copy(sfxVolume = it)
                            }
                        }
                        item {
                            SettingsSliderRow("Horror Tension & Heartbeat", draft.horrorTensionVolume, valueLabel = "${(draft.horrorTensionVolume * 100).toInt()}%") {
                                draft = draft.copy(horrorTensionVolume = it)
                            }
                        }
                        item {
                            SettingsSliderRow("UI Clicks & Tabs", draft.uiVolume, valueLabel = "${(draft.uiVolume * 100).toInt()}%") {
                                draft = draft.copy(uiVolume = it)
                            }
                        }
                        item {
                            SettingsSliderRow("Quick-Chat Voice Cues", draft.voiceCalloutsVolume, valueLabel = "${(draft.voiceCalloutsVolume * 100).toInt()}%") {
                                draft = draft.copy(voiceCalloutsVolume = it)
                            }
                        }
                        item {
                            ToggleStepper("PTT Squad Voice Radio (UDP 7476)", draft.pttVoiceEnabled) {
                                draft = draft.copy(pttVoiceEnabled = it)
                            }
                        }
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            CustomAudioManagerPanel(
                                customAudio = draft.customAudio,
                                onUpdateAudio = { draft = draft.copy(customAudio = it) },
                                onNotify = onNotify,
                            )
                        }
                    }

                    SettingsTab.CONTROLS -> {
                        item { ToggleStepper("Gyro Aim", draft.gyroAimEnabled) { draft = draft.copy(gyroAimEnabled = it) } }
                        item {
                            val presets = ControlLayoutPreset.entries
                            val idx = presets.indexOf(draft.controlLayoutPreset).coerceAtLeast(0)
                            SettingsStepperRow(
                                label = "HUD Layout Preset",
                                value = draft.controlLayoutPreset.label,
                                onPrevious = { draft = draft.copy(controlLayoutPreset = presets[(idx - 1 + presets.size) % presets.size]) },
                                onNext = { draft = draft.copy(controlLayoutPreset = presets[(idx + 1) % presets.size]) },
                            )
                        }
                        item {
                            var showHudEditor by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("BGMI-Style Custom HUD Layout Editor", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("Active: ${draft.hudLayout.activeProfile.label} · Drag 14 controls, Scale & Opacity", color = palette.textSecondary, fontSize = 8.5.sp)
                                }
                                TacticalButton(
                                    text = "OPEN HUD EDITOR",
                                    accentColor = palette.secondaryAccent,
                                    contentColor = Color(0xFF111318),
                                    onClick = { showHudEditor = true },
                                )
                            }
                            if (showHudEditor) {
                                HudLayoutEditorDialog(
                                    initialLayout = draft.hudLayout,
                                    onSave = { updatedLayout ->
                                        draft = draft.copy(hudLayout = updatedLayout)
                                        showHudEditor = false
                                        onNotify("Saved ${updatedLayout.activeProfile.label} HUD layout! Tap SAVE CHANGES.")
                                    },
                                    onDismiss = { showHudEditor = false },
                                )
                            }
                        }
                        item { ToggleStepper("Auto-Fire On Target", draft.autoFireEnabled) { draft = draft.copy(autoFireEnabled = it) } }
                        item {
                            SettingsSliderRow("Gyro Sensitivity", draft.gyroSensitivity, 0.3f..2.0f, "${"%.1f".format(draft.gyroSensitivity)}x") {
                                draft = draft.copy(gyroSensitivity = it)
                            }
                        }
                        item {
                            SettingsSliderRow("Touch Look Sensitivity", draft.touchSensitivity, 0.3f..2.0f, "${"%.1f".format(draft.touchSensitivity)}x") {
                                draft = draft.copy(touchSensitivity = it)
                            }
                        }
                        item {
                            ToggleStepper("Master Vibration / Haptics", draft.vibrationEnabled) {
                                draft = draft.copy(vibrationEnabled = it)
                            }
                        }
                        item {
                            val levels = VibrationIntensity.entries
                            val idx = levels.indexOf(draft.vibrationIntensity).coerceAtLeast(0)
                            SettingsStepperRow(
                                label = "Haptic Intensity",
                                value = draft.vibrationIntensity.label,
                                onPrevious = { draft = draft.copy(vibrationIntensity = levels[(idx - 1 + levels.size) % levels.size]) },
                                onNext = { draft = draft.copy(vibrationIntensity = levels[(idx + 1) % levels.size]) },
                            )
                        }
                        item {
                            val haptics = remember { ArmaxHapticsEngine(context) }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                TacticalButton(
                                    text = "TEST 20ms",
                                    filled = false,
                                    onClick = { haptics.triggerWeaponPulse(HapticProfile.LIGHT_20MS, draft.vibrationEnabled, draft.vibrationIntensity) },
                                )
                                TacticalButton(
                                    text = "TEST 45ms",
                                    filled = false,
                                    onClick = { haptics.triggerWeaponPulse(HapticProfile.MEDIUM_45MS, draft.vibrationEnabled, draft.vibrationIntensity) },
                                )
                                TacticalButton(
                                    text = "TEST 90ms",
                                    filled = false,
                                    onClick = { haptics.triggerWeaponPulse(HapticProfile.HEAVY_90MS, draft.vibrationEnabled, draft.vibrationIntensity) },
                                )
                                TacticalButton(
                                    text = "HEADSHOT",
                                    accentColor = palette.secondaryAccent,
                                    onClick = { haptics.triggerHeadshotDoublePulse(draft.vibrationEnabled, draft.vibrationIntensity) },
                                )
                            }
                        }
                    }

                    SettingsTab.THEME -> {
                        item {
                            val options = TacticalFontOption.entries
                            val idx = options.indexOf(draft.theme.fontOption).coerceAtLeast(0)
                            SettingsStepperRow(
                                label = "Active Font Style",
                                value = if (draft.theme.fontOption == TacticalFontOption.CUSTOM_FILE) {
                                    draft.theme.customFontName ?: "Custom Font"
                                } else draft.theme.fontOption.label,
                                onPrevious = {
                                    draft = draft.copy(theme = draft.theme.copy(fontOption = options[(idx - 1 + options.size) % options.size]))
                                },
                                onNext = {
                                    draft = draft.copy(theme = draft.theme.copy(fontOption = options[(idx + 1) % options.size]))
                                },
                            )
                            Text(
                                text = "Built-in: 4 tactical fonts" + if (bundledFonts.isNotEmpty()) " + ${bundledFonts.size} in assets/fonts/" else " (import .ttf/.otf below)",
                                color = palette.textSecondary,
                                fontSize = 9.sp,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        item {
                            ColorSwatchRow("Primary Accent", draft.theme.primaryAccentHex) {
                                draft = draft.copy(theme = draft.theme.copy(primaryAccentHex = it))
                            }
                        }
                        item {
                            ColorSwatchRow("Secondary Accent", draft.theme.secondaryAccentHex) {
                                draft = draft.copy(theme = draft.theme.copy(secondaryAccentHex = it))
                            }
                        }
                        item {
                            ColorSwatchRow("Panel Background Tint", draft.theme.panelTintHex) {
                                draft = draft.copy(theme = draft.theme.copy(panelTintHex = it))
                            }
                        }
                        item {
                            ColorSwatchRow("Crosshair Color", draft.theme.crosshairColorHex) {
                                draft = draft.copy(theme = draft.theme.copy(crosshairColorHex = it))
                            }
                        }
                        item {
                            ColorSwatchRow("Hitmarker Color", draft.theme.hitmarkerColorHex) {
                                draft = draft.copy(theme = draft.theme.copy(hitmarkerColorHex = it))
                            }
                        }
                        item {
                            ColorSwatchRow("Headshot Color", draft.theme.headshotColorHex) {
                                draft = draft.copy(theme = draft.theme.copy(headshotColorHex = it))
                            }
                        }
                        item {
                            SettingsSliderRow(
                                label = "HUD Opacity",
                                value = draft.theme.hudOpacity,
                                valueRange = 0.25f..1.0f,
                                valueLabel = "${(draft.theme.hudOpacity * 100).toInt()}%",
                                onValueChange = { draft = draft.copy(theme = draft.theme.copy(hudOpacity = it)) },
                            )
                        }
                        item {
                            // Live mini reticle & hitmarker preview
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.background)
                                    .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(text = "LIVE HUD RETICLE PREVIEW", color = palette.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ReticlePreview("CROSS", Color(draft.theme.crosshairColorHex), draft.theme.hudOpacity)
                                    ReticlePreview("HIT", Color(draft.theme.hitmarkerColorHex), draft.theme.hudOpacity)
                                    ReticlePreview("HEAD", Color(draft.theme.headshotColorHex), draft.theme.hudOpacity)
                                }
                            }
                        }
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            ToggleStepper("Show Developer / Debug HUD Overlay", draft.showDebugHudOverlay) {
                                draft = draft.copy(showDebugHudOverlay = it)
                            }
                            Text(
                                text = "Displays ARCore/thermal telemetry, SIM target toggle, and TEST KNOCK button in combat.",
                                color = palette.textSecondary,
                                fontSize = 8.5.sp,
                            )
                        }
                    }

                    SettingsTab.SENSORS -> {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.background.copy(alpha = 0.7f))
                                    .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(text = "DETECTED BACKEND", color = palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (renderBackend == RenderBackend.ARCORE_OPTIONAL) "ARCORE INSTALLED (OPTIONAL)" else "NON-AR DEFAULT (CAMERAX + GYRO)",
                                    color = palette.tokenGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        item {
                            ToggleStepper("Auto-Enable ARCore If Supported", draft.autoArCoreIfAvailable) {
                                draft = draft.copy(autoArCoreIfAvailable = it)
                            }
                        }
                        item {
                            ToggleStepper("Compass + Gyro Sensor Fusion", draft.compassFusionEnabled) {
                                draft = draft.copy(compassFusionEnabled = it)
                            }
                        }
                        item {
                            ToggleStepper("GPS Safe-Zone Boundary", draft.gpsBoundaryEnabled) {
                                draft = draft.copy(gpsBoundaryEnabled = it)
                            }
                        }
                        item {
                            ToggleStepper("Offline GPS Direction Radar", draft.gpsRadarEnabled) {
                                draft = draft.copy(gpsRadarEnabled = it)
                            }
                        }
                        item {
                            ToggleStepper("Mini UAV Sweep Radar", draft.miniUavRadarVisible) {
                                draft = draft.copy(miniUavRadarVisible = it)
                            }
                        }
                        item {
                            ToggleStepper("Friendly-Fire HSV Blocker (TDM)", draft.friendlyFireBlockerEnabled) {
                                draft = draft.copy(friendlyFireBlockerEnabled = it)
                            }
                        }
                        item {
                            val teams = TeamColor.entries
                            val idx = teams.indexOf(draft.myTeamColor).coerceAtLeast(0)
                            SettingsStepperRow(
                                label = "Team Jersey Color",
                                value = draft.myTeamColor.label,
                                onPrevious = { draft = draft.copy(myTeamColor = teams[(idx - 1 + teams.size) % teams.size]) },
                                onNext = { draft = draft.copy(myTeamColor = teams[(idx + 1) % teams.size]) },
                            )
                        }
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Calibrated: ${draft.calibratedCompassOffsetDeg.toInt()}° · Red ${draft.calibratedRedHueDeg.toInt()}° · Blue ${draft.calibratedBlueHueDeg.toInt()}°",
                                    color = palette.textSecondary,
                                    fontSize = 9.sp,
                                )
                                TacticalButton(
                                    text = "LAUNCH 15s CALIBRATION",
                                    accentColor = palette.tokenGreen,
                                    onClick = onOpenCalibration,
                                )
                            }
                        }
                    }

                    SettingsTab.CUSTOM_ASSETS -> {
                        item {
                            var subTab by remember { mutableStateOf("LOADING") }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "LOADING" to "LOADING & FONT",
                                    "MODELS" to "3D MODELS (.GLB)",
                                    "AUDIO" to "CUSTOM AUDIO",
                                ).forEach { (key, label) ->
                                    val active = subTab == key
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (active) palette.secondaryAccent else palette.background)
                                            .border(1.dp, if (active) palette.secondaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                                            .clickable { subTab = key }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (active) Color(0xFF111318) else palette.textSecondary,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                        )
                                    }
                                }
                            }

                            when (subTab) {
                                "LOADING" -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CustomAssetSlotRow(
                                            title = "Custom Loading Background Image",
                                            subtitle = draft.loading.customBgImagePath?.substringAfterLast('/') ?: "Default topographic tactical backdrop",
                                            onImport = { bgImagePicker.launch(arrayOf("image/*")) },
                                            onClear = {
                                                CustomAssetsManager.clearCustomSlot(context, "loading_bg")
                                                draft = draft.copy(loading = draft.loading.copy(customBgImagePath = null))
                                                onNotify("Reset loading background to default.")
                                            },
                                        )
                                        CustomAssetSlotRow(
                                            title = "Custom Loading Music (.mp3/.ogg/.wav)",
                                            subtitle = draft.loading.customMusicPath?.substringAfterLast('/') ?: "Default bundled lobby loop",
                                            onImport = { loadingMusicPicker.launch(arrayOf("audio/*")) },
                                            onClear = {
                                                CustomAssetsManager.clearCustomSlot(context, "loading_bgm")
                                                draft = draft.copy(loading = draft.loading.copy(customMusicPath = null))
                                                onNotify("Reset loading music to default.")
                                            },
                                        )
                                        CustomAssetSlotRow(
                                            title = "Custom Typography Font (.ttf/.otf)",
                                            subtitle = draft.theme.customFontName ?: "Built-in: ${draft.theme.fontOption.label}",
                                            onImport = { fontPicker.launch(arrayOf("font/*", "application/octet-stream", "*/*")) },
                                            onClear = {
                                                CustomAssetsManager.clearCustomSlot(context, "custom_font")
                                                draft = draft.copy(
                                                    theme = draft.theme.copy(
                                                        fontOption = TacticalFontOption.TACTICAL_SANS,
                                                        customFontPath = null,
                                                        customFontName = null,
                                                    ),
                                                )
                                                onNotify("Reset font to Tactical Sans.")
                                            },
                                        )
                                        Text(
                                            text = "CUSTOM LOADING SCREEN TIP TEXT",
                                            color = palette.textPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        OutlinedTextField(
                                            value = draft.loading.customTipText,
                                            onValueChange = { draft = draft.copy(loading = draft.loading.copy(customTipText = it)) },
                                            placeholder = { Text("Enter your custom squad tip shown while loading...", fontSize = 10.sp) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = palette.secondaryAccent,
                                                unfocusedBorderColor = palette.hairline,
                                                focusedTextColor = palette.textPrimary,
                                                unfocusedTextColor = palette.textPrimary,
                                            ),
                                        )
                                    }
                                }

                                "MODELS" -> {
                                    Custom3dModelManagerPanel(
                                        customModels = draft.customModels,
                                        onUpdateModels = { draft = draft.copy(customModels = it) },
                                        onNotify = onNotify,
                                    )
                                }

                                "AUDIO" -> {
                                    CustomAudioManagerPanel(
                                        customAudio = draft.customAudio,
                                        onUpdateAudio = { draft = draft.copy(customAudio = it) },
                                        onNotify = onNotify,
                                    )
                                }
                            }
                        }
                    }

                    SettingsTab.CREDITS -> {
                        item { CreditsBlock(compact = true) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Persistent SAVE CHANGES / RESET TO DEFAULT bar (IMG_6ec3b032 style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TacticalButton(
                    text = "RESET TO DEFAULT",
                    filled = false,
                    onClick = {
                        draft = ArmaxSettings()
                        onResetSettings()
                    },
                )
                Spacer(modifier = Modifier.width(10.dp))
                TacticalButton(
                    text = "SAVE CHANGES",
                    accentColor = palette.secondaryAccent,
                    onClick = { onSaveSettings(draft) },
                )
            }
        }
    }
}

@Composable
private fun ToggleStepper(label: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    SettingsStepperRow(
        label = label,
        value = if (enabled) "ON" else "OFF",
        onPrevious = { onChange(!enabled) },
        onNext = { onChange(!enabled) },
    )
}

@Composable
private fun ColorSwatchRow(label: String, selectedHex: Long, onPick: (Long) -> Unit) {
    val palette = LocalArmaxPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label.uppercase(), color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SWATCH_COLORS) { hex ->
                val selected = hex == selectedHex
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else palette.hairline, CircleShape)
                        .clickable { onPick(hex) },
                )
            }
        }
    }
}

@Composable
private fun ReticlePreview(label: String, color: Color, opacity: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val tint = color.copy(alpha = opacity)
            drawLine(tint, Offset(c.x - 6f, c.y), Offset(c.x + 6f, c.y), strokeWidth = 2f)
            drawLine(tint, Offset(c.x, c.y - 6f), Offset(c.x, c.y + 6f), strokeWidth = 2f)
        }
        Text(text = label, color = color.copy(alpha = opacity), fontSize = 8.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun CustomAssetSlotRow(
    title: String,
    subtitle: String,
    onImport: () -> Unit,
    onClear: () -> Unit,
) {
    val palette = LocalArmaxPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(palette.background.copy(alpha = 0.6f))
            .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(text = subtitle, color = palette.textSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(modifier = Modifier.width(8.dp))
        TacticalButton(text = "IMPORT", accentColor = palette.secondaryAccent, onClick = onImport)
        Spacer(modifier = Modifier.width(6.dp))
        TacticalButton(text = "RESET", filled = false, onClick = onClear)
    }
}

private fun applyPreset(base: ArmaxSettings, preset: GraphicsPreset): ArmaxSettings = base.copy(
    graphicsPreset = preset,
    resolutionScale = preset.resolutionScale,
    fpsLimit = preset.targetFps,
    shadowsEnabled = preset.shadowsEnabled,
    sparksEnabled = preset.sparksEnabled,
    postProcessEnabled = preset.postProcessEnabled,
    motionBlurEnabled = preset.motionBlurEnabled,
    oppoF11ThermalSaverEnabled = if (preset == GraphicsPreset.LOW) true else base.oppoF11ThermalSaverEnabled,
    highlightRecorderEnabled = if (preset == GraphicsPreset.LOW) false else base.highlightRecorderEnabled,
)

/**
 * Full-screen landscape Credits tab honoring "Armax — Created by promyth 74"
 * and all bundled CC0/open-source creators & libraries.
 */
@Composable
fun CreditsContent(modifier: Modifier = Modifier) {
    val palette = LocalArmaxPalette.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(6.dp))
            .background(palette.surface.copy(alpha = 0.88f))
            .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { CreditsBlock(compact = false) }
    }
}

@Composable
private fun CreditsBlock(compact: Boolean) {
    val palette = LocalArmaxPalette.current
    val attributions = listOf(
        "Kenney Blaster Kit" to "CC0 1.0 · Core modular blasters, clips, targets & side silhouettes",
        "Quaternius Ultimate Gun Pack" to "CC0 · Realistic low-poly weapons & modular scopes/accessories",
        "Snake's Authentic Gun Sounds" to "Free Game Audio · Isolated 5.56 / 7.62x39 / 7.62x54R gunfire",
        "LoudAndClear (Ludustry)" to "Free Game License · Tactical weapon SFX, reloads, hitmarkers & UI",
        "Chisper Sci-Fi Weapons (Qvantor)" to "CC0 1.0 · Blaster, laser, railgun, EMP & electric stun SFX",
        "Google MediaPipe & CameraX" to "Apache-2.0 · Offline Pose tracking & native optical zoom",
        "Google Filament & SceneView" to "Apache-2.0 · Mobile PBR .glb 3D rendering reference pipeline",
        "ZXing & Near P2P Pattern" to "Apache-2.0 / MIT · Offline QR room pairing & UDP/TCP LAN sync",
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(palette.primaryAccent.copy(alpha = 0.14f))
                .border(1.dp, palette.primaryAccent, RoundedCornerShape(6.dp))
                .padding(if (compact) 12.dp else 18.dp),
        ) {
            Text(
                text = "ARMAX",
                color = palette.textPrimary,
                fontSize = if (compact) 20.sp else 30.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 5.sp,
            )
            Text(
                text = ArmaxBrand.CREDITS,
                color = palette.secondaryAccent,
                fontSize = if (compact) 12.sp else 15.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "100% Offline Native Android AR FPS LAN Multiplayer · Kotlin · Jetpack Compose · Room · DataStore · STRICT LANDSCAPE · API 30–35",
                color = palette.textSecondary,
                fontSize = 10.sp,
            )
        }

        Text(
            text = "OPEN-SOURCE & CC0 ATTRIBUTIONS",
            color = palette.secondaryAccent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp,
        )

        attributions.forEach { (title, desc) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.background.copy(alpha = 0.55f))
                    .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = title, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(12.dp))
                Text(text = desc, color = palette.textSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        CrashDiagnosticsCard()
    }
}

@Composable
private fun CrashDiagnosticsCard() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = LocalArmaxPalette.current
    var crashLog by remember { mutableStateOf(ArmaxCrashGuard.readLastCrash(context)) }
    var copiedNotice by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(palette.background.copy(alpha = 0.72f))
            .border(1.dp, if (crashLog != null) palette.primaryAccent else palette.hairline, RoundedCornerShape(6.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DIAGNOSTICS / LAST CRASH LOG",
                    color = if (crashLog != null) palette.primaryAccent else palette.secondaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp,
                )
                Text(
                    text = if (crashLog != null) "Stored locally in filesDir/last_crash.txt" else "No crash recorded on this device.",
                    color = palette.textSecondary,
                    fontSize = 9.sp,
                )
            }
            if (crashLog != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TacticalButton(
                        text = if (copiedNotice) "COPIED" else "COPY LOG",
                        accentColor = palette.secondaryAccent,
                        onClick = {
                            crashLog?.let {
                                clipboard.setText(AnnotatedString(it))
                                copiedNotice = true
                            }
                        },
                    )
                    TacticalButton(
                        text = "CLEAR",
                        filled = false,
                        onClick = {
                            ArmaxCrashGuard.clearLastCrash(context)
                            crashLog = null
                            copiedNotice = false
                        },
                    )
                }
            }
        }
        if (crashLog != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0A0E14))
                    .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
            ) {
                Text(
                    text = crashLog.orEmpty(),
                    color = Color(0xFFD5E3EE),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 12.sp,
                )
            }
        }
    }
}
