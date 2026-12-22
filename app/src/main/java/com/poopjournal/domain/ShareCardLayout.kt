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

/** 一段文案及其字号 / 位置。 */
data class CardText(
    val text: String,
    val fontSizePx: Float,
    val lineHeightPx: Float,
    val rect: CardRect,
)

/** 分享竖图的版式（纯数据，渲染层照着画）。 */
data class ShareCardLayout(
    val widthPx: Int,
    val heightPx: Int,
    val safeRect: CardRect,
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
    val visibleFields: Set<ShareField>,
) {
    /** 画布上不出现链接 / 二维码 / 活动信息（规格硬约束，渲染层不得补画）。 */
    val drawsQrCode: Boolean get() = false
    val drawsLink: Boolean get() = false

    val allTexts: List<String>
        get() = buildList {
            add(dateText.text)
            add(timeOfDayText)
            fieldTexts.forEach { add(it.text) }
            addAll(noteLines)
        }
}

/**
 * 1080×1920 分享竖图版式（纯函数）。参数集中在 [MARGIN]、字号与他表里，模板到位后只改这里的数值。
 */
object ShareCardLayouts {

    const val MARGIN: Int = 96
    const val DATE_FONT_PX: Float = 64f
    const val DATE_LINE_HEIGHT: Float = 78f
    const val TIME_FONT_PX: Float = 48f
    const val TIME_LINE_HEIGHT: Float = 60f
    const val FIELD_FONT_PX: Float = 44f
    const val FIELD_LINE_HEIGHT: Float = 68f
    const val NOTE_FONT_PX: Float = 40f
    const val NOTE_LINE_HEIGHT: Float = 56f
    const val SUBJECT_SIZE: Int = 460

    fun layout(
        record: PoopRecord,
        spec: ShareCardSpec = ShareCardDefaults.default(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): ShareCardLayout {
        val width = spec.widthPx
        val height = spec.heightPx
        val safe = CardRect(MARGIN, MARGIN, width - MARGIN, height - MARGIN)

        val dateTop = safe.top
        val dateText = CardText(
            text = ShareCardDefaults.dateLabel(record.occurredAt, zone),
            fontSizePx = DATE_FONT_PX,
            lineHeightPx = DATE_LINE_HEIGHT,
            rect = CardRect(safe.left, dateTop, safe.right, dateTop + DATE_LINE_HEIGHT.toInt()),
        )

        val subjectLeft = (width - SUBJECT_SIZE) / 2
        val subjectTop = dateText.rect.bottom + 96
        val subjectRect = CardRect(subjectLeft, subjectTop, subjectLeft + SUBJECT_SIZE, subjectTop + SUBJECT_SIZE)

        val timeTop = subjectRect.bottom + 32
        val timeText = ShareCardDefaults.timeOfDayLabel(record.occurredAt, zone)
        val timeRect = CardRect(
            safe.left,
            timeTop,
            safe.right,
            timeTop + TIME_LINE_HEIGHT.toInt(),
        )

        val texts = ShareCardDefaults.textsFor(record, spec, zone)
        val fields = mutableListOf<CardText>()
        var cursorTop = timeRect.bottom + 48
        ShareField.entries.forEach { field ->
            if (!spec.isVisible(field)) return@forEach
            if (field == ShareField.NOTE || field == ShareField.SCENE_CUSTOM) return@forEach
            val value = texts[field] ?: return@forEach
            val rect = CardRect(safe.left, cursorTop, safe.right, cursorTop + FIELD_LINE_HEIGHT.toInt())
            fields += CardText(value, FIELD_FONT_PX, FIELD_LINE_HEIGHT, rect)
            cursorTop = rect.bottom + 8
        }

        val noteLines = if (spec.isVisible(ShareField.NOTE)) {
            ShareCardDefaults.notePreview(record.note, spec.noteMaxLines)?.split("\n").orEmpty()
        } else {
            emptyList()
        }
        val noteTop = cursorTop + 32
        val noteRect = CardRect(
            safe.left,
            noteTop,
            safe.right,
            (noteTop + noteLines.size * NOTE_LINE_HEIGHT).toInt().coerceAtMost(safe.bottom),
        )

        return ShareCardLayout(
            widthPx = width,
            heightPx = height,
            safeRect = safe,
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
            visibleFields = spec.visible,
        )
    }

    /** 日期文案：`yyyy-MM-dd`（同一时区口径）。 */
    fun dateLabel(occurredAt: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(occurredAt).atZone(zone).toLocalDate().toString()
}
