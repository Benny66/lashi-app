package com.poopjournal.ui

import com.poopjournal.domain.Copy
import com.poopjournal.domain.EntryKind
import com.poopjournal.ui.design.AppIcon

/**
 * 三 Tab 壳层的导航状态模型（design.md D8）。
 *
 * 纯 Kotlin：**不得** import `android.*` / `androidx.*`，可在 JVM 单测里直接断言（`UiRulesTest`）。
 * 自研栈（不引 navigation-compose）：第 0 项恒为该 Tab 的根页；栈深 > 1 时隐藏底栏。
 */
sealed interface Screen {
    data object Timeline : Screen
    data object Calendar : Screen
    data class Recorder(val recordId: String? = null, val entry: EntryKind = EntryKind.HOME) : Screen
    data object Trash : Screen
    data object Stats : Screen
    data object Profile : Screen
    data object Settings : Screen
    data object About : Screen
    data object Policy : Screen
}

/** 底部三 Tab（图标与文案取 `AppIcon` 与 `Copy`）。 */
enum class AppTab(val icon: AppIcon, val label: String) {
    TIMELINE(AppIcon.TIMELINE, Copy.SCREEN_TIMELINE),
    STATS(AppIcon.CHART, Copy.SCREEN_STATS),
    PROFILE(AppIcon.USER, Copy.SCREEN_PROFILE),
}

/** 导航状态：当前 Tab + 该 Tab 的栈。 */
data class UiState(
    val tab: AppTab = AppTab.TIMELINE,
    val stack: List<Screen> = listOf(Screen.Timeline),
) {
    /** 底栏是否显示：只有停在 Tab 根页（栈深 1）时显示。 */
    val showsBottomBar: Boolean get() = stack.size == 1

    /** 栈顶页面。 */
    val top: Screen get() = stack.lastOrNull() ?: Screen.Timeline
}

/** 返回键的三种结果。 */
sealed interface BackAction {
    /** 弹栈（栈深 > 1）。 */
    data object Pop : BackAction

    /** 切回时间线 Tab 根页（在 Tab 根页但不是时间线时）。 */
    data object SwitchToTimeline : BackAction

    /** 不拦截，交系统退后台。 */
    data object Exit : BackAction
}

/** 壳层规则（纯函数，集中一处，回退只改这里）。 */
object UiRules {

    /** 某 Tab 的根页。 */
    fun root(tab: AppTab): Screen = when (tab) {
        AppTab.TIMELINE -> Screen.Timeline
        AppTab.STATS -> Screen.Stats
        AppTab.PROFILE -> Screen.Profile
    }

    /** 切 Tab：栈重置为该 Tab 根页（不保留上一 Tab 的子页，不叠栈）。 */
    fun selectTab(state: UiState, tab: AppTab): UiState = UiState(tab = tab, stack = listOf(root(tab)))

    /** 压栈：只在当前 Tab 栈内压栈。 */
    fun push(state: UiState, screen: Screen): UiState = state.copy(stack = state.stack + screen)

    /** 弹栈：栈深 > 1 才弹，否则原样（边界不越界）。 */
    fun pop(state: UiState): UiState =
        if (state.stack.size > 1) state.copy(stack = state.stack.dropLast(1)) else state

    /** 返回键三态。 */
    fun onBack(state: UiState): BackAction = when {
        state.stack.size > 1 -> BackAction.Pop
        state.tab != AppTab.TIMELINE -> BackAction.SwitchToTimeline
        else -> BackAction.Exit
    }

    /** 记录器保存成功：回时间线根页（Tab 也回到时间线，含 `entry=SHORTCUT`）。 */
    fun afterRecorderSaved(): UiState = UiState(tab = AppTab.TIMELINE, stack = listOf(Screen.Timeline))

    /** 启动态：`entry=SHORTCUT` 时栈为 `[Timeline, Recorder]`。 */
    fun start(entry: EntryKind, recordId: String?): UiState =
        if (entry == EntryKind.SHORTCUT) {
            UiState(
                tab = AppTab.TIMELINE,
                stack = listOf(Screen.Timeline, Screen.Recorder(recordId, EntryKind.SHORTCUT)),
            )
        } else {
            UiState(tab = AppTab.TIMELINE, stack = listOf(Screen.Timeline))
        }

    /** 底栏可见性（推断 OQ-2：栈深 > 1 即隐藏）。 */
    fun showsBottomBar(state: UiState): Boolean = state.showsBottomBar
}
