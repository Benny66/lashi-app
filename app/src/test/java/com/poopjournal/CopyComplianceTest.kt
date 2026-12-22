package com.poopjournal

import com.poopjournal.domain.Copy
import com.poopjournal.domain.Feeling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CopyComplianceTest {

    private fun stringsXml(): File {
        val relative = "src/main/res/values/strings.xml"
        val candidates = listOf(
            File(relative),
            File("app/$relative"),
            File("../app/$relative"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("找不到 strings.xml，cwd=${File("").absolutePath}")
    }

    private fun parseStrings(file: File): Map<String, String> {
        val text = file.readText()
        val regex = Regex("<string name=\"([^\"]+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        return regex.findAll(text).associate { match ->
            match.groupValues[1] to match.groupValues[2].trim()
        }
    }

    @Test
    fun fixedCopyIsVerbatimAppendixB8() {
        assertEquals("拉完记一笔，只要 3 下", Copy.HOME_EMPTY)
        assertEquals("今天是什么形状？", Copy.GUIDE_SHAPE)
        assertEquals("什么颜色？", Copy.GUIDE_COLOR)
        assertEquals("拉得顺不顺？", Copy.GUIDE_EASE)
        assertEquals("拉完什么感觉？（可后补）", Copy.GUIDE_FEELING)
        assertEquals("点一下气泡，它会变样", Copy.PLACEHOLDER_UNSELECTED)
        assertEquals("拉完了", Copy.SAVE_IDLE)
        assertEquals("保存中…", Copy.SAVE_SAVING)
        assertEquals("记下了", Copy.SAVE_SUCCESS)
        assertEquals("上次的没记完，继续？", Copy.DRAFT_PROMPT)
        assertEquals("继续", Copy.DRAFT_CONTINUE)
        assertEquals("丢弃", Copy.DRAFT_DISCARD)
        assertEquals("刚刚记过一笔，还要再记一条吗？", Copy.DUPLICATE_PROMPT)
        assertEquals("再记一笔", Copy.DUPLICATE_ANOTHER)
        assertEquals("改上一条", Copy.DUPLICATE_EDIT_LAST)
        assertEquals("取消", Copy.DUPLICATE_CANCEL)
        assertEquals(
            "这个颜色建议留意。偶尔一次可能和饮食有关；若持续出现，建议咨询医生。",
            Copy.COLOR_NOTICE,
        )
        assertEquals("蹲了 10 分钟以上，起来活动一下更好。", Copy.LONG_SIT_HINT)
        assertEquals(
            "本应用仅用于个人记录，不提供诊断或治疗建议。身体不适请及时就医。",
            Copy.DISCLAIMER,
        )
        assertEquals("还没有足够的数据", Copy.STATS_EMPTY)
        assertEquals("样本较少，仅作参考", Copy.SAMPLE_TOO_SMALL)
    }

    @Test
    fun supplementaryCopyIsNeutral() {
        assertEquals("今天还没记", Copy.TODAY_NOT_RECORDED)
        assertEquals("还差：", Copy.MISSING_PREFIX)
        assertEquals("不能晚于现在", Copy.TIME_AFTER_NOW)
        assertEquals("最多 200 字", Copy.NOTE_TOO_LONG)
        assertEquals("写个地方名，最多 10 个字", Copy.SCENE_CUSTOM_HINT)
        assertEquals("导出未完成", Copy.EXPORT_INCOMPLETE)
        assertEquals("已简化动画，可在设置中切换列表模式", Copy.MOTION_REDUCED_HINT)
        assertEquals("未记录场景", Copy.UNRECORDED_SCENE)
        assertEquals("数据无法读取", Copy.DATA_UNREADABLE)
    }

    @Test
    fun composedCopyMatchesSpec() {
        assertEquals("拉完了 · 还差 颜色、顺畅度", Copy.saveIncomplete(listOf("颜色", "顺畅度")))
        assertEquals("拉完了", Copy.saveIncomplete(emptyList()))
        assertEquals("还差：颜色、顺畅度", Copy.missing(listOf("颜色", "顺畅度")))
        assertEquals("已填 8 条", Copy.filledCount(8))
    }

    @Test
    fun feelingLinesAreFixed() {
        assertEquals("爽～", Copy.feelingLine(Feeling.RELIEVED))
        assertEquals("轻松了", Copy.feelingLine(Feeling.SATISFIED))
        assertEquals("没事发生", Copy.feelingLine(Feeling.NEUTRAL))
        assertEquals("还没完…", Copy.feelingLine(Feeling.INCOMPLETE))
        assertEquals("不太舒服", Copy.feelingLine(Feeling.UNWELL))
    }

    @Test
    fun stringsXmlMatchesCopyKtWordForWord() {
        val parsed = parseStrings(stringsXml())
        Copy.STRING_RESOURCES.forEach { (name, value) ->
            assertTrue("strings.xml 缺少 $name", parsed.containsKey(name))
            assertEquals("strings.xml 的 $name 与 Copy.kt 不一致", value, parsed[name])
        }
        val extra = parsed.keys - Copy.STRING_RESOURCES.keys
        assertTrue("strings.xml 存在未登记条目：$extra", extra.isEmpty())
    }

    @Test
    fun disclaimerAndColorNoticeArePresentVerbatimInStringsXml() {
        val parsed = parseStrings(stringsXml())
        assertEquals("本应用仅用于个人记录，不提供诊断或治疗建议。身体不适请及时就医。", parsed["disclaimer"])
        assertEquals(
            "这个颜色建议留意。偶尔一次可能和饮食有关；若持续出现，建议咨询医生。",
            parsed["color_notice"],
        )
    }

    @Test
    fun byKeyResolvesEveryKey() {
        assertEquals(Copy.STATS_EMPTY, Copy.byKey(Copy.KEY_STATS_EMPTY))
        assertEquals(Copy.TODAY_NOT_RECORDED, Copy.byKey(Copy.KEY_TODAY_NOT_RECORDED))
        assertEquals(Copy.SAMPLE_TOO_SMALL, Copy.byKey(Copy.KEY_SAMPLE_TOO_SMALL))
        assertEquals(Copy.COLOR_NOTICE, Copy.byKey(Copy.KEY_COLOR_NOTICE))
        assertEquals(Copy.DISCLAIMER, Copy.byKey("disclaimer"))
        assertEquals(Feeling.entries.size, Feeling.entries.map { Copy.byKey(Copy.feelingLineKey(it)) }.filterNotNull().size)
    }

    @Test
    fun everyCopyEntryIsNonBlank() {
        Copy.STRING_RESOURCES.forEach { (name, value) ->
            assertTrue("$name 为空", value.isNotBlank())
        }
        assertTrue(Copy.allTexts.isNotEmpty())
    }
}
