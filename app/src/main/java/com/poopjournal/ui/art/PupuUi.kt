package com.poopjournal.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PupuArtMap
import com.poopjournal.ui.design.PupuUiIcon
import com.poopjournal.ui.design.PupuUiPose
import kotlin.math.roundToInt

/**
 * 噗噗 UI 场景贴图（10 张 `pupu_ui_*`）的展示层（pupu-ui-presence）。
 *
 * 与 [PupuSprites] 一样，位图 API（`imageResource(` / `Image(`）只允许出现在 `ui/art/`。
 * 这里只做轻量展示：按钮前导图、卡片角标、分区圆徽、空态/错误态动作插画、同意页品牌插画。
 * 所有贴图保持原色（不随深浅主题反色），装饰性使用一律 `contentDescription = null`。
 */
object PupuUi {

    /** 10 张 UI 场景贴图中任意一张（等比 Fit，居中）。 */
    @Composable
    fun Pose(
        pose: PupuUiPose,
        size: Dp,
        modifier: Modifier = Modifier,
        contentDescription: String? = null,
    ) {
        val bitmap = ImageBitmap.imageResource(pupuDrawableOf(PupuArtMap.uiKey(pose)))
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier.size(size).then(if (contentDescription == null) Modifier.clearAndSetSemantics {} else Modifier),
            contentScale = ContentScale.Fit,
        )
    }

    /** 概览卡 / 错误态用的探头（`pupu_ui_peek`）。 */
    @Composable
    fun Peek(size: Dp = 44.dp, modifier: Modifier = Modifier) = Pose(PupuUiPose.PEEK, size, modifier)

    /** 圆徽（`pupu_ui_badge`）：保留备用；标题/示例卡/日历已改用按语义设计的 [Icon]。 */
    @Composable
    fun Badge(size: Dp = 20.dp, modifier: Modifier = Modifier) = Pose(PupuUiPose.BADGE, size, modifier)

    /** 按标题语义设计的 11 张 IP 小图标（`pupu_icon_*`）：纯装饰、不反色、22dp 可辨。 */
    @Composable
    fun Icon(icon: PupuUiIcon, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        val bitmap = ImageBitmap.imageResource(pupuDrawableOf(PupuArtMap.iconKey(icon)))
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier.size(size).clearAndSetSemantics {},
            contentScale = ContentScale.Fit,
        )
    }

    /** 主按钮前导小铅笔（`pupu_ui_pencil`）。 */
    @Composable
    fun Pencil(size: Dp = 22.dp, modifier: Modifier = Modifier) = Pose(PupuUiPose.PENCIL, size, modifier)

    /** 关于页 / 我的头部卡用的主视觉（`pupu_ui_hero`）。 */
    @Composable
    fun Hero(size: Dp = 120.dp, modifier: Modifier = Modifier) = Pose(PupuUiPose.HERO, size, modifier)

    /**
     * 同意页品牌插画：保留旧 `Illustrations.Consent` 的同心两环 + 右下小盾 + 彩点/星星装饰，
     * 主角换成 `pupu_ui_hero` 贴图（不再用 Canvas 手绘 `drawPoopFriend`）。
     */
    @Composable
    fun BrandArt(size: Dp = 200.dp, modifier: Modifier = Modifier) {
        val colors = LocalPoopColors.current
        val hero = ImageBitmap.imageResource(pupuDrawableOf(PupuUiPose.HERO.key))
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val side = this.size.minDimension
            val center = Offset(side * 0.48f, side * 0.54f)
            drawCircle(
                color = colors.decorRing,
                radius = side * 0.50f,
                center = center,
                style = Stroke(width = side * 0.02f),
            )
            drawCircle(
                color = colors.decorRing.copy(alpha = 0.65f),
                radius = side * 0.375f,
                center = center,
                style = Stroke(width = side * 0.018f),
            )
            // 主角：768 画布贴图按 0.78 边长居中绘制
            val heroSide = (side * 0.78f).roundToInt().coerceAtLeast(1)
            val heroLeft = (center.x - heroSide / 2f).roundToInt()
            val heroTop = (center.y - heroSide / 2f).roundToInt()
            drawImage(
                image = hero,
                dstOffset = IntOffset(heroLeft, heroTop),
                dstSize = IntSize(heroSide, heroSide),
                filterQuality = FilterQuality.High,
            )
            // 右下小盾（primaryContainer 底 + SHIELD 轮廓）
            val shieldCenter = Offset(side * 0.80f, side * 0.78f)
            val shieldRadius = side * 0.115f
            drawCircle(color = colors.primaryContainer, radius = shieldRadius, center = shieldCenter)
            val shield = Path().apply {
                val w = shieldRadius * 0.52f
                val h = shieldRadius * 0.60f
                moveTo(shieldCenter.x, shieldCenter.y - h)
                lineTo(shieldCenter.x + w, shieldCenter.y - h * 0.62f)
                lineTo(shieldCenter.x + w, shieldCenter.y + h * 0.18f)
                cubicTo(
                    shieldCenter.x + w,
                    shieldCenter.y + h * 0.72f,
                    shieldCenter.x + w * 0.4f,
                    shieldCenter.y + h * 1.05f,
                    shieldCenter.x,
                    shieldCenter.y + h * 1.24f,
                )
                cubicTo(
                    shieldCenter.x - w * 0.4f,
                    shieldCenter.y + h * 1.05f,
                    shieldCenter.x - w,
                    shieldCenter.y + h * 0.72f,
                    shieldCenter.x - w,
                    shieldCenter.y + h * 0.18f,
                )
                lineTo(shieldCenter.x - w, shieldCenter.y - h * 0.62f)
                close()
            }
            drawPath(
                path = shield,
                color = colors.primaryText,
                style = Stroke(width = side * 0.014f, join = StrokeJoin.Round, cap = StrokeCap.Round),
            )
            drawDot(Offset(side * 0.12f, side * 0.30f), side * 0.024f, colors.decorDot)
            drawDot(Offset(side * 0.90f, side * 0.22f), side * 0.028f, colors.decorDot)
            drawDot(Offset(side * 0.14f, side * 0.72f), side * 0.020f, colors.decorDot)
            drawDot(Offset(side * 0.88f, side * 0.46f), side * 0.016f, colors.decorDot)
            drawStar(Offset(side * 0.16f, side * 0.50f), side * 0.075f, colors.decorDot)
        }
    }
}

private fun DrawScope.drawDot(center: Offset, radius: Float, color: Color) {
    drawCircle(color = color, radius = radius, center = center)
}

private fun DrawScope.drawStar(center: Offset, outer: Float, color: Color) {
    val inner = outer * 0.45f
    val path = Path()
    repeat(10) { index ->
        val angle = Math.toRadians((-90 + index * 36).toDouble())
        val radius = if (index % 2 == 0) outer else inner
        val x = center.x + (Math.cos(angle) * radius).toFloat()
        val y = center.y + (Math.sin(angle) * radius).toFloat()
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}