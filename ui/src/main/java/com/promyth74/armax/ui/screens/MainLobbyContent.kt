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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.SquadSizeMode
import com.promyth74.armax.core.WeaponModelAsset
import com.promyth74.armax.economy.ChallengePeriod
import com.promyth74.armax.economy.DailyChallenge
import com.promyth74.armax.economy.WalletState
import com.promyth74.armax.render.RenderBackend
import com.promyth74.armax.ui.components.BlasterShowcaseStage
import com.promyth74.armax.ui.components.RarityBadge
import com.promyth74.armax.ui.theme.LocalArmaxPalette

/**
 * Main Landscape Lobby mirroring 272b874dd330a68194ce83167985809e.png & BGMI/Free Fire ergonomics:
 * - Left: 6 numbered Mode Cards (FFA, TDM, BR, Drones, Zombies, Private LAN) + Solo/Duo/Squad + 1/4 Ready Up + QR/LAN shortcut
 * - Center: Interactive rotatable 3D showcase of the equipped weapon/blaster + active mode banner + pass bar
 * - Right: Daily & Weekly Challenges panel with live XP/Coin/Token progress bars + prominent START / DEPLOY CTA
 */
@Composable
fun MainLobbyContent(
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    squadMode: SquadSizeMode,
    onSelectSquadMode: (SquadSizeMode) -> Unit,
    equippedWeapon: WeaponModelAsset,
    skinTint: Color?,
    pbrSkin: com.promyth74.armax.render.KenneyPbrSkinPreset = com.promyth74.armax.render.KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL,
    onSelectPbrSkin: (com.promyth74.armax.render.KenneyPbrSkinPreset) -> Unit = {},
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

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // LEFT RAIL: Mode Card Carousel + Solo/Duo/Squad + 1/4 Ready Up + QR/LAN
        Column(
            modifier = Modifier
                .weight(1.06f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MODES · 06",
                        color = palette.primaryAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                    )
                    Text(
                        text = selectedMode.tag,
                        color = palette.textSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    items(GameMode.entries) { mode ->
                        val active = mode == selectedMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (active) palette.primaryAccent else palette.surface.copy(alpha = 0.90f),
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (active) palette.primaryAccent else palette.hairline,
                                    shape = RoundedCornerShape(4.dp),
                                )
                                .clickable { onSelectMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = mode.code,
                                    color = if (active) Color.White else palette.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                Column {
                                    Text(
                                        text = mode.label,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        color = if (active) Color.White.copy(alpha = 0.85f) else palette.textSecondary,
                                        fontSize = 8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = "${mode.maxPlayers}P",
                                color = if (active) Color.White else palette.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Squad / Duo / Solo Selector + 1/4 Ready Up + Quick QR/LAN
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.surface.copy(alpha = 0.92f))
                    .border(1.dp, palette.hairline, RoundedCornerShape(5.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SquadSizeMode.entries.forEach { sm ->
                        val active = sm == squadMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) palette.secondaryAccent else palette.surfaceElevated)
                                .clickable { onSelectSquadMode(sm) }
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sm.label,
                                color = if (active) Color(0xFF111318) else palette.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "READY UP · 1/${squadMode.size}",
                        color = palette.tokenGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.secondaryAccent.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                .clickable(onClick = onOpenHudEditor)
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "HUD",
                                color = palette.secondaryAccent,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.diamondCyan.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                .clickable(onClick = onOpenQrStations)
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "QR STN",
                                color = palette.diamondCyan,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.tokenGreen.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                .clickable(onClick = onOpenCalibration)
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "CAL 15s",
                                color = palette.tokenGreen,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.secondaryAccent.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                .clickable(onClick = onOpenQrLan)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = "QR LAN",
                                tint = palette.secondaryAccent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "QR / LAN",
                                color = palette.secondaryAccent,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(ArmaxBrand.MAX_SQUAD_SIZE) { idx ->
                        val activeSlot = idx < squadMode.size
                        val isSelf = idx == 0
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        isSelf -> palette.primaryAccent.copy(alpha = 0.22f)
                                        activeSlot -> palette.surfaceElevated.copy(alpha = 0.65f)
                                        else -> Color.Transparent
                                    },
                                )
                                .border(
                                    1.dp,
                                    when {
                                        isSelf -> palette.primaryAccent
                                        activeSlot -> palette.hairline
                                        else -> palette.hairline.copy(alpha = 0.35f)
                                    },
                                    RoundedCornerShape(3.dp),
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
                                color = if (isSelf) palette.textPrimary else palette.textSecondary.copy(alpha = if (activeSlot) 0.9f else 0.35f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        // CENTER STAGE: Interactive 3D Rotatable Weapon Showcase + Status + Pass Bar
        Box(
            modifier = Modifier
                .weight(1.36f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.surfaceElevated.copy(alpha = 0.40f),
                            palette.crimsonDeep.copy(alpha = 0.26f),
                            palette.surface.copy(alpha = 0.85f),
                        ),
                    ),
                )
                .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                .padding(12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "● OFFLINE LAN READY",
                        color = palette.tokenGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = if (renderBackend == RenderBackend.ARCORE_OPTIONAL) "ARCORE AUTO" else "NON-AR DEFAULT",
                        color = palette.secondaryAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // Interactive rotatable 3D Kenney Blaster showcase with 3-point studio lighting
                BlasterShowcaseStage(
                    weapon = equippedWeapon,
                    skinTint = skinTint,
                    pbrSkin = pbrSkin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )

                // 3-Skin PBR Finish Switcher (Kenney Clean Tactical / Cyber Phonk Neon / Promyth Gold/Mythic)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    com.promyth74.armax.render.KenneyPbrSkinPreset.entries.forEach { skin ->
                        val active = skin == pbrSkin
                        val accent = Color(skin.rimHex)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) accent.copy(alpha = 0.24f) else palette.background.copy(alpha = 0.72f))
                                .border(1.dp, if (active) accent else palette.hairline, RoundedCornerShape(3.dp))
                                .clickable { onSelectPbrSkin(skin) }
                                .padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = skin.shortLabel,
                                color = if (active) Color.White else palette.textSecondary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp,
                            )
                        }
                    }
                }

                // Equipped blaster info bar + quick Customize shortcut
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surface.copy(alpha = 0.85f))
                        .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = equippedWeapon.displayName.uppercase(),
                                color = palette.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            RarityBadge(rarity = equippedWeapon.rarity)
                        }
                        Text(
                            text = "MODE: ${selectedMode.label}  ·  DMG ${equippedWeapon.baseDamage}  ·  MAG ${equippedWeapon.magazineSize}",
                            color = palette.textSecondary,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "CUSTOMIZE ›",
                        color = palette.secondaryAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .border(1.dp, palette.secondaryAccent.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                            .clickable(onClick = onOpenBuildBlaster)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Armax Pass Strip
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (wallet.elitePassUnlocked) "ARMAX ELITE PASS · TIER ${wallet.passLevel}/50" else "ARMAX PASS · TIER ${wallet.passLevel}/50",
                            color = palette.textPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${wallet.passXp} / ${wallet.passXpPerLevel} XP",
                            color = palette.primaryAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    LinearProgressIndicator(
                        progress = { wallet.passProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = palette.primaryAccent,
                        trackColor = palette.hairline,
                    )
                }
            }
        }

        // RIGHT RAIL: Daily & Weekly Challenges + Prominent START / DEPLOY Button
        Column(
            modifier = Modifier
                .weight(1.06f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DAILY & WEEKLY CHALLENGES",
                    color = palette.primaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(5.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    items(challenges) { ch ->
                        val isWeekly = ch.period == ChallengePeriod.WEEKLY
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.surface.copy(alpha = 0.92f))
                                .border(
                                    1.dp,
                                    when {
                                        ch.completed && !ch.claimed -> palette.secondaryAccent
                                        isWeekly -> palette.diamondCyan.copy(alpha = 0.35f)
                                        else -> palette.hairline
                                    },
                                    RoundedCornerShape(4.dp),
                                )
                                .clickable(enabled = ch.completed && !ch.claimed) { onClaimChallenge(ch.id) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isWeekly) "W" else "D",
                                    color = if (isWeekly) palette.diamondCyan else palette.primaryAccent,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(2.dp))
                                        .background((if (isWeekly) palette.diamondCyan else palette.primaryAccent).copy(alpha = 0.16f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = ch.title,
                                    color = palette.textPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (ch.claimed) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Claimed",
                                        tint = palette.tokenGreen,
                                        modifier = Modifier.size(13.dp),
                                    )
                                } else if (ch.completed) {
                                    Text(
                                        text = "CLAIM",
                                        color = palette.secondaryAccent,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                } else {
                                    Text(
                                        text = "${ch.progress}/${ch.target}",
                                        color = palette.textSecondary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { ch.fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp),
                                color = if (ch.completed) palette.secondaryAccent else if (isWeekly) palette.diamondCyan else palette.primaryAccent,
                                trackColor = palette.hairline,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "+${ch.rewardXp} XP · +${ch.rewardCoins} AC · +${ch.rewardTokens} AT",
                                color = palette.textSecondary,
                                fontSize = 8.sp,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Prominent Bottom-Right START / DEPLOY CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(palette.secondaryAccent, palette.primaryAccent),
                        ),
                    )
                    .clickable(onClick = onStartDeploy),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${selectedMode.shortLabel} · ${squadMode.label}",
                        color = Color(0xFF111318).copy(alpha = 0.8f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = "START / DEPLOY",
                        color = Color(0xFF111318),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp,
                    )
                }
            }
        }
    }
}
