package com.promyth74.armax.render

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Distinct first-person recoil & animation feel profiles tuned per weapon class.
 */
data class WeaponKickProfile(
    val kickZ: Float,
    val pitchKickDeg: Float,
    val rollJitterDeg: Float,
    val springStiffness: Float,
    val springDamping: Float,
    val cameraKickDeg: Float,
    val boltCycleAfterFire: Boolean,
    val barrelHeatPerShot: Float,
    val muzzleLightColorHex: Long,
    val isPlasma: Boolean,
) {
    companion object {
        fun forCategory(category: String): WeaponKickProfile = when (category.uppercase()) {
            "SMG" -> WeaponKickProfile(
                kickZ = 0.045f,
                pitchKickDeg = 3.2f,
                rollJitterDeg = 1.6f,
                springStiffness = 280f,
                springDamping = 26f,
                cameraKickDeg = 0.45f,
                boltCycleAfterFire = false,
                barrelHeatPerShot = 0.06f,
                muzzleLightColorHex = 0xFFFFAA44L,
                isPlasma = false,
            )
            "AR" -> WeaponKickProfile(
                kickZ = 0.068f,
                pitchKickDeg = 5.4f,
                rollJitterDeg = 1.9f,
                springStiffness = 220f,
                springDamping = 22f,
                cameraKickDeg = 0.85f,
                boltCycleAfterFire = false,
                barrelHeatPerShot = 0.08f,
                muzzleLightColorHex = 0xFFFF9A2EL,
                isPlasma = false,
            )
            "SNIPER" -> WeaponKickProfile(
                kickZ = 0.125f,
                pitchKickDeg = 11.5f,
                rollJitterDeg = 2.4f,
                springStiffness = 135f,
                springDamping = 17f,
                cameraKickDeg = 2.2f,
                boltCycleAfterFire = true,
                barrelHeatPerShot = 0.14f,
                muzzleLightColorHex = 0xFFFFB240L,
                isPlasma = false,
            )
            "SHOTGUN" -> WeaponKickProfile(
                kickZ = 0.140f,
                pitchKickDeg = 13.0f,
                rollJitterDeg = 3.2f,
                springStiffness = 125f,
                springDamping = 16f,
                cameraKickDeg = 2.6f,
                boltCycleAfterFire = true,
                barrelHeatPerShot = 0.16f,
                muzzleLightColorHex = 0xFFFF8822L,
                isPlasma = false,
            )
            "HEAVY" -> WeaponKickProfile(
                kickZ = 0.165f,
                pitchKickDeg = 14.5f,
                rollJitterDeg = 3.5f,
                springStiffness = 110f,
                springDamping = 15f,
                cameraKickDeg = 3.1f,
                boltCycleAfterFire = true,
                barrelHeatPerShot = 0.22f,
                muzzleLightColorHex = 0xFFFF5E1AL,
                isPlasma = false,
            )
            "PISTOL" -> WeaponKickProfile(
                kickZ = 0.058f,
                pitchKickDeg = 6.8f,
                rollJitterDeg = 1.4f,
                springStiffness = 260f,
                springDamping = 24f,
                cameraKickDeg = 0.70f,
                boltCycleAfterFire = false,
                barrelHeatPerShot = 0.06f,
                muzzleLightColorHex = 0xFFFFAA44L,
                isPlasma = false,
            )
            else -> WeaponKickProfile( // BLASTER (Kenney Modular Blasters)
                kickZ = 0.060f,
                pitchKickDeg = 4.6f,
                rollJitterDeg = 1.2f,
                springStiffness = 240f,
                springDamping = 23f,
                cameraKickDeg = 0.60f,
                boltCycleAfterFire = false,
                barrelHeatPerShot = 0.20f,
                muzzleLightColorHex = 0xFF00F5D4L,
                isPlasma = true,
            )
        }
    }
}

/**
 * Snapshot of the 60 FPS animated first-person weapon transform + light/particle state.
 */
data class FpsWeaponTransformState(
    val posX: Float = HIP_X,
    val posY: Float = HIP_Y,
    val posZ: Float = HIP_Z,
    val pitchDeg: Float = 0f,
    val yawDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val adsProgress: Float = 0f,
    val muzzleLightIntensity: Float = 0f,
    val barrelHeatGlow: Float = 0f,
    val scopeKickY: Float = 0f,
    val cameraKickPitchDeg: Float = 0f,
    val magDropOffset: Float = 0f,
) {
    companion object {
        const val HIP_X = 0.22f
        const val HIP_Y = -0.18f
        const val HIP_Z = -0.45f
        const val ADS_X = 0.0f
        const val ADS_Y = -0.14f
        const val ADS_Z = -0.34f
    }
}

/**
 * Lightweight ejecting brass shell or plasma spark particle (screen-space normalized coordinates).
 */
data class EjectedParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val rotationDeg: Float,
    val spinDegPerSec: Float,
    val life: Float,
    val maxLife: Float,
    val isPlasma: Boolean,
)

/**
 * Critically damped 60 FPS spring physics engine driving first-person weapon transforms:
 * - Figure-8 idle breathing & TYPE_GYROSCOPE inertial weapon sway
 * - Class-distinct recoil kickback, muzzle pitch kick, roll jitter & bolt-cycle tilt
 * - 180ms smooth ADS glide from hipfire (x=+0.22, y=-0.18, z=-0.45) to eye-center (0, -0.06, -0.28)
 * - Diagonal cant tactical reload + mag drop/slam snap
 * - Drop-and-swing weapon equip/switch animation
 * - 45ms muzzle point light flash & barrel heat glow decay
 */
class WeaponSpringAnimator {

    private var profile: WeaponKickProfile = WeaponKickProfile.forCategory("BLASTER")
    private var breathTime: Float = 0f

    // Recoil spring state (position & velocity)
    private var recoilZ: Float = 0f
    private var recoilZVel: Float = 0f
    private var recoilPitch: Float = 0f
    private var recoilPitchVel: Float = 0f
    private var recoilRoll: Float = 0f
    private var recoilRollVel: Float = 0f
    private var camKick: Float = 0f

    // Smooth ADS spring (~180ms critically damped)
    private var adsProgress: Float = 0f
    private var adsVel: Float = 0f

    // Gyroscope inertial lag
    private var swayX: Float = 0f
    private var swayY: Float = 0f
    private var swayRoll: Float = 0f

    // Reload / equip / bolt-cycle timers
    private var muzzleFlashTimer: Float = 0f
    private var barrelHeat: Float = 0f
    private var boltCycleTimer: Float = 0f
    private var equipProgress: Float = 1f // 0 = dropped out of frame, 1 = raised ready

    private val particleList = mutableListOf<EjectedParticle>()
    val particles: List<EjectedParticle> get() = particleList

    var currentState: FpsWeaponTransformState = FpsWeaponTransformState()
        private set

    fun setWeaponCategory(category: String) {
        profile = WeaponKickProfile.forCategory(category)
    }

    fun getProfile(): WeaponKickProfile = profile

    fun triggerFire(rng: Random = Random.Default) {
        // Reduce positional kick slightly when stabilized in ADS so optics stay crisp
        val adsScale = 1f - adsProgress * 0.38f
        recoilZVel += profile.kickZ * 26f * adsScale
        recoilPitchVel += profile.pitchKickDeg * 18f * adsScale
        val rollSign = if (rng.nextBoolean()) 1f else -1f
        recoilRollVel += rollSign * (profile.rollJitterDeg * (0.65f + rng.nextFloat() * 0.7f)) * 16f
        camKick = (camKick + profile.cameraKickDeg * adsScale).coerceAtMost(4.5f)

        muzzleFlashTimer = MUZZLE_LIGHT_DURATION_SEC
        barrelHeat = (barrelHeat + profile.barrelHeatPerShot).coerceIn(0f, 1f)
        if (profile.boltCycleAfterFire) {
            boltCycleTimer = BOLT_CYCLE_DURATION_SEC
        }

        // Spawn brass casing / plasma spark flying right
        val spawnX = if (adsProgress > 0.5f) 0.58f else 0.72f
        val spawnY = if (adsProgress > 0.5f) 0.54f else 0.66f
        particleList.add(
            EjectedParticle(
                x = spawnX,
                y = spawnY,
                vx = 0.42f + rng.nextFloat() * 0.25f,
                vy = -0.52f - rng.nextFloat() * 0.28f,
                rotationDeg = rng.nextFloat() * 360f,
                spinDegPerSec = (if (rng.nextBoolean()) 1f else -1f) * (540f + rng.nextFloat() * 320f),
                life = 0f,
                maxLife = if (profile.isPlasma) 0.32f else 0.58f,
                isPlasma = profile.isPlasma,
            ),
        )
        if (particleList.size > 16) particleList.removeAt(0)
    }

    fun triggerEquip() {
        equipProgress = 0f
        boltCycleTimer = 0.26f
        recoilPitchVel += 12f
    }

    /**
     * Advance all springs and animations by [dtSec].
     */
    fun step(
        dtSec: Float,
        isAds: Boolean,
        isReloading: Boolean,
        reloadProgress: Float,
        gyroParallaxX: Float,
        gyroParallaxY: Float,
        adsTargetY: Float = FpsWeaponTransformState.ADS_Y,
    ): FpsWeaponTransformState {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        breathTime += dt

        // 1. Critically damped ADS glide (~180ms settle)
        val adsTarget = if (isAds && !isReloading) 1f else 0f
        val adsK = 360f
        val adsC = 38f
        val adsAcc = (adsTarget - adsProgress) * adsK - adsVel * adsC
        adsVel += adsAcc * dt
        adsProgress = (adsProgress + adsVel * dt).coerceIn(0f, 1f)

        // 2. Recoil springs (Z kickback, upward pitch kick, roll jitter)
        val k = profile.springStiffness
        val c = profile.springDamping
        recoilZVel += (-recoilZ * k - recoilZVel * c) * dt
        recoilZ = (recoilZ + recoilZVel * dt).coerceIn(-0.04f, 0.24f)

        recoilPitchVel += (-recoilPitch * k - recoilPitchVel * c) * dt
        recoilPitch = (recoilPitch + recoilPitchVel * dt).coerceIn(-4f, 22f)

        recoilRollVel += (-recoilRoll * k - recoilRollVel * c) * dt
        recoilRoll = (recoilRoll + recoilRollVel * dt).coerceIn(-10f, 10f)

        camKick *= exp(-12f * dt)

        // 3. Muzzle flash point light (45ms burst) & barrel heat decay
        if (muzzleFlashTimer > 0f) {
            muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        }
        barrelHeat *= exp(-2.2f * dt)

        // 4. Equip swing-up animation
        if (equipProgress < 1f) {
            equipProgress = (equipProgress + dt * 3.8f).coerceAtMost(1f)
        }
        val equipEase = 1f - (1f - equipProgress) * (1f - equipProgress) * (1f - equipProgress)
        val equipDropY = (1f - equipEase) * -0.26f
        val equipPitch = (1f - equipEase) * -32f

        // 5. Bolt-cycle / pump tilt after Sniper / Shotgun / Heavy shots
        var boltRoll = 0f
        var boltPitch = 0f
        if (boltCycleTimer > 0f) {
            boltCycleTimer = (boltCycleTimer - dt).coerceAtLeast(0f)
            val norm = 1f - (boltCycleTimer / BOLT_CYCLE_DURATION_SEC)
            val wave = sin(norm * Math.PI).toFloat()
            boltRoll = -14f * wave
            boltPitch = 6f * wave
        }

        // 6. Tactical reload cant tilt + mag drop/slam snap
        var reloadRoll = 0f
        var reloadPitch = 0f
        var reloadDropY = 0f
        var magDrop = 0f
        if (isReloading) {
            val rp = reloadProgress.coerceIn(0f, 1f)
            val cant = sin(rp * Math.PI).toFloat()
            reloadRoll = -34f * cant
            reloadPitch = -14f * cant
            reloadDropY = -0.055f * cant
            // Mag drops downward (0.15..0.55), pauses, then slams back up sharply (0.65..0.82)
            magDrop = when {
                rp < 0.15f -> 0f
                rp < 0.45f -> (rp - 0.15f) / 0.30f
                rp < 0.65f -> 1f
                rp < 0.85f -> 1f - (rp - 0.65f) / 0.20f
                else -> 0f
            }
            if (rp > 0.85f) {
                // Sharp upward chamber-rack snap at end of reload
                reloadPitch += sin((rp - 0.85f) / 0.15f * Math.PI).toFloat() * 7.5f
            }
        }

        // 7. Idle figure-8 breathing + inertial gyroscope sway
        val breathScale = 1f - adsProgress * 0.80f
        val breathX = sin(breathTime * 1.45f) * 0.008f * breathScale
        val breathY = sin(breathTime * 2.90f) * 0.005f * breathScale
        val targetSwayX = (-gyroParallaxX * 0.0014f).coerceIn(-0.032f, 0.032f) * (1f - adsProgress * 0.65f)
        val targetSwayY = (gyroParallaxY * 0.0012f).coerceIn(-0.025f, 0.025f) * (1f - adsProgress * 0.65f)
        swayX += (targetSwayX - swayX) * (1f - exp(-10f * dt))
        swayY += (targetSwayY - swayY) * (1f - exp(-10f * dt))
        swayRoll += ((gyroParallaxX * 0.18f).coerceIn(-5f, 5f) - swayRoll) * (1f - exp(-10f * dt))

        // 8. Update brass shell / plasma spark particles
        val it = particleList.iterator()
        while (it.hasNext()) {
            val p = it.next()
            val newLife = p.life + dt
            if (newLife >= p.maxLife) {
                it.remove()
            } else {
                val idx = particleList.indexOf(p)
                if (idx >= 0) {
                    particleList[idx] = p.copy(
                        x = p.x + p.vx * dt,
                        y = p.y + p.vy * dt,
                        vy = p.vy + 1.85f * dt, // gravity
                        rotationDeg = p.rotationDeg + p.spinDegPerSec * dt,
                        life = newLife,
                    )
                }
            }
        }

        val x = lerp(FpsWeaponTransformState.HIP_X, FpsWeaponTransformState.ADS_X, adsProgress) + breathX + swayX
        val y = lerp(FpsWeaponTransformState.HIP_Y, adsTargetY, adsProgress) + breathY + swayY + equipDropY + reloadDropY
        val z = lerp(FpsWeaponTransformState.HIP_Z, FpsWeaponTransformState.ADS_Z, adsProgress) + recoilZ
        val pitch = recoilPitch + equipPitch + boltPitch + reloadPitch
        val roll = recoilRoll + swayRoll + boltRoll + reloadRoll
        val muzzleIntensity = if (muzzleFlashTimer > 0f) (muzzleFlashTimer / MUZZLE_LIGHT_DURATION_SEC) else 0f

        currentState = FpsWeaponTransformState(
            posX = x,
            posY = y,
            posZ = z,
            pitchDeg = pitch,
            yawDeg = 0f,
            rollDeg = roll,
            adsProgress = adsProgress,
            muzzleLightIntensity = muzzleIntensity,
            barrelHeatGlow = barrelHeat,
            scopeKickY = -recoilPitch * 2.4f,
            cameraKickPitchDeg = camKick,
            magDropOffset = magDrop * -0.14f,
        )
        return currentState
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        const val MUZZLE_LIGHT_DURATION_SEC = 0.045f // 45ms crisp orange/cyan receiver flash
        const val BOLT_CYCLE_DURATION_SEC = 0.34f
    }
}
