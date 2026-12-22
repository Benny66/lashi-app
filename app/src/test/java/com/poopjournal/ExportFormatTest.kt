package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.DurationBucket
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Marker
import com.poopjournal.domain.Portable
import com.poopjournal.domain.Posture
import com.poopjournal.domain.RecordStatus
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.Stool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportFormatTest {

    private val expectedHeader = "发生时间,形状,颜色,异常特征,顺畅度,时长,便后感受,姿势,脚凳,场景,自定义场景,备注"

    private fun fullRecord(id: String = "id-1", occurredAt: Long = 1_000L) = testRecord(
        id = id,
        occurredAt = occurredAt,
        shape = Shape.SMOOTH,
        color = ColorTone.DARK_BROWN,
        abnormalMarkers = setOf(Marker.MUCUS, Marker.BLOOD),
        ease = Ease.EFFORTFUL,
        duration = DurationBucket.THREE_TO_TEN,
        feeling = Feeling.SATISFIED,
        posture = Posture.SIT,
        stool = Stool.USED,
        scene = Scene.OTHER,
        sceneCustom = "外婆家",
        note = "有点干",
        createdAt = occurredAt,
        updatedAt = occurredAt,
    )

    @Test
    fun csvHeaderIsVerbatimTwelveColumns() {
        assertEquals(expectedHeader, Portable.CSV_HEADER_LINE)
        assertEquals(12, Portable.CSV_HEADER.size)
        assertEquals(12, Portable.CSV_HEADER_LINE.split(",").size)
    }

    @Test
    fun csvStartsWithUtf8Bom() {
        val csv = Portable.csv(listOf(fullRecord()))
        assertTrue(csv.startsWith("\uFEFF"))
        val bytes = csv.toByteArray(Charsets.UTF_8)
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])
    }

    @Test
    fun csvFirstLineIsHeaderAndEachRowHasTwelveColumns() {
        val csv = Portable.csv(listOf(fullRecord()))
        val lines = csv.removePrefix("\uFEFF").split("\r\n").filter { it.isNotEmpty() }
        assertEquals(expectedHeader, lines[0])
        assertEquals(2, lines.size)
        val row = lines[1]
        assertEquals(12, splitCsv(row).size)
    }

    @Test
    fun csvRowUsesFieldTableCodes() {
        val row = Portable.csvRow(fullRecord(occurredAt = 1_000L))
        val cells = splitCsv(row)
        assertEquals("1000", cells[0])
        assertEquals("4", cells[1])
        assertEquals("DARK_BROWN", cells[2])
        assertEquals("MUCUS,BLOOD", cells[3])
        assertEquals("3", cells[4])
        assertEquals("3TO10", cells[5])
        assertEquals("SATISFIED", cells[6])
        assertEquals("SIT", cells[7])
        assertEquals("1", cells[8])
        assertEquals("OTHER", cells[9])
        assertEquals("外婆家", cells[10])
        assertEquals("有点干", cells[11])
    }

    @Test
    fun csvEscapesCommaQuoteAndNewlinePerRfc4180() {
        val record = testRecord(note = "他说\"好\",然后\n走了")
        val row = Portable.csvRow(record)
        assertTrue(row.contains("\"他说\"\"好\"\",然后\n走了\""))
        assertEquals("a", Portable.escapeCsvField("a"))
        assertEquals("\"a,b\"", Portable.escapeCsvField("a,b"))
        assertEquals("\"a\"\"b\"", Portable.escapeCsvField("a\"b"))
        assertEquals("\"a\r\nb\"", Portable.escapeCsvField("a\r\nb"))
    }

    @Test
    fun csvExcludesTrashedRecords() {
        val saved = fullRecord(id = "saved", occurredAt = 2_000L)
        val trashed = fullRecord(id = "trashed", occurredAt = 3_000L)
            .copy(status = RecordStatus.TRASHED, deletedAt = 3_500L)
        val csv = Portable.csv(listOf(saved, trashed))
        val rows = csv.removePrefix("\uFEFF").split("\r\n").filter { it.isNotEmpty() }
        assertEquals(2, rows.size) // 表头 + 1 条 SAVED
        assertTrue(csv.contains("2000"))
        assertFalse(csv.contains("3000"))
    }

    @Test
    fun csvSortsByOccurredAtAscending() {
        val late = fullRecord(id = "late", occurredAt = 5_000L)
        val early = fullRecord(id = "early", occurredAt = 1_000L)
        val middle = fullRecord(id = "middle", occurredAt = 3_000L)
        val rows = Portable.csv(listOf(late, early, middle))
            .removePrefix("\uFEFF")
            .split("\r\n")
            .filter { it.isNotEmpty() }
            .drop(1)
        assertEquals(listOf("1000", "3000", "5000"), rows.map { splitCsv(it)[0] })
    }

    @Test
    fun jsonHasTopLevelSchemaVersionAndAllFields() {
        val json = Portable.json(listOf(fullRecord(occurredAt = 1_000L)))
        assertTrue(json.contains("\"schema_version\": 1"))
        assertTrue(json.contains("\"records\": ["))
        listOf(
            "\"id\":\"id-1\"",
            "\"occurred_at\":1000",
            "\"shape\":4",
            "\"color\":\"DARK_BROWN\"",
            "\"abnormal_markers\":[\"MUCUS\",\"BLOOD\"]",
            "\"ease\":3",
            "\"duration\":\"3TO10\"",
            "\"feeling\":\"SATISFIED\"",
            "\"posture\":\"SIT\"",
            "\"stool\":1",
            "\"scene\":\"OTHER\"",
            "\"scene_custom\":\"外婆家\"",
            "\"note\":\"有点干\"",
            "\"status\":\"SAVED\"",
            "\"deleted_at\":null",
            "\"created_at\":1000",
            "\"updated_at\":1000",
            "\"version\":1",
        ).forEach { fragment -> assertTrue("缺少 $fragment", json.contains(fragment)) }
    }

    @Test
    fun jsonExcludesTrashedRecordsAndEscapesStrings() {
        val saved = fullRecord(id = "s1", occurredAt = 1_000L).copy(note = "他说\"好\"\n走了")
        val trashed = fullRecord(id = "t1", occurredAt = 2_000L)
            .copy(status = RecordStatus.TRASHED, deletedAt = 2_100L)
        val json = Portable.json(listOf(saved, trashed))
        assertTrue(json.contains("他说\\\"好\\\"\\n走了"))
        assertFalse(json.contains("\"id\":\"t1\""))
        assertEquals(1, Regex("\"id\":").findAll(json).count())
    }

    @Test
    fun jsonEmptyExportStillHasSchemaVersion() {
        val json = Portable.json(emptyList())
        assertTrue(json.contains("\"schema_version\": 1"))
        assertTrue(json.contains("\"records\": []"))
    }

    @Test
    fun jsonStringEscapesControlCharacters() {
        assertEquals("\"a\\tb\"", Portable.jsonString("a\tb"))
        assertEquals("\"a\\\\b\"", Portable.jsonString("a\\b"))
        assertEquals("\"\\u0001\"", Portable.jsonString("\u0001"))
    }

    @Test
    fun exportableOnlySavedAndAscending() {
        val records = listOf(
            fullRecord(id = "b", occurredAt = 200L),
            fullRecord(id = "t", occurredAt = 100L).copy(status = RecordStatus.TRASHED, deletedAt = 150L),
            fullRecord(id = "a", occurredAt = 50L),
        )
        assertEquals(listOf("a", "b"), Portable.exportable(records).map { it.id })
    }

    /** 最小 RFC 4180 解析（仅用于断言列数）。 */
    private fun splitCsv(line: String): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < line.length) {
            val ch = line[index]
            when {
                inQuotes && ch == '"' && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index += 1
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    cells += current.toString()
                    current.setLength(0)
                }
                else -> current.append(ch)
            }
            index += 1
        }
        cells += current.toString()
        return cells
    }
}
