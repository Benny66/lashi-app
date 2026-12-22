package com.poopjournal.domain

/** 动效档位：完整 / 系统减弱动态或设置覆盖 / 帧率降级。 */
enum class MotionTier {
    FULL,
    REDUCED,
    DEGRADED,
}

/** 曲线标记（渲染层映射到具体缓动函数）。 */
enum class Curve {
    EASE_OUT_BACK,
    LINEAR,
    EASE_OUT,
    EASE_IN,
    NONE,
}

/** 拦截反馈形式：完整档为气泡轻摆 3 次，降级档为描边闪烁 1 次。 */
enum class ShakeStyle {
    OFFSET_THREE_TIMES,
    STROKE_FLASH_ONCE,
}

/** 动效参数表（附录 B.6 + 降级列）。 */
data class MotionParams(
    val tier: MotionTier,
    val shapeMorphMs: Int,
    val shapeMorphCurve: Curve,
    val shapeMorphCrossFade: Boolean,
    val colorMs: Int,
    val colorCurve: Curve,
    val easeMs: Int,
    val easeCurve: Curve,
    val bubbleFloatAmplitudeDp: Float,
    val bubbleFloatPeriodMsMin: Int,
    val bubbleFloatPeriodMsMax: Int,
    val bubbleFloatEnabled: Boolean,
    val rotateInertiaDecay: Float,
    val inertiaEnabled: Boolean,
    val selectFeedbackMs: Int,
    val selectScale: Float,
    val saveFlushMs: Int,
    val saveFlushCurve: Curve,
    val blockShakeMs: Int,
    val blockShakeStyle: ShakeStyle,
    val blockShakeCount: Int,
    val blockShakeAmplitudeDp: Float,
) {
    val isDegraded: Boolean get() = tier != MotionTier.FULL
}

/** 帧率降级判定参数（连续 2 秒低于 30fps → 降级，只提示一次）。 */
object FrameMonitorSpec {
    const val THRESHOLD_FPS: Float = 30f
    const val WINDOW_MS: Long = 2_000L

    /** 该提示只出现一次。 */
    const val NOTIFY_ONCE_HINT: String = "已简化动画，可在设置中切换列表模式"
}

/** 旋转一帧的推进结果。 */
data class RotationStep(
    val angleDeg: Float,
    val velocityDegPerFrame: Float,
    val settled: Boolean,
)

/**
 * 动效参数与旋转惯性（纯函数，可 JVM 单测）。
 *
 * 旋转：松手后按每帧 ×0.92 衰减惯性，并在 600ms（36 帧）内回弹至正面 ±8° 内；
 * 降级档（减弱动态 / 帧率降级）仅拖拽、无惯性、直接回正。
 */
object Motion {

    /** 惯性衰减：每帧 ×0.92。 */
    const val INERTIA_DECAY: Float = 0.92f

    /** 回正比例：每帧把角度按此比例拉回正面（0.35 → 6 帧内从 90° 回到 ±8°）。 */
    const val SPRING_RATIO: Float = 0.35f

    /** 帧时长（60fps）。 */
    const val FRAME_MS: Long = 16L

    /** 回正上限：600ms。 */
    const val SETTLE_MAX_MS: Long = 600L

    /** 回正容差：±8°。 */
    const val SETTLE_TOLERANCE_DEG: Float = 8f

    /** 角速度低于此值视为静止（度 / 帧）。 */
    const val VELOCITY_EPSILON: Float = 0.6f

    /** 参数表。 */
    fun params(tier: MotionTier): MotionParams = when (tier) {
        MotionTier.FULL -> MotionParams(
            tier = MotionTier.FULL,
            shapeMorphMs = 280,
            shapeMorphCurve = Curve.EASE_OUT_BACK,
            shapeMorphCrossFade = false,
            colorMs = 240,
            colorCurve = Curve.LINEAR,
            easeMs = 360,
            easeCurve = Curve.EASE_OUT,
            bubbleFloatAmplitudeDp = 4f,
            bubbleFloatPeriodMsMin = 4000,
            bubbleFloatPeriodMsMax = 5200,
            bubbleFloatEnabled = true,
            rotateInertiaDecay = INERTIA_DECAY,
            inertiaEnabled = true,
            selectFeedbackMs = 140,
            selectScale = 1.08f,
            saveFlushMs = 320,
            saveFlushCurve = Curve.EASE_IN,
            blockShakeMs = 240,
            blockShakeStyle = ShakeStyle.OFFSET_THREE_TIMES,
            blockShakeCount = 3,
            blockShakeAmplitudeDp = 3f,
        )

        MotionTier.REDUCED, MotionTier.DEGRADED -> MotionParams(
            tier = tier,
            shapeMorphMs = 120,
            shapeMorphCurve = Curve.LINEAR,
            shapeMorphCrossFade = true,
            colorMs = 0,
            colorCurve = Curve.NONE,
            easeMs = 0,
            easeCurve = Curve.NONE,
            bubbleFloatAmplitudeDp = 0f,
            bubbleFloatPeriodMsMin = 0,
            bubbleFloatPeriodMsMax = 0,
            bubbleFloatEnabled = false,
            rotateInertiaDecay = INERTIA_DECAY,
            inertiaEnabled = false,
            selectFeedbackMs = 0,
            selectScale = 1f,
            saveFlushMs = 0,
            saveFlushCurve = Curve.NONE,
            blockShakeMs = 120,
            blockShakeStyle = ShakeStyle.STROKE_FLASH_ONCE,
            blockShakeCount = 1,
            blockShakeAmplitudeDp = 0f,
        )
    }

    /** 档位判定：设置覆盖优先于系统减弱动态，帧率降级只在两者都不成立时生效（都降级到同一组参数）。 */
    fun tierFor(
        motionOverride: MotionOverride,
        animatorScaleZero: Boolean,
        fpsDegraded: Boolean,
    ): MotionTier = when {
        motionOverride == MotionOverride.REDUCED || animatorScaleZero -> MotionTier.REDUCED
        fpsDegraded -> MotionTier.DEGRADED
        else -> MotionTier.FULL
    }

    /**
     * 旋转一帧推进。
     *
     * - 完整档：`velocity' = velocity × 0.92`，`angle' = angle × (1 − SPRING_RATIO) + velocity'`；
     *   `|angle'| <= 8°` 且 `|velocity'| < VELOCITY_EPSILON` 时吸附到正面并 `settled = true`
     * - 降级档：无惯性，直接回正（`angle' = 0`，`settled = true`）
     */
    fun stepRotation(
        angleDeg: Float,
        velocityDegPerFrame: Float,
        tier: MotionTier = MotionTier.FULL,
    ): RotationStep {
        if (tier != MotionTier.FULL) return RotationStep(0f, 0f, settled = true)
        val nextVelocity = velocityDegPerFrame * INERTIA_DECAY
        val nextAngle = angleDeg * (1f - SPRING_RATIO) + nextVelocity
        val settled = kotlin.math.abs(nextAngle) <= SETTLE_TOLERANCE_DEG &&
            kotlin.math.abs(nextVelocity) < VELOCITY_EPSILON
        return if (settled) {
            RotationStep(0f, 0f, settled = true)
        } else {
            RotationStep(nextAngle, nextVelocity, settled = false)
        }
    }

    /**
     * 从松手状态推进到静止，返回所需帧数与末帧状态（用于单测 600ms 内回正）。
     */
    fun settleFrames(
        angleDeg: Float,
        velocityDegPerFrame: Float,
        tier: MotionTier = MotionTier.FULL,
        maxFrames: Int = 240,
    ): Pair<Int, RotationStep> {
        var angle = angleDeg
        var velocity = velocityDegPerFrame
        var frames = 0
        while (frames < maxFrames) {
            val step = stepRotation(angle, velocity, tier)
            frames += 1
            angle = step.angleDeg
            velocity = step.velocityDegPerFrame
            if (step.settled) return frames to step
        }
        return frames to RotationStep(angle, velocity, settled = false)
    }
}
