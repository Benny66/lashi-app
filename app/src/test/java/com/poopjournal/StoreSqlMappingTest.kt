package com.poopjournal

import com.poopjournal.data.AuditMapping
import com.poopjournal.data.DraftMapping
import com.poopjournal.data.RecordMapping
import com.poopjournal.data.Row
import com.poopjournal.data.Schema
import com.poopjournal.data.SettingsMapping
import com.poopjournal.data.StringListJson
import com.poopjournal.domain.AuditAction
import com.poopjournal.domain.CipherMode
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.ConsentState
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.Draft
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.MotionOverride
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Settings
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoreSqlMappingTest {

    private fun fullRecord() = testRecord(
        id = "id-1",
        occurredAt = 1_700_000_000_000L,
        shape = Shape.SOFT_BLOB,
        color = ColorTone.GREEN,
        abnormalMarkers = setOf(Marker.BLOOD, Marker.UNDIGESTED),
        ease = Ease.VERY_EFFORTFUL,
        duration = DurationBucket.THREE_TO_TEN,
        feeling = Feeling.INCOMPLETE,
        posture = Posture.SIT,
        stool = Stool.USED,
        scene = Scene.COMPANY,
        sceneCustom = "会议室",
        note = "带逗号,和\"引号\"",
        status = RecordStatus.SAVED,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_120_000L,
        version = 2,
    )

    @Test
    fun insertArgsFollowColumnOrderColumnByColumn() {
        val record = fullRecord()
        val args = RecordMapping.toArgs(record)
        assertEquals(Schema.RECORD_COLUMNS.size, args.size)
        assertEquals(Schema.SQL_INSERT_RECORD.argCount, args.size)

        val byColumn = Schema.RECORD_COLUMNS.zip(args).toMap()
        assertEquals("id-1", byColumn["id"])
        assertEquals(1_700_000_000_000L, byColumn["occurred_at"])
        assertEquals(5, byColumn["shape"])
        assertEquals("GREEN", byColumn["color"])
        assertEquals("BLOOD,UNDIGESTED", byColumn["abnormal_markers"])
        assertEquals(4, byColumn["ease"])
        assertEquals("3TO10", byColumn["duration"])
        assertEquals("INCOMPLETE", byColumn["feeling"])
        assertEquals("SIT", byColumn["posture"])
        assertEquals(1, byColumn["stool"])
        assertEquals("COMPANY", byColumn["scene"])
        assertEquals("会议室", byColumn["scene_custom"])
        assertEquals("带逗号,和\"引号\"", byColumn["note"])
        assertEquals("SAVED", byColumn["status"])
        assertNull(byColumn["deleted_at"])
        assertEquals(1_700_000_000_000L, byColumn["created_at"])
        assertEquals(1_700_000_120_000L, byColumn["updated_at"])
        assertEquals(2, byColumn["version"])
        assertEquals(1, byColumn["schema_version"])
    }

    @Test
    fun updateArgsAreInsertArgsWithoutIdPlusIdAtEnd() {
        val record = fullRecord()
        val insert = RecordMapping.toArgs(record)
        val update = RecordMapping.updateArgs(record)
        assertEquals(Schema.SQL_UPDATE_RECORD.argCount, update.size)
        assertEquals(insert.drop(1) + record.id, update)
        assertEquals("id-1", update.last())
    }

    @Test
    fun rowMapsBackToIdenticalRecord() {
        val record = fullRecord()
        val row = Row.of(*Schema.RECORD_COLUMNS.zip(RecordMapping.toArgs(record)).toTypedArray())
        assertEquals(record, RecordMapping.fromRow(row))
    }

    @Test
    fun nullColumnsMapBackToNulls() {
        val row = Row.of(
            "id" to "id-2",
            "occurred_at" to 10L,
            "shape" to 1,
            "color" to "BROWN",
            "abnormal_markers" to "",
            "ease" to 1,
            "duration" to null,
            "feeling" to null,
            "posture" to null,
            "stool" to null,
            "scene" to null,
            "scene_custom" to null,
            "note" to null,
            "status" to "SAVED",
            "deleted_at" to null,
            "created_at" to 10L,
            "updated_at" to 10L,
            "version" to 1,
            "schema_version" to 1,
        )
        val record = RecordMapping.fromRow(row)
        assertNull(record.duration)
        assertNull(record.feeling)
        assertNull(record.posture)
        assertNull(record.stool)
        assertNull(record.scene)
        assertNull(record.sceneCustom)
        assertNull(record.note)
        assertNull(record.deletedAt)
        assertEquals(emptySet<Marker>(), record.abnormalMarkers)
        assertEquals(Shape.HARD_LUMPS, record.shape)
        assertEquals(Ease.EASY, record.ease)
    }

    @Test
    fun trashedRowKeepsDeletedAt() {
        val record = fullRecord().copy(status = RecordStatus.TRASHED, deletedAt = 1_700_000_999_000L)
        val row = Row.of(*Schema.RECORD_COLUMNS.zip(RecordMapping.toArgs(record)).toTypedArray())
        val decoded = RecordMapping.fromRow(row)
        assertEquals(RecordStatus.TRASHED, decoded.status)
        assertEquals(1_700_000_999_000L, decoded.deletedAt)
    }

    @Test
    fun softDeleteAndRestoreArgsOrder() {
        val now = 1_700_000_555_000L
        val softDeleteArgs = listOf(RecordStatus.TRASHED.name, now, now, "id-1")
        assertEquals(Schema.SQL_SOFT_DELETE.argCount, softDeleteArgs.size)
        assertEquals("UPDATE poop_record SET status=?, deleted_at=?, updated_at=? WHERE id=?", Schema.SQL_SOFT_DELETE.sql)

        val restoreArgs = listOf(RecordStatus.SAVED.name, now, "id-1")
        assertEquals(Schema.SQL_RESTORE.argCount, restoreArgs.size)
        assertEquals("UPDATE poop_record SET status=?, deleted_at=NULL, updated_at=? WHERE id=?", Schema.SQL_RESTORE.sql)
    }

    @Test
    fun draftMappingRoundTrips() {
        val draft = Draft(
            shape = Shape.LUMPY,
            color = ColorTone.YELLOW,
            abnormalMarkers = setOf(Marker.OILY, Marker.NONE),
            ease = Ease.EFFORTFUL,
            duration = DurationBucket.LT3,
            feeling = Feeling.NEUTRAL,
            posture = Posture.SQUAT,
            stool = null,
            scene = Scene.PUBLIC,
            sceneCustom = null,
            note = "草稿备注",
            occurredAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_010_000L,
        )
        val args = DraftMapping.toArgs(draft)
        assertEquals(Schema.SQL_UPSERT_DRAFT.argCount, args.size)
        val row = Row.of(*(listOf<Pair<String, Any?>>("id" to Schema.SINGLETON_ID) + Schema.DRAFT_COLUMNS.drop(1).zip(args)).toTypedArray())
        val decoded = DraftMapping.fromRow(row)
        assertEquals(draft.shape, decoded.shape)
        assertEquals(draft.color, decoded.color)
        assertEquals(draft.abnormalMarkers, decoded.abnormalMarkers)
        assertEquals(draft.ease, decoded.ease)
        assertEquals(draft.duration, decoded.duration)
        assertEquals(draft.feeling, decoded.feeling)
        assertEquals(draft.posture, decoded.posture)
        assertEquals(draft.scene, decoded.scene)
        assertEquals(draft.note, decoded.note)
        assertEquals(draft.occurredAt, decoded.occurredAt)
        assertEquals(draft.updatedAt, decoded.updatedAt)
    }

    @Test
    fun settingsMappingRoundTripsIncludingHistory() {
        val settings = Settings(
            consentState = ConsentState.AGREED,
            consentAt = 1_700_000_000_000L,
            ageConfirmed = true,
            statsEnabled = true,
            deviceId = "device-uuid",
            listMode = true,
            vibrateEnabled = false,
            motionOverride = MotionOverride.REDUCED,
            cipherMode = CipherMode.FALLBACK,
            clearInProgress = true,
            revokeInProgress = true,
            lastSavedAt = 1_700_000_111_000L,
            customSceneHistory = listOf("外婆家", "带\"引号\"的地方"),
        )
        val args = SettingsMapping.toArgs(settings)
        assertEquals(Schema.SQL_UPSERT_SETTINGS.argCount, args.size)
        val row = Row.of(*(listOf<Pair<String, Any?>>("id" to Schema.SINGLETON_ID) + Schema.SETTINGS_COLUMNS.drop(1).zip(args)).toTypedArray())
        assertEquals(settings, SettingsMapping.fromRow(row))
    }

    @Test
    fun settingsHistoryIsCappedAtFive() {
        val history = (1..8).map { "地方$it" }
        val settings = Settings(customSceneHistory = history)
        val args = SettingsMapping.toArgs(settings)
        val row = Row.of(*(listOf<Pair<String, Any?>>("id" to Schema.SINGLETON_ID) + Schema.SETTINGS_COLUMNS.drop(1).zip(args)).toTypedArray())
        val decoded = SettingsMapping.fromRow(row)
        assertEquals(5, decoded.customSceneHistory.size)
        assertEquals("地方1", decoded.customSceneHistory.first())
    }

    @Test
    fun settingsDefaultsWhenRowIsEmpty() {
        val row = Row.of("id" to 1)
        val settings = SettingsMapping.fromRow(row)
        assertEquals(ConsentState.UNKNOWN, settings.consentState)
        assertEquals(MotionOverride.AUTO, settings.motionOverride)
        assertEquals(false, settings.statsEnabled)
        assertEquals(true, settings.vibrateEnabled)
        assertNull(settings.cipherMode)
    }

    @Test
    fun stringListJsonRoundTrips() {
        val values = listOf("家里", "带\"引号\"和\\反斜杠", "换行\n测试")
        val encoded = StringListJson.encode(values)
        assertEquals(values, StringListJson.decode(encoded))
        assertEquals(emptyList<String>(), StringListJson.decode("[]"))
        assertEquals(emptyList<String>(), StringListJson.decode(null))
    }

    @Test
    fun auditMappingHasOnlyActionAndTime() {
        val args = AuditMapping.toArgs(AuditAction.EXPORT, 1_700_000_000_000L)
        assertEquals(Schema.SQL_INSERT_AUDIT.argCount, args.size)
        assertEquals(listOf("EXPORT", 1_700_000_000_000L), args)
        val entry = AuditMapping.fromRow(Row.of("action" to "EXPORT", "at" to 1_700_000_000_000L))
        assertEquals(AuditAction.EXPORT, entry?.action)
        assertEquals(1_700_000_000_000L, entry?.at)
        assertEquals(null, AuditMapping.fromRow(Row.of("action" to "NOPE", "at" to 1L)))
    }
}
