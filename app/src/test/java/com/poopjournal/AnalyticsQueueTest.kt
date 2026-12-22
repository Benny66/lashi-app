package com.poopjournal

import com.poopjournal.data.AnalyticsQueue
import com.poopjournal.data.AnalyticsSinks
import com.poopjournal.data.HttpSink
import com.poopjournal.domain.Analytics
import com.poopjournal.domain.AnalyticsEvent
import com.poopjournal.domain.AnalyticsPayload
import com.poopjournal.domain.NoopSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

class AnalyticsQueueTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = LocalDateTime.of(2024, 5, 15, 12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun payload(index: Int, day: Int = 15): AnalyticsPayload = AnalyticsPayload(
        event = AnalyticsEvent.REC_SAVE_RESULT.eventName,
        props = mapOf("result" to "success", "missing_count" to "0"),
        deviceId = "device-$index",
        appVersion = "1.0.0",
        eventDate = "2024-05-${day.toString().padStart(2, '0')}",
    )

    private fun queue(file: File = File(temp.root, AnalyticsQueue.FILE_NAME)) = AnalyticsQueue(file, zone)

    @Test
    fun queueFileNameAndLimitsMatchSpec() {
        assertEquals("analytics-queue.jsonl", AnalyticsQueue.FILE_NAME)
        assertEquals(200, AnalyticsQueue.MAX_ENTRIES)
        assertEquals(7L, AnalyticsQueue.MAX_AGE_DAYS)
    }

    @Test
    fun appendWritesJsonlAndKeepsOrder() {
        val queue = queue()
        queue.append(payload(1), now)
        queue.append(payload(2), now)
        assertEquals(2, queue.size())
        val lines = queue.lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].contains("\"device_id\":\"device-1\""))
        assertTrue(lines[1].contains("\"device_id\":\"device-2\""))
        assertTrue(lines.all { Analytics.eventDateOfLine(it) == "2024-05-15" })
    }

    @Test
    fun queueIsCappedAtTwoHundredDroppingOldest() {
        val queue = queue()
        repeat(205) { index -> queue.append(payload(index + 1), now) }
        assertEquals(200, queue.size())
        val lines = queue.lines()
        assertTrue(lines.first().contains("\"device_id\":\"device-6\""))
        assertTrue(lines.last().contains("\"device_id\":\"device-205\""))
    }

    @Test
    fun eventsOlderThanSevenDaysAreDropped() {
        val file = File(temp.root, AnalyticsQueue.FILE_NAME)
        file.writeText(
            listOf(
                Analytics.toJsonLine(payload(1, day = 8)), // 7 天前，应淘汰
                Analytics.toJsonLine(payload(2, day = 9)), // 6 天前，保留
                Analytics.toJsonLine(payload(3, day = 15)),
            ).joinToString("\n") + "\n",
        )
        val queue = queue(file)
        assertEquals(3, queue.size())
        assertEquals(2, queue.trim(now))
        val lines = queue.lines()
        assertEquals(2, lines.size)
        assertTrue(lines.none { it.contains("device-1") })
        assertTrue(lines.any { it.contains("device-2") })
    }

    @Test
    fun appendAlsoTrimsExpiredEntries() {
        val file = File(temp.root, AnalyticsQueue.FILE_NAME)
        file.writeText(Analytics.toJsonLine(payload(1, day = 1)) + "\n")
        val queue = queue(file)
        queue.append(payload(9), now)
        assertEquals(1, queue.size())
        assertTrue(queue.lines().first().contains("device-9"))
    }

    @Test
    fun clearRemovesQueueFile() {
        val file = File(temp.root, AnalyticsQueue.FILE_NAME)
        val queue = queue(file)
        queue.append(payload(1), now)
        assertEquals(1, queue.size())
        queue.clear()
        assertEquals(0, queue.size())
        assertFalse(file.exists())
    }

    @Test
    fun drainReturnsAllLinesAndEmptiesQueue() {
        val queue = queue()
        queue.append(payload(1), now)
        queue.append(payload(2), now)
        val drained = queue.drain()
        assertEquals(2, drained.size)
        assertEquals(0, queue.size())
    }

    @Test
    fun emptyEndpointAssemblesNoopSink() {
        val sink = AnalyticsSinks.create(endpoint = "", queue = queue())
        assertTrue(sink === NoopSink)
    }

    @Test
    fun blankEndpointAssemblesNoopSinkWithoutWritingAnything() {
        val file = File(temp.root, AnalyticsQueue.FILE_NAME)
        val queue = queue(file)
        val sink = AnalyticsSinks.create(endpoint = "   ", queue = queue)
        sink.emit(payload(1))
        assertEquals(0, queue.size())
        assertFalse("端点未配置时不得写入队列文件", file.exists())
    }

    @Test
    fun configuredEndpointAssemblesHttpSink() {
        val sink = AnalyticsSinks.create(endpoint = "https://analytics.invalid/collect", queue = queue())
        assertTrue(sink is HttpSink)
    }

    @Test
    fun queuedLineNeverCarriesHealthFields() {
        val queue = queue()
        val payload = Analytics.payload(
            event = AnalyticsEvent.EXPORT_DONE,
            props = mapOf("format" to "csv", "count_bucket" to "1–50", "extra" to "备注不该出现"),
            deviceId = "device-1",
            appVersion = "1.0.0",
            now = now,
            zone = zone,
        )!!
        queue.append(payload, now)
        val line = queue.lines().single()
        assertTrue(line.contains("\"format\":\"csv\""))
        assertFalse(line.contains("备注不该出现"))
        listOf("shape", "color", "feeling", "note", "occurred_at").forEach { key ->
            assertFalse("队列行不应含 $key", line.contains("\"$key\""))
        }
        assertNull(Analytics.eventDateOfLine("garbage"))
    }
}
