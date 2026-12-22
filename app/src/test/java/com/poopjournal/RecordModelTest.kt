package com.poopjournal

import com.poopjournal.domain.CipherMode
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.ConsentState
import com.poopjournal.domain.Draft
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.MotionOverride
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.SCHEMA_VERSION
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Settings
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordModelTest {

    @Test
    fun schemaVersionIsOne() {
        assertEquals(1, SCHEMA_VERSION)
        assertEquals(1, PoopRecord().schemaVersion)
        assertEquals(1, Settings().schemaVersion)
    }

    @Test
    fun recordHasAllFieldTableColumns() {
        val expected = setOf(
            "id",
            "occurredAt",
            "shape",
            "color",
            "abnormalMarkers",
            "ease",
            "duration",
            "feeling",
            "posture",
            "stool",
            "scene",
            "sceneCustom",
            "note",
            "status",
            "deletedAt",
            "createdAt",
            "updatedAt",
            "version",
            "schemaVersion",
        )
        val actual = PoopRecord::class.java.declaredFields
            .map { it.name }
            .filter { !it.contains('$') }
            .toSet()
        assertEquals(expected, actual)
    }

    @Test
    fun recordDefaults() {
        val record = PoopRecord()
        assertEquals(RecordStatus.SAVED, record.status)
        assertEquals(1, record.version)
        assertEquals(1, record.schemaVersion)
        assertNull(record.deletedAt)
        assertTrue(record.abnormalMarkers.isEmpty())
        assertNull(record.duration)
        assertNull(record.feeling)
        assertNull(record.posture)
        assertNull(record.stool)
        assertNull(record.scene)
        assertNull(record.sceneCustom)
        assertNull(record.note)
        assertTrue(record.isSaved)
    }

    @Test
    fun enumCardinalityMatchesFieldTable() {
        assertEquals(7, Shape.entries.size)
        assertEquals(8, ColorTone.entries.size)
        assertEquals(5, Marker.entries.size)
        assertEquals(4, Ease.entries.size)
        assertEquals(3, DurationBucket.entries.size)
        assertEquals(5, Feeling.entries.size)
        assertEquals(2, Posture.entries.size)
        assertEquals(2, Stool.entries.size)
        assertEquals(6, Scene.entries.size)
        assertEquals(2, RecordStatus.entries.size)
        assertEquals(4, ConsentState.entries.size)
        assertEquals(2, MotionOverride.entries.size)
        assertEquals(2, CipherMode.entries.size)
    }

    @Test
    fun enumCodesMatchFieldTable() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), Shape.entries.map { it.code })
        assertEquals(
            listOf("BROWN", "DARK_BROWN", "YELLOW", "GREEN", "BLACK_TARRY", "RED", "PALE", "OTHER"),
            ColorTone.entries.map { it.code },
        )
        assertEquals(
            listOf("MUCUS", "BLOOD", "UNDIGESTED", "OILY", "NONE"),
            Marker.entries.map { it.code },
        )
        assertEquals(listOf(1, 2, 3, 4), Ease.entries.map { it.code })
        assertEquals(listOf("LT3", "3TO10", "GT10"), DurationBucket.entries.map { it.code })
        assertEquals(
            listOf("RELIEVED", "SATISFIED", "NEUTRAL", "INCOMPLETE", "UNWELL"),
            Feeling.entries.map { it.code },
        )
        assertEquals(listOf("SQUAT", "SIT"), Posture.entries.map { it.code })
        assertEquals(listOf(0, 1), Stool.entries.map { it.code })
        assertEquals(
            listOf("HOME", "COMPANY", "PUBLIC", "FRIEND", "OUTDOOR", "OTHER"),
            Scene.entries.map { it.code },
        )
        assertEquals(listOf("SAVED", "TRASHED"), RecordStatus.entries.map { it.name })
        assertEquals(listOf("UNKNOWN", "PENDING", "AGREED", "REVOKING"), ConsentState.entries.map { it.name })
    }

    @Test
    fun enumFromCodeRoundTrip() {
        Shape.entries.forEach { assertEquals(it, Shape.fromCode(it.code)) }
        ColorTone.entries.forEach { assertEquals(it, ColorTone.fromCode(it.code)) }
        Marker.entries.forEach { assertEquals(it, Marker.fromCode(it.code)) }
        Ease.entries.forEach { assertEquals(it, Ease.fromCode(it.code)) }
        DurationBucket.entries.forEach { assertEquals(it, DurationBucket.fromCode(it.code)) }
        Feeling.entries.forEach { assertEquals(it, Feeling.fromCode(it.code)) }
        Posture.entries.forEach { assertEquals(it, Posture.fromCode(it.code)) }
        Stool.entries.forEach { assertEquals(it, Stool.fromCode(it.code)) }
        Scene.entries.forEach { assertEquals(it, Scene.fromCode(it.code)) }
        assertNull(Shape.fromCode(0))
        assertNull(Shape.fromCode(8))
        assertNull(Scene.fromCode("NOPE"))
    }

    @Test
    fun neutralNoticeColorsAreBlackRedPaleOnly() {
        val notice = ColorTone.entries.filter { it.needsNeutralNotice }.map { it.code }
        assertEquals(listOf("BLACK_TARRY", "RED", "PALE"), notice)
    }

    @Test
    fun feelingLabelsMatchSpec() {
        assertEquals(
            listOf("畅快轻松", "满足正常", "没什么特别", "没拉干净", "腹部仍不适或疲惫"),
            Feeling.entries.map { it.label },
        )
    }

    @Test
    fun shapeAndEaseLabelsMatchSpec() {
        assertEquals(
            listOf("硬球粒", "结块", "裂纹", "光滑", "软团", "糊状", "水样"),
            Shape.entries.map { it.label },
        )
        assertEquals(listOf("轻松", "顺畅", "费力", "很费力"), Ease.entries.map { it.label })
    }

    @Test
    fun draftDefaultsAndSelectionFlag() {
        val empty = Draft()
        assertFalse(empty.hasAnySelection)
        assertNull(empty.shape)
        assertNull(empty.ease)
        assertTrue(Draft(shape = Shape.SMOOTH).hasAnySelection)
        assertTrue(Draft(note = "有点干").hasAnySelection)
        assertTrue(Draft(feeling = Feeling.RELIEVED).hasAnySelection)
    }

    @Test
    fun settingsDefaultsMatchDesign() {
        val settings = Settings()
        assertEquals(ConsentState.UNKNOWN, settings.consentState)
        assertNull(settings.consentAt)
        assertFalse(settings.ageConfirmed)
        assertFalse(settings.statsEnabled)
        assertEquals("", settings.deviceId)
        assertFalse(settings.listMode)
        assertTrue(settings.vibrateEnabled)
        assertEquals(MotionOverride.AUTO, settings.motionOverride)
        assertNull(settings.cipherMode)
        assertFalse(settings.clearInProgress)
        assertFalse(settings.revokeInProgress)
        assertNull(settings.lastSavedAt)
        assertTrue(settings.customSceneHistory.isEmpty())
        assertEquals(1, settings.schemaVersion)
    }

    @Test
    fun trashRecordCarriesDeletedAt() {
        val record = testRecord(status = RecordStatus.TRASHED, deletedAt = 1_000L)
        assertFalse(record.isSaved)
        assertEquals(1_000L, record.deletedAt)
    }
}
