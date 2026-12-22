package com.poopjournal.ui

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Lifecycle
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** 分组：今天 / 昨天 / 具体日期。 */
enum class DayBucket {
    TODAY,
    YESTERDAY,
    DATE,
}

data class TimelineGroup(
    val date: LocalDate,
    val label: String,
    val bucket: DayBucket,
    val records: List<PoopRecord>,
)

/** 删除后 5 秒可撤销提示。 */
data class UndoPrompt(val recordId: String, val expiresAt: Long) {
    fun isValid(now: Long): Boolean = now < expiresAt
}

/** 保存成功返回后新卡片高亮 1.2 秒。 */
data class Highlight(val recordId: String, val until: Long) {
    fun isActive(now: Long): Boolean = now < until
}

/** 卡片上的提示位（由领域规则给出，UI 只读 flag，不自行判断字段语义）。 */
data class CardHints(
    val needsFeeling: Boolean,
    val needsNote: Boolean,
    val showsNeutralNotice: Boolean,
)

/** 时间线界面状态（纯数据，可 JVM 断言）。 */
data class TimelineUiState(
    val groups: List<TimelineGroup> = emptyList(),
    val empty: Boolean = true,
    val showSample: Boolean = false,
    val sample: PoopRecord? = null,
    val highlighted: Highlight? = null,
    val undo: UndoPrompt? = null,
    val selectedDate: LocalDate? = null,
    val total: Int = 0,
)

/**
 * 时间线 / 日历的分组与状态推导（纯函数）。只吃 `SAVED` 记录，回收站不进时间线。
 */
object TimelineStateBuilder {

    const val HIGHLIGHT_MS: Long = 1_200L
    const val UNDO_MS: Long = Lifecycle.UNDO_WINDOW_MS
    const val SAMPLE_ID: String = "sample"

    fun build(
        records: List<PoopRecord>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        filterDate: LocalDate? = null,
        highlightedId: String? = null,
        highlightAt: Long = now,
        undo: UndoPrompt? = null,
    ): TimelineUiState {
        val saved = Lifecycle.statisticsEligible(records)
        val groups = group(saved, now, zone, filterDate)
        val highlighted = highlightedId
            ?.takeIf { id -> saved.any { it.id == id } }
            ?.let { id -> Highlight(id, highlightAt + HIGHLIGHT_MS) }
        val empty = saved.isEmpty()
        return TimelineUiState(
            groups = groups,
            empty = empty,
            showSample = empty,
            sample = if (empty) sampleRecord(now, zone) else null,
            highlighted = highlighted,
            undo = undo?.takeIf { it.isValid(now) },
            selectedDate = filterDate,
            total = saved.size,
        )
    }

    /** 分组：今天 → 昨天 → 更早的具体日期；组内按 `occurred_at` 倒序。 */
    fun group(
        records: List<PoopRecord>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        filterDate: LocalDate? = null,
    ): List<TimelineGroup> {
        val today = localDate(now, zone)
        val saved = Lifecycle.statisticsEligible(records)
            .filter { filterDate == null || localDate(it.occurredAt, zone) == filterDate }
        return saved
            .groupBy { localDate(it.occurredAt, zone) }
            .toSortedMap(compareByDescending { it })
            .map { (date, list) ->
                TimelineGroup(
                    date = date,
                    label = dayLabel(date, today),
                    bucket = bucketOf(date, today),
                    records = list.sortedWith(
                        compareByDescending<PoopRecord> { it.occurredAt }
                            .thenByDescending { it.createdAt }
                            .thenByDescending { it.id },
                    ),
                )
            }
    }

    fun dayLabel(date: LocalDate, today: LocalDate): String = when {
        date == today -> "今天"
        date == today.minusDays(1) -> "昨天"
        else -> date.toString()
    }

    fun bucketOf(date: LocalDate, today: LocalDate): DayBucket = when {
        date == today -> DayBucket.TODAY
        date == today.minusDays(1) -> DayBucket.YESTERDAY
        else -> DayBucket.DATE
    }

    /** 日历标记：当月内「至少 1 条 `SAVED`」的日期。 */
    fun calendarMarks(
        records: List<PoopRecord>,
        month: YearMonth,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Set<LocalDate> = Lifecycle.statisticsEligible(records)
        .map { localDate(it.occurredAt, zone) }
        .filter { YearMonth.from(it) == month }
        .toSet()

    /**
     * 空态示例记录：仅用于卡片渲染，**不落库**，因此不进统计 / 导出 / 默认继承。
     */
    fun sampleRecord(now: Long, zone: ZoneId = ZoneId.systemDefault()): PoopRecord {
        val occurred = now - now % 60_000L
        return PoopRecord(
            id = SAMPLE_ID,
            occurredAt = occurred,
            shape = Shape.SMOOTH,
            color = ColorTone.BROWN,
            abnormalMarkers = emptySet(),
            ease = Ease.SMOOTH,
            feeling = Feeling.RELIEVED,
            posture = null,
            stool = null,
            scene = Scene.HOME,
            note = null,
            createdAt = occurred,
            updatedAt = occurred,
        )
    }

    /** 卡片提示位：未填感受 → 补感受入口；未填备注 → 补备注入口；异常颜色 → 中性提示条。 */
    fun cardHints(record: PoopRecord): CardHints = CardHints(
        needsFeeling = record.feeling == null,
        needsNote = record.note.isNullOrBlank(),
        showsNeutralNotice = record.color.needsNeutralNotice,
    )

    fun localDate(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}
