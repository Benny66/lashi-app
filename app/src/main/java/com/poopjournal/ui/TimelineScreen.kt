package com.poopjournal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Overview
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Render
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.design.AppCard
import com.poopjournal.ui.design.AppIcon
import com.poopjournal.ui.design.AppIconView
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.ChipState
import com.poopjournal.ui.design.EmptyState
import com.poopjournal.ui.design.ExpressionGlyph
import com.poopjournal.ui.design.IconButton
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopStroke
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.PrimaryButton
import com.poopjournal.ui.design.PupuUiIcon
import com.poopjournal.ui.design.PupuUiPose
import com.poopjournal.ui.design.QuietButton
import com.poopjournal.ui.design.RecorderArt
import com.poopjournal.ui.design.SectionHeader
import com.poopjournal.ui.design.ShapeGlyph
import com.poopjournal.ui.design.ShapePalette
import com.poopjournal.ui.design.StickerChip
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 首页时间线（Tab 根页，design.md D7 第 2 项）。
 *
 * `AppTopBar.Root` + 日历图标按钮 → 概览卡（图形化）→ 日期筛选条 → 分组卡片 / 空态与示例卡
 * → 底部固定「记一笔」主按钮。撤销浮层与底栏由宿主（`JournalApp`）渲染。
 */
@Composable
fun TimelineScreen(
    overview: Overview,
    filtered: List<PoopRecord>,
    groups: List<TimelineGroup>,
    empty: Boolean,
    showSample: Boolean,
    sample: PoopRecord?,
    highlighted: Highlight?,
    now: Long,
    filterDate: LocalDate?,
    onRecord: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onShare: (PoopRecord) -> Unit,
    onDismissSample: () -> Unit,
    onClearFilter: () -> Unit,
    onCalendar: () -> Unit,
) {
    val colors = LocalPoopColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Root(
            title = Copy.SCREEN_TIMELINE,
            actions = {
                IconButton(
                    icon = AppIcon.CALENDAR,
                    contentDescription = Copy.SCREEN_TIMELINE_CALENDAR,
                    onClick = onCalendar,
                )
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md),
        ) {
            Spacer(Modifier.height(PoopSpace.xs2))
            OverviewCard(overview)

            if (filterDate != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = PoopSpace.xs2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$filterDate · ${filtered.size}",
                        style = PoopType.bodyS.style.copy(color = colors.ink),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        icon = AppIcon.CLOSE,
                        contentDescription = Copy.CLOSE,
                        onClick = onClearFilter,
                        iconSize = 18.dp,
                    )
                }
            }

            if (empty) {
                EmptyState(
                    title = Copy.HOME_EMPTY,
                    body = Copy.IP_EMPTY_TIMELINE_BODY,
                    pose = PupuUiPose.WRITE,
                    modifier = Modifier.padding(top = PoopSpace.xs2),
                )
                if (showSample && sample != null) {
                    SampleCard(sample, onDismissSample)
                }
            }

            groups.forEach { group ->
                SectionHeader(title = group.label, mascot = { PupuUi.Icon(PupuUiIcon.TODAY) })
                group.records.forEach { record ->
                    RecordCard(
                        record = record,
                        highlighted = highlighted?.isActive(now) == true && highlighted.recordId == record.id,
                        onEdit = { onEdit(record.id) },
                        onDelete = { onDelete(record.id) },
                        onShare = { onShare(record) },
                    )
                }
            }

            Spacer(Modifier.height(PoopSpace.md))
        }

        PrimaryButton(
            text = Copy.RECORD_ENTRY,
            onClick = onRecord,
            leading = { PupuUi.Pencil(22.dp) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs2),
        )
    }
}

/** 概览卡：今日次数 hero 数字 + 本周次数 / 连续记录天数 + 距上次 + 中性提示。 */
@Composable
private fun OverviewCard(overview: Overview) {
    val colors = LocalPoopColors.current
    AppCard(modifier = Modifier.fillMaxWidth(), mascot = { PupuUi.Peek(44.dp) }) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                        size = 24.dp,
                        tint = colors.primaryText,
                        contentDescription = null,
                    )
                }
            }
            Column(
                modifier = Modifier.padding(end = 40.dp),
                verticalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
            ) {
                MiniStat(Copy.STATS_WEEK_COUNT, overview.weekCount.toString())
                MiniStat(Copy.STATS_STREAK, "${overview.streakDays} ${Copy.STATS_STREAK_SUFFIX}")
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
}

@Composable
private fun MiniStat(label: String, value: String) {
    val colors = LocalPoopColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = PoopType.labelS.style.copy(color = colors.inkMuted))
        Spacer(Modifier.width(PoopSpace.xs2))
        Text(text = value, style = PoopType.bodyM.mediumStyle.copy(color = colors.ink))
    }
}

/** 记录卡的展示映射（纯函数，供 `PresenterTest` 断言）。 */
data class RecordCardModel(
    val id: String,
    val timeText: String,
    val shapeGlyph: ShapeGlyph,
    val colorTone: ColorTone,
    val colorLabel: String,
    val chips: List<String>,
    val expressionGlyph: ExpressionGlyph,
    val captionText: String?,
    val noteText: String?,
    val needsFeeling: Boolean,
    val needsNote: Boolean,
    val showsNeutralNotice: Boolean,
) {
    companion object {
        private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        /** `PoopRecord` → 卡片呈现字段；字段与记录一一对应，不做任何判定或重算。 */
        fun of(record: PoopRecord, zone: ZoneId = ZoneId.systemDefault()): RecordCardModel {
            val hints = TimelineStateBuilder.cardHints(record)
            val feeling = record.feeling
            val expression = feeling
                ?.let { Render.expressionFor(it) }
                ?: Render.defaultExpression(record.ease)
            return RecordCardModel(
                id = record.id,
                timeText = TIME_FORMAT.format(Instant.ofEpochMilli(record.occurredAt).atZone(zone)),
                shapeGlyph = RecorderArt.glyphFor(record.shape),
                colorTone = record.color,
                colorLabel = record.color.label,
                chips = buildList {
                    add(record.ease.label)
                    record.duration?.let { add(it.label) }
                    val customScene = record.sceneCustom?.takeIf { it.isNotBlank() }
                    add(customScene ?: record.scene?.label ?: Copy.UNRECORDED_SCENE)
                },
                expressionGlyph = RecorderArt.expressionGlyph(expression),
                captionText = feeling?.let { Copy.feelingLine(it) },
                noteText = record.note?.takeIf { it.isNotBlank() },
                needsFeeling = hints.needsFeeling,
                needsNote = hints.needsNote,
                showsNeutralNotice = hints.showsNeutralNotice,
            )
        }
    }
}

/** 记录卡：中性提示条（可折叠）+ 形状缩略 + 色点 + 只读胶囊 + 感受台词 + 缺项胶囊 + 操作区。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordCard(
    record: PoopRecord,
    highlighted: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
) {
    val colors = LocalPoopColors.current
    val model = remember(record) { RecordCardModel.of(record) }
    var noticeExpanded by remember { mutableStateOf(true) }

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = PoopSpace.xs1),
        highlighted = highlighted,
        onClick = onEdit,
    ) {
        if (model.showsNeutralNotice) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PoopRadius.smShape)
                    .background(colors.amberContainer)
                    .clickable {
                        noticeExpanded = !noticeExpanded
                    }
                    .padding(horizontal = PoopSpace.xs2, vertical = PoopSpace.xs1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (noticeExpanded) Copy.COLOR_NOTICE else Copy.COLOR_NOTICE.take(8),
                    style = PoopType.label.style.copy(color = colors.amberNotice),
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.rotate(if (noticeExpanded) 270f else 90f)) {
                    AppIconView(
                        icon = AppIcon.CHEVRON,
                        size = 14.dp,
                        tint = colors.amberNotice,
                        contentDescription = null,
                    )
                }
            }
            Spacer(Modifier.height(PoopSpace.xs2))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = model.timeText,
                style = PoopType.bodyM.mediumStyle.copy(color = colors.ink),
            )
            Spacer(Modifier.width(PoopSpace.xs2))
            ShapeThumb(shape = record.shape, tone = record.color, size = 36.dp)
            Spacer(Modifier.width(PoopSpace.xs2))
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(PoopRadius.fullShape)
                    .background(ShapePalette.of(model.colorTone, isSystemInDarkTheme())),
            )
            Spacer(Modifier.width(PoopSpace.xs1))
            Text(
                text = model.colorLabel,
                style = PoopType.label.style.copy(color = colors.ink),
            )
        }

        Spacer(Modifier.height(PoopSpace.xs2))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
            verticalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
        ) {
            model.chips.forEach { chip -> ReadOnlyChip(chip) }
        }

        model.captionText?.let { caption ->
            Spacer(Modifier.height(PoopSpace.xs2))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(
                    icon = AppIcon.MOOD,
                    size = 18.dp,
                    tint = colors.primaryText,
                    contentDescription = null,
                )
                Spacer(Modifier.width(PoopSpace.xs1))
                Text(
                    text = caption,
                    style = PoopType.bodyS.style.copy(color = colors.ink),
                )
            }
        }

        model.noteText?.let { note ->
            Spacer(Modifier.height(PoopSpace.xs1))
            Text(
                text = note,
                style = PoopType.bodyS.style.copy(color = colors.inkMuted),
            )
        }

        if (model.needsFeeling || model.needsNote) {
            Spacer(Modifier.height(PoopSpace.xs1))
            Row(
                horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (model.needsFeeling) {
                    StickerChip(
                        text = Copy.SUPPLEMENT_FEELING,
                        state = ChipState.Rest,
                        tonal = true,
                        onClick = onEdit,
                        icon = AppIcon.MOOD,
                        iconSize = 14.dp,
                    )
                }
                if (model.needsNote) {
                    StickerChip(
                        text = Copy.SUPPLEMENT_NOTE,
                        state = ChipState.Rest,
                        tonal = true,
                        onClick = onEdit,
                        icon = AppIcon.NOTE,
                        iconSize = 14.dp,
                    )
                }
            }
        }

        Spacer(Modifier.height(PoopSpace.xs1))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietButton(
                text = Copy.SHARE,
                onClick = onShare,
                icon = AppIcon.SHARE,
                textStyle = PoopType.label.style,
            )
            Spacer(Modifier.weight(1f))
            QuietButton(
                text = Copy.DELETE,
                onClick = onDelete,
                icon = AppIcon.TRASH,
                textStyle = PoopType.label.style,
                contentColor = colors.inkMuted,
            )
        }
    }
}

/** 只读胶囊（`StickerChip` 的只读态：`surfaceAlt` 底 + 1.5dp `outlineStrong` 描边 + `label`/`ink`）。 */
@Composable
private fun ReadOnlyChip(text: String) {
    val colors = LocalPoopColors.current
    Box(
        modifier = Modifier
            .clip(PoopRadius.fullShape)
            .background(colors.surfaceAlt)
            .border(width = PoopStroke.outline, color = colors.outlineStrong, shape = PoopRadius.fullShape)
            .padding(horizontal = PoopSpace.xs2, vertical = PoopSpace.xs1),
    ) {
        Text(
            text = text,
            style = PoopType.label.style.copy(color = colors.ink),
            maxLines = 1,
        )
    }
}

/** 空态示例卡：不落库、不进统计（`SAMPLE_BADGE` + `SAMPLE_HINT` + 可删除）。 */
@Composable
private fun SampleCard(sample: PoopRecord, onDismiss: () -> Unit) {
    val colors = LocalPoopColors.current
    val model = remember(sample) { RecordCardModel.of(sample) }
    AppCard(modifier = Modifier.fillMaxWidth(), mascot = { PupuUi.Icon(PupuUiIcon.EXAMPLE) }) {
        Row(
            modifier = Modifier.padding(end = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = Copy.SAMPLE_BADGE,
                style = PoopType.labelS.mediumStyle.copy(color = colors.amberNotice),
                modifier = Modifier
                    .clip(PoopRadius.fullShape)
                    .background(colors.amberContainer)
                    .padding(horizontal = PoopSpace.xs2, vertical = 2.dp),
            )
            Spacer(Modifier.weight(1f))
            QuietButton(
                text = Copy.SAMPLE_DELETE,
                onClick = onDismiss,
                textStyle = PoopType.labelS.style,
                contentColor = colors.inkMuted,
            )
        }
        Spacer(Modifier.height(PoopSpace.xs1))
        Text(
            text = Copy.SAMPLE_HINT,
            style = PoopType.bodyS.style.copy(color = colors.inkMuted),
        )
        Spacer(Modifier.height(PoopSpace.xs2))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = model.timeText, style = PoopType.bodyM.mediumStyle.copy(color = colors.ink))
            Spacer(Modifier.width(PoopSpace.xs2))
            ShapeThumb(shape = sample.shape, tone = sample.color, size = 32.dp)
            Spacer(Modifier.width(PoopSpace.xs2))
            Text(
                text = model.colorLabel,
                style = PoopType.label.style.copy(color = colors.ink),
            )
            Spacer(Modifier.width(PoopSpace.xs1))
            Text(
                text = model.chips.firstOrNull().orEmpty(),
                style = PoopType.label.style.copy(color = colors.inkMuted),
            )
        }
        model.captionText?.let { caption ->
            Spacer(Modifier.height(PoopSpace.xs1))
            Text(text = caption, style = PoopType.bodyS.style.copy(color = colors.inkMuted))
        }
    }
}
