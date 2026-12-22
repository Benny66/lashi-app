package com.poopjournal

import com.poopjournal.data.ClearRunner
import com.poopjournal.data.ConsentGate
import com.poopjournal.data.InMemoryJournalStore
import com.poopjournal.data.SettingsStore
import com.poopjournal.data.StaticKeyProvider
import com.poopjournal.domain.ConsentState
import com.poopjournal.domain.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 「清空全部记录」与「撤回同意」两条清除路径必须区分（design D4）：
 *
 * - 清空：只清数据；`db.key` 与库文件仍在，`settings` 保留，门控保留 → 重启回到时间线空态
 * - 撤回：清数据 + 关库 → 删库文件 → 删 `db.key` → **最后**删门控；完成后回到同意页
 */
class ClearVsRevokeTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var dir: File
    private lateinit var dbFile: File
    private lateinit var keyFile: File
    private lateinit var gate: ConsentGate
    private lateinit var prefs: MemorySettingsStore
    private lateinit var keyProvider: StaticKeyProvider
    private lateinit var store: InMemoryJournalStore
    private lateinit var runner: ClearRunner

    private fun setUp(initial: Settings = Settings(consentState = ConsentState.AGREED, statsEnabled = true, deviceId = "device-1")) {
        dir = temp.newFolder()
        dbFile = File(dir, "poopjournal.db").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        keyFile = File(dir, "db.key").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        gate = ConsentGate.of(dir).apply { write() }
        prefs = MemorySettingsStore(initial)
        keyProvider = StaticKeyProvider(ByteArray(32) { 7 }, keyFile)
        store = InMemoryJournalStore(keyProvider = keyProvider)
        runner = ClearRunner(
            store = store,
            prefs = prefs,
            gate = gate,
            keyProvider = keyProvider,
            databaseFiles = listOf(dbFile),
        )
    }

    private fun seed() {
        store.save(testRecord(id = "r1", occurredAt = 1_000L, note = "会清掉"))
        store.putDraft(com.poopjournal.domain.Draft(shape = com.poopjournal.domain.Shape.SMOOTH))
        store.recordAudit(com.poopjournal.domain.AuditAction.EXPORT, 1_000L)
    }

    @Test
    fun clearAllKeepsKeyAndDatabaseFileAndSettings() {
        setUp()
        seed()

        val settings = runner.clearAll(now = 5_000L)

        assertEquals(0, store.rowCount)
        assertTrue(store.saved().isEmpty())
        assertTrue(store.auditEntries(5_000L).isEmpty())

        assertTrue("清空全部记录不得删 db.key", keyFile.exists())
        assertFalse(keyProvider.deleted)
        assertTrue("清空全部记录不得删库文件", dbFile.exists())
        assertTrue("清空全部记录保留同意门控", gate.exists())
        assertEquals("同意状态保留", ConsentState.AGREED, settings.consentState)
        assertEquals("设置保留", "device-1", settings.deviceId)
        assertTrue("统计开关保留", settings.statsEnabled)
        assertFalse(settings.clearInProgress)
    }

    @Test
    fun clearAllIsResumableAndRepeatable() {
        setUp()
        seed()
        runner.clearAll(now = 5_000L)
        runner.clearAll(now = 6_000L)
        assertEquals(0, store.rowCount)
        assertTrue(dbFile.exists())
        assertTrue(keyFile.exists())
    }

    @Test
    fun reopenAfterClearAllIsEmptyRatherThanUnreadable() {
        setUp()
        seed()
        runner.clearAll(now = 5_000L)

        // 库文件与密钥都还在 → 用同一把 DEK 重新打开仍是合法空库（不是「数据无法读取」）
        assertTrue(dbFile.exists())
        assertTrue(keyFile.exists())
        val reopened = InMemoryJournalStore(keyProvider = StaticKeyProvider(ByteArray(32) { 7 }, keyFile))
        assertTrue(reopened.saved().isEmpty())
        assertTrue(reopened.trash(5_000L).isEmpty())
        assertEquals(null, reopened.draft())
    }

    @Test
    fun revokeRemovesDatabaseFileKeyAndGateLast() {
        setUp()
        seed()

        val settings = runner.revoke(now = 5_000L)

        assertEquals(0, store.rowCount)
        assertFalse("撤回后库文件必须删除", dbFile.exists())
        assertFalse("撤回后 db.key 必须删除", keyFile.exists())
        assertTrue(keyProvider.deleted)
        assertFalse("撤回后同意门控最后删除", gate.exists())

        assertEquals(ConsentState.PENDING, settings.consentState)
        assertFalse(settings.revokeInProgress)
        assertFalse(settings.clearInProgress)
        assertFalse(settings.statsEnabled)
        assertEquals("", settings.deviceId)
    }

    @Test
    fun resumeAfterInterruptedRevokeFinishesTheJob() {
        setUp(Settings(consentState = ConsentState.AGREED, revokeInProgress = true, deviceId = "device-1"))
        seed()

        val action = runner.resume(now = 5_000L)

        assertEquals(com.poopjournal.domain.ResumeAction.CONTINUE_REVOKE, action)
        assertFalse(dbFile.exists())
        assertFalse(keyFile.exists())
        assertFalse(gate.exists())
        assertEquals(ConsentState.PENDING, prefs.load().consentState)
    }

    @Test
    fun resumeAfterInterruptedClearKeepsKeyAndGate() {
        setUp(Settings(consentState = ConsentState.AGREED, clearInProgress = true))
        seed()

        val action = runner.resume(now = 5_000L)

        assertEquals(com.poopjournal.domain.ResumeAction.CONTINUE_CLEAR, action)
        assertEquals(0, store.rowCount)
        assertTrue(dbFile.exists())
        assertTrue(keyFile.exists())
        assertTrue(gate.exists())
        assertFalse(prefs.load().clearInProgress)
    }

    @Test
    fun nothingToResumeIsNoop() {
        setUp()
        seed()
        assertEquals(com.poopjournal.domain.ResumeAction.NONE, runner.resume(now = 5_000L))
        assertEquals(1, store.rowCount)
        assertTrue(keyFile.exists())
    }

    @Test
    fun revokeAfterStoreCloseDoesNotCrashAndStillClearsGate() {
        setUp()
        seed()
        // 模拟真机：settings 与记录同在一个 SQLCipher 会话，store.close() 后 prefs 不可再读写
        var closed = false
        val closingStore = object : com.poopjournal.domain.JournalStore by store {
            override fun close() {
                closed = true
                store.close()
            }
        }
        val closedPrefs = object : SettingsStore {
            override fun load(): Settings =
                if (closed) throw IllegalStateException("attempt to re-open an already-closed object") else prefs.load()

            override fun save(settings: Settings): Settings =
                if (closed) throw IllegalStateException("attempt to re-open an already-closed object") else prefs.save(settings)
        }
        val revokingRunner = ClearRunner(
            store = closingStore,
            prefs = closedPrefs,
            gate = gate,
            keyProvider = keyProvider,
            databaseFiles = listOf(dbFile),
        )

        val finished = revokingRunner.revoke(now = 5_000L)

        assertFalse("撤回后库文件必须删除", dbFile.exists())
        assertFalse("撤回后 db.key 必须删除", keyFile.exists())
        assertTrue(keyProvider.deleted)
        assertFalse("关库后写设置失败不得阻断门控删除", gate.exists())
        assertEquals(ConsentState.PENDING, finished.consentState)
        assertFalse(finished.revokeInProgress)
        assertFalse(finished.clearInProgress)
        assertFalse(finished.statsEnabled)
        assertEquals("", finished.deviceId)
    }

    @Test
    fun freshAgreementAfterRevokeStartsCleanDbAndGate() {
        setUp()
        seed()
        runner.revoke(now = 5_000L)
        // 重新同意：门控重新写，库以同一路径重新建立
        gate.write()
        dbFile.writeBytes(byteArrayOf(9, 9, 9))
        assertTrue(gate.exists())
        assertTrue(dbFile.exists())
        assertEquals("AGREED v1", gate.content())
    }
}

private class MemorySettingsStore(initial: Settings) : SettingsStore {
    private var settings = initial

    override fun load(): Settings = settings

    override fun save(settings: Settings): Settings {
        this.settings = settings
        return settings
    }
}
