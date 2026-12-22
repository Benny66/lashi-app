package com.poopjournal

import com.poopjournal.domain.Copy
import com.poopjournal.domain.Feeling
import com.poopjournal.domain.ForbiddenWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForbiddenWordsTest {

    @Test
    fun forbiddenWordTableMatchesDesign() {
        assertEquals(
            listOf(
                "治疗", "根治", "治好", "痊愈", "确诊", "诊断", "血便", "疗效",
                "最有效", "第一", "顶级", "国家级", "正常率", "异常率", "正常便", "异常便", "用药",
            ),
            ForbiddenWords.WORDS,
        )
        assertEquals(17, ForbiddenWords.WORDS.size)
    }

    @Test
    fun whitelistContainsDisclaimerColorNoticeAndSatisfiedLabel() {
        assertTrue(ForbiddenWords.WHITELIST.contains(Copy.DISCLAIMER))
        assertTrue(ForbiddenWords.WHITELIST.contains(Copy.COLOR_NOTICE))
        assertTrue(ForbiddenWords.WHITELIST.contains(Feeling.SATISFIED.label))
    }

    @Test
    fun whitelistSentencesProduceZeroHits() {
        val hits = ForbiddenWords.scan(listOf(Copy.DISCLAIMER, Copy.COLOR_NOTICE, Feeling.SATISFIED.label))
        assertEquals(emptyList<Any>(), hits)
        assertEquals(0, ForbiddenWords.hitCount(listOf(Copy.DISCLAIMER, Copy.COLOR_NOTICE, Feeling.SATISFIED.label)))
    }

    @Test
    fun whitelistIsWholeSentenceNotSubstring() {
        // 白名单是整句豁免：拼进别的句子就不再豁免
        val injected = "这个颜色说明你有血便，可以根治"
        val hits = ForbiddenWords.scanText(injected)
        assertTrue(hits.size >= 2)
        assertTrue(hits.any { it.word == "血便" })
        assertTrue(hits.any { it.word == "根治" })
        assertEquals(injected, hits.first().text)
    }

    @Test
    fun sloganWithDisclaimerPrefixPlusExtraTextIsNotExempt() {
        val sneaky = Copy.DISCLAIMER + "坚持服用可痊愈"
        val hits = ForbiddenWords.scanText(sneaky)
        assertTrue(hits.any { it.word == "痊愈" })
    }

    @Test
    fun injectedSentenceHasAtLeastTwoHits() {
        val hits = ForbiddenWords.scanText("这个颜色说明你有血便，可以根治")
        assertTrue("命中数应 >= 2，实际 ${hits.size}", hits.size >= 2)
    }

    @Test
    fun allFixedCopyProducesZeroHits() {
        val hits = ForbiddenWords.scan(Copy.allTexts)
        assertEquals("命中：${hits.map { "${it.word}@${it.text}" }}", 0, hits.size)
    }

    @Test
    fun everyForbiddenWordIsDetectedOnItsOwn() {
        ForbiddenWords.WORDS.forEach { word ->
            val hits = ForbiddenWords.scanText("这里出现了$word")
            assertEquals("未检出 $word", 1, hits.size)
            assertEquals(word, hits.first().word)
        }
    }

    @Test
    fun diagnosticNamingIsCaught() {
        assertTrue(ForbiddenWords.scanText("本月正常率 80%").any { it.word == "正常率" })
        assertTrue(ForbiddenWords.scanText("异常率统计").any { it.word == "异常率" })
        assertTrue(ForbiddenWords.scanText("推荐用药").any { it.word == "用药" })
        assertTrue(ForbiddenWords.scanText("顶级方案").any { it.word == "顶级" })
    }
}
