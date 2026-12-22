package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Draft
import com.poopjournal.domain.Ease
import com.poopjournal.domain.ErrorKeys
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.FocusGroup
import com.poopjournal.domain.GroupState
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Posture
import com.poopjournal.domain.Recorder
import com.poopjournal.domain.RecorderContext
import com.poopjournal.domain.RecorderEffect
import com.poopjournal.domain.RecorderEvent
import com.poopjournal.domain.RecorderReduction
import com.poopjournal.domain.RecorderState
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import com.poopjournal.domain.Validate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorderStateReducerTest {

    private val now = 1_700_000_000_000L // 分钟对齐以外的当前时间
    private val minute = 60_000L

    private fun ctx(
        lastSavedCreatedAt: Long? = now - 10 * minute,
        newId: () -> String = { "uuid-1" },
    ) = RecorderContext(
        now = now,
        lastSavedCreatedAt = lastSavedCreatedAt,
        customSceneHistory = emptyList(),
        newId = newId,
    )

    private fun run(state: RecorderState, events: List<RecorderEvent>, context: RecorderContext = ctx()): RecorderReduction {
        var current = RecorderReduction(state)
        events.forEach { event ->
            val next = Recorder.reduce(current.state, event, context)
            current = RecorderReduction(next.state, current.effects + next.effects)
        }
        return current
    }

    private fun persists(reduction: RecorderReduction): List<RecorderEffect.Persist> =
        reduction.effects.filterIsInstance<RecorderEffect.Persist>()

    // ---- 拦截不写库 ----

    @Test
    fun saveBlockedWhenRequiredMissingAndWritesNothing() {
        val state = Recorder.initial(now, history = emptyList())
        val result = run(state, listOf(RecorderEvent.PickShape(Shape.SMOOTH), RecorderEvent.PressSave))

        assertTrue("必填未满不得写库", persists(result).isEmpty())
        assertEquals(FocusGroup.COLOR, result.state.focus)
        assertEquals(GroupState.BLOCKED, result.state.statuses[FocusGroup.COLOR])
        assertNotNull(result.state.blockKey)
        assertEquals(listOf("颜色", "顺畅度"), result.state.missingLabels)
        val notify = result.effects.filterIsInstance<RecorderEffect.Notify>()
        assertEquals(listOf("还差：颜色、顺畅度"), notify.map { it.message })
    }

    @Test
    fun blockedGroupJumpsToFirstMissingOne() {
        val state = Recorder.initial(now)
        val result = run(state, listOf(RecorderEvent.PressSave))
        assertEquals(FocusGroup.SHAPE, result.state.focus)
        assertEquals(GroupState.BLOCKED, result.state.statuses[FocusGroup.SHAPE])
        assertEquals(listOf("形状", "颜色", "顺畅度"), result.state.missingLabels)
    }

    // ---- 自动前进不循环 ----

    @Test
    fun autoAdvanceFollowsShapeColorEaseAndDoesNotLoop() {
        var state = Recorder.initial(now)
        state = Recorder.reduce(state, RecorderEvent.PickShape(Shape.SMOOTH), ctx()).state
        assertEquals(FocusGroup.COLOR, state.focus)
        state = Recorder.reduce(state, RecorderEvent.PickColor(ColorTone.BROWN), ctx()).state
        assertEquals(FocusGroup.EASE, state.focus)
        state = Recorder.reduce(state, RecorderEvent.PickEase(Ease.SMOOTH), ctx()).state
        assertEquals("最后一组选完不循环", FocusGroup.EASE, state.focus)
        assertEquals(GroupState.SELECTED, state.statuses[FocusGroup.SHAPE])
        assertEquals(GroupState.SKIPPED, state.statuses[FocusGroup.FEELING])
    }

    @Test
    fun repeatedPickDoesNotUnselectAndKeepsProgress() {
        var state = Recorder.initial(now)
        state = Recorder.reduce(state, RecorderEvent.PickShape(Shape.SMOOTH), ctx()).state
        val firstStatuses = state.statuses
        state = Recorder.reduce(state, RecorderEvent.PickShape(Shape.SOFT_BLOB), ctx()).state
        assertEquals(Shape.SOFT_BLOB, state.draft.shape)
        assertEquals(GroupState.SELECTED, state.statuses[FocusGroup.SHAPE])
        assertEquals(firstStatuses[FocusGroup.COLOR], state.statuses[FocusGroup.COLOR])
        assertEquals(FocusGroup.COLOR, state.focus)
    }

    // ---- 保存幂等：连点 5 次只 1 条 ----

    @Test
    fun fiveSaveClicksProduceExactlyOneRecord() {
        var state = Recorder.initial(now, history = emptyList())
        state = Recorder.reduce(state, RecorderEvent.PickShape(Shape.SMOOTH), ctx()).state
        state = Recorder.reduce(state, RecorderEvent.PickColor(ColorTone.BROWN), ctx()).state
        state = Recorder.reduce(state, RecorderEvent.PickEase(Ease.SMOOTH), ctx()).state

        var persistCount = 0
        var lastRecord: PoopRecord? = null
        repeat(5) {
            val reduction = Recorder.reduce(state, RecorderEvent.PressSave, ctx())
            persistCount += persists(reduction).size
            persists(reduction).firstOrNull()?.let { lastRecord = it.record }
            state = reduction.state
        }
        assertEquals(1, persistCount)
        assertEquals("uuid-1", lastRecord?.id)
        assertTrue(state.saving)
        assertTrue(state.savedInInteraction)
    }

    @Test
    fun savingStateBlocksFurtherEdits() {
        var state = Recorder.initial(now)
        state = run(
            state,
            listOf(
                RecorderEvent.PickShape(Shape.SMOOTH),
                RecorderEvent.PickColor(ColorTone.BROWN),
                RecorderEvent.PickEase(Ease.SMOOTH),
                RecorderEvent.PressSave,
            ),
        ).state
        val locked = Recorder.reduce(state, RecorderEvent.PickShape(Shape.WATERY), ctx()).state
        assertEquals(Shape.SMOOTH, locked.draft.shape)
    }

    @Test
    fun saveCommittedClearsDraftAndNavigatesBackWithHighlight() {
        val saved = run(
            Recorder.initial(now),
            listOf(
                RecorderEvent.PickShape(Shape.SMOOTH),
                RecorderEvent.PickColor(ColorTone.BROWN),
                RecorderEvent.PickEase(Ease.SMOOTH),
                RecorderEvent.PressSave,
            ),
        )
        val record = persists(saved).single().record
        val committed = Recorder.reduce(saved.state, RecorderEvent.SaveCommitted(record), ctx())
        assertFalse(committed.state.saving)
        assertTrue(committed.state.saved)
        assertEquals(record.id, committed.state.pendingHighlightId)
        assertTrue(committed.effects.contains(RecorderEffect.ClearDraft))
        assertEquals(RecorderEffect.NavigateBack(record.id), committed.effects.last())
        // 保存成功后不刷新交互：再点保存不再产生写入
        val again = Recorder.reduce(committed.state, RecorderEvent.PressSave, ctx())
        assertTrue(persists(again).isEmpty())
    }

    @Test
    fun saveFailedAllowsRetryWithNewKey() {
        val ids = ArrayDeque(listOf("uuid-a", "uuid-b"))
        val context = ctx(newId = { ids.removeFirst() })
        var state = Recorder.initial(now)
        state = run(
            state,
            listOf(
                RecorderEvent.PickShape(Shape.SMOOTH),
                RecorderEvent.PickColor(ColorTone.BROWN),
                RecorderEvent.PickEase(Ease.SMOOTH),
                RecorderEvent.PressSave,
            ),
            context,
        ).state
        val failed = Recorder.reduce(state, RecorderEvent.SaveFailed, context).state
        assertFalse(failed.saving)
        assertFalse(failed.savedInInteraction)
        assertNull(failed.saveId)
        val retry = Recorder.reduce(failed, RecorderEvent.PressSave, context)
        assertEquals(1, persists(retry).size)
        assertEquals("uuid-b", persists(retry).first().saveId)
    }

    // ---- 5 分钟防重三选一 ----

    @Test
    fun duplicateWindowPromptsAndAcceptsAnother() {
        val context = ctx(lastSavedCreatedAt = now - (4 * minute + 59_000L))
        var state = Recorder.initial(now)
        state = run(
            state,
            listOf(
                RecorderEvent.PickShape(Shape.SMOOTH),
                RecorderEvent.PickColor(ColorTone.BROWN),
                RecorderEvent.PickEase(Ease.SMOOTH),
            ),
            context,
        ).state

        val prompted = Recorder.reduce(state, RecorderEvent.PressSave, context)
        assertTrue("4:59 应命中防重窗口", persists(prompted).isEmpty())
        assertNotNull(prompted.state.duplicatePrompt)
        assertEquals(now - (4 * minute + 59_000L), prompted.state.duplicatePrompt?.lastCreatedAt)

        val accepted = Recorder.reduce(prompted.state, RecorderEvent.AcceptAnother, context)
        assertEquals(1, persists(accepted).size)
        assertNull(accepted.state.duplicatePrompt)
    }

    @Test
    fun outsideWindowSavesDirectly() {
        val context = ctx(lastSavedCreatedAt = now - (5 * minute + 1_000L))
        var state = Recorder.initial(now)
        state = run(
            state,
            listOf(
                RecorderEvent.PickShape(Shape.SMOOTH),
                RecorderEvent.PickColor(ColorTone.BROWN),
                RecorderEvent.PickEase(Ease.SMOOTH),
            ),
            context,
        ).state
        val result = Recorder.reduce(state, RecorderEvent.PressSave, context)
        assertNull(result.state.duplicatePrompt)
        assertEquals(1, persists(result).size)
    }

    @Test
    fun cancelDuplicateWritesNothing() {
        val context = ctx(lastSavedCreatedAt = now - minute)
        var state = Recorder.initial(now)
        state = run(
            state,
            listOf(
                RecorderEvent.PickShape(Shape.SMOOTH),
                RecorderEvent.PickColor(ColorTone.BROWN),
                RecorderEvent.PickEase(Ease.SMOOTH),
            ),
            context,
        ).state
        val prompted = Recorder.reduce(state, RecorderEvent.PressSave, context).state
        val cancelled = Recorder.reduce(prompted, RecorderEvent.CancelDuplicate, context)
        assertTrue(persists(cancelled).isEmpty())
        assertNull(cancelled.state.duplicatePrompt)
        assertFalse(cancelled.state.savedInInteraction)
    }

    @Test
    fun chooseEditLastOpensExistingRecordWithoutWriting() {
        val context = ctx(lastSavedCreatedAt = now - minute)
        var state = Recorder.initial(now)
        state = run(
            state,
            listOf(
                RecorderEvent.PickShape(Shape.SMOOTH),
                RecorderEvent.PickColor(ColorTone.BROWN),
                RecorderEvent.PickEase(Ease.SMOOTH),
            ),
            context,
        ).state
        val prompted = Recorder.reduce(state, RecorderEvent.PressSave, context).state
        val edited = Recorder.reduce(prompted, RecorderEvent.ChooseEditLast("last-id"), context)
        assertTrue(persists(edited).isEmpty())
        assertEquals("last-id", edited.state.editTargetId)
        assertEquals(RecorderEffect.OpenEdit("last-id"), edited.effects.last())
    }

    // ---- 草稿继续 / 丢弃 ----

    @Test
    fun draftPromptContinueRestoresSelections() {
        val pending = Draft(shape = Shape.SMOOTH, color = ColorTone.GREEN)
        val state = Recorder.initial(now, pendingDraft = pending)
        assertNotNull(state.draftPrompt)
        assertNull("草稿未确认前不预填选值", state.draft.shape)
        val blocked = Recorder.reduce(state, RecorderEvent.PressSave, ctx())
        assertTrue("草稿弹窗未处理前不得保存", persists(blocked).isEmpty())

        val continued = Recorder.reduce(state, RecorderEvent.ContinueDraft, ctx())
        assertEquals(Shape.SMOOTH, continued.state.draft.shape)
        assertEquals(ColorTone.GREEN, continued.state.draft.color)
        assertNull(continued.state.draftPrompt)
        assertEquals(FocusGroup.EASE, continued.state.focus)
    }

    @Test
    fun draftPromptDiscardClearsDraftAndStartsFresh() {
        val pending = Draft(shape = Shape.SMOOTH, color = ColorTone.GREEN)
        val state = Recorder.initial(now, pendingDraft = pending)
        val discarded = Recorder.reduce(state, RecorderEvent.DiscardDraft, ctx())
        assertNull(discarded.state.draftPrompt)
        assertNull(discarded.state.draft.shape)
        assertNull(discarded.state.draft.color)
        assertEquals(FocusGroup.SHAPE, discarded.state.focus)
        assertTrue(discarded.effects.contains(RecorderEffect.ClearDraft))
    }

    // ---- 默认继承 ----

    @Test
    fun initialInheritsOnlyPostureStoolAndScene() {
        val history = listOf(
            testRecord(
                id = "last",
                occurredAt = now - 2 * 3_600_000L,
                shape = Shape.WATERY,
                color = ColorTone.GREEN,
                ease = Ease.VERY_EFFORTFUL,
                feeling = Feeling.UNWELL,
                posture = Posture.SIT,
                stool = Stool.USED,
                scene = Scene.COMPANY,
            ),
        )
        val state = Recorder.initial(now, history = history)
        assertEquals(Posture.SIT, state.draft.posture)
        assertEquals(Stool.USED, state.draft.stool)
        assertEquals(Scene.COMPANY, state.draft.scene)
        assertNull(state.draft.shape)
        assertNull(state.draft.color)
        assertNull(state.draft.ease)
        assertNull(state.draft.feeling)
        assertEquals(FocusGroup.SHAPE, state.focus)
    }

    @Test
    fun initialSkipsTrashedHistory() {
        val trashed = testRecord(
            id = "trashed",
            occurredAt = now - 3_600_000L,
            posture = Posture.SIT,
            stool = Stool.USED,
            scene = Scene.OUTDOOR,
            status = com.poopjournal.domain.RecordStatus.TRASHED,
            deletedAt = now - 1_800_000L,
        )
        val state = Recorder.initial(now, history = listOf(trashed))
        assertNull(state.draft.posture)
        assertNull(state.draft.scene)
    }

    @Test
    fun editingPrefillsAllFieldsAndKeepsId() {
        val existing = testRecord(
            id = "rec-1",
            occurredAt = now - 3_600_000L,
            shape = Shape.CRACKED,
            color = ColorTone.YELLOW,
            ease = Ease.EFFORTFUL,
            feeling = Feeling.NEUTRAL,
            posture = Posture.SQUAT,
            scene = Scene.HOME,
            note = "原备注",
        )
        val state = Recorder.initial(now, editing = existing)
        assertEquals("rec-1", state.editingId)
        assertEquals(Shape.CRACKED, state.draft.shape)
        assertEquals(ColorTone.YELLOW, state.draft.color)
        assertEquals(Ease.EFFORTFUL, state.draft.ease)
        assertEquals(Feeling.NEUTRAL, state.draft.feeling)
        assertEquals("原备注", state.draft.note)
        assertEquals(existing.occurredAt, state.occurredAt)
    }

    @Test
    fun editingSaveBumpsVersionAndKeepsIdentity() {
        val existing = testRecord(
            id = "rec-1",
            occurredAt = Validate.floorToMinute(now - 3_600_000L),
            shape = Shape.SMOOTH,
            color = ColorTone.BROWN,
            ease = Ease.SMOOTH,
            createdAt = Validate.floorToMinute(now - 3_600_000L),
            updatedAt = Validate.floorToMinute(now - 3_600_000L),
            version = 2,
        )
        val context = RecorderContext(now = now, editing = existing, newId = { "ignored" })
        var state = Recorder.initial(now, editing = existing)
        state = Recorder.reduce(state, RecorderEvent.PickEase(Ease.EFFORTFUL), context).state
        val result = Recorder.reduce(state, RecorderEvent.PressSave, context)
        val saved = persists(result).first().record
        assertEquals("rec-1", saved.id)
        assertEquals(3, saved.version)
        assertEquals(now, saved.updatedAt)
        assertEquals(existing.occurredAt, saved.occurredAt)
        assertEquals(Ease.EFFORTFUL, saved.ease)
    }

    // ---- 发生时间回退 ----

    @Test
    fun occurredAtLaterThanNowFallsBackWithMessage() {
        var state = Recorder.initial(now)
        val lastValid = state.lastValidOccurredAt
        val result = Recorder.reduce(state, RecorderEvent.SetOccurredAt(now + 10 * minute), ctx())
        assertEquals(lastValid, result.state.occurredAt)
        assertEquals(ErrorKeys.TIME_AFTER_NOW, result.state.timeErrorKey)
        assertEquals(RecorderEffect.Notify("不能晚于现在"), result.effects.last())
        assertEquals(lastValid, result.state.draft.occurredAt)
    }

    @Test
    fun occurredAtEarlierThanNowIsAcceptedAndKeepsOtherFields() {
        var state = Recorder.initial(now)
        state = Recorder.reduce(state, RecorderEvent.PickShape(Shape.SMOOTH), ctx()).state
        val earlier = now - 2 * 3_600_000L
        val result = Recorder.reduce(state, RecorderEvent.SetOccurredAt(earlier), ctx())
        assertNull(result.state.timeErrorKey)
        assertEquals(Validate.floorToMinute(earlier), result.state.occurredAt)
        assertEquals(Shape.SMOOTH, result.state.draft.shape)
        assertEquals(FocusGroup.COLOR, result.state.focus)
    }

    // ---- 旋转不改字段 / 不改焦点 ----

    @Test
    fun rotationNeverTouchesDraftOrFocus() {
        var state = Recorder.initial(now)
        state = Recorder.reduce(state, RecorderEvent.PickShape(Shape.SMOOTH), ctx()).state
        val draftBefore = state.draft
        val focusBefore = state.focus

        var rotated = state
        repeat(15) { rotated = Recorder.reduce(rotated, RecorderEvent.DragRotate(6f), ctx()).state }
        assertEquals(90f, rotated.rotation.angleDeg, 0.01f)
        assertEquals(draftBefore, rotated.draft)
        assertEquals(focusBefore, rotated.focus)

        var settling = rotated
        var frames = 0
        while (!settling.rotation.settled && frames < 60) {
            settling = Recorder.reduce(settling, RecorderEvent.TickRotation, ctx()).state
            frames += 1
        }
        assertTrue("应在 600ms（36 帧）内回正", settling.rotation.settled && frames <= 36)
        assertEquals(0f, settling.rotation.angleDeg, 0.001f)
        assertEquals(draftBefore, settling.draft)
        assertEquals(focusBefore, settling.focus)
    }

    @Test
    fun reducedMotionTierSnapsBackImmediately() {
        var state = Recorder.initial(now, motionTier = MotionTier.REDUCED)
        state = Recorder.reduce(state, RecorderEvent.DragRotate(120f), ctx()).state
        val released = Recorder.reduce(state, RecorderEvent.ReleaseRotation, ctx()).state
        assertTrue(released.rotation.settled)
        assertEquals(0f, released.rotation.angleDeg, 0.001f)
    }

    @Test
    fun veryEffortfulEaseRequestsOneVibration() {
        var state = Recorder.initial(now)
        val result = Recorder.reduce(state, RecorderEvent.PickEase(Ease.VERY_EFFORTFUL), ctx())
        assertTrue(result.effects.contains(RecorderEffect.VibrateOnce))
        val calm = Recorder.reduce(state, RecorderEvent.PickEase(Ease.EASY), ctx())
        assertFalse(calm.effects.contains(RecorderEffect.VibrateOnce))
    }

    // ---- 选填归一化 ----

    @Test
    fun stoolIsDroppedWhenPostureIsSquat() {
        var state = Recorder.initial(now)
        state = Recorder.reduce(state, RecorderEvent.SetPosture(Posture.SIT), ctx()).state
        state = Recorder.reduce(state, RecorderEvent.SetStool(Stool.USED), ctx()).state
        assertEquals(Stool.USED, state.draft.stool)
        state = Recorder.reduce(state, RecorderEvent.SetPosture(Posture.SQUAT), ctx()).state
        assertNull("蹲便时脚凳必须归一化为空", state.draft.stool)
    }

    @Test
    fun noneMarkerClearsOtherMarkers() {
        var state = Recorder.initial(now)
        state = Recorder.reduce(
            state,
            RecorderEvent.SetMarkers(setOf(com.poopjournal.domain.Marker.MUCUS, com.poopjournal.domain.Marker.NONE)),
            ctx(),
        ).state
        assertEquals(setOf(com.poopjournal.domain.Marker.NONE), state.draft.abnormalMarkers)
    }

    @Test
    fun noteIsTruncatedToTwoHundredChars() {
        var state = Recorder.initial(now)
        val long = "字".repeat(260)
        state = Recorder.reduce(state, RecorderEvent.SetNote(long), ctx()).state
        assertEquals(200, state.draft.note?.length)
    }

    @Test
    fun customSceneIsRejectedWhenTooLong() {
        var state = Recorder.initial(now)
        val tooLong = "字".repeat(11)
        state = Recorder.reduce(state, RecorderEvent.SetScene(Scene.OTHER, tooLong), ctx()).state
        assertEquals(Scene.OTHER, state.draft.scene)
        assertNull("超长自定义场景不得写入", state.draft.sceneCustom)
    }
}
