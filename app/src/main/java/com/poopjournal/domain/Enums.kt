package com.poopjournal.domain

/**
 * 领域枚举。取值与代码名一律对齐 design.md「字段表」与 `docs/PRD` 附录 10.2。
 * 本文件（及 `domain/` 下所有文件）只用纯 Kotlin 与 JDK API，不依赖 Android 框架类，
 * 因此可在纯 JVM 单测里断言。
 */

/** 形状：1 硬球粒 / 2 结块 / 3 裂纹 / 4 光滑 / 5 软团 / 6 糊状 / 7 水样。 */
enum class Shape(val code: Int, val label: String) {
    HARD_LUMPS(1, "硬球粒"),
    LUMPY(2, "结块"),
    CRACKED(3, "裂纹"),
    SMOOTH(4, "光滑"),
    SOFT_BLOB(5, "软团"),
    MUSHY(6, "糊状"),
    WATERY(7, "水样"),
    ;

    companion object {
        fun fromCode(code: Int): Shape? = entries.firstOrNull { it.code == code }
    }
}

/** 颜色：8 选 1，选项均带文字，不使用「正常 / 异常」判定标签。 */
enum class ColorTone(val code: String, val label: String) {
    BROWN("BROWN", "棕色"),
    DARK_BROWN("DARK_BROWN", "深棕"),
    YELLOW("YELLOW", "黄色·黄褐"),
    GREEN("GREEN", "绿色"),
    BLACK_TARRY("BLACK_TARRY", "黑色·柏油样"),
    RED("RED", "红·暗红"),
    PALE("PALE", "灰白·陶土色"),
    OTHER("OTHER", "其他"),
    ;

    /** 保存后需要展示固定中性提示条（琥珀、可折叠）的颜色。 */
    val needsNeutralNotice: Boolean
        get() = this == BLACK_TARRY || this == RED || this == PALE

    companion object {
        fun fromCode(code: String): ColorTone? = entries.firstOrNull { it.code == code }
    }
}

/** 异常特征：多选；`NONE` 与其余元素互斥。 */
enum class Marker(val code: String, val label: String) {
    MUCUS("MUCUS", "粘液"),
    BLOOD("BLOOD", "血丝或血块"),
    UNDIGESTED("UNDIGESTED", "未消化食物"),
    OILY("OILY", "油脂样漂浮"),
    NONE("NONE", "无"),
    ;

    companion object {
        fun fromCode(code: String): Marker? = entries.firstOrNull { it.code == code }
    }
}

/** 顺畅度：1 轻松 / 2 顺畅 / 3 费力 / 4 很费力。 */
enum class Ease(val code: Int, val label: String) {
    EASY(1, "轻松"),
    SMOOTH(2, "顺畅"),
    EFFORTFUL(3, "费力"),
    VERY_EFFORTFUL(4, "很费力"),
    ;

    companion object {
        fun fromCode(code: Int): Ease? = entries.firstOrNull { it.code == code }
    }
}

/** 时长（选填）。 */
enum class DurationBucket(val code: String, val label: String) {
    LT3("LT3", "不到 3 分钟"),
    THREE_TO_TEN("3TO10", "3~10 分钟"),
    GT10("GT10", "10 分钟以上"),
    ;

    /** 选到「10 分钟以上」时展示久蹲轻提示，但不拦截保存。 */
    val showsLongSitHint: Boolean get() = this == GT10

    companion object {
        fun fromCode(code: String): DurationBucket? = entries.firstOrNull { it.code == code }
    }
}

/** 便后感受（选填，5 档混合）。 */
enum class Feeling(val code: String, val label: String) {
    RELIEVED("RELIEVED", "畅快轻松"),
    SATISFIED("SATISFIED", "满足正常"),
    NEUTRAL("NEUTRAL", "没什么特别"),
    INCOMPLETE("INCOMPLETE", "没拉干净"),
    UNWELL("UNWELL", "腹部仍不适或疲惫"),
    ;

    companion object {
        fun fromCode(code: String): Feeling? = entries.firstOrNull { it.code == code }
    }
}

/** 姿势（选填，默认继承）。 */
enum class Posture(val code: String, val label: String) {
    SQUAT("SQUAT", "蹲便"),
    SIT("SIT", "坐便"),
    ;

    companion object {
        fun fromCode(code: String): Posture? = entries.firstOrNull { it.code == code }
    }
}

/** 脚凳：0 不用 / 1 用；仅 `posture=SIT` 有效。 */
enum class Stool(val code: Int, val label: String) {
    NOT_USED(0, "不用"),
    USED(1, "用"),
    ;

    companion object {
        fun fromCode(code: Int): Stool? = entries.firstOrNull { it.code == code }
    }
}

/** 场景（选填，默认继承）。 */
enum class Scene(val code: String, val label: String) {
    HOME("HOME", "家里"),
    COMPANY("COMPANY", "公司"),
    PUBLIC("PUBLIC", "公共厕所"),
    FRIEND("FRIEND", "朋友家"),
    OUTDOOR("OUTDOOR", "野外"),
    OTHER("OTHER", "其他"),
    ;

    companion object {
        fun fromCode(code: String): Scene? = entries.firstOrNull { it.code == code }
    }
}

/** 落库记录状态：仅 `SAVED` 与 `TRASHED`（`PURGED` 表示行已彻底删除，见 `Lifecycle.RecordState`）。 */
enum class RecordStatus {
    SAVED,
    TRASHED,
}

/** 同意状态机 4 态。 */
enum class ConsentState {
    UNKNOWN,
    PENDING,
    AGREED,
    REVOKING,
}

/** 减弱动态覆盖（`settings.motion_override`）。 */
enum class MotionOverride {
    AUTO,
    REDUCED,
}

/** 加密路径探测结果（`settings.cipher_mode`）。 */
enum class CipherMode {
    SQLCIPHER,
    FALLBACK,
}
