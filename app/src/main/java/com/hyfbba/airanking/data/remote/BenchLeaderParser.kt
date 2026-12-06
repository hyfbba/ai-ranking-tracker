package com.hyfbba.airanking.data.remote

import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.Vendor

/**
 * BenchLeader（benchleader.com，LMArena 镜像站）服务端渲染表格解析。
 * 纯 Kotlin，无 Android 依赖，可单元测试。
 * 表格列：排名 | 模型（含 logo + 努力度徽章） | 评分 | 指数 | 日期 | 价格。
 */
object BenchLeaderParser {

    data class ParseResult(val entries: List<BoardEntry>, val resultDate: String?)

    private val rowRegex = Regex("<tr[^>]*>(.*?)</tr>", RegexOption.DOT_MATCHES_ALL)
    private val cellRegex = Regex("<td[^>]*>(.*?)</td>", RegexOption.DOT_MATCHES_ALL)
    private val nameRegex = Regex("<span[^>]*>([^<]+)</span>")
    private val effortRegex = Regex("class=\"effort[^\"]*\"[^>]*>([^<]+)<")
    private val logoRegex = Regex("/logos/([a-z0-9-]+)\\.(?:svg|png)")
    private val dateRegex = Regex("(\\d{4}-\\d{2}-\\d{2})")
    private val priceRegex = Regex("\\$([0-9]+(?:\\.[0-9]+)?)")
    private val tagRegex = Regex("<[^>]+>")

    /** BenchLeader logo 文件名 → 厂商名。 */
    private val logoVendor = mapOf(
        "google" to "Google",
        "meta" to "Meta",
        "anthropic" to "Anthropic",
        "openai" to "OpenAI",
        "moonshot" to "Moonshot AI",
        "xai" to "xAI",
        "alibaba" to "Alibaba",
        "qwen" to "Alibaba",
        "deepseek" to "DeepSeek",
        "zhipu" to "Zhipu AI",
        "bytedance" to "ByteDance",
        "baidu" to "Baidu",
        "minimax" to "MiniMax",
        "xiaomi" to "Xiaomi",
        "stepfun" to "StepFun",
        "meituan" to "Meituan",
        "iflytek" to "iFlytek",
        "tencent" to "Tencent",
        "microsoft" to "Microsoft",
        "mistral" to "Mistral AI",
        "cohere" to "Cohere",
    )

    fun parse(html: String): ParseResult {
        val entries = mutableListOf<BoardEntry>()
        var resultDate: String? = null
        for (row in rowRegex.findAll(html)) {
            val cells = cellRegex.findAll(row.groupValues[1]).map { it.groupValues[1] }.toList()
            if (cells.size < 3) continue
            val rankText = tagRegex.replace(cells[0], "").trim()
            val rank = rankText.toIntOrNull() ?: continue
            val modelHtml = cells[1]
            val name = nameRegex.find(modelHtml)?.groupValues?.get(1)?.trim() ?: continue
            val effort = effortRegex.find(modelHtml)?.groupValues?.get(1)?.trim()
            val logo = logoRegex.find(modelHtml)?.groupValues?.get(1)
            val vendor = logo?.let { logoVendor[it] } ?: Vendor.classify(name, logo)
            val score = tagRegex.replace(cells[2], "").trim().toDoubleOrNull() ?: continue
            val index = cells.getOrNull(3)?.let { tagRegex.replace(it, "").trim() }?.toDoubleOrNull()
            val dateCell = cells.getOrNull(4)
            val date = dateCell?.let { dateRegex.find(it)?.groupValues?.get(1) }
            if (resultDate == null) resultDate = date
            val price = cells.getOrNull(5)?.let { priceRegex.find(it)?.groupValues?.get(1)?.toDoubleOrNull() }
            entries += BoardEntry(
                rank = rank, name = name, vendor = vendor, score = score,
                index = index, priceUsdPerM = price, effort = effort,
                url = "https://benchleader.com/models/${name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}",
            )
        }
        return ParseResult(entries.sortedBy { it.rank }, resultDate)
    }
}
