package com.promyth74.armax.render

import android.opengl.Matrix
import com.google.android.filament.Engine
import com.google.android.filament.TransformManager
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Caches Filament child entity transform handles & base local matrices for one articulated
 * enemy `.glb` (`enemy_bot_operator.glb`, `enemy_zombie.glb`, `enemy_boss_zombie.glb`,
 * `enemy_drone.glb`, `enemy_boss_drone.glb`) so 60 FPS limb animation does ZERO allocations.
 */
class ArticulatedEnemyRig(
    val kind: WorldEntityKind,
    val asset: FilamentAsset,
    val isBoss: Boolean,
    tm: TransformManager,
) {
    class Joint(val entity: Int, val baseLocalMat: FloatArray)

    private fun findJoint(name: String, tm: TransformManager): Joint? {
        val e = asset.getFirstEntityByName(name)
        if (e == 0) return null
        val inst = tm.getInstance(e)
        if (inst == 0) return null
        val m = FloatArray(16)
        tm.getTransform(inst, m)
        return Joint(e, m)
    }

    val torso = findJoint("torso", tm)
    val head = findJoint("head", tm)
    val armL = findJoint("arm_l", tm)
    val armR = findJoint("arm_r", tm)
    val legL = findJoint("leg_l", tm)
    val legR = findJoint("leg_r", tm)
    val rotorL = findJoint("rotor_l", tm)
    val rotorR = findJoint("rotor_r", tm)
    val shieldRing = findJoint("shield_ring", tm)
    val visorEntity = asset.getFirstEntityByName("visor")
    val teamTrimEntity = asset.getFirstEntityByName("team_trim")
    val weakCoreEntity = asset.getFirstEntityByName("weak_core")
}

/**
 * 60 FPS Procedural Enemy Animation Controller.
 *
 * Drives child transform nodes every frame:
 *   - Leg stride + arm swing + torso bob while advancing/strafing
 *   - High-speed rotor spin + energy shield pulse on Drones & Boss Drones
 *   - Violent backward stagger/flinch recoil + bright white/gold 90ms hit flash
 *   - 0.75s Attack Telegraph pulsing crimson-orange visor/eye glow
 *   - Dramatic collapse / shrinking dissolve on elimination
 */
object EnemyAnimator {
    private val tmpMat = FloatArray(16)
    private val rotMat = FloatArray(16)

    fun applyFrame(
        eng: Engine,
        rig: ArticulatedEnemyRig,
        obj: RenderWorldObject,
        tSec: Double,
    ) {
        val tm = eng.transformManager
        val rm = eng.renderableManager
        val walk = obj.walkPhaseRad
        val moving = !obj.isDefeated && (obj.kind == WorldEntityKind.BOT_OPERATOR || obj.kind == WorldEntityKind.ZOMBIE)
        val strideDeg = if (moving) sin(walk.toDouble()).toFloat() * 30f else 0f
        val bobY = when {
            obj.isDefeated -> 0f
            obj.kind == WorldEntityKind.DRONE -> sin(tSec * 2.8 + obj.id.hashCode()).toFloat() * 0.04f
            moving -> abs(sin(walk.toDouble())).toFloat() * 0.06f
            else -> sin(tSec * 2.2).toFloat() * 0.02f
        }
        val staggerPitch = if (obj.isStaggered) -18f else 0f

        // Articulated legs (opposing stride swing around hip pivot X axis)
        applyJointLocalOffset(tm, rig.legL, pitchDeg = strideDeg)
        applyJointLocalOffset(tm, rig.legR, pitchDeg = -strideDeg)

        // Articulated arms (zombie claw reach sway / bot rifle recoil)
        when (obj.kind) {
            WorldEntityKind.ZOMBIE -> {
                val sway = sin(walk.toDouble() * 0.8).toFloat() * 14f
                applyJointLocalOffset(tm, rig.armL, pitchDeg = sway - 6f + staggerPitch * 0.6f)
                applyJointLocalOffset(tm, rig.armR, pitchDeg = -sway - 6f + staggerPitch * 0.6f)
            }
            WorldEntityKind.BOT_OPERATOR -> {
                val recoil = if (obj.isStaggered) -14f else if (obj.isTelegraphing) -3f else 0f
                applyJointLocalOffset(tm, rig.armL, pitchDeg = recoil)
                applyJointLocalOffset(tm, rig.armR, pitchDeg = recoil)
            }
            else -> Unit
        }

        // Torso bob & violent backward flinch recoil on hit
        applyJointLocalOffset(tm, rig.torso, ty = bobY, pitchDeg = staggerPitch)
        applyJointLocalOffset(tm, rig.head, ty = bobY * 0.6f, pitchDeg = staggerPitch * 0.9f)

        // High-speed Drone rotor spin
        val spinDeg = ((tSec * 920.0) % 360.0).toFloat()
        applyJointLocalOffset(tm, rig.rotorL, yawDeg = spinDeg)
        applyJointLocalOffset(tm, rig.rotorR, yawDeg = -spinDeg)

        // Boss Drone translucent cyan energy shield ring pulse / hide when shield down
        rig.shieldRing?.let { sr ->
            val sc = if (obj.shieldUp && !obj.isDefeated) 1.0f + sin(tSec * 4.0).toFloat() * 0.04f else 0.001f
            applyJointLocalOffset(tm, sr, yawDeg = ((tSec * 55.0) % 360.0).toFloat(), scale = sc)
        }

        // Emissive state: 90ms White/Gold Hit Flash > 0.75s Attack Telegraph Crimson-Orange > Team Color
        val telePulse = 0.55f + 0.45f * abs(sin(tSec * 18.0).toFloat())
        if (obj.isHitFlashing) {
            // Bright white/gold flash across entire enemy mesh
            rig.asset.entities.forEach { e ->
                setEntityEmissive(rm, e, 1.0f, 0.88f, 0.48f)
            }
        } else {
            // Restore body emissive cleanly
            rig.asset.entities.forEach { e ->
                if (e != rig.visorEntity && e != rig.teamTrimEntity && e != rig.weakCoreEntity && e != rig.rotorL?.entity && e != rig.rotorR?.entity && e != rig.shieldRing?.entity) {
                    setEntityEmissive(rm, e, 0f, 0f, 0f)
                }
            }
            // Team trim & visor colors
            val (tr, tg, tb) = when (obj.teamIndex) {
                1 -> Triple(1.0f, 0.18f, 0.22f) // Red team
                2 -> Triple(0.16f, 0.62f, 1.0f) // Blue team
                else -> when (obj.kind) {
                    WorldEntityKind.ZOMBIE -> Triple(0.45f, 0.96f, 0.15f)
                    WorldEntityKind.DRONE -> Triple(1.0f, 0.18f, 0.16f)
                    else -> Triple(0.0f, 0.94f, 0.88f) // Cyan FFA Operator
                }
            }
            if (rig.teamTrimEntity != 0) {
                setEntityEmissive(rm, rig.teamTrimEntity, tr * 0.85f, tg * 0.85f, tb * 0.85f)
                setEntityBaseColor(rm, rig.teamTrimEntity, tr, tg, tb, 1f)
            }
            if (rig.visorEntity != 0) {
                if (obj.isTelegraphing) {
                    // 0.75s Attack Telegraph charging bright crimson-orange!
                    setEntityEmissive(rm, rig.visorEntity, 1.0f, 0.28f * telePulse, 0.04f)
                    setEntityBaseColor(rm, rig.visorEntity, 1.0f, 0.36f * telePulse, 0.08f, 1f)
                } else {
                    setEntityEmissive(rm, rig.visorEntity, tr, tg, tb)
                    setEntityBaseColor(rm, rig.visorEntity, tr, tg, tb, 1f)
                }
            }
            if (rig.weakCoreEntity != 0) {
                val coreGlow = if (obj.isTelegraphing || !obj.shieldUp) 1.0f else 0.35f
                setEntityEmissive(rm, rig.weakCoreEntity, coreGlow, coreGlow * 0.20f, coreGlow * 0.12f)
            }
            // Subtle thruster ring glow
            rig.rotorL?.entity?.let { if (it != 0) setEntityEmissive(rm, it, if (obj.isBoss) 0.9f else 0f, if (obj.isBoss) 0.45f else 0.72f, if (obj.isBoss) 0.05f else 0.68f) }
            rig.rotorR?.entity?.let { if (it != 0) setEntityEmissive(rm, it, if (obj.isBoss) 0.9f else 0f, if (obj.isBoss) 0.45f else 0.72f, if (obj.isBoss) 0.05f else 0.68f) }
        }
    }

    private fun applyJointLocalOffset(
        tm: TransformManager,
        joint: ArticulatedEnemyRig.Joint?,
        ty: Float = 0f,
        pitchDeg: Float = 0f,
        yawDeg: Float = 0f,
        scale: Float = 1f,
    ) {
        if (joint == null) return
        val inst = tm.getInstance(joint.entity)
        if (inst == 0) return
        Matrix.setIdentityM(rotMat, 0)
        if (ty != 0f) Matrix.translateM(rotMat, 0, 0f, ty, 0f)
        if (yawDeg != 0f) Matrix.rotateM(rotMat, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(rotMat, 0, pitchDeg, 1f, 0f, 0f)
        if (scale != 1f) Matrix.scaleM(rotMat, 0, scale, scale, scale)
        Matrix.multiplyMM(tmpMat, 0, joint.baseLocalMat, 0, rotMat, 0)
        tm.setTransform(inst, tmpMat)
    }

    private fun setEntityEmissive(rm: com.google.android.filament.RenderableManager, entity: Int, r: Float, g: Float, b: Float) {
        val ri = rm.getInstance(entity)
        if (ri == 0) return
        for (p in 0 until rm.getPrimitiveCount(ri)) {
            runCatching {
                rm.getMaterialInstanceAt(ri, p).setParameter("emissiveFactor", r, g, b)
            }
        }
    }

    private fun setEntityBaseColor(rm: com.google.android.filament.RenderableManager, entity: Int, r: Float, g: Float, b: Float, a: Float) {
        val ri = rm.getInstance(entity)
        if (ri == 0) return
        for (p in 0 until rm.getPrimitiveCount(ri)) {
            runCatching {
                rm.getMaterialInstanceAt(ri, p).setParameter("baseColorFactor", r, g, b, a)
            }
        }
    }
}
