package com.poopjournal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Ease
import com.poopjournal.domain.PercentShare
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.SceneEaseCell
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stats
import com.poopjournal.domain.StatsRange
import com.poopjournal.ui.design.AppCard
import com.poopjournal.ui.design.AppIcon
import com.poopjournal.ui.design.AppIconView
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.ChipState
import com.poopjournal.ui.design.DonutRing
import com.poopjournal.ui.design.DonutSegment
import com.poopjournal.ui.design.EmptyState
import com.poopjournal.ui.design.FilledCountLabel
import com.poopjournal.ui.design.HeatCell
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.design.HeatLegend
import com.poopjournal.ui.design.HeatLevels
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.PupuUiIcon
import com.poopjournal.ui.design.PupuUiPose
import com.poopjournal.ui.design.SectionHeader
import com.poopjournal.ui.design.StatBar
import com.poopjournal.ui.design.StickerChip

/** 条形图的展示映射（纯函数，供 `PresenterTest` 断言：`count` / `percent` 直取 `Stats`，不重算）。 */
data class StatsBarModel(
    val label: String,
    val count: Int,
    val percent: Int,
    val fraction: Float,
) {
    companion object {
        /** `fraction = percent / 100f`；不做任何四舍五入与重新分配。 */
        fun of(label: String, share: PercentShare<*>): StatsBarModel = StatsBarModel(
            label = label,
            count = share.count,
            percent = share.percent,
            fraction = share.percent / 100f,
        )
    }
}

/** 矩阵格的展示映射（纯函数）：档位**只由 `count`** 决定（`HeatLevels.of`），不按顺畅度分档。 */
data class HeatCellModel(
    val sceneLabel: String,
    val easeLabel: String,
    val count: Int,
    val level: Int,
    val smallSample: Boolean,
) {
    companion object {
        fun of(cell: SceneEaseCell): HeatCellModel = HeatCellModel(
            sceneLabel = cell.sceneLabel,
            easeLabel = cell.ease.label,
            count = cell.count,
            level = HeatLevels.of(cell.count),
            smallSample = cell.smallSample,
        )
    }
}

/**
 * 统计页（Tab 根页，design.md D7 第 5 项）。
 *
 * 概览卡 + 形状分布（近 7 / 30 天）+ 场景 × 顺畅度矩阵 + 便后感受分布；
 * 所有数字直接取 `Stats` 的返回值，页面不重算，也不出现「正常率 / 异常率」字样。
 */
@Composable
fun StatsScreen(
    records: List<PoopRecord>,
    now: Long,
) {
    val colors = LocalPoopColors.current
    val dark = isSystemInDarkTheme()
    var range by remember { mutableStateOf(StatsRange.LAST_7D) }
    val overview = Stats.overview(records, now)
    val shapes = Stats.shapeDistribution(records, range, now)
    val matrix = Stats.sceneEaseMatrix(records, StatsRange.LAST_30D, now)
    val feelings = Stats.feelingDistribution(records, StatsRange.LAST_30D, now)
    val series = listOf(colors.series1, colors.series2, colors.series3, colors.series4, colors.series5)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Root(title = Copy.SCREEN_STATS)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md),
        ) {
            // ---- 概览 ----
            SectionHeader(title = Copy.STATS_OVERVIEW, mascot = { PupuUi.Icon(PupuUiIcon.OVERVIEW) })
            AppCard(modifier = Modifier.fillMaxWidth(), mascot = { PupuUi.Peek(44.dp) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = Copy.STATS_TODAY_COUNT,
                            style = PoopType.labelS.style.copy(color = colors.inkMuted),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = overview.todayCount.toString(),
                                style = PoopType.display.style.copy(color = colors.ink),
                            )
                            Spacer(Modifier.width(PoopSpace.xs2))
                            AppIconView(
                                icon = AppIcon.RECORD,
                                size = 22.dp,
                                tint = colors.primaryText,
                                contentDescription = null,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.padding(end = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
                    ) {
                        OverviewStat(Copy.STATS_WEEK_COUNT, overview.weekCount.toString())
                        OverviewStat(Copy.STATS_STREAK, "${overview.streakDays} ${Copy.STATS_STREAK_SUFFIX}")
                    }
                }
                overview.sinceLastText?.let { since ->
                    Text(
                        text = "${Copy.STATS_SINCE_LAST} $since",
                        style = PoopType.labelS.style.copy(color = colors.inkMuted),
                        modifier = Modifier.padding(top = PoopSpace.xs2),
                    )
                }
                if (overview.notRecordedToday) {
                    Text(
                        text = Copy.TODAY_NOT_RECORDED,
                        style = PoopType.label.style.copy(color = colors.amberNotice),
                        modifier = Modifier.padding(top = PoopSpace.xs1),
                    )
                }
                if (overview.isEmpty) {
                    Text(
                        text = Copy.STATS_EMPTY,
                        style = PoopType.labelS.style.copy(color = colors.inkMuted),
                        modifier = Modifier.padding(top = PoopSpace.xs1),
                    )
                }
            }

            // ---- 形状分布 ----
            SectionHeader(title = Copy.STATS_SHAPE, mascot = { PupuUi.Icon(PupuUiIcon.SHAPE) })
            Row(horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2)) {
                StickerChip(
                    text = Copy.RANGE_7D,
                    state = if (range == StatsRange.LAST_7D) ChipState.Selected else ChipState.Rest,
                    tonal = true,
                    onClick = { range = StatsRange.LAST_7D },
                )
                StickerChip(
                    text = Copy.RANGE_30D,
                    state = if (range == StatsRange.LAST_30D) ChipState.Selected else ChipState.Rest,
                    tonal = true,
                    onClick = { range = StatsRange.LAST_30D },
                )
            }
            Spacer(Modifier.width(PoopSpace.xs2))
            AppCard(modifier = Modifier.fillMaxWidth()) {
                if (shapes.isEmpty) {
                    EmptyState(
                        title = Copy.STATS_EMPTY,
                        body = Copy.IP_EMPTY_STATS_BODY,
                        pose = PupuUiPose.PAT,
                        artSize = 96.dp,
                    )
                } else {
                    FilledCountLabel(text = shapes.filledLabel)
                    val visible = shapes.shares.filter { it.count > 0 }
                    if (visible.size >= 2) {
                        Spacer(Modifier.width(PoopSpace.xs2))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            DonutRing(
                                total = shapes.total,
                                caption = Copy.STATS_SHAPE,
                                segments = visible.mapIndexed { index, share ->
                                    DonutSegment(
                                        value = share.count,
                                        color = series[index % series.size],
                                    )
                                },
                            )
                        }
                        Spacer(Modifier.width(PoopSpace.xs2))
                    }
                    visible.forEachIndexed { index, share ->
                        val model = StatsBarModel.of(share.key.label, share)
                        StatBar(
                            label = model.label,
                            count = model.count,
                            percent = model.percent,
                            fillColor = series[index % series.size],
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }

            // ---- 场景 × 顺畅度 ----
            SectionHeader(title = Copy.STATS_SCENE_EASE, mascot = { PupuUi.Icon(PupuUiIcon.SCENE) })
            AppCard(modifier = Modifier.fillMaxWidth()) {
                if (matrix.isEmpty) {
                    EmptyState(
                        title = Copy.STATS_EMPTY,
                        body = Copy.IP_EMPTY_STATS_BODY,
                        pose = PupuUiPose.SLEEP,
                        artSize = 96.dp,
                    )
                } else {
                    FilledCountLabel(text = matrix.filledLabel)
                    Spacer(Modifier.width(PoopSpace.xs2))
                    HeatGrid(cells = matrix.cells)
                    Spacer(Modifier.width(PoopSpace.xs2))
                    HeatLegend()
                    if (matrix.cells.any { it.smallSample }) {
                        Text(
                            text = Copy.SAMPLE_TOO_SMALL,
                            style = PoopType.labelS.style.copy(color = colors.amberNotice),
                            modifier = Modifier.padding(top = PoopSpace.xs1),
                        )
                    }
                }
            }

            // ---- 便后感受 ----
            SectionHeader(title = Copy.STATS_FEELING, mascot = { PupuUi.Icon(PupuUiIcon.FEELING) })
            AppCard(modifier = Modifier.fillMaxWidth()) {
                if (feelings.isEmpty) {
                    EmptyState(
                        title = Copy.STATS_EMPTY,
                        body = Copy.IP_EMPTY_STATS_BODY,
                        pose = PupuUiPose.WATER,
                        artSize = 96.dp,
                    )
                } else {
                    FilledCountLabel(text = feelings.filledLabel)
                    feelings.shares.filter { it.count > 0 }.forEach { share ->
                        val model = StatsBarModel.of(share.key.label, share)
                        StatBar(
                            label = model.label,
                            count = model.count,
                            percent = model.percent,
                            leadingIcon = AppIcon.MOOD,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(PoopSpace.md))
        }
    }
}

@Composable
private fun OverviewStat(label: String, value: String) {
    val colors = LocalPoopColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = PoopType.labelS.style.copy(color = colors.inkMuted))
        Spacer(Modifier.width(PoopSpace.xs2))
        Text(text = value, style = PoopType.bodyM.mediumStyle.copy(color = colors.ink))
    }
}

/** 矩阵：行 = 场景、列 = 4 档顺畅度；格内只按样本数分档（`HeatLevels.of(count)`）。 */
@Composable
private fun HeatGrid(cells: List<SceneEaseCell>) {
    val colors = LocalPoopColors.current
    val scenes = cells.map { it.sceneLabel }.distinct()
    val eases = Ease.entries

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.weight(1.2f))
        eases.forEach { ease ->
            Text(
                text = ease.label,
                style = PoopType.labelS.style.copy(color = colors.inkMuted),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }

    scenes.forEach { scene ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = scene,
                style = PoopType.bodyS.style.copy(color = colors.ink),
                modifier = Modifier.weight(1.2f),
            )
            eases.forEach { ease ->
                val cell = cells.firstOrNull { it.sceneLabel == scene && it.ease == ease }
                val model = cell?.let { HeatCellModel.of(it) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                ) {
                    HeatCell(count = model?.count ?: 0)
                }
            }
        }
    }
}
