package com.poopjournal.domain

import java.time.Instant
import java.time.ZoneId

/** 画布矩形（像素）。 */
data class CardRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun inside(other: CardRect): Boolean =
        left >= other.left && top >= other.top && right <= other.right && bottom <= other.bottom
}

/**
 * 一段文案及其字号 / 位置。
 *
 * `label` / `field` 仅属性胶囊（形状 / 颜色 / 顺畅度 / 便后感受 / 场景）使用：渲染层据此画「小标题 + 取值」的卡片；
 * 日期、页脚等普通文案这两个字段为 null。
 */
data class CardText(
    val text: String,
    val fontSizePx: Float,
    val lineHeightPx: Float,
    val rect: CardRect,
    val label: String? = null,
    val field: ShareField? = null,
)

/**
 * 分享竖图的版式（纯数据，渲染层照着画）。
 *
 * 结构（1080×1920，自上而下）：品牌抬头（图标 + 便便日记）→ 白色主卡（日期 + 上午/下午胶囊 → 中心主体舞台
 * → 属性胶囊 2 列 → 备注面板）→ 页脚标语 → 免责声明。
 */
data class ShareCardLayout(
    val widthPx: Int,
    val heightPx: Int,
    val safeRect: CardRect,
    val cardRect: CardRect,
    val brandText: CardText,
    val dateText: CardText,
    val subjectRect: CardRect,
    val tintCode: String?,
    val shapeCode: Int?,
    val timeOfDayText: String,
    val timeRect: CardRect,
    val fieldTexts: List<CardText>,
    val noteLines: List<String>,
    val noteFontSizePx: Float,
    val noteRect: CardRect,
    val taglineText: CardText,
    val disclaimerText: CardText,
    val visibleFields: Set<ShareField>,
) {
    /** 画布上不出现链接 / 二维码 / 活动信息（规格硬约束，渲染层不得补画）。 */
    val drawsQrCode: Boolean get() = false
    val drawsLink: Boolean get() = false

    val allTexts: List<String>
        get() = buildList {
            add(brandText.text)
            add(dateText.text)
            add(timeOfDayText)
            fieldTexts.forEach { add(it.text) }
            addAll(noteLines)
            add(taglineText.text)
            add(disclaimerText.text)
        }
}

/**
 * 1080×1920 分享竖图版式（纯函数）。所有坐标 / 字号集中在本对象里，渲染层只读版式、不写死数字。
 */
object ShareCardLayouts {

    const val MARGIN: Int = 96
    const val BRAND_FONT_PX: Float = 46f
    const val BRAND_LINE_HEIGHT: Float = 56f
    const val DATE_FONT_PX: Float = 78f
    const val DATE_LINE_HEIGHT: Float = 92f
    const val TIME_FONT_PX: Float = 40f
    const val TIME_LINE_HEIGHT: Float = 56f
    const val FIELD_FONT_PX: Float = 48f
    const val FIELD_LINE_HEIGHT: Float = 56f
    const val FIELD_LABEL_FONT_PX: Float = 28f
    const val NOTE_FONT_PX: Float = 38f
    const val NOTE_LINE_HEIGHT: Float = 54f
    const val TAGLINE_FONT_PX: Float = 44f
    const val TAGLINE_LINE_HEIGHT: Float = 58f
    const val DISCLAIMER_FONT_PX: Float = 28f
    const val DISCLAIMER_LINE_HEIGHT: Float = 38f
    const val SUBJECT_SIZE: Int = 560

    /** 主卡与内部网格的几何（渲染层同步读取，避免两处对不齐）。 */
    const val CARD_LEFT: Int = 72
    const val CARD_TOP: Int = 196
    const val CARD_RIGHT: Int = 1008
    const val CARD_BOTTOM: Int = 1612
    const val CARD_PADDING: Int = 84
    const val CHIP_TOP: Int = 1000
    const val CHIP_HEIGHT: Int = 104
    const val CHIP_GAP: Int = 24
    const val CHIP_ROW_GAP: Int = 16
    const val NOTE_TOP: Int = 1402

    const val BRAND_NAME: String = "便便日记"
    const val TAGLINE: String = "认真记录，也可以有点好笑"
    const val DISCLAIMER: String = "仅作日常记录小工具，不构成医疗建议"

    /** 属性胶囊的小标题（日期 / 备注等非属性字段不在表内）。 */
    fun labelFor(field: ShareField): String = when (field) {
        ShareField.SHAPE -> "形状"
        ShareField.COLOR -> "颜色"
        ShareField.EASE -> "顺畅度"
        ShareField.FEELING -> "便后感受"
        ShareField.SCENE -> "场景"
        else -> ""
    }

    fun layout(
        record: PoopRecord,
        spec: ShareCardSpec = ShareCardDefaults.default(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): ShareCardLayout {
        val width = spec.widthPx
        val height = spec.heightPx
        val safe = CardRect(MARGIN, MARGIN, width - MARGIN, height - MARGIN)
        val card = CardRect(CARD_LEFT, CARD_TOP, CARD_RIGHT, CARD_BOTTOM)

        // 品牌抬头（左上：图标 60px + 文字）
        val brand = CardText(
            text = BRAND_NAME,
            fontSizePx = BRAND_FONT_PX,
            lineHeightPx = BRAND_LINE_HEIGHT,
            rect = CardRect(172, 100, 520, 100 + BRAND_LINE_HEIGHT.toInt()),
        )

        // 日期（主卡左上）
        val dateText = CardText(
            text = ShareCardDefaults.dateLabel(record.occurredAt, zone),
            fontSizePx = DATE_FONT_PX,
            lineHeightPx = DATE_LINE_HEIGHT,
            rect = CardRect(156, 264, 700, 264 + DATE_LINE_HEIGHT.toInt()),
            field = ShareField.DATE,
        )

        // 上午 / 下午胶囊（主卡右上，与日期同一行）
        val timeText = ShareCardDefaults.timeOfDayLabel(record.occurredAt, zone)
        val timeRect = CardRect(768, 280, 928, 280 + TIME_LINE_HEIGHT.toInt())

        // 中心主体舞台（主卡中部）
        val subjectLeft = (width - SUBJECT_SIZE) / 2
        val subjectTop = 420
        val subjectRect = CardRect(subjectLeft, subjectTop, subjectLeft + SUBJECT_SIZE, subjectTop + SUBJECT_SIZE)

        // 备注（默认隐藏；勾选后最多 3 行）
        val noteLines = if (spec.isVisible(ShareField.NOTE)) {
            ShareCardDefaults.notePreview(record.note, spec.noteMaxLines)?.split("\n").orEmpty()
        } else {
            emptyList()
        }

        // 属性胶囊：2 列网格；DATE 作为首项保留在 fieldTexts 里（与 dateText 同一矩形），渲染层按 field 去重
        val texts = ShareCardDefaults.textsFor(record, spec, zone)
        val fields = mutableListOf<CardText>()
        fields += dateText
        val chipLeftX = CARD_LEFT + CARD_PADDING
        val chipRightX = CARD_RIGHT - CARD_PADDING
        val chipWidth = (chipRightX - chipLeftX - CHIP_GAP) / 2
        val chipItems = ShareField.entries.mapNotNull { field ->
            if (!spec.isVisible(field)) return@mapNotNull null
            if (field == ShareField.DATE || field == ShareField.NOTE || field == ShareField.SCENE_CUSTOM) return@mapNotNull null
            texts[field]?.let { field to it }
        }
        val chipRows = (chipItems.size + 1) / 2
        val chipBlockHeight = if (chipRows == 0) 0 else chipRows * CHIP_HEIGHT + (chipRows - 1) * CHIP_ROW_GAP
        // 胶囊块在「主舞台底」与「备注面板顶 / 主卡底留白」之间垂直居中，行数少时不留大片空洞
        val stageBottom = subjectTop + SUBJECT_SIZE
        val chipsBottomLimit = if (noteLines.isNotEmpty()) NOTE_TOP - 42 else CARD_BOTTOM - CARD_PADDING
        val chipTop = if (chipRows == 0) {
            CHIP_TOP
        } else {
            (stageBottom + (chipsBottomLimit - stageBottom - chipBlockHeight) / 2f).toInt()
                .coerceIn(stageBottom + 16, (chipsBottomLimit - chipBlockHeight).coerceAtLeast(stageBottom + 16))
        }
        chipItems.forEachIndexed { slot, (field, value) ->
            val col = slot % 2
            val row = slot / 2
            val left = if (col == 0) chipLeftX else chipLeftX + chipWidth + CHIP_GAP
            val top = chipTop + row * (CHIP_HEIGHT + CHIP_ROW_GAP)
            val valueRect = CardRect(
                left + 28,
                top + 40,
                left + chipWidth - 24,
                top + 40 + FIELD_LINE_HEIGHT.toInt(),
            )
            fields += CardText(
                text = value,
                fontSizePx = FIELD_FONT_PX,
                lineHeightPx = FIELD_LINE_HEIGHT,
                rect = valueRect,
                label = labelFor(field),
                field = field,
            )
        }
        val noteRect = CardRect(
            left = CARD_LEFT + CARD_PADDING,
            top = NOTE_TOP,
            right = CARD_RIGHT - CARD_PADDING,
            bottom = (NOTE_TOP + noteLines.size * NOTE_LINE_HEIGHT).toInt().coerceAtMost(safe.bottom),
        )

        // 页脚：标语 + 免责声明
        val tagline = CardText(
            text = TAGLINE,
            fontSizePx = TAGLINE_FONT_PX,
            lineHeightPx = TAGLINE_LINE_HEIGHT,
            rect = CardRect(MARGIN, 1664, width - MARGIN, 1664 + TAGLINE_LINE_HEIGHT.toInt()),
        )
        val disclaimer = CardText(
            text = DISCLAIMER,
            fontSizePx = DISCLAIMER_FONT_PX,
            lineHeightPx = DISCLAIMER_LINE_HEIGHT,
            rect = CardRect(MARGIN, 1770, width - MARGIN, 1770 + DISCLAIMER_LINE_HEIGHT.toInt()),
        )

        return ShareCardLayout(
            widthPx = width,
            heightPx = height,
            safeRect = safe,
            cardRect = card,
            brandText = brand,
            dateText = dateText,
            subjectRect = subjectRect,
            tintCode = record.color.code,
            shapeCode = record.shape.code,
            timeOfDayText = timeText,
            timeRect = timeRect,
            fieldTexts = fields,
            noteLines = noteLines,
            noteFontSizePx = NOTE_FONT_PX,
            noteRect = noteRect,
            taglineText = tagline,
            disclaimerText = disclaimer,
            visibleFields = spec.visible,
        )
    }

    /** 日期文案：`yyyy-MM-dd`（同一时区口径）。 */
    fun dateLabel(occurredAt: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(occurredAt).atZone(zone).toLocalDate().toString()
}