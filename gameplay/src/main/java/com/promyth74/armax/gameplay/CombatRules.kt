package com.promyth74.armax.gameplay

import com.promyth74.armax.core.ArmaxBrand

/**
 * Combat rules engine incorporating:
 * - Real-life laser tag 0.6s hit-stun / invulnerability frames
 * - BGMI DBNO knock & revive timers
 * - Healing consumables (Bandage / First Aid / Medkit / Shield Cell)
 * - Battle Royale safe zone shrinking radius
 */
enum class HealingItem(
    val label: String,
    val shortLabel: String,
    val healAmount: Int,
    val maxCap: Int,
    val castMs: Long,
    val boostAmount: Int = 0,
    val colorHex: Long = 0xFF2CE59B,
) {
    BANDAGE("Bandage", "BANDAGE", 15, 75, 3000L, 0, 0xFFE0E6ED),
    MEDKIT("Medkit", "MEDKIT", 100, 100, 6000L, 0, 0xFF2CE59B),
    ENERGY_DRINK("Energy Drink", "ENERGY", 0, 100, 4000L, 45, 0xFF4FC3F7),
    SHIELD_CELL("Shield Cell", "SHIELD", 40, 100, 3500L, 0, 0xFFFFD426),
}

enum class CancelHealReason(val message: String) {
    FIRED_WEAPON("Healing cancelled — weapon fired!"),
    SPRINTING("Healing cancelled — sprinting!"),
    TAKEN_LETHAL("Healing cancelled — knocked!"),
}

data class HealingCastState(
    val item: HealingItem,
    val remainingMs: Long,
    val totalMs: Long = item.castMs,
) {
    val progress: Float
        get() = (1f - (remainingMs.toFloat() / totalMs.coerceAtLeast(1L))).coerceIn(0f, 1f)
}

data class CombatantVitals(
    val hp: Int = 100,
    val shield: Int = 50,
    val boost: Int = 0,
    val isDbno: Boolean = false,
    val isEliminated: Boolean = false,
    val hasRecallCard: Boolean = true,
    val recallUsedThisMatch: Boolean = false,
    val lastHitTimestampMs: Long = -10_000L,
    val dbnoBleedRemainingMs: Long = CombatRules.DBNO_BLEED_MS,
)

object CombatRules {
    const val DBNO_BLEED_MS = 30_000L
    const val REVIVE_HOLD_MS = 5_000L
    const val REVIVE_HP = 30
    const val REVIVE_MAX_RANGE_METERS = 5.0f
    const val RECALL_CHANNEL_MS = 10_000L

    /**
     * Applies incoming damage respecting the 600ms laser-tag hit-stun window.
     */
    fun applyDamage(
        current: CombatantVitals,
        rawDamage: Int,
        nowMs: Long,
        hitStunEnabled: Boolean = true,
        supportsDbno: Boolean = false,
    ): CombatantVitals {
        if (current.isEliminated || rawDamage <= 0) return current
        if (hitStunEnabled && (nowMs - current.lastHitTimestampMs) < ArmaxBrand.HIT_STUN_MS) {
            return current
        }

        val shieldAbsorbed = rawDamage.coerceAtMost(current.shield)
        val remainingShield = current.shield - shieldAbsorbed
        val hpDamage = rawDamage - shieldAbsorbed
        val nextHp = (current.hp - hpDamage).coerceAtLeast(0)

        return if (nextHp == 0) {
            if (supportsDbno && !current.isDbno) {
                current.copy(
                    hp = 0,
                    shield = remainingShield,
                    isDbno = true,
                    lastHitTimestampMs = nowMs,
                    dbnoBleedRemainingMs = DBNO_BLEED_MS,
                )
            } else {
                current.copy(
                    hp = 0,
                    shield = 0,
                    boost = 0,
                    isDbno = false,
                    isEliminated = true,
                    lastHitTimestampMs = nowMs,
                )
            }
        } else {
            current.copy(
                hp = nextHp,
                shield = remainingShield,
                lastHitTimestampMs = nowMs,
            )
        }
    }

    /**
     * Applies true zone damage bypassing hit-stun frames and armor.
     */
    fun applyZoneDamage(current: CombatantVitals, dpsDamage: Int, supportsDbno: Boolean = true): CombatantVitals {
        if (current.isEliminated || dpsDamage <= 0) return current
        val nextHp = (current.hp - dpsDamage).coerceAtLeast(0)
        return if (nextHp == 0) {
            if (supportsDbno && !current.isDbno) {
                current.copy(hp = 0, isDbno = true, dbnoBleedRemainingMs = DBNO_BLEED_MS)
            } else {
                current.copy(hp = 0, boost = 0, isDbno = false, isEliminated = true)
            }
        } else {
            current.copy(hp = nextHp)
        }
    }

    fun applyHeal(current: CombatantVitals, item: HealingItem): CombatantVitals {
        if (current.isEliminated || current.isDbno) return current
        return when (item) {
            HealingItem.SHIELD_CELL -> {
                current.copy(shield = (current.shield + item.healAmount).coerceAtMost(item.maxCap))
            }
            HealingItem.ENERGY_DRINK -> {
                current.copy(boost = (current.boost + item.boostAmount).coerceAtMost(100))
            }
            else -> {
                val healed = (current.hp + item.healAmount).coerceAtMost(item.maxCap)
                current.copy(hp = healed.coerceAtLeast(current.hp))
            }
        }
    }

    /**
     * Gradual boost HP regen inspired by BGMI Energy Drink / Painkiller bar.
     * Drains boost slowly and restores HP up to 100.
     */
    fun tickBoostRegen(current: CombatantVitals, elapsedSec: Float = 1f): CombatantVitals {
        if (current.isEliminated || current.isDbno || current.boost <= 0) return current
        val drain = (2f * elapsedSec).toInt().coerceAtLeast(1)
        val regen = if (current.boost >= 60) (4f * elapsedSec).toInt().coerceAtLeast(1) else (2f * elapsedSec).toInt().coerceAtLeast(1)
        return current.copy(
            boost = (current.boost - drain).coerceAtLeast(0),
            hp = (current.hp + regen).coerceAtMost(100),
        )
    }

    fun tickDbnoBleed(current: CombatantVitals, deltaMs: Long): CombatantVitals {
        if (!current.isDbno || current.isEliminated) return current
        val nextBleed = (current.dbnoBleedRemainingMs - deltaMs).coerceAtLeast(0L)
        return if (nextBleed == 0L) {
            current.copy(isDbno = false, isEliminated = true, dbnoBleedRemainingMs = 0L)
        } else {
            current.copy(dbnoBleedRemainingMs = nextBleed)
        }
    }

    fun revivePlayer(current: CombatantVitals, withinRange: Boolean = true): CombatantVitals {
        if (!current.isDbno || current.isEliminated || !withinRange) return current
        return current.copy(
            hp = REVIVE_HP,
            isDbno = false,
            dbnoBleedRemainingMs = DBNO_BLEED_MS,
        )
    }

    fun recallPlayer(current: CombatantVitals): CombatantVitals {
        if (!current.isEliminated || current.recallUsedThisMatch) return current
        return current.copy(
            hp = 100,
            shield = 25,
            isDbno = false,
            isEliminated = false,
            hasRecallCard = false,
            recallUsedThisMatch = true,
            dbnoBleedRemainingMs = DBNO_BLEED_MS,
        )
    }
}

data class SafeZoneState(
    val phase: Int,
    val centerX: Float,
    val centerY: Float,
    val radiusMeters: Float,
    val damagePerSecond: Int = 2,
    val warningSecondsLeft: Int = 30,
    val isShrinking: Boolean = false,
    val timerOnlyMode: Boolean = false,
) {
    fun isInside(x: Float, y: Float): Boolean {
        val dx = x - centerX
        val dy = y - centerY
        return (dx * dx + dy * dy) <= (radiusMeters * radiusMeters)
    }
}
