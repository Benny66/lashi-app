package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Draft
import com.poopjournal.domain.ErrorKeys
import com.poopjournal.domain.FixedClock
import com.poopjournal.domain.Marker
import com.poopjournal.domain.Posture
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import com.poopjournal.domain.Validate
import com.poopjournal.domain.Ease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {

    private val now = 1_700_000_000_000L // 2023-11-14T22:13:20Z

    // ---- occurred_at：分钟精度 + 不得晚于当前 + 回退值 ----

    @Test
    fun occurredAtFloorsToMinute() {
        val check = Validate.normalizeOccurredAt(now - 37_123L, now)
        assertNull(check.errorKey)
        assertEquals(Validate.floorToMinute(now - 37_123L), check.occurredAt)
        assertEquals(0L, check.occurredAt % 60_000L)
    }

    @Test
    fun occurredAtAfterNowFallsBackWithKey() {
        val lastValid = Validate.floorToMinute(now - 600_000L)
        val check = Validate.normalizeOccurredAt(now + 600_000L, now, lastValid)
        assertEquals(ErrorKeys.TIME_AFTER_NOW, check.errorKey)
        assertEquals(lastValid, check.occurredAt)
    }

    @Test
    fun occurredAtAfterNowFallsBackToNowWhenNoLastValid() {
        val check = Validate.normalizeOccurredAt(now + 60_000L, now, null)
        assertEquals(ErrorKeys.TIME_AFTER_NOW, check.errorKey)
        assertEquals(Validate.floorToMinute(now), check.occurredAt)
    }

    @Test
    fun occurredAtWithinCurrentMinuteIsAccepted() {
        val check = Validate.normalizeOccurredAt(now, now)
        assertNull(check.errorKey)
        assertEquals(Validate.floorToMinute(now), check.occurredAt)
    }

    @Test
    fun clockInjectionDrivesValidation() {
        val clock = FixedClock(now)
        val ok = Validate.normalizeOccurredAt(now - 60_000L, clock.nowMillis())
        assertNull(ok.errorKey)
        clock.now = now - 120_000L
        val bad = Validate.normalizeOccurredAt(now - 60_000L, clock.nowMillis(), now - 120_000L)
        assertEquals(ErrorKeys.TIME_AFTER_NOW, bad.errorKey)
    }

    // ---- note：200 字截断 ----

    @Test
    fun noteUnderLimitIsKept() {
        val note = "a".repeat(Validate.NOTE_MAX)
        val check = Validate.normalizeNote(note)
        assertFalse(check.truncated)
        assertEquals(note, check.note)
    }

    @Test
    fun noteOverLimitIsTruncated() {
        val note = "a".repeat(Validate.NOTE_MAX + 50)
        val check = Validate.normalizeNote(note)
        assertTrue(check.truncated)
        assertEquals(Validate.NOTE_MAX, check.note!!.length)
    }

    @Test
    fun nullNoteStaysNull() {
        assertNull(Validate.normalizeNote(null).note)
        assertFalse(Validate.normalizeNote(null).truncated)
    }

    // ---- scene_custom：<=10 字、仅 scene=OTHER、空 / 超长 / 重名拒绝 ----

    @Test
    fun sceneCustomTenCharsAccepted() {
        val ten = "字".repeat(Validate.SCENE_CUSTOM_MAX)
        val check = Validate.checkSceneCustom(ten, Scene.OTHER, emptyList())
        assertNull(check.errorKey)
        assertEquals(ten, check.value)
    }

    @Test
    fun sceneCustomElevenCharsRejected() {
        val eleven = "字".repeat(Validate.SCENE_CUSTOM_MAX + 1)
        val check = Validate.checkSceneCustom(eleven, Scene.OTHER, emptyList())
        assertEquals(ErrorKeys.SCENE_CUSTOM_TOO_LONG, check.errorKey)
        assertNull(check.value)
    }

    @Test
    fun sceneCustomBlankRejected() {
        val check = Validate.checkSceneCustom("   ", Scene.OTHER, emptyList())
        assertEquals(ErrorKeys.SCENE_CUSTOM_EMPTY, check.errorKey)
        assertNull(check.value)
    }

    @Test
    fun sceneCustomDuplicateRejected() {
        val byHistory = Validate.checkSceneCustom("外婆家", Scene.OTHER, listOf("外婆家"))
        assertEquals(ErrorKeys.SCENE_CUSTOM_DUPLICATE, byHistory.errorKey)
        val byBuiltin = Validate.checkSceneCustom("家里", Scene.OTHER, emptyList())
        assertEquals(ErrorKeys.SCENE_CUSTOM_DUPLICATE, byBuiltin.errorKey)
        assertNull(byBuiltin.value)
    }

    @Test
    fun sceneCustomOnlyKeptForOtherScene() {
        val check = Validate.checkSceneCustom("外婆家", Scene.HOME, emptyList())
        assertNull(check.errorKey)
        assertNull(check.value)
    }

    // ---- stool：仅 posture=SIT 保留 ----

    @Test
    fun stoolKeptForSit() {
        assertEquals(Stool.USED, Validate.normalizeStool(Posture.SIT, Stool.USED))
        assertEquals(Stool.NOT_USED, Validate.normalizeStool(Posture.SIT, Stool.NOT_USED))
    }

    @Test
    fun stoolDroppedForSquatAndUnset() {
        assertNull(Validate.normalizeStool(Posture.SQUAT, Stool.USED))
        assertNull(Validate.normalizeStool(null, Stool.USED))
    }

    // ---- abnormal_markers：NONE 互斥 ----

    @Test
    fun noneMarkerClearsOthers() {
        val normalized = Validate.normalizeMarkers(setOf(Marker.NONE, Marker.MUCUS, Marker.OILY))
        assertEquals(setOf(Marker.NONE), normalized)
    }

    @Test
    fun multipleMarkersKeepEnumOrder() {
        val normalized = Validate.normalizeMarkers(setOf(Marker.OILY, Marker.MUCUS))
        assertEquals(listOf(Marker.MUCUS, Marker.OILY), normalized.toList())
    }

    // ---- 必填缺项顺序 ----

    @Test
    fun missingRequiredFieldsAreOrdered() {
        val draft = Draft(shape = Shape.SMOOTH)
        assertEquals(listOf("color", "ease"), Validate.missingRequiredFields(draft))
        assertEquals(listOf("颜色", "顺畅度"), Validate.missingRequiredLabels(draft))
        assertEquals(listOf("shape", "color", "ease"), Validate.missingRequiredFields(Draft()))
    }

    @Test
    fun missingRequiredEmptyWhenComplete() {
        val draft = Draft(shape = Shape.SMOOTH, color = ColorTone.BROWN, ease = Ease.SMOOTH)
        assertTrue(Validate.missingRequiredFields(draft).isEmpty())
        assertTrue(Validate.missingRequiredLabels(draft).isEmpty())
    }

    // ---- 整记录 / 草稿校验 ----

    @Test
    fun validateRecordNormalizesAllRules() {
        val record = testRecord(
            occurredAt = now + 600_000L,
            abnormalMarkers = setOf(Marker.NONE, Marker.BLOOD),
            posture = Posture.SQUAT,
            stool = Stool.USED,
            scene = Scene.OTHER,
            sceneCustom = "字".repeat(Validate.SCENE_CUSTOM_MAX + 1),
            note = "n".repeat(Validate.NOTE_MAX + 1),
        )
        val result = Validate.validateRecord(record, now, lastValidOccurredAt = now - 3_600_000L)
        assertTrue(result.accepted)
        assertEquals(Validate.floorToMinute(now - 3_600_000L), result.record.occurredAt)
        assertEquals(setOf(Marker.NONE), result.record.abnormalMarkers)
        assertNull(result.record.stool)
        assertNull(result.record.sceneCustom)
        assertEquals(Validate.NOTE_MAX, result.record.note!!.length)
        assertTrue(result.hasKey(ErrorKeys.TIME_AFTER_NOW))
        assertTrue(result.hasKey(ErrorKeys.SCENE_CUSTOM_TOO_LONG))
        assertTrue(result.hasKey(ErrorKeys.NOTE_TRUNCATED))
        assertEquals(1, result.record.schemaVersion)
    }

    @Test
    fun validateRecordKeepsValidCustomSceneAndStool() {
        val record = testRecord(
            occurredAt = now - 60_000L,
            posture = Posture.SIT,
            stool = Stool.USED,
            scene = Scene.OTHER,
            sceneCustom = "外婆家",
        )
        val result = Validate.validateRecord(record, now)
        assertTrue(result.violations.isEmpty())
        assertEquals("外婆家", result.record.sceneCustom)
        assertEquals(Stool.USED, result.record.stool)
    }

    @Test
    fun validateDraftBlocksWhenRequiredMissing() {
        val draft = Draft(shape = Shape.SMOOTH, occurredAt = now - 60_000L)
        val result = Validate.validateDraft(draft, now)
        assertFalse(result.canSave)
        assertTrue(result.hasKey(ErrorKeys.COLOR_MISSING))
        assertTrue(result.hasKey(ErrorKeys.EASE_MISSING))
    }

    @Test
    fun validateDraftPassesWhenComplete() {
        val draft = Draft(
            shape = Shape.SMOOTH,
            color = ColorTone.BROWN,
            ease = Ease.SMOOTH,
            occurredAt = now + 60_000L,
            posture = Posture.SIT,
            stool = Stool.NOT_USED,
        )
        val result = Validate.validateDraft(draft, now, lastValidOccurredAt = now - 120_000L)
        assertTrue(result.canSave)
        assertEquals(Validate.floorToMinute(now - 120_000L), result.occurredAt)
        assertEquals(Stool.NOT_USED, result.draft.stool)
    }

    @Test
    fun toNewRecordBuildsSavedRecord() {
        val draft = Draft(
            shape = Shape.SMOOTH,
            color = ColorTone.DARK_BROWN,
            ease = Ease.SMOOTH,
            posture = Posture.SQUAT,
            stool = Stool.USED,
            abnormalMarkers = setOf(Marker.NONE, Marker.MUCUS),
            occurredAt = now - 90_000L,
        )
        val record = Validate.toNewRecord(draft, id = "uuid-1", now = now)
        assertEquals("uuid-1", record.id)
        assertEquals(Validate.floorToMinute(now - 90_000L), record.occurredAt)
        assertEquals(setOf(Marker.NONE), record.abnormalMarkers)
        assertNull(record.stool)
        assertEquals(1, record.version)
        assertEquals(1, record.schemaVersion)
        assertEquals(now, record.createdAt)
    }
}
