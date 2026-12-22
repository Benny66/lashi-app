package com.poopjournal.ui.design

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Expression
import com.poopjournal.domain.Marker

/**
 * 噗噗贴图槽位（与 `tools/ip_art/anchors.json` 的 14 个键一一对应）。
 * 每个形状各有一套槽位锚点，见 [PupuAnchors]。
 */
enum class PupuSlot(val key: String) {
    FACE("face"),
    TOP("top"),
    NECK("neck"),
    BAND("band"),
    BROW("brow"),
    BACK("back"),
    HAND_L("handL"),
    HAND_R("handR"),
    HAND_L2("handL2"),
    BELLY("belly"),
    MARK_TL("markTL"),
    MARK_TR("markTR"),
    MARK_BL("markBL"),
    MARK_BR("markBR"),
}

/**
 * 槽位锚点：把一张 768×768 的贴图绕画布中心 (384, 384) 缩放 [scale]，再平移 ([dx], [dy])。
 * 单位均为 768 画布像素；App 端按 `side / 768f` 换算到实际绘制尺寸。
 */
data class FaceAnchor(val dx: Float, val dy: Float, val scale: Float)

/** 11 张语义小图标（`pupu_icon_*`）：按标题语义分别设计，用于 SectionHeader / 示例卡 / 日历月份行。 */
enum class PupuUiIcon(val key: String) {
    TODAY("pupu_icon_today"),
    OVERVIEW("pupu_icon_overview"),
    SHAPE("pupu_icon_shape"),
    SCENE("pupu_icon_scene"),
    FEELING("pupu_icon_feeling"),
    RECORDS("pupu_icon_records"),
    PRIVACY("pupu_icon_privacy"),
    PREFS("pupu_icon_prefs"),
    SHORTCUT("pupu_icon_shortcut"),
    ABOUT("pupu_icon_about"),
    EXAMPLE("pupu_icon_example"),
}

/** 10 张 UI 场景贴图（`pupu_ui_*`）的语义键，供按钮前导图/卡片角标/空态插画/品牌插画使用。 */
enum class PupuUiPose(val key: String) {
    WRITE("pupu_ui_write"),
    WATER("pupu_ui_water"),
    WALK("pupu_ui_walk"),
    CHEER("pupu_ui_cheer"),
    PAT("pupu_ui_pat"),
    SLEEP("pupu_ui_sleep"),
    HERO("pupu_ui_hero"),
    PEEK("pupu_ui_peek"),
    PENCIL("pupu_ui_pencil"),
    BADGE("pupu_ui_badge"),
}

/**
 * 噗噗 IP 贴图资源映射（纯 Kotlin，不依赖 Android，可在 JVM 单测断言）。
 *
 * 资源目录 `res/drawable-nodpi/` 下 `pupu_*.webp` 共 80 张（Android res 不支持嵌套子目录，故平铺）：
 * - 主体 56 = 7 形状 × 8 色调：`pupu_body_<shape>_<tone>`（`tint == null` 时用 `pale` 淡态）
 * - 表情 9：`pupu_face_<expr>`
 * - 服饰 5：`pupu_outfit_<easy|smooth|effortful|hot_headband|dumbbell>`
 * - 感受道具 6：`pupu_prop_<relieved_rainbow|satisfied_thumb|neutral_sprout|incomplete_tissue|unwell_patch|unwell_bag>`
 * - 异常标记 4：`pupu_marker_<mucus|blood|undigested|oily>`
 *
 * 资源名切换只改这里与 `ui/art/PupuSprites.kt` 的 `RES_DRAWABLES` 映射。
 */
object PupuArtMap {
    /** 贴图画布边长（px），锚点 dx/dy 以该画布为坐标。 */
    const val CANVAS: Float = 768f

    /** 贴图画布中心（缩放枢轴）。 */
    const val PIVOT: Float = 384f

    /** 7 个形状键（与资源名、anchors.json 一致）。 */
    val SHAPE_KEYS: List<String> = listOf("lumps", "lumpy", "cracked", "smooth", "soft_blob", "mushy", "watery")

    /** 8 个色调键（与 [ColorTone.code] 小写一致）。 */
    val TONE_KEYS: List<String> = listOf(
        "brown", "dark_brown", "yellow", "green", "black_tarry", "red", "pale", "other",
    )

    /** 9 张表情脸层。 */
    val FACE_KEYS: List<String> = listOf(
        "pupu_face_laugh",
        "pupu_face_grin",
        "pupu_face_smile",
        "pupu_face_soft_smile",
        "pupu_face_calm",
        "pupu_face_tense",
        "pupu_face_uneasy",
        "pupu_face_frown",
        "pupu_face_eyes_shut",
    )

    /** 5 张服饰层。 */
    val OUTFIT_KEYS: List<String> = listOf(
        "pupu_outfit_easy",
        "pupu_outfit_smooth",
        "pupu_outfit_effortful",
        "pupu_outfit_hot_headband",
        "pupu_outfit_dumbbell",
    )

    /** 6 张感受道具层。 */
    val PROP_KEYS: List<String> = listOf(
        "pupu_prop_relieved_rainbow",
        "pupu_prop_satisfied_thumb",
        "pupu_prop_neutral_sprout",
        "pupu_prop_incomplete_tissue",
        "pupu_prop_unwell_patch",
        "pupu_prop_unwell_bag",
    )

    /** 4 张异常标记贴纸。 */
    val MARKER_KEYS: List<String> = listOf(
        "pupu_marker_mucus",
        "pupu_marker_blood",
        "pupu_marker_undigested",
        "pupu_marker_oily",
    )

    /** 11 张语义小图标（pupu-ui-polish）：每张对应一类标题语义。 */
    val ICON_KEYS: List<String> = listOf(
        "pupu_icon_today",
        "pupu_icon_overview",
        "pupu_icon_shape",
        "pupu_icon_scene",
        "pupu_icon_feeling",
        "pupu_icon_records",
        "pupu_icon_privacy",
        "pupu_icon_prefs",
        "pupu_icon_shortcut",
        "pupu_icon_about",
        "pupu_icon_example",
    )

    /** 10 张 UI 场景贴图（pupu-ui-presence）：7 动作/主视觉 + 探头 + 小铅笔 + 圆徽。 */
    val UI_KEYS: List<String> = listOf(
        "pupu_ui_write",
        "pupu_ui_water",
        "pupu_ui_walk",
        "pupu_ui_cheer",
        "pupu_ui_pat",
        "pupu_ui_sleep",
        "pupu_ui_hero",
        "pupu_ui_peek",
        "pupu_ui_pencil",
        "pupu_ui_badge",
    )

    /** 全部 56 张主体键（7 形状 × 8 色调，按 SHAPE_KEYS × TONE_KEYS 顺序）。 */
    fun bodyKeys(): List<String> =
        SHAPE_KEYS.flatMap { shape -> TONE_KEYS.map { tone -> "pupu_body_${shape}_${tone}" } }

    /** 101 张资源键全集（80 张分层贴图 + 10 张 UI 场景贴图 + 11 张语义小图标，清单唯一来源，自检与单测比对）。 */
    fun allResourceKeys(): List<String> =
        bodyKeys() + FACE_KEYS + OUTFIT_KEYS + PROP_KEYS + MARKER_KEYS + UI_KEYS + ICON_KEYS

    /** UI 场景语义键 → 资源键（与 [UI_KEYS] 逐项一致）。 */
    fun uiKey(pose: PupuUiPose): String = pose.key

    /** 语义图标键 → 资源键（与 [ICON_KEYS] 逐项一致）。 */
    fun iconKey(icon: PupuUiIcon): String = icon.key

    /** 形状枚举字形 → 资源键里的形状段；占位返回 null。 */
    fun shapeKey(glyph: ShapeGlyph): String? = when (glyph) {
        ShapeGlyph.LUMPS -> "lumps"
        ShapeGlyph.LUMPY -> "lumpy"
        ShapeGlyph.CRACKED -> "cracked"
        ShapeGlyph.SMOOTH -> "smooth"
        ShapeGlyph.SOFT_BLOB -> "soft_blob"
        ShapeGlyph.MUSHY -> "mushy"
        ShapeGlyph.WATERY -> "watery"
        ShapeGlyph.PLACEHOLDER -> null
    }

    /** 色调 → 资源键里的色调段；`tone == null` 为淡态（`pale`，绘制时 alpha 0.45）。 */
    fun toneKey(tone: ColorTone?): String = when (tone) {
        null -> "pale"
        ColorTone.BROWN -> "brown"
        ColorTone.DARK_BROWN -> "dark_brown"
        ColorTone.YELLOW -> "yellow"
        ColorTone.GREEN -> "green"
        ColorTone.BLACK_TARRY -> "black_tarry"
        ColorTone.RED -> "red"
        ColorTone.PALE -> "pale"
        ColorTone.OTHER -> "other"
    }

    /** 主体贴图键；占位态返回 null（走虚线圆占位）。 */
    fun bodyKey(glyph: ShapeGlyph, tone: ColorTone?): String? {
        val shape = shapeKey(glyph) ?: return null
        return "pupu_body_${shape}_${toneKey(tone)}"
    }

    /** 表情 → 表情脸层键。 */
    fun faceKey(expression: Expression): String = when (expression) {
        Expression.LAUGH -> "pupu_face_laugh"
        Expression.GRIN -> "pupu_face_grin"
        Expression.SMILE -> "pupu_face_smile"
        Expression.SOFT_SMILE -> "pupu_face_soft_smile"
        Expression.CALM -> "pupu_face_calm"
        Expression.TENSE -> "pupu_face_tense"
        Expression.UNEASY -> "pupu_face_uneasy"
        Expression.FROWN -> "pupu_face_frown"
        Expression.EYES_SHUT -> "pupu_face_eyes_shut"
    }

    /** 顺畅度 → 服饰层键（按绘制顺序）；无顺畅度返回空。 */
    fun outfitKeysFor(ease: Ease?): List<String> = when (ease) {
        null -> emptyList()
        Ease.EASY -> listOf("pupu_outfit_easy")
        Ease.SMOOTH -> listOf("pupu_outfit_smooth")
        Ease.EFFORTFUL -> listOf("pupu_outfit_effortful")
        Ease.VERY_EFFORTFUL -> listOf("pupu_outfit_hot_headband", "pupu_outfit_dumbbell")
    }

    /** 表情 → 感受道具层键（按绘制顺序）；非感受表情（默认表情）返回空。 */
    fun propKeysFor(expression: Expression): List<String> = when (expression) {
        Expression.LAUGH -> listOf("pupu_prop_relieved_rainbow")
        Expression.SMILE -> listOf("pupu_prop_satisfied_thumb")
        Expression.CALM -> listOf("pupu_prop_neutral_sprout")
        Expression.UNEASY -> listOf("pupu_prop_incomplete_tissue")
        Expression.TENSE -> listOf("pupu_prop_unwell_patch", "pupu_prop_unwell_bag")
        Expression.GRIN, Expression.SOFT_SMILE, Expression.FROWN, Expression.EYES_SHUT -> emptyList()
    }

    /** 异常标记 → 贴纸键；`NONE` 返回 null。 */
    fun markerKey(marker: Marker): String? = when (marker) {
        Marker.MUCUS -> "pupu_marker_mucus"
        Marker.BLOOD -> "pupu_marker_blood"
        Marker.UNDIGESTED -> "pupu_marker_undigested"
        Marker.OILY -> "pupu_marker_oily"
        Marker.NONE -> null
    }

    /** 异常标记集合 → 贴纸键列表（固定顺序：黏液 → 血丝 → 未消化 → 油亮，`NONE` 忽略）。 */
    fun markerKeysFor(markers: Set<Marker>): List<String> = listOf(
        Marker.MUCUS, Marker.BLOOD, Marker.UNDIGESTED, Marker.OILY,
    ).mapNotNull { if (it in markers) markerKey(it) else null }

    /** 哑铃键（VERY_EFFORTFUL 的双手哑铃：左手原图、右手镜像，水样不画）。 */
    const val KEY_DUMBBELL: String = "pupu_outfit_dumbbell"

    /** 非主体 / 表情层的贴图键 → 槽位（未知键返回 null）。 */
    fun slotFor(key: String): PupuSlot? = when (key) {
        "pupu_outfit_easy" -> PupuSlot.TOP
        "pupu_outfit_smooth" -> PupuSlot.NECK
        "pupu_outfit_effortful", "pupu_outfit_hot_headband" -> PupuSlot.BAND
        KEY_DUMBBELL -> PupuSlot.HAND_L
        "pupu_prop_relieved_rainbow" -> PupuSlot.BACK
        "pupu_prop_satisfied_thumb" -> PupuSlot.HAND_R
        "pupu_prop_neutral_sprout" -> PupuSlot.TOP
        "pupu_prop_incomplete_tissue" -> PupuSlot.HAND_L2
        "pupu_prop_unwell_patch" -> PupuSlot.BROW
        "pupu_prop_unwell_bag" -> PupuSlot.BELLY
        "pupu_marker_mucus" -> PupuSlot.MARK_TL
        "pupu_marker_blood" -> PupuSlot.MARK_TR
        "pupu_marker_undigested" -> PupuSlot.MARK_BL
        "pupu_marker_oily" -> PupuSlot.MARK_BR
        else -> null
    }
}

/**
 * 7 形状 × 14 槽位锚点表（值来自 `tools/ip_art/anchors.json`，由资源管线导出）。
 * 换素材后重跑 `tools/ip_art/build_assets.py --anchors` 并同步本表。
 */
object PupuAnchors {
    /** 全部形状的锚点表。 */
    val ANCHORS: Map<String, Map<PupuSlot, FaceAnchor>> = mapOf(
        "lumps" to mapOf(
                PupuSlot.FACE to FaceAnchor(-1.0f, 14.2f, 0.978f), PupuSlot.TOP to FaceAnchor(0.0f, 35.1f, 0.987f),
                PupuSlot.NECK to FaceAnchor(0.0f, 9.5f, 0.984f), PupuSlot.BAND to FaceAnchor(0.0f, 22.5f, 0.983f),
                PupuSlot.BROW to FaceAnchor(0.0f, 24.4f, 0.983f), PupuSlot.BACK to FaceAnchor(0.0f, 23.3f, 0.983f),
                PupuSlot.HAND_L to FaceAnchor(-5.2f, 16.8f, 0.983f), PupuSlot.HAND_R to FaceAnchor(2.9f, 20.6f, 0.983f),
                PupuSlot.HAND_L2 to FaceAnchor(-4.6f, 13.1f, 0.983f), PupuSlot.BELLY to FaceAnchor(0.0f, 9.5f, 0.983f),
                PupuSlot.MARK_TL to FaceAnchor(11.2f, 32.4f, 0.983f), PupuSlot.MARK_TR to FaceAnchor(-31.8f, 17.5f, 0.983f),
                PupuSlot.MARK_BL to FaceAnchor(4.8f, 46.2f, 0.983f), PupuSlot.MARK_BR to FaceAnchor(-25.4f, 31.1f, 0.983f),
        ),
        "lumpy" to mapOf(
                PupuSlot.FACE to FaceAnchor(-0.8f, 132.4f, 0.817f), PupuSlot.TOP to FaceAnchor(0.0f, 246.0f, 0.894f),
                PupuSlot.NECK to FaceAnchor(0.0f, 85.4f, 0.865f), PupuSlot.BAND to FaceAnchor(0.0f, 187.7f, 0.856f),
                PupuSlot.BROW to FaceAnchor(0.0f, 203.9f, 0.856f), PupuSlot.BACK to FaceAnchor(0.0f, 184.4f, 0.856f),
                PupuSlot.HAND_L to FaceAnchor(-42.8f, 132.0f, 0.856f), PupuSlot.HAND_R to FaceAnchor(41.7f, 151.4f, 0.856f),
                PupuSlot.HAND_L2 to FaceAnchor(-37.1f, 111.1f, 0.856f), PupuSlot.BELLY to FaceAnchor(0.0f, 90.3f, 0.856f),
                PupuSlot.MARK_TL to FaceAnchor(-18.5f, 202.0f, 0.856f), PupuSlot.MARK_TR to FaceAnchor(0.7f, 192.2f, 0.856f),
                PupuSlot.MARK_BL to FaceAnchor(-24.9f, 117.4f, 0.856f), PupuSlot.MARK_BR to FaceAnchor(7.1f, 109.1f, 0.856f),
        ),
        "cracked" to mapOf(
                PupuSlot.FACE to FaceAnchor(-1.0f, 15.8f, 0.976f), PupuSlot.TOP to FaceAnchor(0.0f, 38.2f, 0.986f),
                PupuSlot.NECK to FaceAnchor(0.0f, 10.6f, 0.982f), PupuSlot.BAND to FaceAnchor(0.0f, 24.7f, 0.981f),
                PupuSlot.BROW to FaceAnchor(0.0f, 26.8f, 0.981f), PupuSlot.BACK to FaceAnchor(0.0f, 25.4f, 0.981f),
                PupuSlot.HAND_L to FaceAnchor(-5.8f, 18.3f, 0.981f), PupuSlot.HAND_R to FaceAnchor(3.5f, 22.3f, 0.981f),
                PupuSlot.HAND_L2 to FaceAnchor(-5.1f, 14.5f, 0.981f), PupuSlot.BELLY to FaceAnchor(0.0f, 10.6f, 0.981f),
                PupuSlot.MARK_TL to FaceAnchor(10.8f, 34.6f, 0.981f), PupuSlot.MARK_TR to FaceAnchor(-31.3f, 19.7f, 0.981f),
                PupuSlot.MARK_BL to FaceAnchor(4.3f, 47.2f, 0.981f), PupuSlot.MARK_BR to FaceAnchor(-24.9f, 32.2f, 0.981f),
        ),
        "smooth" to mapOf(
                PupuSlot.FACE to FaceAnchor(-1.0f, -2.0f, 1.000f), PupuSlot.TOP to FaceAnchor(0.0f, 4.3f, 1.000f),
                PupuSlot.NECK to FaceAnchor(0.0f, -0.8f, 1.000f), PupuSlot.BAND to FaceAnchor(0.0f, -0.2f, 1.000f),
                PupuSlot.BROW to FaceAnchor(0.0f, -0.2f, 1.000f), PupuSlot.BACK to FaceAnchor(0.0f, 1.2f, 1.000f),
                PupuSlot.HAND_L to FaceAnchor(-0.2f, 1.0f, 1.000f), PupuSlot.HAND_R to FaceAnchor(-2.4f, 2.6f, 1.000f),
                PupuSlot.HAND_L2 to FaceAnchor(-0.2f, -0.2f, 1.000f), PupuSlot.BELLY to FaceAnchor(0.0f, -1.5f, 1.000f),
                PupuSlot.MARK_TL to FaceAnchor(15.2f, 9.1f, 1.000f), PupuSlot.MARK_TR to FaceAnchor(-36.2f, -6.6f, 1.000f),
                PupuSlot.MARK_BL to FaceAnchor(8.8f, 36.5f, 1.000f), PupuSlot.MARK_BR to FaceAnchor(-29.8f, 20.5f, 1.000f),
        ),
        "soft_blob" to mapOf(
                PupuSlot.FACE to FaceAnchor(-0.8f, 144.3f, 0.801f), PupuSlot.TOP to FaceAnchor(0.0f, 266.5f, 0.885f),
                PupuSlot.NECK to FaceAnchor(0.0f, 93.1f, 0.853f), PupuSlot.BAND to FaceAnchor(0.0f, 204.5f, 0.843f),
                PupuSlot.BROW to FaceAnchor(0.0f, 222.1f, 0.843f), PupuSlot.BACK to FaceAnchor(0.0f, 200.8f, 0.843f),
                PupuSlot.HAND_L to FaceAnchor(-61.4f, 143.8f, 0.843f), PupuSlot.HAND_R to FaceAnchor(59.8f, 164.7f, 0.843f),
                PupuSlot.HAND_L2 to FaceAnchor(-53.2f, 121.1f, 0.843f), PupuSlot.BELLY to FaceAnchor(0.0f, 98.5f, 0.843f),
                PupuSlot.MARK_TL to FaceAnchor(-32.6f, 219.3f, 0.843f), PupuSlot.MARK_TR to FaceAnchor(14.0f, 210.0f, 0.843f),
                PupuSlot.MARK_BL to FaceAnchor(-39.3f, 124.7f, 0.843f), PupuSlot.MARK_BR to FaceAnchor(20.8f, 117.0f, 0.843f),
        ),
        "mushy" to mapOf(
                PupuSlot.FACE to FaceAnchor(-0.9f, 64.4f, 0.910f), PupuSlot.TOP to FaceAnchor(0.0f, 130.8f, 0.948f),
                PupuSlot.NECK to FaceAnchor(0.0f, 41.9f, 0.933f), PupuSlot.BAND to FaceAnchor(0.0f, 92.7f, 0.929f),
                PupuSlot.BROW to FaceAnchor(0.0f, 100.7f, 0.929f), PupuSlot.BACK to FaceAnchor(0.0f, 91.7f, 0.929f),
                PupuSlot.HAND_L to FaceAnchor(-36.0f, 65.8f, 0.929f), PupuSlot.HAND_R to FaceAnchor(33.4f, 76.1f, 0.929f),
                PupuSlot.HAND_L2 to FaceAnchor(-31.2f, 54.8f, 0.929f), PupuSlot.BELLY to FaceAnchor(0.0f, 43.8f, 0.929f),
                PupuSlot.MARK_TL to FaceAnchor(-12.5f, 104.5f, 0.929f), PupuSlot.MARK_TR to FaceAnchor(-8.0f, 91.7f, 0.929f),
                PupuSlot.MARK_BL to FaceAnchor(-19.2f, 76.5f, 0.929f), PupuSlot.MARK_BR to FaceAnchor(-1.2f, 64.2f, 0.929f),
        ),
        "watery" to mapOf(
                PupuSlot.FACE to FaceAnchor(-0.8f, 118.3f, 0.780f), PupuSlot.TOP to FaceAnchor(0.0f, 141.4f, 0.943f),
                PupuSlot.NECK to FaceAnchor(0.0f, 45.8f, 0.927f), PupuSlot.BAND to FaceAnchor(0.0f, 101.4f, 0.922f),
                PupuSlot.BROW to FaceAnchor(0.0f, 110.1f, 0.922f), PupuSlot.BACK to FaceAnchor(0.0f, 100.2f, 0.922f),
                PupuSlot.HAND_L to FaceAnchor(-38.0f, 71.9f, 0.922f), PupuSlot.HAND_R to FaceAnchor(35.6f, 83.1f, 0.922f),
                PupuSlot.HAND_L2 to FaceAnchor(-33.0f, 60.0f, 0.922f), PupuSlot.BELLY to FaceAnchor(0.0f, 48.1f, 0.922f),
                PupuSlot.MARK_TL to FaceAnchor(-14.1f, 113.4f, 0.922f), PupuSlot.MARK_TR to FaceAnchor(-6.2f, 100.9f, 0.922f),
                PupuSlot.MARK_BL to FaceAnchor(-20.9f, 80.3f, 0.922f), PupuSlot.MARK_BR to FaceAnchor(0.6f, 68.4f, 0.922f),
        ),
    )

    val SHAPE_KEYS: List<String> = ANCHORS.keys.toList()

    /** 取某形状某槽位的锚点；未知形状返回画布原位的单位锚点（不缩放不平移）。 */
    fun anchor(shapeKey: String, slot: PupuSlot): FaceAnchor =
        ANCHORS[shapeKey]?.get(slot) ?: FaceAnchor(0f, 0f, 1f)
}
