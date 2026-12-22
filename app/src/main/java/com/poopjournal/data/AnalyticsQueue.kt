package com.poopjournal.data

import com.poopjournal.app.BuildConfig
import com.poopjournal.domain.Analytics
import com.poopjournal.domain.AnalyticsPayload
import com.poopjournal.domain.AnalyticsSink
import com.poopjournal.domain.NoopSink
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 本地统计事件队列：JSONL 文件（`filesDir/analytics-queue.jsonl`），
 * 上限 200 条、最长留存 7 天，超限丢最旧；关闭开关时清空 + 重置 `device_id`。
 */
class AnalyticsQueue(
    private val file: File,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {

    /** 入队一行；超过上限或超期的旧事件被丢弃。返回淘汰后队列长度。 */
    fun append(payload: AnalyticsPayload, now: Long = System.currentTimeMillis()): Int {
        val lines = lines().toMutableList()
        lines.add(Analytics.toJsonLine(payload))
        val kept = enforce(lines, now)
        write(kept)
        return kept.size
    }

    /** 当前队列内容（最旧 → 最新）。 */
    fun lines(): List<String> {
        if (!file.exists()) return emptyList()
        return file.readLines().filter { it.isNotBlank() }
    }

    fun size(): Int = lines().size

    /** 按 7 天与 200 条上限裁剪。 */
    fun trim(now: Long = System.currentTimeMillis()): Int {
        val kept = enforce(lines(), now)
        write(kept)
        return kept.size
    }

    /** 关闭统计开关：清空队列文件。 */
    fun clear() {
        write(emptyList())
    }

    /** 取走全部行并清空（供上报端消费）。 */
    fun drain(): List<String> {
        val all = lines()
        write(emptyList())
        return all
    }

    private fun enforce(lines: List<String>, now: Long): List<String> {
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val fresh = lines.filter { line ->
            val date = Analytics.eventDateOfLine(line)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            date != null && ChronoUnit.DAYS.between(date, today) < MAX_AGE_DAYS
        }
        return if (fresh.size <= MAX_ENTRIES) fresh else fresh.takeLast(MAX_ENTRIES)
    }

    private fun write(lines: List<String>) {
        file.parentFile?.mkdirs()
        if (lines.isEmpty()) {
            if (file.exists()) file.delete()
            return
        }
        file.writeText(lines.joinToString("\n") + "\n")
    }

    companion object {
        const val FILE_NAME: String = "analytics-queue.jsonl"
        const val MAX_ENTRIES: Int = 200
        const val MAX_AGE_DAYS: Long = 7L
    }
}

/** 上报端：把队列里的行 POST 到已配置的端点；失败静默丢弃、不重试弹窗。 */
class HttpSink(
    private val endpoint: String,
    private val queue: AnalyticsQueue,
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 5_000,
) : AnalyticsSink {

    override fun emit(payload: AnalyticsPayload) {
        queue.append(payload)
        flush()
    }

    /** 逐行上报；无论成功失败都出队（失败静默丢弃，不重试），返回成功条数。 */
    fun flush(): Int {
        val pending = queue.lines()
        if (pending.isEmpty()) return 0
        var sent = 0
        pending.forEach { line -> if (post(line)) sent += 1 }
        queue.drain()
        return sent
    }

    private fun post(line: String): Boolean = runCatching {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            connection.outputStream.use { it.write(line.toByteArray(Charsets.UTF_8)) }
            connection.responseCode in 200..299
        } finally {
            connection.disconnect()
        }
    }.getOrDefault(false)
}

/**
 * 装配规则：`BuildConfig.ANALYTICS_ENDPOINT` 为空 → [NoopSink]（不入队、不建 HTTP 客户端、不发请求）；
 * 非空才装配 [HttpSink]。端点只从该字段注入，不写死在源码或资源里。
 */
object AnalyticsSinks {

    fun create(endpoint: String, queue: AnalyticsQueue): AnalyticsSink =
        if (endpoint.isBlank()) NoopSink else HttpSink(endpoint, queue)

    fun create(queue: AnalyticsQueue): AnalyticsSink = create(BuildConfig.ANALYTICS_ENDPOINT, queue)

    /** 队列文件位置：`filesDir/analytics-queue.jsonl`。 */
    fun queueFile(filesDir: File): File = File(filesDir, AnalyticsQueue.FILE_NAME)
}
