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
 * 运行时实现：手写 SQL over [SqlSession]（SQLCipher 或系统 SQLite + 字段级编码）。
 *
 * - 保存 / 更新 / 清理均走单事务（`session.transaction`），异常回滚、不落半条
 * - 分页查询按 `occurred_at` 倒序
 * - `clearAll`：`PRAGMA secure_delete=ON` → 清空数据 → `VACUUM` → 删 `db.key`
 * - 解密失败只返回 [ReadResult.Unreadable]，不覆盖、不删除原行
 */
class SqliteJournalStore(
    private val session: SqlSession,
    private val keyProvider: KeyProvider? = null,
    private val codec: RecordCodec = CipherCodec,
) : JournalStore {

    override fun save(record: PoopRecord): PoopRecord = session.transaction {
        val encoded = codec.encode(record)
        session.exec(Schema.SQL_INSERT_RECORD.sql, argsOf(encoded))
        record
    }

    override fun update(record: PoopRecord, now: Long): PoopRecord = session.transaction {
        val current = (read(record.id) as? ReadResult.Ok)?.record
            ?: error("记录不存在：${record.id}")
        val updated = Lifecycle.applyEdit(current, record, now)
        val encoded = codec.encode(updated)
        session.exec(Schema.SQL_UPDATE_RECORD.sql, updateArgsOf(encoded, updated.id))
        updated
    }

    override fun read(id: String): ReadResult {
        val row = session.query(Schema.SQL_SELECT_BY_ID.sql, listOf(id)).firstOrNull()
            ?: return ReadResult.Missing
        val columns = Schema.RECORD_COLUMNS.associateWith { row[it] }
        val record = codec.decode(columns) ?: return ReadResult.Unreadable
        return ReadResult.Ok(record)
    }

    override fun page(limit: Int, offset: Int): List<PoopRecord> =
        session.query(Schema.SQL_SELECT_PAGE.sql, listOf(limit, offset)).mapNotNull { decode(it) }

    override fun saved(): List<PoopRecord> =
        session.query(Schema.SQL_SELECT_SAVED.sql).mapNotNull { decode(it) }

    override fun trash(now: Long): List<PoopRecord> =
        session.query(
            Schema.SQL_SELECT_TRASH.sql,
            listOf(now - Lifecycle.TRASH_RETENTION_MS),
        ).mapNotNull { decode(it) }

    override fun softDelete(id: String, now: Long): PoopRecord? = session.transaction {
        val current = (read(id) as? ReadResult.Ok)?.record ?: return@transaction null
        val trashed = Lifecycle.softDelete(current, now)
        session.exec(
            Schema.SQL_SOFT_DELETE.sql,
            listOf(RecordStatus.TRASHED.name, trashed.deletedAt, trashed.updatedAt, id),
        )
        trashed
    }

    override fun restore(id: String, now: Long): PoopRecord? = session.transaction {
        val current = (read(id) as? ReadResult.Ok)?.record ?: return@transaction null
        if (!Lifecycle.canRestore(current, now)) return@transaction null
        val restored = Lifecycle.restore(current).copy(updatedAt = now)
        session.exec(
            Schema.SQL_RESTORE.sql,
            listOf(RecordStatus.SAVED.name, now, id),
        )
        restored
    }

    override fun purge(id: String): Boolean =
        session.update(Schema.SQL_PURGE.sql, listOf(id)) > 0

    override fun purgeExpired(now: Long): Int =
        session.update(Schema.SQL_PURGE_EXPIRED.sql, listOf(now - Lifecycle.TRASH_RETENTION_MS))

    /** 清空全部记录：只清数据，保留库、密钥与 `settings`（规格勘误同步：不得删 db.key）。 */
    override fun clearAll(now: Long) {
        session.query(Schema.PRAGMA_SECURE_DELETE)
        session.transaction {
            session.exec(Schema.SQL_CLEAR_RECORDS.sql)
            session.exec(Schema.SQL_DELETE_DRAFT.sql)
            session.exec(Schema.SQL_DELETE_AUDIT.sql)
        }
        session.exec(Schema.SQL_VACUUM)
    }

    /** 撤回同意：清空数据 + 关闭会话 + 删除密钥（库文件与门控由 `ClearRunner` 收尾）。 */
    override fun wipe(now: Long) {
        clearAll(now)
        close()
        keyProvider?.delete()
    }

    override fun draft(): Draft? =
        session.query(Schema.SQL_SELECT_DRAFT.sql).firstOrNull()?.let { DraftMapping.fromRow(it) }

    override fun putDraft(draft: Draft): Draft {
        session.exec(Schema.SQL_UPSERT_DRAFT.sql, DraftMapping.toArgs(draft))
        return draft
    }

    override fun clearDraft() {
        session.exec(Schema.SQL_DELETE_DRAFT.sql)
    }

    override fun recordAudit(action: AuditAction, at: Long) {
        session.transaction {
            session.exec(Schema.SQL_INSERT_AUDIT.sql, listOf(action.name, at))
            session.update(Schema.SQL_PURGE_AUDIT.sql, listOf(at - AUDIT_RETENTION_MS))
        }
    }

    override fun auditEntries(now: Long): List<AuditEntry> =
        session.query(Schema.SQL_SELECT_AUDIT.sql, listOf(now - AUDIT_RETENTION_MS))
            .mapNotNull { AuditMapping.fromRow(it) }

    override fun close() {
        session.close()
    }

    private fun decode(row: Row): PoopRecord? =
        codec.decode(Schema.RECORD_COLUMNS.associateWith { row[it] })

    /** 插入参数：按 [Schema.RECORD_COLUMNS] 顺序取编码后的列值。 */
    private fun argsOf(encoded: Map<String, Any?>): List<Any?> =
        Schema.RECORD_COLUMNS.map { encoded[it] }

    /** 更新参数：跳过首列 `id`，在末尾补 `WHERE id = ?`。 */
    private fun updateArgsOf(encoded: Map<String, Any?>, id: String): List<Any?> =
        Schema.RECORD_COLUMNS.drop(1).map { encoded[it] } + id

    companion object {
        /** 审计日志保留 30 天。 */
        const val AUDIT_RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1000L
    }
}
