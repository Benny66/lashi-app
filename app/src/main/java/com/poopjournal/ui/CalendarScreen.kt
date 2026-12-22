package com.poopjournal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.Copy
import com.poopjournal.domain.PoopRecord
import com.poopjournal.ui.design.AppIcon
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.PupuUiIcon
import com.poopjournal.ui.design.CalendarGridMetrics
import com.poopjournal.ui.design.IconButton
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopStroke
import com.poopjournal.ui.design.PoopType
import java.time.LocalDate
import java.time.YearMonth

/** 星期表头（一 ~ 日）。 */
private val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

/** 底部统计行前缀 / 后缀（数值由 `marks.size` 给出）。 */
private const val MONTH_SUMMARY_PREFIX = "本月 "
private const val MONTH_SUMMARY_SUFFIX = " 天有记录"

/**
 * 日历回看（二级页，design.md D7 第 6 项）：`AppTopBar.Sub` → 月份行（两个 `IconButton(CHEVRON)`）
 * → 星期表头 → 格高 **48dp** 的 7 列网格（标记为日期下方的 `decorDot` 圆点）→ 底部「本月 N 天有记录」。
 * 行为不变：只标记「当天至少 1 条 SAVED」，点选日期筛选时间线。
 */
@Composable
fun CalendarScreen(
    records: List<PoopRecord>,
    zone: java.time.ZoneId,
    selectedDate: LocalDate?,
    onPickDate: (LocalDate) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalPoopColors.current
    var month by remember { mutableStateOf(YearMonth.from(selectedDate ?: LocalDate.now())) }
    val marks = TimelineStateBuilder.calendarMarks(records, month, zone)
    val firstOfMonth = month.atDay(1)
    val leading = firstOfMonth.dayOfWeek.value - 1
    val days = month.lengthOfMonth()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Sub(title = Copy.SCREEN_TIMELINE_CALENDAR, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = PoopSpace.xs2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    icon = AppIcon.CHEVRON,
                    contentDescription = Copy.PREV_MONTH,
                    onClick = { month = month.minusMonths(1) },
                    rotationDeg = 180f,
                )
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PupuUi.Icon(PupuUiIcon.TODAY)
                    Spacer(Modifier.width(PoopSpace.xs1))
                    Text(
                        text = month.toString(),
                        style = PoopType.titleM.style.copy(color = colors.ink),
                        textAlign = TextAlign.Center,
                    )
                }
                IconButton(
                    icon = AppIcon.CHEVRON,
                    contentDescription = Copy.NEXT_MONTH,
                    onClick = { month = month.plusMonths(1) },
                )
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAY_LABELS.forEach { label ->
                    Text(
                        text = label,
                        style = PoopType.labelS.style.copy(color = colors.inkMuted),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(PoopSpace.xs1))

            val cells: List<LocalDate?> = List(leading) { null } + (1..days).map { month.atDay(it) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        week.forEach { date ->
                            if (date == null) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                DayCell(
                                    date = date,
                                    marked = date in marks,
                                    selected = selectedDate == date,
                                    onClick = { onPickDate(date) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Spacer(Modifier.height(PoopSpace.sm))
            Text(
                text = "$MONTH_SUMMARY_PREFIX${marks.size}$MONTH_SUMMARY_SUFFIX",
                style = PoopType.labelS.style.copy(color = colors.inkMuted),
            )
            Spacer(Modifier.height(PoopSpace.md))
        }
    }
}

/** 日期格：高 48dp（D10）；选中态三重（`primaryContainer` 填充 + `emphasis` 描边 + `onPrimaryContainer` 文字）。 */
@Composable
private fun DayCell(
    date: LocalDate,
    marked: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPoopColors.current
    Box(
        modifier = modifier
            .height(CalendarGridMetrics.CELL_HEIGHT_DP.dp)
            .clip(PoopRadius.smShape)
            .background(if (selected) colors.primaryContainer else colors.surface)
            .border(
                width = if (selected) PoopStroke.emphasis else PoopStroke.hairline,
                color = if (selected) colors.primary else colors.outlineCard,
                shape = PoopRadius.smShape,
            )
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = date.dayOfMonth.toString(),
                style = PoopType.label.style.copy(
                    color = if (selected) colors.onPrimaryContainer else colors.ink,
                ),
            )
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(PoopRadius.fullShape)
                    .background(if (marked) colors.decorDot else colors.surface.copy(alpha = 0f)),
            )
        }
    }
}
