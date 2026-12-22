package com.poopjournal

import com.poopjournal.domain.Analytics
import com.poopjournal.domain.AnalyticsEvent
import com.poopjournal.domain.AnalyticsPayload
import com.poopjournal.domain.AnalyticsSink
import com.poopjournal.domain.NoopSink
import com.poopjournal.domain.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class AnalyticsEventTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = LocalDateTime.of(2024, 5, 15, 14, 30, 45).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun whitelistHasExactlyEightEvents() {
        assertEquals(8, AnalyticsEvent.entries.size)
        assertEquals(
            listOf(
                "rec_page_view",
                "rec_save_result",
                "rec_draft_restore",
                "rec_group_switch",
                "mode_switch",
                "export_done",
                "share_card_exported",
                "consent_action",
            ),
            AnalyticsEvent.entries.map { it.eventName },
        )
    }

    @Test
    fun allowedKeysMatchAppendixTable() {
        assertEquals(setOf("entry", "mode"), AnalyticsEvent.REC_PAGE_VIEW.allowedKeys)
        assertEquals(
            setOf("result", "missing_count", "elapsed_bucket"),
            AnalyticsEvent.REC_SAVE_RESULT.allowedKeys,
        )
        assertEquals(setOf("action"), AnalyticsEvent.REC_DRAFT_RESTORE.allowedKeys)
        assertEquals(setOf("group"), AnalyticsEvent.REC_GROUP_SWITCH.allowedKeys)
        assertEquals(setOf("to"), AnalyticsEvent.MODE_SWITCH.allowedKeys)
        assertEquals(setOf("format", "count_bucket"), AnalyticsEvent.EXPORT_DONE.allowedKeys)
        assertEquals(setOf("visible_fields_count"), AnalyticsEvent.SHARE_CARD_EXPORTED.allowedKeys)
        assertEquals(setOf("action", "age_confirmed"), AnalyticsEvent.CONSENT_ACTION.allowedKeys)
    }

    @Test
    fun payloadModelHasNoHealthFields() {
        val fields = AnalyticsPayload::class.java.declaredFields
            .map { it.name }
            .filter { !it.contains('$') }
            .toSet()
        assertEquals(setOf("event", "props", "deviceId", "appVersion", "eventDate"), fields)
        val banned = Analytics.BANNED_KEYS
        fields.forEach { field -> assertFalse("载荷模型不应含 $field", field in banned) }
    }

    @Test
    fun commonKeysAreOnlyThree() {
        assertEquals(setOf("device_id", "app_version", "event_time"), Analytics.COMMON_KEYS)
    }

    @Test
    fun bannedKeysAreRejected() {
        val banned = listOf(
            "shape", "color", "abnormal_markers", "ease", "duration", "feeling",
            "posture", "stool", "scene", "scene_custom", "note", "occurred_at",
        )
        banned.forEach { key ->
            val payload = Analytics.payload(
                event = AnalyticsEvent.REC_SAVE_RESULT,
                props = mapOf("result" to "success", key to "BLACK_TARRY"),
                deviceId = "device-1",
                appVersion = "1.0.0",
                now = now,
                zone = zone,
            )
            assertNull("带健康字段应被拒绝：$key", payload)
        }
    }

    @Test
    fun propsOutsideWhitelistAreDropped() {
        val payload = Analytics.payload(
            event = AnalyticsEvent.REC_SAVE_RESULT,
            props = mapOf("result" to "success", "missing_count" to "1", "extra" to "whatever"),
            deviceId = "device-1",
            appVersion = "1.0.0",
            now = now,
            zone = zone,
        )
        assertNotNull(payload)
        assertEquals(setOf("result", "missing_count"), payload!!.props.keys)
        assertEquals("rec_save_result", payload.event)
        assertEquals("device-1", payload.deviceId)
        assertEquals("1.0.0", payload.appVersion)
    }

    @Test
    fun eventTimeIsDateGranularityOnly() {
        val payload = Analytics.payload(
            event = AnalyticsEvent.REC_PAGE_VIEW,
            props = mapOf("entry" to "shortcut", "mode" to "visual"),
            deviceId = "device-1",
            appVersion = "1.0.0",
            now = now,
            zone = zone,
        )!!
        assertEquals("2024-05-15", payload.eventDate)
        assertFalse(payload.eventDate.contains(":"))
        assertEquals(payload.eventDate, Analytics.eventDate(now, zone))
    }

    @Test
    fun missingDeviceIdOrVersionRejectsPayload() {
        assertNull(
            Analytics.payload(
                event = AnalyticsEvent.MODE_SWITCH,
                props = mapOf("to" to "list"),
                deviceId = "",
                appVersion = "1.0.0",
                now = now,
            ),
        )
        assertNull(
            Analytics.payload(
                event = AnalyticsEvent.MODE_SWITCH,
                props = mapOf("to" to "list"),
                deviceId = "device-1",
                appVersion = " ",
                now = now,
            ),
        )
    }

    @Test
    fun jsonLineCarriesOnlyWhitelistedProps() {
        val payload = Analytics.payload(
            event = AnalyticsEvent.CONSENT_ACTION,
            props = mapOf("action" to "agree", "age_confirmed" to "true", "extra" to "不该出现"),
            deviceId = "device-1",
            appVersion = "1.0.0",
            now = now,
            zone = zone,
        )!!
        val line = Analytics.toJsonLine(payload)
        assertTrue(line.contains("\"event\":\"consent_action\""))
        assertTrue(line.contains("\"action\":\"agree\""))
        assertTrue(line.contains("\"age_confirmed\":\"true\""))
        assertTrue(line.contains("\"device_id\":\"device-1\""))
        assertTrue(line.contains("\"app_version\":\"1.0.0\""))
        assertTrue(line.contains("\"event_time\":\"2024-05-15\""))
        assertFalse(line.contains("不该出现"))
        assertEquals("2024-05-15", Analytics.eventDateOfLine(line))
        assertEquals("consent_action", Analytics.eventNameOfLine(line))
    }

    @Test
    fun disablingStatsResetsDeviceId() {
        val enabled = Analytics.settingsAfterEnable(Settings(), "device-1")
        assertTrue(enabled.statsEnabled)
        assertEquals("device-1", enabled.deviceId)
        val disabled = Analytics.settingsAfterDisable(enabled)
        assertFalse(disabled.statsEnabled)
        assertEquals("", disabled.deviceId)
    }

    @Test
    fun statsAreDisabledByDefault() {
        assertFalse(Settings().statsEnabled)
    }

    @Test
    fun noopSinkDoesNothing() {
        val sink: AnalyticsSink = NoopSink
        sink.emit(
            Analytics.payload(
                event = AnalyticsEvent.MODE_SWITCH,
                props = mapOf("to" to "visual"),
                deviceId = "device-1",
                appVersion = "1.0.0",
                now = now,
            )!!,
        )
        assertTrue(sink === NoopSink)
    }
}
