package com.promyth74.armax.economy

import com.promyth74.armax.core.SkinRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EconomyCatalogTest {
    @Test
    fun passHasFiftyCompleteTiers() {
        assertEquals(50, DefaultEconomyCatalog.passTiers.size)
        assertEquals(1, DefaultEconomyCatalog.passTiers.first().tier)
        assertEquals(50, DefaultEconomyCatalog.passTiers.last().tier)
        assertEquals(
            SkinRarity.MYTHIC,
            DefaultEconomyCatalog.passTiers.last().eliteReward.rarity,
        )
    }

    @Test
    fun supplyCrateDropRatesSumToHundredPercent() {
        for (crate in DefaultEconomyCatalog.supplyCrates) {
            assertEquals(
                "Crate ${crate.id} odds must sum to 100%",
                100.0f,
                crate.totalOddsPercent,
                0.01f,
            )
            // Deterministic roll sanity check
            repeat(50) { seed ->
                val rolled = crate.rollRarity(Random(seed))
                assertTrue(SkinRarity.entries.contains(rolled))
            }
        }
    }

    @Test
    fun challengesIncludeBothDailyAndWeekly() {
        assertTrue(DefaultEconomyCatalog.starterChallenges.any { it.period == ChallengePeriod.DAILY })
        assertTrue(DefaultEconomyCatalog.starterChallenges.any { it.period == ChallengePeriod.WEEKLY })
    }
}
