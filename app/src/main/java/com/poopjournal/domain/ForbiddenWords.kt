package com.poopjournal.domain

/** 违禁词命中项。 */
data class WordHit(
    val word: String,
    val text: String,
)

/**
 * 违禁词表（design.md D11）+ 句级白名单。
 *
 * 白名单是**整句豁免**（不是子串豁免）：免责声明整句、异常颜色中性提示整句、
 * `Feeling.SATISFIED` 的选项标签「满足正常」。整句等价（trim 后完全相等）才豁免。
 */
object ForbiddenWords {

    /** 违禁词表（逐字，顺序即表序）。 */
    val WORDS: List<String> = listOf(
        "治疗",
        "根治",
        "治好",
        "痊愈",
        "确诊",
        "诊断",
        "血便",
        "疗效",
        "最有效",
        "第一",
        "顶级",
        "国家级",
        "正常率",
        "异常率",
        "正常便",
        "异常便",
        "用药",
    )

    /** 句级白名单（整句豁免）。 */
    val WHITELIST: List<String> = listOf(
        Copy.DISCLAIMER,
        Copy.COLOR_NOTICE,
        Feeling.SATISFIED.label,
    )

    /** 单条文案扫描（白名单整句跳过）。 */
    fun scanText(text: String): List<WordHit> {
        val trimmed = text.trim()
        if (trimmed in WHITELIST) return emptyList()
        return WORDS.filter { trimmed.contains(it) }.map { WordHit(it, text) }
    }

    /** 批量扫描，返回全部命中。 */
    fun scan(texts: List<String>): List<WordHit> = texts.flatMap { scanText(it) }

    /** 批量扫描命中总数。 */
    fun hitCount(texts: List<String>): Int = scan(texts).size
}
