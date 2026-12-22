package com.poopjournal

import com.poopjournal.data.InMemoryJournalStore
import com.poopjournal.data.StaticKeyProvider
import com.poopjournal.domain.AuditAction
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Draft
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Lifecycle
import com.poopjournal.domain.Marker
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Posture
import com.poopjournal.domain.ReadResult
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class InMemoryJournalStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val keyProvider = StaticKeyProvider(ByteArray(32) { 3 })
    private val store = InMemoryJournalStore(keyProvider = keyProvider)

    private val day = 24L * 60L * 60L * 1000L

    private fun record(
        id: String = "r1",
        occurredAt: Long = 1_000L,
        shape: Shape = Shape.SMOOTH,
        scene: Scene? = Scene.HOME,
        note: String? = null,
    ) = testRecord(
        id = id,
        occurredAt = occurredAt,
        shape = shape,
        color = ColorTone.BROWN,
        abnormalMarkers = setOf(Marker.NONE),
        ease = Ease.SMOOTH,
        feeling = Feeling.RELIEVED,
        posture = Posture.SIT,
        stool = Stool.USED,
        scene = scene,
        note = note,
        createdAt = occurredAt,
        updatedAt = occurredAt,
    )

    @Test
    fun saveThenReadRoundTrip() {
        val saved = record(id = "r1", note = "备注")
        store.save(saved)
        val result = store.read("r1")
        assertTrue(result is ReadResult.Ok)
        assertEquals(saved, (result as ReadResult.Ok).record)
        assertEquals(saved, store.get("r1"))
        assertEquals(1, store.rowCount)
    }

    @Test
    fun readMissingReturnsMissing() {
        assertEquals(ReadResult.Missing, store.read("nope"))
        assertNull(store.get("nope"))
    }

    @Test
    fun saveIsIdempotentByRecordId() {
        store.save(record(id = "r1", occurredAt = 100L))
        store.save(record(id = "r1", occurredAt = 200L))
        assertEquals(1, store.rowCount)
        assertEquals(200L, store.get("r1")?.occurredAt)
    }

    @Test
    fun pageOrdersByOccurredAtDescending() {
        store.save(record(id = "a", occurredAt = 100L))
        store.save(record(id = "b", occurredAt = 300L))
        store.save(record(id = "c", occurredAt = 200L))
        assertEquals(listOf("b", "c", "a"), store.page(10, 0).map { it.id })
        assertEquals(listOf("c", "a"), store.page(2, 1).map { it.id })
        assertEquals(listOf("a"), store.page(1, 2).map { it.id })
        assertEquals(emptyList<PoopRecord>(), store.page(10, 5))
    }

    @Test
    fun savedExcludesTrashedRecords() {
        store.save(record(id = "a", occurredAt = 100L))
        store.save(record(id = "b", occurredAt = 200L))
        store.softDelete("b", now = 1_000L)
        assertEquals(listOf("a"), store.saved().map { it.id })
        assertEquals(listOf("b"), store.trash(now = 1_000L).map { it.id })
    }

    @Test
    fun updateBumpsVersionAndUpdatedAt() {
        val original = record(id = "r1", occurredAt = 1_000L)
        store.save(original)
        val edited = original.copy(shape = Shape.WATERY, note = "改过")
        val updated = store.update(edited, now = 5_000L)
        assertEquals(2, updated.version)
        assertEquals(5_000L, updated.updatedAt)
        assertEquals(original.createdAt, updated.createdAt)
        assertEquals("r1", updated.id)
        assertEquals(2, store.get("r1")?.version)
        assertEquals(Shape.WATERY, store.get("r1")?.shape)
        assertEquals("改过", store.get("r1")?.note)
    }

    @Test
    fun updateFailsForUnknownRecordAndLeavesStoreUntouched() {
        store.save(record(id = "r1"))
        val countBefore = store.rowCount
        val failure = runCatching { store.update(record(id = "missing"), now = 1L) }
        assertTrue(failure.isFailure)
        assertEquals(countBefore, store.rowCount)
    }

    @Test
    fun softDeleteWritesDeletedAtAndKeepsIdentity() {
        val original = record(id = "r1", occurredAt = 1_234L)
        store.save(original)
        val trashed = store.softDelete("r1", now = 9_999L)
        assertNotNull(trashed)
        assertEquals(RecordStatus.TRASHED, trashed?.status)
        assertEquals(9_999L, trashed?.deletedAt)
        assertEquals(1_234L, trashed?.occurredAt)
        assertEquals(ReadResult.Ok(trashed!!), store.read("r1"))
        assertNull(store.softDelete("missing", now = 1L))
    }

    @Test
    fun restoreKeepsIdAndOccurredAt() {
        val original = record(id = "r1", occurredAt = 1_234L)
        store.save(original)
        store.softDelete("r1", now = 2_000L)
        val restored = store.restore("r1", now = 3_000L)
        assertNotNull(restored)
        assertEquals(RecordStatus.SAVED, restored?.status)
        assertNull(restored?.deletedAt)
        assertEquals("r1", restored?.id)
        assertEquals(1_234L, restored?.occurredAt)
        assertEquals(listOf("r1"), store.saved().map { it.id })
    }

    @Test
    fun restoreRejectsExpiredRecord() {
        store.save(record(id = "r1", occurredAt = 1_000L))
        val deletedAt = 2_000L
        store.softDelete("r1", now = deletedAt)
        assertNull(store.restore("r1", now = deletedAt + Lifecycle.TRASH_RETENTION_MS))
        assertEquals(1, store.rowCount)
        assertEquals(listOf("r1"), store.trash(now = deletedAt + 1L).map { it.id })
    }

    @Test
    fun purgeRemovesSingleRecord() {
        store.save(record(id = "r1"))
        store.save(record(id = "r2"))
        assertTrue(store.purge("r1"))
        assertFalse(store.purge("r1"))
        assertEquals(listOf("r2"), store.saved().map { it.id })
    }

    @Test
    fun purgeExpiredRemovesOnlyExpiredTrash() {
        val now = 100L * day
        store.save(record(id = "fresh", occurredAt = now - 5L * day))
        store.save(record(id = "old", occurredAt = now - 20L * day))
        store.softDelete("fresh", now = now - 2L * day)
        store.softDelete("old", now = now - 8L * day)

        val removed = store.purgeExpired(now)
        assertEquals(1, removed)
        assertEquals(listOf("fresh"), store.trash(now).map { it.id })
        assertEquals(1, store.rowCount)
    }

    @Test
    fun clearAllRemovesRecordsDraftAndAuditButKeepsKey() {
        store.save(record(id = "r1"))
        store.putDraft(Draft(shape = Shape.SMOOTH))
        store.recordAudit(AuditAction.CLEAR, 1_000L)
        store.clearAll(now = 2_000L)

        assertEquals(0, store.rowCount)
        assertNull(store.draft())
        assertTrue(store.auditEntries(now = 2_000L).isEmpty())
        // 规格勘误同步（design D4/D13）：「清空全部记录」保留密钥，否则重启会落到「数据无法读取」
        assertFalse("清空全部记录不得删 db.key", keyProvider.deleted)
    }

    @Test
    fun wipeRemovesDataAndKeyForRevoke() {
        store.save(record(id = "r1"))
        store.wipe(now = 2_000L)
        assertEquals(0, store.rowCount)
        assertTrue("撤回同意路径必须删密钥", keyProvider.deleted)
    }

    @Test
    fun clearAllIsRepeatableForResume() {
        store.save(record(id = "r1"))
        store.clearAll(now = 1_000L)
        store.clearAll(now = 2_000L)
        assertEquals(0, store.rowCount)
        assertEquals(emptyList<PoopRecord>(), store.saved())
    }

    @Test
    fun draftSlotHoldsSingleRow() {
        assertNull(store.draft())
        store.putDraft(Draft(shape = Shape.SMOOTH))
        store.putDraft(Draft(shape = Shape.WATERY, note = "覆盖"))
        assertEquals(Shape.WATERY, store.draft()?.shape)
        assertEquals("覆盖", store.draft()?.note)
        store.clearDraft()
        assertNull(store.draft())
    }

    @Test
    fun saveRollsBackWholeRecordOnFailure() {
        store.save(record(id = "existing", occurredAt = 10L))
        val countBefore = store.rowCount
        store.beforeWrite = { throw IllegalStateException("disk full") }
        val failure = runCatching { store.save(record(id = "new", occurredAt = 20L)) }
        assertTrue(failure.isFailure)
        assertEquals("不得落半条", countBefore, store.rowCount)
        assertNull(store.get("new"))
        assertEquals(listOf("existing"), store.saved().map { it.id })
    }

    @Test
    fun updateRollsBackOnFailure() {
        val original = record(id = "r1", occurredAt = 10L)
        store.save(original)
        store.beforeWrite = { throw IllegalStateException("disk full") }
        val failure = runCatching { store.update(original.copy(note = "不该落库"), now = 99L) }
        assertTrue(failure.isFailure)
        assertEquals(original, store.get("r1"))
    }

    @Test
    fun unreadableRowIsReportedWithoutBeingOverwritten() {
        val poisoned = InMemoryJournalStore(codec = PoisonCodec)
        poisoned.save(record(id = "r1"))
        assertEquals(ReadResult.Unreadable, poisoned.read("r1"))
        assertNull(poisoned.get("r1"))
        assertEquals("读失败不得覆盖原行", 1, poisoned.rowCount)
        assertEquals(emptyList<PoopRecord>(), poisoned.saved())
    }

    @Test
    fun auditEntriesRespectThirtyDayRetention() {
        val now = 100L * day
        store.recordAudit(AuditAction.EXPORT, now - 2L * day)
        store.recordAudit(AuditAction.EXPORT, now - 31L * day)
        val entries = store.auditEntries(now)
        assertEquals(1, entries.size)
        assertEquals(AuditAction.EXPORT, entries.first().action)
        assertEquals(now - 2L * day, entries.first().at)
    }

    @Test
    fun sweepCacheRemovesOnlyFilesOlderThan24h() {
        val cacheDir = temp.newFolder("cache")
        val exportDir = File(cacheDir, "export").apply { mkdirs() }
        val shareDir = File(cacheDir, "share-card").apply { mkdirs() }
        val now = 1_700_000_000_000L
        val oldExport = File(exportDir, "old.tmp").apply { writeText("old") }
        val freshExport = File(exportDir, "fresh.tmp").apply { writeText("fresh") }
        val oldShare = File(shareDir, "old.png").apply { writeText("old") }
        val freshShare = File(shareDir, "fresh.png").apply { writeText("fresh") }
        oldExport.setLastModified(now - 25L * 60L * 60L * 1000L)
        oldShare.setLastModified(now - 48L * 60L * 60L * 1000L)
        freshExport.setLastModified(now - 60L * 1000L)
        freshShare.setLastModified(now - 60L * 1000L)

        val removed = store.sweepCache(cacheDir, now)
        assertEquals(2, removed)
        assertFalse(oldExport.exists())
        assertFalse(oldShare.exists())
        assertTrue(freshExport.exists())
        assertTrue(freshShare.exists())
    }
}

/** 解码永远失败（模拟密钥不匹配 / 文件损坏）。 */
private object PoisonCodec : com.poopjournal.data.RecordCodec {
    override val mode = com.poopjournal.domain.CipherMode.FALLBACK

    override fun encode(record: PoopRecord): Map<String, Any?> =
        com.poopjournal.data.RecordMapping.columns(record)

    override fun decode(columns: Map<String, Any?>): PoopRecord? = null
}
