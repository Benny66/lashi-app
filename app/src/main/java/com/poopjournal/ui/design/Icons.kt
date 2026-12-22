package com.poopjournal.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 自绘图标注册表（design.md D5）。
 *
 * 全部为代码矢量：24×24 视口、2dp 圆头描边、零位图、零图标库。
 * `when (icon)` 必须穷尽枚举（不写 `else`）——新增枚举成员会直接编译失败，这就是注册表完整性检查。
 */
enum class AppIcon(val purpose: String) {
    TIMELINE("底栏 Tab1 / 时间线标题"),
    CHART("底栏 Tab2 / 统计"),
    USER("底栏 Tab3 / 我的"),
    RECORD("「记一笔」按钮前缀"),
    CALENDAR("时间线顶栏入口 / 日历页"),
    TRASH("我的 → 回收站"),
    SETTINGS("我的 → 设置"),
    SHARE("记录卡「分享」"),
    BACK("二级页返回"),
    CLOSE("记录器退出 / 弹层关闭"),
    CHECK("勾选 / 已完成步进 / 图例"),
    PLUS("空态 / 新增"),
    CHEVRON("列表行尾部箭头（默认朝右，可旋转复用）"),
    CLOCK("记录器时间胶囊 / 距上次"),
    NOTE("补备注 / 备注字段"),
    MOOD("补感受 / 感受字段"),
    INFO("关于 / 提示"),
    SHIELD("隐私政策 / 卖点「仅本机」"),
    EXPORT("导出 JSON/CSV / 卖点「可导出」"),
    DOC("政策页 / 数据说明"),
    DEVICE("卖点「仅本机」"),
    OFFLINE("卖点「不联网」"),
    STAR("轻松道具 / 装饰 / 示例徽标"),
    DOT3("更多 / 装饰"),
}

/** 视口边长（图标坐标基准）与描边宽度（视口单位，渲染时 = 2dp）。 */
private const val VIEWPORT = 24f
private const val STROKE_UNITS = 2f

/**
 * 绘制一个图标。
 *
 * @param size 图标边长（默认 24dp）
 * @param tint 描边与填充色（默认当前主题的 `ink`）
 * @param contentDescription 为 null 时按装饰语义处理（`clearAndSetSemantics`），不暴露给读屏
 */
@Composable
fun AppIconView(
    icon: AppIcon,
    size: Dp = 24.dp,
    tint: Color = LocalPoopColors.current.ink,
    contentDescription: String? = null,
) {
    val semanticsModifier = if (contentDescription == null) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics { this.contentDescription = contentDescription }
    }
    Canvas(modifier = semanticsModifier.size(size)) {
        val unit = this.size.minDimension / VIEWPORT
        scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero) {
            drawIcon(icon, tint)
        }
    }
}

private fun DrawScope.iconStroke(): Stroke =
    Stroke(width = STROKE_UNITS, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.iconLine(x1: Float, y1: Float, x2: Float, y2: Float, tint: Color) {
    drawLine(
        color = tint,
        start = Offset(x1, y1),
        end = Offset(x2, y2),
        strokeWidth = STROKE_UNITS,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.iconDot(x: Float, y: Float, radius: Float, tint: Color) {
    drawCircle(color = tint, radius = radius, center = Offset(x, y))
}

private fun iconPath(build: Path.() -> Unit): Path = Path().apply(build)

private fun DrawScope.drawIcon(icon: AppIcon, tint: Color) {
    val stroke = iconStroke()
    when (icon) {
        AppIcon.TIMELINE -> {
            iconDot(4.4f, 7f, 1.3f, tint)
            iconDot(4.4f, 12f, 1.3f, tint)
            iconDot(4.4f, 17f, 1.3f, tint)
            iconLine(9.2f, 7f, 20f, 7f, tint)
            iconLine(9.2f, 12f, 20f, 12f, tint)
            iconLine(9.2f, 17f, 20f, 17f, tint)
        }

        AppIcon.CHART -> {
            iconLine(6.4f, 20f, 6.4f, 12f, tint)
            iconLine(12f, 20f, 12f, 6f, tint)
            iconLine(17.6f, 20f, 17.6f, 2.6f, tint)
            iconLine(3.6f, 20.8f, 20.4f, 20.8f, tint)
        }

        AppIcon.USER -> {
            drawCircle(color = tint, radius = 3.6f, center = Offset(12f, 8.4f), style = stroke)
            drawArc(
                color = tint,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(4f, 12.6f),
                size = Size(16f, 16f),
                style = stroke,
            )
        }

        AppIcon.RECORD -> {
            val blob = iconPath {
                moveTo(6.2f, 15.8f)
                cubicTo(3.2f, 15.8f, 3.0f, 11.4f, 6.4f, 10.8f)
                cubicTo(6.0f, 7.4f, 11.0f, 5.8f, 12.8f, 8.2f)
                cubicTo(15.6f, 7.6f, 16.6f, 10.6f, 14.6f, 12.4f)
                cubicTo(16.0f, 13.4f, 15.4f, 15.8f, 13.2f, 15.8f)
                close()
            }
            drawPath(path = blob, color = tint, style = stroke)
            iconLine(18.8f, 16.4f, 18.8f, 21.2f, tint)
            iconLine(16.4f, 18.8f, 21.2f, 18.8f, tint)
        }

        AppIcon.CALENDAR -> {
            drawRoundRect(
                color = tint,
                topLeft = Offset(4f, 5.6f),
                size = Size(16f, 14.4f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.4f, 3.4f),
                style = stroke,
            )
            iconLine(8.6f, 3.4f, 8.6f, 7.4f, tint)
            iconLine(15.4f, 3.4f, 15.4f, 7.4f, tint)
            iconLine(4.8f, 10.6f, 19.2f, 10.6f, tint)
        }

        AppIcon.TRASH -> {
            iconLine(4.6f, 7f, 19.4f, 7f, tint)
            iconLine(9.8f, 4.4f, 14.2f, 4.4f, tint)
            val body = iconPath {
                moveTo(6.6f, 7f)
                lineTo(8f, 20f)
                lineTo(16f, 20f)
                lineTo(17.4f, 7f)
            }
            drawPath(path = body, color = tint, style = stroke)
            iconLine(10.4f, 10.6f, 10.9f, 17f, tint)
            iconLine(13.6f, 10.6f, 13.1f, 17f, tint)
        }

        AppIcon.SETTINGS -> {
            drawCircle(color = tint, radius = 5.2f, center = Offset(12f, 12f), style = stroke)
            repeat(8) { index ->
                val angle = Math.toRadians((index * 45).toDouble())
                val cos = Math.cos(angle).toFloat()
                val sin = Math.sin(angle).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(12f + cos * 5.2f, 12f + sin * 5.2f),
                    end = Offset(12f + cos * 7.6f, 12f + sin * 7.6f),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(color = tint, radius = 2.0f, center = Offset(12f, 12f), style = stroke)
        }

        AppIcon.SHARE -> {
            iconDot(17.4f, 5.6f, 2.2f, tint)
            iconDot(6.4f, 12f, 2.2f, tint)
            iconDot(17.4f, 18.4f, 2.2f, tint)
            iconLine(8.2f, 10.9f, 15.6f, 6.7f, tint)
            iconLine(8.2f, 13.1f, 15.6f, 17.3f, tint)
        }

        AppIcon.BACK -> {
            iconLine(20f, 12f, 4.6f, 12f, tint)
            iconLine(4.6f, 12f, 9.8f, 6.8f, tint)
            iconLine(4.6f, 12f, 9.8f, 17.2f, tint)
        }

        AppIcon.CLOSE -> {
            iconLine(5f, 5f, 19f, 19f, tint)
            iconLine(19f, 5f, 5f, 19f, tint)
        }

        AppIcon.CHECK -> {
            val check = iconPath {
                moveTo(5f, 12.4f)
                lineTo(9.8f, 17.2f)
                lineTo(19f, 7f)
            }
            drawPath(path = check, color = tint, style = stroke)
        }

        AppIcon.PLUS -> {
            iconLine(6f, 12f, 18f, 12f, tint)
            iconLine(12f, 6f, 12f, 18f, tint)
        }

        AppIcon.CHEVRON -> {
            val chevron = iconPath {
                moveTo(9.2f, 5.2f)
                lineTo(15.2f, 12f)
                lineTo(9.2f, 18.8f)
            }
            drawPath(path = chevron, color = tint, style = stroke)
        }

        AppIcon.CLOCK -> {
            drawCircle(color = tint, radius = 8.2f, center = Offset(12f, 12f), style = stroke)
            iconLine(12f, 12f, 12f, 6.2f, tint)
            iconLine(12f, 12f, 16f, 12f, tint)
        }

        AppIcon.NOTE -> {
            drawRoundRect(
                color = tint,
                topLeft = Offset(5f, 4f),
                size = Size(14f, 16f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.2f, 3.2f),
                style = stroke,
            )
            iconLine(8.4f, 10f, 15.6f, 10f, tint)
            iconLine(8.4f, 14.4f, 15.6f, 14.4f, tint)
        }

        AppIcon.MOOD -> {
            drawCircle(color = tint, radius = 8.2f, center = Offset(12f, 12f), style = stroke)
            iconDot(9.3f, 10.2f, 1.0f, tint)
            iconDot(14.7f, 10.2f, 1.0f, tint)
            drawArc(
                color = tint,
                startAngle = 25f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(7.6f, 7.4f),
                size = Size(8.8f, 8.8f),
                style = stroke,
            )
        }

        AppIcon.INFO -> {
            drawCircle(color = tint, radius = 8.2f, center = Offset(12f, 12f), style = stroke)
            iconDot(12f, 8.2f, 1.05f, tint)
            iconLine(12f, 11.2f, 12f, 16.4f, tint)
        }

        AppIcon.SHIELD -> {
            val shield = iconPath {
                moveTo(12f, 3.4f)
                lineTo(19.2f, 5.8f)
                lineTo(19.2f, 11.4f)
                cubicTo(19.2f, 15.8f, 16.2f, 19.2f, 12f, 20.8f)
                cubicTo(7.8f, 19.2f, 4.8f, 15.8f, 4.8f, 11.4f)
                lineTo(4.8f, 5.8f)
                close()
            }
            drawPath(path = shield, color = tint, style = stroke)
            val check = iconPath {
                moveTo(8.8f, 11.6f)
                lineTo(11.2f, 14f)
                lineTo(15.4f, 9.4f)
            }
            drawPath(path = check, color = tint, style = stroke)
        }

        AppIcon.EXPORT -> {
            iconLine(12f, 15.2f, 12f, 4.2f, tint)
            iconLine(8f, 8.2f, 12f, 4.2f, tint)
            iconLine(16f, 8.2f, 12f, 4.2f, tint)
            val tray = iconPath {
                moveTo(4.6f, 12.6f)
                lineTo(4.6f, 17.6f)
                cubicTo(4.6f, 19.4f, 5.8f, 20.6f, 7.6f, 20.6f)
                lineTo(16.4f, 20.6f)
                cubicTo(18.2f, 20.6f, 19.4f, 19.4f, 19.4f, 17.6f)
                lineTo(19.4f, 12.6f)
            }
            drawPath(path = tray, color = tint, style = stroke)
        }

        AppIcon.DOC -> {
            val paper = iconPath {
                moveTo(6.2f, 3.8f)
                lineTo(13.8f, 3.8f)
                lineTo(18.2f, 8.4f)
                lineTo(18.2f, 20.2f)
                lineTo(6.2f, 20.2f)
                close()
            }
            drawPath(path = paper, color = tint, style = stroke)
            val fold = iconPath {
                moveTo(13.6f, 3.9f)
                lineTo(13.6f, 8.6f)
                lineTo(18.1f, 8.6f)
            }
            drawPath(path = fold, color = tint, style = stroke)
            iconLine(9f, 12.2f, 15.4f, 12.2f, tint)
            iconLine(9f, 15.4f, 15.4f, 15.4f, tint)
            iconLine(9f, 18.2f, 13.2f, 18.2f, tint)
        }

        AppIcon.DEVICE -> {
            drawRoundRect(
                color = tint,
                topLeft = Offset(7f, 3.2f),
                size = Size(10f, 17.6f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.8f, 2.8f),
                style = stroke,
            )
            iconLine(10.6f, 17.8f, 13.4f, 17.8f, tint)
        }

        AppIcon.OFFLINE -> {
            val cloud = iconPath {
                moveTo(7.6f, 17f)
                cubicTo(4.8f, 17f, 3.2f, 15f, 3.4f, 12.8f)
                cubicTo(3.6f, 10.6f, 5.4f, 9.2f, 7.4f, 9.4f)
                cubicTo(8.2f, 6.8f, 10.4f, 5.2f, 13f, 5.4f)
                cubicTo(15.8f, 5.6f, 18f, 7.8f, 18.2f, 10.4f)
                cubicTo(20f, 10.8f, 21f, 12.2f, 20.8f, 13.8f)
                cubicTo(20.6f, 15.8f, 19f, 17f, 17f, 17f)
                close()
            }
            drawPath(path = cloud, color = tint, style = stroke)
            iconLine(4.2f, 4.4f, 19.8f, 19.8f, tint)
        }

        AppIcon.STAR -> {
            val star = iconPath {
                val outer = 8.4f
                val inner = outer * 0.45f
                repeat(10) { index ->
                    val angle = Math.toRadians((-90 + index * 36).toDouble())
                    val radius = if (index % 2 == 0) outer else inner
                    val x = 12f + (Math.cos(angle) * radius).toFloat()
                    val y = 12.6f + (Math.sin(angle) * radius).toFloat()
                    if (index == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(path = star, color = tint, style = stroke)
        }

        AppIcon.DOT3 -> {
            iconDot(5.8f, 12f, 1.5f, tint)
            iconDot(12f, 12f, 1.5f, tint)
            iconDot(18.2f, 12f, 1.5f, tint)
        }
    }
}

/**
 * 自绘插画（design.md D5）：`empty` / `error` / `consent` 三幅，全部 Canvas + 调色板，无位图。
 */
object Illustrations {

    /** 空态插画：160×160dp，居中便便主角 + 右上装饰环 + 三个彩点 + 左下 STAR。 */
    @Composable
    fun Empty(size: Dp = ComponentMetrics.ART_EMPTY_DP.dp, modifier: Modifier = Modifier) {
        val colors = LocalPoopColors.current
        Canvas(modifier = modifier.size(size)) {
            val side = this.size.minDimension
            val center = Offset(side * 0.48f, side * 0.56f)
            val ring = side * 0.30f
            drawCircle(
                color = colors.decorRing.copy(alpha = 0.9f),
                radius = ring,
                center = Offset(side * 0.74f, side * 0.24f),
            )
            drawPoopFriend(center, side * 0.30f, colors)
            drawDot(Offset(side * 0.16f, side * 0.30f), side * 0.032f, colors.decorDot)
            drawDot(Offset(side * 0.86f, side * 0.62f), side * 0.024f, colors.decorDot)
            drawDot(Offset(side * 0.30f, side * 0.86f), side * 0.018f, colors.decorDot)
            drawStar(Offset(side * 0.18f, side * 0.74f), side * 0.10f, colors.decorDot)
        }
    }

    /** 错误态插画：160×160dp，打开的圆角盒子 + 上方「?」+ 两侧彩点 + 裂纹折线。 */
    @Composable
    fun Error(size: Dp = ComponentMetrics.ART_ERROR_DP.dp, modifier: Modifier = Modifier) {
        val colors = LocalPoopColors.current
        val measurer = rememberTextMeasurer()
        Canvas(modifier = modifier.size(size)) {
            val side = this.size.minDimension
            val boxWidth = side * 0.46f
            val boxHeight = side * 0.24f
            val boxLeft = side * 0.27f
            val boxTop = side * 0.54f
            drawRoundRect(
                color = colors.surfaceAlt,
                topLeft = Offset(boxLeft, boxTop),
                size = Size(boxWidth, boxHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.06f, side * 0.06f),
            )
            drawRoundRect(
                color = colors.outlineStrong,
                topLeft = Offset(boxLeft, boxTop),
                size = Size(boxWidth, boxHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.06f, side * 0.06f),
                style = Stroke(width = side * 0.014f),
            )
            // 打开的盒盖
            val lid = iconPath {
                moveTo(boxLeft, boxTop)
                lineTo(boxLeft + boxWidth * 0.18f, boxTop - boxHeight * 0.72f)
                lineTo(boxLeft + boxWidth * 0.84f, boxTop - boxHeight * 0.72f)
                lineTo(boxLeft + boxWidth, boxTop)
            }
            drawPath(path = lid, color = colors.outlineStrong, style = Stroke(width = side * 0.014f))
            // 盒子上方的「?」
            val glyph = measurer.measure(
                text = "?",
                style = TextStyle(fontSize = (side * 0.22f).toSp(), color = colors.ink),
            )
            drawText(
                textLayoutResult = glyph,
                topLeft = Offset(
                    side * 0.50f - glyph.size.width / 2f,
                    side * 0.16f - glyph.size.height / 2f,
                ),
            )
            // 裂纹折线（琥珀中性色，不用红）
            val crack = iconPath {
                moveTo(side * 0.56f, side * 0.62f)
                lineTo(side * 0.63f, side * 0.68f)
                lineTo(side * 0.58f, side * 0.72f)
                lineTo(side * 0.66f, side * 0.76f)
            }
            drawPath(path = crack, color = colors.amberNotice, style = Stroke(width = side * 0.016f))
            drawDot(Offset(side * 0.14f, side * 0.44f), side * 0.028f, colors.decorDot)
            drawDot(Offset(side * 0.87f, side * 0.38f), side * 0.022f, colors.decorDot)
        }
    }

    /** 同意页品牌插画：200×200dp，便便主角 + 右下小盾 + 4 个彩点 + 1 个 STAR + 同心两环。 */
    @Composable
    fun Consent(size: Dp = ComponentMetrics.ART_CONSENT_DP.dp, modifier: Modifier = Modifier) {
        val colors = LocalPoopColors.current
        Canvas(modifier = modifier.size(size)) {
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
            drawPoopFriend(center, side * 0.26f, colors)
            // 右下小盾（primaryContainer 底 + SHIELD 轮廓）
            val shieldCenter = Offset(side * 0.78f, side * 0.76f)
            val shieldRadius = side * 0.115f
            drawCircle(color = colors.primaryContainer, radius = shieldRadius, center = shieldCenter)
            val shield = iconPath {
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
                style = Stroke(width = side * 0.014f, join = StrokeJoin.Round),
            )
            drawDot(Offset(side * 0.12f, side * 0.30f), side * 0.024f, colors.decorDot)
            drawDot(Offset(side * 0.90f, side * 0.22f), side * 0.028f, colors.decorDot)
            drawDot(Offset(side * 0.14f, side * 0.72f), side * 0.020f, colors.decorDot)
            drawDot(Offset(side * 0.86f, side * 0.46f), side * 0.016f, colors.decorDot)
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

/**
 * 便便主角（三层卷曲 + 笑脸）。
 *
 * @param center 主体中心
 * @param radius 底层半宽
 */
private fun DrawScope.drawPoopFriend(center: Offset, radius: Float, colors: PoopColors) {
    val ink = colors.ink
    val tint = colors.surface
    val outline = Stroke(width = radius * 0.11f, join = StrokeJoin.Round, cap = StrokeCap.Round)

    fun tier(offsetY: Float, halfWidth: Float, halfHeight: Float) {
        drawOval(
            color = tint,
            topLeft = Offset(center.x - halfWidth, center.y + offsetY - halfHeight),
            size = Size(halfWidth * 2f, halfHeight * 2f),
        )
        drawOval(
            color = ink,
            topLeft = Offset(center.x - halfWidth, center.y + offsetY - halfHeight),
            size = Size(halfWidth * 2f, halfHeight * 2f),
            style = outline,
        )
    }

    tier(offsetY = radius * 0.46f, halfWidth = radius, halfHeight = radius * 0.52f)
    tier(offsetY = radius * -0.16f, halfWidth = radius * 0.74f, halfHeight = radius * 0.44f)
    tier(offsetY = radius * -0.78f, halfWidth = radius * 0.46f, halfHeight = radius * 0.36f)

    // 笑脸：两点眼 + 上弯嘴
    val eyeRadius = radius * 0.085f
    drawCircle(color = ink, radius = eyeRadius, center = Offset(center.x - radius * 0.26f, center.y + radius * 0.02f))
    drawCircle(color = ink, radius = eyeRadius, center = Offset(center.x + radius * 0.26f, center.y + radius * 0.02f))
    drawArc(
        color = ink,
        startAngle = 25f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.34f, center.y - radius * 0.10f),
        size = Size(radius * 0.68f, radius * 0.68f),
        style = Stroke(width = radius * 0.10f, cap = StrokeCap.Round),
    )
}
