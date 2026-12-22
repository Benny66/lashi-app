package com.poopjournal.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.poopjournal.ui.design.PoopColors
import com.poopjournal.ui.design.PoopTheme

/**
 * 旧命名色的兼容别名（设计系统 token 见 `ui/design/Tokens.kt`）。
 *
 * 保留到批次 3 结束，避免旧页面在迁移过程中断编译；新代码请直接用 `LocalPoopColors` / `PoopColors`。
 */
@Deprecated(
    "迁到设计 token：PoopColors / LocalPoopColors",
    ReplaceWith("PoopColors.Light.amberNotice", "com.poopjournal.ui.design.PoopColors"),
)
val AmberNotice: Color get() = PoopColors.Light.amberNotice

@Deprecated(
    "迁到设计 token：PoopColors / LocalPoopColors",
    ReplaceWith("PoopColors.Light.ink", "com.poopjournal.ui.design.PoopColors"),
)
val InkStrong: Color get() = PoopColors.Light.ink

@Deprecated(
    "迁到设计 token：PoopColors / LocalPoopColors",
    ReplaceWith("PoopColors.Light.inkMuted", "com.poopjournal.ui.design.PoopColors"),
)
val InkSoft: Color get() = PoopColors.Light.inkMuted

@Deprecated(
    "迁到设计 token：PoopColors / LocalPoopColors",
    ReplaceWith("PoopColors.Light.surface", "com.poopjournal.ui.design.PoopColors"),
)
val CardSurface: Color get() = PoopColors.Light.surface

/** 应用主题：签名不变，委托给 `PoopTheme`（跟随系统深浅色）。 */
@Composable
fun PoopJournalTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    PoopTheme(darkTheme = darkTheme, content = content)
}
