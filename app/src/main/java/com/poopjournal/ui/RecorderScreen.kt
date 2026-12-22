package com.poopjournal.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.FocusGroup
import com.poopjournal.domain.GroupState
import com.poopjournal.domain.GroupStatus
import com.poopjournal.domain.Marker
import com.poopjournal.domain.Posture
import com.poopjournal.domain.Recorder
import com.poopjournal.domain.RecorderEvent
import com.poopjournal.domain.RecorderOption
import com.poopjournal.domain.RecorderProjection
import com.poopjournal.domain.RecorderState
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Stool
import com.poopjournal.domain.Render
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.design.AppDialog
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.AppIcon
import com.poopjournal.ui.design.AppIconView
import com.poopjournal.ui.design.AppSheet
import com.poopjournal.ui.design.AppTextField
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.PoopElevation
import com.poopjournal.ui.design.PoopMotion
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopStroke
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.QuietButton
import com.poopjournal.ui.design.SecondaryButton
import com.poopjournal.ui.design.StickerChip
import com.poopjournal.ui.design.ChipState
import androidx.compose.foundation.isSystemInDarkTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 可视化记录器（批次 2 主文件）。
 *
 * 所有取值来自 `Recorder.project(state)`（即 `renderSpec(state)` 的结果），UI 内不写业务分支：
 * `AppTopBar.Recorder` → 步进组指示 → 组引导语 → 舞台（`weight(1f)`，主体 + 贴纸气泡）→ 快捷条
 * → 提示区 → 52dp 保存键贴底（`navigationBarsPadding()`）。
 */
@Composable
fun RecorderScreen(
    viewModel: RecorderViewModel,
    lastSavedId: String?,
    onExit: () -> Unit,
    onSwitchMode: () -> Unit,
) {
    val state = viewModel.state
    val projection: RecorderProjection = viewModel.projection()
    val focusKey = state.focus
    val section = projection.sections.firstOrNull { it.group == focusKey }
        ?: projection.sections.first()
    val spec = projection.subject ?: fallbackSpec(state)
    val colors = LocalPoopColors.current
    val dark = isSystemInDarkTheme()

    var showOptional by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var optionalNote by remember { mutableStateOf(state.draft.note.orEmpty()) }
    var optionalSceneCustom by remember { mutableStateOf(state.draft.sceneCustom.orEmpty()) }

    LaunchedEffect(state.rotation.settled, state.rotation.angleDeg) {
        if (!state.rotation.settled) {
            delay(16)
            viewModel.onEvent(RecorderEvent.TickRotation)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Recorder(
            title = Copy.RECORD_ENTRY,
            onClose = onExit,
            modeLabel = Copy.MODE_LIST,
            onModeToggle = onSwitchMode,
            timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(state.occurredAt)),
            onTimeClick = { showTimePicker = true },
        )

        GroupIndicatorRow(
            groups = projection.groups,
            focus = focusKey,
            onFocus = { viewModel.onEvent(RecorderEvent.Focus(it)) },
        )

        Text(
            text = section.title,
            style = PoopType.bodyS.style.copy(color = colors.inkMuted),
            modifier = Modifier.padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs2),
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            RecorderStage(
                spec = spec,
                rotationDeg = state.rotation.angleDeg,
                tier = state.motionTier,
                onDragRotate = { delta -> viewModel.onEvent(RecorderEvent.DragRotate(delta)) },
                onReleaseRotation = { viewModel.onEvent(RecorderEvent.ReleaseRotation) },
                captionText = spec.captionKey?.let { Copy.byKey(it) },
                dark = dark,
            )
            if (section.group != FocusGroup.OPTIONAL) {
                BubbleTrack(
                    options = section.options,
                    fieldName = section.group.label,
                    shakeTrigger = viewModel.shakeTrigger,
                    tier = state.motionTier,
                    onPick = { option -> pick(viewModel, section.group, option) },
                )
            }
        }

        QuickBarRow(
            text = projection.quickBarText,
            onClick = { showOptional = true },
        )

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
                note = optionalNote,
                sceneCustom = optionalSceneCustom,
                onNoteChange = { optionalNote = it },
                onSceneCustomChange = { optionalSceneCustom = it },
                onEvent = { event -> viewModel.onEvent(event) },
                onClose = { showOptional = false },
            )
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            now = System.currentTimeMillis(),
            current = state.occurredAt,
            onPick = { candidate ->
                viewModel.onEvent(RecorderEvent.SetOccurredAt(candidate))
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

/** 可视化模式必然有 subject；兜底仅为防御（正常情况下不会走到）。 */
private fun fallbackSpec(state: RecorderState) =
    Render.spec(Recorder.renderInput(state), state.motionTier)

// ----------------------------------------------------------------- 步进组指示

@Composable
private fun GroupIndicatorRow(
    groups: List<GroupStatus>,
    focus: FocusGroup,
    onFocus: (FocusGroup) -> Unit,
) {
    val scrollable = LocalDensity.current.fontScale > 1.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = PoopSpace.md),
        horizontalArrangement = Arrangement.spacedBy(TrackGeometry.GROUP_INDICATOR_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        groups.filter { it.group != FocusGroup.OPTIONAL }.forEach { status ->
            GroupChip(
                label = status.group.label,
                state = status.state,
                current = status.group == focus,
                onClick = { onFocus(status.group) },
            )
        }
    }
}

/**
 * 步进组指示胶囊（`StickerChip` 尺寸变体）：视觉高 28dp、热区 48dp、横向内边距 8dp、间距 8dp；
 * 状态 = 已完成（`primaryContainer` + `CHECK`）/ 当前（`primary` 实心）/ 未完成（空心描边）/ 被拦截（琥珀）。
 */
@Composable
private fun GroupChip(
    label: String,
    state: GroupState,
    current: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalPoopColors.current
    val completed = state == GroupState.SELECTED
    val blocked = state == GroupState.BLOCKED
    val fill = when {
        blocked -> colors.amberContainer
        current -> colors.primary
        completed -> colors.primaryContainer
        else -> colors.surfaceAlt
    }
    val strokeColor = when {
        blocked -> colors.amberNotice
        current -> colors.primary
        completed -> colors.primary
        else -> colors.outlineCard
    }
    val strokeWidth = if (blocked || current || completed) PoopStroke.emphasis else PoopStroke.card
    val contentColor = when {
        blocked -> colors.amberNotice
        current -> colors.onPrimary
        completed -> colors.onPrimaryContainer
        else -> colors.inkMuted
    }
    Box(
        modifier = Modifier
            .sizeIn(minWidth = A11y.MIN_TOUCH.dp, minHeight = A11y.MIN_TOUCH.dp)
            .clip(PoopRadius.fullShape)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { selected = current },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(TrackGeometry.GROUP_INDICATOR_HEIGHT_DP.dp)
                .clip(PoopRadius.fullShape)
                .background(fill)
                .border(width = strokeWidth, color = strokeColor, shape = PoopRadius.fullShape)
                .padding(horizontal = PoopSpace.xs2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (completed) {
                AppIconView(icon = AppIcon.CHECK, size = 14.dp, tint = contentColor, contentDescription = null)
                Spacer(Modifier.width(PoopSpace.xs1))
            }
            Text(
                text = label,
                style = (if (current) PoopType.label.mediumStyle else PoopType.label.style)
                    .copy(color = contentColor),
                maxLines = 1,
            )
        }
    }
}

// ----------------------------------------------------------------- 快捷条

/** 快捷条：视觉高 32dp（`full`、虚线描边 6/4、`surfaceAlt` 底、尾部 `CHEVRON` 向下）；外层 48dp 热区。 */
@Composable
private fun QuickBarRow(text: String, onClick: () -> Unit) {
    val colors = LocalPoopColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(A11y.MIN_TOUCH.dp)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = PoopSpace.md)
            .semantics { contentDescription = A11y.quickBarAnnouncement(text) },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(TrackGeometry.QUICK_BAR_HEIGHT_DP.dp)
                .clip(PoopRadius.fullShape)
                .background(colors.surfaceAlt)
                .drawBehind {
                    drawRoundRect(
                        color = colors.outlineStrong,
                        style = Stroke(
                            width = PoopStroke.outline.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(6.dp.toPx(), 4.dp.toPx()),
                                0f,
                            ),
                        ),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                }
                .padding(start = PoopSpace.sm, end = PoopSpace.xs2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = PoopType.label.style.copy(color = colors.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(modifier = Modifier.rotate(90f)) {
                AppIconView(
                    icon = AppIcon.CHEVRON,
                    size = 16.dp,
                    tint = colors.ink,
                    contentDescription = null,
                )
            }
        }
    }
}

// ----------------------------------------------------------------- 提示区 + 保存键

@Composable
internal fun RecorderHints(blockingMessage: String?, timeError: String?) {
    if (blockingMessage == null && timeError == null) return
    val colors = LocalPoopColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs1),
    ) {
        if (blockingMessage != null) {
            Text(
                text = blockingMessage,
                style = PoopType.label.style.copy(color = colors.amberNotice),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        if (timeError != null) {
            Text(
                text = timeError,
                style = PoopType.label.style.copy(color = colors.amberNotice),
            )
        }
    }
}

/**
 * 保存键（三态）：可用 = `primary` + `onPrimary`；未满 = `surfaceAlt` + 2dp `outlineStrong` + `ink`（文案写明缺项）；
 * 保存中 = `primaryPressed` + `onPrimary` 且禁止连点。高 52dp（B.3）、`full` 圆角。
 */
@Composable
internal fun SaveButton(
    text: String,
    saveEnabled: Boolean,
    saving: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPoopColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !saving) 0.96f else 1f,
        animationSpec = tween(PoopMotion.press),
        label = "savePressScale",
    )
    val fill = when {
        saving -> colors.primaryPressed
        saveEnabled -> colors.primary
        else -> colors.surfaceAlt
    }
    val contentColor = if (saveEnabled || saving) colors.onPrimary else colors.ink
    Box(
        modifier = modifier
            .height(TrackGeometry.SAVE_BUTTON_HEIGHT_DP.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (saveEnabled || saving) PoopElevation.e1 else PoopElevation.e0,
                shape = PoopRadius.fullShape,
                clip = false,
            )
            .clip(PoopRadius.fullShape)
            .background(fill)
            .then(
                if (saveEnabled || saving) {
                    Modifier
                } else {
                    Modifier.border(
                        width = PoopStroke.emphasis,
                        color = colors.outlineStrong,
                        shape = PoopRadius.fullShape,
                    )
                },
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = !saving,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = PoopSpace.lg),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // IP 前导小铅笔：三态（缺项/就绪/保存中）都占位，仅降透明度，避免文字跳动
            Box(modifier = Modifier.alpha(if (saveEnabled || saving) 1f else 0.5f)) {
                PupuUi.Pencil(22.dp)
            }
            Spacer(Modifier.width(PoopSpace.xs2))
            Text(
                text = text,
                style = PoopType.bodyL.style.copy(color = contentColor),
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

// ----------------------------------------------------------------- 草稿 / 防重弹层

/** 草稿与防重弹层（可视化 / 列表模式共用；防重三按钮纵向排列）。 */
@Composable
internal fun RecorderDialogs(
    state: RecorderState,
    lastSavedId: String?,
    onEvent: (RecorderEvent) -> Unit,
) {
    state.draftPrompt?.let {
        AppDialog(
            title = Copy.DRAFT_PROMPT,
            body = Copy.PLACEHOLDER_UNSELECTED,
            onDismiss = { onEvent(RecorderEvent.DiscardDraft) },
            confirmLabel = Copy.DRAFT_CONTINUE,
            onConfirm = { onEvent(RecorderEvent.ContinueDraft) },
            dismissLabel = Copy.DRAFT_DISCARD,
            onDismissClick = { onEvent(RecorderEvent.DiscardDraft) },
        )
    }
    state.duplicatePrompt?.let {
        AppDialog(
            title = Copy.DUPLICATE_PROMPT,
            body = Copy.PLACEHOLDER_UNSELECTED,
            onDismiss = { onEvent(RecorderEvent.CancelDuplicate) },
            confirmLabel = Copy.DUPLICATE_ANOTHER,
            onConfirm = { onEvent(RecorderEvent.AcceptAnother) },
            dismissLabel = Copy.DUPLICATE_CANCEL,
            onDismissClick = { onEvent(RecorderEvent.CancelDuplicate) },
            stacked = true,
            extraContent = {
                if (lastSavedId != null) {
                    QuietButton(
                        text = Copy.DUPLICATE_EDIT_LAST,
                        onClick = { onEvent(RecorderEvent.ChooseEditLast(lastSavedId)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(PoopSpace.xs2))
                }
            },
        )
    }
}

// ----------------------------------------------------------------- 选填面板

/** 选填面板内容（可视化 / 列表模式共用，放在 `AppSheet` 里，自身可滚动）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OptionalSheet(
    state: RecorderState,
    note: String,
    sceneCustom: String,
    onNoteChange: (String) -> Unit,
    onSceneCustomChange: (String) -> Unit,
    onEvent: (RecorderEvent) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalPoopColors.current
    Text(
        text = Copy.OPTIONAL_TITLE,
        style = PoopType.titleM.style.copy(color = colors.ink),
        modifier = Modifier.padding(top = PoopSpace.xs2, bottom = PoopSpace.xs1),
    )

    OptionalLabel(Copy.FIELD_POSTURE)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
        verticalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
    ) {
        Posture.entries.forEach { posture ->
            StickerChip(
                text = posture.label,
                state = if (state.draft.posture == posture) ChipState.Selected else ChipState.Rest,
                onClick = { onEvent(RecorderEvent.SetPosture(posture)) },
                fieldName = Copy.FIELD_POSTURE,
            )
        }
        StickerChip(
            text = Copy.OPTIONAL_TITLE,
            state = if (state.draft.posture == null) ChipState.Selected else ChipState.Rest,
            onClick = { onEvent(RecorderEvent.SetPosture(null)) },
            fieldName = Copy.FIELD_POSTURE,
        )
    }

    if (state.draft.posture == Posture.SIT) {
        OptionalLabel(Copy.FIELD_STOOL)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
            verticalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
        ) {
            Stool.entries.forEach { stool ->
                StickerChip(
                    text = stool.label,
                    state = if (state.draft.stool == stool) ChipState.Selected else ChipState.Rest,
                    onClick = { onEvent(RecorderEvent.SetStool(stool)) },
                    fieldName = Copy.FIELD_STOOL,
                )
            }
        }
    }

    OptionalLabel(Copy.FIELD_SCENE)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
        verticalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
    ) {
        Scene.entries.forEach { scene ->
            StickerChip(
                text = scene.label,
                state = if (state.draft.scene == scene) ChipState.Selected else ChipState.Rest,
                onClick = { onEvent(RecorderEvent.SetScene(scene, sceneCustom)) },
                fieldName = Copy.FIELD_SCENE,
            )
        }
    }
    if (state.draft.scene == Scene.OTHER) {
        val tooLong = sceneCustom.length > SCENE_CUSTOM_MAX
        AppTextField(
            value = sceneCustom,
            onValueChange = { value ->
                onSceneCustomChange(value)
                onEvent(RecorderEvent.SetScene(Scene.OTHER, value))
            },
            label = Copy.SCENE_CUSTOM_HINT,
            isError = tooLong,
            supportingText = if (tooLong) Copy.SCENE_CUSTOM_HINT else null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = PoopSpace.xs2),
        )
    }

    OptionalLabel(Copy.FIELD_MARKERS)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
        verticalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
    ) {
        Marker.entries.forEach { marker ->
            val selected = marker in state.draft.abnormalMarkers
            StickerChip(
                text = marker.label,
                state = if (selected) ChipState.Selected else ChipState.Rest,
                onClick = {
                    val next = if (selected) {
                        state.draft.abnormalMarkers - marker
                    } else {
                        state.draft.abnormalMarkers + marker
                    }
                    onEvent(RecorderEvent.SetMarkers(next))
                },
                fieldName = Copy.FIELD_MARKERS,
            )
        }
    }

    OptionalLabel(Copy.FIELD_DURATION)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
        verticalArrangement = Arrangement.spacedBy(PoopSpace.xs1),
    ) {
        DurationBucket.entries.forEach { bucket ->
            StickerChip(
                text = bucket.label,
                state = if (state.draft.duration == bucket) ChipState.Selected else ChipState.Rest,
                onClick = { onEvent(RecorderEvent.SetDuration(bucket)) },
                fieldName = Copy.FIELD_DURATION,
            )
        }
    }
    if (state.draft.duration == DurationBucket.GT10) {
        Text(
            text = Copy.LONG_SIT_HINT,
            style = PoopType.label.style.copy(color = colors.amberNotice),
            modifier = Modifier.padding(top = PoopSpace.xs1),
        )
    }

    OptionalLabel(Copy.FIELD_NOTE)
    val noteTooLong = note.length >= NOTE_MAX
    AppTextField(
        value = note,
        onValueChange = { value ->
            onNoteChange(value)
            onEvent(RecorderEvent.SetNote(value))
        },
        label = Copy.FIELD_NOTE,
        singleLine = false,
        isError = noteTooLong,
        supportingText = if (noteTooLong) Copy.NOTE_TOO_LONG else null,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(PoopSpace.md))
    SecondaryButton(
        text = Copy.OPTIONAL_CONFIRM,
        onClick = onClose,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(PoopSpace.md))
}

private const val SCENE_CUSTOM_MAX = 10
private const val NOTE_MAX = 200

@Composable
private fun OptionalLabel(text: String) {
    Text(
        text = text,
        style = PoopType.titleS.style.copy(color = LocalPoopColors.current.ink),
        modifier = Modifier.padding(top = PoopSpace.sm, bottom = PoopSpace.xs1),
    )
}

// ----------------------------------------------------------------- 时间选择器

/** 时间选择器（`AppDialog`）：小时框 label = `Copy.TIME_HOUR`、分钟框 label = `Copy.TIME_MINUTE`。 */
@Composable
private fun TimePickerDialog(
    now: Long,
    current: Long,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var hour by remember {
        mutableStateOf(SimpleDateFormat("HH", Locale.getDefault()).format(Date(current)).toIntOrNull() ?: 0)
    }
    var minute by remember {
        mutableStateOf(SimpleDateFormat("mm", Locale.getDefault()).format(Date(current)).toIntOrNull() ?: 0)
    }
    AppDialog(
        title = Copy.FIELD_OCCURRED_AT,
        onDismiss = onDismiss,
        confirmLabel = Copy.CONFIRM,
        onConfirm = {
            onPick(startOfToday(now) + hour * 3_600_000L + minute * 60_000L)
        },
        dismissLabel = Copy.CANCEL,
        extraContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2)) {
                QuietButton(
                    text = Copy.TIME_EARLIER_TODAY,
                    onClick = { onPick(current - 3_600_000L) },
                    textStyle = PoopType.label.style,
                )
                QuietButton(
                    text = Copy.TIME_YESTERDAY,
                    onClick = { onPick(current - 24 * 3_600_000L) },
                    textStyle = PoopType.label.style,
                )
            }
            Spacer(Modifier.height(PoopSpace.xs2))
            Row(horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2)) {
                AppTextField(
                    value = hour.toString(),
                    onValueChange = { value -> hour = value.toIntOrNull()?.coerceIn(0, 23) ?: 0 },
                    label = Copy.TIME_HOUR,
                    modifier = Modifier.weight(1f),
                )
                AppTextField(
                    value = minute.toString(),
                    onValueChange = { value -> minute = value.toIntOrNull()?.coerceIn(0, 59) ?: 0 },
                    label = Copy.TIME_MINUTE,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    )
}

private fun startOfToday(now: Long): Long {
    val calendar = java.util.Calendar.getInstance()
    calendar.timeInMillis = now
    calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
    calendar.set(java.util.Calendar.MINUTE, 0)
    calendar.set(java.util.Calendar.SECOND, 0)
    calendar.set(java.util.Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}

private fun pick(viewModel: RecorderViewModel, group: FocusGroup, option: RecorderOption) {
    when (group) {
        FocusGroup.SHAPE -> Shape_fromCode(option.value)?.let { viewModel.onEvent(RecorderEvent.PickShape(it)) }
        FocusGroup.COLOR -> ColorTone.fromCode(option.value)?.let { viewModel.onEvent(RecorderEvent.PickColor(it)) }
        FocusGroup.EASE -> com.poopjournal.domain.Ease.fromCode(option.value.toIntOrNull() ?: 0)
            ?.let { viewModel.onEvent(RecorderEvent.PickEase(it)) }

        FocusGroup.FEELING -> com.poopjournal.domain.Feeling.fromCode(option.value)
            ?.let { viewModel.onEvent(RecorderEvent.PickFeeling(it)) }

        FocusGroup.OPTIONAL -> Unit
    }
}

private fun Shape_fromCode(code: String) =
    com.poopjournal.domain.Shape.fromCode(code.toIntOrNull() ?: 0)
