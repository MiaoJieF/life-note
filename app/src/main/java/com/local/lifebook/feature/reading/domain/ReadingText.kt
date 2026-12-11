package com.local.lifebook.feature.reading.domain

/**
 * 原文清洗：只做最小处理——统一换行、去掉首尾空行、去掉行尾多余空格。
 * 不修改正文内容、不做摘要、不翻译。
 */
object ExcerptTextSanitizer {

    /** 单条原文上限，超出时提示用户分段 */
    const val MAX_LENGTH = 20_000

    fun clean(raw: String): String {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.lines().map { it.trimEnd() }
        val first = lines.indexOfFirst { it.isNotBlank() }
        if (first < 0) return ""
        val last = lines.indexOfLast { it.isNotBlank() }
        return lines.subList(first, last + 1).joinToString("\n")
    }

    fun isTooLong(raw: String): Boolean = raw.replace("\r\n", "\n").length > MAX_LENGTH
}

/**
 * 检索词处理。
 *
 * FTS4 的 unicode61 分词器不会切分中文，整段中文会成为一个 token，
 * 因此含中文的查询直接用 LIKE 子串匹配；纯英文/数字走 FTS 前缀检索。
 */
object ExcerptSearch {

    private val cjkRegex = Regex("[\\u3400-\\u9FFF\\uF900-\\uFAFF]")

    /** 返回 FTS MATCH 表达式；含中文或为空时返回 null，表示改用 LIKE */
    fun toFtsQuery(raw: String): String? {
        val tokens = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        if (tokens.any { cjkRegex.containsMatchIn(it) }) return null
        return tokens.joinToString(" AND ") { token ->
            "\"" + token.replace("\"", "\"\"") + "\"*"
        }
    }

    /** 转义 LIKE 通配符，配合 SQL 里的 ESCAPE '\' 使用 */
    fun likePattern(raw: String): String = raw.trim()
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")
}

/** 关键词高亮区间，供 Compose AnnotatedString 使用 */
object HighlightRanges {

    fun find(text: String, query: String): List<IntRange> {
        val keyword = query.trim()
        if (keyword.isEmpty() || text.isEmpty()) return emptyList()
        val result = mutableListOf<IntRange>()
        var cursor = 0
        while (cursor <= text.length - keyword.length) {
            val index = text.indexOf(keyword, cursor, ignoreCase = true)
            if (index < 0) break
            result += index until index + keyword.length
            cursor = index + keyword.length
        }
        return result
    }
}
