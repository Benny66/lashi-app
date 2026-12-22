package com.poopjournal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.FocusGroup
import com.poopjournal.domain.RecorderEvent
import com.poopjournal.domain.RecorderOption
import com.poopjournal.domain.Shape
import com.poopjournal.ui.design.AppSheet
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.ChipState
import com.poopjournal.ui.design.ListRow
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.SectionHeader
import com.poopjournal.ui.design.StickerChip

/**
 * 简洁列表模式（与可视化模式共用同一个 `RecorderState` + reducer，字段 / 校验 / 草稿 / 防重完全一致）：
 * `AppTopBar.Recorder`（无时间胶囊）→ `weight(1f)` 滚动区（`SectionHeader` + `StickerChip` 选项）→ 52dp 保存键贴底。
 * 不渲染中心主体与动效；字体放大到 200% 时可换行、可滚动，保存键固定不滚动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListRecorderScreen(
    viewModel: RecorderViewModel,
    lastSavedId: String?,
    onExit: () -> Unit,
    onSwitchMode: () -> Unit,
) {
    val state = viewModel.state
    val projection = viewModel.projection()
    val colors = LocalPoopColors.current
    var showOptional by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(state.draft.note.orEmpty()) }
    var sceneCustom by remember { mutableStateOf(state.draft.sceneCustom.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Recorder(
            title = Copy.RECORD_ENTRY,
            onClose = onExit,
            modeLabel = Copy.MODE_VISUAL,
            onModeToggle = onSwitchMode,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md),
        ) {
            projection.sections.forEach { section ->
                SectionHeader(title = section.title)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
                    verticalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
                ) {
                    section.options.forEach { option ->
                        StickerChip(
                            text = option.label,
                            state = if (option.selected) ChipState.Selected else ChipState.Rest,
                            onClick = { pickInList(viewModel, section.group, option) },
                            fieldName = section.group.label,
                            textStyle = PoopType.bodyL.style,
                            maxLines = 2,
                        )
                    }
                }
            }

            Spacer(Modifier.height(PoopSpace.xl))
            ListRow(
                icon = null,
                title = Copy.LIST_MODE_SECTION_OPTIONAL,
                onClick = { showOptional = true },
                showChevron = true,
            )
            Spacer(Modifier.height(PoopSpace.xs2))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = projection.quickBarText,
                    style = PoopType.label.style.copy(color = colors.inkMuted),
                )
            }
            Spacer(Modifier.height(PoopSpace.md))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            RecorderHints(
                blockingMessage = projection.blockingMessage,
                timeError = projection.timeError,
            )
            SaveButton(
                text = projection.progressText,
                saveEnabled = projection.saveEnabled,
                saving = state.saving,
                onClick = { viewModel.onEvent(RecorderEvent.PressSave) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs2),
            )
            Spacer(Modifier.height(PoopSpace.md))
        }
    }

    RecorderDialogs(
        state = state,
        lastSavedId = lastSavedId,
        onEvent = { event -> viewModel.onEvent(event) },
    )

    if (showOptional) {
        AppSheet(onDismiss = { showOptional = false }) {
            OptionalSheet(
                state = state,
                note = note,
                sceneCustom = sceneCustom,
                onNoteChange = { note = it },
                onSceneCustomChange = { sceneCustom = it },
                onEvent = { event -> viewModel.onEvent(event) },
                onClose = { showOptional = false },
            )
        }
    }
}

private fun pickInList(viewModel: RecorderViewModel, group: FocusGroup, option: RecorderOption) {
    when (group) {
        FocusGroup.SHAPE -> Shape.fromCode(option.value.toIntOrNull() ?: 0)
            ?.let { viewModel.onEvent(RecorderEvent.PickShape(it)) }

        FocusGroup.COLOR -> ColorTone.fromCode(option.value)?.let { viewModel.onEvent(RecorderEvent.PickColor(it)) }
        FocusGroup.EASE -> Ease.fromCode(option.value.toIntOrNull() ?: 0)
            ?.let { viewModel.onEvent(RecorderEvent.PickEase(it)) }

        FocusGroup.FEELING -> Feeling.fromCode(option.value)?.let { viewModel.onEvent(RecorderEvent.PickFeeling(it)) }
        FocusGroup.OPTIONAL -> Unit
    }
}
