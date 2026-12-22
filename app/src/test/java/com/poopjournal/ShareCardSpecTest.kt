package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.ShareCardDefaults
import com.poopjournal.domain.ShareCardSpec
import com.poopjournal.domain.ShareField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ShareCardSpecTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun at(month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(2024, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun canvasIs1080By1920() {
        val spec = ShareCardDefaults.default()
        assertEquals(1080, spec.widthPx)
        assertEquals(1920, spec.heightPx)
        assertEquals(ShareCardDefaults.WIDTH_PX, spec.widthPx)
        assertEquals(ShareCardDefaults.HEIGHT_PX, spec.heightPx)
    }

    @Test
    fun defaultVisibleFields() {
        val spec = ShareCardDefaults.default()
        assertEquals(
            setOf(
                ShareField.DATE,
                ShareField.SHAPE,
                ShareField.COLOR,
                ShareField.EASE,
                ShareField.FEELING,
                ShareField.SCENE,
            ),
            spec.visible,
        )
        assertEquals(6, spec.visibleFieldsCount)
        assertFalse(spec.isVisible(ShareField.NOTE))
        assertFalse(spec.isVisible(ShareField.SCENE_CUSTOM))
    }

    @Test
    fun minuteLevelTimeHiddenByDefaultWithNoteMaxThreeLines() {
        val spec = ShareCardDefaults.default()
        assertFalse(spec.showMinuteLevelTime)
        assertEquals(3, spec.noteMaxLines)
    }

    @Test
    fun togglingFieldsUpdatesSpec() {
        val spec: ShareCardSpec = ShareCardDefaults.default().with(ShareField.NOTE, true)
        assertTrue(spec.isVisible(ShareField.NOTE))
        assertEquals(7, spec.visibleFieldsCount)
        assertFalse(spec.with(ShareField.DATE, false).isVisible(ShareField.DATE))
    }

    @Test
    fun timeOfDayLabelNeverExposesMinutes() {
        assertEquals("上午", ShareCardDefaults.timeOfDayLabel(at(5, 14, 9, 30), zone))
        assertEquals("下午", ShareCardDefaults.timeOfDayLabel(at(5, 14, 14, 5), zone))
        assertEquals("上午", ShareCardDefaults.timeOfDayLabel(at(5, 14, 0, 0), zone))
        assertEquals("下午", ShareCardDefaults.timeOfDayLabel(at(5, 14, 23, 59), zone))
    }

    @Test
    fun notePreviewKeepsAtMostThreeLines() {
        val note = "第一行\n第二行\n第三行\n第四行\n第五行"
        val preview = ShareCardDefaults.notePreview(note)
        assertEquals("第一行\n第二行\n第三行", preview)
        assertEquals(3, preview!!.split("\n").size)
        assertNull(ShareCardDefaults.notePreview(null))
        assertNull(ShareCardDefaults.notePreview("   "))
    }

    @Test
    fun defaultTextsHideNoteAndCustomSceneName() {
        val record = testRecord(
            occurredAt = at(5, 14, 9, 30),
            shape = Shape.SMOOTH,
            color = ColorTone.DARK_BROWN,
            ease = Ease.EFFORTFUL,
            feeling = Feeling.SATISFIED,
            scene = Scene.OTHER,
            sceneCustom = "外婆家",
            note = "有点干\n多喝水\n继续观察\n第四行不该出现",
        )
        val texts = ShareCardDefaults.textsFor(record, ShareCardDefaults.default(), zone)
        assertFalse(texts.containsKey(ShareField.NOTE))
        assertFalse(texts.containsKey(ShareField.SCENE_CUSTOM))
        assertEquals("其他", texts[ShareField.SCENE])
        assertEquals("2024-05-14", texts[ShareField.DATE])
        assertEquals("光滑", texts[ShareField.SHAPE])
        assertEquals("深棕", texts[ShareField.COLOR])
        assertEquals("费力", texts[ShareField.EASE])
        assertEquals("满足正常", texts[ShareField.FEELING])
        assertFalse(texts.values.any { it.contains("外婆家") })
        assertFalse(texts.values.any { it.contains("有点干") })
        assertFalse(texts.values.any { it.contains("09:30") })
    }

    @Test
    fun noteShownOnlyAfterCheckingIt() {
        val record = testRecord(
            occurredAt = at(5, 14, 9, 30),
            note = "有点干\n多喝水\n继续观察\n第四行不该出现",
        )
        val spec = ShareCardDefaults.default().with(ShareField.NOTE, true)
        val texts = ShareCardDefaults.textsFor(record, spec, zone)
        val note = texts[ShareField.NOTE]
        assertEquals("有点干\n多喝水\n继续观察", note)
        assertEquals(3, note!!.split("\n").size)
        assertFalse(note.contains("第四行不该出现"))
    }

    @Test
    fun customSceneNameUsedOnlyWhenChecked() {
        val record = testRecord(occurredAt = at(5, 14, 9, 30), scene = Scene.OTHER, sceneCustom = "外婆家")
        val spec = ShareCardDefaults.default().with(ShareField.SCENE_CUSTOM, true)
        val texts = ShareCardDefaults.textsFor(record, spec, zone)
        assertEquals("外婆家", texts[ShareField.SCENE])
        assertEquals("外婆家", texts[ShareField.SCENE_CUSTOM])
    }

    @Test
    fun unrecordedSceneFallsBackToCopyLabel() {
        val record = testRecord(occurredAt = at(5, 14, 9, 30), scene = null)
        val texts = ShareCardDefaults.textsFor(record, ShareCardDefaults.default(), zone)
        assertEquals(Copy.UNRECORDED_SCENE, texts[ShareField.SCENE])
    }

    @Test
    fun missingFeelingOmitsFeelingLine() {
        val record = testRecord(occurredAt = at(5, 14, 9, 30), feeling = null)
        val texts = ShareCardDefaults.textsFor(record, ShareCardDefaults.default(), zone)
        assertFalse(texts.containsKey(ShareField.FEELING))
    }
}
