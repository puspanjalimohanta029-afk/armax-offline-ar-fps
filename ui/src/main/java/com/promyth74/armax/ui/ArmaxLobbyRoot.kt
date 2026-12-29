package com.promyth74.armax.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxAssetCatalog
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.economy.DefaultEconomyCatalog
import com.promyth74.armax.economy.WalletState
import com.promyth74.armax.render.RenderBackend
import com.promyth74.armax.ui.theme.ArmaxColors

/**
 * Landscape-locked Armax Main Lobby shell synthesized from the 7 UI reference screenshots.
 * Features numbered mode cards, Squad 1/4 readiness strip, Daily Challenges, Battle Pass bar,
 * and Kenney Blaster Kit count badge. Credits: "Armax — Made by promyth 74".
 */
@Composable
fun ArmaxLobbyRoot(
    renderBackend: RenderBackend,
    modifier: Modifier = Modifier,
) {
    var selectedMode by remember { mutableStateOf(GameMode.SOLO_DRONES) }
    var activeTab by remember { mutableStateOf("PLAY") }
    val wallet = remember { WalletState() }
    val challenges = remember { DefaultEconomyCatalog.starterChallenges }
    val tabs = listOf("PLAY", "LOADOUTS", "GUNSMITH", "PASS", "SETTINGS")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArmaxColors.Background),
    ) {
        // Subtle procedural topographic contour lines + crimson diagonal energy slash
        TopographicBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Tactical Nav Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ArmaxColors.CoralPrimary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "A",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                        )
                    }
                    Text(
                        text = ArmaxBrand.APP_NAME.uppercase(),
                        color = ArmaxColors.TextPrimary,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        letterSpacing = 2.sp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    tabs.forEach { tab ->
                        val isSelected = tab == activeTab
                        Column(
                            modifier = Modifier
                                .clickable { activeTab = tab }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = tab,
                                color = if (isSelected) ArmaxColors.TextPrimary else ArmaxColors.TextSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                letterSpacing = 1.sp,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (isSelected) 28.dp else 0.dp)
                                    .height(2.dp)
                                    .background(ArmaxColors.CoralPrimary),
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CurrencyPill(label = "C", value = wallet.coins.toString(), accent = ArmaxColors.GoldAccent)
                    CurrencyPill(label = "D", value = wallet.diamonds.toString(), accent = Color(0xFF4FC3F7))
                    CurrencyPill(label = "LVL", value = wallet.passLevel.toString(), accent = ArmaxColors.CoralPrimary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main 3-Column Landscape Lobby Body
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Left Rail — Numbered Mode Selector (01..05)
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "ARENA MODES",
                        color = ArmaxColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                    )
                    GameMode.entries.forEach { mode ->
                        val active = mode == selectedMode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) ArmaxColors.CoralPrimary else ArmaxColors.Surface.copy(alpha = 0.92f))
                                .border(
                                    width = 1.dp,
                                    color = if (active) ArmaxColors.CoralPrimary else ArmaxColors.Hairline,
                                    shape = RoundedCornerShape(4.dp),
                                )
                                .clickable { selectedMode = mode }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = mode.code,
                                    color = if (active) Color.White else ArmaxColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Column {
                                    Text(
                                        text = mode.label,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = mode.subtitle,
                                        color = if (active) Color.White.copy(alpha = 0.85f) else ArmaxColors.TextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = if (mode.maxPlayers == 1) "SOLO" else "${mode.maxPlayers}P",
                                color = if (active) Color.White else ArmaxColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Center Showcase — Active Mode / Blaster Backbone / Offline Status
                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ArmaxColors.SurfaceElevated.copy(alpha = 0.55f),
                                    ArmaxColors.CrimsonDeep.copy(alpha = 0.35f),
                                ),
                            ),
                        )
                        .border(1.dp, ArmaxColors.Hairline, RoundedCornerShape(6.dp))
                        .padding(16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "100% OFFLINE LAN READY",
                                color = ArmaxColors.OnlineGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = if (renderBackend == RenderBackend.ARCORE_OPTIONAL) "ARCORE AUTO" else "NON-AR DEFAULT",
                                color = ArmaxColors.GoldAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = selectedMode.label,
                                color = ArmaxColors.TextPrimary,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Build Your Blaster · ${ArmaxAssetCatalog.kenneyBlasters.size} Kenney Core + ${ArmaxAssetCatalog.realisticWeapons.size} Realistic Models",
                                color = ArmaxColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Battle Pass Progress Strip
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "ARMAX PASS · LVL ${wallet.passLevel}",
                                    color = ArmaxColors.TextPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${wallet.passXp} / ${wallet.passXpPerLevel} XP",
                                    color = ArmaxColors.CoralPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { wallet.passProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = ArmaxColors.CoralPrimary,
                                trackColor = ArmaxColors.Hairline,
                            )
                        }
                    }
                }

                // Right Rail — Daily Challenges, Squad 1/4, & Bold Deploy CTA
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "DAILY CHALLENGES",
                            color = ArmaxColors.CoralPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        )
                        challenges.forEach { challenge ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(ArmaxColors.Surface.copy(alpha = 0.92f))
                                    .border(1.dp, ArmaxColors.Hairline, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = challenge.title,
                                        color = ArmaxColors.TextPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${challenge.progress}/${challenge.target}",
                                        color = ArmaxColors.TextSecondary,
                                        fontSize = 10.sp,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { challenge.fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp),
                                    color = ArmaxColors.CoralPrimary,
                                    trackColor = ArmaxColors.Hairline,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "SQUAD",
                                color = ArmaxColors.CoralPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "1 / ${ArmaxBrand.MAX_SQUAD_SIZE}",
                                color = ArmaxColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            repeat(ArmaxBrand.MAX_SQUAD_SIZE) { index ->
                                val filled = index == 0
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (filled) ArmaxColors.SurfaceElevated else ArmaxColors.Surface.copy(alpha = 0.6f))
                                        .border(
                                            1.dp,
                                            if (filled) ArmaxColors.CoralPrimary else ArmaxColors.Hairline,
                                            RoundedCornerShape(4.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (filled) "YOU" else "+",
                                        color = if (filled) ArmaxColors.TextPrimary else ArmaxColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    // Bold Deploy CTA Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ArmaxColors.GoldAccent)
                            .clickable { },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (selectedMode == GameMode.SOLO_DRONES) "PLAY SOLO" else "HOST / JOIN LAN",
                            color = Color(0xFF111318),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Footer Credit Line
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ArmaxBrand.CREDITS,
                    color = ArmaxColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    text = "v${ArmaxBrand.VERSION_NAME} · STRICT LANDSCAPE · API 30–35",
                    color = ArmaxColors.TextSecondary.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun CurrencyPill(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(ArmaxColors.SurfaceElevated)
            .border(1.dp, ArmaxColors.Hairline, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(text = label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
        Text(text = value, color = ArmaxColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TopographicBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Subtle contour waves inspired by IMG_b57c5a5c
        for (i in 0..7) {
            val yBase = h * (0.1f + i * 0.12f)
            val path = Path().apply {
                moveTo(0f, yBase)
                cubicTo(
                    w * 0.25f, yBase - 42f + i * 6f,
                    w * 0.65f, yBase + 46f - i * 4f,
                    w, yBase - 14f,
                )
            }
            drawPath(
                path = path,
                color = ArmaxColors.TopographicLine,
                style = Stroke(width = 1.5f),
            )
        }
        // Subtle diagonal coral tactical slash inspired by 272b874d & original-be03505a
        drawLine(
            color = ArmaxColors.CoralPrimary.copy(alpha = 0.12f),
            start = Offset(w * 0.0f, h * 0.88f),
            end = Offset(w * 1.0f, h * 0.16f),
            strokeWidth = 64f,
        )
    }
}
