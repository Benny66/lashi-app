package com.poopjournal

import com.poopjournal.domain.ColorTone
import com.poopjournal.domain.Ease
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.Scene
import com.poopjournal.domain.Shape
import com.poopjournal.domain.ShareCardDefaults
import com.poopjournal.domain.ShareCardLayouts
import com.poopjournal.domain.ShareField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ShareCardLayoutTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun at(hour: Int, minute: Int): Long =
        LocalDateTime.of(2024, 5, 14, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private val record = testRecord(
        occurredAt = at(9, 30),
        shape = Shape.SMOOTH,
        color = ColorTone.DARK_BROWN,
        ease = Ease.EFFORTFUL,
        feeling = Feeling.SATISFIED,
        scene = Scene.HOME,
        note = "第一行\n第二行\n第三行\n第四行",
    )

    @Test
    fun canvasIs1080By1920WithSafeArea() {
        val layout = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        assertEquals(1080, layout.widthPx)
        assertEquals(1920, layout.heightPx)
        assertEquals(96, layout.safeRect.left)
        assertEquals(96, layout.safeRect.top)
        assertEquals(1080 - 96, layout.safeRect.right)
        assertEquals(1920 - 96, layout.safeRect.bottom)
        assertTrue(layout.safeRect.width > 0 && layout.safeRect.height > 0)
    }

    @Test
    fun visibleFieldsFollowSpec() {
        val layout = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        assertEquals(ShareCardDefaults.defaultVisibleFields(), layout.visibleFields)
        assertFalse(layout.visibleFields.contains(ShareField.NOTE))
        assertFalse(layout.visibleFields.contains(ShareField.SCENE_CUSTOM))
        assertTrue(layout.visibleFields.contains(ShareField.DATE))
    }

    @Test
    fun timeOfDayIsMorningOrAfternoonOnly() {
        val morning = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        assertEquals("上午", morning.timeOfDayText)
        val afternoon = ShareCardLayouts.layout(record.copy(occurredAt = at(15, 0)), ShareCardDefaults.default(), zone)
        assertEquals("下午", afternoon.timeOfDayText)
        listOf(morning, afternoon).forEach { layout ->
            assertFalse(layout.allTexts.any { it.contains("09:30") || it.contains("15:00") })
        }
    }

    @Test
    fun noteIsHiddenByDefaultAndCappedAtThreeLinesWhenShown() {
        val hidden = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        assertTrue(hidden.noteLines.isEmpty())

        val shown = ShareCardLayouts.layout(
            record,
            ShareCardDefaults.default().with(ShareField.NOTE, true),
            zone,
        )
        assertEquals(3, shown.noteLines.size)
        assertEquals(listOf("第一行", "第二行", "第三行"), shown.noteLines)
        assertFalse(shown.allTexts.any { it.contains("第四行") })
    }

    @Test
    fun textsStayInsideSafeArea() {
        val layout = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        assertTrue(layout.dateText.rect.inside(layout.safeRect))
        assertTrue(layout.timeRect.inside(layout.safeRect))
        assertTrue(layout.noteRect.inside(layout.safeRect))
        assertTrue(layout.subjectRect.width > 0)
        layout.fieldTexts.forEach { field ->
            assertTrue("字段越界：${field.text}", field.rect.inside(layout.safeRect))
            assertTrue(field.fontSizePx > 0f)
        }
    }

    @Test
    fun cardDrawsNoQrCodeOrLink() {
        val layout = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        assertFalse(layout.drawsQrCode)
        assertFalse(layout.drawsLink)
        layout.allTexts.forEach { text ->
            assertFalse(text.contains("http"))
            assertFalse(text.contains("二维码"))
            assertFalse(text.contains("活动"))
        }
    }

    @Test
    fun fieldsTakeValuesFromSharePolicy() {
        val layout = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        val texts = layout.fieldTexts.map { it.text }
        assertEquals(listOf("2024-05-14", "光滑", "深棕", "费力", "满足正常", "家里"), texts)
    }

    @Test
    fun subjectCarriesShapeAndTintCodes() {
        val layout = ShareCardLayouts.layout(record, ShareCardDefaults.default(), zone)
        assertEquals(4, layout.shapeCode)
        assertEquals("DARK_BROWN", layout.tintCode)
    }

    @Test
    fun customSceneNameOnlyAppearsWhenChecked() {
        val other = record.copy(scene = Scene.OTHER, sceneCustom = "外婆家")
        val hidden = ShareCardLayouts.layout(other, ShareCardDefaults.default(), zone)
        assertFalse(hidden.allTexts.any { it.contains("外婆家") })
        val shown = ShareCardLayouts.layout(
            other,
            ShareCardDefaults.default().with(ShareField.SCENE_CUSTOM, true),
            zone,
        )
        assertTrue(shown.allTexts.any { it.contains("外婆家") })
    }
}
