package com.promyth74.armax.core

import kotlinx.serialization.Serializable

/**
 * Every customizable HUD element in Armax (BGMI-style drag-and-drop editor).
 */
@Serializable
enum class HudElementId(val label: String, val shortLabel: String) {
    LEFT_FIRE("Left Fire Button", "L-FIRE"),
    RIGHT_FIRE("Right Fire Button", "FIRE"),
    ADS_SCOPE("ADS / Scope Button", "ADS"),
    RELOAD("Reload Button", "RLD"),
    WEAPON_SLOT_1("Weapon Slot 1", "GUN 1"),
    WEAPON_SLOT_2("Weapon Slot 2", "GUN 2"),
    WEAPON_SIDEARM("Sidearm Slot", "PISTOL"),
    HEALING_WHEEL("Healing Wheel", "HEAL"),
    GRENADE_GADGET("Grenade / Gadget", "FRAG"),
    QUICK_CHAT("Quick-Chat Wheel", "CHAT"),
    PTT_MIC("PTT Squad Mic", "PTT"),
    REVIVE_RECALL("Revive / Recall", "REV"),
    COMPASS_RADAR("Compass / UAV Radar", "RADAR"),
    KILL_FEED("Kill Feed Banner", "KILLFEED"),
}

@Serializable
enum class HudLayoutProfileType(val label: String) {
    THUMB_2F("Thumb 2-Finger"),
    CLAW_4F("Claw 4-Finger"),
    CUSTOM("Custom"),
}

@Serializable
data class HudElementPlacement(
    val xNorm: Float, // 0.05f .. 0.95f
    val yNorm: Float, // 0.06f .. 0.94f
    val scale: Float = 1.0f, // 0.50f .. 1.80f
    val opacity: Float = 0.90f, // 0.20f .. 1.00f
    val visible: Boolean = true,
) {
    fun clamped(): HudElementPlacement = copy(
        xNorm = xNorm.coerceIn(0.05f, 0.95f),
        yNorm = yNorm.coerceIn(0.06f, 0.94f),
        scale = scale.coerceIn(0.50f, 1.80f),
        opacity = opacity.coerceIn(0.20f, 1.00f),
    )
}

@Serializable
data class HudLayoutConfig(
    val activeProfile: HudLayoutProfileType = HudLayoutProfileType.THUMB_2F,
    val profiles: Map<HudLayoutProfileType, Map<HudElementId, HudElementPlacement>> = defaultProfiles(),
) {
    fun activeElements(): Map<HudElementId, HudElementPlacement> =
        profiles[activeProfile] ?: defaultElementsFor(activeProfile)

    fun placementOf(id: HudElementId): HudElementPlacement =
        activeElements()[id]?.clamped() ?: defaultElementsFor(activeProfile)[id] ?: HudElementPlacement(0.5f, 0.5f)

    fun updateElement(id: HudElementId, placement: HudElementPlacement): HudLayoutConfig {
        val currentMap = activeElements().toMutableMap()
        currentMap[id] = placement.clamped()
        val updatedProfiles = profiles.toMutableMap()
        updatedProfiles[activeProfile] = currentMap
        return copy(profiles = updatedProfiles)
    }

    fun resetActiveProfile(): HudLayoutConfig {
        val updatedProfiles = profiles.toMutableMap()
        updatedProfiles[activeProfile] = defaultElementsFor(activeProfile)
        return copy(profiles = updatedProfiles)
    }

    companion object {
        fun defaultElementsFor(profile: HudLayoutProfileType): Map<HudElementId, HudElementPlacement> = when (profile) {
            HudLayoutProfileType.THUMB_2F -> mapOf(
                HudElementId.LEFT_FIRE to HudElementPlacement(0.11f, 0.62f, 0.90f, 0.80f, false),
                HudElementId.RIGHT_FIRE to HudElementPlacement(0.89f, 0.78f, 1.15f, 0.95f, true),
                HudElementId.ADS_SCOPE to HudElementPlacement(0.80f, 0.62f, 1.00f, 0.90f, true),
                HudElementId.RELOAD to HudElementPlacement(0.76f, 0.84f, 0.92f, 0.88f, true),
                HudElementId.WEAPON_SLOT_1 to HudElementPlacement(0.38f, 0.90f, 0.90f, 0.85f, true),
                HudElementId.WEAPON_SLOT_2 to HudElementPlacement(0.50f, 0.90f, 0.90f, 0.85f, true),
                HudElementId.WEAPON_SIDEARM to HudElementPlacement(0.62f, 0.90f, 0.85f, 0.80f, true),
                HudElementId.HEALING_WHEEL to HudElementPlacement(0.18f, 0.84f, 0.95f, 0.90f, true),
                HudElementId.GRENADE_GADGET to HudElementPlacement(0.27f, 0.84f, 0.90f, 0.88f, true),
                HudElementId.QUICK_CHAT to HudElementPlacement(0.87f, 0.44f, 0.90f, 0.85f, true),
                HudElementId.PTT_MIC to HudElementPlacement(0.80f, 0.44f, 0.88f, 0.85f, true),
                HudElementId.REVIVE_RECALL to HudElementPlacement(0.50f, 0.74f, 1.00f, 0.92f, true),
                HudElementId.COMPASS_RADAR to HudElementPlacement(0.50f, 0.08f, 0.95f, 0.90f, true),
                HudElementId.KILL_FEED to HudElementPlacement(0.15f, 0.22f, 0.90f, 0.88f, true),
            )

            HudLayoutProfileType.CLAW_4F -> mapOf(
                HudElementId.LEFT_FIRE to HudElementPlacement(0.10f, 0.24f, 1.25f, 0.92f, true),
                HudElementId.RIGHT_FIRE to HudElementPlacement(0.90f, 0.76f, 0.95f, 0.82f, true),
                HudElementId.ADS_SCOPE to HudElementPlacement(0.89f, 0.24f, 1.20f, 0.92f, true),
                HudElementId.RELOAD to HudElementPlacement(0.82f, 0.42f, 1.00f, 0.90f, true),
                HudElementId.WEAPON_SLOT_1 to HudElementPlacement(0.39f, 0.91f, 0.88f, 0.86f, true),
                HudElementId.WEAPON_SLOT_2 to HudElementPlacement(0.50f, 0.91f, 0.88f, 0.86f, true),
                HudElementId.WEAPON_SIDEARM to HudElementPlacement(0.61f, 0.91f, 0.84f, 0.82f, true),
                HudElementId.HEALING_WHEEL to HudElementPlacement(0.10f, 0.74f, 0.95f, 0.88f, true),
                HudElementId.GRENADE_GADGET to HudElementPlacement(0.19f, 0.74f, 0.92f, 0.88f, true),
                HudElementId.QUICK_CHAT to HudElementPlacement(0.82f, 0.56f, 0.86f, 0.82f, true),
                HudElementId.PTT_MIC to HudElementPlacement(0.74f, 0.56f, 0.86f, 0.82f, true),
                HudElementId.REVIVE_RECALL to HudElementPlacement(0.50f, 0.73f, 1.00f, 0.92f, true),
                HudElementId.COMPASS_RADAR to HudElementPlacement(0.50f, 0.08f, 0.92f, 0.86f, true),
                HudElementId.KILL_FEED to HudElementPlacement(0.26f, 0.22f, 0.86f, 0.84f, true),
            )

            HudLayoutProfileType.CUSTOM -> defaultElementsFor(HudLayoutProfileType.THUMB_2F)
        }

        fun defaultProfiles(): Map<HudLayoutProfileType, Map<HudElementId, HudElementPlacement>> = mapOf(
            HudLayoutProfileType.THUMB_2F to defaultElementsFor(HudLayoutProfileType.THUMB_2F),
            HudLayoutProfileType.CLAW_4F to defaultElementsFor(HudLayoutProfileType.CLAW_4F),
            HudLayoutProfileType.CUSTOM to defaultElementsFor(HudLayoutProfileType.CUSTOM),
        )
    }
}
