package com.poopjournal

import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Stats
import com.poopjournal.domain.StatsRange
import com.poopjournal.ui.DayBucket
import com.poopjournal.ui.TimelineStateBuilder
import com.poopjournal.ui.UndoPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class TimelineGroupingTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = at(2024, 12, 20, 23, 0)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val records = listOf(
        testRecord(id = "a", occurredAt = at(2024, 12, 20, 10, 20)),
        testRecord(id = "b", occurredAt = at(2024, 12, 20, 8, 5)),
        testRecord(id = "c", occurredAt = at(2024, 12, 19, 21, 30)),
        testRecord(id = "d", occurredAt = at(2024, 12, 18, 7, 0)),
    )

    @Test
    fun groupsTodayYesterdayAndDateWithDescendingInnerOrder() {
        val groups = TimelineStateBuilder.group(records, now, zone)
        assertEquals(3, groups.size)

        assertEquals("今天", groups[0].label)
        assertEquals(DayBucket.TODAY, groups[0].bucket)
        assertEquals(listOf("a", "b"), groups[0].records.map { it.id })

        assertEquals("昨天", groups[1].label)
        assertEquals(DayBucket.YESTERDAY, groups[1].bucket)
        assertEquals(listOf("c"), groups[1].records.map { it.id })

        assertEquals("2024-12-18", groups[2].label)
        assertEquals(DayBucket.DATE, groups[2].bucket)
        assertEquals(listOf("d"), groups[2].records.map { it.id })
    }

    @Test
    fun trashRecordsNeverAppearInTimeline() {
        val trashed = testRecord(
            id = "trash",
            occurredAt = at(2024, 12, 20, 12, 0),
            status = RecordStatus.TRASHED,
            deletedAt = at(2024, 12, 20, 13, 0),
        )
        val state = TimelineStateBuilder.build(records + trashed, now, zone)
        assertEquals(4, state.total)
        assertTrue(state.groups.flatMap { it.records }.none { it.id == "trash" })
    }

    @Test
    fun emptyStateShowsSampleAndStatsStayEmpty() {
        val state = TimelineStateBuilder.build(emptyList(), now, zone)
        assertTrue(state.empty)
        assertTrue(state.showSample)
        val sample = state.sample
        assertNotNull(sample)
        assertEquals(TimelineStateBuilder.SAMPLE_ID, sample?.id)
        assertTrue(state.groups.isEmpty())

        // 示例不落库：统计口径只看真实记录（此处为空）
        val distribution = Stats.shapeDistribution(emptyList(), StatsRange.LAST_7D, now, zone)
        assertTrue(distribution.isEmpty)
        assertNull(state.undo)
    }

    @Test
    fun sampleRecordIsMarkedWithSampleIdOnly() {
        val sample = TimelineStateBuilder.sampleRecord(now, zone)
        assertEquals("sample", sample.id)
        assertEquals(RecordStatus.SAVED, sample.status)
        assertEquals(0L, sample.occurredAt % 60_000L)
        // 时间线若真有记录，就不展示示例
        val state = TimelineStateBuilder.build(records, now, zone)
        assertFalse(state.showSample)
        assertNull(state.sample)
    }

    @Test
    fun newCardHighlightsForOnePointTwoSeconds() {
        val state = TimelineStateBuilder.build(
            records = records,
            now = now,
            zone = zone,
            highlightedId = "a",
            highlightAt = now,
        )
        val highlight = state.highlighted
        assertNotNull(highlight)
        assertEquals("a", highlight?.recordId)
        assertTrue(highlight!!.isActive(now + 1_199L))
        assertFalse(highlight.isActive(now + 1_200L))
        assertEquals(1_200L, TimelineStateBuilder.HIGHLIGHT_MS)
    }

    @Test
    fun unknownHighlightTargetIsIgnored() {
        val state = TimelineStateBuilder.build(records, now, zone, highlightedId = "nope")
        assertNull(state.highlighted)
    }

    @Test
    fun undoPromptIsValidOnlyWithinFiveSeconds() {
        val prompt = UndoPrompt("a", now + TimelineStateBuilder.UNDO_MS)
        assertEquals(5_000L, TimelineStateBuilder.UNDO_MS)
        assertTrue(prompt.isValid(now + 4_999L))
        assertFalse(prompt.isValid(now + 5_000L))

        val state = TimelineStateBuilder.build(records, now, zone, undo = prompt)
        assertEquals("a", state.undo?.recordId)
        val expired = TimelineStateBuilder.build(
            records,
            now + 5_000L,
            zone,
            undo = UndoPrompt("a", now + TimelineStateBuilder.UNDO_MS),
        )
        assertNull("超过 5 秒的撤销提示不再展示", expired.undo)
    }

    @Test
    fun calendarMarksDaysWithSavedRecords() {
        val marks = TimelineStateBuilder.calendarMarks(records, YearMonth.of(2024, 12), zone)
        assertEquals(
            setOf(LocalDate.of(2024, 12, 18), LocalDate.of(2024, 12, 19), LocalDate.of(2024, 12, 20)),
            marks,
        )
        assertTrue(TimelineStateBuilder.calendarMarks(records, YearMonth.of(2024, 11), zone).isEmpty())
    }

    @Test
    fun calendarMarksIgnoreTrashAndFollowEdits() {
        val trashed = testRecord(
            id = "trash",
            occurredAt = at(2024, 12, 21, 9, 0),
            status = RecordStatus.TRASHED,
            deletedAt = at(2024, 12, 21, 10, 0),
        )
        val marks = TimelineStateBuilder.calendarMarks(records + trashed, YearMonth.of(2024, 12), zone)
        assertFalse(marks.contains(LocalDate.of(2024, 12, 21)))

        // 把 20 日那条编辑到 21 日：21 日标记立刻出现
        val moved = records.map { if (it.id == "a") it.copy(occurredAt = at(2024, 12, 21, 10, 20)) else it }
        val afterEdit = TimelineStateBuilder.calendarMarks(moved, YearMonth.of(2024, 12), zone)
        assertTrue(afterEdit.contains(LocalDate.of(2024, 12, 21)))
    }

    @Test
    fun selectingDateFiltersTimelineToThatDay() {
        val state = TimelineStateBuilder.build(
            records = records,
            now = now,
            zone = zone,
            filterDate = LocalDate.of(2024, 12, 19),
        )
        assertEquals(1, state.groups.size)
        assertEquals("昨天", state.groups.first().label)
        assertEquals(listOf("c"), state.groups.first().records.map { it.id })
        assertEquals(LocalDate.of(2024, 12, 19), state.selectedDate)
    }
}
