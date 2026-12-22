package com.poopjournal.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.FileProvider
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.ShareCardDefaults
import com.poopjournal.domain.ShareCardLayout
import com.poopjournal.domain.ShareCardLayouts
import com.poopjournal.domain.ShareCardSpec
import java.io.File
import java.io.FileOutputStream
import java.time.ZoneId

/**
 * 分享竖图渲染：按 [ShareCardLayouts] 给出的版式用 Canvas 画主体形状 / 颜色 / 文案，
 * 输出 1080×1920 PNG 到 `cacheDir/share-card/<ts>.png`，经 `FileProvider` + `ACTION_SEND`（image/png）交付。
 *
 * 不绘制二维码、链接、活动信息，不自动发布到任何平台。
 */
class ShareCardRenderer(
    private val context: Context,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {

    fun render(
        record: PoopRecord,
        spec: ShareCardSpec = ShareCardDefaults.default(),
        now: Long = System.currentTimeMillis(),
    ): File {
        val layout = ShareCardLayouts.layout(record, spec, zone)
        val bitmap = Bitmap.createBitmap(layout.widthPx, layout.heightPx, Bitmap.Config.ARGB_8888)
        draw(bitmap, layout)
        val dir = File(context.cacheDir, DIR_NAME).apply { mkdirs() }
        val file = File(dir, "$now.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        bitmap.recycle()
        return file
    }

    /** 只经系统分享面板交付。 */
    fun shareIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = MIME_PNG
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun draw(bitmap: Bitmap, layout: ShareCardLayout) {
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        drawText(canvas, layout.dateText.text, layout.dateText.fontSizePx, layout.dateText.rect, Color.rgb(0x22, 0x22, 0x22))
        drawSubject(canvas, layout)

        val timeTop = layout.timeRect.top
        canvas.drawText(
            layout.timeOfDayText,
            layout.timeRect.left.toFloat(),
            timeTop + layout.timeRect.height * 0.8f,
            paint(ShareCardLayouts.TIME_FONT_PX, Color.rgb(0x55, 0x55, 0x55)),
        )

        layout.fieldTexts.forEach { field ->
            canvas.drawText(
                field.text,
                field.rect.left.toFloat(),
                field.rect.top + field.rect.height * 0.78f,
                paint(field.fontSizePx, Color.rgb(0x33, 0x33, 0x33)),
            )
        }

        layout.noteLines.forEachIndexed { index, line ->
            val baseline = layout.noteRect.top + (index + 1) * ShareCardLayouts.NOTE_LINE_HEIGHT - 12f
            canvas.drawText(
                line,
                layout.noteRect.left.toFloat(),
                baseline,
                paint(layout.noteFontSizePx, Color.rgb(0x66, 0x66, 0x66)),
            )
        }
    }

    private fun drawText(canvas: Canvas, text: String, size: Float, rect: com.poopjournal.domain.CardRect, color: Int) {
        canvas.drawText(
            text,
            rect.left.toFloat(),
            rect.top + rect.height * 0.78f,
            paint(size, color),
        )
    }

    private fun drawSubject(canvas: Canvas, layout: ShareCardLayout) {
        val tint = tintOf(layout.tintCode)
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.FILL
        }
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x2A, 0x2A, 0x2A)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val rect = RectF(
            layout.subjectRect.left.toFloat(),
            layout.subjectRect.top.toFloat(),
            layout.subjectRect.right.toFloat(),
            layout.subjectRect.bottom.toFloat(),
        )
        canvas.drawOval(rect, body)
        canvas.drawOval(rect, outline)

        // 形状差异：按 shape 追加简单的轮廓提示（不引位图，全部代码矢量）
        val shapeCode = layout.shapeCode ?: return
        val marker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(0x66, 0xFF, 0xFF, 0xFF)
            style = Paint.Style.FILL
        }
        val radius = rect.width() / 9f
        repeat(shapeCode) { index ->
            val cx = rect.left + rect.width() * (0.2f + 0.1f * index)
            val cy = rect.centerY() - rect.height() * 0.12f + (index % 2) * radius * 1.2f
            canvas.drawCircle(cx, cy, radius, marker)
        }
    }

    private fun paint(sizePx: Float, color: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color
        }

    companion object {
        const val DIR_NAME: String = "share-card"
        const val MIME_PNG: String = "image/png"

        fun tintOf(code: String?): Int = when (code) {
            ColorTone.DARK_BROWN.code -> Color.parseColor("#6B4A2F")
            ColorTone.YELLOW.code -> Color.parseColor("#C9A227")
            ColorTone.GREEN.code -> Color.parseColor("#7C8F4B")
            ColorTone.BLACK_TARRY.code -> Color.parseColor("#3A3A3A")
            ColorTone.RED.code -> Color.parseColor("#B4534B")
            ColorTone.PALE.code -> Color.parseColor("#CFC7BC")
            ColorTone.OTHER.code -> Color.parseColor("#9A8C7D")
            else -> Color.parseColor("#8B5E3C")
        }
    }
}
