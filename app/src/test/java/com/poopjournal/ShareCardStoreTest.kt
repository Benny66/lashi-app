package com.poopjournal

import com.poopjournal.data.ShareCardStore
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** pupu-ui-presence：分享竖图保存的纯逻辑（文件名、目录、结果枚举；MediaStore 交互走真机验收）。 */
class ShareCardStoreTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")
    private val utc = ZoneId.of("UTC")

    private fun millis(y: Int, m: Int, d: Int, h: Int, min: Int, zone: ZoneId): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun fileNameUsesLocalZoneWithDashSeparatedDateTime() {
        val t = millis(2026, 12, 22, 22, 58, shanghai)
        assertEquals("便便日记-20261222-2258.png", ShareCardStore.fileName(t, shanghai))
        // 同一时刻在 UTC 时区按当地时间命名（14:58）
        assertEquals("便便日记-20261222-1458.png", ShareCardStore.fileName(t, utc))
    }

    @Test
    fun fileNamePadsSingleDigitsAndHandlesMidnight() {
        val t = millis(2026, 1, 5, 0, 5, shanghai)
        assertEquals("便便日记-20260105-0005.png", ShareCardStore.fileName(t, shanghai))
        val t2 = millis(2026, 12, 31, 23, 59, shanghai)
        assertEquals("便便日记-20261231-2359.png", ShareCardStore.fileName(t2, shanghai))
    }

    @Test
    fun galleryDirAndMimeAreFixed() {
        assertEquals("Pictures/便便日记", ShareCardStore.RELATIVE_DIR)
        assertEquals("image/png", ShareCardStore.MIME_PNG)
    }

    @Test
    fun saveOutcomeHasThreeStates() {
        assertEquals(
            listOf("SAVED_GALLERY", "NEEDS_SAF", "FAILED"),
            ShareCardStore.SaveOutcome.entries.map { it.name },
        )
    }
}