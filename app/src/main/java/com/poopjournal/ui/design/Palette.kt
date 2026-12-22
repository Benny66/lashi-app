package com.poopjournal.ui.design

import com.poopjournal.domain.ColorTone

/**
 * 色板 token（design.md D2）。
 *
 * 纯 Kotlin：**不得** import `android.*` 或 `androidx.*`，可直接在 JVM 单测里断言。
 * 取值为 `0xAARRGGBB`；`light` 与 `dark` 的键集合必须完全相等（`DesignTokenTest` 断言）。
 * Compose 侧的映射见 `ui/design/Tokens.kt` 的 `PoopColors`。
 */
object Palette {

    /** 主体面部墨色的两个候选（8 个 tint 各取对比更高者，见 [inkFor]）。 */
    const val INK_DARK: Long = 0xFF221812
    const val INK_LIGHT: Long = 0xFFFFF1E3

    /** 浅色色板。 */
    val light: Map<String, Long> = linkedMapOf(
        "bg" to 0xFFFFF8EE,
        "surface" to 0xFFFFFFFF,
        "surfaceAlt" to 0xFFFFF1DE,
        "ink" to 0xFF221812,
        "inkMuted" to 0xFF6B5B4E,
        "inkInverse" to 0xFFFFFFFF,
        "primary" to 0xFFF2681F,
        "primaryPressed" to 0xFFFF8B3D,
        "onPrimary" to 0xFF2A1500,
        "primaryContainer" to 0xFFFFE2CC,
        "onPrimaryContainer" to 0xFF5A2600,
        "primaryText" to 0xFFC24A12,
        "outlineCard" to 0xFFC9B49B,
        "outlineStrong" to 0xFF8A7562,
        "amberNotice" to 0xFF8A6414,
        "amberContainer" to 0xFFFFF1CE,
        "danger" to 0xFFB3261E,
        "bubbleRestFill" to 0xFFFFFFFF,
        "bubbleSelectedFill" to 0xFFF2681F,
        "onBubbleSelected" to 0xFF2A1500,
        "decorRing" to 0xFFFFD9BE,
        "decorDot" to 0xFFFFC94A,
        "scrim" to 0x73000000,
        "shadow" to 0x2E7A5A3A,
        "heat0" to 0xFFFFFFFF,
        "heat1" to 0xFFFFE2CC,
        "heat2" to 0xFFFFC49B,
        "heat3" to 0xFFFF9E64,
        "heat4" to 0xFFF2681F,
        "onHeat" to 0xFF2A1500,
        "series1" to 0xFFD6427E,
        "series2" to 0xFF0E8A7C,
        "series3" to 0xFF7C5CE0,
        "series4" to 0xFF1B7FBF,
        "series5" to 0xFFB8730A,
        "tintInkDark" to INK_DARK,
        "tintInkLight" to INK_LIGHT,
    )

    /** 深色色板（键集合与 [light] 完全相等）。 */
    val dark: Map<String, Long> = linkedMapOf(
        "bg" to 0xFF15100C,
        "surface" to 0xFF221A14,
        "surfaceAlt" to 0xFF2C2218,
        "ink" to 0xFFF6EDE2,
        "inkMuted" to 0xFFC4B4A4,
        "inkInverse" to 0xFF1A130D,
        "primary" to 0xFFFF8A4C,
        "primaryPressed" to 0xFFE97B3C,
        "onPrimary" to 0xFF2A1500,
        "primaryContainer" to 0xFF4A2A12,
        "onPrimaryContainer" to 0xFFFFD9BE,
        "primaryText" to 0xFFFFB27A,
        "outlineCard" to 0xFF4A3D30,
        "outlineStrong" to 0xFFB39C86,
        "amberNotice" to 0xFFF0C878,
        "amberContainer" to 0xFF3A2C0E,
        "danger" to 0xFFFF8A80,
        "bubbleRestFill" to 0xFF2C2218,
        "bubbleSelectedFill" to 0xFFFF8A4C,
        "onBubbleSelected" to 0xFF2A1500,
        "decorRing" to 0xFF3A2C0E,
        "decorDot" to 0xFFE8BC4A,
        "scrim" to 0x99000000,
        "shadow" to 0x73000000,
        "heat0" to 0xFF2C2218,
        "heat1" to 0xFF4A2A12,
        "heat2" to 0xFF64381A,
        "heat3" to 0xFF824A22,
        "heat4" to 0xFFA05426,
        "onHeat" to 0xFFFFEFE0,
        "series1" to 0xFFFF8FA3,
        "series2" to 0xFF5FD3C4,
        "series3" to 0xFFB9A2FF,
        "series4" to 0xFF7CC7F0,
        "series5" to 0xFFF2C460,
        "tintInkDark" to INK_DARK,
        "tintInkLight" to INK_LIGHT,
    )

    /** 8 个形状色调的浅色 tint。 */
    val tintLight: Map<ColorTone, Long> = linkedMapOf(
        ColorTone.BROWN to 0xFFA9683F,
        ColorTone.DARK_BROWN to 0xFF7A4B28,
        ColorTone.YELLOW to 0xFFD8A21E,
        ColorTone.GREEN to 0xFF6F9A3C,
        ColorTone.BLACK_TARRY to 0xFF3F3A36,
        ColorTone.RED to 0xFFC0504A,
        ColorTone.PALE to 0xFFCBBFAF,
        ColorTone.OTHER to 0xFF9A8C7D,
    )

    /** 8 个形状色调的深色 tint（黑色·柏油样在深色底上必须重选，否则不可辨）。 */
    val tintDark: Map<ColorTone, Long> = linkedMapOf(
        ColorTone.BROWN to 0xFFC98A5E,
        ColorTone.DARK_BROWN to 0xFFA46B41,
        ColorTone.YELLOW to 0xFFE8BC4A,
        ColorTone.GREEN to 0xFF93BE5C,
        ColorTone.BLACK_TARRY to 0xFF7D7770,
        ColorTone.RED to 0xFFE07A72,
        ColorTone.PALE to 0xFFD9CDBD,
        ColorTone.OTHER to 0xFFB2A291,
    )

    /** 取某套主题的 8 个 tint 表。 */
    fun tints(dark: Boolean): Map<ColorTone, Long> = if (dark) tintDark else tintLight

    /** 某色调在某套主题下的 tint。 */
    fun tintOf(tone: ColorTone, dark: Boolean): Long = tints(dark).getValue(tone)

    /**
     * 面部墨色：在两个候选墨色中取对 [tint] 对比度更高者。
     * 16 个组合（8 tint × 2 主题）的最大对比度均 ≥ 3:1（单测断言）。
     */
    fun inkFor(tint: Long): Long =
        if (Contrast.ratio(INK_DARK, tint) >= Contrast.ratio(INK_LIGHT, tint)) INK_DARK else INK_LIGHT

    /** 某色调在某套主题下的面部墨色。 */
    fun inkFor(tone: ColorTone, dark: Boolean): Long = inkFor(tintOf(tone, dark))

    /** 浅/深键集合是否一致（单测断言用）。 */
    fun keysMatch(): Boolean = light.keys == dark.keys
}
