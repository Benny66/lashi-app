package com.poopjournal.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 分享竖图保存（pupu-ui-presence）。
 *
 * - Android 10+（API ≥ 29）：经 `MediaStore` 直接写入系统相册 `Pictures/便便日记/便便日记-yyyyMMdd-HHmm.png`，无需任何权限。
 * - Android 8/9（API 26–28）：返回 [SaveOutcome.NEEDS_SAF]，由 UI 走系统「另存为」（`CREATE_DOCUMENT`）保存，不申请存储权限。
 *
 * 不新增 Manifest 权限；不新增埋点事件（生成成功仍记 `share_card_exported`）。
 */
object ShareCardStore {

    /** 相册相对目录（`Environment.DIRECTORY_PICTURES` = "Pictures"）。 */
    const val RELATIVE_DIR: String = "Pictures/便便日记"

    const val MIME_PNG: String = "image/png"

    private val FILE_NAME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")

    enum class SaveOutcome { SAVED_GALLERY, NEEDS_SAF, FAILED }

    /** 相册文件名：`便便日记-<yyyyMMdd-HHmm>.png`（按本地时区取时刻）。 */
    fun fileName(now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        "便便日记-" + FILE_NAME_FORMAT.format(Instant.ofEpochMilli(now).atZone(zone)) + ".png"

    /**
     * 尝试直接写入系统相册。
     * API ≥ 29 成功返回 [SaveOutcome.SAVED_GALLERY]；API < 29 恒返回 [SaveOutcome.NEEDS_SAF]；
     * 写入失败时删除已插入的空行并返回 [SaveOutcome.FAILED]。
     */
    fun saveToGallery(
        context: Context,
        file: File,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): SaveOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return SaveOutcome.NEEDS_SAF
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName(now, zone))
            put(MediaStore.Images.Media.MIME_TYPE, MIME_PNG)
            put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_DIR)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = runCatching {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return SaveOutcome.FAILED

        if (!writeToUri(resolver, file, uri)) {
            runCatching { resolver.delete(uri, null, null) }
            return SaveOutcome.FAILED
        }
        return runCatching {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
            SaveOutcome.SAVED_GALLERY
        }.getOrElse {
            runCatching { resolver.delete(uri, null, null) }
            SaveOutcome.FAILED
        }
    }

    /** 把分享竖图 PNG 拷贝到目标 [uri]（MediaStore 或 SAF `CREATE_DOCUMENT` 返回的 URI）。 */
    fun writeToUri(resolver: ContentResolver, file: File, uri: Uri): Boolean = runCatching {
        val out = resolver.openOutputStream(uri) ?: return@runCatching false
        out.use { stream ->
            file.inputStream().use { input -> input.copyTo(stream) }
        }
        true
    }.getOrDefault(false)
}