package com.poopjournal

import com.poopjournal.domain.Curve
import com.poopjournal.domain.Motion
import com.poopjournal.domain.MotionOverride
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.ShakeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MotionParamsTest {

    @Test
    fun fullTierMatchesAppendixB6() {
        val p = Motion.params(MotionTier.FULL)
        assertEquals(280, p.shapeMorphMs)
        assertEquals(Curve.EASE_OUT_BACK, p.shapeMorphCurve)
        assertFalse(p.shapeMorphCrossFade)
        assertEquals(240, p.colorMs)
        assertEquals(Curve.LINEAR, p.colorCurve)
        assertEquals(360, p.easeMs)
        assertEquals(Curve.EASE_OUT, p.easeCurve)
        assertEquals(4f, p.bubbleFloatAmplitudeDp, 0.001f)
        assertEquals(4000, p.bubbleFloatPeriodMsMin)
        assertEquals(5200, p.bubbleFloatPeriodMsMax)
        assertTrue(p.bubbleFloatEnabled)
        assertEquals(0.92f, p.rotateInertiaDecay, 0.0001f)
        assertTrue(p.inertiaEnabled)
        assertEquals(140, p.selectFeedbackMs)
        assertEquals(1.08f, p.selectScale, 0.0001f)
        assertEquals(320, p.saveFlushMs)
        assertEquals(Curve.EASE_IN, p.saveFlushCurve)
        assertEquals(240, p.blockShakeMs)
        assertEquals(ShakeStyle.OFFSET_THREE_TIMES, p.blockShakeStyle)
        assertEquals(3, p.blockShakeCount)
        assertEquals(3f, p.blockShakeAmplitudeDp, 0.001f)
        assertFalse(p.isDegraded)
    }

    @Test
    fun reducedTierMatchesDegradedColumn() {
        val p = Motion.params(MotionTier.REDUCED)
        assertEquals(120, p.shapeMorphMs)
        assertTrue(p.shapeMorphCrossFade)
        assertEquals(0, p.colorMs)
        assertEquals(0, p.easeMs)
        assertFalse(p.bubbleFloatEnabled)
        assertEquals(0f, p.bubbleFloatAmplitudeDp, 0.001f)
        assertFalse(p.inertiaEnabled)
        assertEquals(0, p.selectFeedbackMs)
        assertEquals(1f, p.selectScale, 0.0001f)
        assertEquals(0, p.saveFlushMs)
        assertEquals(ShakeStyle.STROKE_FLASH_ONCE, p.blockShakeStyle)
        assertEquals(1, p.blockShakeCount)
        assertEquals(0f, p.blockShakeAmplitudeDp, 0.001f)
        assertTrue(p.isDegraded)
    }

    @Test
    fun degradedTierSharesReducedParams() {
        val reduced = Motion.params(MotionTier.REDUCED)
        val degraded = Motion.params(MotionTier.DEGRADED)
        assertEquals(reduced.copy(tier = MotionTier.DEGRADED), degraded)
    }

    @Test
    fun inertiaDecaysByPointNineTwoEachFrame() {
        var velocity = 10f
        var angle = 0f
        val expected = listOf(9.2f, 8.464f, 7.7869f)
        var step = Motion.stepRotation(angle, velocity)
        expected.forEachIndexed { index, value ->
            assertEquals("第 ${index + 1} 帧", value, step.velocityDegPerFrame, 0.001f)
            velocity = step.velocityDegPerFrame
            step = Motion.stepRotation(step.angleDeg, velocity)
        }
        assertEquals(Motion.INERTIA_DECAY, 0.92f, 0.000001f)
    }

    @Test
    fun rotationSettlesWithinSixHundredMilliseconds() {
        // 90° 松手：无初始角速度
        val (framesFromAngle, stepFromAngle) = Motion.settleFrames(90f, 0f)
        assertTrue(stepFromAngle.settled)
        assertTrue("回正用了 $framesFromAngle 帧", framesFromAngle * Motion.FRAME_MS <= Motion.SETTLE_MAX_MS)
        assertEquals(0f, stepFromAngle.angleDeg, 0.001f)

        // 带惯性：每帧 ×0.92 衰减后仍须在 600ms 内回正
        val (framesFromFling, stepFromFling) = Motion.settleFrames(0f, 10f)
        assertTrue(stepFromFling.settled)
        assertTrue("惯性回正用了 $framesFromFling 帧", framesFromFling * Motion.FRAME_MS <= Motion.SETTLE_MAX_MS)
        assertEquals(0f, stepFromFling.angleDeg, 0.001f)
    }

    @Test
    fun rotationAnglesStayWithinSettleToleranceBeforeSnap() {
        var step = Motion.stepRotation(20f, 0f)
        var guard = 0
        while (!step.settled && guard < 60) {
            if (!step.settled) {
                assertTrue(abs(step.angleDeg) <= 20f)
            }
            step = Motion.stepRotation(step.angleDeg, step.velocityDegPerFrame)
            guard += 1
        }
        assertTrue(step.settled)
    }

    @Test
    fun degradedTierSnapsBackWithoutInertia() {
        val step = Motion.stepRotation(90f, 12f, MotionTier.DEGRADED)
        assertTrue(step.settled)
        assertEquals(0f, step.angleDeg, 0.001f)
        assertEquals(0f, step.velocityDegPerFrame, 0.001f)

        val reduced = Motion.stepRotation(45f, 8f, MotionTier.REDUCED)
        assertTrue(reduced.settled)
        assertEquals(0f, reduced.angleDeg, 0.001f)
    }

    @Test
    fun tierResolutionPrefersOverrideThenSystemThenFps() {
        assertEquals(
            MotionTier.FULL,
            Motion.tierFor(MotionOverride.AUTO, animatorScaleZero = false, fpsDegraded = false),
        )
        assertEquals(
            MotionTier.REDUCED,
            Motion.tierFor(MotionOverride.REDUCED, animatorScaleZero = false, fpsDegraded = false),
        )
        assertEquals(
            MotionTier.REDUCED,
            Motion.tierFor(MotionOverride.AUTO, animatorScaleZero = true, fpsDegraded = false),
        )
        assertEquals(
            MotionTier.DEGRADED,
            Motion.tierFor(MotionOverride.AUTO, animatorScaleZero = false, fpsDegraded = true),
        )
        assertEquals(
            MotionTier.REDUCED,
            Motion.tierFor(MotionOverride.REDUCED, animatorScaleZero = true, fpsDegraded = true),
        )
    }
}
