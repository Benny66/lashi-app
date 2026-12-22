package com.poopjournal.data

import com.poopjournal.domain.Analytics
import com.poopjournal.domain.ClearKind
import com.poopjournal.domain.ClearPolicy
import com.poopjournal.domain.ResumeAction
import com.poopjournal.domain.Settings

/**
 * `settings` 单行表（`id = 1`）的读写。默认值由 [Settings] 提供：
 * 统计关、列表模式关、震动开、`motion_override = AUTO`、同意状态 `UNKNOWN`。
 */
class PrefsStore(private val session: SqlSession) : SettingsStore {

    /** 读取设置；无行时返回默认 [Settings]（不落库）。 */
    override fun load(): Settings {
        val rows = session.query(Schema.SQL_SELECT_SETTINGS.sql)
        val row = rows.firstOrNull() ?: return Settings()
        return SettingsMapping.fromRow(row)
    }

    /** 写入设置（`INSERT OR REPLACE`，恒一行 `id = 1`）。 */
    override fun save(settings: Settings): Settings {
        session.exec(Schema.SQL_UPSERT_SETTINGS.sql, SettingsMapping.toArgs(settings))
        return settings
    }

    /** 局部更新。 */
    fun edit(transform: (Settings) -> Settings): Settings = save(transform(load()))

    /** 记录实际加密路径（`cipher_mode`）。 */
    fun setCipherMode(mode: String) {
        session.exec(Schema.SQL_SET_CIPHER_MODE.sql, listOf(mode))
    }

    // ---- 清空 / 撤回的续做标记（clear_in_progress / revoke_in_progress） ----

    /** 清空开始：落盘续做标记（撤回时同时把同意状态置为 `REVOKING`）。 */
    fun markClearInProgress(kind: ClearKind): Settings = edit { ClearPolicy.markInProgress(it, kind) }

    /** 清空完成：清掉续做标记（撤回时同意状态回到 `PENDING` 并清空设备 ID）。 */
    fun markClearFinished(kind: ClearKind): Settings = edit { ClearPolicy.markFinished(it, kind) }

    /** 启动时判定续做动作；清空中断后继续清空且不进可用界面。 */
    fun resumeAction(): ResumeAction = ClearPolicy.resumeAction(load())

    // ---- 匿名统计开关（默认关，配合本地队列） ----

    /** 开启：置位并写入随机设备 ID。 */
    fun enableStats(queue: AnalyticsQueue, deviceId: String): Settings =
        edit { Analytics.settingsAfterEnable(it, deviceId) }.also { queue.trim() }

    /** 关闭：立即停止入队与上报、清空队列并重置随机设备 ID。 */
    fun disableStats(queue: AnalyticsQueue): Settings {
        queue.clear()
        return edit { Analytics.settingsAfterDisable(it) }
    }
}
