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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Effect
import com.poopjournal.domain.Motion
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.Render
import com.poopjournal.domain.RenderSpec
import com.poopjournal.domain.Shape
import com.poopjournal.ui.art.PupuSpriteSet
import com.poopjournal.ui.art.drawPupuCharacter
import com.poopjournal.ui.art.rememberPupuBodySprite
import com.poopjournal.ui.art.rememberPupuSprites
import com.poopjournal.ui.design.ArtColors
import com.poopjournal.ui.design.ArtProp
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PupuAnchors
import com.poopjournal.ui.design.PupuArtMap
import com.poopjournal.ui.design.PupuBlink
import com.poopjournal.ui.design.PupuLife
import com.poopjournal.ui.design.PupuPose
import com.poopjournal.ui.design.PupuSlot
import com.poopjournal.ui.design.SelectCue
import com.poopjournal.ui.design.PoopColors
import com.poopjournal.ui.design.PoopMotion
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PoopStroke
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.RecorderArt
import com.poopjournal.ui.design.ShapeGlyph
import com.poopjournal.ui.design.ShapePalette
import kotlin.math.roundToInt

/**
 * 中心主体（IP「噗噗」）：主体与叠层全部为贴图（`res/drawable-nodpi/pupu_*.webp` 80 张 WebP），
 * 由 `ui/art/PupuSprites.kt` 按 `PupuAnchors` 锚点叠放；Canvas 只保留占位、舞台装饰与顺畅度动效。
 *
 * 绘制顺序（design.md D6）：① 地面阴影 → ②–⑦ 贴图叠层（身后彩虹 → 主体 → 表情脸层 → 顺畅度服饰
 * → 便后感受道具 → 异常特征贴纸）→ ⑧ 顺畅度动效（Canvas 线条 / 星星）。
 * `REDUCED` / `DEGRADED` 档：动效静态呈现（不位移、不缩放）。
 * 只读 `RenderSpec`，不写任何业务分支。
 */
@Composable
fun PoopCanvas(
    spec: RenderSpec,
    modifier: Modifier = Modifier,
    rotationDeg: Float = 0f,
    tier: MotionTier = MotionTier.FULL,
    dark: Boolean = isSystemInDarkTheme(),
    sprites: PupuSpriteSet? = null,
) {
    val colors = LocalPoopColors.current
    val measurer = rememberTextMeasurer()
    val params = remember(tier) { Motion.params(tier) }
    val still = RecorderArt.isStaticArt(tier)
    val latestSpec by rememberUpdatedState(spec)
    // pupu-blink + pupu-life：默认动效档用单帧时钟驱动眨眼、待机生命感与点选换装演出；
    // 静态档（REDUCED / DEGRADED）恒为睁眼 0f + 静止姿态。
    var blink by remember { mutableStateOf(0f) }
    var pose by remember { mutableStateOf(PupuPose()) }
    LaunchedEffect(still) {
        if (still) {
            blink = 0f
            pose = PupuPose()
            return@LaunchedEffect
        }
        var startNs = -1L
        var prevSpec: RenderSpec? = null
        var cue = SelectCue.NONE
        var cueStartMs = 0L
        while (true) {
            withFrameNanos { now ->
                if (startNs < 0L) startNs = now
                val elapsed = (now - startNs) / 1_000_000L
                blink = PupuBlink.blinkAmount(elapsed)
                val cur = latestSpec
                val nextCue = PupuLife.cueOf(prevSpec, cur)
                if (nextCue != SelectCue.NONE) {
                    cue = nextCue
                    cueStartMs = elapsed
                }
                prevSpec = cur
                val cueElapsed = elapsed - cueStartMs
                if (cue != SelectCue.NONE && cueElapsed >= PupuLife.durationMs(cue)) {
                    cue = SelectCue.NONE
                }
                pose = if (cur.placeholder || RecorderArt.glyphOf(cur) == ShapeGlyph.PLACEHOLDER) {
                    PupuPose()
                } else {
                    PupuLife.poseAt(elapsed, cue, cueElapsed)
                }
            }
        }
    }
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
    val resolvedSprites = sprites ?: rememberPupuSprites(spec)

    Canvas(modifier = modifier.aspectRatio(1f)) {
        val side = minOf(size.width, size.height)
        val center = Offset(size.width / 2f, size.height / 2f)
        // 地面阴影不随拖拽/旋入/歪头旋转，始终贴在主体正下方
        if (glyph != ShapeGlyph.PLACEHOLDER && resolvedSprites != null) {
            drawGroundShadow(center, side)
        }
        rotate(degrees = rotationDeg + pose.spinDeg + pose.tiltDeg, pivot = center) {
            if (glyph == ShapeGlyph.PLACEHOLDER || resolvedSprites == null) {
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
                val bodyCenter = Offset(
                    center.x + shakeX + pose.dxDp.dp.toPx(),
                    center.y + floatY + bounceY + pose.dyDp.dp.toPx(),
                )
                drawCharacter(
                    spec = spec,
                    sprites = resolvedSprites,
                    center = bodyCenter,
                    side = side,
                    ink = colors.ink,
                    pulse = pulse,
                    still = still,
                    dark = dark,
                    blink = blink,
                    bg = colors.bg,
                    pose = pose,
                    tintColor = ShapePalette.of(spec.tint, dark),
                    drawShadow = false,
                )
            }
        }
    }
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
    val sprites = rememberPupuSprites(spec)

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
            sprites = sprites,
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
 * 形状缩略图（记录卡 / 回收站 / 时间线，32–36dp）：直接缩放主体贴图（`pupu_body_<shape>_<tone>`），
 * 保证「列表里的小图形 = 记录器里的噗噗」；不画表情与道具。
 */
@Composable
fun ShapeThumb(
    shape: Shape,
    tone: ColorTone,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    val sprite = rememberPupuBodySprite(RecorderArt.glyphFor(shape), tone)
    Canvas(modifier = modifier.size(size)) {
        val side = minOf(this.size.width, this.size.height)
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        if (sprite != null) {
            val px = side.roundToInt().coerceAtLeast(1)
            drawImage(
                image = sprite,
                dstOffset = IntOffset(
                    (center.x - side / 2f).roundToInt(),
                    (center.y - side / 2f).roundToInt(),
                ),
                dstSize = IntSize(px, px),
                filterQuality = FilterQuality.High,
            )
        }
    }
}

// ----------------------------------------------------------------- 分享图

/**
 * 分享竖图用：在一个 `DrawScope` 里把一条记录的中心主体静态呈现出来（与记录器**同一套贴图叠层**：
 * 同样的 7 形状主体、8 色调、9 表情脸层、顺畅度服饰、感受道具与异常贴纸）。
 *
 * 与 `PoopCanvas` 的差异：不做动画（`pulse = 0`，动效静态造型），不画占位符；`side` 是主体盒边长（px），
 * `center` 是主体盒中心（px）。贴图由调用方通过 [com.poopjournal.ui.art.loadPupuSprites] 装好传入。
 */
fun DrawScope.drawSharePoop(
    spec: RenderSpec,
    sprites: PupuSpriteSet?,
    center: Offset,
    side: Float,
) {
    if (sprites == null) return
    drawCharacter(
        spec = spec,
        sprites = sprites,
        center = center,
        side = side,
        ink = ArtColors.subjectInk,
        pulse = 0f,
        still = true,
        dark = false,
        blink = 0f,
        pose = PupuPose(),
    )
}

// ----------------------------------------------------------------- IP 换装角色（噗噗）

/**
 * 完整角色（IP「噗噗」）：① 地面阴影 → ②–⑦ 贴图叠层（身后彩虹 → 主体 → 表情 → 服饰 → 道具 → 异常贴纸）
 * → ⑧ 顺畅度动效（Canvas）。
 *
 * 同一条记录换形状 = 变身形，换颜色 = 换配色，换顺畅度 = 换服饰，换感受 = 换表情与道具，
 * 每点一下都像给噗噗换了一套行头。
 */
internal fun DrawScope.drawCharacter(
    spec: RenderSpec,
    sprites: PupuSpriteSet,
    center: Offset,
    side: Float,
    ink: Color,
    pulse: Float,
    still: Boolean,
    dark: Boolean,
    blink: Float = 0f,
    bg: Color = Color.Transparent,
    pose: PupuPose = PupuPose(),
    tintColor: Color = Color.Transparent,
    drawShadow: Boolean = true,
) {
    val faceInk = if (spec.tint != null) ShapePalette.inkFor(spec.tint, dark) else ink

    // ① 地面阴影（贴图主体底边约在 768 画布的 92% 处，对应主体盒中心下方约 0.42·side；记录器里由外层先画，不随旋转）
    if (drawShadow) drawGroundShadow(center, side)
    // ①·5 换颜色演出：以主体为中心扩散的新色圆环（从身后向外扩散并淡出）
    if (!still && pose.cue == SelectCue.COLOR && pose.ring in 0f..1f) {
        val ringRadius = side * (0.30f + 0.26f * pose.ring)
        drawCircle(
            color = tintColor.copy(alpha = 0.70f * (1f - pose.ring)),
            radius = ringRadius,
            center = center,
            style = Stroke(width = side * 0.05f * (1f - 0.45f * pose.ring), cap = StrokeCap.Round),
        )
    }
    // ②–⑦ 贴图叠层（待机 / 换装演出的缩放以主体中心为轴，覆盖主体 + 眨眼 + 服饰 + 道具）
    if (pose.scaleX != 1f || pose.scaleY != 1f) {
        scale(scaleX = pose.scaleX, scaleY = pose.scaleY, pivot = center) {
            drawPupuCharacter(sprites = sprites, center = center, side = side)
            // ⑦·5 眨眼闭眼帧：仅在双眼椭圆内用主体同色恢复皮肤，再画 faceInk 闭眼弧线（不动嘴型 / 腮红 / 服饰 / 道具）
            if (!still && blink >= PupuBlink.CLOSED_THRESHOLD) {
                drawBlinkLids(spec = spec, sprites = sprites, center = center, side = side, ink = faceInk, bg = bg)
            }
        }
    } else {
        drawPupuCharacter(sprites = sprites, center = center, side = side)
        if (!still && blink >= PupuBlink.CLOSED_THRESHOLD) {
            drawBlinkLids(spec = spec, sprites = sprites, center = center, side = side, ink = faceInk, bg = bg)
        }
    }
    // ⑧ 顺畅度动效（仍是 Canvas 线条 / 星星，围绕画布内切圆分布）
    drawEffects(
        effects = spec.effects,
        center = center,
        r = side * 0.30f,
        side = side,
        ink = faceInk,
        dot = PoopColors.Light.decorDot,
        pulse = pulse,
        still = still,
    )
}

/**
 * 眨眼闭眼帧（pupu-blink）：对 [PupuBlink.eyesFor] 给出的每只眼椭圆：
 * ① 在椭圆裁剪区内重绘主体贴图还原皮肤（`bodyAlpha < 1` 的淡态再叠 `bg` @ `1 - bodyAlpha` 还原淡态）；
 * ② 绘制一条圆头描边的闭眼弧线（颜色 = 当前 `faceInk`）。
 * `LAUGH` / `EYES_SHUT` 返回空列表，不叠加任何遮罩。
 */
private fun DrawScope.drawBlinkLids(
    spec: RenderSpec,
    sprites: PupuSpriteSet,
    center: Offset,
    side: Float,
    ink: Color,
    bg: Color,
) {
    val anchor = PupuAnchors.anchor(sprites.shapeKey, PupuSlot.FACE)
    val eyes = PupuBlink.eyesFor(spec.expression, anchor)
    if (eyes.isEmpty()) return
    val unit = side / PupuArtMap.CANVAS
    val px = side.roundToInt().coerceAtLeast(1)
    val dstOffset = IntOffset((center.x - side / 2f).roundToInt(), (center.y - side / 2f).roundToInt())
    val dstSize = IntSize(px, px)
    eyes.forEach { eye ->
        val cx = center.x + eye.x * unit
        val cy = center.y + eye.y * unit
        val rx = eye.rx * unit
        val ry = eye.ry * unit
        val area = Path().apply { addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry)) }
        clipPath(area) {
            drawImage(
                image = sprites.body,
                dstOffset = dstOffset,
                dstSize = dstSize,
                alpha = 1f,
                filterQuality = FilterQuality.High,
            )
        }
        if (sprites.bodyAlpha < 1f) {
            drawOval(
                color = bg.copy(alpha = 1f - sprites.bodyAlpha),
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f),
            )
        }
        val w = rx * 1.35f
        val h = ry * 0.62f
        val lid = Path().apply {
            moveTo(cx - w / 2f, cy + ry * 0.12f)
            quadraticBezierTo(cx, cy + ry * 0.12f - h, cx + w / 2f, cy + ry * 0.12f)
        }
        drawPath(
            path = lid,
            color = ink,
            style = Stroke(
                width = (ry * 0.22f).coerceAtLeast(2.dp.toPx()),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** 地面椭圆阴影（180×18dp 比例的淡墨椭圆，中心在主体盒下方约 0.42·side）。 */
private fun DrawScope.drawGroundShadow(center: Offset, side: Float) {
    drawOval(
        color = ArtColors.subjectInk.copy(alpha = 0.10f),
        topLeft = Offset(center.x - side * 0.28f, center.y + side * 0.39f),
        size = Size(side * 0.56f, side * 0.06f),
    )
}
