package com.poopjournal

import com.poopjournal.domain.EntryKind
import com.poopjournal.ui.AppTab
import com.poopjournal.ui.BackAction
import com.poopjournal.ui.Screen
import com.poopjournal.ui.UiRules
import com.poopjournal.ui.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** design.md D8 / D11：三 Tab 栈规则、返回三态、保存回落、快捷方式启动、底栏可见性。 */
class UiRulesTest {

    @Test
    fun startFromHomeIsTimelineOnly() {
        val state = UiRules.start(EntryKind.HOME, null)
        assertEquals(AppTab.TIMELINE, state.tab)
        assertEquals(listOf<Screen>(Screen.Timeline), state.stack)
        assertTrue(UiRules.showsBottomBar(state))
    }

    @Test
    fun startFromShortcutOpensRecorderOnTopOfTimeline() {
        val state = UiRules.start(EntryKind.SHORTCUT, "r9")
        assertEquals(AppTab.TIMELINE, state.tab)
        assertEquals(2, state.stack.size)
        assertEquals(Screen.Timeline, state.stack[0])
        assertEquals(Screen.Recorder("r9", EntryKind.SHORTCUT), state.stack[1])
        assertFalse(UiRules.showsBottomBar(state))
    }

    @Test
    fun selectingTabNeverKeepsThePreviousStack() {
        val deep = UiRules.push(
            UiRules.push(UiState(), Screen.Calendar),
            Screen.Trash,
        )
        assertEquals(3, deep.stack.size)
        val switched = UiRules.selectTab(deep, AppTab.STATS)
        assertEquals(AppTab.STATS, switched.tab)
        assertEquals(listOf<Screen>(Screen.Stats), switched.stack)
        assertEquals(1, switched.stack.size)
        // 再切回时间线：栈深仍为 1，不叠栈
        assertEquals(listOf<Screen>(Screen.Timeline), UiRules.selectTab(switched, AppTab.TIMELINE).stack)
    }

    @Test
    fun rootsMatchTheirTabs() {
        assertEquals(Screen.Timeline, UiRules.root(AppTab.TIMELINE))
        assertEquals(Screen.Stats, UiRules.root(AppTab.STATS))
        assertEquals(Screen.Profile, UiRules.root(AppTab.PROFILE))
    }

    @Test
    fun popIsSafeAtStackDepthOne() {
        val root = UiState()
        assertEquals(root, UiRules.pop(root))
        assertEquals(1, UiRules.pop(root).stack.size)
        val pushed = UiRules.push(root, Screen.Settings)
        assertEquals(listOf<Screen>(Screen.Timeline), UiRules.pop(pushed).stack)
    }

    @Test
    fun onBackHasThreeOutcomes() {
        assertEquals(BackAction.Exit, UiRules.onBack(UiState()))
        assertEquals(
            BackAction.SwitchToTimeline,
            UiRules.onBack(UiState(tab = AppTab.PROFILE, stack = listOf(Screen.Profile))),
        )
        assertEquals(
            BackAction.Pop,
            UiRules.onBack(UiRules.push(UiState(), Screen.Calendar)),
        )
    }

    @Test
    fun afterRecorderSavedReturnsToTimelineRoot() {
        val state = UiRules.afterRecorderSaved()
        assertEquals(AppTab.TIMELINE, state.tab)
        assertEquals(listOf<Screen>(Screen.Timeline), state.stack)
        assertTrue(UiRules.showsBottomBar(state))
    }

    @Test
    fun bottomBarIsHiddenOnSecondaryPagesAndRecorder() {
        assertTrue(UiRules.showsBottomBar(UiState(tab = AppTab.STATS, stack = listOf(Screen.Stats))))
        assertTrue(UiRules.showsBottomBar(UiState(tab = AppTab.PROFILE, stack = listOf(Screen.Profile))))
        assertFalse(UiRules.showsBottomBar(UiRules.push(UiState(), Screen.Calendar)))
        assertFalse(UiRules.showsBottomBar(UiRules.push(UiState(), Screen.Recorder())))
        assertFalse(UiRules.showsBottomBar(UiRules.push(UiState(), Screen.Settings)))
        assertFalse(UiRules.showsBottomBar(UiRules.push(UiState(), Screen.About)))
        assertFalse(UiRules.showsBottomBar(UiRules.push(UiState(), Screen.Policy)))
    }
}
