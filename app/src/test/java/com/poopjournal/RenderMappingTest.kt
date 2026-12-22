package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Effect
import com.poopjournal.domain.Expression
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.Render
import com.poopjournal.domain.RenderInput
import com.poopjournal.domain.RenderSpec
import com.poopjournal.domain.Shape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderMappingTest {

    private fun spec(input: RenderInput, tier: MotionTier = MotionTier.FULL): RenderSpec = Render.spec(input, tier)

    @Test
    fun emptyInputIsPlaceholderWithQuestionMark() {
        val spec = spec(RenderInput())
        assertTrue(spec.placeholder)
        assertNull(spec.shapeKey)
        assertNull(spec.tint)
        assertNull(spec.action)
        assertNull(spec.captionKey)
        assertTrue(spec.effects.isEmpty())
        assertEquals(Expression.CALM, spec.expression)
        assertEquals("?", Render.PLACEHOLDER_GLYPH)
    }

    @Test
    fun shapeColorEaseMapToSubject() {
        val spec = spec(RenderInput(shape = Shape.SMOOTH, color = ColorTone.BROWN, ease = Ease.SMOOTH))
        assertFalse(spec.placeholder)
        assertEquals(Shape.SMOOTH, spec.shapeKey)
        assertEquals(ColorTone.BROWN, spec.tint)
        assertEquals(Ease.SMOOTH, spec.action)
        assertEquals(Expression.SOFT_SMILE, spec.expression)
        assertEquals(listOf(Effect.LIGHT_BOUNCE), spec.effects)
        assertNull(spec.captionKey)
    }

    @Test
    fun defaultExpressionFollowsEase() {
        assertEquals(Expression.GRIN, Render.defaultExpression(Ease.EASY))
        assertEquals(Expression.SOFT_SMILE, Render.defaultExpression(Ease.SMOOTH))
        assertEquals(Expression.FROWN, Render.defaultExpression(Ease.EFFORTFUL))
        assertEquals(Expression.EYES_SHUT, Render.defaultExpression(Ease.VERY_EFFORTFUL))
    }

    @Test
    fun effectsFollowEase() {
        assertEquals(listOf(Effect.FLOAT_UP, Effect.ELASTIC_SCALE), Render.effectsFor(Ease.EASY))
        assertEquals(listOf(Effect.LIGHT_BOUNCE), Render.effectsFor(Ease.SMOOTH))
        assertEquals(listOf(Effect.TENSE, Effect.SWEAT_DROP_SMALL, Effect.SHAKE_ONCE), Render.effectsFor(Ease.EFFORTFUL))
        assertEquals(
            listOf(Effect.TENSE, Effect.SWEAT_DROP_LARGE, Effect.SHAKE_THREE, Effect.VIBRATE_ONCE),
            Render.effectsFor(Ease.VERY_EFFORTFUL),
        )
        assertTrue(Render.effectsFor(null).isEmpty())
    }

    @Test
    fun feelingOverridesExpressionButNotAction() {
        val spec = spec(
            RenderInput(
                shape = Shape.LUMPY,
                color = ColorTone.GREEN,
                ease = Ease.EFFORTFUL,
                feeling = Feeling.SATISFIED,
            ),
        )
        assertEquals(Expression.SMILE, spec.expression)
        assertEquals(Ease.EFFORTFUL, spec.action)
        assertEquals(Render.effectsFor(Ease.EFFORTFUL), spec.effects)
        assertEquals(Copy.feelingLineKey(Feeling.SATISFIED), spec.captionKey)
        assertEquals("轻松了", Copy.byKey(spec.captionKey!!))
    }

    @Test
    fun captionOnlyAppearsWithFeeling() {
        val withEaseOnly = spec(RenderInput(shape = Shape.SMOOTH, ease = Ease.EASY))
        assertNull(withEaseOnly.captionKey)
        val withFeeling = spec(RenderInput(shape = Shape.SMOOTH, ease = Ease.EASY, feeling = Feeling.RELIEVED))
        assertEquals(Copy.feelingLineKey(Feeling.RELIEVED), withFeeling.captionKey)
        assertEquals("爽～", Copy.byKey(withFeeling.captionKey!!))
        assertEquals(Expression.LAUGH, withFeeling.expression)
    }

    @Test
    fun allFiveFeelingsHaveDistinctExpressions() {
        val expressions = Feeling.entries.map { Render.expressionFor(it) }
        assertEquals(Feeling.entries.size, expressions.toSet().size)
        Feeling.entries.forEach { feeling ->
            val spec = spec(RenderInput(shape = Shape.SMOOTH, ease = Ease.SMOOTH, feeling = feeling))
            assertEquals(Render.expressionFor(feeling), spec.expression)
            assertEquals(Ease.SMOOTH, spec.action)
        }
    }

    @Test
    fun markerDecorationsNormalizedForRender() {
        val spec = spec(RenderInput(shape = Shape.SMOOTH, markers = setOf(Marker.NONE, Marker.BLOOD)))
        assertEquals(setOf(Marker.NONE), spec.markerDecorations)
        val decorated = spec(RenderInput(shape = Shape.SMOOTH, markers = setOf(Marker.OILY, Marker.MUCUS)))
        assertEquals(listOf(Marker.MUCUS, Marker.OILY), decorated.markerDecorations.toList())
    }

    @Test
    fun durationsComeFromMotionTable() {
        val full = spec(RenderInput(shape = Shape.SMOOTH))
        assertEquals(280, full.durations.shapeMs)
        assertEquals(240, full.durations.colorMs)
        assertEquals(360, full.durations.easeMs)
        assertEquals(140, full.durations.selectMs)
        assertFalse(full.durations.crossFade)

        val reduced = spec(RenderInput(shape = Shape.SMOOTH), MotionTier.REDUCED)
        assertEquals(120, reduced.durations.shapeMs)
        assertEquals(0, reduced.durations.colorMs)
        assertEquals(0, reduced.durations.easeMs)
        assertEquals(0, reduced.durations.selectMs)
        assertTrue(reduced.durations.crossFade)
    }
}
