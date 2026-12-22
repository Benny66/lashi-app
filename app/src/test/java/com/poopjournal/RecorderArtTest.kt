package com.poopjournal

import com.poopjournal.domain.Ease
import com.poopjournal.domain.Effect
import com.poopjournal.domain.Expression
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.Render
import com.poopjournal.domain.RenderInput
import com.poopjournal.domain.Shape
import com.poopjournal.ui.design.ArtProp
import com.poopjournal.ui.design.ExpressionGlyph
import com.poopjournal.ui.design.RecorderArt
import com.poopjournal.ui.design.ShapeGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** design.md D6 / D11：形状 / 表情 / 道具 / 占位的画法映射，以及降级档的「静态」标记。 */
class RecorderArtTest {

    @Test
    fun everyShapeHasItsOwnGlyph() {
        assertEquals(7, Shape.entries.size)
        val glyphs = Shape.entries.map { RecorderArt.glyphFor(it) }
        assertEquals("7 个形状必须各有画法", 7, glyphs.toSet().size)
        assertFalse(glyphs.contains(ShapeGlyph.PLACEHOLDER))
        assertEquals(ShapeGlyph.LUMPS, RecorderArt.glyphFor(Shape.HARD_LUMPS))
        assertEquals(ShapeGlyph.LUMPY, RecorderArt.glyphFor(Shape.LUMPY))
        assertEquals(ShapeGlyph.CRACKED, RecorderArt.glyphFor(Shape.CRACKED))
        assertEquals(ShapeGlyph.SMOOTH, RecorderArt.glyphFor(Shape.SMOOTH))
        assertEquals(ShapeGlyph.SOFT_BLOB, RecorderArt.glyphFor(Shape.SOFT_BLOB))
        assertEquals(ShapeGlyph.MUSHY, RecorderArt.glyphFor(Shape.MUSHY))
        assertEquals(ShapeGlyph.WATERY, RecorderArt.glyphFor(Shape.WATERY))
    }

    @Test
    fun unselectedShapeIsThePlaceholder() {
        assertEquals(ShapeGlyph.PLACEHOLDER, RecorderArt.glyphFor(null))
        val spec = Render.spec(RenderInput())
        assertTrue(spec.placeholder)
        assertEquals(ShapeGlyph.PLACEHOLDER, RecorderArt.glyphOf(spec))
    }

    @Test
    fun specGlyphFollowsTheSelectedShape() {
        val spec = Render.spec(RenderInput(shape = Shape.WATERY, color = null))
        assertFalse(spec.placeholder)
        assertEquals(ShapeGlyph.WATERY, RecorderArt.glyphOf(spec))
    }

    @Test
    fun everyExpressionHasADistinctGlyph() {
        assertEquals(9, Expression.entries.size)
        val glyphs = Expression.entries.map { RecorderArt.expressionGlyph(it) }
        assertEquals("9 个表情必须各有画法", 9, glyphs.toSet().size)
        assertEquals(ExpressionGlyph.LAUGH_OPEN, RecorderArt.expressionGlyph(Expression.LAUGH))
        assertEquals(ExpressionGlyph.EYES_SHUT, RecorderArt.expressionGlyph(Expression.EYES_SHUT))
    }

    @Test
    fun everyEaseBringsAtLeastOneProp() {
        Ease.entries.forEach { ease ->
            val props = RecorderArt.propsOf(Render.effectsFor(ease))
            assertTrue("$ease 的道具列表不得为空", props.isNotEmpty())
        }
        assertEquals(
            listOf(ArtProp.FLOAT_ARCS, ArtProp.STAR_TRIO),
            RecorderArt.propsOf(Render.effectsFor(Ease.EASY)),
        )
        assertEquals(listOf(ArtProp.BOUNCE_ARC), RecorderArt.propsOf(Render.effectsFor(Ease.SMOOTH)))
        assertEquals(
            listOf(ArtProp.TENSE_LINES, ArtProp.SWEAT_SMALL, ArtProp.SHAKE_LINES),
            RecorderArt.propsOf(Render.effectsFor(Ease.EFFORTFUL)),
        )
        assertEquals(
            listOf(ArtProp.TENSE_LINES, ArtProp.SWEAT_LARGE, ArtProp.SHAKE_LINES),
            RecorderArt.propsOf(Render.effectsFor(Ease.VERY_EFFORTFUL)),
        )
    }

    @Test
    fun vibrationHasNoVisualProp() {
        assertNull(RecorderArt.propFor(Effect.VIBRATE_ONCE))
        assertNotNull(RecorderArt.propFor(Effect.SWEAT_DROP_LARGE))
    }

    @Test
    fun reducedAndDegradedTiersAreStatic() {
        assertFalse("FULL 档必须有动效", RecorderArt.isStaticArt(MotionTier.FULL))
        assertTrue("REDUCED 档道具静态呈现", RecorderArt.isStaticArt(MotionTier.REDUCED))
        assertTrue("DEGRADED 档道具静态呈现", RecorderArt.isStaticArt(MotionTier.DEGRADED))
    }
}
