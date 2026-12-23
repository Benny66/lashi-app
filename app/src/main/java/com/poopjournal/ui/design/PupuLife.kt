package com.poopjournal.ui.design

import com.poopjournal.domain.RenderSpec
import kotlin.math.PI
import kotlin.math.sin

/** 待机小动作（每约 7s 循环一次；静态档不播放）。 */
enum class IdleAction { NONE, TILT, PEEK, STRETCH, WIGGLE }

/** 点选换装演出：形状 / 颜色 / 顺畅度（服饰）/ 便后感受（道具）。 */
enum class SelectCue { NONE, SHAPE, COLOR, OUTFIT, PROP }

/**
 * 记录器噗噗一帧的姿态（纯数据，单位：dp / 度 / 倍率）。
 * `ring` 仅在 [SelectCue.COLOR] 演出中为 0..1 的扩散进度；其余时候为 0。
 */
data class PupuPose(
    val dxDp: Float = 0f,
    val dyDp: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val tiltDeg: Float = 0f,
    val spinDeg: Float = 0f,
    val ring: Float = 0f,
    val cue: SelectCue = SelectCue.NONE,
    val action: IdleAction = IdleAction.NONE,
)

/**
 * 噗噗「活起来」的纯函数动效表（无 Android 依赖，可 JVM 单测）。
 *
 * - 待机：约 2.8s 呼吸（scaleY ±1.5% + 轻微起伏）、约 5.2s 轻度摇摆（±1.1°）；
 *   进入页面约 1.8s 后每约 7s 做一次 0.9s 小动作，按 TILT → PEEK → STRETCH → WIGGLE 循环（左右交替）。
 * - 换装演出：由新旧 [RenderSpec] 差异判定，优先级 形状 > 颜色 > 顺畅度 > 感受，同时只播一种；
 *   演出期间暂停待机小动作（眨眼由 [PupuBlink] 独立继续）。
 * - `REDUCED` / `DEGRADED` 档、占位态、分享竖图由调用方传入静止姿态，不经过本表。
 */
object PupuLife {

    const val BREATH_PERIOD_MS: Long = 2800L
    const val SWAY_PERIOD_MS: Long = 5200L
    const val IDLE_FIRST_MS: Long = 1800L
    const val IDLE_PERIOD_MS: Long = 7000L
    const val IDLE_DURATION_MS: Long = 900L

    const val SHAPE_MS: Long = 420L
    const val COLOR_MS: Long = 360L
    const val OUTFIT_MS: Long = 420L
    const val PROP_MS: Long = 360L

    /** 演出掉落起始高度（dp）。 */
    const val OUTFIT_DROP_DP: Float = 34f

    private val IDLE_ORDER = listOf(IdleAction.TILT, IdleAction.PEEK, IdleAction.STRETCH, IdleAction.WIGGLE)

    /** 由新旧规格差异判定应播放的演出；首次进入（prev == null）或规格未变返回 [SelectCue.NONE]。 */
    fun cueOf(prev: RenderSpec?, next: RenderSpec): SelectCue {
        if (prev == null) return SelectCue.NONE
        return when {
            prev.shapeKey != next.shapeKey -> SelectCue.SHAPE
            prev.tint != next.tint -> SelectCue.COLOR
            prev.action != next.action -> SelectCue.OUTFIT
            prev.expression != next.expression -> SelectCue.PROP
            else -> SelectCue.NONE
        }
    }

    fun durationMs(cue: SelectCue): Long = when (cue) {
        SelectCue.SHAPE -> SHAPE_MS
        SelectCue.COLOR -> COLOR_MS
        SelectCue.OUTFIT -> OUTFIT_MS
        SelectCue.PROP -> PROP_MS
        SelectCue.NONE -> 0L
    }

    /** 当前时刻（进入页面起算毫秒）是否处于某个待机小动作窗口；不在窗口返回 [IdleAction.NONE]。 */
    fun idleActionAt(elapsedMs: Long): IdleAction {
        val local = elapsedMs - IDLE_FIRST_MS
        if (local < 0L) return IdleAction.NONE
        val cycle = local / IDLE_PERIOD_MS
        val inCycle = local % IDLE_PERIOD_MS
        if (inCycle >= IDLE_DURATION_MS) return IdleAction.NONE
        return IDLE_ORDER[(cycle % IDLE_ORDER.size).toInt()]
    }

    /** 待机姿态：呼吸 + 摇摆 + 到点时叠加一个小动作。 */
    fun idlePose(elapsedMs: Long): PupuPose {
        if (elapsedMs < 0L) return PupuPose()
        val t = elapsedMs.toDouble()
        val breath = sin(2.0 * PI * t / BREATH_PERIOD_MS).toFloat()
        val sway = sin(2.0 * PI * t / SWAY_PERIOD_MS).toFloat()
        var dx = 0f
        var dy = -1.5f * breath
        var sx = 1f - 0.008f * breath
        var sy = 1f + 0.015f * breath
        var tilt = 1.1f * sway
        var action = IdleAction.NONE

        val local = elapsedMs - IDLE_FIRST_MS
        if (local >= 0L) {
            val cycle = local / IDLE_PERIOD_MS
            val inCycle = local % IDLE_PERIOD_MS
            if (inCycle < IDLE_DURATION_MS) {
                val p = inCycle.toFloat() / IDLE_DURATION_MS
                val env = sin(PI * p).toFloat()
                val dir = if ((cycle / IDLE_ORDER.size) % 2L == 0L) 1f else -1f
                action = IDLE_ORDER[(cycle % IDLE_ORDER.size).toInt()]
                when (action) {
                    IdleAction.TILT -> tilt += 6f * dir * env
                    IdleAction.PEEK -> {
                        dx += 10f * dir * env
                        tilt += 2.5f * dir * env
                    }
                    IdleAction.STRETCH -> {
                        sy += 0.07f * env
                        sx -= 0.03f * env
                        dy -= 6f * env
                    }
                    IdleAction.WIGGLE -> {
                        tilt += 3.5f * sin(4.0 * PI * p).toFloat() * env
                        dx += 2f * sin(2.0 * PI * p).toFloat()
                    }
                    IdleAction.NONE -> Unit
                }
            }
        }
        return PupuPose(dxDp = dx, dyDp = dy, scaleX = sx, scaleY = sy, tiltDeg = tilt, action = action)
    }

    /**
     * 单次换装演出姿态（[elapsedMs] 为自演出开始起算的毫秒）。
     * 超出时长返回中性姿态（SHAPE / COLOR 的 `cue` 仍保留，便于调用方决定是否画色环）。
     */
    fun cuePose(cue: SelectCue, elapsedMs: Long): PupuPose {
        if (cue == SelectCue.NONE) return PupuPose()
        val dur = durationMs(cue)
        if (elapsedMs < 0L || elapsedMs >= dur) {
            return if (cue == SelectCue.COLOR) PupuPose(cue = SelectCue.COLOR, ring = 1f) else PupuPose(cue = cue)
        }
        val p = elapsedMs.toFloat() / dur
        return when (cue) {
            SelectCue.SHAPE -> {
                val bounce = sin(2.0 * PI * p).toFloat() * (1f - 0.35f * p)
                PupuPose(
                    dyDp = -8f * sin(PI * p).toFloat(),
                    scaleX = 1f + 0.12f * bounce,
                    scaleY = 1f - 0.10f * bounce,
                    spinDeg = 180f * (1f - easeOutCubic(p)),
                    cue = SelectCue.SHAPE,
                )
            }

            SelectCue.COLOR -> {
                val pop = sin(PI * p).toFloat()
                PupuPose(
                    dyDp = -4f * pop,
                    scaleX = 1f + 0.05f * pop,
                    scaleY = 1f + 0.05f * pop,
                    ring = p,
                    cue = SelectCue.COLOR,
                )
            }

            SelectCue.OUTFIT -> {
                val k = easeOutBack(p)
                PupuPose(
                    dyDp = -OUTFIT_DROP_DP * (1f - k),
                    scaleX = 1f - 0.03f * (1f - p),
                    scaleY = 1f + 0.05f * sin(PI * p).toFloat(),
                    cue = SelectCue.OUTFIT,
                )
            }

            SelectCue.PROP -> {
                val pop = sin(PI * p).toFloat()
                PupuPose(
                    dyDp = -10f * pop,
                    scaleX = 1f + 0.09f * pop,
                    scaleY = 1f + 0.13f * pop,
                    tiltDeg = 2.5f * sin(2.0 * PI * p).toFloat(),
                    cue = SelectCue.PROP,
                )
            }

            SelectCue.NONE -> PupuPose()
        }
    }

    /** 合成一帧姿态：演出窗口内只播演出（暂停待机小动作），否则播待机。 */
    fun poseAt(elapsedMs: Long, cue: SelectCue, cueElapsedMs: Long): PupuPose {
        if (cue != SelectCue.NONE && cueElapsedMs in 0L until durationMs(cue)) {
            return cuePose(cue, cueElapsedMs)
        }
        return idlePose(elapsedMs)
    }

    private fun easeOutCubic(p: Float): Float {
        val q = 1f - p.coerceIn(0f, 1f)
        return 1f - q * q * q
    }

    private fun easeOutBack(p: Float): Float {
        val x = p.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val q = x - 1f
        return 1f + c3 * q * q * q + c1 * q * q
    }
}