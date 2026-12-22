package com.poopjournal.ui

import android.content.Context
import android.content.Intent
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.poopjournal.data.AnalyticsQueue
import com.poopjournal.data.AnalyticsSinks
import com.poopjournal.data.CipherCodec
import com.poopjournal.data.ClearRunner
import com.poopjournal.data.ConsentGate
import com.poopjournal.data.DbOpener
import com.poopjournal.data.FallbackCodec
import com.poopjournal.data.JournalStartup
import com.poopjournal.data.KeyState
import com.poopjournal.data.OpenResult
import com.poopjournal.data.PrefsStore
import com.poopjournal.data.SafExporter
import com.poopjournal.data.Schema
import com.poopjournal.data.ShareCardRenderer
import com.poopjournal.data.SqliteJournalStore
import com.poopjournal.data.StartupStep
import com.poopjournal.data.UnreadableReset
import com.poopjournal.domain.Analytics
import com.poopjournal.domain.AnalyticsEvent
import com.poopjournal.domain.AnalyticsSink
import com.poopjournal.domain.CipherMode
import com.poopjournal.domain.ClearKind
import com.poopjournal.domain.ConsentState
import com.poopjournal.domain.Copy
import com.poopjournal.domain.EntryKind
import com.poopjournal.domain.JournalStore
import com.poopjournal.domain.MotionOverride
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Portable
import com.poopjournal.domain.RecorderEvent
import com.poopjournal.domain.RecorderMode
import com.poopjournal.domain.ResumeAction
import com.poopjournal.domain.Settings
import com.poopjournal.domain.ShareCardDefaults
import com.poopjournal.domain.ShareCardSpec
import com.poopjournal.domain.Stats
import com.poopjournal.ui.design.AppCard
import com.poopjournal.ui.design.BottomTabBar
import com.poopjournal.ui.design.ErrorState
import com.poopjournal.ui.design.LoadingState
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopTab
import com.poopjournal.ui.design.PoopTabs
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.PrimaryButton
import com.poopjournal.ui.design.QuietButton
import com.poopjournal.ui.design.UndoBar
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** 启动阶段（design D13）。 */
enum class AppStage {
    BOOT,
    CONSENT,
    UNREADABLE,
    MAIN,
}

/**
 * 应用状态持有者：按 design D13 固定启动顺序接线，并暴露记录 / 设置 / 清空 / 撤回 / 导出 / 分享动作。
 */
class JournalGraph(private val context: Context) {

    val gate: ConsentGate = ConsentGate.of(context.filesDir)

    var stage by mutableStateOf(AppStage.BOOT)
    var settings by mutableStateOf(Settings())
    var records by mutableStateOf(emptyList<PoopRecord>())
    var trash by mutableStateOf(emptyList<PoopRecord>())
    var unreadableReason: String? = null
    var declined by mutableStateOf(false)

    private var store: JournalStore? = null
    private var prefs: PrefsStore? = null
    private var clearRunner: ClearRunner? = null
    private var exporter: SafExporter? = null

    val queue: AnalyticsQueue by lazy { AnalyticsQueue(AnalyticsSinks.queueFile(context.filesDir)) }
    val sink: AnalyticsSink by lazy { AnalyticsSinks.create(queue) }
    val renderer: ShareCardRenderer by lazy { ShareCardRenderer(context) }

    val journalStore: JournalStore? get() = store

    fun settingsStore(): com.poopjournal.data.SettingsStore? = prefs

    /** 启动：无门控只渲染同意页；有门控 → 开库 → 续做 → 判同意 → 清缓存。 */
    fun bootstrap(now: Long = System.currentTimeMillis()) {
        if (JournalStartup.firstStep(gate) == StartupStep.ShowConsent) {
            stage = AppStage.CONSENT
            return
        }
        when (val result = open()) {
            is OpenResult.Unreadable -> Unit
            is OpenResult.Opened -> {
                when (clearRunner?.resume(now)) {
                    ResumeAction.CONTINUE_REVOKE -> {
                        // 续做撤回已关库并删库/密钥/门控：释放旧会话，设置按默认值（未同意）回同意页。
                        releaseSession()
                        stage = AppStage.CONSENT
                        return
                    }

                    else -> Unit
                }
                settings = prefs?.load() ?: Settings()
                if (settings.consentState != ConsentState.AGREED || !gate.exists()) {
                    stage = AppStage.CONSENT
                    return
                }
                refresh(now)
                store?.sweepCache(context.cacheDir, now)
                stage = AppStage.MAIN
            }
        }
    }

    /** 同意并开始：开库 → 同意落盘 → 写门控（顺序不可反）。 */
    fun agree(ageConfirmed: Boolean, now: Long = System.currentTimeMillis()) {
        if (store == null) {
            val result = open()
            if (result !is OpenResult.Opened) return
        }
        val prefsStore = prefs ?: return
        settings = JournalStartup.grantConsent(
            prefsStore,
            gate,
            settings.copy(ageConfirmed = ageConfirmed, consentState = ConsentState.AGREED, consentAt = now),
        )
        refresh(now)
        record(AnalyticsEvent.CONSENT_ACTION, mapOf("action" to "agree", "age_confirmed" to "true"), now)
        stage = AppStage.MAIN
    }

    /** 拒绝：不建库、不写文件、不写门控。 */
    fun decline(now: Long = System.currentTimeMillis()) {
        declined = true
        settings = settings.copy(consentState = ConsentState.PENDING)
        record(AnalyticsEvent.CONSENT_ACTION, mapOf("action" to "decline", "age_confirmed" to "false"), now)
    }

    /** 撤回同意：清数据 + 关库 + 删库文件 + 删 db.key + 最后删门控。 */
    fun revoke(now: Long = System.currentTimeMillis()) {
        val finished = clearRunner?.revoke(now)
        releaseSession()
        if (finished != null) settings = finished
        stage = AppStage.CONSENT
    }

    /** 「数据无法读取」→「清空并重新开始」：删库文件、密钥、门控后回到同意页。 */
    fun resetUnreadable() {
        UnreadableReset.reset(
            databaseFiles = databaseFiles(),
            keyProvider = DbOpener.keyProvider(context),
            gate = gate,
        )
        releaseSession()
        stage = AppStage.CONSENT
    }

    /** 释放当前库会话并回到「未同意」默认状态（撤回完成 / 不可读页重置后调用）。 */
    private fun releaseSession() {
        store = null
        prefs = null
        clearRunner = null
        exporter = null
        records = emptyList()
        trash = emptyList()
        settings = Settings()
        unreadableReason = null
    }

    /** 清空全部记录：保留库、密钥、settings 与门控。 */
    fun clearAll(now: Long = System.currentTimeMillis()) {
        clearRunner?.clearAll(now)
        refresh(now)
        record(AnalyticsEvent.MODE_SWITCH, emptyMap(), now)
    }

    fun refresh(now: Long = System.currentTimeMillis()) {
        val current = store ?: return
        records = current.saved()
        trash = current.trash(now)
    }

    fun saveRecord(record: PoopRecord, editing: Boolean, now: Long): Boolean {
        val current = store ?: return false
        return try {
            if (editing) current.update(record, now) else current.save(record)
            refresh(now)
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun softDelete(id: String, now: Long) {
        store?.softDelete(id, now)
        refresh(now)
    }

    fun restore(id: String, now: Long) {
        store?.restore(id, now)
        refresh(now)
    }

    fun purge(id: String, now: Long) {
        store?.purge(id)
        refresh(now)
    }

    fun updateSettings(now: Long = System.currentTimeMillis(), transform: (Settings) -> Settings) {
        val prefsStore = prefs ?: return
        val before = settings
        val next = transform(before)
        settings = prefsStore.save(next)
        if (next.statsEnabled && !before.statsEnabled) {
            val deviceId = java.util.UUID.randomUUID().toString()
            settings = prefsStore.enableStats(queue, deviceId)
        } else if (!next.statsEnabled && before.statsEnabled) {
            settings = prefsStore.disableStats(queue)
            settings = settings.copy(statsEnabled = false)
        }
    }

    fun export(uri: android.net.Uri, format: String, now: Long = System.currentTimeMillis()): Boolean {
        val content = if (format == "csv") Portable.csv(records) else Portable.json(records)
        val ok = exporter?.export(uri, content, now) ?: false
        if (ok) record(AnalyticsEvent.EXPORT_DONE, mapOf("format" to format, "count_bucket" to "1–50"), now)
        return ok
    }

    fun exportIntent(mime: String, format: String, now: Long): Intent? =
        exporter?.createDocumentIntent(mime, SafExporter.fileName(format, now))

    /** 生成分享竖图 PNG（落 `cacheDir/share-card/<ts>.png`）；成功记 `share_card_exported`，不再直接起分享面板。 */
    fun renderShareCard(record: PoopRecord, spec: ShareCardSpec, now: Long = System.currentTimeMillis()): File? {
        val file = runCatching { renderer.render(record, spec, now) }.getOrNull() ?: return null
        record(
            AnalyticsEvent.SHARE_CARD_EXPORTED,
            mapOf("visible_fields_count" to spec.visibleFieldsCount.toString()),
            now,
        )
        return file
    }

    /** 对已生成的分享竖图发起系统分享（FileProvider + ACTION_SEND）。 */
    fun shareFile(file: File): Intent = renderer.shareIntent(file)

    fun record(event: AnalyticsEvent, props: Map<String, String>, now: Long) {
        val current = settings
        if (!current.statsEnabled) return
        val payload = Analytics.payload(event, props, current.deviceId, appVersion(), now) ?: return
        sink.emit(payload)
    }

    fun appVersion(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
    }.getOrDefault("1.0.0")

    private fun open(): OpenResult {
        val keyProvider = DbOpener.keyProvider(context)
        val result = DbOpener.open(context, keyProvider)
        return when (result) {
            is OpenResult.Unreadable -> {
                unreadableReason = result.reason
                stage = AppStage.UNREADABLE
                result
            }

            is OpenResult.Opened -> {
                val prefsStore = PrefsStore(result.session)
                val codec = when (result.cipherMode) {
                    CipherMode.SQLCIPHER -> CipherCodec
                    CipherMode.FALLBACK -> {
                        val dek = (keyProvider.load(false) as? KeyState.Ready)?.dek
                        if (dek != null) FallbackCodec(dek) else CipherCodec
                    }
                }
                val journalStore = SqliteJournalStore(result.session, keyProvider, codec)
                store = journalStore
                prefs = prefsStore
                exporter = SafExporter(context, journalStore)
                clearRunner = ClearRunner(
                    store = journalStore,
                    prefs = prefsStore,
                    gate = gate,
                    keyProvider = keyProvider,
                    databaseFiles = databaseFiles(),
                )
                result
            }
        }
    }

    private fun databaseFiles(): List<java.io.File> {
        val db = context.getDatabasePath(Schema.DB_NAME)
        return listOf(db, java.io.File(db.path + "-wal"), java.io.File(db.path + "-shm"), java.io.File(db.path + "-journal"))
    }
}

/** 请求固定到桌面的独立快捷方式（API 26+）。 */
fun requestPinRecordShortcut(context: Context) {
    runCatching {
        val manager = context.getSystemService(android.content.pm.ShortcutManager::class.java)
        if (manager == null || !ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return
        val intent = Intent(context, com.poopjournal.MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            putExtra("record_entry", "shortcut")
        }
        val shortcut = ShortcutInfoCompat.Builder(context, "record_pin")
            .setShortLabel(Copy.SHORTCUT_SHORT)
            .setLongLabel(Copy.SHORTCUT_LONG)
            .setIcon(IconCompat.createWithResource(context, android.R.drawable.ic_menu_edit))
            .setIntent(intent)
            .build()
        ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }
}

private fun vibrate(context: Context) {
    runCatching {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        vibrator.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

/**
 * 应用根：同意门 → 主界面（三 Tab 壳层：时间线 / 统计 / 我的 + 二级页 + 记录器全屏）。
 *
 * 导航状态走 `ui/Nav.kt` 的 `UiState` + `UiRules`（切 Tab 不叠栈、栈深 > 1 隐藏底栏、
 * `BackHandler` 三态、`entry=SHORTCUT` 启动栈 `[Timeline, Recorder]`）。
 */
@Composable
fun JournalApp(
    context: Context,
    entry: EntryKind = EntryKind.HOME,
    recordId: String? = null,
) {
    val graph = remember { JournalGraph(context) }
    val colors = LocalPoopColors.current
    var nav by remember { mutableStateOf(UiState()) }
    var initialized by remember { mutableStateOf(false) }
    var undo by remember { mutableStateOf<UndoPrompt?>(null) }
    var sharePreview by remember { mutableStateOf<SharePreviewState?>(null) }
    var showRevoke by remember { mutableStateOf(false) }
    var showClear by remember { mutableStateOf(false) }
    var filterDate by remember { mutableStateOf<LocalDate?>(null) }
    var highlightId by remember { mutableStateOf<String?>(null) }
    var highlightAt by remember { mutableStateOf(0L) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    val jsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(SafExporter.MIME_JSON),
    ) { uri -> if (uri != null) graph.export(uri, "json", now) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(SafExporter.MIME_CSV),
    ) { uri -> if (uri != null) graph.export(uri, "csv", now) }

    LaunchedEffect(Unit) { graph.bootstrap() }

    LaunchedEffect(graph.stage) {
        if (graph.stage == AppStage.MAIN && !initialized) {
            initialized = true
            nav = UiRules.start(entry, recordId)
            graph.record(
                AnalyticsEvent.REC_PAGE_VIEW,
                mapOf("entry" to entry.name.lowercase(), "mode" to "visual"),
                now,
            )
        }
    }

    // 高亮 1.2s / 撤销 5s 到期后推进 `now`，让高亮与撤销浮层自然结束
    LaunchedEffect(highlightId, undo?.recordId) {
        now = System.currentTimeMillis()
        val deadlines = listOfNotNull(
            highlightId?.let { highlightAt + TimelineStateBuilder.HIGHLIGHT_MS },
            undo?.expiresAt,
        )
        if (deadlines.isEmpty()) return@LaunchedEffect
        val wait = deadlines.max() - System.currentTimeMillis()
        if (wait > 0) delay(wait + 60L)
        now = System.currentTimeMillis()
        if (highlightId != null) highlightId = null
    }

    BackHandler(enabled = sharePreview != null || UiRules.onBack(nav) != BackAction.Exit) {
        if (sharePreview != null) {
            // 分享预览浮层打开时，返回键等价于关闭预览（回时间线）
            sharePreview = null
        } else {
            when (UiRules.onBack(nav)) {
                BackAction.Pop -> nav = UiRules.pop(nav)
                BackAction.SwitchToTimeline -> nav = UiRules.selectTab(nav, AppTab.TIMELINE)
                BackAction.Exit -> Unit
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
        when (graph.stage) {
            AppStage.BOOT -> {
                var showDots by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(300)
                    showDots = true
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (showDots) LoadingState()
                }
            }

            AppStage.CONSENT -> ConsentHost(graph)

            AppStage.UNREADABLE -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.bg),
            ) {
                ErrorState(
                    onClear = {
                        graph.resetUnreadable()
                        nav = UiState()
                    },
                    onKeep = { /* 保留：停在提示页，不清空不覆盖 */ },
                    modifier = Modifier.weight(1f),
                )
            }

            AppStage.MAIN -> {
                val state = nav
                val screen = state.top
                val showBar = UiRules.showsBottomBar(state)
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            when (screen) {
                                Screen.Timeline -> {
                                    val timeline = TimelineStateBuilder.build(
                                        records = graph.records,
                                        now = now,
                                        filterDate = filterDate,
                                        highlightedId = highlightId,
                                        highlightAt = highlightAt,
                                        undo = undo,
                                    )
                                    TimelineScreen(
                                        overview = Stats.overview(graph.records, now),
                                        filtered = graph.records.filter { record ->
                                            filterDate == null ||
                                                TimelineStateBuilder.localDate(
                                                    record.occurredAt,
                                                    ZoneId.systemDefault(),
                                                ) == filterDate
                                        },
                                        groups = timeline.groups,
                                        empty = timeline.empty,
                                        showSample = timeline.showSample,
                                        sample = timeline.sample,
                                        highlighted = timeline.highlighted,
                                        now = now,
                                        filterDate = filterDate,
                                        onRecord = { nav = UiRules.push(nav, Screen.Recorder()) },
                                        onEdit = { id ->
                                            nav = UiRules.push(nav, Screen.Recorder(id, EntryKind.EDIT))
                                        },
                                        onDelete = { id ->
                                            val stamp = System.currentTimeMillis()
                                            now = stamp
                                            graph.softDelete(id, stamp)
                                            undo = UndoPrompt(id, stamp + TimelineStateBuilder.UNDO_MS)
                                        },
                                        onShare = { record ->
                                            // 直接生成默认 spec 的竖图并进入预览页（不再弹字段勾选弹窗）
                                            val stamp = System.currentTimeMillis()
                                            now = stamp
                                            val spec = ShareCardDefaults.default()
                                            graph.renderShareCard(record, spec, stamp)?.let { file ->
                                                sharePreview = SharePreviewState(record, spec, file)
                                            }
                                        },
                                        onDismissSample = { /* 示例不落库，删除仅为界面态 */ },
                                        onClearFilter = { filterDate = null },
                                        onCalendar = { nav = UiRules.push(nav, Screen.Calendar) },
                                    )
                                }

                                Screen.Calendar -> CalendarScreen(
                                    records = graph.records,
                                    zone = ZoneId.systemDefault(),
                                    selectedDate = filterDate,
                                    onPickDate = { date ->
                                        filterDate = date
                                        nav = UiRules.selectTab(nav, AppTab.TIMELINE)
                                    },
                                    onBack = { nav = UiRules.pop(nav) },
                                )

                                Screen.Trash -> TrashScreen(
                                    items = graph.trash,
                                    onRestore = { id -> graph.restore(id, now) },
                                    onPurge = { id -> graph.purge(id, now) },
                                    onBack = { nav = UiRules.pop(nav) },
                                )

                                Screen.Stats -> StatsScreen(records = graph.records, now = now)

                                Screen.Profile -> ProfileScreen(
                                    settings = graph.settings,
                                    versionName = graph.appVersion(),
                                    onSettings = { nav = UiRules.push(nav, Screen.Settings) },
                                    onStats = { nav = UiRules.selectTab(nav, AppTab.STATS) },
                                    onCalendar = { nav = UiRules.push(nav, Screen.Calendar) },
                                    onTrash = { nav = UiRules.push(nav, Screen.Trash) },
                                    onAbout = { nav = UiRules.push(nav, Screen.About) },
                                    onPolicy = { nav = UiRules.push(nav, Screen.Policy) },
                                    onExportJson = { jsonLauncher.launch(SafExporter.fileName("json", now)) },
                                    onExportCsv = { csvLauncher.launch(SafExporter.fileName("csv", now)) },
                                    onAddShortcut = { requestPinRecordShortcut(context) },
                                    onRevoke = { showRevoke = true },
                                    onClearAll = { showClear = true },
                                )

                                Screen.Settings -> SettingsScreen(
                                    settings = graph.settings,
                                    onToggleListMode = { checked ->
                                        graph.updateSettings { it.copy(listMode = checked) }
                                        graph.record(
                                            AnalyticsEvent.MODE_SWITCH,
                                            mapOf("to" to if (checked) "list" else "visual"),
                                            now,
                                        )
                                    },
                                    onToggleVibrate = { checked ->
                                        graph.updateSettings { it.copy(vibrateEnabled = checked) }
                                    },
                                    onToggleReduceMotion = { checked ->
                                        graph.updateSettings {
                                            it.copy(
                                                motionOverride = if (checked) {
                                                    MotionOverride.REDUCED
                                                } else {
                                                    MotionOverride.AUTO
                                                },
                                            )
                                        }
                                    },
                                    onToggleStats = { checked ->
                                        graph.updateSettings { it.copy(statsEnabled = checked) }
                                    },
                                    onBack = { nav = UiRules.pop(nav) },
                                )

                                Screen.About -> AboutScreen(
                                    versionName = graph.appVersion(),
                                    onBack = { nav = UiRules.pop(nav) },
                                )

                                Screen.Policy -> PolicyScreen(
                                    onExit = { nav = UiRules.pop(nav) },
                                    onBack = { nav = UiRules.pop(nav) },
                                )

                                is Screen.Recorder -> RecorderHost(
                                    graph = graph,
                                    screen = screen,
                                    onSaved = { savedId ->
                                        undo = null
                                        graph.refresh(now)
                                        nav = UiRules.afterRecorderSaved()
                                        if (savedId != null) {
                                            highlightAt = System.currentTimeMillis()
                                            highlightId = savedId
                                        }
                                    },
                                    onEdit = { id ->
                                        nav = UiRules.push(
                                            UiRules.afterRecorderSaved(),
                                            Screen.Recorder(id, EntryKind.EDIT),
                                        )
                                    },
                                    onExit = { nav = UiRules.pop(nav) },
                                )
                            }
                        }

                        if (showBar) {
                            BottomTabBar(
                                selected = PoopTabs.ALL[state.tab.ordinal],
                                onSelect = { tab -> nav = UiRules.selectTab(state, tab.toAppTab()) },
                            )
                        }
                    }

                    // 撤销浮层：浮在底栏之上（不遮挡底栏），5 秒后自动消失
                    undo?.takeIf { it.isValid(now) }?.let { prompt ->
                        UndoBar(
                            text = Copy.DELETED_ONE,
                            actionLabel = Copy.UNDO,
                            onAction = {
                                val stamp = System.currentTimeMillis()
                                now = stamp
                                graph.restore(prompt.recordId, stamp)
                                undo = null
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = if (showBar) 80.dp else 16.dp)
                                .navigationBarsPadding(),
                        )
                    }
                }

                sharePreview?.let { pv ->
                    ShareCardPreviewDialog(
                        file = pv.file,
                        spec = pv.spec,
                        onSpecChange = { newSpec ->
                            val stamp = System.currentTimeMillis()
                            now = stamp
                            graph.renderShareCard(pv.record, newSpec, stamp)?.let { next ->
                                sharePreview = pv.copy(spec = newSpec, file = next)
                            }
                        },
                        onShare = {
                            val intent = graph.shareFile(pv.file)
                            runCatching {
                                // context 是 applicationContext：chooser 本身也必须带 NEW_TASK 才能拉起系统面板
                                val chooser = Intent.createChooser(intent, Copy.SHARE)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(chooser)
                            }
                        },
                        onDismiss = { sharePreview = null },
                    )
                }

                if (showRevoke) {
                    ClearConfirmDialog(
                        title = Copy.REVOKE_TITLE,
                        body = Copy.REVOKE_BODY,
                        confirmLabel = Copy.REVOKE_TITLE,
                        onConfirm = {
                            showRevoke = false
                            graph.revoke(now)
                            nav = UiState()
                        },
                        onDismiss = { showRevoke = false },
                    )
                }

                if (showClear) {
                    ClearConfirmDialog(
                        title = Copy.CLEAR_TITLE,
                        body = Copy.CLEAR_BODY,
                        confirmLabel = Copy.CLEAR_ALL,
                        onConfirm = {
                            showClear = false
                            graph.clearAll(now)
                        },
                        onDismiss = { showClear = false },
                    )
                }
            }
        }
    }
}

private fun PoopTab.toAppTab(): AppTab =
    AppTab.entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: AppTab.TIMELINE

@Composable
private fun ConsentHost(graph: JournalGraph) {
    val colors = LocalPoopColors.current
    var showPolicy by remember { mutableStateOf(false) }
    if (showPolicy) {
        PolicyScreen(onExit = { showPolicy = false }, onBack = null)
        return
    }
    if (graph.declined) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.weight(1f))
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = Copy.CONSENT_SUMMARY,
                    style = PoopType.bodyM.style.copy(color = colors.ink),
                )
            }
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                text = Copy.CONSENT_VIEW_POLICY,
                onClick = { showPolicy = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.padding(4.dp))
            QuietButton(
                text = Copy.CONSENT_AGREE,
                onClick = { graph.declined = false },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.padding(16.dp))
        }
        return
    }
    ConsentScreen(
        onAgree = { graph.agree(ageConfirmed = true) },
        onDecline = { graph.decline() },
        onViewPolicy = { showPolicy = true },
        declined = graph.declined,
    )
}

/** 记录器宿主：可视化与简洁列表共用同一个 ViewModel / state / reducer。 */
@Composable
private fun RecorderHost(
    graph: JournalGraph,
    screen: Screen.Recorder,
    onSaved: (String?) -> Unit,
    onEdit: (String) -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalPoopColors.current
    val store = graph.journalStore
    val settingsStore = graph.settingsStore()
    if (store == null || settingsStore == null) return
    val viewModel = remember(screen) {
        RecorderViewModel(
            context = context,
            store = store,
            prefs = settingsStore,
            vibrateOnce = { vibrate(context) },
        )
    }
    LaunchedEffect(screen) {
        viewModel.start(
            entry = screen.entry,
            recordId = screen.recordId,
            onSaved = onSaved,
            onEdit = onEdit,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        viewModel.message?.let { message ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = message,
                    style = PoopType.label.style.copy(color = colors.amberNotice),
                    modifier = Modifier.weight(1f),
                )
                QuietButton(
                    text = Copy.CLOSE,
                    onClick = { viewModel.consumeMessage() },
                    textStyle = PoopType.label.style,
                )
            }
        }
        val mode = viewModel.state.mode
        if (mode == RecorderMode.LIST) {
            ListRecorderScreen(
                viewModel = viewModel,
                lastSavedId = graph.records.maxByOrNull { it.createdAt }?.id,
                onExit = onExit,
                onSwitchMode = {
                    graph.updateSettings { it.copy(listMode = false) }
                    viewModel.onEvent(RecorderEvent.SetMode(RecorderMode.VISUAL))
                },
            )
        } else {
            RecorderScreen(
                viewModel = viewModel,
                lastSavedId = graph.records.maxByOrNull { it.createdAt }?.id,
                onExit = onExit,
                onSwitchMode = {
                    graph.updateSettings { it.copy(listMode = true) }
                    viewModel.onEvent(RecorderEvent.SetMode(RecorderMode.LIST))
                },
            )
        }
    }
}


/** 分享预览状态：记录 + 当前字段选项 + 已生成的 PNG（切换「显示备注/自定义场景名」时重渲染并替换 file）。 */
private data class SharePreviewState(
    val record: PoopRecord,
    val spec: ShareCardSpec,
    val file: File,
)
