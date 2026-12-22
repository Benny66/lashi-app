package com.poopjournal.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** 统计时间窗：近 7 天 / 近 30 天（本地时区自然日，含当天）。 */
enum class StatsRange(val days: Int) {
    LAST_7D(7),
    LAST_30D(30),
}

/** 概览卡。 */
data class Overview(
    val todayCount: Int,
    val weekCount: Int,
    val sinceLastText: String?,
    val streakDays: Int,
    val notRecordedToday: Boolean,
    val hintKey: String?,
) {
    val isEmpty: Boolean get() = todayCount == 0 && weekCount == 0 && sinceLastText == null && streakDays == 0
}

/** 单个分组的占比（整数百分比）。 */
data class PercentShare<T>(
    val key: T,
    val count: Int,
    val percent: Int,
)

/** 一份分布结果：口径统一（分母 = 该项已填的非删除记录数），空态与「已填 N 条」由它返回。 */
data class Distribution<T>(
    val range: StatsRange?,
    val total: Int,
    val shares: List<PercentShare<T>>,
) {
    val isEmpty: Boolean get() = total == 0
    val filledCount: Int get() = total
    val filledLabel: String get() = Copy.filledCount(filledCount)
    val emptyKey: String? get() = if (isEmpty) Copy.KEY_STATS_EMPTY else null
    val percentSum: Int get() = shares.sumOf { it.percent }
}

/** 场景 × 顺畅度单元格。`scene == null` 表示未填场景（归「未记录场景」）。 */
data class SceneEaseCell(
    val scene: Scene?,
    val sceneLabel: String,
    val ease: Ease,
    val count: Int,
    val smallSample: Boolean,
)

/** 场景 × 顺畅度矩阵（近 30 天）。 */
data class SceneEaseMatrix(
    val range: StatsRange,
    val total: Int,
    val cells: List<SceneEaseCell>,
) {
    val isEmpty: Boolean get() = total == 0
    val filledLabel: String get() = Copy.filledCount(total)
    val emptyKey: String? get() = if (isEmpty) Copy.KEY_STATS_EMPTY else null
    val smallSampleKey: String get() = Copy.KEY_SAMPLE_TOO_SMALL
}

/**
 * 统计口径（design.md D8）。页面不得自行计算，一律消费这里的结果。
 *
 * - 分母 = 该项已填的非删除记录数（未填该项的记录不计入分母）
 * - 占比用最大余数法补齐 100%（余数平手按枚举序升序，结果稳定可测）
 * - 命名只用描述性（形状分布 / 场景 × 顺畅度 / 便后感受），不出现「正常率 / 异常率」
 */
object Stats {

    /** 样本过少阈值：单元格样本数 < 3 时标注「样本较少，仅作参考」。 */
    const val MIN_SAMPLE: Int = 3

    /** 形状分布：近 7 天 / 近 30 天。分母 = 期间内 `shape` 已填的 `SAVED` 记录数。 */
    fun shapeDistribution(
        records: List<PoopRecord>,
        range: StatsRange,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Distribution<Shape> {
        val inWindow = savedIn(records, range, now, zone)
        val total = inWindow.size
        val counts = Shape.entries.map { shape -> inWindow.count { it.shape == shape } }
        val percents = shareWithLargestRemainder(counts, total)
        val shares = Shape.entries.mapIndexed { index, shape ->
            PercentShare(shape, counts[index], percents[index])
        }
        return Distribution(range, total, shares)
    }

    /** 便后感受分布：近 30 天。分母 = 期间内 `feeling` 已填的 `SAVED` 记录数（未填不计入分母）。 */
    fun feelingDistribution(
        records: List<PoopRecord>,
        range: StatsRange,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Distribution<Feeling> {
        val inWindow = savedIn(records, range, now, zone).filter { it.feeling != null }
        val total = inWindow.size
        val counts = Feeling.entries.map { feeling -> inWindow.count { it.feeling == feeling } }
        val percents = shareWithLargestRemainder(counts, total)
        val shares = Feeling.entries.mapIndexed { index, feeling ->
            PercentShare(feeling, counts[index], percents[index])
        }
        return Distribution(range, total, shares)
    }

    /**
     * 场景 × 顺畅度：近 30 天；仅统计顺畅度已填的记录，未填场景归「未记录场景」。
     * 每个单元格带样本数，样本数 < [MIN_SAMPLE] 时 `smallSample = true`。
     */
    fun sceneEaseMatrix(
        records: List<PoopRecord>,
        range: StatsRange,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): SceneEaseMatrix {
        val inWindow = savedIn(records, range, now, zone)
        val total = inWindow.size
        val cells = mutableListOf<SceneEaseCell>()
        val sceneSlots: List<Scene?> = Scene.entries.toList() + listOf<Scene?>(null)
        sceneSlots.forEach { scene ->
            Ease.entries.forEach { ease ->
                val count = inWindow.count { it.scene == scene && it.ease == ease }
                if (count > 0) {
                    cells += SceneEaseCell(
                        scene = scene,
                        sceneLabel = scene?.label ?: Copy.UNRECORDED_SCENE,
                        ease = ease,
                        count = count,
                        smallSample = count < MIN_SAMPLE,
                    )
                }
            }
        }
        return SceneEaseMatrix(range, total, cells)
    }

    /** 概览卡：今日 / 本周次数、距上次间隔、连续记录天数、今天还没记。仅统计 `SAVED`。 */
    fun overview(
        records: List<PoopRecord>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Overview {
        val saved = records.filter { it.status == RecordStatus.SAVED }
        val today = localDate(now, zone)
        val todayStart = startOfDay(today, zone)
        val tomorrowStart = startOfDay(today.plusDays(1), zone)
        val weekStartDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekStart = startOfDay(weekStartDate, zone)

        val todayCount = saved.count { it.occurredAt >= todayStart && it.occurredAt < tomorrowStart }
        val weekCount = saved.count { it.occurredAt >= weekStart && it.occurredAt < tomorrowStart }
        val lastOccurredAt = saved.maxOfOrNull { it.occurredAt }
        val notRecordedToday = todayCount == 0

        return Overview(
            todayCount = todayCount,
            weekCount = weekCount,
            sinceLastText = lastOccurredAt?.let { intervalText(now - it) },
            streakDays = streakDays(saved, today, zone),
            notRecordedToday = notRecordedToday,
            hintKey = if (notRecordedToday) Copy.KEY_TODAY_NOT_RECORDED else null,
        )
    }

    /**
     * 连续记录天数：按自然日累计，当天有 >= 1 条 `SAVED` 即 +1；断档一天归零。
     * 今天尚未记录时从昨天开始回溯（昨天有记录 → 1 天）。
     */
    fun streakDays(saved: List<PoopRecord>, today: LocalDate, zone: ZoneId): Int {
        val days = saved.map { localDate(it.occurredAt, zone) }.toSet()
        var cursor = if (today in days) today else today.minusDays(1)
        var streak = 0
        while (cursor in days) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * 最大余数法补齐 100%：各分组先取整数下限，余数按小数部分从大到小补 1，
     * 平手按枚举序（下标升序）稳定分配。`total` 为 0 时全部为 0。
     */
    fun shareWithLargestRemainder(counts: List<Int>, total: Int): List<Int> {
        if (total <= 0) return counts.map { 0 }
        val percents = counts.map { it * 100 / total }.toMutableList()
        val remainders = counts.map { it * 100 % total }
        var deficit = 100 - percents.sum()
        val order = counts.indices
            .filter { counts[it] > 0 }
            .sortedWith(compareByDescending<Int> { remainders[it] }.thenBy { it })
        var cursor = 0
        while (deficit > 0 && order.isNotEmpty()) {
            percents[order[cursor % order.size]] += 1
            deficit -= 1
            cursor += 1
        }
        return percents
    }

    /** 距上次间隔文案：`12 小时前` / `1 天 3 小时前`。 */
    fun intervalText(deltaMillis: Long): String {
        val delta = if (deltaMillis < 0L) 0L else deltaMillis
        val days = delta / 86_400_000L
        val hours = (delta % 86_400_000L) / 3_600_000L
        return when {
            days > 0L && hours > 0L -> "${days} 天 ${hours} 小时前"
            days > 0L -> "${days} 天前"
            hours > 0L -> "${hours} 小时前"
            else -> "不到 1 小时前"
        }
    }

    /** 时间窗区间（含首尾毫秒）：本地时区自然日，含当天。 */
    fun window(range: StatsRange, now: Long, zone: ZoneId): LongRange {
        val today = localDate(now, zone)
        val start = startOfDay(today.minusDays(range.days - 1L), zone)
        val end = startOfDay(today.plusDays(1), zone) - 1L
        return start..end
    }

    private fun savedIn(
        records: List<PoopRecord>,
        range: StatsRange,
        now: Long,
        zone: ZoneId,
    ): List<PoopRecord> {
        val window = window(range, now, zone)
        return records.filter { it.status == RecordStatus.SAVED && it.occurredAt in window }
    }

    private fun localDate(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun startOfDay(date: LocalDate, zone: ZoneId): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()
}
