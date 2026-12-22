package com.poopjournal

import com.poopjournal.data.ConsentGate
import com.poopjournal.data.JournalStartup
import com.poopjournal.data.StartupStep
import com.poopjournal.domain.Consent
import com.poopjournal.domain.ConsentEvent
import com.poopjournal.domain.ConsentState
import com.poopjournal.domain.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 库外同意门控（design D13）：
 * 无 `consent.gate` → 只渲染同意页、不得建库不写文件；同意确认成功后写门控；撤回同意最后删门控。
 */
class ConsentGateTest {

    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var filesDir: File

    private fun gate(): ConsentGate {
        filesDir = temp.newFolder("files")
        return ConsentGate.of(filesDir)
    }

    @Test
    fun noGateShowsConsentAndCreatesNothing() {
        val gate = gate()
        assertFalse(gate.exists())
        assertEquals(StartupStep.ShowConsent, JournalStartup.firstStep(gate))
        // 只做判定：文件系统不得出现任何新文件（不得建库、不得写草稿/设置）
        assertEquals(emptyList<String>(), filesDir.list()?.toList().orEmpty())
        assertFalse(File(filesDir, "consent.gate").exists())
    }

    @Test
    fun gateFileNameAndTokenMatchSpec() {
        assertEquals("consent.gate", ConsentGate.FILE_NAME)
        assertEquals("AGREED v1", ConsentGate.TOKEN)
        val gate = gate()
        gate.write()
        assertEquals("AGREED v1", gate.content())
        assertEquals(1, filesDir.list()?.size)
    }

    @Test
    fun gateAllowsDatabaseOpen() {
        val gate = gate()
        gate.write()
        assertEquals(StartupStep.OpenDatabase, JournalStartup.firstStep(gate))
        assertTrue(gate.exists())
    }

    @Test
    fun declineDoesNotWriteGateAndBlocksStorage() {
        val gate = gate()
        val prefs = RecordingSettingsStore()
        val declined = Consent.transition(ConsentState.UNKNOWN, ConsentEvent.DECLINE)
        prefs.save(Settings(consentState = declined))
        assertFalse("拒绝不得写门控", gate.exists())
        assertFalse(Consent.storageAllowed(declined))
        assertEquals(StartupStep.ShowConsent, JournalStartup.firstStep(gate))
    }

    @Test
    fun agreementIsPersistedBeforeGateIsWritten() {
        val events = mutableListOf<String>()
        filesDir = temp.newFolder("files-grant")
        val gate = ConsentGate.of(filesDir) { events += it }
        val prefs = RecordingSettingsStore { events += it }

        val saved = JournalStartup.grantConsent(prefs, gate, Settings(consentState = ConsentState.UNKNOWN))

        assertEquals(ConsentState.AGREED, saved.consentState)
        assertTrue(gate.exists())
        assertEquals("AGREED v1", gate.content())
        assertEquals("同意状态必须先落盘、再写门控", listOf("settings.save", "gate.write"), events)
        assertTrue(Consent.storageAllowed(saved.consentState))
    }

    @Test
    fun gateIsRemovedLastDuringRevoke() {
        val filesDir = temp.newFolder("files-revoke")
        val events = mutableListOf<String>()
        val gate = ConsentGate.of(filesDir).apply { write() }
        val trace = mutableListOf<String>()

        revokeRunner(filesDir, trace).revoke(now = 1_000L)

        assertFalse("撤回后门控必须已删除", gate.exists())
        assertEquals("门控删除必须是最后一步", "consent.gate", trace.last())
        assertTrue("先删库文件再删密钥", trace.indexOf("delete_db_file") < trace.indexOf("delete_key"))
        assertTrue("密钥删除早于门控删除", trace.indexOf("delete_key") < trace.indexOf("consent.gate"))
    }

    @Test
    fun revokingRunsOnlyWhenFlagIsSetOnStartup() {
        val filesDir = temp.newFolder("files-resume")
        val trace = mutableListOf<String>()
        val runner = revokeRunner(filesDir, trace)
        assertEquals(com.poopjournal.domain.ResumeAction.NONE, runner.resume(now = 500L))
        assertTrue(trace.isEmpty())
    }

    @Test
    fun revokingWithFlagResumesAndClearsGate() {
        val filesDir = temp.newFolder("files-resume2")
        val trace = mutableListOf<String>()
        val gate = ConsentGate.of(filesDir).apply { write() }
        val runner = revokeRunner(filesDir, trace, prefs = FakeSettingsStore(Settings(revokeInProgress = true)))
        assertEquals(com.poopjournal.domain.ResumeAction.CONTINUE_REVOKE, runner.resume(now = 500L))
        assertFalse(gate.exists())
        assertEquals(ConsentGate.FILE_NAME, trace.last())
    }

    private fun revokeRunner(
        filesDir: File,
        trace: MutableList<String>,
        prefs: FakeSettingsStore = FakeSettingsStore(Settings(consentState = ConsentState.AGREED)),
    ): com.poopjournal.data.ClearRunner {
        val gate = ConsentGate.of(filesDir)
        val keyFile = File(filesDir, "db.key").apply { writeText("k") }
        val dbFile = File(filesDir, "poopjournal.db").apply { writeText("db") }
        val store = com.poopjournal.data.InMemoryJournalStore(keyProvider = com.poopjournal.data.StaticKeyProvider(ByteArray(32), keyFile))
        return com.poopjournal.data.ClearRunner(
            store = store,
            prefs = prefs,
            gate = gate,
            keyProvider = com.poopjournal.data.StaticKeyProvider(ByteArray(32), keyFile),
            databaseFiles = listOf(dbFile),
            trace = { step ->
                val mapped = when (step) {
                    com.poopjournal.data.ClearRunner.STEP_CLEAR_GATE -> ConsentGate.FILE_NAME
                    else -> step
                }
                trace += mapped
            },
        )
    }
}

private class RecordingSettingsStore(
    private val onEvent: (String) -> Unit = {},
) : com.poopjournal.data.SettingsStore {
    private var settings = Settings()

    override fun load(): Settings = settings

    override fun save(settings: Settings): Settings {
        onEvent("settings.save")
        this.settings = settings
        return settings
    }
}

private class FakeSettingsStore(initial: Settings) : com.poopjournal.data.SettingsStore {
    private var settings = initial

    override fun load(): Settings = settings

    override fun save(settings: Settings): Settings {
        this.settings = settings
        return settings
    }
}
