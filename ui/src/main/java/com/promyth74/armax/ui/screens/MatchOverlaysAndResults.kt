package com.promyth74.armax.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.economy.MatchRewardSummary
import com.promyth74.armax.gameplay.HealingCastState
import com.promyth74.armax.gameplay.HealingItem
import com.promyth74.armax.gameplay.MatchSummaryStats
import com.promyth74.armax.gameplay.TagCardEvent
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.LocalArmaxPalette

/**
 * Safety boundary reminder banner shown at every match start.
 */
@Composable
fun SafetyBoundaryBanner(
    radiusMeters: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1A1408).copy(alpha = 0.94f))
            .border(1.5.dp, palette.secondaryAccent, RoundedCornerShape(6.dp))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = "⚠", color = palette.secondaryAccent, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Column {
            Text(
                text = "PLAY SAFE — WATCH YOUR SURROUNDINGS",
                color = palette.secondaryAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
            )
            Text(
                text = "Stay clear of traffic, stairs & obstacles · Arena radius: ${radiusMeters}m",
                color = palette.textPrimary,
                fontSize = 9.sp,
            )
        }
    }
}

/**
 * Light Wars AR-style Tag Card flash overlay triggered on elimination.
 */
@Composable
fun TagCardFlashOverlay(
    event: TagCardEvent,
    modifier: Modifier = Modifier,
) {
    val accent = Color(event.accentHex)
    Column(
        modifier = modifier
            .width(300.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF141821).copy(alpha = 0.96f), accent.copy(alpha = 0.35f)),
                ),
            )
            .border(2.dp, accent, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = if (event.isHeadshot) "HEADSHOT ELIMINATION · ${event.tagCardTitle}" else event.tagCardTitle,
            color = accent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp,
        )
        Text(
            text = "${event.attackerCallsign}  ✕  ${event.victimCallsign}",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
        )
        Text(
            text = "WEAPON: ${event.weaponName.uppercase()}",
            color = Color(0xFFD0D7E2),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * BGMI / Free Fire Consumables & Healing Wheel.
 */
@Composable
fun ConsumablesWheelOverlay(
    onSelect: (HealingItem) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface.copy(alpha = 0.94f))
            .border(1.5.dp, palette.tokenGreen, RoundedCornerShape(10.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "CONSUMABLES & BOOST",
            color = palette.tokenGreen,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HealingItem.entries.forEach { item ->
                val tint = Color(item.colorHex)
                Column(
                    modifier = Modifier
                        .width(86.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.background)
                        .border(1.dp, tint, RoundedCornerShape(6.dp))
                        .clickable {
                            onSelect(item)
                            onDismiss()
                        }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(text = item.shortLabel, color = tint, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text(
                        text = when (item) {
                            HealingItem.BANDAGE -> "+15 (≤75)"
                            HealingItem.MEDKIT -> "FULL 100"
                            HealingItem.ENERGY_DRINK -> "+45 BOOST"
                            HealingItem.SHIELD_CELL -> "+40 SHLD"
                        },
                        color = palette.textPrimary,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(text = "${item.castMs / 1000}s cast", color = palette.textSecondary, fontSize = 7.5.sp)
                }
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(palette.surfaceElevated)
                .clickable(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Text(text = "CANCEL", color = palette.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Black)
        }
    }
}

/**
 * Active Healing Cast Bar (shows remaining time; cancelled if player fires or sprints).
 */
@Composable
fun HealingCastBar(
    cast: HealingCastState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = Color(cast.item.colorHex)
    Column(
        modifier = modifier
            .width(220.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.80f))
            .border(1.dp, tint, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "USING ${cast.item.shortLabel}", color = tint, fontSize = 9.sp, fontWeight = FontWeight.Black)
            Text(
                text = "${"%.1f".format(cast.remainingMs / 1000f)}s  ✕",
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onCancel),
            )
        }
        LinearProgressIndicator(
            progress = { cast.progress },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = tint,
            trackColor = Color.White.copy(alpha = 0.18f),
        )
    }
}

/**
 * DBNO Knocked crawler HUD tint + 30s bleed-out + Hold REVIVE 5s action (-> 30 HP).
 */
@Composable
fun DbnoKnockedOverlay(
    bleedRemainingMs: Long,
    reviveProgress: Float,
    isReviving: Boolean,
    onReviveTapToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF6B000A).copy(alpha = 0.34f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF14080A).copy(alpha = 0.94f))
                .border(2.dp, palette.primaryAccent, RoundedCornerShape(8.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "KNOCKED DOWN (DBNO)",
                color = palette.primaryAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = "BLEED-OUT: ${"%.1f".format(bleedRemainingMs / 1000f)}s · Distress ping sent to squad (<5m)",
                color = palette.secondaryAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
            if (isReviving) {
                LinearProgressIndicator(
                    progress = { reviveProgress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                    color = palette.tokenGreen,
                    trackColor = Color.White.copy(alpha = 0.2f),
                )
            }
            TacticalButton(
                text = if (isReviving) "REVIVING... ${(reviveProgress * 100).toInt()}%" else "SIMULATE SQUAD REVIVE (5s → 30 HP)",
                accentColor = palette.tokenGreen,
                contentColor = Color(0xFF111318),
                onClick = onReviveTapToggle,
            )
        }
    }
}

/**
 * Post-match Results, MVP Leaderboard, Armax Victory celebration, and Room DB Rewards Summary.
 */
@Composable
fun MatchResultsMvpOverlay(
    stats: MatchSummaryStats,
    rewards: MatchRewardSummary?,
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit,
    latestClip: com.promyth74.armax.core.HighlightClipRecord? = null,
    onWatchClip: ((com.promyth74.armax.core.HighlightClipRecord) -> Unit)? = null,
    onShareClip: ((com.promyth74.armax.core.HighlightClipRecord) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val bannerColor = if (stats.victory) palette.secondaryAccent else palette.primaryAccent

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0C10).copy(alpha = 0.94f)),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .width(680.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surface)
                .border(2.dp, bannerColor, RoundedCornerShape(10.dp))
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Left: Victory / Placement / Combat Stats / Rewards
            Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = when {
                        stats.victory && stats.mode.name == "BATTLE_ROYALE" -> "WINNER WINNER — ARMAX VICTORY #1/${stats.totalParticipants}"
                        stats.victory -> "WINNER WINNER — ARMAX VICTORY"
                        stats.mode.name == "BATTLE_ROYALE" -> "ELIMINATED · #${stats.placement}/${stats.totalParticipants}"
                        else -> "MATCH COMPLETE · ${stats.mode.label}"
                    },
                    color = if (stats.victory) com.promyth74.armax.ui.theme.BgmiColors.GoldHighlight else bannerColor,
                    fontFamily = com.promyth74.armax.ui.theme.ArmaxFonts.DisplayTeko,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("KILLS", "${stats.kills}", palette.primaryAccent, Modifier.weight(1f))
                    StatTile("HEADSHOTS", "${stats.headshots}", palette.secondaryAccent, Modifier.weight(1f))
                    StatTile("DAMAGE", "${stats.damageDealt}", palette.diamondCyan, Modifier.weight(1f))
                    StatTile(
                        if (stats.waveCleared > 0) "WAVE" else "REVIVES",
                        if (stats.waveCleared > 0) "${stats.waveCleared}" else "${stats.revives}",
                        palette.tokenGreen,
                        Modifier.weight(1f),
                    )
                }

                // Offline Room DB Rewards Panel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.background)
                        .border(1.dp, palette.tokenGreen.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "REWARDS CREDITED TO ROOM DB",
                        color = palette.tokenGreen,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                    )
                    if (rewards != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("+${rewards.coinsEarned} AC", color = palette.secondaryAccent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Text("+${rewards.diamondsEarned} AD", color = palette.diamondCyan, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Text("+${rewards.tokensEarned} AT", color = palette.tokenGreen, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Text("+${rewards.xpEarned} XP", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }
                        if (rewards.passTiersGained > 0) {
                            Text(
                                text = "ARMAX PASS TIER UP → TIER ${rewards.newPassTier}!",
                                color = palette.secondaryAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        if (rewards.challengesUpdated.isNotEmpty()) {
                            Text(
                                text = "Challenges: ${rewards.challengesUpdated.joinToString(" · ")}",
                                color = palette.textSecondary,
                                fontSize = 8.5.sp,
                            )
                        }
                    } else {
                        Text(text = "Saving offline progress...", color = palette.textSecondary, fontSize = 9.sp)
                    }
                }

                if (latestClip != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF141822))
                            .border(1.dp, palette.diamondCyan, RoundedCornerShape(5.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HIGHLIGHT CLIP (${latestClip.durationSec}s · ${latestClip.reason})", color = palette.diamondCyan, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                            Text("Saved: Movies/Armax/${latestClip.displayName}", color = palette.textSecondary, fontSize = 7.5.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            TacticalButton(
                                text = "WATCH",
                                accentColor = palette.diamondCyan,
                                contentColor = Color(0xFF111318),
                                onClick = { onWatchClip?.invoke(latestClip) },
                            )
                            TacticalButton(
                                text = "SHARE",
                                filled = false,
                                onClick = { onShareClip?.invoke(latestClip) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "PLAY AGAIN",
                        accentColor = palette.tokenGreen,
                        contentColor = Color(0xFF111318),
                        onClick = onPlayAgain,
                    )
                    TacticalButton(
                        text = "RETURN TO LOBBY",
                        accentColor = palette.primaryAccent,
                        contentColor = Color.White,
                        onClick = onBackToLobby,
                    )
                }
                Text(text = ArmaxBrand.CREDITS, color = palette.textSecondary, fontSize = 8.sp)
            }

            // Right: Live Leaderboard / MVP Card
            Column(modifier = Modifier.weight(0.95f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "LEADERBOARD & MVP",
                    color = palette.secondaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.background)
                        .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val sorted = stats.leaderboard.sortedByDescending { it.score }
                    items(sorted) { entry ->
                        val isMvp = entry == sorted.firstOrNull()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (entry.isLocalPlayer) palette.primaryAccent.copy(alpha = 0.22f)
                                    else palette.surface.copy(alpha = 0.6f),
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (isMvp) {
                                    Text(
                                        text = "MVP",
                                        color = Color(0xFF111318),
                                        fontSize = 7.5.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.secondaryAccent)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                Text(
                                    text = entry.callsign,
                                    color = if (entry.isLocalPlayer) Color.White else Color(entry.team.colorHex),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "${entry.kills}K · ${entry.headshots}HS · ${entry.score}pt",
                                color = palette.textSecondary,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Color(0xFF101319))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, color = color, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Text(text = label, color = Color(0xFF9AA3B2), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
    }
}
