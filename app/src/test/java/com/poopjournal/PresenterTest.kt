package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Scene
import com.poopjournal.domain.SceneEaseCell
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stats
import com.poopjournal.domain.StatsRange
import com.poopjournal.ui.HeatCellModel
import com.poopjournal.ui.RecordCardModel
import com.poopjournal.ui.StatsBarModel
import com.poopjournal.ui.design.ExpressionGlyph
import com.poopjournal.ui.design.HeatLevels
import com.poopjournal.ui.design.ShapeGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** design.md D11：页面展示映射（`RecordCardModel` / `StatsBarModel` / `HeatCellModel`）与「不重算」约束。 */
class PresenterTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun recordCardModelMapsEveryFieldOfTheRecord() {
        val record = testRecord(
            id = "r-1",
            occurredAt = 1_700_000_000_000L,
            shape = Shape.CRACKED,
            color = ColorTone.RED,
            ease = Ease.EFFORTFUL,
            scene = Scene.HOME,
            note = "出差第二天",
            feeling = Feeling.SATISFIED,
        )
        val model = RecordCardModel.of(record, zone)

        assertEquals("r-1", model.id)
        assertEquals(ShapeGlyph.CRACKED, model.shapeGlyph)
        assertEquals(ColorTone.RED, model.colorTone)
        assertEquals(ColorTone.RED.label, model.colorLabel)
        assertTrue("顺畅度必须进胶囊列表", model.chips.contains(Ease.EFFORTFUL.label))
        assertTrue("场景必须进胶囊列表", model.chips.contains(Scene.HOME.label))
        assertEquals(ExpressionGlyph.SMILE_ARC, model.expressionGlyph)
        assertEquals(Copy.feelingLine(Feeling.SATISFIED), model.captionText)
        assertEquals("出差第二天", model.noteText)
        assertFalse(model.needsFeeling)
        assertFalse(model.needsNote)
        assertTrue("异常颜色必须展示中性提示条", model.showsNeutralNotice)
    }

    @Test
    fun recordCardModelFlagsMissingFeelingAndNote() {
        val record = testRecord(id = "r-2", occurredAt = 1_700_000_000_000L, color = ColorTone.BROWN, feeling = null, note = null)
        val model = RecordCardModel.of(record, zone)

        assertTrue("未填感受 → needsFeeling", model.needsFeeling)
        assertTrue("未填备注 → needsNote", model.needsNote)
        assertNull("未填感受不渲染台词", model.captionText)
        assertNull(model.noteText)
        assertFalse("普通颜色不出中性提示条", model.showsNeutralNotice)
        assertTrue("场景未填 → 未记录场景", model.chips.contains(Copy.UNRECORDED_SCENE))
    }

    @Test
    fun recordCardModelUsesFeelingExpressionWhenPresent() {
        val withFeeling = testRecord(id = "r-3", occurredAt = 0L, feeling = Feeling.UNWELL)
        assertEquals(ExpressionGlyph.TENSE_BROWS, RecordCardModel.of(withFeeling, zone).expressionGlyph)
        val withoutFeeling = testRecord(id = "r-4", occurredAt = 0L, ease = Ease.VERY_EFFORTFUL, feeling = null)
        assertEquals(ExpressionGlyph.EYES_SHUT, RecordCardModel.of(withoutFeeling, zone).expressionGlyph)
    }

    @Test
    fun statsBarModelTakesCountAndPercentStraightFromStats() {
        val now = 1_700_000_000_000L
        val records = listOf(
            testRecord(id = "a", occurredAt = now - 1_000L, shape = Shape.SMOOTH),
            testRecord(id = "b", occurredAt = now - 2_000L, shape = Shape.SMOOTH),
            testRecord(id = "c", occurredAt = now - 3_000L, shape = Shape.SOFT_BLOB),
            testRecord(id = "d", occurredAt = now - 4_000L, shape = Shape.LUMPY, color = ColorTone.RED),
        )
        val distribution = Stats.shapeDistribution(records, StatsRange.LAST_7D, now)
        distribution.shares.forEach { share ->
            val model = StatsBarModel.of(share.key.label, share)
            assertEquals("count 必须直取 Stats", share.count, model.count)
            assertEquals("percent 必须直取 Stats（不四舍五入、不重算）", share.percent, model.percent)
            assertEquals(share.percent / 100f, model.fraction, 0.0001f)
            assertEquals(share.key.label, model.label)
        }
        assertEquals("百分比之和必须保持 100", 100, distribution.percentSum)
    }

    @Test
    fun heatCellModelDerivesLevelOnlyFromCount() {
        val now = 1_700_000_000_000L
        val records = listOf(
            testRecord(id = "a", occurredAt = now - 1_000L, scene = Scene.HOME, ease = Ease.EASY),
            testRecord(id = "b", occurredAt = now - 2_000L, scene = Scene.HOME, ease = Ease.EASY),
            testRecord(id = "c", occurredAt = now - 3_000L, scene = Scene.HOME, ease = Ease.EASY),
        )
        val matrix = Stats.sceneEaseMatrix(records, StatsRange.LAST_30D, now)
        matrix.cells.forEach { cell ->
            val model = HeatCellModel.of(cell)
            assertEquals(cell.count, model.count)
            assertEquals(cell.sceneLabel, model.sceneLabel)
            assertEquals(cell.ease.label, model.easeLabel)
            assertEquals("档位只由样本数决定", HeatLevels.of(cell.count), model.level)
            assertEquals(cell.smallSample, model.smallSample)
        }
        // 同一 count、不同 ease → 档位必须相同（不按顺畅度分档）
        val easy = SceneEaseCell(scene = Scene.HOME, sceneLabel = "家里", ease = Ease.EASY, count = 4, smallSample = false)
        val effort = SceneEaseCell(scene = Scene.HOME, sceneLabel = "家里", ease = Ease.VERY_EFFORTFUL, count = 4, smallSample = false)
        assertEquals(HeatCellModel.of(easy).level, HeatCellModel.of(effort).level)
        assertEquals(HeatLevels.of(4), HeatCellModel.of(easy).level)
    }

    @Test
    fun heatLevelThresholdsMatchTheDesignTable() {
        assertEquals(0, HeatLevels.of(0))
        assertEquals(1, HeatLevels.of(1))
        assertEquals(2, HeatLevels.of(2))
        assertEquals(3, HeatLevels.of(3))
        assertEquals(3, HeatLevels.of(5))
        assertEquals(4, HeatLevels.of(6))
        assertEquals(HeatLevels.LEVELS, (0..6).map { HeatLevels.of(it) }.toSet().size)
    }

    @Test
    fun smallSampleLabelFollowsTheCellFlag() {
        val now = 1_700_000_000_000L
        val records = List(3) { index ->
            testRecord(id = "n$index", occurredAt = now - index * 1_000L, scene = Scene.HOME, ease = Ease.SMOOTH)
        }
        val enough = Stats.sceneEaseMatrix(records, StatsRange.LAST_30D, now).cells.first()
        assertFalse("样本 3 条不算小样本", enough.smallSample)
        val few = Stats.sceneEaseMatrix(records.take(2), StatsRange.LAST_30D, now).cells.first()
        assertTrue("样本 2 条必须标注 smallSample", few.smallSample)
        assertTrue(HeatCellModel.of(few).smallSample)
    }
}
