package com.poopjournal.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.poopjournal.domain.AuditAction
import com.poopjournal.domain.Copy
import com.poopjournal.domain.JournalStore
import java.io.File
import java.io.OutputStream

/**
 * SAF 导出器：`ACTION_CREATE_DOCUMENT` 让用户选位置（不申请任何存储权限）。
 *
 * 流程：先写 `cacheDir/export/<ts>.tmp`，再拷贝到 `contentResolver.openOutputStream(uri)`；
 * `finally` 删除临时文件；取消或写入异常返回 false（界面提示 [Copy.EXPORT_INCOMPLETE]）；
 * 成功后只记录 `audit_log` 的 `EXPORT` 动作（不含任何业务字段）。
 */
class SafExporter(
    private val context: Context,
    private val store: JournalStore? = null,
) {

    fun createDocumentIntent(mime: String, fileName: String): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, fileName)
        }

    fun export(uri: Uri, content: String, now: Long): Boolean {
        val tmpDir = File(context.cacheDir, TMP_DIR)
        val tmp = File(tmpDir, "$now.tmp")
        var ok = false
        try {
            val output = context.contentResolver.openOutputStream(uri)
            if (output == null) {
                ok = false
            } else {
                output.use { stream -> ok = writeContent(tmpDir, now, content, stream) }
            }
        } catch (t: Throwable) {
            ok = false
        } finally {
            runCatching { if (tmp.exists()) tmp.delete() }
        }
        if (ok) store?.recordAudit(AuditAction.EXPORT, now)
        return ok
    }

    companion object {
        const val MIME_JSON: String = "application/json"
        const val MIME_CSV: String = "text/csv"
        const val TMP_DIR: String = "export"

        /** 失败提示文案（附录 B.8 补充）。 */
        val FAILURE_MESSAGE: String = Copy.EXPORT_INCOMPLETE

        fun fileName(format: String, now: Long): String =
            if (format == "csv") "poop-journal-$now.csv" else "poop-journal-$now.json"

        /** 纯 IO 部分（JVM 可测）：写临时文件 → 拷贝到目标流 → `finally` 删除临时文件。 */
        fun writeContent(tmpDir: File, ts: Long, content: String, out: OutputStream): Boolean {
            val tmp = File(tmpDir, "$ts.tmp")
            return try {
                tmpDir.mkdirs()
                tmp.writeText(content, Charsets.UTF_8)
                tmp.inputStream().use { input -> input.copyTo(out) }
                out.flush()
                true
            } catch (t: Throwable) {
                false
            } finally {
                runCatching { if (tmp.exists()) tmp.delete() }
            }
        }
    }
}
