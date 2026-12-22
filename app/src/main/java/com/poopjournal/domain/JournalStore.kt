package com.poopjournal.domain

import java.io.File

/** 审计动作（`audit_log.action`）；不含任何业务字段。 */
enum class AuditAction {
    CLEAR,
    EXPORT,
    REVOKE,
    PURGE,
}

/** 一条审计记录（仅动作与时间）。 */
data class AuditEntry(
    val action: AuditAction,
    val at: Long,
)

/** 读取结果：区分「没有」「读到了」「读不出来（解密失败）」。 */
sealed interface ReadResult {
    data class Ok(val record: PoopRecord) : ReadResult
    object Missing : ReadResult
    object Unreadable : ReadResult
}

/**
 * 记录存储端口（实现在 `data/`：`SqliteJournalStore` 运行时、`InMemoryJournalStore` 单测）。
 *
 * 约束：
 * - 保存 / 更新 / 清空走单事务，失败不落半条
 * - 分页查询按 `occurred_at` 倒序
 * - `clearAll` 幂等且可续做：`secure_delete` → 清空数据 → `VACUUM` → 删 `db.key`；
 *   中断后再次调用等价于续做（已清步骤重跑无副作用）
 * - `clear_in_progress` / `revoke_in_progress` 续做标记的读写由 `PrefsStore` + `ClearPolicy` 负责
 */
interface JournalStore {

    // ---- 记录 ----

    /** 保存新记录（单事务）。 */
    fun save(record: PoopRecord): PoopRecord

    /** 更新记录（单事务）：保留 `id` / `created_at` / `status`，`updated_at = now`、`version + 1`。 */
    fun update(record: PoopRecord, now: Long): PoopRecord

    /** 读取单条：`Unreadable` 表示解密失败，调用方不得覆盖原库。 */
    fun read(id: String): ReadResult

    /** 读取单条（解密失败按不存在处理；需要区分时用 [read]）。 */
    fun get(id: String): PoopRecord? = (read(id) as? ReadResult.Ok)?.record

    /** 分页查询 `SAVED`：按 `occurred_at` 倒序（同刻按 `created_at`、`id`）。 */
    fun page(limit: Int, offset: Int): List<PoopRecord>

    /** 全部 `SAVED`，按 `occurred_at` 倒序。 */
    fun saved(): List<PoopRecord>

    /** 回收站（未到期的 `TRASHED`），按 `deleted_at` 倒序。 */
    fun trash(now: Long): List<PoopRecord>

    fun softDelete(id: String, now: Long): PoopRecord?

    fun restore(id: String, now: Long): PoopRecord?

    /** 手动彻底删除。 */
    fun purge(id: String): Boolean

    /** 按 7×24h 清理到期回收站记录，返回清理条数。 */
    fun purgeExpired(now: Long): Int

    /**
     * 「清空全部记录」：幂等、可续做。只清数据（`secure_delete` → 清空 → `VACUUM`）；
     * **不得删 `db.key`、不得删库文件**，`settings` 保留（否则下次启动会落到不可读）。
     */
    fun clearAll(now: Long)

    /**
     * 「撤回同意」用：清空数据 + 关闭会话 + 删除密钥（`db.key` 与 Keystore 条目）。
     * 库文件与同意门控由调用方按顺序最后删除（见 `data/ClearRunner`）。
     */
    fun wipe(now: Long)

    // ---- 草稿（单条，恒 <= 1） ----

    fun draft(): Draft?

    fun putDraft(draft: Draft): Draft

    fun clearDraft()

    // ---- 审计 ----

    fun recordAudit(action: AuditAction, at: Long)

    /** 最近 30 天内的审计记录（`now` 之前）。 */
    fun auditEntries(now: Long): List<AuditEntry>

    // ---- 缓存清理 ----

    /** 清理 `cacheDir/export` 与 `cacheDir/share-card` 下超过 24h 的文件，返回删除个数。 */
    fun sweepCache(cacheDir: File, now: Long): Int = CacheSweeper.sweep(cacheDir, now)

    fun close()
}

/** 导出 / 竖图缓存目录清理（24h）。 */
object CacheSweeper {

    const val MAX_AGE_MS: Long = 24L * 60L * 60L * 1000L

    val DIRECTORIES: List<String> = listOf("export", "share-card")

    fun sweep(cacheDir: File, now: Long, maxAgeMs: Long = MAX_AGE_MS): Int {
        var removed = 0
        DIRECTORIES.forEach { name ->
            val dir = File(cacheDir, name)
            val files = dir.listFiles() ?: return@forEach
            files.forEach { file ->
                if (file.isFile && now - file.lastModified() > maxAgeMs) {
                    if (file.delete()) removed += 1
                }
            }
        }
        return removed
    }
}
