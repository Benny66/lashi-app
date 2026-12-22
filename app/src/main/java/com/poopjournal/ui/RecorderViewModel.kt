package com.poopjournal.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.poopjournal.data.SettingsStore
import com.poopjournal.domain.Copy
import com.poopjournal.domain.EntryKind
import com.poopjournal.domain.JournalStore
import com.poopjournal.domain.Motion
import com.poopjournal.domain.Recorder
import com.poopjournal.domain.RecorderContext
import com.poopjournal.domain.RecorderEffect
import com.poopjournal.domain.RecorderEvent
import com.poopjournal.domain.RecorderMode
import com.poopjournal.domain.RecorderState
import com.poopjournal.domain.Settings

/**
 * 记录器状态持有者：只做「事件 → reducer → 执行副作用指令」，
 * 不写任何业务分支（规则都在 `domain/Recorder.kt`）。
 */
class RecorderViewModel(
    private val context: Context,
    private val store: JournalStore,
    private val prefs: SettingsStore,
    private val vibrateOnce: () -> Unit = {},
) : ViewModel() {

    var state by mutableStateOf(RecorderState())
        private set

    var message by mutableStateOf<String?>(null)

    /** 拦截时气泡轻摆的触发序号（每次自增即播放一次；降级档改描边闪烁）。 */
    var shakeTrigger by mutableStateOf(0)
        private set

    /** 帧率降级提示只出现一次。 */
    var degradedNoticeShown by mutableStateOf(false)
        private set

    private val frameMonitor = MotionFrameMonitor()
    private var savedCallback: ((String?) -> Unit)? = null
    private var editCallback: ((String) -> Unit)? = null
    private var ctx: RecorderContext = RecorderContext(now = 0L)

    fun start(
        entry: EntryKind,
        recordId: String? = null,
        onSaved: (String?) -> Unit,
        onEdit: (String) -> Unit,
    ) {
        savedCallback = onSaved
        editCallback = onEdit
        val now = System.currentTimeMillis()
        val settings = prefs.load()
        val history = store.saved()
        val editing = recordId?.let { store.get(it) }
        val pendingDraft = if (editing == null) store.draft()?.takeIf { it.hasAnySelection } else null
        ctx = RecorderContext(
            now = now,
            lastSavedCreatedAt = history.maxOfOrNull { it.createdAt },
            customSceneHistory = settings.customSceneHistory,
            editing = editing,
        )
        state = Recorder.initial(
            now = now,
            history = history,
            editing = editing,
            pendingDraft = pendingDraft,
            entry = entry,
            mode = if (settings.listMode) RecorderMode.LIST else RecorderMode.VISUAL,
            motionTier = tierFor(settings),
        )
    }

    fun onEvent(event: RecorderEvent, now: Long = System.currentTimeMillis()) {
        val before = state
        ctx = ctx.copy(now = now)
        val reduction = Recorder.reduce(state, event, ctx)
        state = reduction.state
        if (event is RecorderEvent.PressSave && state.blockKey != null) shakeTrigger += 1
        reduction.effects.forEach { effect -> handle(effect, now) }
        autoSaveDraft(before, now)
    }

    private fun handle(effect: RecorderEffect, now: Long) {
        when (effect) {
            is RecorderEffect.Persist -> {
                try {
                    if (ctx.editing != null) store.update(effect.record, now) else store.save(effect.record)
                    onEvent(RecorderEvent.SaveCommitted(effect.record), now)
                } catch (t: Throwable) {
                    message = Copy.SAVE_FAILED
                    onEvent(RecorderEvent.SaveFailed, now)
                }
            }

            RecorderEffect.ClearDraft -> store.clearDraft()
            is RecorderEffect.PersistDraft -> store.putDraft(effect.draft)
            is RecorderEffect.NavigateBack -> savedCallback?.invoke(effect.highlightId)
            is RecorderEffect.Notify -> message = effect.message
            RecorderEffect.VibrateOnce -> if (prefs.load().vibrateEnabled) vibrateOnce()
            is RecorderEffect.OpenEdit -> editCallback?.invoke(effect.recordId)
        }
    }

    /** 有任意选择且未保存时落草稿（单条覆盖）。 */
    private fun autoSaveDraft(before: RecorderState, now: Long) {
        if (state.saved || state.draft == before.draft) return
        if (!state.draft.hasAnySelection) return
        store.putDraft(state.draft.copy(updatedAt = now))
    }

    /** 帧耗时回传：连续 2 秒 <30fps 自动降级并只提示一次。 */
    fun onFrame(frameNanos: Long, nowNanos: Long) {
        if (!frameMonitor.onFrame(frameNanos, nowNanos)) return
        val settings = prefs.load()
        onEvent(
            RecorderEvent.SetMotionTier(Motion.tierFor(settings.motionOverride, animatorScaleZero(), true)),
            nowNanos / 1_000_000L,
        )
        if (!degradedNoticeShown) {
            degradedNoticeShown = true
            message = Copy.MOTION_REDUCED_HINT
        }
    }

    /** 渲染投影（可视化 / 列表共用同一份 sections、进度与校验）。 */
    fun projection(): com.poopjournal.domain.RecorderProjection = Recorder.project(state, ctx)

    fun formSnapshot(): com.poopjournal.domain.FormSnapshot = Recorder.formSnapshot(state, ctx)

    fun consumeMessage() {
        message = null
    }

    fun tierFor(settings: Settings) =
        Motion.tierFor(settings.motionOverride, animatorScaleZero(), frameMonitor.degraded)

    private fun animatorScaleZero(): Boolean = runCatching {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

    override fun onCleared() {
        savedCallback = null
        editCallback = null
    }
}
