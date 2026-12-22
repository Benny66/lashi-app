package com.poopjournal.domain

/**
 * 导出序列化（纯函数）：CSV 与 JSON。
 *
 * - 仅 `SAVED` 记录，按 `occurred_at` 升序（同刻按 `created_at`、`id` 升序保持稳定）
 * - CSV：`\uFEFF` BOM 开头 + 固定 12 列表头 + RFC 4180 转义
 * - JSON：顶层 `schema_version` + `records[]` 全字段，字段名与枚举代码取自字段表
 * - 取值一律用字段表的代码名 / 枚举代码；`occurred_at`、`created_at`、`updated_at`、`deleted_at` 为 epoch 毫秒整数
 */
object Portable {

    const val BOM: String = "\uFEFF"
    const val LINE_SEPARATOR: String = "\r\n"

    val CSV_HEADER: List<String> = listOf(
        "发生时间",
        "形状",
        "颜色",
        "异常特征",
        "顺畅度",
        "时长",
        "便后感受",
        "姿势",
        "脚凳",
        "场景",
        "自定义场景",
        "备注",
    )

    val CSV_HEADER_LINE: String = CSV_HEADER.joinToString(",")

    /** 可导出记录：仅 `SAVED`，按 `occurred_at` 升序。 */
    fun exportable(records: List<PoopRecord>): List<PoopRecord> =
        Lifecycle.exportable(records)
            .sortedWith(
                compareBy<PoopRecord> { it.occurredAt }
                    .thenBy { it.createdAt }
                    .thenBy { it.id },
            )

    /** CSV 全文（含 BOM，行尾 CRLF）。 */
    fun csv(records: List<PoopRecord>): String {
        val rows = exportable(records).map { csvRow(it) }
        val body = (listOf(CSV_HEADER_LINE) + rows).joinToString(LINE_SEPARATOR)
        return BOM + body + LINE_SEPARATOR
    }

    /** 单条记录 → CSV 行（12 列，RFC 4180 转义）。 */
    fun csvRow(record: PoopRecord): String = listOf(
        record.occurredAt.toString(),
        record.shape.code.toString(),
        record.color.code,
        record.abnormalMarkers.joinToString(",") { it.code },
        record.ease.code.toString(),
        record.duration?.code ?: "",
        record.feeling?.code ?: "",
        record.posture?.code ?: "",
        record.stool?.code?.toString() ?: "",
        record.scene?.code ?: "",
        record.sceneCustom ?: "",
        record.note ?: "",
    ).joinToString(",") { escapeCsvField(it) }

    /** RFC 4180 字段转义：含逗号 / 引号 / 换行时加引号并把引号翻倍。 */
    fun escapeCsvField(value: String): String {
        val needsQuoting = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuoting) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    /** JSON 全文：顶层 `schema_version` + `records[]`。 */
    fun json(records: List<PoopRecord>): String {
        val list = exportable(records)
        val builder = StringBuilder()
        builder.append("{\n")
        builder.append("  \"schema_version\": ").append(SCHEMA_VERSION).append(",\n")
        if (list.isEmpty()) {
            builder.append("  \"records\": []\n")
        } else {
            builder.append("  \"records\": [\n")
            builder.append(list.joinToString(",\n") { "    " + recordJson(it) })
            builder.append("\n  ]\n")
        }
        builder.append("}\n")
        return builder.toString()
    }

    /** 单条记录的 JSON 对象（全字段，字段名取自字段表）。 */
    fun recordJson(record: PoopRecord): String = buildString {
        append('{')
        append("\"id\":").append(jsonString(record.id)).append(',')
        append("\"occurred_at\":").append(record.occurredAt).append(',')
        append("\"shape\":").append(record.shape.code).append(',')
        append("\"color\":").append(jsonString(record.color.code)).append(',')
        append("\"abnormal_markers\":[")
        append(record.abnormalMarkers.joinToString(",") { jsonString(it.code) })
        append("],")
        append("\"ease\":").append(record.ease.code).append(',')
        append("\"duration\":").append(record.duration?.let { jsonString(it.code) } ?: "null").append(',')
        append("\"feeling\":").append(record.feeling?.let { jsonString(it.code) } ?: "null").append(',')
        append("\"posture\":").append(record.posture?.let { jsonString(it.code) } ?: "null").append(',')
        append("\"stool\":").append(record.stool?.code?.toString() ?: "null").append(',')
        append("\"scene\":").append(record.scene?.let { jsonString(it.code) } ?: "null").append(',')
        append("\"scene_custom\":").append(record.sceneCustom?.let { jsonString(it) } ?: "null").append(',')
        append("\"note\":").append(record.note?.let { jsonString(it) } ?: "null").append(',')
        append("\"status\":").append(jsonString(record.status.name)).append(',')
        append("\"deleted_at\":").append(record.deletedAt?.toString() ?: "null").append(',')
        append("\"created_at\":").append(record.createdAt).append(',')
        append("\"updated_at\":").append(record.updatedAt).append(',')
        append("\"version\":").append(record.version).append(',')
        append("\"schema_version\":").append(record.schemaVersion)
        append('}')
    }

    /** JSON 字符串转义。 */
    fun jsonString(value: String): String = buildString {
        append('"')
        value.forEach { ch ->
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (ch < ' ') append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
        append('"')
    }
}
