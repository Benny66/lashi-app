package com.poopjournal.ui.design

/**
 * WCAG 相对对比度与自检表（design.md D2）。
 *
 * 纯 Kotlin：**不得** import `android.*` 或 `androidx.*`；`DesignTokenTest` 会逐对断言 [PAIRS]。
 * 自检表共 37 对（浅色 19 对 + 深色 18 对），任一项不达标即单测失败。
 */
object Contrast {

    /** WCAG 2.x 相对亮度（输入 0xAARRGGBB，忽略 alpha）。 */
    fun relativeLuminance(argb: Long): Double {
        val r = channel(((argb shr 16) and 0xFF).toInt())
        val g = channel(((argb shr 8) and 0xFF).toInt())
        val b = channel((argb and 0xFF).toInt())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** 两色的 WCAG 相对对比度（1.0 ~ 21.0）。 */
    fun ratio(fg: Long, bg: Long): Double {
        val a = relativeLuminance(fg)
        val b = relativeLuminance(bg)
        val hi = maxOf(a, b)
        val lo = minOf(a, b)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun channel(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }

    /** 自检项：名称（`主题.前景/背景`）、前景、背景、阈值。 */
    data class ContrastPair(
        val name: String,
        val fg: Long,
        val bg: Long,
        val min: Double,
    )

    /** 正文与主操作类阈值。 */
    const val TEXT_MIN: Double = 4.5

    /** 语义边界描边与图形类阈值。 */
    const val GRAPHIC_MIN: Double = 3.0

    /** 37 对自检表（fg / bg 一律取自 [Palette] 的 token，不写死色值）。 */
    val PAIRS: List<ContrastPair> = buildList {
        fun lightPair(fg: String, bg: String, min: Double) {
            add(
                ContrastPair(
                    name = "light.$fg/$bg",
                    fg = Palette.light.getValue(fg),
                    bg = Palette.light.getValue(bg),
                    min = min,
                ),
            )
        }
        fun darkPair(fg: String, bg: String, min: Double) {
            add(
                ContrastPair(
                    name = "dark.$fg/$bg",
                    fg = Palette.dark.getValue(fg),
                    bg = Palette.dark.getValue(bg),
                    min = min,
                ),
            )
        }

        // ---- 浅色 19 对 ----
        lightPair("ink", "bg", TEXT_MIN)
        lightPair("ink", "surface", TEXT_MIN)
        lightPair("ink", "surfaceAlt", TEXT_MIN)
        lightPair("inkMuted", "bg", TEXT_MIN)
        lightPair("inkMuted", "surface", TEXT_MIN)
        lightPair("inkMuted", "surfaceAlt", TEXT_MIN)
        lightPair("onPrimary", "primary", TEXT_MIN)
        lightPair("onPrimary", "primaryPressed", TEXT_MIN)
        lightPair("primaryText", "bg", TEXT_MIN)
        lightPair("primaryText", "surface", TEXT_MIN)
        lightPair("onPrimaryContainer", "primaryContainer", TEXT_MIN)
        lightPair("ink", "primaryContainer", TEXT_MIN)
        lightPair("amberNotice", "amberContainer", TEXT_MIN)
        lightPair("ink", "bubbleRestFill", TEXT_MIN)
        lightPair("onBubbleSelected", "bubbleSelectedFill", TEXT_MIN)
        lightPair("danger", "surface", TEXT_MIN)
        lightPair("onHeat", "heat4", TEXT_MIN)
        lightPair("outlineStrong", "surface", GRAPHIC_MIN)
        lightPair("outlineStrong", "bg", GRAPHIC_MIN)

        // ---- 深色 18 对 ----
        darkPair("ink", "bg", TEXT_MIN)
        darkPair("ink", "surface", TEXT_MIN)
        darkPair("ink", "surfaceAlt", TEXT_MIN)
        darkPair("inkMuted", "bg", TEXT_MIN)
        darkPair("inkMuted", "surface", TEXT_MIN)
        darkPair("inkMuted", "surfaceAlt", TEXT_MIN)
        darkPair("onPrimary", "primary", TEXT_MIN)
        darkPair("onPrimary", "primaryPressed", TEXT_MIN)
        darkPair("primaryText", "surface", TEXT_MIN)
        darkPair("primaryText", "bg", TEXT_MIN)
        darkPair("onPrimaryContainer", "primaryContainer", TEXT_MIN)
        darkPair("amberNotice", "amberContainer", TEXT_MIN)
        darkPair("ink", "bubbleRestFill", TEXT_MIN)
        darkPair("onBubbleSelected", "bubbleSelectedFill", TEXT_MIN)
        darkPair("danger", "surface", TEXT_MIN)
        darkPair("onHeat", "heat4", TEXT_MIN)
        darkPair("outlineStrong", "surface", GRAPHIC_MIN)
        darkPair("outlineStrong", "bg", GRAPHIC_MIN)
    }

    /** 未达阈值的自检项（应为空）。 */
    fun failures(): List<ContrastPair> = PAIRS.filter { ratio(it.fg, it.bg) < it.min }

    /** 某对的实测对比度。 */
    fun measured(pair: ContrastPair): Double = ratio(pair.fg, pair.bg)
}
