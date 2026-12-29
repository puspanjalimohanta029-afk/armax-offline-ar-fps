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
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
        val existingOwned = dao.getOwnedItemIdsOnce()
        if (existingOwned.isEmpty()) {
            val seedItems = DefaultEconomyCatalog.starterOwnedIds.map { id ->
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
