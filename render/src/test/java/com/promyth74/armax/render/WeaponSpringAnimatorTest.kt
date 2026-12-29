package com.promyth74.armax.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WeaponSpringAnimatorTest {

    @Test
    fun adsInterpolatesSmoothlyFromHipfireToEyeCenter() {
        val anim = WeaponSpringAnimator()
        anim.setWeaponCategory("AR")
        val hip = anim.step(0.016f, isAds = false, isReloading = false, reloadProgress = 0f, gyroParallaxX = 0f, gyroParallaxY = 0f)
        assertEquals(FpsWeaponTransformState.HIP_X, hip.posX, 0.03f)
        assertEquals(FpsWeaponTransformState.HIP_Z, hip.posZ, 0.03f)

        var state = hip
        repeat(25) {
            state = anim.step(0.016f, isAds = true, isReloading = false, reloadProgress = 0f, gyroParallaxX = 0f, gyroParallaxY = 0f)
        }
        assertTrue("Expected ADS progress near 1.0, got ${state.adsProgress}", state.adsProgress > 0.90f)
        assertEquals(FpsWeaponTransformState.ADS_X, state.posX, 0.04f)
        assertEquals(FpsWeaponTransformState.ADS_Z, state.posZ, 0.04f)
    }

    @Test
    fun fireTriggersRecoilFlashAndDistinctHeavyKick() {
        val smg = WeaponSpringAnimator().apply { setWeaponCategory("SMG") }
        val awm = WeaponSpringAnimator().apply { setWeaponCategory("SNIPER") }
        smg.triggerFire(Random(7))
        awm.triggerFire(Random(7))
        val s1 = smg.step(0.016f, isAds = false, isReloading = false, reloadProgress = 0f, gyroParallaxX = 0f, gyroParallaxY = 0f)
        val a1 = awm.step(0.016f, isAds = false, isReloading = false, reloadProgress = 0f, gyroParallaxX = 0f, gyroParallaxY = 0f)
        assertTrue("Muzzle flash light must activate on fire", a1.muzzleLightIntensity > 0.5f)
        assertTrue("Sniper kick must exceed SMG kick", a1.pitchKickLargerThan(s1))
        assertTrue("Particle should eject on fire", awm.particles.isNotEmpty())
    }

    private fun FpsWeaponTransformState.pitchKickLargerThan(other: FpsWeaponTransformState): Boolean =
        this.pitchDeg > other.pitchDeg && this.posZ > other.posZ
}
