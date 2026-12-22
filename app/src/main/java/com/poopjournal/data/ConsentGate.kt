package com.poopjournal.data

import com.poopjournal.domain.ClearKind
import com.poopjournal.domain.ClearPolicy
import com.poopjournal.domain.JournalStore
import com.poopjournal.domain.ResumeAction
import com.poopjournal.domain.Settings
import java.io.File

/** 设置读写端口（`PrefsStore` 的抽象，便于 JVM 单测注入假实现）。 */
interface SettingsStore {
    fun load(): Settings

    fun save(settings: Settings): Settings
}

/**
 * 库外同意门控（design D13）：`filesDir/consent.gate`，明文单行 `AGREED v1`，不含任何健康信息。
 *
 * - 写入时机：点「同意并开始」且同意状态落盘成功**之后**
 * - 撤回同意：按 D4 顺序**最后**删除
 * - 「清空全部记录」：保留
 */
class ConsentGate(
    val file: File,
    private val onEvent: ((String) -> Unit)? = null,
) {

    fun exists(): Boolean = file.exists()

    fun write() {
        file.parentFile?.mkdirs()
        file.writeText(TOKEN)
        onEvent?.invoke(EVENT_WRITE)
    }

    fun clear() {
        runCatching { if (file.exists()) file.delete() }
        onEvent?.invoke(EVENT_CLEAR)
    }

    fun content(): String? = if (file.exists()) file.readText() else null

    companion object {
        const val FILE_NAME: String = "consent.gate"
        const val TOKEN: String = "AGREED v1"
        const val EVENT_WRITE: String = "gate.write"
        const val EVENT_CLEAR: String = "gate.clear"

        fun of(filesDir: File, onEvent: ((String) -> Unit)? = null): ConsentGate =
            ConsentGate(File(filesDir, FILE_NAME), onEvent)
    }
}

/** 启动第一步（纯逻辑，便于断言「无门控不得开库」）。 */
sealed interface StartupStep {
    /** 只渲染同意页：不得调用 `DbOpener.open`，不得创建任何文件。 */
    data object ShowConsent : StartupStep

    /** 门控存在，可以开库。 */
    data object OpenDatabase : StartupStep
}

/**
 * 启动顺序判定（design D13 第 1–4 步）：
 * 无门控 → 只渲染同意页；有门控 → 开库（`Unreadable` 走两选）→ `resumeAction()` 续做 → `canEnterApp` → `sweepCache`。
 */
object JournalStartup {

    const val STEP_SHOW_CONSENT: String = "show_consent"
    const val STEP_OPEN_DATABASE: String = "open_database"

    /** 纯判定：只看门控是否存在，不碰数据库、不写文件。 */
    fun firstStep(gate: ConsentGate): StartupStep =
        if (gate.exists()) StartupStep.OpenDatabase else StartupStep.ShowConsent

    /** 同意：先落盘同意状态，**成功之后**再写门控（顺序不可反）。 */
    fun grantConsent(prefs: SettingsStore, gate: ConsentGate, settings: Settings): Settings {
        val saved = prefs.save(settings.copy(consentState = com.poopjournal.domain.ConsentState.AGREED))
        gate.write()
        return saved
    }
}

/**
 * 「清空全部记录」与「撤回同意」两条清除路径（design D4）：
 *
 * - 清空（保留库）：`secure_delete` → 清数据 → `VACUUM`；不删 `db.key`、不删库文件、保留 `settings` 与门控
 * - 撤回（破弃整库）：`revoke_in_progress` 落盘 → 清空数据 + `VACUUM` → `close()` → 删库文件 →
 *   删 `db.key` → 标记完成 → **最后**删同意门控
 */
class ClearRunner(
    private val store: JournalStore,
    private val prefs: SettingsStore,
    private val gate: ConsentGate,
    private val keyProvider: KeyProvider,
    private val databaseFiles: List<File>,
    private val trace: ((String) -> Unit)? = null,
) {

    /** 「清空全部记录」：保留库与密钥，`settings` 只清掉与记录相关的缓存字段。 */
    fun clearAll(now: Long): Settings {
        log(STEP_MARK_CLEAR)
        prefs.save(prefs.load().copy(clearInProgress = true))
        log(STEP_CLEAR_DATA)
        store.clearAll(now)
        val finished = prefs.save(
            prefs.load().copy(
                clearInProgress = false,
                lastSavedAt = null,
                customSceneHistory = emptyList(),
            ),
        )
        log(STEP_CLEAR_DONE)
        return finished
    }

    /** 「撤回同意」：顺序固定，门控必须最后删。 */
    fun revoke(now: Long): Settings {
        log(STEP_MARK_REVOKE)
        val marked = prefs.save(ClearPolicy.markInProgress(prefs.load(), ClearKind.REVOKE))
        log(STEP_CLEAR_DATA)
        store.clearAll(now)
        log(STEP_CLOSE_DB)
        store.close()
        log(STEP_DELETE_DB_FILE)
        databaseFiles.forEach { file -> runCatching { if (file.exists()) file.delete() } }
        log(STEP_DELETE_KEY)
        keyProvider.delete()
        // 关库后真实实现（SQLCipher 会话）已不可读写：设值用关库前快照推算，落盘失败不得阻断门控删除；
        // 设置随库一并销毁，下次同意时新库即为默认值（PENDING / 空设备 ID）。
        val finished = ClearPolicy.markFinished(marked, ClearKind.REVOKE)
        val persisted = runCatching { prefs.save(finished) }.getOrNull() ?: finished
        log(STEP_CLEAR_GATE)
        gate.clear()
        return persisted
    }

    /** 启动续做：有标记则继续；返回所执行的动作。 */
    fun resume(now: Long): ResumeAction {
        val action = ClearPolicy.resumeAction(prefs.load())
        when (action) {
            ResumeAction.CONTINUE_REVOKE -> revoke(now)
            ResumeAction.CONTINUE_CLEAR -> clearAll(now)
            ResumeAction.NONE -> Unit
        }
        return action
    }

    private fun log(step: String) {
        trace?.invoke(step)
    }

    companion object {
        const val STEP_MARK_CLEAR: String = "mark_clear"
        const val STEP_MARK_REVOKE: String = "mark_revoke"
        const val STEP_CLEAR_DATA: String = "clear_data"
        const val STEP_CLOSE_DB: String = "close_db"
        const val STEP_DELETE_DB_FILE: String = "delete_db_file"
        const val STEP_DELETE_KEY: String = "delete_key"
        const val STEP_CLEAR_GATE: String = "clear_gate"
        const val STEP_CLEAR_DONE: String = "clear_done"
        const val STEP_REVOKE_DONE: String = "revoke_done"
    }
}

/**
 * 「数据无法读取」页的「清空并重新开始」：库已不可解密，此时没有可用的库会话
 * （`ClearRunner` 为空、`settings` 读不到），因此直接删除库文件、密钥与同意门控，
 * 回到同意页重新开始；顺序同样是门控最后删，避免删到一半重启后把不可解密的旧库当可用库打开。
 */
object UnreadableReset {

    /** 返回是否把残留文件清理干净（幂等：文件不存在视为已清理）。 */
    fun reset(databaseFiles: List<File>, keyProvider: KeyProvider, gate: ConsentGate): Boolean {
        var ok = true
        databaseFiles.forEach { file ->
            runCatching { if (file.exists() && !file.delete()) ok = false }
                .onFailure { ok = false }
        }
        runCatching { keyProvider.delete() }.onFailure { ok = false }
        gate.clear()
        return ok
    }
}
