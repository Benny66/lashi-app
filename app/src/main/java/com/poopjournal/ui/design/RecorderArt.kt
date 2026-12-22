package com.poopjournal.ui.design

import com.poopjournal.domain.Effect
import com.poopjournal.domain.Expression
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.RenderSpec
import com.poopjournal.domain.Shape

/**
 * 记录器画法映射（design.md D6，纯 Kotlin：**不得** import `android.*` / `androidx.*`）。
 *
 * 把 `RenderSpec` 翻译成「画哪个轮廓 / 哪个表情 / 哪些道具」，供 `PoopCanvas` 绘制、
 * 供 `RecorderArtTest`（批次 3）在 JVM 单测里断言映射完整性。
 */
enum class ShapeGlyph {
    /** 1 硬球粒：一簇小球。 */
    LUMPS,

    /** 2 结块：凹凸香肠。 */
    LUMPY,

    /** 3 裂纹：光滑体 + 表面裂纹。 */
    CRACKED,

    /** 4 光滑：三层卷曲（默认形态）。 */
    SMOOTH,

    /** 5 软团：扁平双团。 */
    SOFT_BLOB,

    /** 6 糊状：宽摊 + 碎点。 */
    MUSHY,

    /** 7 水样：水洼 + 飞溅滴。 */
    WATERY,

    /** 未选形状：虚线引导占位。 */
    PLACEHOLDER,
}

/** 9 种表情画法（D6 表情表）。 */
enum class ExpressionGlyph {
    LAUGH_OPEN,
    GRIN_ARC,
    SMILE_ARC,
    SOFT_LINE,
    CALM_DOT,
    TENSE_BROWS,
    UNEASY_WAVE,
    FROWN_ARC,
    EYES_SHUT,
}

/** 顺畅度道具几何（D6 顺畅度表；`VIBRATE_ONCE` 走系统震动，无画法）。 */
enum class ArtProp {
    FLOAT_ARCS,
    STAR_TRIO,
    BOUNCE_ARC,
    TENSE_LINES,
    SWEAT_SMALL,
    SWEAT_LARGE,
    SHAKE_LINES,
}

object RecorderArt {

    /** 形状 → 轮廓画法（`null` = 未选 → 占位）。 */
    fun glyphFor(shape: Shape?): ShapeGlyph = when (shape) {
        null -> ShapeGlyph.PLACEHOLDER
        Shape.HARD_LUMPS -> ShapeGlyph.LUMPS
        Shape.LUMPY -> ShapeGlyph.LUMPY
        Shape.CRACKED -> ShapeGlyph.CRACKED
        Shape.SMOOTH -> ShapeGlyph.SMOOTH
        Shape.SOFT_BLOB -> ShapeGlyph.SOFT_BLOB
        Shape.MUSHY -> ShapeGlyph.MUSHY
        Shape.WATERY -> ShapeGlyph.WATERY
    }

    /** 渲染规格 → 轮廓画法（占位优先，与 `Render.spec` 的 `placeholder` 一致）。 */
    fun glyphOf(spec: RenderSpec): ShapeGlyph =
        if (spec.placeholder) ShapeGlyph.PLACEHOLDER else glyphFor(spec.shapeKey)

    /** 表情 → 画法（9 档全覆盖）。 */
    fun expressionGlyph(expression: Expression): ExpressionGlyph = when (expression) {
        Expression.LAUGH -> ExpressionGlyph.LAUGH_OPEN
        Expression.GRIN -> ExpressionGlyph.GRIN_ARC
        Expression.SMILE -> ExpressionGlyph.SMILE_ARC
        Expression.SOFT_SMILE -> ExpressionGlyph.SOFT_LINE
        Expression.CALM -> ExpressionGlyph.CALM_DOT
        Expression.TENSE -> ExpressionGlyph.TENSE_BROWS
        Expression.UNEASY -> ExpressionGlyph.UNEASY_WAVE
        Expression.FROWN -> ExpressionGlyph.FROWN_ARC
        Expression.EYES_SHUT -> ExpressionGlyph.EYES_SHUT
    }

    /** 单个 `Effect` → 道具画法（`VIBRATE_ONCE` 无视觉道具，返回 null）。 */
    fun propFor(effect: Effect): ArtProp? = when (effect) {
        Effect.FLOAT_UP -> ArtProp.FLOAT_ARCS
        Effect.ELASTIC_SCALE -> ArtProp.STAR_TRIO
        Effect.LIGHT_BOUNCE -> ArtProp.BOUNCE_ARC
        Effect.TENSE -> ArtProp.TENSE_LINES
        Effect.SWEAT_DROP_SMALL -> ArtProp.SWEAT_SMALL
        Effect.SWEAT_DROP_LARGE -> ArtProp.SWEAT_LARGE
        Effect.SHAKE_ONCE -> ArtProp.SHAKE_LINES
        Effect.SHAKE_THREE -> ArtProp.SHAKE_LINES
        Effect.VIBRATE_ONCE -> null
    }

    /** 4 个顺畅度各自的道具列表（非空）。 */
    fun propsOf(effects: List<Effect>): List<ArtProp> = effects.mapNotNull { propFor(it) }

    /**
     * `REDUCED` / `DEGRADED` 档：道具**静态呈现**（不位移、不缩放，保留造型）。
     *
     * 返回 true 时 `PoopCanvas` 的位移 / 缩放因子全部归零。
     */
    fun isStaticArt(tier: MotionTier): Boolean = tier != MotionTier.FULL
}
