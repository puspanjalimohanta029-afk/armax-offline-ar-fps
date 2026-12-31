package com.promyth74.armax.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.DifficultyLevel
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.SquadSizeMode
import com.promyth74.armax.core.WeaponModelAsset
import com.promyth74.armax.economy.ChallengePeriod
import com.promyth74.armax.economy.DailyChallenge
import com.promyth74.armax.economy.WalletState
import com.promyth74.armax.render.KenneyPbrSkinPreset
import com.promyth74.armax.render.RenderBackend
import com.promyth74.armax.ui.components.BlasterShowcaseStage
import com.promyth74.armax.ui.components.RarityBadge
import com.promyth74.armax.ui.theme.ArmaxFonts
import com.promyth74.armax.ui.theme.BgmiColors
import com.promyth74.armax.ui.theme.BgmiPrimaryCtaButton
import com.promyth74.armax.ui.theme.ChamferedTacticalShape
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import com.promyth74.armax.ui.theme.tacticalGlassPanel

/**
 * Open, uncluttered BGMI 3D Hangar Lobby:
 * - Center ~60% stays COMPLETELY OPEN so the rotatable 3D Filament weapon stands out cleanly
 *   under warm amber key light & cool steel rim light (ZERO boxed card covering the weapon!).
 * - Left: ALL 5 primary modes simultaneously visible (FFA, TDM, BR, ZOMBIE SURVIVAL, DRONE ARENA)
 *   plus Difficulty Selector (RECRUIT/VETERAN/NIGHTMARE) & AI BOTS ON/OFF toggle + Squad/LAN panel.
 * - Right side: Daily Challenges + bold Battleground Gold START CTA.
 */
@Composable
fun MainLobbyContent(
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    squadMode: SquadSizeMode,
    onSelectSquadMode: (SquadSizeMode) -> Unit,
    difficulty: DifficultyLevel = DifficultyLevel.RECRUIT,
    onSelectDifficulty: (DifficultyLevel) -> Unit = {},
    aiBotsEnabled: Boolean = true,
    onToggleAiBots: (Boolean) -> Unit = {},
    equippedWeapon: WeaponModelAsset,
    skinTint: Color?,
    pbrSkin: KenneyPbrSkinPreset = KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL,
    attachments: List<com.promyth74.armax.render.ChildAttachmentSpec> = emptyList(),
    onSelectPbrSkin: (KenneyPbrSkinPreset) -> Unit = {},
    wallet: WalletState,
    challenges: List<DailyChallenge>,
    onClaimChallenge: (String) -> Unit,
    onOpenQrLan: () -> Unit,
    onOpenQrStations: () -> Unit = {},
    onOpenHudEditor: () -> Unit = {},
    onOpenCalibration: () -> Unit,
    onOpenBuildBlaster: () -> Unit,
    onStartDeploy: () -> Unit,
    renderBackend: RenderBackend,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current

    Box(modifier = modifier.fillMaxSize()) {
        // FULL-BLEED OPEN 3D HANGAR CENTER (rotatable Filament .glb weapon floating freely!)
        BlasterShowcaseStage(
            weapon = equippedWeapon,
            skinTint = skinTint,
            pbrSkin = pbrSkin,
            attachments = attachments,
            badgeText = "DRAG TO ROTATE 3D",
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.68f)
                .fillMaxHeight(0.88f)
                .padding(bottom = 24.dp),
        )

        // Subtle weapon name + 3 PBR skin pills floating cleanly BELOW the open 3D weapon
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.42f)
                .padding(bottom = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = equippedWeapon.displayName.uppercase(),
                    color = BgmiColors.TextPrimary,
                    fontFamily = ArmaxFonts.DisplayTeko,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                RarityBadge(rarity = equippedWeapon.rarity)
                Text(
                    text = "CUSTOMIZE ›",
                    color = BgmiColors.GoldHighlight,
                    fontFamily = ArmaxFonts.HudChakra,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(ChamferedTacticalShape(3.dp))
                        .background(BgmiColors.Obsidian.copy(alpha = 0.72f))
                        .border(1.dp, BgmiColors.BattlegroundGold.copy(alpha = 0.75f), ChamferedTacticalShape(3.dp))
                        .clickable(onClick = onOpenBuildBlaster)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                KenneyPbrSkinPreset.entries.forEach { skin ->
                    val active = skin == pbrSkin
                    val accent = if (skin == KenneyPbrSkinPreset.PROMYTH_GOLD_MYTHIC) BgmiColors.BattlegroundGold else Color(skin.rimHex)
                    Box(
                        modifier = Modifier
                            .clip(ChamferedTacticalShape(3.dp))
                            .background(if (active) accent.copy(alpha = 0.24f) else BgmiColors.Obsidian.copy(alpha = 0.68f))
                            .border(1.dp, if (active) accent else BgmiColors.PanelBorder, ChamferedTacticalShape(3.dp))
                            .clickable { onSelectPbrSkin(skin) }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = skin.shortLabel,
                            color = if (active) BgmiColors.TextPrimary else BgmiColors.TextSecondary,
                            fontFamily = ArmaxFonts.HudChakra,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Text(
                text = "${ArmaxBrand.CREDITS}  ·  ${if (renderBackend == RenderBackend.ARCORE_OPTIONAL) "ARCORE AUTO" else "NON-AR DEFAULT"}",
                color = BgmiColors.TextSecondary.copy(alpha = 0.72f),
                fontFamily = ArmaxFonts.BodyRajdhani,
                fontSize = 8.sp,
                letterSpacing = 0.6.sp,
            )
        }

        // LEFT FLOATING PANEL: All 5 Primary Modes Simultaneously + Difficulty + AI Bots + Squad/LAN
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(214.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tacticalGlassPanel(cut = 6.dp, alpha = 0.78f, activeGoldCorners = true)
                    .padding(horizontal = 7.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "OPERATIONS",
                        color = BgmiColors.BattlegroundGold,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )
                    Text(
                        text = selectedMode.tag,
                        color = BgmiColors.GoldHighlight,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // All 5 Primary Modes visible AT ONCE with ZERO clipping or hunting!
                val primaryModes = listOf(
                    Triple(GameMode.FREE_FOR_ALL, "FREE-FOR-ALL (FFA)", "01" to BgmiColors.BattlegroundGold),
                    Triple(GameMode.LAN_TDM, "TEAM DEATHMATCH", "02" to BgmiColors.RareBlue),
                    Triple(GameMode.BATTLE_ROYALE, "BATTLE ROYALE (BR)", "03" to Color(0xFFFF9800)),
                    Triple(GameMode.ZOMBIE_WAVE, "ZOMBIE SURVIVAL", "☣" to Color(0xFF76FF03)),
                    Triple(GameMode.SOLO_DRONES, "DRONE ARENA", "◈" to Color(0xFF00F5D4)),
                )
                primaryModes.forEach { (mode, displayTitle, badge) ->
                    val (glyph, accent) = badge
                    val active = mode == selectedMode
                    val isZombie = mode == GameMode.ZOMBIE_WAVE
                    val isDrone = mode == GameMode.SOLO_DRONES
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ChamferedTacticalShape(3.dp))
                            .background(
                                when {
                                    active && isZombie -> Color(0xFF76FF03).copy(alpha = 0.24f)
                                    active && isDrone -> Color(0xFF00F5D4).copy(alpha = 0.22f)
                                    active -> accent.copy(alpha = 0.22f)
                                    isZombie -> Color(0xFF1A2A0A).copy(alpha = 0.72f)
                                    else -> Color.Transparent
                                },
                            )
                            .border(
                                if (active || isZombie) 1.dp else 0.7.dp,
                                when {
                                    active -> accent
                                    isZombie -> Color(0xFF76FF03).copy(alpha = 0.72f)
                                    isDrone -> Color(0xFF00F5D4).copy(alpha = 0.45f)
                                    else -> BgmiColors.PanelBorder.copy(alpha = 0.50f)
                                },
                                ChamferedTacticalShape(3.dp),
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(ChamferedTacticalShape(2.dp))
                                    .background(accent.copy(alpha = if (isZombie || isDrone || active) 0.28f else 0.14f))
                                    .border(0.7.dp, accent.copy(alpha = 0.85f), ChamferedTacticalShape(2.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = glyph,
                                    color = accent,
                                    fontFamily = ArmaxFonts.HudChakra,
                                    fontSize = if (isZombie || isDrone) 9.sp else 7.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            Text(
                                text = displayTitle,
                                color = when {
                                    active -> Color.White
                                    isZombie -> Color(0xFFCCFF90)
                                    isDrone -> Color(0xFFB2EBF2)
                                    else -> BgmiColors.TextSecondary
                                },
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isZombie || isDrone) {
                            Text(
                                text = if (isZombie) "PVE" else "AIR",
                                color = BgmiColors.Obsidian,
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 6.5.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier
                                    .clip(ChamferedTacticalShape(2.dp))
                                    .background(accent)
                                    .padding(horizontal = 3.dp, vertical = 0.5.dp),
                            )
                        } else {
                            Text(
                                text = "${mode.maxPlayers}P",
                                color = if (active) accent else BgmiColors.TextSecondary,
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Difficulty Selector (RECRUIT default — fair & fun!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DifficultyLevel.entries.forEach { lvl ->
                        val active = lvl == difficulty
                        val lvlCol = when (lvl) {
                            DifficultyLevel.RECRUIT -> BgmiColors.TokenEmerald
                            DifficultyLevel.VETERAN -> BgmiColors.BattlegroundGold
                            DifficultyLevel.NIGHTMARE -> Color(0xFFFF5252)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(ChamferedTacticalShape(2.dp))
                                .background(if (active) lvlCol else Color(0xFF1A1F28))
                                .border(0.7.dp, lvlCol.copy(alpha = if (active) 1f else 0.4f), ChamferedTacticalShape(2.dp))
                                .clickable { onSelectDifficulty(lvl) }
                                .padding(vertical = 2.5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lvl.shortLabel,
                                color = if (active) BgmiColors.Obsidian else BgmiColors.TextSecondary,
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 6.5.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // AI BOTS: ON / OFF Toggle (for FFA / TDM / BR)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ChamferedTacticalShape(2.dp))
                        .background(if (aiBotsEnabled) Color(0xFF142A24) else Color(0xFF28191A))
                        .border(
                            0.7.dp,
                            if (aiBotsEnabled) BgmiColors.TokenEmerald.copy(alpha = 0.7f) else Color(0xFFFF5252).copy(alpha = 0.55f),
                            ChamferedTacticalShape(2.dp),
                        )
                        .clickable { onToggleAiBots(!aiBotsEnabled) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "AI BOTS (FFA/TDM/BR)",
                        color = BgmiColors.TextPrimary,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 6.8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (aiBotsEnabled) "ON" else "OFF",
                        color = if (aiBotsEnabled) BgmiColors.TokenEmerald else Color(0xFFFF8A80),
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Squad / Duo / Solo + Quick LAN/CAL/HUD Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tacticalGlassPanel(cut = 6.dp, alpha = 0.80f)
                    .padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    SquadSizeMode.entries.forEach { sm ->
                        val active = sm == squadMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(ChamferedTacticalShape(3.dp))
                                .background(if (active) BgmiColors.BattlegroundGold else Color(0xFF1F242D))
                                .clickable { onSelectSquadMode(sm) }
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sm.label,
                                color = if (active) BgmiColors.Obsidian else BgmiColors.TextSecondary,
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    repeat(ArmaxBrand.MAX_SQUAD_SIZE) { idx ->
                        val activeSlot = idx < squadMode.size
                        val isSelf = idx == 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(22.dp)
                                .clip(ChamferedTacticalShape(3.dp))
                                .background(
                                    when {
                                        isSelf -> BgmiColors.BattlegroundGold.copy(alpha = 0.22f)
                                        activeSlot -> Color(0xFF1F242D)
                                        else -> Color.Transparent
                                    },
                                )
                                .border(
                                    1.dp,
                                    when {
                                        isSelf -> BgmiColors.BattlegroundGold
                                        activeSlot -> BgmiColors.PanelBorder
                                        else -> BgmiColors.PanelBorder.copy(alpha = 0.3f)
                                    },
                                    ChamferedTacticalShape(3.dp),
                                )
                                .clickable(enabled = activeSlot && !isSelf, onClick = onOpenQrLan),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when {
                                    isSelf -> "YOU"
                                    activeSlot -> "+"
                                    else -> "—"
                                },
                                color = if (isSelf) BgmiColors.GoldHighlight else BgmiColors.TextSecondary,
                                fontFamily = ArmaxFonts.HudChakra,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    QuickUtilChip("HUD", BgmiColors.BattlegroundGold, onOpenHudEditor, Modifier.weight(1f))
                    QuickUtilChip("CAL 15s", BgmiColors.TokenEmerald, onOpenCalibration, Modifier.weight(1f))
                    QuickUtilChip("QR STN", BgmiColors.RareBlue, onOpenQrStations, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ChamferedTacticalShape(3.dp))
                        .background(BgmiColors.Obsidian.copy(alpha = 0.72f))
                        .border(1.dp, BgmiColors.BattlegroundGold.copy(alpha = 0.6f), ChamferedTacticalShape(3.dp))
                        .clickable(onClick = onOpenQrLan)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Default.QrCode2, "QR LAN", tint = BgmiColors.GoldHighlight, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "HOST / JOIN LAN · 1/${squadMode.size}",
                        color = BgmiColors.GoldHighlight,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        // RIGHT FLOATING PANEL: Compact Challenges + Armax Pass Strip + Battleground Gold START CTA
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(198.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .tacticalGlassPanel(cut = 6.dp, alpha = 0.74f)
                    .padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MISSIONS",
                        color = BgmiColors.BattlegroundGold,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = "T${wallet.passLevel}/50",
                        color = BgmiColors.TextPrimary,
                        fontFamily = ArmaxFonts.HudChakra,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                LinearProgressIndicator(
                    progress = { wallet.passProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = BgmiColors.BattlegroundGold,
                    trackColor = BgmiColors.PanelBorder,
                )
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(challenges.take(4)) { ch ->
                        val isWeekly = ch.period == ChallengePeriod.WEEKLY
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ChamferedTacticalShape(3.dp))
                                .background(BgmiColors.Obsidian.copy(alpha = 0.62f))
                                .border(
                                    1.dp,
                                    if (ch.completed && !ch.claimed) BgmiColors.BattlegroundGold
                                    else BgmiColors.PanelBorder.copy(alpha = 0.65f),
                                    ChamferedTacticalShape(3.dp),
                                )
                                .clickable(enabled = ch.completed && !ch.claimed) { onClaimChallenge(ch.id) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isWeekly) "W" else "D",
                                    color = if (isWeekly) BgmiColors.RareBlue else BgmiColors.BattlegroundGold,
                                    fontFamily = ArmaxFonts.HudChakra,
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = ch.title,
                                    color = BgmiColors.TextPrimary,
                                    fontFamily = ArmaxFonts.BodyRajdhani,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                when {
                                    ch.claimed -> Icon(Icons.Default.CheckCircle, "Claimed", tint = BgmiColors.TokenEmerald, modifier = Modifier.size(11.dp))
                                    ch.completed -> Text("CLAIM", color = BgmiColors.GoldHighlight, fontFamily = ArmaxFonts.HudChakra, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                    else -> Text("${ch.progress}/${ch.target}", color = BgmiColors.TextSecondary, fontFamily = ArmaxFonts.HudChakra, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            LinearProgressIndicator(
                                progress = { ch.fraction },
                                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                                color = if (isWeekly) BgmiColors.RareBlue else BgmiColors.BattlegroundGold,
                                trackColor = BgmiColors.PanelBorder,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Mode & Squad Pill directly above iconic Battleground Gold START button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .tacticalGlassPanel(cut = 4.dp, alpha = 0.85f, borderColor = BgmiColors.BattlegroundGold.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${selectedMode.shortLabel}  •  ${squadMode.label}  •  FPP/AR",
                    color = BgmiColors.GoldHighlight,
                    fontFamily = ArmaxFonts.HudChakra,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(5.dp))

            BgmiPrimaryCtaButton(
                text = "START",
                subtitle = "DEPLOY OFFLINE AR",
                onClick = onStartDeploy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            )
        }
    }
}

@Composable
private fun QuickUtilChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(ChamferedTacticalShape(3.dp))
            .background(BgmiColors.Obsidian.copy(alpha = 0.68f))
            .border(1.dp, accent.copy(alpha = 0.55f), ChamferedTacticalShape(3.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = accent,
            fontFamily = ArmaxFonts.HudChakra,
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
