package com.poopjournal.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Effect
import com.poopjournal.domain.Marker
import com.poopjournal.domain.Motion
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.Render
import com.poopjournal.domain.RenderSpec
import com.poopjournal.ui.design.ArtColors
import com.poopjournal.ui.design.ArtProp
import com.poopjournal.ui.design.ExpressionGlyph
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopMotion
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PoopStroke
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.PoopColors
import com.poopjournal.ui.design.RecorderArt
import com.poopjournal.ui.design.ShapeGlyph
import com.poopjournal.ui.design.ShapePalette

/** 贝塞尔椭圆控制点常数（4 段 `cubicTo`，圆润无折角）。 */
private const val KAPPA = 0.5523f

/**
 * 中心主体：全部用 Canvas 路径自绘（7 形状 + 8 色调 tint + 9 表情 + 顺畅度道具 + 引导占位）。
 *
 * 绘制顺序（design.md D6）：① 地面阴影 → ② 主体填充 → ③ 贴纸轮廓 `PoopStroke.character`（`ink`）
 * → ④ 左上 35° 高光 → ⑤ 表情（墨色 = `inkFor(tint)`）→ ⑥ 异常特征点缀 → ⑦ 顺畅度道具。
 * `REDUCED` / `DEGRADED` 档：道具静态呈现（不位移、不缩放，保留造型）。
 * 只读 `RenderSpec`，不写任何业务分支。
 */
@Composable
fun PoopCanvas(
    spec: RenderSpec,
    modifier: Modifier = Modifier,
    rotationDeg: Float = 0f,
    tier: MotionTier = MotionTier.FULL,
    dark: Boolean = isSystemInDarkTheme(),
) {
    val colors = LocalPoopColors.current
    val measurer = rememberTextMeasurer()
    val params = remember(tier) { Motion.params(tier) }
    val still = RecorderArt.isStaticArt(tier)
    val transition = rememberInfiniteTransition(label = "poopArt")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = params.easeMs.coerceAtLeast(1),
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "artPulse",
    )
    val wobble = if (still) 0f else pulse * 2f - 1f
    val glyph = RecorderArt.glyphOf(spec)

    Canvas(modifier = modifier.aspectRatio(1f)) {
        val side = minOf(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = side * 0.30f
        val outlineWidth = PoopStroke.character.toPx()
        rotate(degrees = rotationDeg, pivot = center) {
            if (glyph == ShapeGlyph.PLACEHOLDER) {
                drawPlaceholder(center, side, colors.ink, colors.decorDot)
                drawGlyph(measurer, center, side, colors.ink)
            } else {
                val floatY = if (!still && Effect.FLOAT_UP in spec.effects) -6.dp.toPx() * pulse else 0f
                val bounceY = if (!still && Effect.LIGHT_BOUNCE in spec.effects) 4.dp.toPx() * pulse else 0f
                val shakeX = when {
                    still -> 0f
                    Effect.SHAKE_THREE in spec.effects -> 3.dp.toPx() * wobble
                    Effect.SHAKE_ONCE in spec.effects -> 2.dp.toPx() * wobble
                    else -> 0f
                }
                val bodyCenter = Offset(center.x + shakeX, center.y + floatY + bounceY)
                drawCharacter(
                    spec = spec,
                    center = bodyCenter,
                    side = side,
                    ink = colors.ink,
                    outlineWidth = outlineWidth,
                    pulse = pulse,
                    still = still,
                    dark = dark,
                )
            }
        }
    }
}

// ----------------------------------------------------------------- 形状

/** 4 段 `cubicTo` 的椭圆路径（不使用 `addOval`，保证轮廓全部为贝塞尔）。 */
private fun ovalPath(center: Offset, halfW: Float, halfH: Float): Path = Path().apply {
    val kx = halfW * KAPPA
    val ky = halfH * KAPPA
    moveTo(center.x - halfW, center.y)
    cubicTo(center.x - halfW, center.y - ky, center.x - kx, center.y - halfH, center.x, center.y - halfH)
    cubicTo(center.x + kx, center.y - halfH, center.x + halfW, center.y - ky, center.x + halfW, center.y)
    cubicTo(center.x + halfW, center.y + ky, center.x + kx, center.y + halfH, center.x, center.y + halfH)
    cubicTo(center.x - kx, center.y + halfH, center.x - halfW, center.y + ky, center.x - halfW, center.y)
    close()
}

// ----------------------------------------------------------------- 3D 体积着色

/** 两色混合（amount = 0 → 本体，1 → other）：明暗全部由 tint 派生，不写死新色值。 */
private fun Color.mix(other: Color, amount: Float): Color = Color(
    red = red + (other.red - red) * amount,
    green = green + (other.green - green) * amount,
    blue = blue + (other.blue - blue) * amount,
    alpha = alpha + (other.alpha - alpha) * amount,
)

/** 阴影色：固定深墨色，保证无论 tint 深浅都有可读的暗部。 */
private val SHADE: Color get() = ArtColors.subjectInk

/** 实心块的 3D 填充：左上受光 → 本体 → 右下入影（斜向渐变）。 */
internal fun DrawScope.fillVolume(path: Path, center: Offset, halfW: Float, halfH: Float, tint: Color) {
    val brush = Brush.linearGradient(
        colorStops = arrayOf(
            0f to tint.mix(Color.White, 0.42f),
            0.48f to tint,
            1f to tint.mix(SHADE, 0.34f),
        ),
        start = Offset(center.x - halfW * 0.95f, center.y - halfH * 0.95f),
        end = Offset(center.x + halfW * 0.85f, center.y + halfH * 0.85f),
    )
    drawPath(path = path, brush = brush)
}

/** 圆球（硬球粒 / 软团 / 水滴）的 3D 填充：高光偏左上、暗部收在右下，像打了灯的小球。 */
internal fun DrawScope.fillBall(path: Path, center: Offset, radius: Float, tint: Color) {
    val brush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to tint.mix(Color.White, 0.55f),
            0.52f to tint,
            1f to tint.mix(SHADE, 0.38f),
        ),
        center = Offset(center.x - radius * 0.34f, center.y - radius * 0.38f),
        radius = radius * 1.8f,
    )
    drawPath(path = path, brush = brush)
}

internal fun DrawScope.drawShape(
    glyph: ShapeGlyph,
    center: Offset,
    r: Float,
    tint: Color,
    ink: Color,
    outlineWidth: Float,
): List<Path> {
    val outline = Stroke(width = outlineWidth, join = StrokeJoin.Round, cap = StrokeCap.Round)
    val silhouette = mutableListOf<Path>()
    when (glyph) {
        ShapeGlyph.LUMPS -> {
            repeat(5) { index ->
                val angle = Math.toRadians((-90 + index * 72).toDouble())
                val radius = if (index == 0) r * 0.36f else r * 0.42f
                val ballCenter = Offset(
                    center.x + (Math.cos(angle) * r * 0.55f).toFloat(),
                    center.y + (Math.sin(angle) * r * 0.55f).toFloat(),
                )
                val ball = ovalPath(ballCenter, radius, radius)
                fillBall(ball, ballCenter, radius, tint)
                drawPath(
                    path = ball,
                    color = ink.copy(alpha = 0.28f),
                    style = Stroke(width = outlineWidth * 0.4f),
                )
                silhouette += ball
            }
        }

        ShapeGlyph.LUMPY -> {
            val bodyHalfH = r * 0.38f
            // 上沿 4 个半圆凸起（与主体同色、无描边）
            repeat(4) { index ->
                val cx = center.x - r * 0.66f + index * r * 0.44f
                val bumpCenter = Offset(cx, center.y - bodyHalfH * 0.55f)
                val bump = ovalPath(bumpCenter, r * 0.22f, r * 0.22f)
                fillBall(bump, bumpCenter, r * 0.22f, tint)
                silhouette += bump
            }
            val body = ovalPath(center, r, bodyHalfH)
            fillVolume(body, center, r, bodyHalfH, tint)
            drawPath(path = body, color = ink, style = outline)
            silhouette += body
        }

        ShapeGlyph.CRACKED -> {
            val body = ovalPath(center, r, r * 0.85f)
            fillVolume(body, center, r, r * 0.85f, tint)
            drawPath(path = body, color = ink, style = outline)
            silhouette += body
            repeat(3) { index ->
                val x = center.x - r * 0.45f + index * r * 0.45f
                val crack = Path().apply {
                    moveTo(x, center.y - r * 0.45f)
                    cubicTo(
                        x + r * 0.10f, center.y - r * 0.15f,
                        x - r * 0.10f, center.y + r * 0.15f,
                        x + r * 0.12f, center.y + r * 0.45f,
                    )
                }
                drawPath(
                    path = crack,
                    color = ink.copy(alpha = 0.45f),
                    style = Stroke(width = outlineWidth * 0.5f, cap = StrokeCap.Round),
                )
            }
        }

        ShapeGlyph.SMOOTH -> {
            // 三层卷曲：自下而上逐层收窄
            val tiers = listOf(
                Triple(r * 0.42f, r, r * 0.44f),
                Triple(0f, r * 0.78f, r * 0.38f),
                Triple(-r * 0.40f, r * 0.56f, r * 0.32f),
            )
            tiers.forEachIndexed { index, (offsetY, halfW, halfH) ->
                // 底层略深、顶层略亮，叠出「一层压一层」的体积感
                val tierTint = when (index) {
                    0 -> tint.mix(SHADE, 0.16f)
                    1 -> tint
                    else -> tint.mix(Color.White, 0.10f)
                }
                val tierCenter = Offset(center.x, center.y + offsetY)
                val tier = ovalPath(tierCenter, halfW, halfH)
                fillVolume(tier, tierCenter, halfW, halfH * 1.5f, tierTint)
                drawPath(path = tier, color = ink, style = outline)
                silhouette += tier
            }
            // 顶部卷尖（噗噗 IP 的标志性小尖尖，先画在顶层之下，露出上半截）
            val tipBaseY = center.y - r * 0.46f
            val tip = Path().apply {
                moveTo(center.x - r * 0.24f, tipBaseY)
                cubicTo(
                    center.x - r * 0.28f, center.y - r * 0.80f,
                    center.x - r * 0.02f, center.y - r * 1.06f,
                    center.x + r * 0.18f, center.y - r * 0.98f,
                )
                cubicTo(
                    center.x + r * 0.02f, center.y - r * 0.92f,
                    center.x + r * 0.20f, center.y - r * 0.78f,
                    center.x + r * 0.24f, tipBaseY,
                )
                close()
            }
            fillVolume(tip, Offset(center.x, center.y - r * 0.72f), r * 0.30f, r * 0.30f, tint.mix(Color.White, 0.08f))
            val tipEdge = Path().apply {
                moveTo(center.x - r * 0.24f, tipBaseY)
                cubicTo(
                    center.x - r * 0.28f, center.y - r * 0.80f,
                    center.x - r * 0.02f, center.y - r * 1.06f,
                    center.x + r * 0.18f, center.y - r * 0.98f,
                )
                cubicTo(
                    center.x + r * 0.02f, center.y - r * 0.92f,
                    center.x + r * 0.20f, center.y - r * 0.78f,
                    center.x + r * 0.24f, tipBaseY,
                )
            }
            drawPath(path = tipEdge, color = ink, style = outline)
            silhouette += tip
        }

        ShapeGlyph.SOFT_BLOB -> {
            val leftCenter = Offset(center.x - r * 0.52f, center.y)
            val rightCenter = Offset(center.x + r * 0.52f, center.y + r * 0.06f)
            val left = ovalPath(leftCenter, r * 0.62f, r * 0.30f)
            val right = ovalPath(rightCenter, r * 0.62f, r * 0.30f)
            fillVolume(left, leftCenter, r * 0.62f, r * 0.30f, tint)
            fillVolume(right, rightCenter, r * 0.62f, r * 0.30f, tint)
            drawPath(path = left, color = ink, style = outline)
            drawPath(path = right, color = ink, style = outline)
            silhouette += left
            silhouette += right
        }

        ShapeGlyph.MUSHY -> {
            val body = ovalPath(center, r * 1.10f, r * 0.42f)
            fillVolume(body, center, r * 1.10f, r * 0.42f, tint)
            drawPath(path = body, color = ink, style = outline)
            silhouette += body
            repeat(6) { index ->
                val angle = Math.toRadians((index * 60 + 15).toDouble())
                val crumb = Offset(
                    center.x + (Math.cos(angle) * r * 1.22f).toFloat(),
                    center.y + (Math.sin(angle) * r * 0.45f).toFloat(),
                )
                val crumbPath = ovalPath(crumb, r * 0.07f, r * 0.07f)
                fillBall(crumbPath, crumb, r * 0.07f, tint)
                drawPath(
                    path = crumbPath,
                    color = ink.copy(alpha = 0.35f),
                    style = Stroke(width = outlineWidth * 0.35f),
                )
                silhouette += crumbPath
            }
        }

        ShapeGlyph.WATERY -> {
            val puddle = ovalPath(center, r * 1.20f, r * 0.20f)
            fillVolume(puddle, center, r * 1.20f, r * 0.20f, tint)
            drawPath(path = puddle, color = ink, style = outline)
            silhouette += puddle
            repeat(3) { index ->
                val radius = r * (0.10f - index * 0.022f)
                val drop = Offset(
                    center.x + r * (0.62f + index * 0.24f),
                    center.y - r * (0.55f + index * 0.28f),
                )
                val dropPath = ovalPath(drop, radius, radius)
                fillBall(dropPath, drop, radius, tint)
                drawPath(
                    path = dropPath,
                    color = ink.copy(alpha = 0.45f),
                    style = Stroke(width = outlineWidth * 0.35f),
                )
                silhouette += dropPath
            }
        }

        ShapeGlyph.PLACEHOLDER -> Unit
    }
    return silhouette
}

/** ④ 左上 35° 高光（白色 @0.30 椭圆弧，宽 = 0.34 × side）。 */
internal fun DrawScope.drawHighlight(center: Offset, side: Float) {
    val width = side * 0.34f
    val radius = width * 0.78f
    rotate(degrees = -35f, pivot = center) {
        drawArc(
            color = Color.White.copy(alpha = 0.30f),
            startAngle = 186f,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = width * 0.30f, cap = StrokeCap.Round),
        )
    }
}

/**
 * ④ 3D 体积光影（全部裁在主体轮廓内）：左上受光柔光 → 右下背光压暗 → 底部接触暗部
 * → 白色弧形高光 → 眼神光圆点。与形状自身的渐变填充叠加，形成「打了侧光」的立体感。
 */
internal fun DrawScope.drawShading(center: Offset, r: Float, side: Float) {
    val reach = r * 1.6f
    val boxTopLeft = Offset(center.x - reach, center.y - reach)
    val boxSize = Size(reach * 2f, reach * 2f)
    // 受光：左上来光
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.White.copy(alpha = 0.34f),
                0.60f to Color.White.copy(alpha = 0.10f),
                1f to Color.Transparent,
            ),
            center = Offset(center.x - r * 0.55f, center.y - r * 0.60f),
            radius = reach,
        ),
        topLeft = boxTopLeft,
        size = boxSize,
    )
    // 背光：右下压暗
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to SHADE.copy(alpha = 0.36f),
                0.55f to SHADE.copy(alpha = 0.14f),
                1f to Color.Transparent,
            ),
            center = Offset(center.x + r * 0.72f, center.y + r * 0.82f),
            radius = reach,
        ),
        topLeft = boxTopLeft,
        size = boxSize,
    )
    // 底部接触暗部
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                1f to SHADE.copy(alpha = 0.28f),
            ),
            startY = center.y + r * 0.08f,
            endY = center.y + r * 1.05f,
        ),
        topLeft = Offset(center.x - reach, center.y + r * 0.08f),
        size = Size(reach * 2f, r * 1.10f),
    )
    // 白色弧形高光 + 眼神光小圆点
    drawHighlight(center, side)
    drawCircle(
        color = Color.White.copy(alpha = 0.72f),
        radius = r * 0.075f,
        center = Offset(center.x - r * 0.34f, center.y - r * 0.30f),
    )
}

// ----------------------------------------------------------------- 占位

/** 引导态占位：虚线圆（dash 8/8、1.5dp、`ink` @0.55）+ 圆内 3 个 `decorDot`。 */
private fun DrawScope.drawPlaceholder(center: Offset, side: Float, ink: Color, dot: Color) {
    val radius = side * 0.40f
    drawCircle(
        color = ink.copy(alpha = 0.55f),
        radius = radius,
        center = center,
        style = Stroke(
            width = PoopStroke.outline.toPx(),
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(8.dp.toPx(), 8.dp.toPx()),
                0f,
            ),
        ),
    )
    repeat(3) { index ->
        val angle = Math.toRadians((-90 + index * 120).toDouble())
        drawCircle(
            color = dot,
            radius = 3.dp.toPx(),
            center = Offset(
                center.x + (Math.cos(angle) * radius * 0.7f).toFloat(),
                center.y + (Math.sin(angle) * radius * 0.7f).toFloat(),
            ),
        )
    }
}

private fun DrawScope.drawGlyph(measurer: TextMeasurer, center: Offset, side: Float, ink: Color) {
    val style = TextStyle(fontSize = (side * 0.30f).toSp(), color = ink.copy(alpha = 0.6f))
    val layout = measurer.measure(Render.PLACEHOLDER_GLYPH, style)
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            center.x - layout.size.width / 2f,
            center.y - layout.size.height / 2f,
        ),
    )
}

// ----------------------------------------------------------------- 表情

internal fun DrawScope.drawExpression(
    glyph: ExpressionGlyph,
    center: Offset,
    side: Float,
    ink: Color,
    tint: Color,
    blush: Boolean = true,
) {
    val r = side * 0.30f
    val eyeY = center.y - r * 0.14f
    val eyeDx = r * 0.34f
    val mouthY = center.y + r * 0.30f
    val stroke = side * 0.018f
    val eyeStroke = Stroke(width = stroke * 0.85f)
    val round = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // 双颊腮红（垫在五官之下，增加喜感；水样等扁平形状不画，避免腮红落在主体外）
    if (blush) {
        listOf(-1f, 1f).forEach { sideSign ->
            drawOval(
                color = ArtColors.blush.copy(alpha = 0.55f),
                topLeft = Offset(center.x + sideSign * r * 0.68f - r * 0.19f, mouthY - r * 0.17f),
                size = Size(r * 0.38f, r * 0.22f),
            )
        }
    }

    /** 水汪汪大眼：眼白 + 墨色描边 + 瞳仁 + 双眼神光（左上大、右下小）。 */
    fun eyes(
        radius: Float = r * 0.12f,
        pupilScale: Float = 0.52f,
        dyLeft: Float = 0f,
        dyRight: Float = 0f,
    ) {
        listOf(-eyeDx to dyLeft, eyeDx to dyRight).forEach { (dx, dy) ->
            val c = Offset(center.x + dx, eyeY + dy)
            drawCircle(color = Color.White, radius = radius, center = c)
            drawCircle(color = ArtColors.subjectInk, radius = radius, center = c, style = eyeStroke)
            val pupil = Offset(c.x + radius * 0.08f, c.y + radius * 0.10f)
            drawCircle(color = ArtColors.subjectInk, radius = radius * pupilScale, center = pupil)
            drawCircle(
                color = Color.White,
                radius = radius * 0.30f,
                center = Offset(pupil.x - radius * 0.32f, pupil.y - radius * 0.36f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = radius * 0.14f,
                center = Offset(pupil.x + radius * 0.30f, pupil.y + radius * 0.26f),
            )
        }
    }

    /** 半睁眼（淡定脸）：平眼皮 + 下半圆眼白 + 小瞳仁。 */
    fun halfLidEyes() {
        val rad = r * 0.12f
        val top = eyeY - rad * 0.25f
        listOf(-eyeDx, eyeDx).forEach { dx ->
            val c = Offset(center.x + dx, eyeY)
            val lid = Path().apply {
                moveTo(c.x - rad, top)
                lineTo(c.x + rad, top)
                arcTo(Rect(c.x - rad, top - rad, c.x + rad, top + rad), 0f, 180f, false)
                close()
            }
            drawPath(path = lid, color = Color.White)
            drawPath(path = lid, color = ArtColors.subjectInk, style = eyeStroke)
            val pupil = Offset(c.x + rad * 0.04f, top + rad * 0.62f)
            drawCircle(color = ArtColors.subjectInk, radius = rad * 0.34f, center = pupil)
            drawCircle(color = Color.White, radius = rad * 0.12f, center = Offset(pupil.x - rad * 0.12f, pupil.y - rad * 0.14f))
        }
    }

    /** 张嘴笑：D 形嘴 + 上排小白牙 + 粉舌头。 */
    fun openMouth(halfW: Float, height: Float) {
        val top = mouthY - height * 0.34f
        val bottom = top + height
        val shape = Path().apply {
            moveTo(center.x - halfW, top)
            lineTo(center.x + halfW, top)
            cubicTo(center.x + halfW, top + height * 0.78f, center.x + halfW * 0.56f, bottom, center.x, bottom)
            cubicTo(center.x - halfW * 0.56f, bottom, center.x - halfW, top + height * 0.78f, center.x - halfW, top)
            close()
        }
        drawPath(path = shape, color = ArtColors.subjectInk)
        clipPath(shape) {
            // 牙
            drawRect(
                color = Color.White,
                topLeft = Offset(center.x - halfW, top),
                size = Size(halfW * 2f, height * 0.21f),
            )
            // 舌头
            drawOval(
                color = ArtColors.blush,
                topLeft = Offset(center.x - halfW * 0.48f, bottom - height * 0.42f),
                size = Size(halfW * 0.96f, height * 0.46f),
            )
        }
        drawPath(path = shape, color = ArtColors.subjectInk, style = Stroke(width = stroke * 0.75f, join = StrokeJoin.Round))
    }

    fun smile(sweep: Float, halfWidth: Float, lift: Float) {
        drawArc(
            color = ink,
            startAngle = 25f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - halfWidth, mouthY - lift),
            size = Size(halfWidth * 2f, lift * 2f),
            style = round,
        )
    }

    fun brows(innerUp: Boolean) {
        listOf(-1f, 1f).forEach { sideSign ->
            val innerY = if (innerUp) eyeY - r * 0.42f else eyeY - r * 0.22f
            val outerY = if (innerUp) eyeY - r * 0.28f else eyeY - r * 0.40f
            drawLine(
                color = ink,
                start = Offset(center.x + sideSign * eyeDx * 0.52f, innerY),
                end = Offset(center.x + sideSign * eyeDx * 1.16f, outerY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }

    when (glyph) {
        // 大笑：弯月笑眼 + 张大的嘴（牙 + 舌）
        ExpressionGlyph.LAUGH_OPEN -> {
            listOf(-eyeDx, eyeDx).forEach { dx ->
                drawArc(
                    color = ink,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(center.x + dx - r * 0.20f, eyeY - r * 0.10f),
                    size = Size(r * 0.40f, r * 0.30f),
                    style = Stroke(width = stroke * 1.05f, cap = StrokeCap.Round),
                )
            }
            openMouth(halfW = r * 0.42f, height = r * 0.60f)
        }

        // 开心：圆眼 + 张嘴笑
        ExpressionGlyph.GRIN_ARC -> {
            eyes()
            openMouth(halfW = r * 0.32f, height = r * 0.42f)
        }

        // 微笑：圆眼 + 上弯嘴角
        ExpressionGlyph.SMILE_ARC -> {
            eyes()
            smile(sweep = 96f, halfWidth = r * 0.30f, lift = r * 0.16f)
        }

        // 淡定：半睁眼 + 抿嘴一条线
        ExpressionGlyph.SOFT_LINE -> {
            halfLidEyes()
            drawLine(
                color = ink,
                start = Offset(center.x - r * 0.20f, mouthY),
                end = Offset(center.x + r * 0.20f, mouthY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }

        // 平静：圆眼 + 小圆嘴
        ExpressionGlyph.CALM_DOT -> {
            eyes()
            drawCircle(color = ink, radius = r * 0.052f, center = Offset(center.x, mouthY))
        }

        // 紧张：八字眉 + 圆眼 + 直嘴 + 一滴汗
        ExpressionGlyph.TENSE_BROWS -> {
            eyes(pupilScale = 0.46f)
            brows(innerUp = true)
            drawLine(
                color = ink,
                start = Offset(center.x - r * 0.17f, mouthY + r * 0.02f),
                end = Offset(center.x + r * 0.17f, mouthY + r * 0.02f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val dropTop = eyeY - r * 0.36f
            val dropC = Offset(center.x + r * 0.86f, eyeY - r * 0.02f)
            val dropR = r * 0.10f
            val drop = Path().apply {
                moveTo(dropC.x, dropTop)
                cubicTo(dropC.x + dropR * 0.85f, dropC.y - dropR * 0.5f, dropC.x + dropR, dropC.y + dropR * 0.45f, dropC.x, dropC.y + dropR)
                cubicTo(dropC.x - dropR, dropC.y + dropR * 0.45f, dropC.x - dropR * 0.85f, dropC.y - dropR * 0.5f, dropC.x, dropTop)
                close()
            }
            drawPath(path = drop, color = ArtColors.sweat)
            drawPath(path = drop, color = ArtColors.subjectInk.copy(alpha = 0.8f), style = Stroke(width = stroke * 0.5f, join = StrokeJoin.Round))
            drawCircle(color = Color.White.copy(alpha = 0.75f), radius = dropR * 0.26f, center = Offset(dropC.x - dropR * 0.28f, dropC.y))
        }

        // 不对劲：惊圆眼（小瞳仁）+ 波浪嘴
        ExpressionGlyph.UNEASY_WAVE -> {
            eyes(radius = r * 0.13f, pupilScale = 0.40f, dyLeft = 0f, dyRight = r * 0.02f)
            val wave = Path().apply {
                moveTo(center.x - r * 0.24f, mouthY + r * 0.02f)
                lineTo(center.x - r * 0.12f, mouthY - r * 0.09f)
                lineTo(center.x, mouthY + r * 0.06f)
                lineTo(center.x + r * 0.12f, mouthY - r * 0.09f)
                lineTo(center.x + r * 0.24f, mouthY + r * 0.02f)
            }
            drawPath(path = wave, color = ink, style = round)
        }

        // 皱眉：倒八眉 + 圆眼 + 下弯嘴
        ExpressionGlyph.FROWN_ARC -> {
            eyes(pupilScale = 0.48f)
            brows(innerUp = false)
            drawArc(
                color = ink,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(center.x - r * 0.32f, mouthY - r * 0.04f),
                size = Size(r * 0.64f, r * 0.40f),
                style = round,
            )
        }

        // 用力：挤成 ＞＜ 的闭眼 + 嘟嘴 + 鼓腮 + 两侧用力线
        ExpressionGlyph.EYES_SHUT -> {
            val eyeStrokeW = Stroke(width = stroke * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            listOf(-1f, 1f).forEach { sideSign ->
                val x = center.x + sideSign * eyeDx
                val half = r * 0.17f
                val squeeze = Path().apply {
                    moveTo(x - sideSign * half, eyeY - r * 0.13f)
                    lineTo(x + sideSign * half * 0.72f, eyeY)
                    lineTo(x - sideSign * half, eyeY + r * 0.13f)
                }
                drawPath(path = squeeze, color = ink, style = eyeStrokeW)
            }
            // 嘟起的嘴（小波浪）
            val pout = Path().apply {
                moveTo(center.x - r * 0.18f, mouthY + r * 0.02f)
                cubicTo(center.x - r * 0.12f, mouthY - r * 0.08f, center.x - r * 0.04f, mouthY - r * 0.08f, center.x, mouthY)
                cubicTo(center.x + r * 0.04f, mouthY - r * 0.08f, center.x + r * 0.12f, mouthY - r * 0.08f, center.x + r * 0.18f, mouthY + r * 0.02f)
            }
            drawPath(path = pout, color = ink, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            // 鼓起的腮帮子
            if (blush) {
                listOf(-1f, 1f).forEach { sideSign ->
                    val puff = Offset(center.x + sideSign * r * 0.44f, mouthY + r * 0.02f)
                    val puffPath = ovalPath(puff, r * 0.125f, r * 0.105f)
                    fillBall(puffPath, puff, r * 0.125f, tint.mix(SHADE, 0.12f))
                    drawPath(path = puffPath, color = ink.copy(alpha = 0.7f), style = Stroke(width = stroke * 0.55f))
                }
            }
            // 两侧斜向用力线
            listOf(-1f, 1f).forEach { sideSign ->
                repeat(3) { index ->
                    val angle = (if (sideSign < 0) 180f else 0f) + sideSign * (index - 1) * 26f
                    val rad = Math.toRadians(angle.toDouble())
                    val dirX = kotlin.math.cos(rad).toFloat()
                    val dirY = kotlin.math.sin(rad).toFloat()
                    val base = Offset(center.x + sideSign * r * 0.98f, eyeY - r * 0.04f)
                    drawLine(
                        color = ink.copy(alpha = 0.6f),
                        start = Offset(base.x + dirX * r * 0.06f, base.y + dirY * r * 0.06f),
                        end = Offset(base.x + dirX * r * 0.24f, base.y + dirY * r * 0.24f),
                        strokeWidth = stroke * 0.7f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

// ----------------------------------------------------------------- 异常特征

internal fun DrawScope.drawMarkers(markers: Set<Marker>, center: Offset, r: Float, side: Float) {
    if (markers.isEmpty()) return
    val ow = side * 0.012f
    val stroke = Stroke(width = ow * 0.75f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    markers.forEach { marker ->
        when (marker) {
            // 黏液 → 左上角透明小泡泡
            Marker.MUCUS -> {
                val c = Offset(center.x - r * 1.06f, center.y - r * 1.02f)
                drawCircle(color = Color.White.copy(alpha = 0.72f), radius = r * 0.19f, center = c)
                drawCircle(color = ArtColors.ice, radius = r * 0.19f, center = c, style = stroke)
                drawCircle(color = Color.White.copy(alpha = 0.78f), radius = r * 0.085f, center = Offset(c.x + r * 0.20f, c.y + r * 0.16f))
                drawCircle(color = ArtColors.ice, radius = r * 0.085f, center = Offset(c.x + r * 0.20f, c.y + r * 0.16f), style = Stroke(width = ow * 0.55f))
                drawCircle(color = Color.White, radius = r * 0.05f, center = Offset(c.x - r * 0.055f, c.y - r * 0.065f))
            }

            // 血丝 → 左下角小红滴
            Marker.BLOOD -> {
                val c = Offset(center.x - r * 1.10f, center.y + r * 0.74f)
                val dropR = r * 0.15f
                val drop = Path().apply {
                    moveTo(c.x, c.y - dropR * 1.35f)
                    cubicTo(c.x + dropR * 0.9f, c.y - dropR * 0.2f, c.x + dropR, c.y + dropR * 0.55f, c.x, c.y + dropR)
                    cubicTo(c.x - dropR, c.y + dropR * 0.55f, c.x - dropR * 0.9f, c.y - dropR * 0.2f, c.x, c.y - dropR * 1.35f)
                    close()
                }
                drawPath(path = drop, color = PoopColors.Light.danger)
                drawPath(path = drop, color = ArtColors.subjectInk, style = stroke)
                drawCircle(color = Color.White.copy(alpha = 0.8f), radius = dropR * 0.24f, center = Offset(c.x - dropR * 0.28f, c.y + dropR * 0.05f))
            }

            // 未消化颗粒 → 右下角三颗小谷粒
            Marker.UNDIGESTED -> repeat(3) { index ->
                val c = Offset(
                    center.x + r * (0.78f + index * 0.17f),
                    center.y + r * (0.96f - (index % 2) * 0.12f),
                )
                val rad = r * 0.075f
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = rad * 1.45f, center = c)
                drawCircle(color = ArtColors.markerUndigested, radius = rad, center = c)
                drawCircle(color = ArtColors.subjectInk, radius = rad * 1.45f, center = c, style = Stroke(width = ow * 0.5f))
                drawCircle(color = Color.White.copy(alpha = 0.65f), radius = rad * 0.3f, center = Offset(c.x - rad * 0.3f, c.y - rad * 0.3f))
            }

            // 油亮 → 右上角一滴反光油珠
            Marker.OILY -> {
                val c = Offset(center.x + r * 1.06f, center.y - r * 1.02f)
                drawOval(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(c.x - r * 0.24f, c.y - r * 0.14f),
                    size = Size(r * 0.48f, r * 0.28f),
                )
                drawOval(
                    color = ArtColors.subjectInk,
                    topLeft = Offset(c.x - r * 0.24f, c.y - r * 0.14f),
                    size = Size(r * 0.48f, r * 0.28f),
                    style = stroke,
                )
                drawOval(
                    color = PoopColors.Light.decorDot.copy(alpha = 0.75f),
                    topLeft = Offset(c.x - r * 0.12f, c.y - r * 0.07f),
                    size = Size(r * 0.24f, r * 0.10f),
                )
                drawCircle(color = Color.White, radius = r * 0.035f, center = Offset(c.x - r * 0.13f, c.y - r * 0.05f))
            }

            Marker.NONE -> Unit
        }
    }
}

// ----------------------------------------------------------------- 顺畅度道具

internal fun DrawScope.drawEffects(
    effects: List<Effect>,
    center: Offset,
    r: Float,
    side: Float,
    ink: Color,
    dot: Color,
    pulse: Float,
    still: Boolean,
) {
    val props = RecorderArt.propsOf(effects)
    if (props.isEmpty()) return
    val strokeWidth = side * 0.014f
    val round = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val starScale = if (still) 1f else 1f + pulse * 0.08f

    props.forEach { prop ->
        when (prop) {
            ArtProp.FLOAT_ARCS -> {
                repeat(2) { index ->
                    drawArc(
                        color = ink.copy(alpha = 0.30f),
                        startAngle = 250f,
                        sweepAngle = 55f,
                        useCenter = false,
                        topLeft = Offset(
                            center.x - r * (0.95f - index * 0.30f),
                            center.y + r * (0.95f + index * 0.22f),
                        ),
                        size = Size(r * (1.90f - index * 0.60f), r * (0.70f + index * 0.24f)),
                        style = round,
                    )
                }
            }

            ArtProp.STAR_TRIO -> {
                repeat(3) { index ->
                    val angle = Math.toRadians((index * 120 + 30).toDouble())
                    val starCenter = Offset(
                        center.x + (Math.cos(angle) * r * 1.40f).toFloat(),
                        center.y + (Math.sin(angle) * r * 1.40f).toFloat(),
                    )
                    drawStar(
                        center = starCenter,
                        radius = r * 0.06f * starScale,
                        color = dot,
                    )
                }
            }

            ArtProp.BOUNCE_ARC -> drawArc(
                color = ink.copy(alpha = 0.22f),
                startAngle = 250f,
                sweepAngle = 40f,
                useCenter = false,
                topLeft = Offset(center.x - r * 0.60f, center.y + r * 0.05f),
                size = Size(r * 1.20f, r * 1.20f),
                style = round,
            )

            ArtProp.TENSE_LINES -> {
                // 两侧 2 条紧绷斜线
                listOf(-1f, 1f).forEach { side_ ->
                    drawLine(
                        color = ink.copy(alpha = 0.45f),
                        start = Offset(center.x + side_ * r * 1.05f, center.y - r * 0.45f),
                        end = Offset(center.x + side_ * r * 1.30f, center.y - r * 0.05f),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
                // 顶部 2 条压力线
                repeat(2) { index ->
                    val y = center.y - r * (1.12f + index * 0.20f)
                    drawLine(
                        color = ink.copy(alpha = 0.45f),
                        start = Offset(center.x - r * (0.34f - index * 0.12f), y),
                        end = Offset(center.x + r * (0.34f - index * 0.12f), y),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
            }

            ArtProp.SWEAT_SMALL -> repeat(2) { index ->
                drawCircle(
                    color = ArtColors.sweat.copy(alpha = 0.85f),
                    radius = r * 0.05f,
                    center = Offset(
                        center.x + r * (0.90f + index * 0.20f),
                        center.y - r * (0.55f - index * 0.30f),
                    ),
                )
            }

            ArtProp.SWEAT_LARGE -> drawCircle(
                color = ArtColors.sweat.copy(alpha = 0.85f),
                radius = r * 0.09f,
                center = Offset(center.x + r * 0.95f, center.y - r * 0.60f),
            )

            ArtProp.SHAKE_LINES -> {
                // 左右各 2 条动线（静态档保留造型、不位移）
                listOf(-1f, 1f).forEach { side_ ->
                    repeat(2) { index ->
                        val x = center.x + side_ * r * (1.28f + index * 0.16f)
                        val y = center.y + r * (0.10f + index * 0.30f)
                        drawLine(
                            color = ink.copy(alpha = 0.28f),
                            start = Offset(x, y),
                            end = Offset(x, y + r * 0.22f),
                            strokeWidth = strokeWidth * 0.9f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color) {
    val path = Path()
    val inner = radius * 0.45f
    repeat(10) { index ->
        val angle = Math.toRadians((-90 + index * 36).toDouble())
        val distance = if (index % 2 == 0) radius else inner
        val x = center.x + (Math.cos(angle) * distance).toFloat()
        val y = center.y + (Math.sin(angle) * distance).toFloat()
        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

// ----------------------------------------------------------------- 舞台

/**
 * 记录器舞台（design.md D6）：`weight(1f)` 区域里居中的 280dp 相对定位盒。
 *
 * 装饰全部 Canvas：同心 `decorRing` 大圆（直径 232dp / 内环 184dp，@0.55）+ 12 个 `decorDot`
 * （直径 6–14dp 交替、沿半径 148dp 均匀分布、角度偏移 15°）+ 地面椭圆阴影（180×18dp，`ink` @0.06）。
 * 装饰不响应手势、不参与语义。
 */
@Composable
fun RecorderStage(
    spec: RenderSpec,
    rotationDeg: Float,
    tier: MotionTier,
    onDragRotate: (Float) -> Unit,
    onReleaseRotation: () -> Unit,
    modifier: Modifier = Modifier,
    captionText: String? = null,
    dark: Boolean = isSystemInDarkTheme(),
) {
    val colors = LocalPoopColors.current
    val params = remember(tier) { Motion.params(tier) }
    val floatTransition = rememberInfiniteTransition(label = "placeholderFloat")
    val floatPhase by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = PoopMotion.placeholderFloat, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "placeholderFloatPhase",
    )
    val placeholderShift = if (spec.placeholder && params.bubbleFloatEnabled) {
        (floatPhase - 0.5f) * 4f
    } else {
        0f
    }
    val subjectSize = TrackGeometry.SUBJECT_DIAMETER_DP.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(TrackGeometry.STAGE_HEIGHT_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawStageDecor(colors.ink, colors.decorRing, colors.decorDot, subjectSize.toPx())
        }
        PoopCanvas(
            spec = spec,
            rotationDeg = rotationDeg,
            tier = tier,
            dark = dark,
            modifier = Modifier
                .size(subjectSize)
                .offset(y = placeholderShift.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            onDragRotate(dragAmount.x / 4f)
                        },
                        onDragEnd = { onReleaseRotation() },
                        onDragCancel = { onReleaseRotation() },
                    )
                },
        )
        if (captionText != null) {
            CaptionBubble(
                text = captionText,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
            )
        }
        if (spec.placeholder) {
            Text(
                text = Copy.PLACEHOLDER_UNSELECTED,
                style = PoopType.bodyS.style.copy(color = colors.inkMuted),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
            )
        }
    }
}

/** 舞台背景装饰（同心环 + 12 个彩点 + 地面阴影）。 */
private fun DrawScope.drawStageDecor(ink: Color, ring: Color, dot: Color, subjectDiameter: Float) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxDotRadius = (size.height / 2f - 12.dp.toPx()).coerceAtLeast(48.dp.toPx())
    val ringRadius = 116.dp.toPx()
    val innerRingRadius = 92.dp.toPx()
    drawCircle(
        color = ring.copy(alpha = 0.55f),
        radius = ringRadius,
        center = center,
        style = Stroke(width = 2.dp.toPx()),
    )
    drawCircle(
        color = ring.copy(alpha = 0.55f),
        radius = innerRingRadius,
        center = center,
        style = Stroke(width = 2.dp.toPx()),
    )
    val dotRing = minOf(148.dp.toPx(), maxDotRadius)
    repeat(12) { index ->
        val angle = Math.toRadians((index * 30 + 15).toDouble())
        val radius = if (index % 2 == 0) 7.dp.toPx() else 3.dp.toPx()
        drawCircle(
            color = dot,
            radius = radius,
            center = Offset(
                center.x + (Math.cos(angle) * dotRing).toFloat(),
                center.y + (Math.sin(angle) * dotRing).toFloat(),
            ),
        )
    }
    // 地面椭圆阴影：180 × 18dp，ink @0.06
    drawOval(
        color = ink.copy(alpha = 0.06f),
        topLeft = Offset(center.x - 90.dp.toPx(), center.y + subjectDiameter * 0.46f),
        size = Size(180.dp.toPx(), 18.dp.toPx()),
    )
}

/** 舞台顶部小台词气泡（`StickerChip` 样式、`label`、底 `surface`、描边 `outline`）。 */
@Composable
private fun CaptionBubble(text: String, modifier: Modifier = Modifier) {
    val colors = LocalPoopColors.current
    Box(
        modifier = modifier
            .clip(PoopRadius.fullShape)
            .background(colors.surface)
            .border(width = PoopStroke.outline, color = colors.outlineStrong, shape = PoopRadius.fullShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = PoopType.label.style.copy(color = colors.ink),
            maxLines = 1,
        )
    }
}

/**
 * 形状缩略图（记录卡 / 回收站条目用，36dp）：只画形状轮廓与 tint，不画表情与道具。
 * 与 `PoopCanvas` 共用同一套 `ShapeGlyph` 画法，保证「列表里的小图形 = 记录器里的主体形状」。
 */
@Composable
fun ShapeThumb(
    shape: com.poopjournal.domain.Shape,
    tone: com.poopjournal.domain.ColorTone,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 36.dp,
) {
    val colors = LocalPoopColors.current
    val dark = isSystemInDarkTheme()
    Canvas(modifier = modifier.size(size)) {
        val side = minOf(this.size.width, this.size.height)
        val r = side * 0.30f
        drawShape(
            glyph = RecorderArt.glyphFor(shape),
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            r = r,
            tint = ShapePalette.of(tone, dark),
            ink = colors.ink,
            outlineWidth = PoopStroke.character.toPx() * 0.55f,
        )
    }
}


// ----------------------------------------------------------------- 分享图

/**
 * 分享竖图用：在一个 `DrawScope` 里把一条记录的中心主体静态呈现出来（与记录器**同一套画法**：
 * 同样的 7 形状轮廓、tint / 面部墨色、9 表情、异常点缀与顺畅度道具）。
 *
 * 与 `PoopCanvas` 的差异：不做动画（`pulse = 0`，道具按静态造型画），不画占位符；`side` 是主体盒边长（px），
 * `center` 是主体盒中心（px）。供 `ShareCardRenderer` 在离屏 Canvas 上复用，保证分享图与 App 内观感一致。
 */
fun DrawScope.drawSharePoop(
    spec: RenderSpec,
    center: Offset,
    side: Float,
    dark: Boolean = false,
) {
    if (RecorderArt.glyphOf(spec) == ShapeGlyph.PLACEHOLDER) return
    drawCharacter(
        spec = spec,
        center = center,
        side = side,
        ink = ArtColors.subjectInk,
        outlineWidth = side * 0.012f,
        pulse = 0f,
        still = true,
        dark = dark,
    )
}

// ----------------------------------------------------------------- IP 换装角色（噗噗）

/** 各形状相对 `r` 的顶部 / 底部 / 半宽系数（给鞋脚、帽子、头带等找锚点）。 */
private fun topFactor(glyph: ShapeGlyph): Float = when (glyph) {
    ShapeGlyph.LUMPS -> -1.00f
    ShapeGlyph.LUMPY -> -0.56f
    ShapeGlyph.CRACKED -> -0.85f
    ShapeGlyph.SMOOTH -> -1.08f
    ShapeGlyph.SOFT_BLOB -> -0.32f
    ShapeGlyph.MUSHY -> -0.44f
    ShapeGlyph.WATERY -> -0.22f
    ShapeGlyph.PLACEHOLDER -> 0f
}

private fun bottomFactor(glyph: ShapeGlyph): Float = when (glyph) {
    ShapeGlyph.LUMPS -> 0.92f
    ShapeGlyph.LUMPY -> 0.38f
    ShapeGlyph.CRACKED -> 0.85f
    ShapeGlyph.SMOOTH -> 0.86f
    ShapeGlyph.SOFT_BLOB -> 0.36f
    ShapeGlyph.MUSHY -> 0.42f
    ShapeGlyph.WATERY -> 0.20f
    ShapeGlyph.PLACEHOLDER -> 0f
}

private fun halfWidthFactor(glyph: ShapeGlyph): Float = when (glyph) {
    ShapeGlyph.LUMPS -> 1.00f
    ShapeGlyph.LUMPY -> 1.00f
    ShapeGlyph.CRACKED -> 1.00f
    ShapeGlyph.SMOOTH -> 1.00f
    ShapeGlyph.SOFT_BLOB -> 1.12f
    ShapeGlyph.MUSHY -> 1.14f
    ShapeGlyph.WATERY -> 1.20f
    ShapeGlyph.PLACEHOLDER -> 1.00f
}

/**
 * 完整角色（IP「噗噗」）：地面阴影 → 背后彩虹 → 小短腿短手 → 主体（3D 渐变 + 光影 + 贴纸轮廓）
 * → 表情腮红 → 换装（顺畅度服饰 / 便后感受道具）→ 异常特征贴纸 → 顺畅度动效。
 *
 * 同一条记录换形状 = 变身形，换颜色 = 换配色，换顺畅度 = 换服饰，换感受 = 换表情与道具，
 * 每点一下都像给噗噗换了一套行头。
 */
internal fun DrawScope.drawCharacter(
    spec: RenderSpec,
    center: Offset,
    side: Float,
    ink: Color,
    outlineWidth: Float,
    pulse: Float,
    still: Boolean,
    dark: Boolean,
) {
    val glyph = RecorderArt.glyphOf(spec)
    if (glyph == ShapeGlyph.PLACEHOLDER) return
    val tint = ShapePalette.of(spec.tint, dark)
    val faceInk = if (spec.tint != null) ShapePalette.inkFor(spec.tint, dark) else ink
    val r = side * 0.30f
    val expression = RecorderArt.expressionGlyph(spec.expression)

    // ① 地面阴影
    drawOval(
        color = ArtColors.subjectInk.copy(alpha = 0.10f),
        topLeft = Offset(center.x - r * 1.15f, center.y + r * 0.96f),
        size = Size(r * 2.30f, side * 0.07f),
    )
    // ② 背后层：畅快时的彩虹背景
    if (expression == ExpressionGlyph.LAUGH_OPEN) drawRainbowBack(center, r)
    // ③ 小短腿 + 小短手（主体盖住根部）
    drawLimbs(glyph, center, r, tint, ink, outlineWidth)
    // ④ 主体 + 轮廓
    val silhouette = drawShape(glyph, center, r, tint, ink, outlineWidth)
    val clip = Path()
    silhouette.forEach { sub -> clip.op(clip, sub, PathOperation.Union) }
    if (!clip.isEmpty) clipPath(clip) { drawShading(center, r, side) }
    // ⑤ 表情（含腮红）
    drawExpression(expression, center, side, faceInk, tint, blush = glyph != ShapeGlyph.WATERY)
    // ⑥ 换装：服饰与道具
    drawOutfit(spec, glyph, expression, center, r, tint, ink, outlineWidth)
    // ⑦ 异常特征贴纸
    drawMarkers(spec.markerDecorations, center, r, side)
    // ⑧ 顺畅度动效
    drawEffects(
        effects = spec.effects,
        center = center,
        r = r,
        side = side,
        ink = faceInk,
        dot = PoopColors.Light.decorDot,
        pulse = pulse,
        still = still,
    )
}

/** 小短腿与小短手（水样 / 占位不画）。 */
private fun DrawScope.drawLimbs(glyph: ShapeGlyph, center: Offset, r: Float, tint: Color, ink: Color, ow: Float) {
    if (glyph == ShapeGlyph.WATERY || glyph == ShapeGlyph.PLACEHOLDER) return
    val stroke = Stroke(width = ow * 0.85f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    val bottomY = center.y + bottomFactor(glyph) * r
    // 脚丫
    listOf(-1f, 1f).forEach { sideSign ->
        val fc = Offset(center.x + sideSign * r * 0.42f, bottomY + r * 0.02f)
        val foot = ovalPath(fc, r * 0.18f, r * 0.12f)
        fillBall(foot, fc, r * 0.18f, tint.mix(SHADE, 0.20f))
        drawPath(path = foot, color = ink, style = stroke)
        drawOval(
            color = Color.White.copy(alpha = 0.38f),
            topLeft = Offset(fc.x - r * 0.09f, fc.y - r * 0.075f),
            size = Size(r * 0.10f, r * 0.05f),
        )
    }
    // 手臂
    val halfW = halfWidthFactor(glyph)
    val armY = center.y + ((topFactor(glyph) + bottomFactor(glyph)) * 0.5f + 0.20f) * r
    listOf(-1f, 1f).forEach { sideSign ->
        val ac = Offset(center.x + sideSign * r * (halfW + 0.03f), armY)
        rotate(degrees = sideSign * 26f, pivot = ac) {
            val arm = ovalPath(ac, r * 0.17f, r * 0.115f)
            fillBall(arm, ac, r * 0.17f, tint)
            drawPath(path = arm, color = ink, style = stroke)
        }
    }
}

/** 畅快（大笑）时的背后小彩虹。 */
private fun DrawScope.drawRainbowBack(center: Offset, r: Float) {
    val base = Offset(center.x, center.y + r * 0.05f)
    val colors = listOf(ArtColors.blush, PoopColors.Light.decorDot, PoopColors.Light.primary)
    colors.forEachIndexed { index, color ->
        val rad = r * (1.50f - index * 0.19f)
        drawArc(
            color = color.copy(alpha = 0.82f),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(base.x - rad, base.y - rad),
            size = Size(rad * 2f, rad * 2f),
            style = Stroke(width = r * 0.10f, cap = StrokeCap.Round),
        )
    }
}

/** 换装层：顺畅度 = 服饰，便后感受 = 表情 + 道具。 */
private fun DrawScope.drawOutfit(
    spec: RenderSpec,
    glyph: ShapeGlyph,
    expression: ExpressionGlyph,
    center: Offset,
    r: Float,
    tint: Color,
    ink: Color,
    ow: Float,
) {
    when (spec.action) {
        Ease.EASY -> drawCrown(center, r, glyph, ink, ow)
        Ease.SMOOTH -> drawScarf(center, r, glyph, ink, ow)
        Ease.EFFORTFUL -> drawHeadband(center, r, glyph, ink, ow, hot = false)
        Ease.VERY_EFFORTFUL -> {
            drawHeadband(center, r, glyph, ink, ow, hot = true)
            drawDumbbells(glyph, center, r, ink, ow)
        }
        null -> Unit
    }
    when (expression) {
        ExpressionGlyph.SMILE_ARC -> drawThumbsUp(center, r, glyph, tint, ink, ow)
        ExpressionGlyph.CALM_DOT -> drawSprout(center, r, glyph, ink, ow)
        ExpressionGlyph.UNEASY_WAVE -> drawTissueRoll(center, r, glyph, ink, ow)
        ExpressionGlyph.TENSE_BROWS -> {
            drawCoolingPatch(center, r, glyph, ink, ow)
            drawHotWaterBag(glyph, center, r, ink, ow)
        }
        else -> Unit
    }
}

/** 轻松 → 头顶小皇冠。 */
private fun DrawScope.drawCrown(center: Offset, r: Float, glyph: ShapeGlyph, ink: Color, ow: Float) {
    val topY = center.y + topFactor(glyph) * r
    val pivot = Offset(center.x + r * 0.32f, topY - r * 0.02f)
    rotate(degrees = -14f, pivot = pivot) {
        val w = r * 0.62f
        val h = r * 0.40f
        val l = pivot.x - w / 2f
        val b = pivot.y
        val t = pivot.y - h
        val path = Path().apply {
            moveTo(l, b)
            lineTo(l - r * 0.05f, t + h * 0.30f)
            lineTo(l + w * 0.20f, t + h * 0.56f)
            lineTo(l + w * 0.30f, t)
            lineTo(l + w * 0.50f, t + h * 0.46f)
            lineTo(l + w * 0.70f, t)
            lineTo(l + w * 0.80f, t + h * 0.56f)
            lineTo(l + w + r * 0.05f, t + h * 0.30f)
            lineTo(l + w, b)
            close()
        }
        val gold = PoopColors.Light.decorDot
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colorStops = arrayOf(0f to gold.mix(Color.White, 0.55f), 0.5f to gold, 1f to gold.mix(SHADE, 0.22f)),
                start = Offset(l, t),
                end = Offset(l + w, b),
            ),
        )
        drawPath(path = path, color = ink, style = Stroke(width = ow * 0.9f, join = StrokeJoin.Round))
        drawCircle(color = PoopColors.Light.primary, radius = r * 0.065f, center = Offset(pivot.x, t + h * 0.62f))
        drawCircle(color = Color.White.copy(alpha = 0.7f), radius = r * 0.025f, center = Offset(pivot.x - r * 0.02f, t + h * 0.58f))
    }
}

/** 顺畅 → 暖橙小围巾（带一条飘带）。 */
private fun DrawScope.drawScarf(center: Offset, r: Float, glyph: ShapeGlyph, ink: Color, ow: Float) {
    if (glyph == ShapeGlyph.WATERY) return
    val tall = bottomFactor(glyph) >= 0.60f
    val halfW = halfWidthFactor(glyph) * r * 0.84f
    val bandH = r * 0.13f
    val y = center.y + bottomFactor(glyph) * r * 0.80f
    val orange = PoopColors.Light.primary
    val orangeDark = orange.mix(SHADE, 0.20f)
    val stroke = Stroke(width = ow * 0.85f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    // 飘带（先画，压在围巾圈下面）
    val tail = Path().apply {
        moveTo(center.x + halfW * 0.66f, y + bandH * 0.2f)
        cubicTo(
            center.x + halfW * 0.96f, y + bandH * 1.30f,
            center.x + halfW * 1.16f, y + bandH * 0.35f,
            center.x + halfW * 1.32f, y + bandH * 1.05f,
        )
        lineTo(center.x + halfW * 1.22f, y + bandH * 2.05f)
        cubicTo(
            center.x + halfW * 1.06f, y + bandH * 1.35f,
            center.x + halfW * 0.90f, y + bandH * 2.10f,
            center.x + halfW * 0.68f, y + bandH * 1.15f,
        )
        close()
    }
    drawPath(path = tail, color = orangeDark)
    drawPath(path = tail, color = ink, style = stroke)
    if (!tall) return
    // 围巾圈（绕在下腹部，不挡表情）
    val band = Path().apply {
        moveTo(center.x - halfW, y + bandH * 0.10f)
        cubicTo(center.x - halfW * 0.4f, y - bandH * 0.55f, center.x + halfW * 0.4f, y - bandH * 0.55f, center.x + halfW, y + bandH * 0.10f)
        cubicTo(center.x + halfW * 0.6f, y + bandH * 0.95f, center.x - halfW * 0.6f, y + bandH * 0.95f, center.x - halfW, y + bandH * 0.10f)
        close()
    }
    drawPath(
        path = band,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(0f to orange.mix(Color.White, 0.32f), 1f to orangeDark),
            startY = y - bandH * 0.6f,
            endY = y + bandH * 1.0f,
        ),
    )
    drawPath(path = band, color = ink, style = stroke)
}

/** 费力 / 很费力 → 运动头带（白底橙条 / 橙底白条）。 */
private fun DrawScope.drawHeadband(center: Offset, r: Float, glyph: ShapeGlyph, ink: Color, ow: Float, hot: Boolean) {
    if (topFactor(glyph) > -0.40f) return
    val y = center.y + topFactor(glyph) * 0.60f * r
    val halfW = r * 0.74f
    val h = r * 0.17f
    val base = if (hot) PoopColors.Light.primary else Color.White
    val stripe = if (hot) Color.White else PoopColors.Light.primary
    val band = Path().apply {
        moveTo(center.x - halfW, y)
        cubicTo(center.x - halfW * 0.5f, y - h * 0.55f, center.x + halfW * 0.5f, y - h * 0.55f, center.x + halfW, y)
        lineTo(center.x + halfW, y + h)
        cubicTo(center.x + halfW * 0.5f, y + h * 0.45f, center.x - halfW * 0.5f, y + h * 0.45f, center.x - halfW, y + h)
        close()
    }
    drawPath(path = band, color = base)
    drawPath(path = band, color = ink, style = Stroke(width = ow * 0.85f, join = StrokeJoin.Round))
    val mid = Path().apply {
        moveTo(center.x - halfW * 0.9f, y + h * 0.52f)
        cubicTo(center.x - halfW * 0.5f, y + h * 0.05f, center.x + halfW * 0.5f, y + h * 0.05f, center.x + halfW * 0.9f, y + h * 0.52f)
    }
    drawPath(path = mid, color = stripe, style = Stroke(width = r * 0.055f, cap = StrokeCap.Round))
    // 头带小结（右侧两片小尾巴）
    val knot = Offset(center.x + halfW, y + h * 0.4f)
    listOf(-18f, 18f).forEach { deg ->
        rotate(degrees = deg, pivot = knot) {
            drawRoundRect(
                color = base,
                topLeft = Offset(knot.x, knot.y - r * 0.04f),
                size = Size(r * 0.26f, r * 0.09f),
                cornerRadius = CornerRadius(r * 0.045f, r * 0.045f),
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(knot.x, knot.y - r * 0.04f),
                size = Size(r * 0.26f, r * 0.09f),
                cornerRadius = CornerRadius(r * 0.045f, r * 0.045f),
                style = Stroke(width = ow * 0.7f),
            )
        }
    }
}

/** 很费力 → 左右手各举一只小哑铃。 */
private fun DrawScope.drawDumbbells(glyph: ShapeGlyph, center: Offset, r: Float, ink: Color, ow: Float) {
    if (glyph == ShapeGlyph.WATERY) return
    val halfW = halfWidthFactor(glyph)
    val armY = center.y + ((topFactor(glyph) + bottomFactor(glyph)) * 0.5f + 0.20f) * r
    listOf(-1f, 1f).forEach { sideSign ->
        val c = Offset(center.x + sideSign * r * (halfW + 0.30f), armY + r * 0.02f)
        rotate(degrees = sideSign * 26f, pivot = c) {
            drawRoundRect(
                color = ArtColors.steel,
                topLeft = Offset(c.x - r * 0.17f, c.y - r * 0.035f),
                size = Size(r * 0.34f, r * 0.07f),
                cornerRadius = CornerRadius(r * 0.035f, r * 0.035f),
            )
            listOf(-1f, 1f).forEach { endSign ->
                val tl = Offset(c.x + endSign * r * 0.13f - r * 0.055f, c.y - r * 0.125f)
                val sz = Size(r * 0.11f, r * 0.25f)
                drawRoundRect(color = ArtColors.steel, topLeft = tl, size = sz, cornerRadius = CornerRadius(r * 0.04f, r * 0.04f))
                drawRoundRect(color = Color.White.copy(alpha = 0.28f), topLeft = Offset(tl.x + r * 0.02f, tl.y + r * 0.03f), size = Size(r * 0.03f, r * 0.15f), cornerRadius = CornerRadius(r * 0.015f, r * 0.015f))
                drawRoundRect(color = ink, topLeft = tl, size = sz, cornerRadius = CornerRadius(r * 0.04f, r * 0.04f), style = Stroke(width = ow * 0.6f))
            }
        }
    }
}

/** 满足 → 举起小手竖大拇指。 */
private fun DrawScope.drawThumbsUp(center: Offset, r: Float, glyph: ShapeGlyph, tint: Color, ink: Color, ow: Float) {
    if (glyph == ShapeGlyph.WATERY) return
    val halfW = halfWidthFactor(glyph)
    val base = Offset(center.x + r * (halfW + 0.02f), center.y + r * 0.18f)
    val hand = Offset(center.x + r * (halfW + 0.34f), center.y - r * 0.22f)
    val mid = Offset((base.x + hand.x) / 2f, (base.y + hand.y) / 2f)
    val stroke = Stroke(width = ow * 0.85f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    rotate(degrees = -42f, pivot = mid) {
        val arm = ovalPath(mid, r * 0.27f, r * 0.12f)
        fillBall(arm, mid, r * 0.27f, tint)
        drawPath(path = arm, color = ink, style = stroke)
    }
    // 竖起的拇指
    rotate(degrees = 8f, pivot = hand) {
        val thumbCenter = Offset(hand.x - r * 0.02f, hand.y - r * 0.17f)
        val thumb = ovalPath(thumbCenter, r * 0.075f, r * 0.12f)
        fillBall(thumb, thumbCenter, r * 0.12f, tint.mix(Color.White, 0.10f))
        drawPath(path = thumb, color = ink, style = stroke)
    }
    val palm = ovalPath(hand, r * 0.16f, r * 0.15f)
    fillBall(palm, hand, r * 0.16f, tint)
    drawPath(path = palm, color = ink, style = stroke)
}

/** 没什么特别（平静）→ 头顶冒出一片小嫩芽。 */
private fun DrawScope.drawSprout(center: Offset, r: Float, glyph: ShapeGlyph, ink: Color, ow: Float) {
    val base = if (glyph == ShapeGlyph.SMOOTH) {
        Offset(center.x + r * 0.17f, center.y - r * 0.98f)
    } else {
        Offset(center.x - r * 0.02f, center.y + topFactor(glyph) * r + r * 0.04f)
    }
    val top = Offset(base.x + r * 0.10f, base.y - r * 0.36f)
    val stem = Path().apply {
        moveTo(base.x, base.y)
        cubicTo(base.x - r * 0.05f, base.y - r * 0.14f, top.x - r * 0.04f, top.y + r * 0.08f, top.x, top.y)
    }
    drawPath(path = stem, color = ArtColors.leaf.mix(SHADE, 0.25f), style = Stroke(width = r * 0.055f, cap = StrokeCap.Round))
    val stroke = Stroke(width = ow * 0.65f, join = StrokeJoin.Round)
    listOf(-1f, 1f).forEach { sideSign ->
        val leafCenter = Offset(top.x + sideSign * r * 0.15f, top.y - r * 0.02f)
        rotate(degrees = sideSign * 26f, pivot = top) {
            val leaf = ovalPath(leafCenter, r * 0.15f, r * 0.085f)
            fillBall(leaf, leafCenter, r * 0.15f, ArtColors.leaf)
            drawPath(path = leaf, color = ink, style = stroke)
        }
    }
}

/** 没拉干净 → 怀里抱一卷卫生纸。 */
private fun DrawScope.drawTissueRoll(center: Offset, r: Float, glyph: ShapeGlyph, ink: Color, ow: Float) {
    if (glyph == ShapeGlyph.WATERY) return
    val c = Offset(center.x - r * 0.60f, center.y + r * 0.42f)
    val rr = r * 0.22f
    val stroke = Stroke(width = ow * 0.8f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    // 垂下的纸巾
    val sheet = Path().apply {
        moveTo(c.x - rr * 0.55f, c.y + rr * 0.45f)
        lineTo(c.x + rr * 0.55f, c.y + rr * 0.45f)
        lineTo(c.x + rr * 0.75f, c.y + rr * 2.35f)
        lineTo(c.x + rr * 0.20f, c.y + rr * 2.05f)
        lineTo(c.x - rr * 0.25f, c.y + rr * 2.45f)
        lineTo(c.x - rr * 0.10f, c.y + rr * 1.3f)
        close()
    }
    drawPath(path = sheet, color = Color.White)
    drawPath(path = sheet, color = ink, style = stroke)
    // 纸卷主体（左侧带厚度的短圆柱）
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(c.x - rr, c.y - rr * 0.75f),
        size = Size(rr * 2f, rr * 1.5f),
        cornerRadius = CornerRadius(rr * 0.5f, rr * 0.5f),
    )
    drawRoundRect(
        color = ink,
        topLeft = Offset(c.x - rr, c.y - rr * 0.75f),
        size = Size(rr * 2f, rr * 1.5f),
        cornerRadius = CornerRadius(rr * 0.5f, rr * 0.5f),
        style = stroke,
    )
    // 卷芯
    drawCircle(color = PoopColors.Light.decorRing, radius = rr * 0.34f, center = c)
    drawCircle(color = ink, radius = rr * 0.34f, center = c, style = Stroke(width = ow * 0.6f))
    drawCircle(color = ink.copy(alpha = 0.35f), radius = rr * 0.14f, center = c)
}

/** 腹部不适 → 额头退热贴 + 怀里抱暖水袋。 */
private fun DrawScope.drawCoolingPatch(center: Offset, r: Float, glyph: ShapeGlyph, ink: Color, ow: Float) {
    val y = center.y + (topFactor(glyph) * 0.55f).coerceIn(-0.60f, -0.34f) * r
    val c = Offset(center.x + r * 0.06f, y)
    rotate(degrees = 8f, pivot = c) {
        val w = r * 0.46f
        val h = r * 0.23f
        val tl = Offset(c.x - w / 2f, c.y - h / 2f)
        val radius = CornerRadius(h * 0.38f, h * 0.38f)
        drawRoundRect(color = ArtColors.ice, topLeft = tl, size = Size(w, h), cornerRadius = radius)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = tl,
            size = Size(w, h * 0.42f),
            cornerRadius = radius,
        )
        drawRoundRect(color = ink, topLeft = tl, size = Size(w, h), cornerRadius = radius, style = Stroke(width = ow * 0.75f))
        repeat(3) { index ->
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = r * 0.028f,
                center = Offset(tl.x + w * (0.26f + index * 0.24f), c.y + h * 0.12f),
            )
        }
    }
}

private fun DrawScope.drawHotWaterBag(glyph: ShapeGlyph, center: Offset, r: Float, ink: Color, ow: Float) {
    val c = Offset(center.x + r * 0.02f, center.y + (bottomFactor(glyph) * 0.84f).coerceAtLeast(0.54f) * r)
    val w = r * 0.42f
    val h = r * 0.33f
    val stroke = Stroke(width = ow * 0.8f, join = StrokeJoin.Round)
    // 袋口
    drawRoundRect(
        color = ArtColors.blush.mix(SHADE, 0.15f),
        topLeft = Offset(c.x - w * 0.18f, c.y - h * 0.72f),
        size = Size(w * 0.36f, h * 0.36f),
        cornerRadius = CornerRadius(r * 0.05f, r * 0.05f),
    )
    drawRoundRect(
        color = ink,
        topLeft = Offset(c.x - w * 0.18f, c.y - h * 0.72f),
        size = Size(w * 0.36f, h * 0.36f),
        cornerRadius = CornerRadius(r * 0.05f, r * 0.05f),
        style = stroke,
    )
    // 袋身
    val tl = Offset(c.x - w / 2f, c.y - h * 0.5f)
    val radius = CornerRadius(h * 0.45f, h * 0.45f)
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = arrayOf(0f to ArtColors.blush.mix(Color.White, 0.40f), 1f to ArtColors.blush.mix(SHADE, 0.22f)),
            start = tl,
            end = Offset(tl.x + w, tl.y + h),
        ),
        topLeft = tl,
        size = Size(w, h),
        cornerRadius = radius,
    )
    drawRoundRect(color = ink, topLeft = tl, size = Size(w, h), cornerRadius = radius, style = stroke)
    // 袋身小爱心
    val hx = c.x
    val hy = c.y + h * 0.05f
    drawCircle(color = Color.White.copy(alpha = 0.88f), radius = r * 0.055f, center = Offset(hx - r * 0.045f, hy - r * 0.02f))
    drawCircle(color = Color.White.copy(alpha = 0.88f), radius = r * 0.055f, center = Offset(hx + r * 0.045f, hy - r * 0.02f))
    val heartTip = Path().apply {
        moveTo(hx - r * 0.095f, hy + r * 0.02f)
        lineTo(hx, hy + r * 0.12f)
        lineTo(hx + r * 0.095f, hy + r * 0.02f)
        close()
    }
    drawPath(path = heartTip, color = Color.White.copy(alpha = 0.88f))
}
