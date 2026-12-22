package com.poopjournal.ui

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.Copy
import com.poopjournal.domain.FrameMonitorSpec
import com.poopjournal.domain.Motion
import com.poopjournal.domain.MotionOverride
import com.poopjournal.domain.MotionTier

/**
 * 可访问性文案与语义（附录 B.9）：
 * 气泡「字段名，选项名，选中态/未选中态」；拦截时播报缺项；快捷条播报当前姿势与场景。
 */
object A11y {

    /** 触控热区下限。 */
    val MIN_TOUCH: Int = 48

    fun bubbleAnnouncement(fieldName: String, option: String, selected: Boolean): String =
        "$fieldName，$option，${if (selected) Copy.A11Y_SELECTED else Copy.A11Y_NOT_SELECTED}"

    /** 拦截时主动播报缺项（内容与保存键缺项一致）。 */
    fun blockingAnnouncement(missingLabels: List<String>): String = Copy.missing(missingLabels)

    /** 快捷条播报当前姿势与场景。 */
    fun quickBarAnnouncement(quickBarText: String): String = "当前 $quickBarText"

    /** 保存键进度文案（与界面一致）。 */
    fun saveAnnouncement(progressText: String): String = progressText
}

/** 气泡语义：字段名 + 选项名 + 选中态（不只靠颜色区分）。 */
fun Modifier.bubbleSemantics(fieldName: String, option: String, selected: Boolean): Modifier =
    this
        .sizeIn(minWidth = A11y.MIN_TOUCH.dp, minHeight = A11y.MIN_TOUCH.dp)
        .semantics(mergeDescendants = true) {
            contentDescription = A11y.bubbleAnnouncement(fieldName, option, selected)
            this.selected = selected
            role = Role.RadioButton
        }

/** 48dp 热区（模式切换 / 图标按钮等）。 */
fun Modifier.touchTarget(): Modifier = sizeIn(minWidth = A11y.MIN_TOUCH.dp, minHeight = A11y.MIN_TOUCH.dp)

/**
 * 帧率降级监测：环形缓冲记录帧耗时，连续 2 秒低于 30fps → 降级（只提示一次）。
 */
class MotionFrameMonitor(
    private val thresholdFps: Float = FrameMonitorSpec.THRESHOLD_FPS,
    private val windowMs: Long = FrameMonitorSpec.WINDOW_MS,
) {
    private val stamps = ArrayDeque<Long>()
    private val durations = ArrayDeque<Long>()
    var degraded: Boolean = false
        private set

    /** 喂一帧耗时（纳秒）；返回本次是否刚触发降级。 */
    fun onFrame(frameNanos: Long, nowNanos: Long): Boolean {
        stamps.addLast(nowNanos)
        durations.addLast(frameNanos)
        while (stamps.isNotEmpty() && nowNanos - stamps.first() > windowMs * 1_000_000L) {
            stamps.removeFirst()
            durations.removeFirst()
        }
        val span = windowMs * 1_000_000L
        if (stamps.isEmpty() || nowNanos - stamps.first() < span / 2) return false
        val avgFps = durations.map { it.toDouble() }.average().let { avgNanos ->
            if (avgNanos <= 0.0) 60.0 else 1_000_000_000.0 / avgNanos
        }
        if (avgFps < thresholdFps && nowNanos - stamps.first() >= span * 0.9) {
            val first = !degraded
            degraded = true
            return first
        }
        return false
    }

    fun reset() {
        stamps.clear()
        durations.clear()
        degraded = false
    }
}

/** 档位来源：系统「移除动态效果」+ 设置覆盖 + 帧率降级（只提示一次）。 */
object MotionTiers {
    fun resolve(
        override: MotionOverride,
        animatorScaleZero: Boolean,
        fpsDegraded: Boolean,
    ): MotionTier = Motion.tierFor(override, animatorScaleZero, fpsDegraded)
}
