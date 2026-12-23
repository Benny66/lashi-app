package com.poopjournal.ui.design

import com.poopjournal.domain.Expression
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * 记录器「噗噗」眨眼节拍与眼位几何（纯 Kotlin，无 Android 依赖，便于 JVM 单测）。
 *
 * 节拍：每 [PERIOD_MS] 一个周期，周期开头单次闭合 [DURATION_MS]（sin 包络 0→1→0）；
 * 每第 [DOUBLE_EVERY] 个周期追加一次短连眨（[DOUBLE_GAP_MS] 后再闭一次）。
 * 几何：9 张表情脸贴图共用同一套眼位，按表情给出双眼外接椭圆（768 画布内、脸贴图坐标），
 * 再由 [PupuAnchors] 的 FACE 槽换算到主体画布偏移；`LAUGH` / `EYES_SHUT` 本就闭眼，返回空。
 */
data class PupuEye(val x: Float, val y: Float, val rx: Float, val ry: Float)

object PupuBlink {

    /** 一个完整眨眼周期。 */
    const val PERIOD_MS: Long = 3600L

    /** 单次闭合时长。 */
    const val DURATION_MS: Long = 160L

    /** 连眨：第二次闭眼相对第一次的起始偏移。 */
    const val DOUBLE_GAP_MS: Long = 300L

    /** 每 N 个周期出现一次连眨（第 N 个周期，索引 N-1）。 */
    const val DOUBLE_EVERY: Int = 3

    /** 超过该闭合度即绘制闭眼遮罩。 */
    const val CLOSED_THRESHOLD: Float = 0.5f

    private const val FACE_CENTER = 384f
    private const val PAD = 4f

    /** 脸贴图坐标（768 画布）下的双眼外接椭圆：表情 → (左眼, 右眼)。 */
    private val EYES: Map<Expression, List<PupuEye>> = mapOf(
        Expression.SMILE to listOf(PupuEye(274.5f, 410.5f, 51.5f + PAD, 53.5f + PAD), PupuEye(494.5f, 406.5f, 57.5f + PAD, 56.5f + PAD)),
        Expression.GRIN to listOf(PupuEye(276f, 412f, 54f + PAD, 55f + PAD), PupuEye(494f, 407f, 58f + PAD, 60f + PAD)),
        Expression.CALM to listOf(PupuEye(280f, 399f, 52f + PAD, 54f + PAD), PupuEye(494f, 394f, 57f + PAD, 59f + PAD)),
        Expression.FROWN to listOf(PupuEye(279.5f, 408.5f, 57.5f + PAD, 49.5f + PAD), PupuEye(486.5f, 408.5f, 56.5f + PAD, 49.5f + PAD)),
        Expression.SOFT_SMILE to listOf(PupuEye(277.5f, 415f, 59.5f + PAD, 37f + PAD), PupuEye(486.5f, 414f, 59.5f + PAD, 36f + PAD)),
        Expression.TENSE to listOf(PupuEye(279.5f, 413.5f, 57.5f + PAD, 39.5f + PAD), PupuEye(489.5f, 412.5f, 58.5f + PAD, 40.5f + PAD)),
        Expression.UNEASY to listOf(PupuEye(284.5f, 397.5f, 56.5f + PAD, 57.5f + PAD), PupuEye(489.5f, 392f, 61.5f + PAD, 61f + PAD)),
    )

    /** 当前时刻（毫秒，从进入记录页起算）的闭眼程度：0 = 完全睁开，1 = 完全闭合。 */
    fun blinkAmount(elapsedMs: Long): Float {
        if (elapsedMs < 0) return 0f
        val cycle = elapsedMs / PERIOD_MS
        val t = elapsedMs % PERIOD_MS
        var v = pulse(t)
        if (cycle % DOUBLE_EVERY == (DOUBLE_EVERY - 1).toLong()) {
            v = max(v, pulse(t - DOUBLE_GAP_MS))
        }
        return v
    }

    /** 是否处于闭眼帧。 */
    fun isClosed(amount: Float): Boolean = amount >= CLOSED_THRESHOLD

    /**
     * 该表情在主体画布（768 单位，相对主体中心）上的双眼椭圆；本就闭眼的表情返回空。
     */
    fun eyesFor(expression: Expression, anchor: FaceAnchor): List<PupuEye> {
        if (expression == Expression.LAUGH || expression == Expression.EYES_SHUT) return emptyList()
        val raw = EYES[expression] ?: return emptyList()
        return raw.map { e ->
            PupuEye(
                x = anchor.dx + (e.x - FACE_CENTER) * anchor.scale,
                y = anchor.dy + (e.y - FACE_CENTER) * anchor.scale,
                rx = e.rx * anchor.scale,
                ry = e.ry * anchor.scale,
            )
        }
    }

    /** 单次闭合包络：仅在 [0, DURATION_MS) 内为正，峰值在正中。 */
    private fun pulse(t: Long): Float {
        if (t < 0L || t >= DURATION_MS) return 0f
        return sin(PI * t / DURATION_MS).toFloat().coerceIn(0f, 1f)
    }
}