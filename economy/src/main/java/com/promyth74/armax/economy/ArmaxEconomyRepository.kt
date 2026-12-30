package com.promyth74.armax.economy

import android.content.Context
import com.promyth74.armax.core.SkinRarity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.random.Random

/**
 * Offline Room-backed repository managing Armax Coins, Diamonds, Tokens,
 * 50-Tier Armax Elite Pass, Daily/Weekly Challenges, Store purchases, and Supply Crates.
 */
class ArmaxEconomyRepository(context: Context) {

    private val dao = ArmaxDatabase.getInstance(context).economyDao()

    val walletFlow: Flow<WalletState> = dao.observeProfile().map { entity ->
        entity?.toWalletState() ?: WalletState()
    }

    val ownedIdsFlow: Flow<Set<String>> = dao.observeOwnedItems().map { list ->
        list.map { it.itemId }.toSet()
    }

    val challengesFlow: Flow<List<DailyChallenge>> = dao.observeChallenges().map { list ->
        if (list.isEmpty()) {
            DefaultEconomyCatalog.starterChallenges
        } else {
            list.map {
                DailyChallenge(
                    id = it.challengeId,
                    title = it.title,
                    progress = it.progress,
                    target = it.target,
                    rewardXp = it.rewardXp,
                    period = runCatching { ChallengePeriod.valueOf(it.period) }.getOrDefault(ChallengePeriod.DAILY),
                    rewardCoins = it.rewardCoins,
                    rewardTokens = it.rewardTokens,
                    claimed = it.claimed,
                )
            }
        }
    }

    val claimedPassKeysFlow: Flow<Set<String>> = dao.observePassClaims().map { list ->
        list.map { "${it.tier}_${it.track}" }.toSet()
    }

    suspend fun ensureSeeded() {
        val currentProfile = dao.getProfileOnce()
        if (currentProfile == null) {
            dao.upsertProfile(PlayerProfileEntity())
        } else if (currentProfile.equippedBlasterId == "kb_n" || currentProfile.equippedBlasterId == "kb_b") {
            dao.upsertProfile(
                currentProfile.copy(
                    equippedBlasterId = "ar_m416",
                    equippedPrimaryId = "ar_m416",
                    equippedSidearmId = if (currentProfile.equippedSidearmId == "kb_a") "pt_deagle" else currentProfile.equippedSidearmId,
                ),
            )
        }
        val existingOwned = dao.getOwnedItemIdsOnce().toSet()
        val missingStarter = DefaultEconomyCatalog.starterOwnedIds.filter { it !in existingOwned }
        if (missingStarter.isNotEmpty()) {
            val seedItems = missingStarter.map { id ->
                OwnedItemEntity(itemId = id, category = "STARTER", rarity = SkinRarity.STANDARD.name)
            }
            dao.insertOwnedItems(seedItems)
        }
        dao.insertChallenges(
            DefaultEconomyCatalog.starterChallenges.map { ch ->
                ChallengeProgressEntity(
                    challengeId = ch.id,
                    period = ch.period.name,
                    title = ch.title,
                    progress = ch.progress,
                    target = ch.target,
                    rewardXp = ch.rewardXp,
                    rewardCoins = ch.rewardCoins,
                    rewardTokens = ch.rewardTokens,
                    claimed = ch.claimed,
                )
            },
        )
    }

    suspend fun purchaseStoreItem(item: StoreItem): EconomyActionResult {
        ensureSeeded()
        val owned = dao.getOwnedItemIdsOnce()
        if (owned.contains(item.id)) {
            return EconomyActionResult.AlreadyOwned("${item.name} is already in your Armory.")
        }
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val updated = deductCurrency(profile, item.currency, item.price)
            ?: return EconomyActionResult.InsufficientFunds(item.currency, item.price)

        dao.upsertProfile(updated)
        dao.insertOwnedItem(
            OwnedItemEntity(
                itemId = item.id,
                category = item.category.name,
                rarity = item.rarity.name,
            ),
        )
        return EconomyActionResult.Success("Unlocked ${item.name}!")
    }

    suspend fun equipItem(slotType: String, itemId: String) {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val updated = when (slotType) {
            "PRIMARY" -> profile.copy(equippedPrimaryId = itemId)
            "SIDEARM" -> profile.copy(equippedSidearmId = itemId)
            "BLASTER" -> profile.copy(equippedBlasterId = itemId)
            "SKIN" -> profile.copy(equippedSkinId = itemId)
            "CHARM" -> profile.copy(equippedCharmId = itemId)
            "TAG_CARD" -> profile.copy(equippedTagCardId = itemId)
            else -> profile
        }
        dao.upsertProfile(updated)
    }

    suspend fun unlockElitePass(): EconomyActionResult {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        if (profile.elitePassUnlocked) {
            return EconomyActionResult.AlreadyOwned("Armax Elite Pass is already unlocked.")
        }
        val cost = DefaultEconomyCatalog.ELITE_PASS_DIAMOND_COST
        if (profile.diamonds < cost) {
            return EconomyActionResult.InsufficientFunds(CurrencyType.DIAMONDS, cost)
        }
        dao.upsertProfile(
            profile.copy(
                diamonds = profile.diamonds - cost,
                elitePassUnlocked = true,
            ),
        )
        return EconomyActionResult.Success("Armax Elite Pass Unlocked!")
    }

    suspend fun claimPassReward(reward: PassReward): EconomyActionResult {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        if (reward.track == PassTrack.ELITE && !profile.elitePassUnlocked) {
            return EconomyActionResult.Locked("Unlock Elite Pass to claim Tier ${reward.tier} Elite reward.")
        }
        if (profile.passTier < reward.tier) {
            return EconomyActionResult.Locked("Reach Tier ${reward.tier} to claim this reward.")
        }
        if (dao.isTierClaimed(reward.tier, reward.track.name) > 0) {
            return EconomyActionResult.AlreadyOwned("Tier ${reward.tier} already claimed.")
        }
        dao.insertPassClaim(PassClaimEntity(tier = reward.tier, track = reward.track.name))
        dao.upsertProfile(
            profile.copy(
                coins = profile.coins + reward.coinsReward,
                diamonds = profile.diamonds + reward.diamondsReward,
                tokens = profile.tokens + reward.tokensReward,
            ),
        )
        reward.unlockItemId?.let { unlockId ->
            dao.insertOwnedItem(
                OwnedItemEntity(
                    itemId = unlockId,
                    category = "PASS_REWARD",
                    rarity = reward.rarity.name,
                ),
            )
        }
        return EconomyActionResult.Success("Claimed Tier ${reward.tier}: ${reward.title}")
    }

    suspend fun claimChallenge(challengeId: String): EconomyActionResult {
        ensureSeeded()
        val ch = dao.getChallengeOnce(challengeId)
            ?: return EconomyActionResult.Locked("Challenge not found.")
        if (ch.claimed) {
            return EconomyActionResult.AlreadyOwned("Challenge already claimed.")
        }
        if (ch.progress < ch.target) {
            return EconomyActionResult.Locked("Complete the challenge objective first.")
        }
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val totalPassXp = profile.passXp + ch.rewardXp
        val gainedTiers = totalPassXp / profile.passXpPerTier.coerceAtLeast(1)
        val remainingXp = totalPassXp % profile.passXpPerTier.coerceAtLeast(1)
        val nextTier = (profile.passTier + gainedTiers).coerceAtMost(DefaultEconomyCatalog.TOTAL_PASS_TIERS)

        dao.upsertChallenge(ch.copy(claimed = true))
        dao.upsertProfile(
            profile.copy(
                coins = profile.coins + ch.rewardCoins,
                tokens = profile.tokens + ch.rewardTokens,
                playerXp = profile.playerXp + ch.rewardXp,
                passTier = nextTier,
                passXp = if (nextTier == DefaultEconomyCatalog.TOTAL_PASS_TIERS) profile.passXpPerTier else remainingXp,
            ),
        )
        return EconomyActionResult.Success("+${ch.rewardCoins} AC, +${ch.rewardTokens} AT, +${ch.rewardXp} XP!")
    }

    suspend fun openSupplyCrate(crate: SupplyCrate, random: Random = Random.Default): EconomyActionResult {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val afterPay = deductCurrency(profile, crate.currency, crate.price)
            ?: return EconomyActionResult.InsufficientFunds(crate.currency, crate.price)

        val rolledRarity = crate.rollRarity(random)
        val owned = dao.getOwnedItemIdsOnce().toSet()
        val candidatePool = DefaultEconomyCatalog.storeItems
            .filter { it.rarity == rolledRarity && !owned.contains(it.id) }

        val result = if (candidatePool.isNotEmpty()) {
            val picked = candidatePool[random.nextInt(candidatePool.size)]
            dao.insertOwnedItem(
                OwnedItemEntity(
                    itemId = picked.id,
                    category = picked.category.name,
                    rarity = picked.rarity.name,
                ),
            )
            val bonusCoins = when (rolledRarity) {
                SkinRarity.MYTHIC -> 500
                SkinRarity.LEGENDARY -> 250
                else -> 100
            }
            dao.upsertProfile(afterPay.copy(coins = afterPay.coins + bonusCoins))
            CrateOpenResult(
                crateName = crate.name,
                rolledRarity = rolledRarity,
                rewardName = picked.name,
                bonusCoins = bonusCoins,
                bonusTokens = 0,
                unlockedItemId = picked.id,
            )
        } else {
            val fallbackCoins = when (rolledRarity) {
                SkinRarity.MYTHIC -> 1800
                SkinRarity.LEGENDARY -> 1100
                SkinRarity.EPIC -> 700
                SkinRarity.RARE -> 450
                SkinRarity.STANDARD -> 250
            }
            val fallbackTokens = when (rolledRarity) {
                SkinRarity.MYTHIC -> 80
                SkinRarity.LEGENDARY -> 45
                SkinRarity.EPIC -> 25
                SkinRarity.RARE -> 15
                SkinRarity.STANDARD -> 8
            }
            dao.upsertProfile(
                afterPay.copy(
                    coins = afterPay.coins + fallbackCoins,
                    tokens = afterPay.tokens + fallbackTokens,
                ),
            )
            CrateOpenResult(
                crateName = crate.name,
                rolledRarity = rolledRarity,
                rewardName = "Duplicate Salvage Bundle",
                bonusCoins = fallbackCoins,
                bonusTokens = fallbackTokens,
            )
        }

        return EconomyActionResult.Success(
            message = "Opened ${crate.name}: ${result.rewardName}",
            crateResult = result,
        )
    }

    /**
     * Connects all match outcomes (FFA, TDM, BR, Drones, Zombies) to Room DB:
     * awards Coins, Diamonds, Tokens, Player XP, 50-Tier Elite Pass XP, lifetime stats,
     * and increments Daily/Weekly Challenge progress automatically.
     */
    suspend fun recordMatchOutcome(report: MatchOutcomeReport): MatchRewardSummary {
        ensureSeeded()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()

        val placementBonusCoins = when (report.placement) {
            1 -> 280
            2 -> 160
            3 -> 90
            else -> 30
        }
        val coinsEarned = (
            120 +
                (if (report.victory) 240 else 60) +
                report.kills * 35 +
                report.headshots * 25 +
                report.assists * 15 +
                report.revives * 40 +
                report.waveCleared * 45 +
                placementBonusCoins
            )
        val tokensEarned = (
            8 +
                (if (report.victory) 16 else 4) +
                report.kills * 2 +
                report.revives * 4 +
                report.waveCleared * 3
            )
        val diamondsEarned = when {
            report.victory && report.placement == 1 -> 20
            report.victory -> 12
            report.waveCleared >= 5 -> 10
            report.kills >= 5 -> 6
            else -> 2
        }
        val xpEarned = (
            250 +
                (if (report.victory) 450 else 150) +
                report.kills * 65 +
                report.headshots * 40 +
                report.assists * 30 +
                report.revives * 80 +
                report.waveCleared * 95
            )

        val totalPassXp = profile.passXp + xpEarned
        val passPerTier = profile.passXpPerTier.coerceAtLeast(1)
        val tiersGained = totalPassXp / passPerTier
        val nextPassTier = (profile.passTier + tiersGained).coerceAtMost(DefaultEconomyCatalog.TOTAL_PASS_TIERS)
        val nextPassXp = if (nextPassTier == DefaultEconomyCatalog.TOTAL_PASS_TIERS) passPerTier else (totalPassXp % passPerTier)

        val nextPlayerXp = profile.playerXp + xpEarned
        val nextPlayerLevel = profile.playerLevel + (xpEarned / 1500)

        dao.upsertProfile(
            profile.copy(
                coins = profile.coins + coinsEarned,
                diamonds = profile.diamonds + diamondsEarned,
                tokens = profile.tokens + tokensEarned,
                playerXp = nextPlayerXp,
                playerLevel = nextPlayerLevel,
                passTier = nextPassTier,
                passXp = nextPassXp,
                matchesPlayed = profile.matchesPlayed + 1,
                wins = profile.wins + (if (report.victory) 1 else 0),
                kills = profile.kills + report.kills,
                headshots = profile.headshots + report.headshots,
                deaths = profile.deaths + report.deaths,
            ),
        )

        // Update Daily & Weekly Challenge progress in Room DB
        val updatedChallenges = mutableListOf<String>()
        suspend fun bumpChallenge(id: String, delta: Int) {
            if (delta <= 0) return
            val existing = dao.getChallengeOnce(id) ?: return
            if (existing.claimed) return
            val nextProg = (existing.progress + delta).coerceAtMost(existing.target)
            if (nextProg != existing.progress) {
                dao.upsertChallenge(existing.copy(progress = nextProg))
                updatedChallenges += "${existing.title} ($nextProg/${existing.target})"
            }
        }

        if (report.modeName == "SOLO_DRONES") bumpChallenge("dc_drones", report.kills)
        if (report.modeName == "ZOMBIE_WAVE") bumpChallenge("dc_zombie", report.waveCleared)
        if (report.modeName == "LAN_TDM" || report.modeName == "PRIVATE_QR" || report.modeName == "FREE_FOR_ALL") {
            bumpChallenge("dc_lan", 1)
        }
        if (report.modeName == "BATTLE_ROYALE" && report.victory) bumpChallenge("wc_br", 1)
        bumpChallenge("dc_headshot", report.headshots)
        bumpChallenge("wc_kills", report.kills)

        return MatchRewardSummary(
            coinsEarned = coinsEarned,
            diamondsEarned = diamondsEarned,
            tokensEarned = tokensEarned,
            xpEarned = xpEarned,
            passTiersGained = nextPassTier - profile.passTier,
            newPassTier = nextPassTier,
            challengesUpdated = updatedChallenges,
        )
    }

    private fun deductCurrency(profile: PlayerProfileEntity, currency: CurrencyType, price: Int): PlayerProfileEntity? {
        return when (currency) {
            CurrencyType.COINS -> if (profile.coins >= price) profile.copy(coins = profile.coins - price) else null
            CurrencyType.DIAMONDS -> if (profile.diamonds >= price) profile.copy(diamonds = profile.diamonds - price) else null
            CurrencyType.TOKENS -> if (profile.tokens >= price) profile.copy(tokens = profile.tokens - price) else null
        }
    }

    private fun PlayerProfileEntity.toWalletState() = WalletState(
        coins = coins,
        diamonds = diamonds,
        tokens = tokens,
        playerLevel = playerLevel,
        playerXp = playerXp,
        passLevel = passTier,
        passXp = passXp,
        passXpPerLevel = passXpPerTier,
        elitePassUnlocked = elitePassUnlocked,
        matchesPlayed = matchesPlayed,
        wins = wins,
        kills = kills,
        headshots = headshots,
        deaths = deaths,
        equippedPrimaryId = equippedPrimaryId,
        equippedSidearmId = equippedSidearmId,
        equippedBlasterId = equippedBlasterId,
        equippedSkinId = equippedSkinId,
        equippedCharmId = equippedCharmId,
        equippedTagCardId = equippedTagCardId,
    )
}

data class MatchOutcomeReport(
    val modeName: String,
    val victory: Boolean,
    val placement: Int = 1,
    val kills: Int = 0,
    val headshots: Int = 0,
    val assists: Int = 0,
    val deaths: Int = 0,
    val revives: Int = 0,
    val waveCleared: Int = 0,
)

data class MatchRewardSummary(
    val coinsEarned: Int,
    val diamondsEarned: Int,
    val tokensEarned: Int,
    val xpEarned: Int,
    val passTiersGained: Int,
    val newPassTier: Int,
    val challengesUpdated: List<String> = emptyList(),
)
