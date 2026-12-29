package com.promyth74.armax.gameplay

import com.promyth74.armax.core.ArmaxBrand

/**
 * Combat rules engine incorporating:
 * - Real-life laser tag 0.6s hit-stun / invulnerability frames
 * - BGMI DBNO knock & revive timers
 * - Healing consumables (Bandage / First Aid / Medkit / Shield Cell)
 * - Battle Royale safe zone shrinking radius
 */
enum class HealingItem(val label: String, val healAmount: Int, val maxCap: Int, val castMs: Long) {
    BANDAGE("Bandage", 15, 75, 3000L),
    FIRST_AID("First Aid", 75, 75, 5000L),
    MEDKIT("Medkit", 100, 100, 6500L),
    SHIELD_CELL("Shield Cell", 40, 100, 3500L),
}

data class CombatantVitals(
    val hp: Int = 100,
    val shield: Int = 50,
    val isDbno: Boolean = false,
    val isEliminated: Boolean = false,
    val lastHitTimestampMs: Long = -10_000L,
    val dbnoBleedRemainingMs: Long = 30_000L,
)

object CombatRules {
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
                    dbnoBleedRemainingMs = 30_000L,
                )
            } else {
                current.copy(
                    hp = 0,
                    shield = 0,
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

    fun applyHeal(current: CombatantVitals, item: HealingItem): CombatantVitals {
        if (current.isEliminated || current.isDbno) return current
        return if (item == HealingItem.SHIELD_CELL) {
            current.copy(shield = (current.shield + item.healAmount).coerceAtMost(item.maxCap))
        } else {
            val healed = (current.hp + item.healAmount).coerceAtMost(item.maxCap)
            current.copy(hp = healed.coerceAtLeast(current.hp))
        }
    }
}

data class SafeZoneState(
    val phase: Int,
    val centerX: Float,
    val centerY: Float,
    val radiusMeters: Float,
) {
    fun isInside(x: Float, y: Float): Boolean {
        val dx = x - centerX
        val dy = y - centerY
        return (dx * dx + dy * dy) <= (radiusMeters * radiusMeters)
    }
}
