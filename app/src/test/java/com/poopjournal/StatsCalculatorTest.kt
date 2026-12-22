package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stats
import com.poopjournal.domain.StatsRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StatsCalculatorTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val now = at(2024, 5, 15, 10, 0) // 2024-05-15 周三 10:00（Asia/Shanghai）

    // ---- 概览卡 ----

    @Test
    fun overviewCountsYesterdayOnlyAndMarksTodayMissing() {
        val records = listOf(testRecord(id = "y", occurredAt = at(2024, 5, 14, 9, 0)))
        val overview = Stats.overview(records, now, zone)
        assertEquals(0, overview.todayCount)
        assertEquals(1, overview.weekCount)
        assertEquals(1, overview.streakDays)
        assertTrue(overview.notRecordedToday)
        assertEquals(Copy.KEY_TODAY_NOT_RECORDED, overview.hintKey)
        assertEquals("今天还没记", Copy.byKey(overview.hintKey!!))
        assertNotNull(overview.sinceLastText)
        assertFalse(overview.isEmpty)
    }

    @Test
    fun overviewCountsTodayAndWeek() {
        val records = listOf(
            testRecord(id = "today", occurredAt = at(2024, 5, 15, 8, 30)),
            testRecord(id = "yesterday", occurredAt = at(2024, 5, 14, 9, 0)),
            testRecord(id = "last-week", occurredAt = at(2024, 5, 12, 9, 0)), // 上周日
        )
        val overview = Stats.overview(records, now, zone)
        assertEquals(1, overview.todayCount)
        assertEquals(2, overview.weekCount)
        assertEquals(2, overview.streakDays)
        assertFalse(overview.notRecordedToday)
        assertNull(overview.hintKey)
    }

    @Test
    fun streakResetsWhenADayIsMissing() {
        val records = listOf(
            testRecord(id = "today", occurredAt = at(2024, 5, 15, 8, 0)),
            testRecord(id = "gap", occurredAt = at(2024, 5, 13, 8, 0)), // 前天，昨天断档
        )
        assertEquals(1, Stats.overview(records, now, zone).streakDays)
    }

    @Test
    fun streakIsZeroWhenNothingRecent() {
        val records = listOf(testRecord(id = "old", occurredAt = at(2024, 4, 1, 8, 0)))
        val overview = Stats.overview(records, now, zone)
        assertEquals(0, overview.streakDays)
        assertTrue(overview.notRecordedToday)
    }

    @Test
    fun overviewIgnoresTrashedRecords() {
        val records = listOf(
            testRecord(id = "saved", occurredAt = at(2024, 5, 15, 8, 0)),
            testRecord(
                id = "trashed",
                occurredAt = at(2024, 5, 14, 8, 0),
                status = RecordStatus.TRASHED,
                deletedAt = at(2024, 5, 14, 9, 0),
            ),
        )
        val overview = Stats.overview(records, now, zone)
        assertEquals(1, overview.todayCount)
        assertEquals(1, overview.weekCount)
        assertEquals(1, overview.streakDays)
    }

    @Test
    fun intervalTextUsesHoursAndDays() {
        assertEquals("12 小时前", Stats.intervalText(12L * 3_600_000L))
        assertEquals("1 天 3 小时前", Stats.intervalText(27L * 3_600_000L))
        assertEquals("3 天前", Stats.intervalText(72L * 3_600_000L))
        assertEquals("不到 1 小时前", Stats.intervalText(30L * 60_000L))
    }

    // ---- 形状分布 ----

    @Test
    fun fourRecordsWithTwoSmoothGivesFiftyPercentAndSumsToHundred() {
        val records = listOf(
            testRecord(id = "1", occurredAt = at(2024, 5, 14, 8, 0), shape = Shape.SMOOTH),
            testRecord(id = "2", occurredAt = at(2024, 5, 14, 9, 0), shape = Shape.SMOOTH),
            testRecord(id = "3", occurredAt = at(2024, 5, 13, 8, 0), shape = Shape.HARD_LUMPS),
            testRecord(id = "4", occurredAt = at(2024, 5, 12, 8, 0), shape = Shape.MUSHY),
        )
        val dist = Stats.shapeDistribution(records, StatsRange.LAST_7D, now, zone)
        assertEquals(4, dist.total)
        assertEquals(100, dist.percentSum)
        assertEquals(7, dist.shares.size)
        assertEquals(50, dist.shares.first { it.key == Shape.SMOOTH }.percent)
        assertEquals(25, dist.shares.first { it.key == Shape.HARD_LUMPS }.percent)
        assertEquals(25, dist.shares.first { it.key == Shape.MUSHY }.percent)
        assertEquals("已填 4 条", dist.filledLabel)
        assertEquals(4, dist.filledCount)
        assertNull(dist.emptyKey)
    }

    @Test
    fun largestRemainderTieBreaksByEnumOrder() {
        val records = listOf(
            testRecord(id = "1", occurredAt = at(2024, 5, 14, 8, 0), shape = Shape.HARD_LUMPS),
            testRecord(id = "2", occurredAt = at(2024, 5, 14, 9, 0), shape = Shape.LUMPY),
            testRecord(id = "3", occurredAt = at(2024, 5, 14, 10, 0), shape = Shape.CRACKED),
        )
        val dist = Stats.shapeDistribution(records, StatsRange.LAST_7D, now, zone)
        assertEquals(100, dist.percentSum)
        assertEquals(34, dist.shares.first { it.key == Shape.HARD_LUMPS }.percent)
        assertEquals(33, dist.shares.first { it.key == Shape.LUMPY }.percent)
        assertEquals(33, dist.shares.first { it.key == Shape.CRACKED }.percent)
    }

    @Test
    fun shareWithLargestRemainderAlwaysSumsToHundred() {
        assertEquals(listOf(100, 0, 0), Stats.shareWithLargestRemainder(listOf(7, 0, 0), 7))
        assertEquals(listOf(34, 33, 33), Stats.shareWithLargestRemainder(listOf(1, 1, 1), 3))
        assertEquals(100, Stats.shareWithLargestRemainder(listOf(1, 2, 3, 4, 5, 6, 7), 28).sum())
        assertEquals(100, Stats.shareWithLargestRemainder(listOf(5, 5, 5), 15).sum())
        assertEquals(listOf(0, 0), Stats.shareWithLargestRemainder(listOf(0, 0), 0))
    }

    @Test
    fun shapeDistributionEmptyShowsEmptyKey() {
        val dist = Stats.shapeDistribution(emptyList(), StatsRange.LAST_7D, now, zone)
        assertTrue(dist.isEmpty)
        assertEquals(Copy.KEY_STATS_EMPTY, dist.emptyKey)
        assertEquals("还没有足够的数据", Copy.byKey(dist.emptyKey!!))
        assertEquals(0, dist.total)
        assertEquals(7, dist.shares.size)
        assertEquals(0, dist.percentSum)
        assertTrue(dist.shares.all { it.percent == 0 })
    }

    @Test
    fun shapeDistributionRespectsWindowBoundary() {
        val startOfToday = at(2024, 5, 15)
        val sixDaysAgo = at(2024, 5, 9) // 近 7 天窗口第一天
        val sevenDaysAgo = at(2024, 5, 8) // 窗口外
        val records = listOf(
            testRecord(id = "in", occurredAt = sixDaysAgo + 60_000L, shape = Shape.SMOOTH),
            testRecord(id = "out", occurredAt = sevenDaysAgo + 60_000L, shape = Shape.SMOOTH),
            testRecord(id = "today", occurredAt = startOfToday + 60_000L, shape = Shape.WATERY),
        )
        val seven = Stats.shapeDistribution(records, StatsRange.LAST_7D, now, zone)
        assertEquals(2, seven.total)
        val thirty = Stats.shapeDistribution(records, StatsRange.LAST_30D, now, zone)
        assertEquals(3, thirty.total)
    }

    @Test
    fun trashAndUnfilledNeverCountedInShapeDenominator() {
        val records = listOf(
            testRecord(id = "saved", occurredAt = at(2024, 5, 14, 8, 0), shape = Shape.SMOOTH),
            testRecord(
                id = "trashed",
                occurredAt = at(2024, 5, 14, 9, 0),
                shape = Shape.WATERY,
                status = RecordStatus.TRASHED,
                deletedAt = at(2024, 5, 14, 10, 0),
            ),
        )
        val dist = Stats.shapeDistribution(records, StatsRange.LAST_7D, now, zone)
        assertEquals(1, dist.total)
        assertEquals(100, dist.shares.first { it.key == Shape.SMOOTH }.percent)
        assertEquals(0, dist.shares.first { it.key == Shape.WATERY }.percent)
    }

    // ---- 场景 × 顺畅度 ----

    @Test
    fun sceneEaseMatrixMatchesSpecScenario() {
        val day = at(2024, 5, 10, 8, 0)
        val records = buildList {
            repeat(5) { add(testRecord(id = "c$it", occurredAt = day + it, scene = Scene.COMPANY, ease = Ease.EFFORTFUL)) }
            repeat(3) { add(testRecord(id = "h$it", occurredAt = day + it, scene = Scene.HOME, ease = Ease.SMOOTH)) }
            add(testRecord(id = "h3", occurredAt = day, scene = Scene.HOME, ease = Ease.EFFORTFUL))
            repeat(2) { add(testRecord(id = "u$it", occurredAt = day + it, scene = null, ease = Ease.SMOOTH)) }
        }
        val matrix = Stats.sceneEaseMatrix(records, StatsRange.LAST_30D, now, zone)
        assertEquals(11, matrix.total)
        assertEquals("已填 11 条", matrix.filledLabel)

        fun cell(scene: Scene?, label: String, ease: Ease) =
            matrix.cells.first { it.scene == scene && it.sceneLabel == label && it.ease == ease }

        val company = cell(Scene.COMPANY, "公司", Ease.EFFORTFUL)
        assertEquals(5, company.count)
        assertFalse(company.smallSample)

        val homeSmooth = cell(Scene.HOME, "家里", Ease.SMOOTH)
        assertEquals(3, homeSmooth.count)
        assertFalse(homeSmooth.smallSample)

        val homeEffort = cell(Scene.HOME, "家里", Ease.EFFORTFUL)
        assertEquals(1, homeEffort.count)
        assertTrue(homeEffort.smallSample)

        val unrecorded = cell(null, Copy.UNRECORDED_SCENE, Ease.SMOOTH)
        assertEquals(2, unrecorded.count)
        assertTrue(unrecorded.smallSample)
        assertEquals(Copy.KEY_SAMPLE_TOO_SMALL, matrix.smallSampleKey)
        assertEquals("样本较少，仅作参考", Copy.byKey(matrix.smallSampleKey))
    }

    @Test
    fun sceneEaseMatrixEmptyKey() {
        val matrix = Stats.sceneEaseMatrix(emptyList(), StatsRange.LAST_30D, now, zone)
        assertTrue(matrix.isEmpty)
        assertEquals(Copy.KEY_STATS_EMPTY, matrix.emptyKey)
    }

    @Test
    fun minSampleIsThree() {
        assertEquals(3, Stats.MIN_SAMPLE)
    }

    // ---- 便后感受分布 ----

    @Test
    fun feelingDistributionExcludesUnfilledFromDenominator() {
        val day = at(2024, 5, 10, 8, 0)
        val records = buildList {
            repeat(4) { add(testRecord(id = "r$it", occurredAt = day + it, feeling = Feeling.RELIEVED)) }
            repeat(2) { add(testRecord(id = "n$it", occurredAt = day + it, feeling = Feeling.NEUTRAL)) }
            repeat(2) { add(testRecord(id = "i$it", occurredAt = day + it, feeling = Feeling.INCOMPLETE)) }
            repeat(2) { add(testRecord(id = "x$it", occurredAt = day + it, feeling = null)) }
        }
        val dist = Stats.feelingDistribution(records, StatsRange.LAST_30D, now, zone)
        assertEquals(8, dist.total)
        assertEquals("已填 8 条", dist.filledLabel)
        assertEquals(100, dist.percentSum)
        assertEquals(50, dist.shares.first { it.key == Feeling.RELIEVED }.percent)
        assertEquals(25, dist.shares.first { it.key == Feeling.NEUTRAL }.percent)
        assertEquals(25, dist.shares.first { it.key == Feeling.INCOMPLETE }.percent)
        assertEquals(0, dist.shares.first { it.key == Feeling.UNWELL }.count)
    }

    // ---- 命名红线 ----

    @Test
    fun statsNamingNeverUsesDiagnosticLabels() {
        val forbidden = listOf("正常率", "异常率")
        val texts = Shape.entries.map { it.label } +
            Ease.entries.map { it.label } +
            Feeling.entries.map { it.label } +
            ColorTone.entries.map { it.label } +
            Copy.STATS_EMPTY + Copy.SAMPLE_TOO_SMALL + Copy.filledCount(3)
        texts.forEach { text -> forbidden.forEach { word -> assertFalse(text.contains(word)) } }
    }

    @Test
    fun windowCoversLocalCalendarDaysIncludingToday() {
        val window = Stats.window(StatsRange.LAST_7D, now, zone)
        val expectedStart = LocalDate.of(2024, 5, 9).atStartOfDay(zone).toInstant().toEpochMilli()
        val expectedEnd = LocalDate.of(2024, 5, 16).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        assertEquals(expectedStart, window.first)
        assertEquals(expectedEnd, window.last)
    }
}
