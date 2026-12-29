package com.promyth74.armax.economy

/**
 * 100% offline progression economy inspired by Free Fire & Battle Pass lobbies.
 * Zero real-money IAP, zero network calls.
 */
data class WalletState(
    val coins: Int = 2400,
    val diamonds: Int = 180,
    val tokens: Int = 65,
    val passLevel: Int = 4,
    val passXp: Int = 1340,
    val passXpPerLevel: Int = 3000,
) {
    val passProgress: Float
        get() = (passXp.toFloat() / passXpPerLevel.coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class DailyChallenge(
    val id: String,
    val title: String,
    val progress: Int,
    val target: Int,
    val rewardXp: Int,
) {
    val fraction: Float
        get() = (progress.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val completed: Boolean
        get() = progress >= target
}

object DefaultEconomyCatalog {
    val starterChallenges: List<DailyChallenge> = listOf(
        DailyChallenge("dc_drones", "Eliminate 10 Solo Drones", 4, 10, 1500),
        DailyChallenge("dc_headshot", "Land 5 Headshots with Blaster", 2, 5, 2500),
        DailyChallenge("dc_lan", "Finish 1 LAN Squad Match", 0, 1, 2500),
    )
}
