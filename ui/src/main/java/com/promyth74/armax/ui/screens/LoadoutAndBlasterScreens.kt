package com.promyth74.armax.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxAssetCatalog
import com.promyth74.armax.core.AttachmentSlot
import com.promyth74.armax.core.BlasterAttachment
import com.promyth74.armax.core.OperatorClass
import com.promyth74.armax.core.SkinRarity
import com.promyth74.armax.core.WeaponModelAsset
import com.promyth74.armax.economy.WalletState
import com.promyth74.armax.ui.components.BlasterShowcaseStage
import com.promyth74.armax.ui.components.HexPerkBadge
import com.promyth74.armax.ui.components.RarityBadge
import com.promyth74.armax.ui.components.StatBarRow
import com.promyth74.armax.ui.theme.CustomAssetsManager
import com.promyth74.armax.ui.theme.LocalArmaxPalette

/**
 * Class Loadout screen inspired by IMG_3fa9de8b-1dd3-4fc8-bc44-abae7014503e.jpg:
 * Left class list + hex Perk badges, center rotatable showcase, right Primary/Sidearm/Blaster slots.
 */
@Composable
fun LoadoutContent(
    wallet: WalletState,
    ownedIds: Set<String>,
    onEquip: (slot: String, itemId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val context = LocalContext.current
    var selectedClass by remember { mutableStateOf(OperatorClass.TACTICAL) }

    val primary = ArmaxAssetCatalog.allWeapons.firstOrNull { it.id == wallet.equippedPrimaryId }
        ?: ArmaxAssetCatalog.kenneyBlasters.first()
    val sidearm = ArmaxAssetCatalog.allWeapons.firstOrNull { it.id == wallet.equippedSidearmId }
        ?: ArmaxAssetCatalog.kenneyBlasters.first()
    val blaster = ArmaxAssetCatalog.allWeapons.firstOrNull { it.id == wallet.equippedBlasterId }
        ?: ArmaxAssetCatalog.kenneyBlasters.last()

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Left Class Rail + Hex Perks
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "OPERATOR CLASSES",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp,
                )
                Spacer(modifier = Modifier.height(2.dp))
                OperatorClass.entries.forEach { opClass ->
                    val active = opClass == selectedClass
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (active) palette.textPrimary else Color.Transparent)
                            .clickable { selectedClass = opClass }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = opClass.label,
                            color = if (active) Color(0xFF111318) else palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.hairline.copy(alpha = 0.5f)),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = selectedClass.description,
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PERKS",
                    color = palette.secondaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    selectedClass.perks.forEachIndexed { idx, perk ->
                        HexPerkBadge(label = perk, locked = idx == 2, size = 50.dp)
                    }
                }
            }
        }

        // Center Rotatable Primary Preview
        Box(
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(palette.surface.copy(alpha = 0.72f))
                .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                .padding(12.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${selectedClass.label} LOADOUT",
                        color = palette.secondaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = "K/D ${"%.2f".format(wallet.kdRatio)} · ${wallet.wins}W",
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                BlasterShowcaseStage(
                    weapon = primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = primary.displayName.uppercase(), color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                    RarityBadge(rarity = primary.rarity)
                }
            }
        }

        // Right Slot Cards (Primary / Sidearm / Blaster) with quick cycling
        Column(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val cycleWeapon: (String, WeaponModelAsset) -> Unit = { slot, current ->
                val available = ArmaxAssetCatalog.allWeapons.filter { ownedIds.contains(it.id) || it.id == current.id }
                if (available.isNotEmpty()) {
                    val idx = available.indexOfFirst { it.id == current.id }
                    val next = available[(idx + 1) % available.size]
                    onEquip(slot, next.id)
                }
            }
            LoadoutSlotCard(
                slotLabel = "PRIMARY",
                weapon = primary,
                previewBitmap = CustomAssetsManager.loadAssetBitmap(context, primary.previewAssetPath),
                onCycle = { cycleWeapon("PRIMARY", primary) },
                modifier = Modifier.weight(1f),
            )
            LoadoutSlotCard(
                slotLabel = "SIDEARM",
                weapon = sidearm,
                previewBitmap = CustomAssetsManager.loadAssetBitmap(context, sidearm.previewAssetPath),
                onCycle = { cycleWeapon("SIDEARM", sidearm) },
                modifier = Modifier.weight(1f),
            )
            LoadoutSlotCard(
                slotLabel = "AR BLASTER",
                weapon = blaster,
                previewBitmap = CustomAssetsManager.loadAssetBitmap(context, blaster.previewAssetPath),
                onCycle = { cycleWeapon("BLASTER", blaster) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LoadoutSlotCard(
    slotLabel: String,
    weapon: WeaponModelAsset,
    previewBitmap: android.graphics.Bitmap?,
    onCycle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(palette.surface.copy(alpha = 0.90f))
            .border(1.dp, palette.hairline, RoundedCornerShape(5.dp))
            .clickable(onClick = onCycle)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = slotLabel, color = palette.secondaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text(
                text = weapon.displayName,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = "TAP TO SWAP · ${weapon.category}", color = palette.textSecondary, fontSize = 8.sp)
        }
        if (previewBitmap != null) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = weapon.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(78.dp)
                    .height(42.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.surfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(text = "3D MESH", color = palette.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Modular "Build Your Blaster" workbench centered on the Kenney Blaster Kit
 * with live attachment stat deltas, beam colors, rarity tint, and 3D rotatable showcase.
 */
@Composable
fun BuildBlasterContent(
    wallet: WalletState,
    ownedIds: Set<String>,
    onEquipBlaster: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val weapons = ArmaxAssetCatalog.allWeapons
    val activeWeapon = weapons.firstOrNull { it.id == wallet.equippedBlasterId } ?: weapons.first()

    var equippedOptic by remember { mutableStateOf(ArmaxAssetCatalog.defaultAttachments.first { it.slot == AttachmentSlot.OPTIC }) }
    var equippedBarrel by remember { mutableStateOf<BlasterAttachment?>(null) }
    var equippedGrip by remember { mutableStateOf<BlasterAttachment?>(null) }
    var equippedMag by remember { mutableStateOf<BlasterAttachment?>(null) }
    var beamColorHex by remember { mutableStateOf(0xFFFF4655L) }
    var selectedRarity by remember { mutableStateOf(activeWeapon.rarity) }

    val beamPalette = listOf(0xFFFF4655L, 0xFF2CE59BL, 0xFF4FC3F7L, 0xFFFFD426L, 0xFFAB47BCL, 0xFFFFFFFFL)
    val totalDmg = activeWeapon.baseDamage + equippedOptic.damageBonus + (equippedBarrel?.damageBonus ?: 0)
    val totalMag = activeWeapon.magazineSize + (equippedMag?.magazineBonus ?: 0)
    val recoilFactor = equippedOptic.recoilMultiplier * (equippedBarrel?.recoilMultiplier ?: 1f) * (equippedGrip?.recoilMultiplier ?: 1f)

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Weapon Chassis Picker (Kenney Blaster Kit prioritized)
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
        ) {
            Text(
                text = "BLASTER CHASSIS (KENNEY CORE)",
                color = palette.primaryAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(weapons) { w ->
                    val active = w.id == activeWeapon.id
                    val owned = ownedIds.contains(w.id) || w.pack == "kenney_blasters" && w.id in setOf("kb_a", "kb_b", "kb_c", "kb_n")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) palette.primaryAccent else palette.surface.copy(alpha = 0.90f))
                            .border(1.dp, if (active) palette.primaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                            .clickable { onEquipBlaster(w.id) }
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = w.displayName,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${w.pack} · ${w.category}",
                                color = if (active) Color.White.copy(alpha = 0.85f) else palette.textSecondary,
                                fontSize = 8.sp,
                            )
                        }
                        Text(
                            text = if (active) "EQUIPPED" else if (owned) "USE" else "LOCKED",
                            color = if (active) Color.White else if (owned) palette.secondaryAccent else palette.textSecondary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        // Center: Interactive 3D Blaster Preview + Beam & Finish
        Column(
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(palette.surface.copy(alpha = 0.80f))
                .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = activeWeapon.displayName.uppercase(), color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
                RarityBadge(rarity = selectedRarity)
            }

            BlasterShowcaseStage(
                weapon = activeWeapon,
                skinTint = Color(beamColorHex),
                badgeText = "3D GUNSMITH PREVIEW",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(text = "TRACER BEAM COLOR", color = palette.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    beamPalette.forEach { hex ->
                        val selected = hex == beamColorHex
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else palette.hairline, CircleShape)
                                .clickable { beamColorHex = hex },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(SkinRarity.entries) { r ->
                        val sel = r == selectedRarity
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (sel) Color(r.tintHex).copy(alpha = 0.25f) else palette.surfaceElevated)
                                .border(1.dp, if (sel) Color(r.tintHex) else palette.hairline, RoundedCornerShape(3.dp))
                                .clickable { selectedRarity = r }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        ) {
                            Text(text = r.label, color = Color(r.tintHex), fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // Right: Modular Attachments + Live Stat Bars
        Column(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "MODULAR ATTACHMENTS",
                    color = palette.secondaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                val optics = ArmaxAssetCatalog.defaultAttachments.filter { it.slot == AttachmentSlot.OPTIC }
                AttachmentGroup(
                    label = "OPTIC (${equippedOptic.zoomMultiplier}x)",
                    options = optics.map { it.name to (it.id == equippedOptic.id) },
                    onPick = { idx -> equippedOptic = optics[idx] },
                )
                val barrel = ArmaxAssetCatalog.defaultAttachments.first { it.slot == AttachmentSlot.BARREL }
                AttachmentGroup(
                    label = "BARREL",
                    options = listOf("Standard" to (equippedBarrel == null), barrel.name to (equippedBarrel != null)),
                    onPick = { idx -> equippedBarrel = if (idx == 0) null else barrel },
                )
                val grip = ArmaxAssetCatalog.defaultAttachments.first { it.slot == AttachmentSlot.GRIP }
                AttachmentGroup(
                    label = "GRIP",
                    options = listOf("None" to (equippedGrip == null), grip.name to (equippedGrip != null)),
                    onPick = { idx -> equippedGrip = if (idx == 0) null else grip },
                )
                val mag = ArmaxAssetCatalog.defaultAttachments.first { it.slot == AttachmentSlot.MAGAZINE }
                AttachmentGroup(
                    label = "MAGAZINE",
                    options = listOf("Standard" to (equippedMag == null), mag.name to (equippedMag != null)),
                    onPick = { idx -> equippedMag = if (idx == 0) null else mag },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.surface.copy(alpha = 0.90f))
                    .border(1.dp, palette.hairline, RoundedCornerShape(5.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(text = "LIVE BALLISTICS", color = palette.primaryAccent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                StatBarRow("DAMAGE", "$totalDmg", totalDmg / 90f, palette.primaryAccent)
                StatBarRow("FIRE RATE", "${activeWeapon.fireRateRpm} RPM", activeWeapon.fireRateRpm / 800f, palette.secondaryAccent)
                StatBarRow("MAGAZINE", "$totalMag RDS", totalMag / 45f, palette.tokenGreen)
                StatBarRow("STABILITY", "${((2f - recoilFactor) * 55f).toInt().coerceIn(20, 100)}%", (2f - recoilFactor) * 0.55f, palette.diamondCyan)
            }
        }
    }
}

@Composable
private fun AttachmentGroup(
    label: String,
    options: List<Pair<String, Boolean>>,
    onPick: (Int) -> Unit,
) {
    val palette = LocalArmaxPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(text = label, color = palette.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(options.size) { idx ->
                val (text, selected) = options[idx]
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (selected) palette.primaryAccent else palette.surfaceElevated)
                        .border(1.dp, if (selected) palette.primaryAccent else palette.hairline, RoundedCornerShape(3.dp))
                        .clickable { onPick(idx) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = text,
                        color = if (selected) Color.White else palette.textPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
