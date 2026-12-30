package com.promyth74.armax.economy

import com.promyth74.armax.core.SkinRarity
import kotlin.random.Random

/**
 * 100% offline progression economy inspired by Free Fire & BGMI lobbies.
 * Zero real-money IAP, zero network calls, zero login walls.
 */
enum class CurrencyType(val label: String, val shortCode: String, val colorHex: Long) {
    COINS("Armax Coins", "AC", 0xFFFFD426),
    DIAMONDS("Armax Diamonds", "AD", 0xFF4FC3F7),
    TOKENS("Armax Tokens", "AT", 0xFF2CE59B),
}

enum class StoreCategory(val label: String) {
    WEAPONS("WEAPONS"),
    SKINS("SKINS"),
    ATTACHMENTS("ATTACHMENTS"),
    CHARMS("CHARMS"),
    TAG_CARDS("TAG CARDS"),
    SUPPLY_CRATES("SUPPLY CRATES"),
}

enum class ChallengePeriod(val label: String) {
    DAILY("DAILY"),
    WEEKLY("WEEKLY"),
}

enum class PassTrack(val label: String) {
    FREE("FREE"),
    ELITE("ELITE"),
}

data class WalletState(
    val coins: Int = 4500,
    val diamonds: Int = 450,
    val tokens: Int = 120,
    val playerLevel: Int = 12,
    val playerXp: Int = 1850,
    val passLevel: Int = 6,
    val passXp: Int = 1420,
    val passXpPerLevel: Int = 2500,
    val elitePassUnlocked: Boolean = false,
    val matchesPlayed: Int = 18,
    val wins: Int = 7,
    val kills: Int = 142,
    val headshots: Int = 38,
    val deaths: Int = 41,
    val equippedPrimaryId: String = "ar_m416",
    val equippedSidearmId: String = "pt_deagle",
    val equippedBlasterId: String = "ar_m416",
    val equippedSkinId: String = "skin_obsidian",
    val equippedCharmId: String = "charm_wing",
    val equippedTagCardId: String = "tag_promyth74",
) {
    val passProgress: Float
        get() = (passXp.toFloat() / passXpPerLevel.coerceAtLeast(1)).coerceIn(0f, 1f)

    val kdRatio: Float
        get() = kills.toFloat() / deaths.coerceAtLeast(1).toFloat()
}

data class DailyChallenge(
    val id: String,
    val title: String,
    val progress: Int,
    val target: Int,
    val rewardXp: Int,
    val period: ChallengePeriod = ChallengePeriod.DAILY,
    val rewardCoins: Int = 180,
    val rewardTokens: Int = 15,
    val claimed: Boolean = false,
) {
    val fraction: Float
        get() = (progress.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val completed: Boolean
        get() = progress >= target
}

data class PassReward(
    val tier: Int,
    val track: PassTrack,
    val title: String,
    val subtitle: String,
    val rarity: SkinRarity,
    val coinsReward: Int = 0,
    val diamondsReward: Int = 0,
    val tokensReward: Int = 0,
    val unlockItemId: String? = null,
    val claimed: Boolean = false,
)

data class PassTier(
    val tier: Int,
    val freeReward: PassReward,
    val eliteReward: PassReward,
)

data class StoreItem(
    val id: String,
    val name: String,
    val description: String,
    val category: StoreCategory,
    val rarity: SkinRarity,
    val currency: CurrencyType,
    val price: Int,
    val previewAssetPath: String? = null,
    val owned: Boolean = false,
)

data class CrateDropOdds(
    val rarity: SkinRarity,
    val percent: Float,
    val poolLabel: String,
)

data class SupplyCrate(
    val id: String,
    val name: String,
    val description: String,
    val currency: CurrencyType,
    val price: Int,
    val odds: List<CrateDropOdds>,
    val accentHex: Long,
) {
    val totalOddsPercent: Float
        get() = odds.sumOf { it.percent.toDouble() }.toFloat()

    fun rollRarity(random: Random = Random.Default): SkinRarity {
        val target = random.nextFloat() * 100f
        var cumulative = 0f
        for (entry in odds) {
            cumulative += entry.percent
            if (target <= cumulative) return entry.rarity
        }
        return odds.lastOrNull()?.rarity ?: SkinRarity.STANDARD
    }
}

data class CrateOpenResult(
    val crateName: String,
    val rolledRarity: SkinRarity,
    val rewardName: String,
    val bonusCoins: Int,
    val bonusTokens: Int,
    val unlockedItemId: String? = null,
)

sealed interface EconomyActionResult {
    data class Success(val message: String, val crateResult: CrateOpenResult? = null) : EconomyActionResult
    data class InsufficientFunds(val currency: CurrencyType, val required: Int) : EconomyActionResult
    data class AlreadyOwned(val message: String) : EconomyActionResult
    data class Locked(val message: String) : EconomyActionResult
}

object DefaultEconomyCatalog {
    const val ELITE_PASS_DIAMOND_COST = 350
    const val TOTAL_PASS_TIERS = 50

    val starterChallenges: List<DailyChallenge> = listOf(
        DailyChallenge("dc_drones", "Eliminate 10 Drones", 10, 10, 1200, ChallengePeriod.DAILY, 220, 20),
        DailyChallenge("dc_headshot", "Land 5 Blaster Headshots", 3, 5, 1800, ChallengePeriod.DAILY, 300, 25),
        DailyChallenge("dc_lan", "Finish 1 LAN Squad Match", 0, 1, 2000, ChallengePeriod.DAILY, 350, 30),
        DailyChallenge("dc_zombie", "Survive 3 Zombie Waves", 2, 3, 1500, ChallengePeriod.DAILY, 260, 20),
        DailyChallenge("wc_kills", "Score 50 Total Eliminations", 34, 50, 4500, ChallengePeriod.WEEKLY, 900, 75),
        DailyChallenge("wc_br", "Win 2 Battle Royale Matches", 1, 2, 5000, ChallengePeriod.WEEKLY, 1200, 100),
        DailyChallenge("wc_blaster", "Equip 4 Blaster Attachments", 3, 4, 3000, ChallengePeriod.WEEKLY, 750, 60),
    )

    val starterOwnedIds: Set<String> = setOf(
        // 10 Lv 1 Unlocked Starter Weapons across ALL packs (realistic + sanitized Kenney)
        "ar_m416", "ar_akm", "smg_mp5", "smg_ump45",
        "sn_awm", "pt_deagle", "sg_s12k", "hv_rpg7",
        "kb_a", "kb_r",
        // Starter cosmetics & attachments
        "skin_obsidian", "skin_arctic",
        "opt_holo", "opt_2x", "mag_ext",
        "charm_wing", "tag_promyth74",
    )

    val storeItems: List<StoreItem> = listOf(
        // Weapons
        StoreItem(
            id = "kb_d",
            name = "Blaster D — Vanguard",
            description = "Heavy burst blaster built on Kenney Core chassis.",
            category = StoreCategory.WEAPONS,
            rarity = SkinRarity.EPIC,
            currency = CurrencyType.COINS,
            price = 1800,
            previewAssetPath = "models/kenney_blasters/Side/blasterD.png",
        ),
        StoreItem(
            id = "kb_g",
            name = "Blaster G — Longshot",
            description = "High-precision energy sniper with laser tracer beam.",
            category = StoreCategory.WEAPONS,
            rarity = SkinRarity.LEGENDARY,
            currency = CurrencyType.DIAMONDS,
            price = 220,
            previewAssetPath = "models/kenney_blasters/Side/blasterG.png",
        ),
        StoreItem(
            id = "ug_bullpup",
            name = "Bullpup MK-II",
            description = "Compact rapid-fire assault rifle for CQB LAN arenas.",
            category = StoreCategory.WEAPONS,
            rarity = SkinRarity.EPIC,
            currency = CurrencyType.COINS,
            price = 2400,
        ),
        StoreItem(
            id = "fe_sniper",
            name = "East Sniper Rifle",
            description = "High-damage bolt rifle tuned with SPR-208 acoustic punch.",
            category = StoreCategory.WEAPONS,
            rarity = SkinRarity.LEGENDARY,
            currency = CurrencyType.TOKENS,
            price = 95,
        ),
        StoreItem(
            id = "ug_shotgun",
            name = "Tactical Shotgun",
            description = "Close-quarters room clearer with crisp pump SFX.",
            category = StoreCategory.WEAPONS,
            rarity = SkinRarity.RARE,
            currency = CurrencyType.COINS,
            price = 1400,
        ),
        // Skins
        StoreItem(
            id = "skin_obsidian",
            name = "Obsidian Matte",
            description = "Default low-glare tactical chassis coating.",
            category = StoreCategory.SKINS,
            rarity = SkinRarity.STANDARD,
            currency = CurrencyType.COINS,
            price = 0,
        ),
        StoreItem(
            id = "skin_arctic",
            name = "Arctic Recon",
            description = "Crisp glacier finish for high outdoor visibility.",
            category = StoreCategory.SKINS,
            rarity = SkinRarity.RARE,
            currency = CurrencyType.COINS,
            price = 600,
        ),
        StoreItem(
            id = "skin_neon_cyan",
            name = "Pulse Cyan",
            description = "Glowing electric tracer tint & metallic receiver.",
            category = StoreCategory.SKINS,
            rarity = SkinRarity.EPIC,
            currency = CurrencyType.TOKENS,
            price = 45,
        ),
        StoreItem(
            id = "skin_solar_gold",
            name = "Solar Forge",
            description = "Amber-gold anodized finish earned via Arena Diamonds.",
            category = StoreCategory.SKINS,
            rarity = SkinRarity.LEGENDARY,
            currency = CurrencyType.DIAMONDS,
            price = 180,
        ),
        StoreItem(
            id = "skin_coral_mythic",
            name = "Coral Apex (promyth 74)",
            description = "Signature crimson-coral mythic blaster finish.",
            category = StoreCategory.SKINS,
            rarity = SkinRarity.MYTHIC,
            currency = CurrencyType.DIAMONDS,
            price = 320,
        ),
        // Attachments
        StoreItem(
            id = "opt_4x",
            name = "4x Marksman Scope",
            description = "Mid-range CameraX optical zoom reticle.",
            category = StoreCategory.ATTACHMENTS,
            rarity = SkinRarity.RARE,
            currency = CurrencyType.COINS,
            price = 750,
        ),
        StoreItem(
            id = "opt_6x",
            name = "6x Recon Scope",
            description = "Long-range mil-dot optic with gyro damping.",
            category = StoreCategory.ATTACHMENTS,
            rarity = SkinRarity.EPIC,
            currency = CurrencyType.COINS,
            price = 1250,
        ),
        StoreItem(
            id = "opt_8x",
            name = "8x Longshot Scope",
            description = "Max optical magnification for BR ridge duels.",
            category = StoreCategory.ATTACHMENTS,
            rarity = SkinRarity.LEGENDARY,
            currency = CurrencyType.TOKENS,
            price = 70,
        ),
        StoreItem(
            id = "bar_sil",
            name = "Tactical Silencer",
            description = "Cuts muzzle flash and tightens shot spread.",
            category = StoreCategory.ATTACHMENTS,
            rarity = SkinRarity.RARE,
            currency = CurrencyType.COINS,
            price = 850,
        ),
        StoreItem(
            id = "grp_tac",
            name = "Angled Foregrip",
            description = "Reduces vertical recoil kick by 18%.",
            category = StoreCategory.ATTACHMENTS,
            rarity = SkinRarity.RARE,
            currency = CurrencyType.COINS,
            price = 650,
        ),
        // Charms
        StoreItem(
            id = "charm_wing",
            name = "Vanguard Wing",
            description = "Anodized steel wing charm on blaster rail.",
            category = StoreCategory.CHARMS,
            rarity = SkinRarity.STANDARD,
            currency = CurrencyType.COINS,
            price = 0,
        ),
        StoreItem(
            id = "charm_skull",
            name = "Drone Core Relic",
            description = "Miniature glowing core from Wave 10 Boss Drone.",
            category = StoreCategory.CHARMS,
            rarity = SkinRarity.EPIC,
            currency = CurrencyType.TOKENS,
            price = 35,
        ),
        StoreItem(
            id = "charm_crown",
            name = "BR Apex Crown",
            description = "Gold victory emblem for Battle Royale champions.",
            category = StoreCategory.CHARMS,
            rarity = SkinRarity.LEGENDARY,
            currency = CurrencyType.DIAMONDS,
            price = 120,
        ),
        // Tag Cards
        StoreItem(
            id = "tag_promyth74",
            name = "Founder · promyth 74",
            description = "Official offline Armax Founder Tag Card.",
            category = StoreCategory.TAG_CARDS,
            rarity = SkinRarity.MYTHIC,
            currency = CurrencyType.COINS,
            price = 0,
        ),
        StoreItem(
            id = "tag_drone_hunter",
            name = "Sky Breaker",
            description = "Awarded to elite Drone Wave sharpshooters.",
            category = StoreCategory.TAG_CARDS,
            rarity = SkinRarity.RARE,
            currency = CurrencyType.TOKENS,
            price = 25,
        ),
        StoreItem(
            id = "tag_night_ops",
            name = "Night Ops LAN",
            description = "Carbon-matte squad banner for LAN hosts.",
            category = StoreCategory.TAG_CARDS,
            rarity = SkinRarity.EPIC,
            currency = CurrencyType.COINS,
            price = 900,
        ),
    )

    val supplyCrates: List<SupplyCrate> = listOf(
        SupplyCrate(
            id = "crate_tactical",
            name = "Tactical Supply Crate",
            description = "Balanced coin crate containing blaster parts, skins & token caches.",
            currency = CurrencyType.COINS,
            price = 500,
            accentHex = 0xFFFFD426,
            odds = listOf(
                CrateDropOdds(SkinRarity.STANDARD, 55.0f, "Coins / Standard Parts"),
                CrateDropOdds(SkinRarity.RARE, 30.0f, "Rare Skins & Optics"),
                CrateDropOdds(SkinRarity.EPIC, 11.5f, "Epic Weapons & Charms"),
                CrateDropOdds(SkinRarity.LEGENDARY, 3.0f, "Legendary Blueprints"),
                CrateDropOdds(SkinRarity.MYTHIC, 0.5f, "Mythic Coral Apex"),
            ),
        ),
        SupplyCrate(
            id = "crate_elite",
            name = "Elite Arena Drop",
            description = "High-tier diamond drop with boosted Epic/Legendary odds.",
            currency = CurrencyType.DIAMONDS,
            price = 80,
            accentHex = 0xFF4FC3F7,
            odds = listOf(
                CrateDropOdds(SkinRarity.STANDARD, 20.0f, "Token Bundle (20 AT)"),
                CrateDropOdds(SkinRarity.RARE, 38.0f, "Rare Weapons / Scopes"),
                CrateDropOdds(SkinRarity.EPIC, 28.0f, "Epic Skins / Tag Cards"),
                CrateDropOdds(SkinRarity.LEGENDARY, 11.5f, "Legendary Finishes"),
                CrateDropOdds(SkinRarity.MYTHIC, 2.5f, "Mythic Blaster Core"),
            ),
        ),
        SupplyCrate(
            id = "crate_token",
            name = "Scrap Token Cache",
            description = "Trade earned match tokens for guaranteed bonus loot.",
            currency = CurrencyType.TOKENS,
            price = 25,
            accentHex = 0xFF2CE59B,
            odds = listOf(
                CrateDropOdds(SkinRarity.STANDARD, 40.0f, "Coin Pack (+350 AC)"),
                CrateDropOdds(SkinRarity.RARE, 36.0f, "Rare Attachments"),
                CrateDropOdds(SkinRarity.EPIC, 18.0f, "Epic Skins & Charms"),
                CrateDropOdds(SkinRarity.LEGENDARY, 5.0f, "Legendary Weapon"),
                CrateDropOdds(SkinRarity.MYTHIC, 1.0f, "Mythic Signature"),
            ),
        ),
    )

    val passTiers: List<PassTier> = (1..TOTAL_PASS_TIERS).map { tier ->
        val freeReward = when {
            tier % 10 == 0 -> PassReward(
                tier = tier,
                track = PassTrack.FREE,
                title = "${tier * 10} AC + Drop",
                subtitle = "Milestone Crate Coins",
                rarity = SkinRarity.LEGENDARY,
                coinsReward = tier * 10 + 400,
                tokensReward = 20,
            )
            tier % 5 == 0 -> PassReward(
                tier = tier,
                track = PassTrack.FREE,
                title = "25 Armax Tokens",
                subtitle = "Offline Store Currency",
                rarity = SkinRarity.EPIC,
                tokensReward = 25,
            )
            tier % 2 == 0 -> PassReward(
                tier = tier,
                track = PassTrack.FREE,
                title = "250 Armax Coins",
                subtitle = "Weapon & Attachment Fund",
                rarity = SkinRarity.RARE,
                coinsReward = 250,
            )
            else -> PassReward(
                tier = tier,
                track = PassTrack.FREE,
                title = "150 Armax Coins",
                subtitle = "Standard Tier Bonus",
                rarity = SkinRarity.STANDARD,
                coinsReward = 150,
            )
        }

        val eliteReward = when {
            tier == 50 -> PassReward(
                tier = tier,
                track = PassTrack.ELITE,
                title = "Coral Apex Mythic",
                subtitle = "Season 1 Final Skin",
                rarity = SkinRarity.MYTHIC,
                diamondsReward = 150,
                unlockItemId = "skin_coral_mythic",
            )
            tier == 30 -> PassReward(
                tier = tier,
                track = PassTrack.ELITE,
                title = "Solar Forge Skin",
                subtitle = "Anodized Gold Finish",
                rarity = SkinRarity.LEGENDARY,
                diamondsReward = 60,
                unlockItemId = "skin_solar_gold",
            )
            tier == 15 -> PassReward(
                tier = tier,
                track = PassTrack.ELITE,
                title = "Pulse Cyan Finish",
                subtitle = "Neon Tracer Coating",
                rarity = SkinRarity.EPIC,
                tokensReward = 40,
                unlockItemId = "skin_neon_cyan",
            )
            tier % 10 == 0 -> PassReward(
                tier = tier,
                track = PassTrack.ELITE,
                title = "80 Diamonds",
                subtitle = "Elite Milestone Rebate",
                rarity = SkinRarity.LEGENDARY,
                diamondsReward = 80,
                tokensReward = 30,
            )
            tier % 5 == 0 -> PassReward(
                tier = tier,
                track = PassTrack.ELITE,
                title = "45 Diamonds",
                subtitle = "Elite Bonus Drop",
                rarity = SkinRarity.EPIC,
                diamondsReward = 45,
            )
            tier % 2 == 0 -> PassReward(
                tier = tier,
                track = PassTrack.ELITE,
                title = "500 Coins + 15 AT",
                subtitle = "Armory Supply Pack",
                rarity = SkinRarity.RARE,
                coinsReward = 500,
                tokensReward = 15,
            )
            else -> PassReward(
                tier = tier,
                track = PassTrack.ELITE,
                title = "25 Diamonds",
                subtitle = "Elite Tier Track",
                rarity = SkinRarity.RARE,
                diamondsReward = 25,
            )
        }

        PassTier(tier = tier, freeReward = freeReward, eliteReward = eliteReward)
    }
}
