package com.poopjournal.data

import android.content.Context
import com.poopjournal.domain.CipherMode
import com.poopjournal.domain.Settings

/** 打开结果：可用会话（带实际加密路径）或「数据无法读取」。 */
sealed interface OpenResult {
    data class Opened(val session: SqlSession, val cipherMode: CipherMode) : OpenResult

    /** 密钥丢失 / 文件损坏：不覆盖、不删除原库，界面提示「数据无法读取」并提供两个选择。 */
    data class Unreadable(val reason: String) : OpenResult
}

/**
 * 打开数据库：先探测 SQLCipher（主方案），失败退化到系统 SQLite（字段级加密），
 * 并把实际路径写入 `settings.cipher_mode`；运行期不切换。
 */
object DbOpener {

    private const val TAG: String = "PoopJournal"

    const val REASON_KEY_UNREADABLE: String = "key_unreadable"
    const val REASON_OPEN_FAILED: String = "open_failed"

    /** 打开并建表；`settings` 行的 `cipher_mode` 会被写成实际路径。 */
    fun open(context: Context, keyProvider: KeyProvider): OpenResult {
        val keyState = keyProvider.load(createIfMissing = true)
        val dek = when (keyState) {
            is KeyState.Ready -> keyState.dek
            KeyState.Missing, KeyState.Unreadable -> return OpenResult.Unreadable(REASON_KEY_UNREADABLE)
        }

        val dbFile = context.getDatabasePath(Schema.DB_NAME)
        dbFile.parentFile?.mkdirs()

        val cipherSession = try {
            SqlCipherSession.open(dbFile, encodePassphrase(dek))
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "cipher_open_failed:" + t.javaClass.name + ":" + t.message)
            null
        }
        if (cipherSession != null) {
            return finish(cipherSession, CipherMode.SQLCIPHER, context, keyProvider)
        }

        val frameworkSession = try {
            FrameworkSession(JournalOpenHelper(context))
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "framework_open_failed:" + t.javaClass.name + ":" + t.message)
            return OpenResult.Unreadable(REASON_OPEN_FAILED)
        }
        return finish(frameworkSession, CipherMode.FALLBACK, context, keyProvider)
    }

    /** 只读探测：已有库能否打开（不建库、不改 cipher_mode）。 */
    fun probe(context: Context, keyProvider: KeyProvider): CipherMode? {
        val keyState = keyProvider.load(createIfMissing = false)
        val dek = (keyState as? KeyState.Ready)?.dek ?: return null
        val dbFile = context.getDatabasePath(Schema.DB_NAME)
        if (!dbFile.exists()) return null
        val session = try {
            SqlCipherSession.open(dbFile, encodePassphrase(dek))
        } catch (t: Throwable) {
            null
        }
        if (session != null) {
            session.close()
            return CipherMode.SQLCIPHER
        }
        return CipherMode.FALLBACK
    }

    private fun finish(
        session: SqlSession,
        mode: CipherMode,
        context: Context,
        keyProvider: KeyProvider,
    ): OpenResult {
        try {
            ensureSchema(session)
            val store = PrefsStore(session)
            val settings = store.load()
            if (settings.cipherMode != mode) store.save(settings.copy(cipherMode = mode))
        } catch (t: Throwable) {
            android.util.Log.w(TAG, "schema_failed:" + t.javaClass.name + ":" + t.message + ":" + t.stackTrace.take(3).joinToString("<-"))
            runCatching { session.close() }
            return OpenResult.Unreadable(REASON_OPEN_FAILED)
        }
        return OpenResult.Opened(session, mode)
    }

    /** 建表 + 索引（幂等），并在连接上打开 `secure_delete`。 */
    fun ensureSchema(session: SqlSession) {
        // PRAGMA 会返回一行结果：必须走 query/rawQuery，不能走 execSQL（SQLCipher 会抛
        // "Queries can be performed using SQLiteDatabase query or rawQuery methods only."）
        session.query(Schema.PRAGMA_SECURE_DELETE)
        Schema.CREATE_STATEMENTS.forEach { session.exec(it) }
    }

    /** SQLCipher 口令 = DEK 的 Base64。 */
    fun encodePassphrase(dek: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(dek)

    /** 运行时装配用的 `KeyProvider`（`noBackupFilesDir/db.key`）。 */
    fun keyProvider(context: Context): KeyProvider =
        AndroidKeystoreKeyProvider(java.io.File(context.noBackupFilesDir, AndroidKeystoreKeyProvider.KEY_FILE_NAME))

    /** 便捷：打开后返回 `Settings` 快照（读不到时返回默认值）。 */
    fun settingsOf(session: SqlSession): Settings = PrefsStore(session).load()
}
