package com.poopjournal.domain

import java.time.Instant
import java.time.ZoneId

/** 分享竖图可勾选字段。`defaultVisible` 为默认可见性（默认隐藏备注、自定义场景名）。 */
enum class ShareField(val key: String, val defaultVisible: Boolean) {
    DATE("date", true),
    SHAPE("shape", true),
    COLOR("color", true),
    EASE("ease", true),
    FEELING("feeling", true),
    SCENE("scene", true),
    NOTE("note", false),
    SCENE_CUSTOM("scene_custom", false),
}

/** 分享竖图字段策略。 */
data class ShareCardSpec(
    val visible: Set<ShareField> = ShareCardDefaults.defaultVisibleFields(),
    val showMinuteLevelTime: Boolean = false,
    val noteMaxLines: Int = ShareCardDefaults.NOTE_MAX_LINES,
    val widthPx: Int = ShareCardDefaults.WIDTH_PX,
    val heightPx: Int = ShareCardDefaults.HEIGHT_PX,
) {
    fun with(field: ShareField, visible: Boolean): ShareCardSpec =
        copy(visible = if (visible) this.visible + field else this.visible - field)

    fun isVisible(field: ShareField): Boolean = field in visible

    val visibleFieldsCount: Int get() = visible.size
}

/**
 * 分享竖图默认口径（share-card-and-shortcuts 规格）：
 *
 * - 画布 1080×1920
 * - 默认可见：日期、形状图形、颜色、顺畅度、便后感受、场景
 * - 默认隐藏：备注、自定义场景名、分钟级时刻（时刻只显示「上午 / 下午」）
 * - 备注缩略最多 3 行
 */
object ShareCardDefaults {

    const val WIDTH_PX: Int = 1080
    const val HEIGHT_PX: Int = 1920
    const val NOTE_MAX_LINES: Int = 3

    const val TIME_MORNING: String = "上午"
    const val TIME_AFTERNOON: String = "下午"

    fun defaultVisibleFields(): Set<ShareField> = ShareField.entries.filter { it.defaultVisible }.toSet()

    fun default(): ShareCardSpec = ShareCardSpec()

    /** 时刻文案：「上午」/「下午」（不暴露分钟级时刻）。 */
    fun timeOfDayLabel(occurredAt: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val hour = Instant.ofEpochMilli(occurredAt).atZone(zone).hour
        return if (hour < 12) TIME_MORNING else TIME_AFTERNOON
    }

    /** 备注缩略：最多 3 行（超出部分丢弃，空备注返回 null）。 */
    fun notePreview(note: String?, maxLines: Int = NOTE_MAX_LINES): String? {
        if (note.isNullOrBlank()) return null
        val lines = note.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val kept = lines.take(maxLines)
        return kept.joinToString("\n").trim().ifEmpty { null }
    }

    /** 日期文案：`yyyy-MM-dd`。 */
    fun dateLabel(occurredAt: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(occurredAt).atZone(zone).toLocalDate()
        return date.toString()
    }

    /** 按可见字段产出的文案（图形字段由渲染层按 `shape` / `color` 自绘）。 */
    fun textsFor(
        record: PoopRecord,
        spec: ShareCardSpec = default(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<ShareField, String> {
        val map = linkedMapOf<ShareField, String>()
        if (spec.isVisible(ShareField.DATE)) map[ShareField.DATE] = dateLabel(record.occurredAt, zone)
        if (spec.isVisible(ShareField.SHAPE)) map[ShareField.SHAPE] = record.shape.label
        if (spec.isVisible(ShareField.COLOR)) map[ShareField.COLOR] = record.color.label
        if (spec.isVisible(ShareField.EASE)) map[ShareField.EASE] = record.ease.label
        if (spec.isVisible(ShareField.FEELING)) {
            record.feeling?.let { map[ShareField.FEELING] = it.label }
        }
        if (spec.isVisible(ShareField.SCENE)) {
            val scene = record.scene
            if (scene == null) {
                map[ShareField.SCENE] = Copy.UNRECORDED_SCENE
            } else if (scene == Scene.OTHER && spec.isVisible(ShareField.SCENE_CUSTOM) && !record.sceneCustom.isNullOrBlank()) {
                map[ShareField.SCENE] = record.sceneCustom
            } else {
                map[ShareField.SCENE] = scene.label
            }
        }
        if (spec.isVisible(ShareField.SCENE_CUSTOM)) {
            record.sceneCustom?.let { map[ShareField.SCENE_CUSTOM] = it }
        }
        if (spec.isVisible(ShareField.NOTE)) {
            notePreview(record.note, spec.noteMaxLines)?.let { map[ShareField.NOTE] = it }
        }
        return map
    }
}
