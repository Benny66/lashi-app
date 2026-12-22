package com.poopjournal.domain

/** 表情（5 感受 + 4 顺畅度默认，互不覆盖）。 */
enum class Expression {
    LAUGH,
    GRIN,
    SMILE,
    SOFT_SMILE,
    CALM,
    TENSE,
    UNEASY,
    FROWN,
    EYES_SHUT,
}

/** 顺畅度控制的动作 / 伴生特效。 */
enum class Effect {
    FLOAT_UP,
    ELASTIC_SCALE,
    LIGHT_BOUNCE,
    TENSE,
    SWEAT_DROP_SMALL,
    SWEAT_DROP_LARGE,
    SHAKE_ONCE,
    SHAKE_THREE,
    VIBRATE_ONCE,
}

/** 渲染用时长期（取自 `Motion.params(tier)`，UI 不得自带魔数）。 */
data class RenderDurations(
    val shapeMs: Int,
    val colorMs: Int,
    val easeMs: Int,
    val selectMs: Int,
    val crossFade: Boolean,
)

/** 中心主体渲染规格：UI 只按它画，不写业务分支。 */
data class RenderSpec(
    val placeholder: Boolean,
    val shapeKey: Shape?,
    val tint: ColorTone?,
    val action: Ease?,
    val expression: Expression,
    val effects: List<Effect>,
    val captionKey: String?,
    val markerDecorations: Set<Marker>,
    val durations: RenderDurations,
)

/** `renderSpec` 的输入（批次 3 的 `RecorderState` 投影成它再取规格）。 */
data class RenderInput(
    val shape: Shape? = null,
    val color: ColorTone? = null,
    val ease: Ease? = null,
    val feeling: Feeling? = null,
    val markers: Set<Marker> = emptySet(),
)

/**
 * 状态 → 渲染映射（纯函数）。
 *
 * 优先级：`expression = feeling ?: ease 默认表情`；`action / effects = ease`；两者互不覆盖。
 * 未选形状为虚线轮廓占位 + 居中「?」；未选便后感受时不显示台词。
 */
object Render {

    /** 未选形状时占位符。 */
    const val PLACEHOLDER_GLYPH: String = "?"

    fun spec(input: RenderInput, tier: MotionTier = MotionTier.FULL): RenderSpec {
        val params = Motion.params(tier)
        val placeholder = input.shape == null
        val expression = when {
            input.feeling != null -> expressionFor(input.feeling)
            input.ease != null -> defaultExpression(input.ease)
            else -> Expression.CALM
        }
        return RenderSpec(
            placeholder = placeholder,
            shapeKey = input.shape,
            tint = input.color,
            action = input.ease,
            expression = expression,
            effects = effectsFor(input.ease),
            captionKey = input.feeling?.let { Copy.feelingLineKey(it) },
            markerDecorations = Validate.normalizeMarkers(input.markers),
            durations = RenderDurations(
                shapeMs = params.shapeMorphMs,
                colorMs = params.colorMs,
                easeMs = params.easeMs,
                selectMs = params.selectFeedbackMs,
                crossFade = params.shapeMorphCrossFade,
            ),
        )
    }

    /** 顺畅度默认表情：轻松 → 笑、顺畅 → 微笑、费力 → 皱眉、很费力 → 紧闭眼。 */
    fun defaultExpression(ease: Ease): Expression = when (ease) {
        Ease.EASY -> Expression.GRIN
        Ease.SMOOTH -> Expression.SOFT_SMILE
        Ease.EFFORTFUL -> Expression.FROWN
        Ease.VERY_EFFORTFUL -> Expression.EYES_SHUT
    }

    /** 便后感受表情（覆盖顺畅度默认表情，但不改动作 / 特效）。 */
    fun expressionFor(feeling: Feeling): Expression = when (feeling) {
        Feeling.RELIEVED -> Expression.LAUGH
        Feeling.SATISFIED -> Expression.SMILE
        Feeling.NEUTRAL -> Expression.CALM
        Feeling.INCOMPLETE -> Expression.UNEASY
        Feeling.UNWELL -> Expression.TENSE
    }

    /** 顺畅度控制的动作与伴生特效（附录 B.4）。 */
    fun effectsFor(ease: Ease?): List<Effect> = when (ease) {
        null -> emptyList()
        Ease.EASY -> listOf(Effect.FLOAT_UP, Effect.ELASTIC_SCALE)
        Ease.SMOOTH -> listOf(Effect.LIGHT_BOUNCE)
        Ease.EFFORTFUL -> listOf(Effect.TENSE, Effect.SWEAT_DROP_SMALL, Effect.SHAKE_ONCE)
        Ease.VERY_EFFORTFUL ->
            listOf(Effect.TENSE, Effect.SWEAT_DROP_LARGE, Effect.SHAKE_THREE, Effect.VIBRATE_ONCE)
    }

    /** 便后感受台词键（未选感受为 null，不显示台词）。 */
    fun captionKeyFor(feeling: Feeling?): String? = feeling?.let { Copy.feelingLineKey(it) }
}
