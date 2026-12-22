package com.poopjournal

import com.poopjournal.data.SafExporter
import com.poopjournal.domain.Copy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

class SafExportTmpTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun writesTmpThenCopiesAndDeletesTmp() {
        val tmpDir = File(temp.root, "export")
        val sink = ByteArrayOutputStream()
        val content = "\uFEFF发生时间,形状,颜色\n1,4,BROWN\n"
        val ok = SafExporter.writeContent(tmpDir, 1_700_000_000_000L, content, sink)
        assertTrue(ok)
        assertEquals(content, String(sink.toByteArray(), Charsets.UTF_8))
        assertFalse("临时文件必须在 finally 中删除", File(tmpDir, "1700000000000.tmp").exists())
    }

    @Test
    fun failureDeletesTmpAndReportsFalse() {
        val tmpDir = File(temp.root, "export")
        val failing = object : OutputStream() {
            override fun write(b: Int) {
                throw IOException("disk full")
            }
        }
        val ok = SafExporter.writeContent(tmpDir, 42L, "content", failing)
        assertFalse(ok)
        assertFalse(File(tmpDir, "42.tmp").exists())
    }

    @Test
    fun failureMessageAndMimesMatchSpec() {
        assertEquals("导出未完成", SafExporter.FAILURE_MESSAGE)
        assertEquals("导出未完成", Copy.EXPORT_INCOMPLETE)
        assertEquals("application/json", SafExporter.MIME_JSON)
        assertEquals("text/csv", SafExporter.MIME_CSV)
        assertEquals("export", SafExporter.TMP_DIR)
    }

    @Test
    fun exportFileNamesCarryFormatAndTimestamp() {
        assertTrue(SafExporter.fileName("csv", 123L).endsWith(".csv"))
        assertTrue(SafExporter.fileName("json", 123L).endsWith(".json"))
        assertTrue(SafExporter.fileName("json", 123L).contains("123"))
    }
}
