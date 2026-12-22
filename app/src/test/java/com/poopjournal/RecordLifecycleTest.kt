package com.poopjournal

import com.poopjournal.domain.Lifecycle
import com.poopjournal.domain.RecordState
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordLifecycleTest {

    private val day = 24L * 60L * 60L * 1000L

    @Test
    fun retentionIsSevenTimesTwentyFourHours() {
        assertEquals(7L * 24L * 60L * 60L * 1000L, Lifecycle.TRASH_RETENTION_MS)
        assertEquals(7L * day, Lifecycle.TRASH_RETENTION_MS)
    }

    @Test
    fun saveMarksRecordSaved() {
        val record = Lifecycle.markSaved(testRecord(status = RecordStatus.TRASHED, deletedAt = 10L))
        assertEquals(RecordStatus.SAVED, record.status)
        assertNull(record.deletedAt)
        assertEquals(RecordState.SAVED, Lifecycle.stateOf(record, 10L))
    }

    @Test
    fun editBumpsVersionAndUpdatedAt() {
        val current = testRecord(id = "id-1", occurredAt = 1_000L, createdAt = 1_000L, updatedAt = 1_000L, version = 1)
        val edited = current.copy(shape = Shape.WATERY, note = "改了")
        val result = Lifecycle.applyEdit(current, edited, now = 5_000L)
        assertEquals("id-1", result.id)
        assertEquals(1_000L, result.createdAt)
        assertEquals(5_000L, result.updatedAt)
        assertEquals(2, result.version)
        assertEquals(Shape.WATERY, result.shape)
        assertEquals(RecordStatus.SAVED, result.status)
    }

    @Test
    fun editDoesNotReviveTrashedRecord() {
        val current = testRecord(id = "id-1", status = RecordStatus.TRASHED, deletedAt = 900L, version = 3)
        val result = Lifecycle.applyEdit(current, current.copy(note = "x"), now = 2_000L)
        assertEquals(RecordStatus.TRASHED, result.status)
        assertEquals(900L, result.deletedAt)
        assertEquals(4, result.version)
    }

    @Test
    fun softDeleteMovesToTrashAndKeepsIdentity() {
        val record = testRecord(id = "id-1", occurredAt = 1_234_000L, createdAt = 2_000L)
        val trashed = Lifecycle.softDelete(record, now = 9_000L)
        assertEquals(RecordStatus.TRASHED, trashed.status)
        assertEquals(9_000L, trashed.deletedAt)
        assertEquals("id-1", trashed.id)
        assertEquals(1_234_000L, trashed.occurredAt)
        assertEquals(RecordState.TRASHED, Lifecycle.stateOf(trashed, 9_000L))
    }

    @Test
    fun restoreKeepsOriginalIdAndOccurredAt() {
        val record = testRecord(id = "id-9", occurredAt = 555_000L, createdAt = 600_000L)
        val trashed = Lifecycle.softDelete(record, now = 900_000L)
        val restored = Lifecycle.restore(trashed)
        assertEquals(RecordStatus.SAVED, restored.status)
        assertNull(restored.deletedAt)
        assertEquals("id-9", restored.id)
        assertEquals(555_000L, restored.occurredAt)
        assertEquals(555_000L, restored.occurredAt)
    }

    @Test
    fun boundaryJustBeforeSevenDaysIsStillTrashed() {
        val deletedAt = 1_000_000L
        val record = testRecord(id = "id-1", status = RecordStatus.TRASHED, deletedAt = deletedAt)
        val justBefore = deletedAt + Lifecycle.TRASH_RETENTION_MS - 1L
        assertEquals(RecordState.TRASHED, Lifecycle.stateOf(record, justBefore))
        assertFalse(Lifecycle.isExpired(record, justBefore))
        assertTrue(Lifecycle.canRestore(record, justBefore))
    }

    @Test
    fun boundaryJustAfterSevenDaysIsPurged() {
        val deletedAt = 1_000_000L
        val record = testRecord(id = "id-1", status = RecordStatus.TRASHED, deletedAt = deletedAt)
        val justAfter = deletedAt + Lifecycle.TRASH_RETENTION_MS + 1L
        assertEquals(RecordState.PURGED, Lifecycle.stateOf(record, justAfter))
        assertTrue(Lifecycle.isExpired(record, justAfter))
        assertFalse(Lifecycle.canRestore(record, justAfter))
    }

    @Test
    fun exactlySevenDaysIsExpired() {
        val deletedAt = 1_000_000L
        val record = testRecord(id = "id-1", status = RecordStatus.TRASHED, deletedAt = deletedAt)
        assertTrue(Lifecycle.isExpired(record, deletedAt + Lifecycle.TRASH_RETENTION_MS))
    }

    @Test
    fun purgeExpiredKeepsUnexpiredAndDropsExpired() {
        val now = 100L * day
        val fresh = testRecord(id = "fresh", status = RecordStatus.TRASHED, deletedAt = now - day)
        val old = testRecord(id = "old", status = RecordStatus.TRASHED, deletedAt = now - 8L * day)
        val saved = testRecord(id = "saved")
        val result = Lifecycle.purgeExpired(listOf(fresh, old, saved), now)
        assertEquals(listOf("fresh", "saved"), result.kept.map { it.id })
        assertEquals(listOf("old"), result.purgedIds)
    }

    @Test
    fun purgeByIdRemovesRecord() {
        val records = listOf(testRecord(id = "a"), testRecord(id = "b"))
        val result = Lifecycle.purgeById(records, "a")
        assertEquals(listOf("b"), result.kept.map { it.id })
        assertEquals(listOf("a"), result.purgedIds)
        assertTrue(Lifecycle.purgeById(records, "zzz").purgedIds.isEmpty())
    }

    @Test
    fun trashItemsExcludeExpired() {
        val now = 50L * day
        val fresh = testRecord(id = "fresh", status = RecordStatus.TRASHED, deletedAt = now - 2L * day)
        val expired = testRecord(id = "expired", status = RecordStatus.TRASHED, deletedAt = now - 9L * day)
        assertEquals(listOf("fresh"), Lifecycle.trashItems(listOf(fresh, expired), now).map { it.id })
    }

    @Test
    fun threeFiltersOnlyAllowSaved() {
        val saved = testRecord(id = "saved")
        val trashed = testRecord(id = "trashed", status = RecordStatus.TRASHED, deletedAt = 10L)
        val records = listOf(saved, trashed)

        assertEquals(listOf("saved"), Lifecycle.statisticsEligible(records).map { it.id })
        assertEquals(listOf("saved"), Lifecycle.exportable(records).map { it.id })
        assertEquals(listOf("saved"), Lifecycle.inheritanceSource(records).map { it.id })
    }

    @Test
    fun deletedRecordStaysOutOfStatsAndExport() {
        val saved = testRecord(id = "a", scene = Scene.COMPANY)
        val deleted = Lifecycle.softDelete(saved, now = 100L)
        val records = listOf(saved, deleted.copy(id = "b"))
        assertEquals(1, Lifecycle.statisticsEligible(records).size)
        assertEquals(1, Lifecycle.exportable(records).size)
        assertEquals(1, Lifecycle.inheritanceSource(records).size)
    }

    @Test
    fun undoWindowIsFiveSeconds() {
        assertEquals(5_000L, Lifecycle.UNDO_WINDOW_MS)
    }
}
