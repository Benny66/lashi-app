package com.poopjournal.domain

/**
 * 记录状态（design.md「状态机 · 记录对象」）。
 *
 * `DRAFT` 是尚未成为记录的草稿态；`SAVED` / `TRASHED` 对应落库 `status`；
 * `PURGED` 表示行已彻底删除（`TRASHED` 满 7×24h 或手动彻底删除），不可恢复。
 */
enum class RecordState {
    DRAFT,
    SAVED,
    TRASHED,
    PURGED,
}

/** 彻底删除（清理）结果：保留的记录 + 被彻底删除的记录 id。 */
data class PurgeResult(
    val kept: List<PoopRecord>,
    val purgedIds: List<String>,
) {
    val purgedCount: Int get() = purgedIds.size
}

/**
 * 记录生命周期：保存 / 编辑 / 软删 / 恢复 / 到期彻底删除，以及三个只放行 `SAVED` 的过滤函数。
 */
object Lifecycle {

    /** 回收站保留期：7×24 小时。 */
    const val TRASH_RETENTION_MS: Long = 7L * 24L * 60L * 60L * 1000L

    /** 删除后可撤销窗口：5 秒。 */
    const val UNDO_WINDOW_MS: Long = 5_000L

    /** 首次保存成功：状态 `SAVED`，`version` 起始 1。 */
    fun markSaved(record: PoopRecord): PoopRecord =
        record.copy(status = RecordStatus.SAVED, deletedAt = null)

    /**
     * 编辑成功：`updated_at` 更新、`version + 1`；`id` / `created_at` / `status` 保留。
     * `occurred_at` 允许随编辑变化（改发生时间不改变其它字段）。
     */
    fun applyEdit(current: PoopRecord, edited: PoopRecord, now: Long): PoopRecord = edited.copy(
        id = current.id,
        createdAt = current.createdAt,
        updatedAt = now,
        version = current.version + 1,
        status = current.status,
        deletedAt = current.deletedAt,
        schemaVersion = SCHEMA_VERSION,
    )

    /** 删除：软删进回收站，写 `deleted_at`；`id` 与 `occurred_at` 不变。 */
    fun softDelete(record: PoopRecord, now: Long): PoopRecord =
        record.copy(status = RecordStatus.TRASHED, deletedAt = now, updatedAt = now)

    /** 恢复：回到 `SAVED`，清空 `deleted_at`，保留原 `id` 与原 `occurred_at`。 */
    fun restore(trashed: PoopRecord): PoopRecord =
        trashed.copy(status = RecordStatus.SAVED, deletedAt = null)

    /** 是否满 7×24h（含恰好到期）。 */
    fun isExpired(record: PoopRecord, now: Long): Boolean {
        if (record.status != RecordStatus.TRASHED) return false
        val deletedAt = record.deletedAt ?: return false
        return now - deletedAt >= TRASH_RETENTION_MS
    }

    /** 当前状态（`TRASHED` 且已到期即 `PURGED`，不可恢复）。 */
    fun stateOf(record: PoopRecord, now: Long): RecordState = when (record.status) {
        RecordStatus.SAVED -> RecordState.SAVED
        RecordStatus.TRASHED -> if (isExpired(record, now)) RecordState.PURGED else RecordState.TRASHED
    }

    /** 可恢复：处于回收站且未到期。 */
    fun canRestore(record: PoopRecord, now: Long): Boolean = stateOf(record, now) == RecordState.TRASHED

    /** 到期清理（启动时调用）：到期的 `TRASHED` 记录被彻底删除。 */
    fun purgeExpired(records: List<PoopRecord>, now: Long): PurgeResult {
        val keep = mutableListOf<PoopRecord>()
        val purged = mutableListOf<String>()
        records.forEach { record ->
            if (isExpired(record, now)) purged += record.id else keep += record
        }
        return PurgeResult(keep, purged)
    }

    /** 手动彻底删除（二次确认后调用）：无论是否到期都移除。 */
    fun purgeById(records: List<PoopRecord>, id: String): PurgeResult {
        val keep = records.filter { it.id != id }
        return PurgeResult(keep, if (keep.size == records.size) emptyList() else listOf(id))
    }

    /** 回收站列表：仅未到期的 `TRASHED` 记录。 */
    fun trashItems(records: List<PoopRecord>, now: Long): List<PoopRecord> =
        records.filter { stateOf(it, now) == RecordState.TRASHED }

    // ---- 三个只放行 SAVED 的过滤函数（统计 / 导出 / 默认继承） ----

    fun statisticsEligible(records: List<PoopRecord>): List<PoopRecord> =
        records.filter { it.status == RecordStatus.SAVED }

    fun exportable(records: List<PoopRecord>): List<PoopRecord> =
        records.filter { it.status == RecordStatus.SAVED }

    fun inheritanceSource(records: List<PoopRecord>): List<PoopRecord> =
        records.filter { it.status == RecordStatus.SAVED }
}
