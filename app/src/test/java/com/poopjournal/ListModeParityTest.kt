package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Ease
import com.poopjournal.domain.FocusGroup
import com.poopjournal.domain.Recorder
import com.poopjournal.domain.RecorderContext
import com.poopjournal.domain.RecorderEvent
import com.poopjournal.domain.RecorderMode
import com.poopjournal.domain.RecorderState
import com.poopjournal.domain.Shape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 简洁列表模式与可视化模式必须消费同一个 `RecorderState` + reducer：
 * 同一组输入下，两模式输出的字段、校验结果、进度文案与拦截提示完全一致；
 * 唯一的差别是列表模式不渲染中心主体（`subject == null`）。
 */
class ListModeParityTest {

    private val now = 1_700_000_000_000L
    private val ctx = RecorderContext(now = now, lastSavedCreatedAt = now - 3_600_000L, newId = { "uuid-1" })

    private fun initial(mode: RecorderMode): RecorderState =
        Recorder.initial(now = now, history = emptyList(), mode = mode)

    private fun apply(state: RecorderState, events: List<RecorderEvent>): RecorderState {
        var current = state
        events.forEach { event -> current = Recorder.reduce(current, event, ctx).state }
        return current
    }

    private val script = listOf(
        RecorderEvent.PickShape(Shape.SMOOTH),
        RecorderEvent.PickColor(ColorTone.BROWN),
        RecorderEvent.PickEase(Ease.SMOOTH),
        RecorderEvent.PickFeeling(com.poopjournal.domain.Feeling.RELIEVED),
    )

    @Test
    fun sameScriptProducesIdenticalFieldsInBothModes() {
        val visual = apply(initial(RecorderMode.VISUAL), script)
        val list = apply(initial(RecorderMode.LIST), script)

        assertEquals(visual.draft, list.draft)
        assertEquals(visual.focus, list.focus)
        assertEquals(visual.statuses, list.statuses)
        assertEquals(visual.occurredAt, list.occurredAt)
        assertEquals(Shape.SMOOTH, list.draft.shape)
        assertEquals(ColorTone.BROWN, list.draft.color)
        assertEquals(Ease.SMOOTH, list.draft.ease)
    }

    @Test
    fun projectionsShareSectionsProgressAndValidation() {
        val visual = Recorder.project(apply(initial(RecorderMode.VISUAL), script), ctx)
        val list = Recorder.project(apply(initial(RecorderMode.LIST), script), ctx)

        assertEquals(visual.sections, list.sections)
        assertEquals(visual.groups, list.groups)
        assertEquals(visual.progressText, list.progressText)
        assertEquals(visual.saveEnabled, list.saveEnabled)
        assertEquals(visual.blockingMessage, list.blockingMessage)
        assertEquals(visual.quickBarText, list.quickBarText)
        assertEquals(visual.form, list.form)
        assertEquals(visual.occurredAt, list.occurredAt)
        assertEquals(RecorderMode.VISUAL, visual.mode)
        assertEquals(RecorderMode.LIST, list.mode)
    }

    @Test
    fun onlyVisualModeRendersSubjectAndEffects() {
        val visual = Recorder.project(apply(initial(RecorderMode.VISUAL), script), ctx)
        val list = Recorder.project(apply(initial(RecorderMode.LIST), script), ctx)

        assertNotNull("可视化模式必须有中心主体规格", visual.subject)
        assertNull("列表模式不渲染中心主体与动效", list.subject)
        assertEquals(Shape.SMOOTH, visual.subject?.shapeKey)
        assertEquals(Ease.SMOOTH, visual.subject?.action)
        assertFalse(visual.subject!!.placeholder)
    }

    @Test
    fun blockedSaveBehavesIdentically() {
        val partial = listOf(RecorderEvent.PickShape(Shape.SMOOTH))
        val visualState = apply(initial(RecorderMode.VISUAL), partial)
        val listState = apply(initial(RecorderMode.LIST), partial)

        val visualBlocked = Recorder.reduce(visualState, RecorderEvent.PressSave, ctx)
        val listBlocked = Recorder.reduce(listState, RecorderEvent.PressSave, ctx)

        assertEquals(visualBlocked.state.missingLabels, listBlocked.state.missingLabels)
        assertEquals(listOf("颜色", "顺畅度"), listBlocked.state.missingLabels)
        assertEquals(FocusGroup.COLOR, listBlocked.state.focus)
        assertEquals(visualBlocked.state.focus, listBlocked.state.focus)
        assertEquals(visualBlocked.effects, listBlocked.effects)
        assertTrue(visualBlocked.effects.none { it is com.poopjournal.domain.RecorderEffect.Persist })
        assertTrue(listBlocked.effects.none { it is com.poopjournal.domain.RecorderEffect.Persist })
    }

    @Test
    fun completeSaveProducesSameRecordInBothModes() {
        val visual = Recorder.reduce(apply(initial(RecorderMode.VISUAL), script), RecorderEvent.PressSave, ctx)
        val list = Recorder.reduce(apply(initial(RecorderMode.LIST), script), RecorderEvent.PressSave, ctx)

        val visualRecord = visual.effects.filterIsInstance<com.poopjournal.domain.RecorderEffect.Persist>().single().record
        val listRecord = list.effects.filterIsInstance<com.poopjournal.domain.RecorderEffect.Persist>().single().record
        assertEquals(visualRecord, listRecord)
        assertEquals(Shape.SMOOTH, listRecord.shape)
        assertEquals(ColorTone.BROWN, listRecord.color)
        assertEquals(Ease.SMOOTH, listRecord.ease)
        assertEquals(com.poopjournal.domain.Feeling.RELIEVED, listRecord.feeling)
    }

    @Test
    fun sectionsCoverAllFieldsInFixedOrder() {
        val sections = Recorder.project(initial(RecorderMode.LIST), ctx).sections
        assertEquals(
            listOf(FocusGroup.SHAPE, FocusGroup.COLOR, FocusGroup.EASE, FocusGroup.FEELING),
            sections.map { it.group },
        )
        assertEquals(listOf(7, 8, 4, 5), sections.map { it.options.size })
        assertEquals(listOf(false, false, false, true), sections.map { it.optional })
        assertEquals(
            listOf("硬球粒", "结块", "裂纹", "光滑", "软团", "糊状", "水样"),
            sections.first().options.map { it.label },
        )
        assertEquals(
            listOf("轻松", "顺畅", "费力", "很费力"),
            sections[2].options.map { it.label },
        )
    }

    @Test
    fun modeSwitchKeepsState() {
        val state = apply(initial(RecorderMode.VISUAL), script)
        val switched = Recorder.reduce(state, RecorderEvent.SetMode(RecorderMode.LIST), ctx).state
        assertEquals(RecorderMode.LIST, switched.mode)
        assertEquals(state.draft, switched.draft)
        assertEquals(state.focus, switched.focus)
        assertEquals(state.statuses, switched.statuses)
    }
}
