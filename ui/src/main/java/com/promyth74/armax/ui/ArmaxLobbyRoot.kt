package com.promyth74.armax.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.promyth74.armax.core.ArmaxAssetCatalog
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.ArmaxCrashGuard
import com.promyth74.armax.core.ArmaxSettings
import com.promyth74.armax.core.ArmaxSettingsRepository
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.SquadSizeMode
import com.promyth74.armax.economy.ArmaxEconomyRepository
import com.promyth74.armax.economy.CrateOpenResult
import com.promyth74.armax.economy.DefaultEconomyCatalog
import com.promyth74.armax.economy.EconomyActionResult
import com.promyth74.armax.economy.WalletState
import com.promyth74.armax.network.LanRoomQrPayload
import com.promyth74.armax.network.QrPairingCodec
import com.promyth74.armax.render.ArCapabilityDetector
import com.promyth74.armax.render.RenderBackend
import com.promyth74.armax.ui.components.CurrencyPill
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.components.TopographicBackdrop
import com.promyth74.armax.ui.screens.ArCombatScreen
import com.promyth74.armax.ui.screens.ArmaxLoadingScreen
import com.promyth74.armax.ui.screens.ArmaxPassContent
import com.promyth74.armax.ui.screens.ArmaxSplashScreen
import com.promyth74.armax.ui.screens.BuildBlasterContent
import com.promyth74.armax.ui.screens.CalibrationWizardDialog
import com.promyth74.armax.ui.screens.CreditsContent
import com.promyth74.armax.ui.screens.LoadoutContent
import com.promyth74.armax.ui.screens.MainLobbyContent
import com.promyth74.armax.ui.screens.SettingsContent
import com.promyth74.armax.ui.screens.StoreContent
import com.promyth74.armax.ui.theme.ArmaxTheme
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AppStage { SPLASH, LOADING, LOBBY, COMBAT }

private enum class TopNavTab(val label: String) {
    PLAY("PLAY"),
    LOADOUT("LOADOUT"),
    BUILD_BLASTER("BUILD BLASTER"),
    ARMAX_PASS("ARMAX PASS"),
    STORE("STORE"),
    SETTINGS("SETTINGS"),
    CREDITS("CREDITS"),
}

/**
 * Complete strict-landscape Armax root host wiring:
 * - Animated Splash ("ARMAX — Created by promyth 74") -> Custom Loading Screen -> Main Lobby -> Live 720p AR Combat
 * - DataStore Settings + Dynamic Color/Font Theme Engine (with SAF .ttf/.otf font import)
 * - Room DB Offline Economy (Coins, Diamonds, Tokens, 50-Tier Pass, Store, Supply Crates)
 * - Offline ZXing QR LAN Quick-Join modal & 15s Sensor Calibration Wizard
 */
@Composable
fun ArmaxLobbyRoot(
    renderBackend: RenderBackend,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settingsRepo = remember { ArmaxSettingsRepository(context) }
    val economyRepo = remember { ArmaxEconomyRepository(context) }

    LaunchedEffect(Unit) {
        economyRepo.ensureSeeded()
    }

    val settings by settingsRepo.settingsFlow.collectAsState(initial = ArmaxSettings())
    val wallet by economyRepo.walletFlow.collectAsState(initial = WalletState())
    val ownedIds by economyRepo.ownedIdsFlow.collectAsState(initial = DefaultEconomyCatalog.starterOwnedIds)
    val challenges by economyRepo.challengesFlow.collectAsState(initial = DefaultEconomyCatalog.starterChallenges)
    val claimedPassKeys by economyRepo.claimedPassKeysFlow.collectAsState(initial = emptySet())

    val audioDirector = remember { com.promyth74.armax.core.ArmaxEmotionalAudioDirector.getInstance(context) }
    LaunchedEffect(settings) {
        audioDirector.updateSettings(settings)
    }

    val effectiveBackend = remember(settings.autoArCoreIfAvailable, renderBackend) {
        if (!settings.autoArCoreIfAvailable) RenderBackend.STANDARD_NON_AR
        else ArCapabilityDetector.selectBackend(context, true)
    }

    var stage by remember { mutableStateOf(AppStage.SPLASH) }
    var activeTab by remember { mutableStateOf(TopNavTab.PLAY) }
    var selectedMode by remember { mutableStateOf(GameMode.FREE_FOR_ALL) }
    var squadMode by remember { mutableStateOf(SquadSizeMode.SQUAD) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }
    var showQrStationDialog by remember { mutableStateOf(false) }
    var showHudEditorDialog by remember { mutableStateOf(false) }
    var showCalibrationDialog by remember { mutableStateOf(false) }
    var showDeployDialog by remember { mutableStateOf(false) }
    var lastCrateResult by remember { mutableStateOf<CrateOpenResult?>(null) }
    var unreadCrashReport by remember {
        mutableStateOf(
            if (ArmaxCrashGuard.hasUnreadCrash(context)) ArmaxCrashGuard.readLastCrash(context) else null,
        )
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600L)
            toastMessage = null
        }
    }

    val showToast: (String) -> Unit = { msg -> toastMessage = msg }

    val handleEconomyResult: (EconomyActionResult) -> Unit = { res ->
        when (res) {
            is EconomyActionResult.Success -> {
                if (res.crateResult != null) lastCrateResult = res.crateResult
                else showToast(res.message)
            }
            is EconomyActionResult.InsufficientFunds -> {
                showToast("Need ${res.required} ${res.currency.shortCode} (${res.currency.label})")
            }
            is EconomyActionResult.AlreadyOwned -> showToast(res.message)
            is EconomyActionResult.Locked -> showToast(res.message)
        }
    }

    var activePbrSkin by remember { mutableStateOf(com.promyth74.armax.render.KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL) }
    var activeBlasterAttachments by remember { mutableStateOf<List<com.promyth74.armax.render.ChildAttachmentSpec>>(emptyList()) }
    var trialWeaponOverride by remember { mutableStateOf<com.promyth74.armax.core.WeaponModelAsset?>(null) }
    val weaponsCatalog = remember { com.promyth74.armax.core.WeaponsCatalogLoader.loadFromAssets(context) }
    val equippedWeapon = remember(wallet.equippedBlasterId, weaponsCatalog) {
        weaponsCatalog.weapons.firstOrNull { it.id == wallet.equippedBlasterId }?.toWeaponModelAsset()
            ?: ArmaxAssetCatalog.realisticWeapons.firstOrNull { it.id == wallet.equippedBlasterId }
            ?: weaponsCatalog.weapons.firstOrNull { it.id == "ar_m416" }?.toWeaponModelAsset()
            ?: ArmaxAssetCatalog.realisticWeapons.first()
    }
    val combatWeapon = trialWeaponOverride ?: equippedWeapon

    ArmaxTheme(themeConfig = settings.theme) {
        val palette = LocalArmaxPalette.current

        Box(modifier = modifier.fillMaxSize()) {
            when (stage) {
                AppStage.SPLASH -> {
                    ArmaxSplashScreen(onComplete = { stage = AppStage.LOADING })
                }

                AppStage.LOADING -> {
                    ArmaxLoadingScreen(
                        loadingConfig = settings.loading,
                        musicVolume = settings.musicVolume,
                        onLoaded = { stage = AppStage.LOBBY },
                    )
                }

                AppStage.COMBAT -> {
                    ArCombatScreen(
                        mode = selectedMode,
                        squadMode = squadMode,
                        equippedWeapon = combatWeapon,
                        settings = settings,
                        pbrSkin = activePbrSkin,
                        attachments = activeBlasterAttachments,
                        onRecordMatchOutcome = { stats ->
                            val reward = economyRepo.recordMatchOutcome(
                                com.promyth74.armax.economy.MatchOutcomeReport(
                                    modeName = stats.mode.name,
                                    victory = stats.victory,
                                    placement = stats.placement,
                                    kills = stats.kills,
                                    headshots = stats.headshots,
                                    assists = stats.assists,
                                    deaths = stats.deaths,
                                    revives = stats.revives,
                                    waveCleared = stats.waveCleared,
                                ),
                            )
                            if (stats.mode == GameMode.SOLO_DRONES && stats.waveCleared > settings.bestDroneWave) {
                                settingsRepo.saveSettings(settings.copy(bestDroneWave = stats.waveCleared))
                            } else if (stats.mode == GameMode.ZOMBIE_WAVE && stats.waveCleared > settings.bestZombieWave) {
                                settingsRepo.saveSettings(settings.copy(bestZombieWave = stats.waveCleared))
                            }
                            reward
                        },
                        onExitToLobby = {
                            trialWeaponOverride = null
                            stage = AppStage.LOBBY
                        },
                    )
                }

                AppStage.LOBBY -> {
                    com.promyth74.armax.ui.theme.BgmiHangarBackdrop(modifier = Modifier.fillMaxSize())

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .displayCutoutPadding()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // TOP HORIZONTAL BGMI NAVIGATION BAR + STRICTLY HORIZONTAL CURRENCY PILLS
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                // Gold & Obsidian ARMAX emblem badge
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(com.promyth74.armax.ui.theme.ChamferedTacticalShape(5.dp))
                                        .background(com.promyth74.armax.ui.theme.BgmiColors.GoldCtaGradient)
                                        .clickable { activeTab = TopNavTab.PLAY },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "A",
                                        color = com.promyth74.armax.ui.theme.BgmiColors.Obsidian,
                                        fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.DisplayTeko,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                    )
                                }
                                Text(
                                    text = "ARMAX",
                                    color = com.promyth74.armax.ui.theme.BgmiColors.TextPrimary,
                                    fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.DisplayTeko,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    letterSpacing = 2.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                androidx.compose.foundation.lazy.LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    items(TopNavTab.entries.size) { idx ->
                                        val tab = TopNavTab.entries[idx]
                                        val isSelected = tab == activeTab
                                        Column(
                                            modifier = Modifier
                                                .clip(com.promyth74.armax.ui.theme.ChamferedTacticalShape(3.dp))
                                                .background(
                                                    if (isSelected) palette.primaryAccent.copy(alpha = 0.14f)
                                                    else Color.Transparent,
                                                )
                                                .clickable {
                                                    activeTab = tab
                                                    audioDirector.playUiClick(tabSwitch = true)
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = tab.label,
                                                color = if (isSelected) palette.secondaryAccent else palette.textSecondary,
                                                fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.HudChakra,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.5.sp,
                                                letterSpacing = 0.8.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .width(if (isSelected) 28.dp else 0.dp)
                                                    .height(2.dp)
                                                    .background(palette.primaryAccent),
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Strictly horizontal, non-wrapping currency row (AC / AD / AT)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                com.promyth74.armax.ui.theme.BgmiCurrencyPill("AC", wallet.coins.toString(), com.promyth74.armax.ui.theme.BgmiColors.BattlegroundGold)
                                com.promyth74.armax.ui.theme.BgmiCurrencyPill("AD", wallet.diamonds.toString(), com.promyth74.armax.ui.theme.BgmiColors.RareBlue)
                                com.promyth74.armax.ui.theme.BgmiCurrencyPill("AT", wallet.tokens.toString(), com.promyth74.armax.ui.theme.BgmiColors.HarvestAmber)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // ACTIVE SCREEN CONTENT
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            when (activeTab) {
                                TopNavTab.PLAY -> MainLobbyContent(
                                    selectedMode = selectedMode,
                                    onSelectMode = { selectedMode = it },
                                    squadMode = squadMode,
                                    onSelectSquadMode = { squadMode = it },
                                    difficulty = settings.difficulty,
                                    onSelectDifficulty = { lvl ->
                                        scope.launch { settingsRepo.saveSettings(settings.copy(difficulty = lvl)) }
                                    },
                                    aiBotsEnabled = settings.aiBotsEnabled,
                                    onToggleAiBots = { enabled ->
                                        scope.launch { settingsRepo.saveSettings(settings.copy(aiBotsEnabled = enabled)) }
                                    },
                                    equippedWeapon = equippedWeapon,
                                    skinTint = null,
                                    pbrSkin = activePbrSkin,
                                    attachments = activeBlasterAttachments,
                                    onSelectPbrSkin = { activePbrSkin = it },
                                    wallet = wallet,
                                    challenges = challenges,
                                    onClaimChallenge = { id ->
                                        scope.launch { handleEconomyResult(economyRepo.claimChallenge(id)) }
                                    },
                                    onOpenQrLan = { showQrDialog = true },
                                    onOpenQrStations = { showQrStationDialog = true },
                                    onOpenHudEditor = { showHudEditorDialog = true },
                                    onOpenCalibration = { showCalibrationDialog = true },
                                    onOpenBuildBlaster = { activeTab = TopNavTab.BUILD_BLASTER },
                                    onStartDeploy = { showDeployDialog = true },
                                    renderBackend = effectiveBackend,
                                )

                                TopNavTab.LOADOUT -> LoadoutContent(
                                    wallet = wallet,
                                    ownedIds = ownedIds,
                                    onEquip = { slot, itemId ->
                                        scope.launch {
                                            economyRepo.equipItem(slot, itemId)
                                            showToast("Equipped $itemId to $slot")
                                        }
                                    },
                                )

                                TopNavTab.BUILD_BLASTER -> BuildBlasterContent(
                                    wallet = wallet,
                                    ownedIds = ownedIds,
                                    onEquipBlaster = { blasterId ->
                                        scope.launch {
                                            economyRepo.equipItem("BLASTER", blasterId)
                                            showToast("Equipped $blasterId")
                                        }
                                    },
                                    onAttachmentsChanged = { next -> activeBlasterAttachments = next },
                                    onTryInAr = { weaponAsset ->
                                        trialWeaponOverride = weaponAsset
                                        stage = AppStage.COMBAT
                                    },
                                )

                                TopNavTab.ARMAX_PASS -> ArmaxPassContent(
                                    wallet = wallet,
                                    claimedPassKeys = claimedPassKeys,
                                    onUnlockElite = {
                                        scope.launch { handleEconomyResult(economyRepo.unlockElitePass()) }
                                    },
                                    onClaimReward = { reward ->
                                        scope.launch { handleEconomyResult(economyRepo.claimPassReward(reward)) }
                                    },
                                )

                                TopNavTab.STORE -> StoreContent(
                                    ownedIds = ownedIds,
                                    onBuyItem = { item ->
                                        scope.launch { handleEconomyResult(economyRepo.purchaseStoreItem(item)) }
                                    },
                                    onOpenCrate = { crate ->
                                        scope.launch { handleEconomyResult(economyRepo.openSupplyCrate(crate)) }
                                    },
                                    lastCrateResult = lastCrateResult,
                                    onDismissCrateResult = { lastCrateResult = null },
                                )

                                TopNavTab.SETTINGS -> SettingsContent(
                                    currentSettings = settings,
                                    renderBackend = effectiveBackend,
                                    onSaveSettings = { updated ->
                                        scope.launch {
                                            settingsRepo.saveSettings(updated)
                                            showToast("Settings saved offline!")
                                        }
                                    },
                                    onResetSettings = {
                                        scope.launch {
                                            settingsRepo.resetToDefaults()
                                            showToast("Settings reset to defaults.")
                                        }
                                    },
                                    onOpenCalibration = { showCalibrationDialog = true },
                                    onNotify = showToast,
                                )

                                TopNavTab.CREDITS -> CreditsContent()
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // COMPACT FOOTER CREDIT STRIP
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ArmaxBrand.CREDITS,
                                color = palette.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = "LVL ${wallet.playerLevel} · ${settings.graphicsPreset.label.uppercase()} · API 30–35",
                                color = palette.textSecondary.copy(alpha = 0.72f),
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }

            // Floating Toast Pill
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.secondaryAccent, RoundedCornerShape(4.dp))
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = toastMessage.orEmpty(),
                        color = palette.secondaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            // Offline Hotspot LAN Host & QR/Manual Join Dialog
            if (showQrDialog) {
                com.promyth74.armax.ui.screens.QrLanHostJoinDialog(
                    mode = selectedMode,
                    callsign = settings.callsign,
                    myTeam = settings.myTeamColor,
                    onMatchReady = { _, _ ->
                        showQrDialog = false
                        stage = AppStage.COMBAT
                    },
                    onNotify = showToast,
                    onDismiss = { showQrDialog = false },
                )
            }

            // Optional Printable Tactical QR Station Generator (Medkit / Airdrop / Recall Tower)
            if (showQrStationDialog) {
                com.promyth74.armax.ui.screens.QrStationGeneratorDialog(
                    onNotify = showToast,
                    onDismiss = { showQrStationDialog = false },
                )
            }

            // BGMI-Style Custom HUD Layout Editor (3 Saveable Profiles, DataStore-persisted)
            if (showHudEditorDialog) {
                com.promyth74.armax.ui.screens.HudLayoutEditorDialog(
                    initialLayout = settings.hudLayout,
                    onSave = { updatedLayout ->
                        scope.launch {
                            settingsRepo.saveSettings(settings.copy(hudLayout = updatedLayout))
                            showHudEditorDialog = false
                            showToast("HUD layout saved (${updatedLayout.activeProfile.label})!")
                        }
                    },
                    onDismiss = { showHudEditorDialog = false },
                )
            }

            // Deploy Readiness Dialog
            if (showDeployDialog) {
                Dialog(onDismissRequest = { showDeployDialog = false }) {
                    Column(
                        modifier = Modifier
                            .width(380.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surface)
                            .border(1.5.dp, palette.primaryAccent, RoundedCornerShape(8.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "DEPLOYMENT BRIEFING",
                            color = palette.primaryAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                        )
                        Text(
                            text = "MODE: ${selectedMode.label} (${squadMode.label})",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "BLASTER: ${equippedWeapon.displayName}  ·  PRESET: ${settings.graphicsPreset.label}",
                            color = palette.textSecondary,
                            fontSize = 10.sp,
                        )
                        Text(
                            text = "TRACKING: ${if (effectiveBackend == RenderBackend.ARCORE_OPTIONAL) "ARCore Auto-Enabled" else "Non-AR CameraX + Gyro"}",
                            color = palette.tokenGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TacticalButton(text = "BACK", filled = false, onClick = { showDeployDialog = false })
                            Spacer(modifier = Modifier.width(8.dp))
                            TacticalButton(
                                text = "LAN QR",
                                filled = false,
                                onClick = {
                                    showDeployDialog = false
                                    showQrDialog = true
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TacticalButton(
                                text = "ENTER AR COMBAT",
                                accentColor = palette.primaryAccent,
                                contentColor = Color.White,
                                onClick = {
                                    showDeployDialog = false
                                    stage = AppStage.COMBAT
                                },
                            )
                        }
                    }
                }
            }

            // 15-Second Pre-Match Sensor Calibration Wizard
            if (showCalibrationDialog) {
                CalibrationWizardDialog(
                    currentSettings = settings,
                    onSaveCalibration = { calibrated ->
                        scope.launch {
                            settingsRepo.saveSettings(calibrated)
                            showCalibrationDialog = false
                            showToast("Calibration locked: ${calibrated.calibratedCompassOffsetDeg.toInt()}° · ${calibrated.myTeamColor.label}")
                        }
                    },
                    onDismiss = { showCalibrationDialog = false },
                )
            }

            // Built-in On-Phone Previous Crash Report Dialog
            val activeCrashReport = unreadCrashReport
            if (stage == AppStage.LOBBY && activeCrashReport != null) {
                PreviousCrashReportDialog(
                    reportText = activeCrashReport,
                    onCopied = { showToast("Crash log copied to clipboard") },
                    onDismiss = {
                        ArmaxCrashGuard.markCrashDismissed(context)
                        unreadCrashReport = null
                    },
                )
            }
        }
    }
}

@Composable
private fun PreviousCrashReportDialog(
    reportText: String,
    onCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalArmaxPalette.current
    val clipboard = LocalClipboardManager.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface)
                .border(1.5.dp, palette.primaryAccent, RoundedCornerShape(8.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "PREVIOUS CRASH REPORT",
                    color = palette.primaryAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "Armax captured an unexpected close on your last run. Copy this log to share or view it later in Settings → Credits / Diagnostics.",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF0A0E14))
                    .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            ) {
                Text(
                    text = reportText,
                    color = Color(0xFFD5E3EE),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 12.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TacticalButton(
                    text = "COPY LOG",
                    accentColor = palette.secondaryAccent,
                    onClick = {
                        clipboard.setText(AnnotatedString(reportText))
                        onCopied()
                    },
                )
                Spacer(modifier = Modifier.width(8.dp))
                TacticalButton(
                    text = "DISMISS",
                    accentColor = palette.primaryAccent,
                    contentColor = Color.White,
                    onClick = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun OfflineQrLanDialog(
    mode: GameMode,
    onDismiss: () -> Unit,
) {
    val palette = LocalArmaxPalette.current
    val qrBitmap = remember(mode) {
        val payload = LanRoomQrPayload(
            hostIp = "192.168.43.1",
            roomCode = "ARMX74",
            mode = mode,
        )
        generateQrBitmap(QrPairingCodec.encode(payload), 260)
    }

    Dialog(onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier
                .width(440.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface)
                .border(1.5.dp, palette.secondaryAccent, RoundedCornerShape(8.dp))
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "Offline LAN QR Code",
                    modifier = Modifier
                        .size(144.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White)
                        .padding(6.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(text = "OFFLINE QR LAN ROOM", color = palette.secondaryAccent, fontSize = 13.sp, fontWeight = FontWeight.Black)
                Text(text = "ROOM CODE: ARMX74", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(text = "MODE: ${mode.label}", color = palette.textSecondary, fontSize = 10.sp)
                Text(text = "UDP 47470 · TCP 47471 · Zero internet required. Squadmates scan over your local Wi-Fi hotspot.", color = palette.textSecondary, fontSize = 9.sp)
                Spacer(modifier = Modifier.height(6.dp))
                TacticalButton(text = "CLOSE", accentColor = palette.primaryAccent, onClick = onDismiss)
            }
        }
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? = runCatching {
    val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
            bmp.setPixel(x, y, if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
    bmp
}.getOrNull()
