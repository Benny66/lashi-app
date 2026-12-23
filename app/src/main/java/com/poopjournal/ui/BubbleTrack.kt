package com.poopjournal.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopjournal.domain.Motion
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.RecorderOption
import com.poopjournal.domain.ShakeStyle
import com.poopjournal.ui.design.ChipState
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.StickerChip
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 椭圆轨道参数（附录 B.3 硬尺寸：长半轴 128dp / 短半轴 96dp、±12dp 错落、热区 ≥48dp）。 */
object TrackGeometry {
    const val SEMI_MAJOR_DP = 128f
    const val SEMI_MINOR_DP = 96f
    const val JITTER_DP = 12f
    const val STAGE_HEIGHT_DP = 280f
    const val SUBJECT_DIAMETER_DP = 132f

    /** 快捷条高（B.3）。 */
    const val QUICK_BAR_HEIGHT_DP = 32f

    /** 保存键高（B.3）。 */
    const val SAVE_BUTTON_HEIGHT_DP = 52f

    /** 组指示视觉高与间距（B.3）。 */
    const val GROUP_INDICATOR_HEIGHT_DP = 28f
    const val GROUP_INDICATOR_GAP_DP = 8f

    /** 第 [index] 个气泡在轨道上的相对位置（dp，原点为舞台中心）。 */
    fun position(index: Int, count: Int): Pair<Float, Float> {
        if (count <= 0) return 0f to 0f
        val angle = Math.toRadians(-90.0 + 360.0 * index / count)
        val jitter = if (index % 2 == 0) JITTER_DP else -JITTER_DP
        val x = (cos(angle) * SEMI_MAJOR_DP).toFloat()
        val y = (sin(angle) * SEMI_MINOR_DP).toFloat() + jitter
        return x to y
    }
}

/**
 * 环绕悬浮气泡区：每次只展示当前焦点组的选项（design.md D6）。
 *
 * 气泡本身是 `StickerChip`（未选 = `bubbleRestFill` + 1.5dp `outlineStrong` + `e1`；
 * 选中 = `bubbleSelectedFill` + 2dp `primary` + `label` Medium + `selectScale`）；
 * 轨道几何（128/96/±12/280/132）、热区 48dp、语义、错落、上下漂浮全部保留；
 * 拦截时轻摆 3 次 ±3dp（降级档改描边闪烁 1 次，取 `Motion.params(tier)`）；
 * 字体放大到 200% 时文字换 2 行且轨道可纵向滚动。
 */
@Composable
fun BubbleTrack(
    options: List<RecorderOption>,
    fieldName: String,
    shakeTrigger: Int,
    tier: MotionTier,
    onPick: (RecorderOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val params = remember(tier) { Motion.params(tier) }
    val haptic = LocalHapticFeedback.current
    val shake = remember { Animatable(0f) }
    var flashBlocked by remember { mutableStateOf(false) }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger <= 0) return@LaunchedEffect
        if (params.blockShakeStyle == ShakeStyle.STROKE_FLASH_ONCE) {
            flashBlocked = true
            delay(params.blockShakeMs.coerceAtLeast(120).toLong())
            flashBlocked = false
        } else {
            shake.snapTo(0f)
            repeat(params.blockShakeCount.coerceAtLeast(1)) {
                shake.animateTo(params.blockShakeAmplitudeDp, tween(40))
                shake.animateTo(-params.blockShakeAmplitudeDp, tween(40))
            }
            shake.animateTo(0f, tween(40))
        }
    }

    val floatTransition = rememberInfiniteTransition(label = "bubbleFloat")
    val floatPhase by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = params.bubbleFloatPeriodMsMin.coerceAtLeast(1),
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "floatPhase",
    )
    val floatOffsetDp = if (params.bubbleFloatEnabled) {
        (floatPhase * 2f - 1f) * params.bubbleFloatAmplitudeDp
    } else {
        0f
    }

    // 气泡文字比通用 label 大一号并加粗，远看也能一眼读清
    val bubbleTextStyle = PoopType.label.style.copy(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    )

    // 字体放大到 200% 时：气泡文字换 2 行 + 轨道纵向可滚
    val fontScale = LocalDensity.current.fontScale
    val bigFont = fontScale > 1.5f
    val maxLines = if (bigFont) 2 else 1
    val contentHeight = if (bigFont) TrackGeometry.STAGE_HEIGHT_DP * 1.35f else TrackGeometry.STAGE_HEIGHT_DP

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(TrackGeometry.STAGE_HEIGHT_DP.dp)
            .then(if (bigFont) Modifier.verticalScroll(rememberScrollState()) else Modifier),
    ) {
        val stageWidth = maxWidth.value
        val centerX = stageWidth / 2f
        val centerY = TrackGeometry.STAGE_HEIGHT_DP / 2f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(contentHeight.dp),
        ) {
            options.forEachIndexed { index, option ->
                val (dx, dy) = TrackGeometry.position(index, options.size)
                val targetX = centerX + dx
                val targetY = centerY + dy + floatOffsetDp + shake.value
                Box(
                    modifier = Modifier.placeCentered(
                        cx = targetX,
                        cy = targetY,
                        stageWidth = stageWidth.dp,
                        stageHeight = contentHeight.dp,
                    ),
                ) {
                    StickerChip(
                        text = option.label,
                        state = when {
                            flashBlocked -> ChipState.Blocked
                            option.selected -> ChipState.Selected
                            else -> ChipState.Rest
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPick(option)
                        },
                        fieldName = fieldName,
                        tier = tier,
                        maxLines = maxLines,
                        textStyle = bubbleTextStyle,
                        horizontalPadding = 12.dp,
                    )
                }
            }
        }
    }
}

/**
 * 把子项的中心点摆到 ([cx], [cy])（dp，原点为舞台左上），并夹在舞台内：
 * 气泡变宽后不会再顶到屏幕边缘或被裁掉，同时点击热区仍只在气泡自身范围内。
 */
private fun Modifier.placeCentered(cx: Float, cy: Float, stageWidth: Dp, stageHeight: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val stageW = stageWidth.roundToPx()
        val stageH = stageHeight.roundToPx()
        val w = stageW.coerceAtLeast(placeable.width)
        val h = stageH.coerceAtLeast(placeable.height)
        layout(w, h) {
            val x = (cx.dp.roundToPx() - placeable.width / 2f)
                .coerceIn(0f, (w - placeable.width).toFloat().coerceAtLeast(0f))
            val y = (cy.dp.roundToPx() - placeable.height / 2f)
                .coerceIn(0f, (h - placeable.height).toFloat().coerceAtLeast(0f))
            placeable.place(x.roundToInt(), y.roundToInt())
        }
    }
