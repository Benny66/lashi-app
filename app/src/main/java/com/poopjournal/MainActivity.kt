package com.poopjournal

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.poopjournal.domain.EntryKind
import com.poopjournal.ui.JournalApp
import com.poopjournal.ui.PoopJournalTheme

/**
 * 静态快捷方式 / 普通启动的统一入口：解析 `record_entry=shortcut` 与 `recordId`。
 *
 * 窗口采用 edge-to-edge（内容画到系统栏下面），系统栏样式按系统深浅色分发：
 * 浅色主题用深色图标，深色主题用浅色图标；内容侧由 `AppTopBar` 的 `statusBarsPadding()`
 * 与底部操作的 `navigationBarsPadding()` 让开系统栏（见 design.md D10 / D7）。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 首帧就进入 edge-to-edge，避免启动瞬间状态栏压住顶栏
        enableEdgeToEdge()
        val entry = if (intent?.getStringExtra(EXTRA_ENTRY) == ENTRY_SHORTCUT) {
            EntryKind.SHORTCUT
        } else {
            EntryKind.HOME
        }
        val recordId = intent?.getStringExtra(EXTRA_RECORD_ID)
        setContent {
            val darkTheme = isSystemInDarkTheme()
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = systemBarStyle(darkTheme),
                    navigationBarStyle = systemBarStyle(darkTheme),
                )
            }
            PoopJournalTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    JournalApp(
                        context = applicationContext,
                        entry = entry,
                        recordId = recordId,
                    )
                }
            }
        }
    }

    /** 浅色主题 → 深色系统栏图标；深色主题 → 浅色系统栏图标。 */
    private fun systemBarStyle(darkTheme: Boolean): SystemBarStyle =
        if (darkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    companion object {
        const val EXTRA_ENTRY: String = "record_entry"
        const val ENTRY_SHORTCUT: String = "shortcut"
        const val EXTRA_RECORD_ID: String = "recordId"
    }
}
