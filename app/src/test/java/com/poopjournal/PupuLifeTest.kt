package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Render
import com.poopjournal.domain.RenderInput
import com.poopjournal.domain.RenderSpec
import com.poopjournal.domain.Shape
import com.poopjournal.ui.design.IdleAction
import com.poopjournal.ui.design.PupuLife
import com.poopjournal.ui.design.SelectCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** pupu-life：待机呼吸/摇摆/循环小动作、四种点选演出包络、演出判定优先级与边界。 */
class PupuLifeTest {

    private fun spec(
        shape: Shape? = Shape.SMOOTH,
        color: ColorTone? = ColorTone.BROWN,
        ease: Ease? = Ease.EASY,
        feeling: Feeling? = null,
    ): RenderSpec = Render.spec(RenderInput(shape = shape, color = color, ease = ease, feeling = feeling))

    // ------------------------------------------------------------------ cueOf

    @Test
    fun cueOfReturnsNoneOnFirstSpecOrUnchanged() {
        val a = spec()
        assertEquals(SelectCue.NONE, PupuLife.cueOf(null, a))
        assertEquals(SelectCue.NONE, PupuLife.cueOf(a, spec()))
    }

    @Test
    fun cueOfClassifiesEachFieldChange() {
        val base = spec()
        assertEquals(SelectCue.SHAPE, PupuLife.cueOf(base, spec(shape = Shape.SOFT_BLOB)))
        assertEquals(SelectCue.COLOR, PupuLife.cueOf(base, spec(color = ColorTone.YELLOW)))
        assertEquals(SelectCue.OUTFIT, PupuLife.cueOf(base, spec(ease = Ease.EFFORTFUL)))
        assertEquals(SelectCue.PROP, PupuLife.cueOf(base, spec(feeling = Feeling.RELIEVED)))
        // 从占位态选中第一个形状 → SHAPE
        val placeholder = spec(shape = null, color = null, ease = null)
        assertEquals(SelectCue.SHAPE, PupuLife.cueOf(placeholder, base))
    }

    @Test
    fun cueOfPrefersShapeOverColorOverOutfitOverProp() {
        val base = spec()
        val all = spec(shape = Shape.MUSHY, color = ColorTone.GREEN, ease = Ease.EFFORTFUL, feeling = Feeling.UNWELL)
        assertEquals(SelectCue.SHAPE, PupuLife.cueOf(base, all))
        val colorAndEase = spec(shape = Shape.SMOOTH, color = ColorTone.GREEN, ease = Ease.EFFORTFUL)
        assertEquals(SelectCue.COLOR, PupuLife.cueOf(base, colorAndEase))
        // 顺畅度变化通常同时改表情，但应判定为 OUTFIT
        assertEquals(SelectCue.OUTFIT, PupuLife.cueOf(base, spec(ease = Ease.VERY_EFFORTFUL)))
    }

    // ------------------------------------------------------------------ 待机

    @Test
    fun idleIsGentleBeforeFirstAction() {
        for (t in listOf(0L, 300L, 800L, 1400L)) {
            val pose = PupuLife.idlePose(t)
            assertEquals(IdleAction.NONE, pose.action)
            assertTrue("t=$t tilt=${pose.tiltDeg}", abs(pose.tiltDeg) <= 1.2f)
            assertTrue(pose.scaleY in 0.98f..1.02f && pose.scaleX in 0.99f..1.01f)
            assertTrue(abs(pose.dyDp) <= 2f)
        }
    }

    @Test
    fun idleActionCyclesThroughFourKindsEveryPeriod() {
        val half = PupuLife.IDLE_DURATION_MS / 2
        assertEquals(IdleAction.NONE, PupuLife.idleActionAt(0L))
        assertEquals(IdleAction.TILT, PupuLife.idleActionAt(PupuLife.IDLE_FIRST_MS + half))
        assertEquals(IdleAction.NONE, PupuLife.idleActionAt(PupuLife.IDLE_FIRST_MS + PupuLife.IDLE_DURATION_MS))
        assertEquals(IdleAction.PEEK, PupuLife.idleActionAt(PupuLife.IDLE_FIRST_MS + PupuLife.IDLE_PERIOD_MS + half))
        assertEquals(IdleAction.STRETCH, PupuLife.idleActionAt(PupuLife.IDLE_FIRST_MS + 2 * PupuLife.IDLE_PERIOD_MS + half))
        assertEquals(IdleAction.WIGGLE, PupuLife.idleActionAt(PupuLife.IDLE_FIRST_MS + 3 * PupuLife.IDLE_PERIOD_MS + half))
        // 第 5 次回到 TILT
        assertEquals(IdleAction.TILT, PupuLife.idleActionAt(PupuLife.IDLE_FIRST_MS + 4 * PupuLife.IDLE_PERIOD_MS + half))
    }

    @Test
    fun idleActionsProduceVisibleMotionWithinBounds() {
        val half = PupuLife.IDLE_DURATION_MS / 2
        val tilt = PupuLife.idlePose(PupuLife.IDLE_FIRST_MS + half)
        assertEquals(IdleAction.TILT, tilt.action)
        assertTrue("歪头应明显", abs(tilt.tiltDeg) > 4f)

        val peek = PupuLife.idlePose(PupuLife.IDLE_FIRST_MS + PupuLife.IDLE_PERIOD_MS + half)
        assertEquals(IdleAction.PEEK, peek.action)
        assertTrue("探头应横向位移", abs(peek.dxDp) > 6f)

        val stretch = PupuLife.idlePose(PupuLife.IDLE_FIRST_MS + 2 * PupuLife.IDLE_PERIOD_MS + half)
        assertEquals(IdleAction.STRETCH, stretch.action)
        assertTrue("伸懒腰应纵向拉长", stretch.scaleY > 1.04f && stretch.dyDp < -3f)

        val wiggle = PupuLife.idlePose(PupuLife.IDLE_FIRST_MS + 3 * PupuLife.IDLE_PERIOD_MS + half)
        assertEquals(IdleAction.WIGGLE, wiggle.action)
        assertTrue(wiggle.dxDp != 0f || wiggle.tiltDeg != 0f)
    }

    @Test
    fun idleStaysWithinSafeTransformBoundsAcrossCycles() {
        val maxT = PupuLife.IDLE_FIRST_MS + 5 * PupuLife.IDLE_PERIOD_MS
        for (t in 0L..maxT step 37L) {
            val p = PupuLife.idlePose(t)
            assertTrue("t=$t sx=${p.scaleX}", p.scaleX in 0.9f..1.1f)
            assertTrue("t=$t sy=${p.scaleY}", p.scaleY in 0.9f..1.12f)
            assertTrue("t=$t tilt=${p.tiltDeg}", abs(p.tiltDeg) <= 10f)
            assertTrue("t=$t dx=${p.dxDp}", abs(p.dxDp) <= 12f)
            assertTrue("t=$t dy=${p.dyDp}", p.dyDp in -10f..3f)
        }
    }

    // ------------------------------------------------------------------ 换装演出

    @Test
    fun shapeCueSpinsInAndSquashes() {
        assertEquals(PupuLife.SHAPE_MS, PupuLife.durationMs(SelectCue.SHAPE))
        val start = PupuLife.cuePose(SelectCue.SHAPE, 0L)
        assertEquals(180f, start.spinDeg, 0.01f)
        assertEquals(1f, start.scaleX, 1e-4f)
        val mid = PupuLife.cuePose(SelectCue.SHAPE, PupuLife.SHAPE_MS / 4)
        assertTrue(mid.spinDeg in 1f..179f)
        assertNotEquals(1f, mid.scaleX)
        val end = PupuLife.cuePose(SelectCue.SHAPE, PupuLife.SHAPE_MS - 1)
        assertTrue(abs(end.spinDeg) < 1f)
        assertTrue(abs(end.scaleX - 1f) < 0.02f && abs(end.scaleY - 1f) < 0.02f)
    }

    @Test
    fun colorCuePopsAndRequestsRing() {
        assertEquals(PupuLife.COLOR_MS, PupuLife.durationMs(SelectCue.COLOR))
        val mid = PupuLife.cuePose(SelectCue.COLOR, PupuLife.COLOR_MS / 2)
        assertEquals(SelectCue.COLOR, mid.cue)
        assertEquals(0.5f, mid.ring, 1e-3f)
        assertTrue(mid.scaleX > 1.03f && mid.dyDp < -3f)
        val start = PupuLife.cuePose(SelectCue.COLOR, 0L)
        assertEquals(0f, start.ring, 1e-4f)
    }

    @Test
    fun outfitCueDropsFromAboveAndSettlesBack() {
        assertEquals(PupuLife.OUTFIT_MS, PupuLife.durationMs(SelectCue.OUTFIT))
        val start = PupuLife.cuePose(SelectCue.OUTFIT, 0L)
        assertEquals(-PupuLife.OUTFIT_DROP_DP, start.dyDp, 0.01f)
        val end = PupuLife.cuePose(SelectCue.OUTFIT, PupuLife.OUTFIT_MS - 1)
        assertTrue("结束应回到原位附近，实际 ${end.dyDp}", abs(end.dyDp) < 4f)
        // 出现过冲回弹（下落途中低于原位或明显回升）
        val samples = (0L until PupuLife.OUTFIT_MS step 10L).map { PupuLife.cuePose(SelectCue.OUTFIT, it).dyDp }
        assertTrue("应有回弹过冲", samples.any { it > 0.5f })
        assertTrue("应回到 0 附近", abs(samples.last()) < 6f)
    }

    @Test
    fun propCuePopsWithScaleAndHop() {
        assertEquals(PupuLife.PROP_MS, PupuLife.durationMs(SelectCue.PROP))
        val mid = PupuLife.cuePose(SelectCue.PROP, PupuLife.PROP_MS / 2)
        assertEquals(SelectCue.PROP, mid.cue)
        assertTrue(mid.scaleX > 1.06f && mid.scaleY > 1.1f)
        assertTrue(mid.dyDp < -8f)
        val end = PupuLife.cuePose(SelectCue.PROP, PupuLife.PROP_MS)
        assertTrue(abs(end.scaleX - 1f) < 1e-4f && end.dyDp == 0f)
    }

    @Test
    fun poseAtPlaysCueAndSuppressesIdleWhileActive() {
        // 恰好在第一次歪头窗口内
        val t = PupuLife.IDLE_FIRST_MS + PupuLife.IDLE_DURATION_MS / 2
        val idle = PupuLife.poseAt(t, SelectCue.NONE, 0L)
        assertEquals(IdleAction.TILT, idle.action)
        val cued = PupuLife.poseAt(t, SelectCue.SHAPE, 10L)
        assertEquals(SelectCue.SHAPE, cued.cue)
        assertEquals(IdleAction.NONE, cued.action)
        assertTrue(cued.spinDeg > 100f)
        // 演出结束后回到待机
        val after = PupuLife.poseAt(t, SelectCue.SHAPE, PupuLife.SHAPE_MS + 1)
        assertEquals(IdleAction.TILT, after.action)
        assertFalse(after.cue == SelectCue.SHAPE && after.spinDeg != 0f)
    }

    @Test
    fun noneCueIsNoop() {
        assertEquals(0L, PupuLife.durationMs(SelectCue.NONE))
        val p = PupuLife.cuePose(SelectCue.NONE, 100L)
        assertEquals(1f, p.scaleX, 1e-4f)
        assertEquals(0f, p.dyDp, 1e-4f)
        assertEquals(SelectCue.NONE, p.cue)
    }
}