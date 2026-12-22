package com.poopjournal.domain

import java.time.Instant
import java.time.ZoneId

/**
 * 匿名统计白名单事件（8 个）与每个事件允许的属性键。
 *
 * 事件模型里**不存在**可携带健康字段的字段：`AnalyticsEvent` 只有事件名与允许键，
 * 载荷 [AnalyticsPayload] 只有 `event` / `props` / `deviceId` / `appVersion` / `eventDate`。
 */
enum class AnalyticsEvent(val eventName: String, val allowedKeys: Set<String>) {
    REC_PAGE_VIEW("rec_page_view", setOf("entry", "mode")),
    REC_SAVE_RESULT("rec_save_result", setOf("result", "missing_count", "elapsed_bucket")),
    REC_DRAFT_RESTORE("rec_draft_restore", setOf("action")),
    REC_GROUP_SWITCH("rec_group_switch", setOf("group")),
    MODE_SWITCH("mode_switch", setOf("to")),
    EXPORT_DONE("export_done", setOf("format", "count_bucket")),
    SHARE_CARD_EXPORTED("share_card_exported", setOf("visible_fields_count")),
    CONSENT_ACTION("consent_action", setOf("action", "age_confirmed")),
    ;

    companion object {
        fun fromEventName(name: String): AnalyticsEvent? = entries.firstOrNull { it.eventName == name }
    }
}

/** 一条待上报事件（载荷模型内无任何健康字段）。 */
data class AnalyticsPayload(
    val event: String,
    val props: Map<String, String>,
    val deviceId: String,
    val appVersion: String,
    val eventDate: String,
)

/** 上报出口。默认装配 `NoopSink`（不入队、不建 HTTP 客户端、不发请求）。 */
interface AnalyticsSink {
    fun emit(payload: AnalyticsPayload)
}

/** 端点未配置时的空实现：什么都不做。 */
object NoopSink : AnalyticsSink {
    override fun emit(payload: AnalyticsPayload) = Unit
}

/**
 * 统计事件的组装与白名单校验。
 */
object Analytics {

    /** 明确禁止采集的键（任何健康字段值、精确发生时间、设备广告标识符）。 */
    val BANNED_KEYS: Set<String> = setOf(
        "shape", "color", "abnormal_markers", "markers", "ease", "duration", "feeling",
        "posture", "stool", "scene", "scene_custom", "note", "occurred_at", "location",
        "imei", "oaid", "mac", "android_id", "device_id_raw", "crash_stack",
    )

    /** 共用属性键（仅这三个）。 */
    val COMMON_KEYS: Set<String> = setOf("device_id", "app_version", "event_time")

    /** `event_time` 只到日期粒度（yyyy-MM-dd）。 */
    fun eventDate(now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()

    /**
     * 组装事件：只保留该事件白名单内的键；出现 [BANNED_KEYS] 里的键直接拒绝（返回 null）。
     * `props` 里白名单外的键被丢弃（不报错，保证模型永远发不出健康字段）。
     */
    fun payload(
        event: AnalyticsEvent,
        props: Map<String, String> = emptyMap(),
        deviceId: String,
        appVersion: String,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): AnalyticsPayload? {
        if (deviceId.isBlank() || appVersion.isBlank()) return null
        if (props.keys.any { it in BANNED_KEYS }) return null
        val filtered = props.filterKeys { it in event.allowedKeys }
        return AnalyticsPayload(
            event = event.eventName,
            props = filtered,
            deviceId = deviceId,
            appVersion = appVersion,
            eventDate = eventDate(now, zone),
        )
    }

    /**
     * 关闭匿名统计开关的本地效果：停用并把随机设备 ID 清空（下次开启重新生成）。
     * 队列文件的清空由 `AnalyticsQueue.clear()` 完成。
     */
    fun settingsAfterDisable(settings: Settings): Settings =
        settings.copy(statsEnabled = false, deviceId = "")

    /** 开启匿名统计：置位并写入随机设备 ID（UUID v4）。 */
    fun settingsAfterEnable(settings: Settings, deviceId: String): Settings =
        settings.copy(statsEnabled = true, deviceId = deviceId)

    /** 入队 / 上报的单行 JSON（JSONL 一行一个事件）。 */
    fun toJsonLine(payload: AnalyticsPayload): String = buildString {
        append('{')
        append("\"event\":").append(Portable.jsonString(payload.event)).append(',')
        append("\"props\":{")
        append(payload.props.entries.joinToString(",") { (key, value) ->
            Portable.jsonString(key) + ":" + Portable.jsonString(value)
        })
        append("},")
        append("\"device_id\":").append(Portable.jsonString(payload.deviceId)).append(',')
        append("\"app_version\":").append(Portable.jsonString(payload.appVersion)).append(',')
        append("\"event_time\":").append(Portable.jsonString(payload.eventDate))
        append('}')
    }

    private val EVENT_DATE_PATTERN = Regex("\"event_time\":\"(\\d{4}-\\d{2}-\\d{2})\"")
    private val EVENT_NAME_PATTERN = Regex("\"event\":\"([a-z_]+)\"")

    /** 从队列行里取 `event_time`（日期粒度），用于 7 天淘汰。 */
    fun eventDateOfLine(line: String): String? =
        EVENT_DATE_PATTERN.find(line)?.groupValues?.getOrNull(1)

    /** 从队列行里取事件名（诊断与单测用）。 */
    fun eventNameOfLine(line: String): String? =
        EVENT_NAME_PATTERN.find(line)?.groupValues?.getOrNull(1)
}
