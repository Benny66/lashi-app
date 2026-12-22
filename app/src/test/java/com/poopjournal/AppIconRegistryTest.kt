package com.poopjournal

import com.poopjournal.ui.design.AppIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** design.md D5 / D11：24 个自绘图标的注册表完整性与穷尽性。 */
class AppIconRegistryTest {

    private val designOrder = listOf(
        "TIMELINE", "CHART", "USER", "RECORD", "CALENDAR", "TRASH", "SETTINGS", "SHARE",
        "BACK", "CLOSE", "CHECK", "PLUS", "CHEVRON", "CLOCK", "NOTE", "MOOD",
        "INFO", "SHIELD", "EXPORT", "DOC", "DEVICE", "OFFLINE", "STAR", "DOT3",
    )

    @Test
    fun registryHas24Icons() {
        assertEquals(24, AppIcon.entries.size)
        assertEquals(designOrder, AppIcon.entries.map { it.name })
    }

    @Test
    fun iconNamesAreUnique() {
        assertEquals(24, AppIcon.entries.map { it.name }.toSet().size)
    }

    @Test
    fun everyIconHasAPurpose() {
        AppIcon.entries.forEach { icon ->
            assertTrue("${icon.name} 缺少 purpose", icon.purpose.isNotBlank())
        }
    }

    /** 穷尽 `when`（不写 `else`）：新增枚举成员会让本测试编译失败。 */
    @Test
    fun everyIconHasADrawingBranch() {
        AppIcon.entries.forEach { icon ->
            val branch: String = when (icon) {
                AppIcon.TIMELINE -> "三条横线 + 三个圆点"
                AppIcon.CHART -> "三根圆角柱 + 底线"
                AppIcon.USER -> "圆头 + 半圆肩"
                AppIcon.RECORD -> "便便轮廓 + 加号"
                AppIcon.CALENDAR -> "圆角方框 + 两个挂环 + 分隔线"
                AppIcon.TRASH -> "梯形桶身 + 上盖 + 两条竖纹"
                AppIcon.SETTINGS -> "八齿齿轮 + 中心圆"
                AppIcon.SHARE -> "三个圆点 + 两条连线"
                AppIcon.BACK -> "左箭头"
                AppIcon.CLOSE -> "两条对角线"
                AppIcon.CHECK -> "两段折线"
                AppIcon.PLUS -> "横竖各一"
                AppIcon.CHEVRON -> "折线箭头"
                AppIcon.CLOCK -> "圆 + 时针 + 分针"
                AppIcon.NOTE -> "圆角纸张 + 两条横线"
                AppIcon.MOOD -> "圆脸 + 两点眼 + 上弯嘴"
                AppIcon.INFO -> "圆 + 竖线 + 点"
                AppIcon.SHIELD -> "盾形 + 内部勾"
                AppIcon.EXPORT -> "向上箭头 + 底部托盘"
                AppIcon.DOC -> "圆角纸张 + 折角 + 三横线"
                AppIcon.DEVICE -> "圆角手机 + 底部短线"
                AppIcon.OFFLINE -> "云朵 + 斜线贯穿"
                AppIcon.STAR -> "五角星折线"
                AppIcon.DOT3 -> "三个圆点横排"
            }
            assertTrue(branch.isNotBlank())
        }
    }
}
