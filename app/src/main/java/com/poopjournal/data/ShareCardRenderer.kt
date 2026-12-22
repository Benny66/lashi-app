package com.poopjournal.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import com.poopjournal.domain.CardRect
import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.MotionTier
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Render
import com.poopjournal.domain.RenderInput
import com.poopjournal.domain.ShareCardDefaults
import com.poopjournal.domain.ShareCardLayout
import com.poopjournal.domain.ShareCardLayouts
import com.poopjournal.domain.ShareCardSpec
import com.poopjournal.domain.ShareField
import com.poopjournal.ui.art.loadPupuSprites
import com.poopjournal.ui.drawSharePoop
import java.io.File
import java.io.FileOutputStream
import java.time.ZoneId

/**
 * 分享竖图渲染：按 [ShareCardLayouts] 给出的版式在离屏 Canvas 上绘制，输出 1080×1920 PNG 到
 * `cacheDir/share-card/<ts>.png`，经 `FileProvider` + `ACTION_SEND`（image/png）交付。
 *
 * 画面结构与 App 内视觉一致：暖奶油渐变底 + 白色主卡（日期 / 上午下午胶囊 / 中心主体舞台 / 属性胶囊 / 备注）
 * + 页脚标语与免责声明。中心主体直接复用记录器的 [drawSharePoop]（同一套 80 张噗噗贴图叠层：
 * 7 形状 × 8 色调主体 + 9 表情脸层 + 顺畅度服饰 + 感受道具 + 异常贴纸）。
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
        draw(bitmap, record, layout)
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

    private fun draw(bitmap: Bitmap, record: PoopRecord, layout: ShareCardLayout) {
        val target = ComposeCanvas(bitmap.asImageBitmap())
        val width = layout.widthPx.toFloat()
        val height = layout.heightPx.toFloat()
        CanvasDrawScope().draw(Density(2f), LayoutDirection.Ltr, target, Size(width, height)) {
            val nc = drawContext.canvas.nativeCanvas

            drawBackdrop(nc, width, height)
            drawBrand(nc, layout)
            drawCard(nc, layout)
            drawStage(nc, layout)
            drawChips(nc, layout)
            drawNote(nc, layout)
            drawFooter(nc, layout)

            // 中心主体：与记录器完全同一套贴图叠层（静态呈现）
            val subjectSpec = Render.spec(
                RenderInput(
                    shape = record.shape,
                    color = record.color,
                    ease = record.ease,
                    feeling = record.feeling,
                    markers = record.abnormalMarkers,
                ),
                MotionTier.REDUCED,
            )
            drawSharePoop(
                spec = subjectSpec,
                sprites = loadPupuSprites(context, subjectSpec),
                center = Offset(
                    (layout.subjectRect.left + layout.subjectRect.right) / 2f,
                    (layout.subjectRect.top + layout.subjectRect.bottom) / 2f,
                ),
                side = layout.subjectRect.width.toFloat(),
            )
        }
    }

    // ------------------------------------------------------------------ 背景

    private fun drawBackdrop(c: android.graphics.Canvas, w: Float, h: Float) {
        val bg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                Color.parseColor("#FFFBF4"), Color.parseColor("#FFE5CE"),
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(0f, 0f, w, h, bg)

        val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFDDB8"); alpha = 140 }
        c.drawCircle(w + 20f, 90f, 210f, soft)
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; alpha = 110 }
        c.drawCircle(0f, h - 40f, 300f, white)

        drawSparkle(c, w - 96f, 142f, 24f, YELLOW, 230)
        drawSparkle(c, 70f, 1712f, 20f, ORANGE, 150)
        drawSparkle(c, w - 78f, 1742f, 16f, YELLOW, 220)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = YELLOW; alpha = 200 }
        c.drawCircle(w - 60f, 176f, 8f, dot)
    }

    // ------------------------------------------------------------------ 品牌抬头

    private fun drawBrand(c: android.graphics.Canvas, layout: ShareCardLayout) {
        // 小图标瓦片（与桌面图标同一套主体画法）
        val tile = RectF(96f, 96f, 160f, 160f)
        val tileShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D98B52"); alpha = 46 }
        c.drawRoundRect(RectF(98f, 102f, 162f, 166f), 20f, 20f, tileShadow)
        c.drawRoundRect(tile, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawRoundRect(
            tile, 18f, 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                style = Paint.Style.STROKE
                strokeWidth = 5f
            },
        )
        // 迷你主体：与 PoopCanvas.SMOOTH 同一套几何（三层卷曲 + 表情）
        drawMiniPoop(c, 126f, 128f, 21f)

        val brandPaint = textPaint(layout.brandText.fontSizePx, INK, Typeface.create("sans-serif-black", Typeface.NORMAL))
        c.drawText(layout.brandText.text, layout.brandText.rect.left.toFloat(), baselineIn(layout.brandText.rect, brandPaint), brandPaint)
    }

    /** 抬头小图标：用记录器的形状轮廓（光滑三层卷曲）画一枚迷你主体。 */
    private fun drawMiniPoop(c: android.graphics.Canvas, cx: Float, cy: Float, r: Float) {
        // 这里不能直接调用 Compose DrawScope，所以用与 PoopCanvas.SMOOTH 相同的几何在原生画布上重画一次
        val tint = tintOf(ColorTone.BROWN.code)
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            style = Paint.Style.STROKE
            strokeWidth = r * 0.16f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint }
        listOf(Triple(0.42f, 1f, 0.44f), Triple(0f, 0.78f, 0.38f), Triple(-0.40f, 0.56f, 0.32f)).forEach { (dy, hw, hh) ->
            val oval = RectF(cx - r * hw, cy + r * dy - r * hh, cx + r * hw, cy + r * dy + r * hh)
            c.drawOval(oval, fill)
            c.drawOval(oval, outline)
        }
        val eye = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
        c.drawCircle(cx - r * 0.30f, cy - r * 0.14f, r * 0.09f, eye)
        c.drawCircle(cx + r * 0.30f, cy - r * 0.14f, r * 0.09f, eye)
        val smile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            style = Paint.Style.STROKE
            strokeWidth = r * 0.12f
            strokeCap = Paint.Cap.ROUND
        }
        c.drawArc(RectF(cx - r * 0.34f, cy - r * 0.12f, cx + r * 0.34f, cy + r * 0.40f), 25f, 130f, false, smile)
    }

    // ------------------------------------------------------------------ 白色主卡

    private fun drawCard(c: android.graphics.Canvas, layout: ShareCardLayout) {
        val card = layout.cardRect
        val rx = 64f
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D98B52"); alpha = 42 }
        c.drawRoundRect(
            RectF(card.left + 2f, card.top + 18f, card.right.toFloat(), card.bottom + 18f),
            rx, rx, shadow,
        )
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawRoundRect(
            RectF(card.left.toFloat(), card.top.toFloat(), card.right.toFloat(), card.bottom.toFloat()),
            rx, rx, fill,
        )
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F0D6BC")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        c.drawRoundRect(
            RectF(card.left.toFloat(), card.top.toFloat(), card.right.toFloat(), card.bottom.toFloat()),
            rx, rx, border,
        )

        // 日期
        val datePaint = textPaint(layout.dateText.fontSizePx, INK, Typeface.create("sans-serif-black", Typeface.NORMAL))
        c.drawText(
            layout.dateText.text,
            layout.dateText.rect.left.toFloat(),
            baselineIn(layout.dateText.rect, datePaint),
            datePaint,
        )

        // 上午 / 下午胶囊（与日期同行、靠右）
        val t = layout.timeRect
        val pill = RectF(t.left - 26f, t.top - 6f, t.right + 26f, t.bottom + 6f)
        c.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFE8D2") })
        val timePaint = textPaint(ShareCardLayouts.TIME_FONT_PX, DEEP, Typeface.create("sans-serif", Typeface.BOLD))
        timePaint.textAlign = Paint.Align.CENTER
        c.drawText(
            layout.timeOfDayText,
            (t.left + t.right) / 2f,
            baselineIn(t, timePaint),
            timePaint,
        )
    }

    // ------------------------------------------------------------------ 主体舞台

    private fun drawStage(c: android.graphics.Canvas, layout: ShareCardLayout) {
        val cx = (layout.subjectRect.left + layout.subjectRect.right) / 2f
        val cy = (layout.subjectRect.top + layout.subjectRect.bottom) / 2f
        val discR = layout.subjectRect.width * 0.44f

        val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF2E3") }
        c.drawCircle(cx, cy, discR, disc)

        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD9BE")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        c.drawCircle(cx, cy, discR, ring)

        // 内圈虚线环 + 12 颗交替装饰点（与记录器舞台同构）
        val dotted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD0AE")
            style = Paint.Style.STROKE
            strokeWidth = 4f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(2f, 22f), 0f)
            strokeCap = Paint.Cap.ROUND
        }
        c.drawCircle(cx, cy, discR - 38f, dotted)

        val dotRing = discR + 22f
        val yellow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = YELLOW }
        val orange = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ORANGE; alpha = 215 }
        repeat(12) { index ->
            val angle = Math.toRadians((index * 30 + 15).toDouble())
            val radius = if (index % 2 == 0) 8f else 4f
            val paint = if (index % 3 == 0) orange else yellow
            c.drawCircle(
                cx + (Math.cos(angle) * dotRing).toFloat(),
                cy + (Math.sin(angle) * dotRing).toFloat(),
                radius,
                paint,
            )
        }
    }

    // ------------------------------------------------------------------ 属性胶囊

    private fun drawChips(c: android.graphics.Canvas, layout: ShareCardLayout) {
        layout.fieldTexts.forEach { field ->
            val f = field.field ?: return@forEach
            if (f == ShareField.DATE) return@forEach
            val valueRect = field.rect
            val chipLeft = valueRect.left - 28f
            val chipTop = valueRect.top - 40f
            val chipRight = valueRect.right + 24f
            val chipBottom = chipTop + ShareCardLayouts.CHIP_HEIGHT

            val chip = RectF(chipLeft, chipTop, chipRight, chipBottom)
            c.drawRoundRect(chip, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF9F3") })
            c.drawRoundRect(
                chip, 28f, 28f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#F3DFC9")
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                },
            )

            // 小标题（形状 / 颜色 / 顺畅度 / 便后感受 / 场景）
            val label = field.label
            if (!label.isNullOrEmpty()) {
                val labelPaint = textPaint(ShareCardLayouts.FIELD_LABEL_FONT_PX, MUTED, Typeface.create("sans-serif", Typeface.BOLD))
                c.drawText(label, chipLeft + 28f, chipTop + 34f, labelPaint)
            }

            // 取值：超出宽度时自动缩小字号，保证不出胶囊
            val avail = valueRect.width.toFloat()
            val valuePaint = textPaint(field.fontSizePx, INK, Typeface.create("sans-serif", Typeface.BOLD))
            fitToWidth(field.text, valuePaint, avail, 34f)
            c.drawText(field.text, valueRect.left.toFloat(), baselineIn(valueRect, valuePaint), valuePaint)

            // 颜色胶囊补一个小色块，直观对应主体颜色
            if (f == ShareField.COLOR) {
                val swatch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tintOf(layout.tintCode) }
                val textWidth = valuePaint.measureText(field.text)
                val sx = valueRect.left + textWidth + 32f
                val sy = (valueRect.top + valueRect.bottom) / 2f
                c.drawCircle(sx, sy, 13f, swatch)
                c.drawCircle(
                    sx, sy, 13f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = INK
                        alpha = 56
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                    },
                )
            }
        }
    }

    // ------------------------------------------------------------------ 备注面板

    private fun drawNote(c: android.graphics.Canvas, layout: ShareCardLayout) {
        if (layout.noteLines.isEmpty()) return
        val nr = layout.noteRect
        val panel = RectF(nr.left - 28f, nr.top - 42f, nr.right + 28f, nr.bottom + 16f)
        c.drawRoundRect(panel, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF3D6") })
        val labelPaint = textPaint(32f, DEEP, Typeface.create("sans-serif", Typeface.BOLD))
        c.drawText("备注", panel.left + 26f, panel.top + 40f, labelPaint)

        val avail = nr.width - 56f
        val linePaint = textPaint(layout.noteFontSizePx, Color.parseColor("#3A2A1E"), Typeface.create("sans-serif", Typeface.NORMAL))
        layout.noteLines.forEachIndexed { index, line ->
            val rowTop = nr.top + index * ShareCardLayouts.NOTE_LINE_HEIGHT
            val row = CardRect(nr.left + 26, rowTop.toInt(), nr.right - 30, (rowTop + ShareCardLayouts.NOTE_LINE_HEIGHT).toInt())
            fitToWidth(line, linePaint, avail, 26f)
            c.drawText(line, row.left.toFloat(), baselineIn(row, linePaint), linePaint)
        }
    }

    // ------------------------------------------------------------------ 页脚

    private fun drawFooter(c: android.graphics.Canvas, layout: ShareCardLayout) {
        val tag = layout.taglineText
        val tagPaint = textPaint(tag.fontSizePx, INK, Typeface.create("sans-serif-black", Typeface.NORMAL))
        tagPaint.textAlign = Paint.Align.CENTER
        c.drawText(tag.text, layout.widthPx / 2f, baselineIn(tag.rect, tagPaint), tagPaint)

        val dis = layout.disclaimerText
        val disPaint = textPaint(dis.fontSizePx, MUTED, Typeface.create("sans-serif", Typeface.NORMAL))
        disPaint.textAlign = Paint.Align.CENTER
        c.drawText(dis.text, layout.widthPx / 2f, baselineIn(dis.rect, disPaint), disPaint)
    }

    // ------------------------------------------------------------------ 工具

    private fun textPaint(sizePx: Float, color: Int, typeface: Typeface): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color
            this.typeface = typeface
        }

    /** 以矩形垂直居中计算基线。 */
    private fun baselineIn(rect: CardRect, paint: Paint): Float {
        val fm = paint.fontMetrics
        return rect.top + rect.height / 2f - (fm.ascent + fm.descent) / 2f
    }

    /** 文本超出可用宽度时逐级缩小字号（下限 [minSize]）。 */
    private fun fitToWidth(text: String, paint: Paint, maxWidth: Float, minSize: Float) {
        while (paint.measureText(text) > maxWidth && paint.textSize > minSize) {
            paint.textSize -= 2f
        }
    }

    private fun drawSparkle(c: android.graphics.Canvas, cx: Float, cy: Float, r: Float, color: Int, alpha: Int) {
        val path = Path()
        val inner = r * 0.32f
        repeat(8) { index ->
            val angle = Math.toRadians((-90 + index * 45).toDouble())
            val distance = if (index % 2 == 0) r else inner
            val x = cx + (Math.cos(angle) * distance).toFloat()
            val y = cy + (Math.sin(angle) * distance).toFloat()
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.alpha = alpha })
    }

    companion object {
        const val DIR_NAME: String = "share-card"
        const val MIME_PNG: String = "image/png"

        private val INK: Int = Color.parseColor("#221812")
        private val MUTED: Int = Color.parseColor("#7A6759")
        private val ORANGE: Int = Color.parseColor("#F2681F")
        private val DEEP: Int = Color.parseColor("#C9531A")
        private val YELLOW: Int = Color.parseColor("#FFC94A")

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