package com.poopjournal.ui.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopjournal.domain.ColorTone

/**
 * Compose 侧的设计 token（design.md D2 / D3）。
 *
 * 色值唯一来源是 [Palette]（纯 Kotlin hex 常量）；本文件只做 `Color` / `Dp` / `TextStyle` 映射。
 * 页面与组件不得再写 `Color(0x…)` 字面量与 `fontSize = 数字`。
 */
data class PoopColors(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkInverse: Color,
    val primary: Color,
    val primaryPressed: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val primaryText: Color,
    val outlineCard: Color,
    val outlineStrong: Color,
    val amberNotice: Color,
    val amberContainer: Color,
    val danger: Color,
    val bubbleRestFill: Color,
    val bubbleSelectedFill: Color,
    val onBubbleSelected: Color,
    val decorRing: Color,
    val decorDot: Color,
    val scrim: Color,
    val shadow: Color,
    val heat0: Color,
    val heat1: Color,
    val heat2: Color,
    val heat3: Color,
    val heat4: Color,
    val onHeat: Color,
    val series1: Color,
    val series2: Color,
    val series3: Color,
    val series4: Color,
    val series5: Color,
    val tintInkDark: Color,
    val tintInkLight: Color,
) {
    /** 矩阵格填充：按样本数档位取色（0 → heat0 … ≥6 → heat4）。 */
    fun heat(level: Int): Color = when (level) {
        0 -> heat0
        1 -> heat1
        2 -> heat2
        3 -> heat3
        else -> heat4
    }

    companion object {
        /** 浅色实例。 */
        val Light: PoopColors = from(Palette.light)

        /** 深色实例。 */
        val Dark: PoopColors = from(Palette.dark)

        private fun from(palette: Map<String, Long>): PoopColors = PoopColors(
            bg = Color(palette.getValue("bg")),
            surface = Color(palette.getValue("surface")),
            surfaceAlt = Color(palette.getValue("surfaceAlt")),
            ink = Color(palette.getValue("ink")),
            inkMuted = Color(palette.getValue("inkMuted")),
            inkInverse = Color(palette.getValue("inkInverse")),
            primary = Color(palette.getValue("primary")),
            primaryPressed = Color(palette.getValue("primaryPressed")),
            onPrimary = Color(palette.getValue("onPrimary")),
            primaryContainer = Color(palette.getValue("primaryContainer")),
            onPrimaryContainer = Color(palette.getValue("onPrimaryContainer")),
            primaryText = Color(palette.getValue("primaryText")),
            outlineCard = Color(palette.getValue("outlineCard")),
            outlineStrong = Color(palette.getValue("outlineStrong")),
            amberNotice = Color(palette.getValue("amberNotice")),
            amberContainer = Color(palette.getValue("amberContainer")),
            danger = Color(palette.getValue("danger")),
            bubbleRestFill = Color(palette.getValue("bubbleRestFill")),
            bubbleSelectedFill = Color(palette.getValue("bubbleSelectedFill")),
            onBubbleSelected = Color(palette.getValue("onBubbleSelected")),
            decorRing = Color(palette.getValue("decorRing")),
            decorDot = Color(palette.getValue("decorDot")),
            scrim = Color(palette.getValue("scrim")),
            shadow = Color(palette.getValue("shadow")),
            heat0 = Color(palette.getValue("heat0")),
            heat1 = Color(palette.getValue("heat1")),
            heat2 = Color(palette.getValue("heat2")),
            heat3 = Color(palette.getValue("heat3")),
            heat4 = Color(palette.getValue("heat4")),
            onHeat = Color(palette.getValue("onHeat")),
            series1 = Color(palette.getValue("series1")),
            series2 = Color(palette.getValue("series2")),
            series3 = Color(palette.getValue("series3")),
            series4 = Color(palette.getValue("series4")),
            series5 = Color(palette.getValue("series5")),
            tintInkDark = Color(palette.getValue("tintInkDark")),
            tintInkLight = Color(palette.getValue("tintInkLight")),
        )
    }
}

/** 当前主题的色板。 */
val LocalPoopColors = staticCompositionLocalOf { PoopColors.Light }

/** `PoopColors.current`：组件内读当前色板。 */
val PoopColors.Companion.current: PoopColors
    @Composable @ReadOnlyComposable get() = LocalPoopColors.current

/** 字阶（9 档，design.md D3）。 */
enum class PoopType(val sizeSp: Float, val lineHeightSp: Float, val weight: Int) {
    /** 概览卡 hero 数字、环形图中心数字。 */
    display(32f, 38f, 800),

    /** 同意页应用名、空态主文案。 */
    titleL(22f, 28f, 700),

    /** 卡片标题、统计分区标题。 */
    titleM(18f, 24f, 700),

    /** 顶栏标题（附录 B.3 固定 15sp / 500）、记录器标题。 */
    titleS(15f, 20f, 500),

    /** 主按钮文字、正文。 */
    bodyL(15f, 22f, 400),

    /** 列表行标题、弹层正文。 */
    bodyM(14f, 20f, 400),

    /** 说明文字、副标题。 */
    bodyS(13f, 18f, 400),

    /** 气泡与胶囊文字（附录 B.3 固定 12sp）、数值标签。 */
    label(12f, 16f, 400),

    /** 极小标注：徽标、图例、样本数。 */
    labelS(11f, 14f, 500),
    ;

    /** 基础 `TextStyle`（颜色由调用方按 token 指定）。 */
    val style: TextStyle
        get() = TextStyle(
            fontSize = sizeSp.sp,
            lineHeight = lineHeightSp.sp,
            fontWeight = FontWeight(weight),
        )

    /** 选中态加粗（`label` 的选中态为 Medium 500）。 */
    val mediumStyle: TextStyle
        get() = style.copy(fontWeight = FontWeight.Medium)
}

/** 圆角（6 档）。 */
object PoopRadius {
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp
    val xl: Dp = 32.dp

    /** 气泡 / 胶囊 / 按钮 / Tab 指示：`RoundedCornerShape(percent = 50)`。 */
    val full: Dp = 999.dp

    /** 6 档圆角（含 `full`），供 `DesignTokenTest` 断言档数。 */
    val all: List<Dp> = listOf(xs, sm, md, lg, xl, full)

    val xsShape = RoundedCornerShape(xs)
    val smShape = RoundedCornerShape(sm)
    val mdShape = RoundedCornerShape(md)
    val lgShape = RoundedCornerShape(lg)
    val xlShape = RoundedCornerShape(xl)
    val fullShape = RoundedCornerShape(percent = 50)
}

/** 间距（8 档，不含 0）。 */
object PoopSpace {
    val xs1: Dp = 4.dp
    val xs2: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 20.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    /** 热区下限 48dp。 */
    val tap: Dp = 48.dp

    /** 8 档间距，供 `DesignTokenTest` 断言档数。 */
    val all: List<Dp> = listOf(xs1, xs2, sm, md, lg, xl, xxl, tap)
}

/** 描边（5 档）。 */
object PoopStroke {
    /** 列表行分隔线、顶栏底线。 */
    val hairline: Dp = 1.dp

    /** 卡片 / 容器外描边（`outlineCard`）。 */
    val card: Dp = 2.dp

    /** 语义边界：未选气泡、输入框、开关轨道、条形外框（`outlineStrong`）。 */
    val outline: Dp = 1.5.dp

    /** 选中气泡 / 选中胶囊 / 高亮卡片描边（`primary`）。 */
    val emphasis: Dp = 2.dp

    /** 记录器主体贴纸轮廓、150dp 以上大图形块描边。 */
    val character: Dp = 3.dp

    /** 5 档描边，供 `DesignTokenTest` 断言档数。 */
    val all: List<Dp> = listOf(hairline, card, outline, emphasis, character)
}

/** 浮层（4 档）。 */
object PoopElevation {
    val e0: Dp = 0.dp
    val e1: Dp = 2.dp
    val e2: Dp = 6.dp
    val e3: Dp = 12.dp

    /** 4 档浮层，供 `DesignTokenTest` 断言档数。 */
    val all: List<Dp> = listOf(e0, e1, e2, e3)
}

/** UI 级动效时长（7 档，毫秒；附录 B.6 项仍取 `Motion.params(tier)`，不在此处）。 */
object PoopMotion {
    /** 按钮 / 胶囊按下 scale 0.96。 */
    const val press: Int = 90

    /** 底栏选中指示与图标切换。 */
    const val tab: Int = 200

    /** 页面切换淡入 + 上移 8dp。 */
    const val route: Int = 220

    /** 底部面板进出。 */
    const val sheet: Int = 240

    /** 保存后新卡片高亮。 */
    const val highlight: Int = 1200

    /** 撤销浮层停留。 */
    const val undo: Int = 5000

    /** 记录器占位「?」上下浮动周期。 */
    const val placeholderFloat: Int = 3000

    /** 7 档时长（毫秒），供 `DesignTokenTest` 断言档数。 */
    val all: List<Int> = listOf(press, tab, route, sheet, highlight, undo, placeholderFloat)
}

/**
 * 8 个形状色调的 tint（design.md D2）。
 *
 * 由 `ui/PoopCanvas.kt` 迁入此处，新签名为 [of]`(tone, dark)`；
 * 单参重载与 8 个色名只作批 2 之前的兼容别名，全部 `@Deprecated`。
 */
object ShapePalette {

    /** 主体 tint；未选（`tone == null`）取灰白低透明度。 */
    fun of(tone: ColorTone?, dark: Boolean): Color = when (tone) {
        null -> Color(Palette.tintOf(ColorTone.PALE, dark)).copy(alpha = 0.35f)
        ColorTone.BROWN -> Color(Palette.tintOf(ColorTone.BROWN, dark))
        ColorTone.DARK_BROWN -> Color(Palette.tintOf(ColorTone.DARK_BROWN, dark))
        ColorTone.YELLOW -> Color(Palette.tintOf(ColorTone.YELLOW, dark))
        ColorTone.GREEN -> Color(Palette.tintOf(ColorTone.GREEN, dark))
        ColorTone.BLACK_TARRY -> Color(Palette.tintOf(ColorTone.BLACK_TARRY, dark))
        ColorTone.RED -> Color(Palette.tintOf(ColorTone.RED, dark))
        ColorTone.PALE -> Color(Palette.tintOf(ColorTone.PALE, dark))
        ColorTone.OTHER -> Color(Palette.tintOf(ColorTone.OTHER, dark))
    }

    /** 面部墨色（两个候选中对比更高者）。 */
    fun inkFor(tone: ColorTone, dark: Boolean): Color = Color(Palette.inkFor(tone, dark))

    /** 兼容别名（批 2 起改用 `of(tone, dark)`）。 */
    @Deprecated("迁到 ShapePalette.of(tone, dark)", ReplaceWith("ShapePalette.of(tone, false)"))
    fun of(tone: ColorTone?): Color = of(tone, false)

    @Deprecated("迁到 ShapePalette.of(ColorTone.BROWN, dark)")
    val BROWN: Color get() = Color(Palette.tintOf(ColorTone.BROWN, false))

    @Deprecated("迁到 ShapePalette.of(ColorTone.DARK_BROWN, dark)")
    val DARK_BROWN: Color get() = Color(Palette.tintOf(ColorTone.DARK_BROWN, false))

    @Deprecated("迁到 ShapePalette.of(ColorTone.YELLOW, dark)")
    val YELLOW: Color get() = Color(Palette.tintOf(ColorTone.YELLOW, false))

    @Deprecated("迁到 ShapePalette.of(ColorTone.GREEN, dark)")
    val GREEN: Color get() = Color(Palette.tintOf(ColorTone.GREEN, false))

    @Deprecated("迁到 ShapePalette.of(ColorTone.BLACK_TARRY, dark)")
    val BLACK_TARRY: Color get() = Color(Palette.tintOf(ColorTone.BLACK_TARRY, false))

    @Deprecated("迁到 ShapePalette.of(ColorTone.RED, dark)")
    val RED: Color get() = Color(Palette.tintOf(ColorTone.RED, false))

    @Deprecated("迁到 ShapePalette.of(ColorTone.PALE, dark)")
    val PALE: Color get() = Color(Palette.tintOf(ColorTone.PALE, false))

    @Deprecated("迁到 ShapePalette.of(ColorTone.OTHER, dark)")
    val OTHER: Color get() = Color(Palette.tintOf(ColorTone.OTHER, false))
}

/**
 * 记录器主体画法的过渡色（批 2 会按 design.md D6 改成 token 派生值）。
 *
 * 取值与批 1 之前完全一致，保证本批不改变任何已渲染像素。
 */
object ArtColors {
    /** 主体面部 / 轮廓的过渡墨色。 */
    val subjectInk: Color = Color(0xFF2A2A2A)

    /** 异常特征点缀（粘液 / 血丝 / 未消化 / 油脂）。 */
    val markerMucus: Color = Color(0x66FFFFFF)
    val markerBlood: Color = Color(0x99B4534B)
    val markerUndigested: Color = Color(0xAA5A4A32)
    val markerOily: Color = Color(0x77FFFFFF)

    /** 顺畅度汗滴道具（不透明基色，透明度由画法控制：#96C4E8 @0.85）。 */
    val sweat: Color = Color(0xFF96C4E8)
    val sweatSmall: Color = Color(0x8896C4E8)
    val sweatLarge: Color = Color(0xAA7FB6E6)

    /** 主体腮红（柔和珊瑚粉，半透明叠加在面部两侧）。 */
    val blush: Color = Color(0xFFF58A80)

    /** IP 换装道具色：嫩芽绿 / 降温冰冰蓝 / 哑铃钢灰。 */
    val leaf: Color = Color(0xFF7CA65A)
    val ice: Color = Color(0xFFBFE3F5)
    val steel: Color = Color(0xFF6E675F)
}

/** 由色板派生 Material 配色（弹层、开关、输入框仍读 `MaterialTheme`）。 */
private fun PoopColors.toLightScheme() = lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = primaryText,
    onSecondary = bg,
    background = bg,
    onBackground = ink,
    surface = surface,
    onSurface = ink,
    surfaceVariant = surfaceAlt,
    onSurfaceVariant = inkMuted,
    error = danger,
    onError = surface,
    outline = outlineStrong,
    outlineVariant = outlineCard,
    scrim = scrim,
)

private fun PoopColors.toDarkScheme() = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = primaryText,
    onSecondary = bg,
    background = bg,
    onBackground = ink,
    surface = surface,
    onSurface = ink,
    surfaceVariant = surfaceAlt,
    onSurfaceVariant = inkMuted,
    error = danger,
    onError = surface,
    outline = outlineStrong,
    outlineVariant = outlineCard,
    scrim = scrim,
)

/** 设计系统主题：跟随系统深浅色（不提供手动开关），色板经 `LocalPoopColors` 下发。 */
@Composable
fun PoopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) PoopColors.Dark else PoopColors.Light
    CompositionLocalProvider(LocalPoopColors provides colors) {
        MaterialTheme(
            colorScheme = if (darkTheme) colors.toDarkScheme() else colors.toLightScheme(),
            content = content,
        )
    }
}
