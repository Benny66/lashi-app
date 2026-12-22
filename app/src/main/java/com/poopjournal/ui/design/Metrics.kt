package com.poopjournal.ui.design

/**
 * 布局下限与固定尺寸（design.md D3 / D4 / D6 / D10）。
 *
 * 纯 Kotlin：**不得** import `android.*` 或 `androidx.*`，可被 JVM 单测断言。
 * 附录 B.3 的固定尺寸仍以 `ui/BubbleTrack.kt` 的 `TrackGeometry` 为准，本文件只补「不得小于」的下限。
 */
object CalendarGridMetrics {

    /** 日历日期格高度下限：48dp（原 40dp，见 D10）。 */
    const val CELL_HEIGHT_DP: Float = 48f

    /** 一周 7 列。 */
    const val COLUMNS: Int = 7
}

/** 组件与热区下限（D4 / D10）。 */
object ComponentMetrics {

    /** 所有可点元素热区下限。 */
    const val MIN_TOUCH_DP: Float = 48f

    /** 顶栏高（不含状态栏 inset）。 */
    const val TOP_BAR_HEIGHT_DP: Float = 56f

    /** 底栏高（不含导航栏 inset）。 */
    const val TAB_BAR_HEIGHT_DP: Float = 64f

    /** 主 / 次按钮高。 */
    const val BUTTON_HEIGHT_DP: Float = 52f

    /** 图标按钮边长。 */
    const val ICON_BUTTON_DP: Float = 48f

    /** 列表行最小高。 */
    const val LIST_ROW_MIN_HEIGHT_DP: Float = 56f

    /** 撤销条高与离底栏间距。 */
    const val UNDO_BAR_HEIGHT_DP: Float = 56f
    const val UNDO_BAR_BOTTOM_GAP_DP: Float = 16f

    /** 弹层最大宽与左右外边距。 */
    const val DIALOG_MAX_WIDTH_DP: Float = 320f
    const val DIALOG_HORIZONTAL_MARGIN_DP: Float = 24f

    /** 底部面板最大高度（占屏高比例，附录 B.5「不超过半屏」）。 */
    const val SHEET_MAX_HEIGHT_FRACTION: Float = 0.5f

    /** 记录器：舞台高 / 主体直径 / 快捷条 / 保存键 / 组指示（附录 B.3）。 */
    const val STAGE_HEIGHT_DP: Float = 280f
    const val SUBJECT_DIAMETER_DP: Float = 132f
    const val QUICK_BAR_HEIGHT_DP: Float = 32f
    const val SAVE_BUTTON_HEIGHT_DP: Float = 52f
    const val GROUP_INDICATOR_HEIGHT_DP: Float = 28f
    const val GROUP_INDICATOR_GAP_DP: Float = 8f

    /** 统计图形：条形行高 / 环形直径与环宽 / 矩阵格高下限。 */
    const val STAT_BAR_ROW_HEIGHT_DP: Float = 32f
    const val STAT_BAR_TRACK_HEIGHT_DP: Float = 12f
    const val STAT_BAR_LABEL_WIDTH_DP: Float = 92f
    const val DONUT_DIAMETER_DP: Float = 132f
    const val DONUT_RING_WIDTH_DP: Float = 18f
    const val HEAT_CELL_MIN_HEIGHT_DP: Float = 44f

    /** 插画尺寸（空态 / 错误态 / 同意页品牌）。 */
    const val ART_EMPTY_DP: Float = 160f
    const val ART_ERROR_DP: Float = 160f
    const val ART_CONSENT_DP: Float = 200f
    const val ART_COMPACT_DP: Float = 96f
}

/**
 * 矩阵格填充档位：**只按样本数**分档（design.md D1 / D4 第 16 项）。
 *
 * 不按 `Ease`（顺畅度）做冷热——那等于把顺畅度做成「好 / 不好」的色谱，违反合规红线。
 */
object HeatLevels {

    /** 0 → heat0、1 → heat1、2 → heat2、3–5 → heat3、≥6 → heat4。 */
    fun of(count: Int): Int = when {
        count <= 0 -> 0
        count == 1 -> 1
        count == 2 -> 2
        count <= 5 -> 3
        else -> 4
    }

    /** 档位数（heat0..heat4）。 */
    const val LEVELS: Int = 5
}
