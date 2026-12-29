package com.promyth74.armax.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HudLayoutAndQaTest {

    @Test
    fun allThreeHudProfilesContainAll14Elements() {
        val config = HudLayoutConfig()
        assertEquals(3, HudLayoutProfileType.entries.size)
        assertEquals(14, HudElementId.entries.size)

        HudLayoutProfileType.entries.forEach { profile ->
            val elements = config.profiles[profile]
            assertTrue("Missing profile $profile", elements != null)
            HudElementId.entries.forEach { elementId ->
                assertTrue("Profile $profile missing $elementId", elements!!.containsKey(elementId))
            }
        }
    }

    @Test
    fun placementClampsScaleOpacityAndBounds() {
        val extreme = HudElementPlacement(xNorm = 2.0f, yNorm = -1.0f, scale = 5.0f, opacity = 0.01f, visible = true).clamped()
        assertEquals(0.95f, extreme.xNorm, 0.001f)
        assertEquals(0.06f, extreme.yNorm, 0.001f)
        assertEquals(1.80f, extreme.scale, 0.001f)
        assertEquals(0.20f, extreme.opacity, 0.001f)
    }

    @Test
    fun resetOnlyResetsActiveProfile() {
        val base = HudLayoutConfig(activeProfile = HudLayoutProfileType.CUSTOM)
        val edited = base.updateElement(HudElementId.RIGHT_FIRE, HudElementPlacement(0.25f, 0.25f, 1.5f, 0.5f, true))
        assertEquals(0.25f, edited.placementOf(HudElementId.RIGHT_FIRE).xNorm, 0.001f)

        val reset = edited.resetActiveProfile()
        assertEquals(0.89f, reset.placementOf(HudElementId.RIGHT_FIRE).xNorm, 0.001f)
    }

    @Test
    fun brandingAndThermalDefaultsMatchReleaseRequirements() {
        assertEquals("Armax", ArmaxBrand.APP_NAME)
        assertEquals("Armax — Made by promyth 74", ArmaxBrand.CREDITS)
        assertFalse(ArmaxSettings().highlightRecorderEnabled)
        assertTrue(ArmaxSettings().oppoF11ThermalSaverEnabled)
    }
}
