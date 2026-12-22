package com.poopjournal.data

import com.poopjournal.domain.AuditAction
import com.poopjournal.domain.AuditEntry
import com.poopjournal.domain.Draft
import com.poopjournal.domain.JournalStore
import com.poopjournal.domain.Lifecycle
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.ReadResult
import com.poopjournal.domain.RecordStatus

/**
 * 内存实现（单测用），与 [SqliteJournalStore] 共用同一套编解码与生命周期语义：
 * 保存也走「编码 → 落行 → 解码」往返，因此事务回滚、不可读状态都能在 JVM 上断言。
 */
class InMemoryJournalStore(
    private val codec: RecordCodec = CipherCodec,
    private val keyProvider: KeyProvider? = null,
) : JournalStore {

    private val rows = mutableListOf<Map<String, Any?>>()
    private val audit = mutableListOf<AuditEntry>()
    private var draftRow: Map<String, Any?>? = null

    /** 注入写入故障（单测事务回滚用）。 */
    var beforeWrite: ((PoopRecord) -> Unit)? = null

    /** 当前行数（含未解密失败的行）。 */
    val rowCount: Int get() = rows.size

    override fun save(record: PoopRecord): PoopRecord = transactional {
        beforeWrite?.invoke(record)
        val encoded = codec.encode(record)
        rows.removeAll { it["id"] == record.id }
        rows.add(encoded)
        record
    }

    override fun update(record: PoopRecord, now: Long): PoopRecord = transactional {
        beforeWrite?.invoke(record)
        val current = decodeRow(findRow(record.id)) ?: error("记录不存在：${record.id}")
        val updated = Lifecycle.applyEdit(current, record, now)
        rows.removeAll { it["id"] == updated.id }
        rows.add(codec.encode(updated))
        updated
    }

    override fun read(id: String): ReadResult {
        val row = findRow(id) ?: return ReadResult.Missing
        val decoded = codec.decode(row) ?: return ReadResult.Unreadable
        return ReadResult.Ok(decoded)
    }

    override fun page(limit: Int, offset: Int): List<PoopRecord> =
        saved().drop(offset).take(limit)

    override fun saved(): List<PoopRecord> = recordsSorted(RecordStatus.SAVED)

    override fun trash(now: Long): List<PoopRecord> =
        Lifecycle.trashItems(recordsSorted(RecordStatus.TRASHED), now)
            .sortedWith(compareByDescending<PoopRecord> { it.deletedAt ?: 0L }.thenByDescending { it.id })

    override fun softDelete(id: String, now: Long): PoopRecord? = transactional {
        val current = decodeRow(findRow(id)) ?: return@transactional null
        val trashed = Lifecycle.softDelete(current, now)
        replace(trashed)
        trashed
    }

    override fun restore(id: String, now: Long): PoopRecord? = transactional {
        val current = decodeRow(findRow(id)) ?: return@transactional null
        if (!Lifecycle.canRestore(current, now)) return@transactional null
        val restored = Lifecycle.restore(current).copy(updatedAt = now)
        replace(restored)
        restored
    }

    override fun purge(id: String): Boolean {
        val before = rows.size
        rows.removeAll { it["id"] == id }
        return rows.size != before
    }

    override fun purgeExpired(now: Long): Int {
        val decoded = rows.mapNotNull { codec.decode(it) }
        val expired = decoded.filter { Lifecycle.isExpired(it, now) }.map { it.id }.toSet()
        rows.removeAll { it["id"] in expired }
        return expired.size
    }

    /** 清空全部记录：只清数据，保留密钥（规格勘误同步：clearAll 不得删 db.key）。 */
    override fun clearAll(now: Long) {
        rows.clear()
        draftRow = null
        audit.clear()
    }

    /** 撤回同意：清空数据 + 删除密钥。 */
    override fun wipe(now: Long) {
        clearAll(now)
        keyProvider?.delete()
    }

    override fun draft(): Draft? = draftRow?.let { DraftMapping.fromRow(Row(it)) }

    override fun putDraft(draft: Draft): Draft {
        draftRow = Schema.DRAFT_COLUMNS.zip(listOf(Schema.SINGLETON_ID) + DraftMapping.toArgs(draft)).toMap()
        return draft
    }

    override fun clearDraft() {
        draftRow = null
    }

    override fun recordAudit(action: AuditAction, at: Long) {
        audit.add(AuditEntry(action, at))
        val cutoff = at - AUDIT_RETENTION_MS
        audit.removeAll { it.at <= cutoff }
    }

    override fun auditEntries(now: Long): List<AuditEntry> {
        val cutoff = now - AUDIT_RETENTION_MS
        return audit.filter { it.at > cutoff }.sortedByDescending { it.at }
    }

    override fun close() = Unit

    private fun findRow(id: String): Map<String, Any?>? = rows.firstOrNull { it["id"] == id }

    private fun decodeRow(row: Map<String, Any?>?): PoopRecord? = row?.let { codec.decode(it) }

    private fun replace(record: PoopRecord) {
        rows.removeAll { it["id"] == record.id }
        rows.add(codec.encode(record))
    }

    private fun recordsSorted(status: RecordStatus): List<PoopRecord> =
        rows.mapNotNull { codec.decode(it) }
            .filter { it.status == status }
            .sortedWith(
                compareByDescending<PoopRecord> { it.occurredAt }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id },
            )

    private fun <T> transactional(block: () -> T): T {
        val snapshot = rows.map { it.toMap() }.toMutableList()
        val draftSnapshot = draftRow
        return try {
            block()
        } catch (t: Throwable) {
            rows.clear()
            rows.addAll(snapshot)
            draftRow = draftSnapshot
            throw t
        }
    }

    companion object {
        /** 审计日志保留 30 天。 */
        const val AUDIT_RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1000L
    }
}
