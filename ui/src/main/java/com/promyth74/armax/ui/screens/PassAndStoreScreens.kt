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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.promyth74.armax.economy.CrateOpenResult
import com.promyth74.armax.economy.CurrencyType
import com.promyth74.armax.economy.DefaultEconomyCatalog
import com.promyth74.armax.economy.PassReward
import com.promyth74.armax.economy.PassTrack
import com.promyth74.armax.economy.StoreCategory
import com.promyth74.armax.economy.StoreItem
import com.promyth74.armax.economy.SupplyCrate
import com.promyth74.armax.economy.WalletState
import com.promyth74.armax.ui.components.RarityBadge
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.LocalArmaxPalette

/**
 * 50-Tier Armax Elite Pass screen with Free + Diamond-unlockable offline track.
 */
@Composable
fun ArmaxPassContent(
    wallet: WalletState,
    claimedPassKeys: Set<String>,
    onUnlockElite: () -> Unit,
    onClaimReward: (PassReward) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val tiers = DefaultEconomyCatalog.passTiers

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(palette.crimsonDeep.copy(alpha = 0.7f), palette.surfaceElevated),
                    ),
                )
                .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SEASON 01 · ARMAX ELITE PASS (50 TIERS)",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "100% Offline progression · Earn XP from Solo Drones, Zombie Waves & LAN Matches",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "TIER ${wallet.passLevel} / 50",
                        color = palette.secondaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                    )
                    LinearProgressIndicator(
                        progress = { wallet.passProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = palette.primaryAccent,
                        trackColor = palette.hairline,
                    )
                    Text(
                        text = "${wallet.passXp}/${wallet.passXpPerLevel} XP",
                        color = palette.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            if (wallet.elitePassUnlocked) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.tokenGreen.copy(alpha = 0.18f))
                        .border(1.dp, palette.tokenGreen, RoundedCornerShape(4.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(text = "ELITE ACTIVE ✓", color = palette.tokenGreen, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            } else {
                TacticalButton(
                    text = "UNLOCK ELITE · ${DefaultEconomyCatalog.ELITE_PASS_DIAMOND_COST} AD",
                    accentColor = palette.diamondCyan,
                    onClick = onUnlockElite,
                )
            }
        }

        // Scrollable 50-Tier Dual Track
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Fixed Track Labels (sized cleanly with centered text so ZERO clipping on 16:9 / 19.5:9 / 20:9)
            Column(
                modifier = Modifier
                    .width(82.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(com.promyth74.armax.ui.theme.ChamferedTacticalShape(5.dp))
                        .background(palette.surface.copy(alpha = 0.88f))
                        .border(1.dp, palette.hairline, com.promyth74.armax.ui.theme.ChamferedTacticalShape(5.dp))
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "FREE\nTRACK",
                        color = palette.textSecondary,
                        fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.HudChakra,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(com.promyth74.armax.ui.theme.ChamferedTacticalShape(5.dp))
                        .background(palette.primaryAccent.copy(alpha = 0.16f))
                        .border(1.5.dp, palette.primaryAccent, com.promyth74.armax.ui.theme.ChamferedTacticalShape(5.dp))
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "ELITE\nTRACK",
                        color = palette.secondaryAccent,
                        fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.HudChakra,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }

            LazyRow(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tiers, key = { it.tier }) { passTier ->
                    val reached = wallet.passLevel >= passTier.tier
                    Column(
                        modifier = Modifier
                            .width(126.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (reached) palette.primaryAccent else palette.surfaceElevated),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "TIER ${passTier.tier}",
                                color = if (reached) Color.White else palette.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        PassRewardCard(
                            reward = passTier.freeReward,
                            reached = reached,
                            unlocked = true,
                            claimed = claimedPassKeys.contains("${passTier.tier}_${PassTrack.FREE.name}"),
                            onClaim = { onClaimReward(passTier.freeReward) },
                            modifier = Modifier.weight(1f),
                        )
                        PassRewardCard(
                            reward = passTier.eliteReward,
                            reached = reached,
                            unlocked = wallet.elitePassUnlocked,
                            claimed = claimedPassKeys.contains("${passTier.tier}_${PassTrack.ELITE.name}"),
                            onClaim = { onClaimReward(passTier.eliteReward) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PassRewardCard(
    reward: PassReward,
    reached: Boolean,
    unlocked: Boolean,
    claimed: Boolean,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val rarityColor = Color(reward.rarity.tintHex)
    val canClaim = reached && unlocked && !claimed

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(
                when {
                    claimed -> palette.surface.copy(alpha = 0.65f)
                    canClaim -> rarityColor.copy(alpha = 0.16f)
                    else -> palette.surface.copy(alpha = 0.90f)
                },
            )
            .border(
                width = if (canClaim) 1.5.dp else 1.dp,
                color = if (canClaim) rarityColor else palette.hairline,
                shape = RoundedCornerShape(5.dp),
            )
            .clickable(enabled = canClaim, onClick = onClaim)
            .padding(8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RarityBadge(rarity = reward.rarity)
            when {
                claimed -> Icon(Icons.Default.CheckCircle, "Claimed", tint = palette.tokenGreen, modifier = Modifier.size(14.dp))
                !unlocked || !reached -> Icon(Icons.Default.Lock, "Locked", tint = palette.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(13.dp))
            }
        }
        Column {
            Text(
                text = reward.title,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = reward.subtitle,
                color = palette.textSecondary,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = when {
                claimed -> "CLAIMED"
                canClaim -> "TAP TO CLAIM"
                !unlocked -> "ELITE LOCKED"
                else -> "REACH TIER ${reward.tier}"
            },
            color = when {
                claimed -> palette.tokenGreen
                canClaim -> palette.secondaryAccent
                else -> palette.textSecondary.copy(alpha = 0.7f)
            },
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

/**
 * Offline Armax Store & Supply Drops with transparent drop-rate percentages before opening.
 */
@Composable
fun StoreContent(
    ownedIds: Set<String>,
    onBuyItem: (StoreItem) -> Unit,
    onOpenCrate: (SupplyCrate) -> Unit,
    lastCrateResult: CrateOpenResult?,
    onDismissCrateResult: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    var activeCategory by remember { mutableStateOf(StoreCategory.WEAPONS) }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Horizontal Category Tabs
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(StoreCategory.entries) { cat ->
                val selected = cat == activeCategory
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (selected) palette.primaryAccent else palette.surface)
                        .border(1.dp, if (selected) palette.primaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                        .clickable { activeCategory = cat }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = cat.label,
                        color = if (selected) Color.White else palette.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.9.sp,
                    )
                }
            }
        }

        if (activeCategory == StoreCategory.SUPPLY_CRATES) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(DefaultEconomyCatalog.supplyCrates) { crate ->
                    SupplyCrateCard(crate = crate, onOpen = { onOpenCrate(crate) })
                }
            }
        } else {
            val filtered = DefaultEconomyCatalog.storeItems.filter { it.category == activeCategory }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    val isOwned = ownedIds.contains(item.id)
                    StoreItemCard(
                        item = item,
                        owned = isOwned,
                        onBuy = { onBuyItem(item) },
                    )
                }
            }
        }
    }

    if (lastCrateResult != null) {
        Dialog(onDismissRequest = onDismissCrateResult) {
            val tint = Color(lastCrateResult.rolledRarity.tintHex)
            Column(
                modifier = Modifier
                    .width(360.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surface)
                    .border(2.dp, tint, RoundedCornerShape(8.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = lastCrateResult.crateName.uppercase(),
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                RarityBadge(rarity = lastCrateResult.rolledRarity)
                Text(
                    text = lastCrateResult.rewardName,
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "+${lastCrateResult.bonusCoins} AC" +
                        if (lastCrateResult.bonusTokens > 0) "  ·  +${lastCrateResult.bonusTokens} AT" else "",
                    color = palette.secondaryAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                TacticalButton(
                    text = "COLLECT REWARD",
                    accentColor = tint,
                    onClick = onDismissCrateResult,
                )
            }
        }
    }
}

@Composable
private fun StoreItemCard(
    item: StoreItem,
    owned: Boolean,
    onBuy: () -> Unit,
) {
    val palette = LocalArmaxPalette.current
    val currencyColor = Color(item.currency.colorHex)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(palette.surface.copy(alpha = 0.94f))
            .border(1.dp, if (owned) palette.tokenGreen.copy(alpha = 0.6f) else palette.hairline, RoundedCornerShape(5.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RarityBadge(rarity = item.rarity)
            if (owned) {
                Text(text = "OWNED", color = palette.tokenGreen, fontSize = 8.sp, fontWeight = FontWeight.Black)
            }
        }
        Column {
            Text(
                text = item.name,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.description,
                color = palette.textSecondary,
                fontSize = 9.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(if (owned) palette.surfaceElevated else currencyColor.copy(alpha = 0.2f))
                .border(1.dp, if (owned) palette.hairline else currencyColor, RoundedCornerShape(3.dp))
                .clickable(enabled = !owned, onClick = onBuy)
                .padding(vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (owned) "IN ARMORY" else if (item.price == 0) "FREE · CLAIM" else "${item.price} ${item.currency.shortCode}",
                color = if (owned) palette.textSecondary else currencyColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun SupplyCrateCard(
    crate: SupplyCrate,
    onOpen: () -> Unit,
) {
    val palette = LocalArmaxPalette.current
    val accent = Color(crate.accentHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(palette.surface.copy(alpha = 0.94f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = crate.name.uppercase(), color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black)
            Text(text = crate.description, color = palette.textSecondary, fontSize = 10.sp)
            Spacer(modifier = Modifier.height(4.dp))
            TacticalButton(
                text = "OPEN CRATE · ${crate.price} ${crate.currency.shortCode}",
                accentColor = accent,
                onClick = onOpen,
            )
        }

        // Transparent drop-rate table BEFORE opening
        Column(
            modifier = Modifier
                .weight(1.25f)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.background.copy(alpha = 0.65f))
                .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = "TRANSPARENT DROP RATES (TOTAL 100%)",
                color = palette.textSecondary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.7.sp,
            )
            crate.odds.forEach { odd ->
                val tint = Color(odd.rarity.tintHex)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${odd.rarity.label} · ${odd.poolLabel}",
                        color = tint,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${"%.1f".format(odd.percent)}%",
                        color = palette.textPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        }
    }
}
