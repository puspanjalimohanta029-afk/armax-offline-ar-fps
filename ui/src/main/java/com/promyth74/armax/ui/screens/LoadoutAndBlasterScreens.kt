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
import androidx.compose.runtime.LaunchedEffect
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
 * Exact Light Wars AR "Build Your Blaster" workbench:
 * - Full 32-weapon roster loaded from assets/data/weapons_catalog.json
 * - 3 custom PBR graphical skins per weapon (96 variants)
 * - 6 modular attachment & cosmetic slots with dynamic stat recalculation
 */
@Composable
fun BuildBlasterContent(
    wallet: WalletState,
    ownedIds: Set<String>,
    onEquipBlaster: (String) -> Unit,
    onAttachmentsChanged: (List<com.promyth74.armax.render.ChildAttachmentSpec>) -> Unit = {},
    onTryInAr: (com.promyth74.armax.core.WeaponModelAsset) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current
    val catalog = remember { com.promyth74.armax.core.WeaponsCatalogLoader.loadFromAssets(context) }
    val allWeapons = catalog.weapons

    var classFilter by remember { mutableStateOf<com.promyth74.armax.core.WeaponClass?>(null) }
    val filteredWeapons = remember(allWeapons, classFilter) {
        if (classFilter == null) allWeapons else allWeapons.filter { it.weaponClass == classFilter }
    }
    var previewWeaponId by remember(wallet.equippedBlasterId) { mutableStateOf(wallet.equippedBlasterId) }

    val activeWeapon = allWeapons.firstOrNull { it.id == previewWeaponId }
        ?: allWeapons.firstOrNull { it.id == wallet.equippedBlasterId }
        ?: allWeapons.firstOrNull { it.id == "ar_m416" }
        ?: allWeapons.firstOrNull()

    if (activeWeapon == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No weapons catalog found.", color = palette.textSecondary)
        }
        return
    }

    var selectedSkinId by remember(activeWeapon.id) { mutableStateOf(activeWeapon.skins.firstOrNull()?.id ?: "base_tactical") }
    var opticId by remember { mutableStateOf("opt_iron") }
    var muzzleId by remember { mutableStateOf("muz_std") }
    var gripId by remember { mutableStateOf("grp_none") }
    var laserId by remember { mutableStateOf("las_none") }
    var magId by remember { mutableStateOf("mag_std") }
    var beamOverrideHex by remember { mutableStateOf<Long?>(null) }
    var charmLabel by remember { mutableStateOf("Vanguard Wing") }
    var tagCardLabel by remember { mutableStateOf("promyth 74") }

    val loadout = remember(activeWeapon.id, selectedSkinId, opticId, muzzleId, gripId, laserId, magId, beamOverrideHex) {
        com.promyth74.armax.render.ModularBlasterLoadout(
            weaponId = activeWeapon.id,
            skinId = selectedSkinId,
            opticId = opticId,
            muzzleId = muzzleId,
            gripId = gripId,
            laserId = laserId,
            magId = magId,
            beamColorOverrideHex = beamOverrideHex,
        )
    }
    val stats = remember(activeWeapon, loadout) {
        com.promyth74.armax.render.BlasterWorkbenchCatalog.computeEffectiveStats(activeWeapon, loadout)
    }
    val activeSkin = stats.activeSkin
    val skinTint = activeSkin?.let {
        Color(if (it.emissiveIntensity > 0f) it.emissiveHex else it.albedoHex)
    } ?: Color(stats.beamColorHex)

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Left: 32-Weapon Roster with Class Filter Chips
        Column(
            modifier = Modifier
                .weight(0.98f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = "ARSENAL · ${allWeapons.size} GUNS (${catalog.totalSkinVariants} SKINS)",
                color = palette.primaryAccent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    FilterChipMini("ALL", classFilter == null) { classFilter = null }
                }
                items(com.promyth74.armax.core.WeaponClass.entries) { cls ->
                    FilterChipMini(cls.label, classFilter == cls) { classFilter = cls }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                items(filteredWeapons, key = { it.id }) { w ->
                    val active = w.id == activeWeapon.id
                    val equipped = w.id == wallet.equippedBlasterId
                    val owned = ownedIds.contains(w.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) palette.primaryAccent.copy(alpha = 0.90f) else palette.surface.copy(alpha = 0.90f))
                            .border(1.dp, if (active) palette.secondaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                            .clickable {
                                previewWeaponId = w.id
                                if (owned) onEquipBlaster(w.id)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = w.displayName,
                                color = if (active) Color(0xFF090907) else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${w.weaponClass.label} · ${w.pack}" +
                                    when {
                                        w.pelletCount > 1 -> " · ${w.pelletCount}P SPREAD"
                                        w.aoeRadiusMeters > 0f -> " · ${w.aoeRadiusMeters}m AOE"
                                        else -> ""
                                    },
                                color = if (active) Color(0xFF1A1408) else palette.textSecondary,
                                fontSize = 7.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = if (equipped) "EQP" else if (owned) "USE" else "LOCK",
                            color = if (active) Color(0xFF090907) else if (owned) palette.secondaryAccent else palette.textSecondary,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }

        // Center: Interactive 3D Preview + 3 PBR Skin Variants + Cosmetics
        Column(
            modifier = Modifier
                .weight(1.20f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(palette.surface.copy(alpha = 0.82f))
                .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeWeapon.displayName.uppercase(),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            activeSkin?.name,
                            if (stats.suppressed) "SUPPRESSED" else null,
                            if (activeWeapon.pelletCount > 1) "${activeWeapon.pelletCount} PELLETS" else null,
                            if (activeWeapon.aoeRadiusMeters > 0f) "AOE ${activeWeapon.aoeRadiusMeters}m" else null,
                        ).joinToString(" · "),
                        color = palette.secondaryAccent,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(com.promyth74.armax.ui.theme.BgmiColors.GoldCtaGradient)
                            .clickable { onTryInAr(activeWeapon.toWeaponModelAsset()) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "TRY IT IN AR",
                            color = Color(0xFF090907),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                        )
                    }
                    RarityBadge(rarity = activeSkin?.rarity ?: activeWeapon.rarity)
                }
            }

            val childAttachments = remember(opticId, muzzleId, gripId, laserId, magId) {
                val wb = com.promyth74.armax.render.BlasterWorkbenchCatalog
                listOfNotNull(
                    wb.optics.firstOrNull { it.id == opticId },
                    wb.muzzles.firstOrNull { it.id == muzzleId },
                    wb.grips.firstOrNull { it.id == gripId },
                    wb.lasers.firstOrNull { it.id == laserId },
                    wb.magazines.firstOrNull { it.id == magId },
                ).mapNotNull { part ->
                    part.modelAssetPath?.let { path ->
                        com.promyth74.armax.render.ChildAttachmentSpec(path, part.socket)
                    }
                }
            }
            LaunchedEffect(childAttachments) {
                onAttachmentsChanged(childAttachments)
            }
            BlasterShowcaseStage(
                weapon = activeWeapon.toWeaponModelAsset(),
                skinTint = skinTint,
                attachments = childAttachments,
                badgeText = "3D GLB · ${activeSkin?.name?.uppercase() ?: "BASE"}",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            // 3 Custom Graphical Skins per gun + Beam override
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(text = "3 CUSTOM PBR SKINS", color = palette.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    activeWeapon.skins.forEach { skin ->
                        val sel = skin.id == selectedSkinId
                        val accent = Color(if (skin.emissiveIntensity > 0f) skin.emissiveHex else skin.albedoHex)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) accent.copy(alpha = 0.25f) else palette.background)
                                .border(1.5.dp, if (sel) accent else palette.hairline, RoundedCornerShape(4.dp))
                                .clickable {
                                    selectedSkinId = skin.id
                                    beamOverrideHex = null
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = skin.name.substringBefore(" "),
                                color = if (sel) Color.White else palette.textSecondary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(0xFFFF4655L, 0xFF00F5D4L, 0xFF2CE59BL, 0xFFFFD426L, 0xFFAB47BCL).forEach { hex ->
                            val sel = stats.beamColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (sel) 2.dp else 1.dp, if (sel) Color.White else palette.hairline, CircleShape)
                                    .clickable { beamOverrideHex = hex },
                            )
                        }
                    }
                    Text(
                        text = "$charmLabel · $tagCardLabel",
                        color = palette.textSecondary,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Right: All 6 Modular Attachment & Cosmetic Slots + Dynamic Ballistics
        Column(
            modifier = Modifier
                .weight(1.12f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                item {
                    Text(
                        text = "6 MODULAR SLOTS",
                        color = palette.secondaryAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                }
                item {
                    AttachmentGroup(
                        label = "1. OPTICS (${stats.zoomLabel})",
                        options = com.promyth74.armax.render.BlasterWorkbenchCatalog.optics.map { it.name to (it.id == opticId) },
                        onPick = { opticId = com.promyth74.armax.render.BlasterWorkbenchCatalog.optics[it].id },
                    )
                }
                item {
                    AttachmentGroup(
                        label = "2. EMITTER / MUZZLE",
                        options = com.promyth74.armax.render.BlasterWorkbenchCatalog.muzzles.map { it.name to (it.id == muzzleId) },
                        onPick = { muzzleId = com.promyth74.armax.render.BlasterWorkbenchCatalog.muzzles[it].id },
                    )
                }
                item {
                    AttachmentGroup(
                        label = "3. GRIP",
                        options = com.promyth74.armax.render.BlasterWorkbenchCatalog.grips.map { it.name to (it.id == gripId) },
                        onPick = { gripId = com.promyth74.armax.render.BlasterWorkbenchCatalog.grips[it].id },
                    )
                }
                item {
                    AttachmentGroup(
                        label = "4. TACTICAL LASER",
                        options = com.promyth74.armax.render.BlasterWorkbenchCatalog.lasers.map { it.name to (it.id == laserId) },
                        onPick = { laserId = com.promyth74.armax.render.BlasterWorkbenchCatalog.lasers[it].id },
                    )
                }
                item {
                    AttachmentGroup(
                        label = "5. POWER CELL / MAG",
                        options = com.promyth74.armax.render.BlasterWorkbenchCatalog.magazines.map { it.name to (it.id == magId) },
                        onPick = { magId = com.promyth74.armax.render.BlasterWorkbenchCatalog.magazines[it].id },
                    )
                }
                item {
                    AttachmentGroup(
                        label = "6. CHARM / TAG CARD",
                        options = listOf("Vanguard Wing", "Drone Core", "BR Crown").map { it to (it == charmLabel) },
                        onPick = { idx ->
                            val charms = listOf("Vanguard Wing", "Drone Core", "BR Crown")
                            val tags = listOf("promyth 74", "Sky Breaker", "Night Ops")
                            charmLabel = charms[idx]
                            tagCardLabel = tags[idx]
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .background(palette.surface.copy(alpha = 0.90f))
                    .border(1.dp, palette.hairline, RoundedCornerShape(5.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(text = "LIVE BALLISTICS (${stats.zoomLabel})", color = palette.primaryAccent, fontSize = 8.sp, fontWeight = FontWeight.Black)
                StatBarRow("DAMAGE", "${stats.damage}", stats.damage / 115f, palette.primaryAccent)
                StatBarRow("FIRE RATE", "${stats.fireRateRpm} RPM", stats.fireRateRpm / 1050f, palette.secondaryAccent)
                StatBarRow("MAGAZINE", "${stats.magazineSize} RDS", stats.magazineSize / 62f, palette.tokenGreen)
                StatBarRow("ADS SPEED", "${stats.adsSpeedMs} ms", (420f - stats.adsSpeedMs) / 340f, palette.diamondCyan)
            }
        }
    }
}

@Composable
private fun FilterChipMini(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalArmaxPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) palette.secondaryAccent else palette.background)
            .border(1.dp, if (selected) palette.secondaryAccent else palette.hairline, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF111318) else palette.textSecondary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
private fun AttachmentGroup(
    label: String,
    options: List<Pair<String, Boolean>>,
    onPick: (Int) -> Unit,
) {
    val palette = LocalArmaxPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, color = palette.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(options.size) { idx ->
                val (text, selected) = options[idx]
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (selected) palette.primaryAccent else palette.surfaceElevated)
                        .border(1.dp, if (selected) palette.primaryAccent else palette.hairline, RoundedCornerShape(3.dp))
                        .clickable { onPick(idx) }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = text,
                        color = if (selected) Color.White else palette.textPrimary,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
