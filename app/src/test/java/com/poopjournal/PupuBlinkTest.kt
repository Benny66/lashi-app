package com.poopjournal

import com.poopjournal.domain.Expression
import com.poopjournal.ui.design.FaceAnchor
import com.poopjournal.ui.design.PupuAnchors
import com.poopjournal.ui.design.PupuBlink
import com.poopjournal.ui.design.PupuSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** pupu-blink：眨眼节拍（单眨 / 连眨 / 边界）与各表情眼位几何。 */
class PupuBlinkTest {

    @Test
    fun singleBlinkPeaksInMiddleOfWindow() {
        assertEquals(0f, PupuBlink.blinkAmount(0L), 1e-4f)
        assertEquals(1f, PupuBlink.blinkAmount(PupuBlink.DURATION_MS / 2), 1e-4f)
        assertEquals(0f, PupuBlink.blinkAmount(PupuBlink.DURATION_MS), 1e-4f)
        assertTrue(PupuBlink.blinkAmount(10L) > 0f)
        assertTrue(PupuBlink.isClosed(PupuBlink.blinkAmount(PupuBlink.DURATION_MS / 2)))
        assertFalse(PupuBlink.isClosed(0f))
    }

    @Test
    fun quietPartOfCycleDoesNotBlink() {
        assertEquals(0f, PupuBlink.blinkAmount(500L), 1e-4f)
        assertEquals(0f, PupuBlink.blinkAmount(PupuBlink.PERIOD_MS - 1), 1e-4f)
        assertEquals(0f, PupuBlink.blinkAmount(1234L), 1e-4f)
    }

    @Test
    fun everyThirdCycleHasSecondBlink() {
        // 第 1、2 个周期（索引 0、1）没有连眨
        assertEquals(0f, PupuBlink.blinkAmount(PupuBlink.DOUBLE_GAP_MS + PupuBlink.DURATION_MS / 2), 1e-4f)
        assertEquals(0f, PupuBlink.blinkAmount(PupuBlink.PERIOD_MS + PupuBlink.DOUBLE_GAP_MS + PupuBlink.DURATION_MS / 2), 1e-4f)
        // 第 3 个周期（索引 2）在 DOUBLE_GAP 之后再次闭眼
        val thirdCycleSecond = 2 * PupuBlink.PERIOD_MS + PupuBlink.DOUBLE_GAP_MS + PupuBlink.DURATION_MS / 2
        assertEquals(1f, PupuBlink.blinkAmount(thirdCycleSecond), 1e-4f)
        assertTrue(PupuBlink.isClosed(PupuBlink.blinkAmount(thirdCycleSecond)))
        // 第 3 个周期自身的首次眨眼仍在
        assertEquals(1f, PupuBlink.blinkAmount(2 * PupuBlink.PERIOD_MS + PupuBlink.DURATION_MS / 2), 1e-4f)
    }

    @Test
    fun amountStaysWithinUnitRangeAcrossTwoCycles() {
        for (t in 0L until PupuBlink.PERIOD_MS * PupuBlink.DOUBLE_EVERY + 50L step 7L) {
            val v = PupuBlink.blinkAmount(t)
            assertTrue("t=$t v=$v", v >= 0f && v <= 1f)
        }
        assertEquals(0f, PupuBlink.blinkAmount(-1L), 1e-4f)
    }

    @Test
    fun everyNonClosedExpressionHasTwoEyesMappedByAnchor() {
        val anchor = PupuAnchors.anchor("lumps", PupuSlot.FACE)
        val blinkable = listOf(
            Expression.SMILE, Expression.GRIN, Expression.CALM, Expression.FROWN,
            Expression.SOFT_SMILE, Expression.TENSE, Expression.UNEASY,
        )
        blinkable.forEach { expr ->
            val eyes = PupuBlink.eyesFor(expr, anchor)
            assertEquals("$expr 应有双眼", 2, eyes.size)
            assertTrue("$expr 左眼应在右眼左侧", eyes[0].x < eyes[1].x)
            eyes.forEach { e ->
                assertTrue("$expr 眼半径应为正", e.rx > 20f && e.ry > 20f)
                assertTrue("$expr 眼位应落在主体画布内", e.x in -200f..200f && e.y in -200f..200f)
            }
        }
    }

    @Test
    fun alreadyClosedExpressionsAreExcluded() {
        val anchor = FaceAnchor(0f, 0f, 1f)
        assertTrue(PupuBlink.eyesFor(Expression.LAUGH, anchor).isEmpty())
        assertTrue(PupuBlink.eyesFor(Expression.EYES_SHUT, anchor).isEmpty())
    }

    @Test
    fun eyeGeometryFollowsFaceAnchorScaleAndOffset() {
        val a = FaceAnchor(10f, 20f, 0.5f)
        val eyes = PupuBlink.eyesFor(Expression.SMILE, a)
        val base = PupuBlink.eyesFor(Expression.SMILE, FaceAnchor(0f, 0f, 1f))
        assertEquals(base.size, eyes.size)
        base.indices.forEach { i ->
            assertEquals(10f + (base[i].x - 0f) * 0.5f, eyes[i].x, 1e-3f)
            assertEquals(20f + (base[i].y - 0f) * 0.5f, eyes[i].y, 1e-3f)
            assertEquals(base[i].rx * 0.5f, eyes[i].rx, 1e-3f)
            assertEquals(base[i].ry * 0.5f, eyes[i].ry, 1e-3f)
        }
    }
}