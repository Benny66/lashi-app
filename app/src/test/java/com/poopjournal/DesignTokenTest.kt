package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.ui.TrackGeometry
import com.poopjournal.ui.design.CalendarGridMetrics
import com.poopjournal.ui.design.Contrast
import com.poopjournal.ui.design.Palette
import com.poopjournal.ui.design.PoopElevation
import com.poopjournal.ui.design.PoopMotion
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopStroke
import com.poopjournal.ui.design.PoopType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** design.md D2 / D3 / D11：深浅色板、37 对对比度、`inkFor`、token 档数与 B.3 硬尺寸。 */
class DesignTokenTest {

    @Test
    fun lightAndDarkPaletteShareTheSameKeys() {
        assertEquals("深浅色板键集合必须相等", Palette.light.keys, Palette.dark.keys)
        assertTrue(Palette.keysMatch())
        assertEquals("色板 token 数必须为 37", 37, Palette.light.size)
        assertTrue("浅色 token 不得为空值", Palette.light.values.all { it != 0L })
        assertTrue("深色 token 不得为空值", Palette.dark.values.all { it != 0L })
    }

    @Test
    fun colorTonesHaveBothThemes() {
        assertEquals(ColorTone.entries.size, Palette.tintLight.size)
        assertEquals(ColorTone.entries.size, Palette.tintDark.size)
        ColorTone.entries.forEach { tone ->
            assertTrue(Palette.tintOf(tone, dark = false) != 0L)
            assertTrue(Palette.tintOf(tone, dark = true) != 0L)
        }
    }

    @Test
    fun contrastPairsAllMeetTheirThreshold() {
        assertEquals("自检表必须是 37 对", 37, Contrast.PAIRS.size)
        assertTrue("名称不得为空", Contrast.PAIRS.all { it.name.isNotBlank() })
        val failures = Contrast.failures()
        assertTrue(
            "对比度未达标：${failures.joinToString { "${it.name}@${Contrast.measured(it)}" }}",
            failures.isEmpty(),
        )
    }

    @Test
    fun inkForPicksTheHigherContrastCandidate() {
        ColorTone.entries.forEach { tone ->
            listOf(false, true).forEach { dark ->
                val tint = Palette.tintOf(tone, dark)
                val ink = Palette.inkFor(tone, dark)
                val chosen = Contrast.ratio(ink, tint)
                val other = if (ink == Palette.INK_DARK) {
                    Contrast.ratio(Palette.INK_LIGHT, tint)
                } else {
                    Contrast.ratio(Palette.INK_DARK, tint)
                }
                assertTrue("$tone/$dark 面部墨色对比度必须 >= 3:1，实际 $chosen", chosen >= 3.0)
                assertTrue("$tone/$dark 必须取两个候选墨色中更高者", chosen >= other)
            }
        }
        // 16 个组合（8 色调 × 2 主题）
        assertEquals(
            16,
            ColorTone.entries.size * 2,
        )
    }

    @Test
    fun typeScaleHasNineSteps() {
        assertEquals(9, PoopType.entries.size)
        assertEquals(
            listOf("display", "titleL", "titleM", "titleS", "bodyL", "bodyM", "bodyS", "label", "labelS"),
            PoopType.entries.map { it.name },
        )
        assertEquals(32f, PoopType.display.sizeSp, 0.01f)
        assertEquals(38f, PoopType.display.lineHeightSp, 0.01f)
        assertEquals(800, PoopType.display.weight)
        assertEquals(12f, PoopType.label.sizeSp, 0.01f)
        assertEquals(11f, PoopType.labelS.sizeSp, 0.01f)
    }

    @Test
    fun shapeAndSpacingTokenCountsMatchTheDesignTable() {
        assertEquals("圆角 6 档", 6, PoopRadius.all.size)
        assertEquals(listOf(8f, 12f, 16f, 24f, 32f, 999f), PoopRadius.all.map { it.value })
        assertEquals("间距 8 档", 8, PoopSpace.all.size)
        assertEquals(listOf(4f, 8f, 12f, 16f, 20f, 24f, 32f, 48f), PoopSpace.all.map { it.value })
        assertEquals("描边 5 档", 5, PoopStroke.all.size)
        assertEquals(listOf(1f, 2f, 1.5f, 2f, 3f), PoopStroke.all.map { it.value })
        assertEquals("浮层 4 档", 4, PoopElevation.all.size)
        assertEquals(listOf(0f, 2f, 6f, 12f), PoopElevation.all.map { it.value })
        assertEquals("动效时长 7 档", 7, PoopMotion.all.size)
        assertEquals(listOf(90, 200, 220, 240, 1200, 5000, 3000), PoopMotion.all)
    }

    @Test
    fun calendarCellHeightIsAtLeast48dp() {
        assertTrue(
            "日历日期格高度必须 >= 48dp，实际 ${CalendarGridMetrics.CELL_HEIGHT_DP}",
            CalendarGridMetrics.CELL_HEIGHT_DP >= 48f,
        )
    }

    @Test
    fun trackGeometryKeepsAppendixB3Sizes() {
        assertEquals(132f, TrackGeometry.SUBJECT_DIAMETER_DP, 0.01f)
        assertEquals(280f, TrackGeometry.STAGE_HEIGHT_DP, 0.01f)
        assertEquals(128f, TrackGeometry.SEMI_MAJOR_DP, 0.01f)
        assertEquals(96f, TrackGeometry.SEMI_MINOR_DP, 0.01f)
        assertEquals(12f, TrackGeometry.JITTER_DP, 0.01f)
        assertEquals(32f, TrackGeometry.QUICK_BAR_HEIGHT_DP, 0.01f)
        assertEquals(52f, TrackGeometry.SAVE_BUTTON_HEIGHT_DP, 0.01f)
        assertEquals(28f, TrackGeometry.GROUP_INDICATOR_HEIGHT_DP, 0.01f)
        assertFalse(TrackGeometry.position(0, 0) != (0f to 0f))
    }
}
