package com.hyfbba.airanking.data

import kotlin.math.sqrt

/**
 * 纯数据逻辑：无 Android 依赖，可单元测试。
 * 覆盖：排名变化计算、变化日报、排名预测（最小二乘外推）、性价比、家族谱系、周报文本。
 */
object Analytics {

    /** 与上一快照对比，逐项算出排名/分数变化；首次出现标 NEW。 */
    fun computeDeltas(prev: BoardSnapshot?, curr: BoardSnapshot): List<EntryDelta> {
        val prevMap = prev?.entries?.associateBy { it.key }.orEmpty()
        return curr.entries.map { entry ->
            val old = prevMap[entry.key]
            if (old == null) {
                EntryDelta(entry, null, null, true)
            } else {
                EntryDelta(entry, old.rank - entry.rank, entry.score - old.score, false)
            }
        }
    }

    data class Digest(
        val board: BoardId,
        val date: String,
        val rises: List<EntryDelta>,
        val falls: List<EntryDelta>,
        val newEntries: List<BoardEntry>,
        val newTop10: List<BoardEntry>,
        val droppedTop10: List<BoardEntry>,
        val biggestRise: EntryDelta?,
        val biggestFall: EntryDelta?,
    )

    /** 变化日报：谁升了、谁降了、谁新进榜、谁掉出前十。 */
    fun buildDigest(board: BoardId, prev: BoardSnapshot?, curr: BoardSnapshot): Digest {
        val deltas = computeDeltas(prev, curr)
        val prevTop10 = prev?.entries?.filter { it.rank <= 10 }?.map { it.key }?.toSet().orEmpty()
        val currTop10 = curr.entries.filter { it.rank <= 10 }.map { it.key }.toSet()
        val rises = deltas.filter { (it.rankDelta ?: 0) > 0 }.sortedByDescending { it.rankDelta }
        val falls = deltas.filter { (it.rankDelta ?: 0) < 0 }.sortedBy { it.rankDelta }
        val newEntries = deltas.filter { it.isNew }.map { it.entry }
        val newTop10 = curr.entries.filter { it.rank <= 10 && it.key !in prevTop10 }
        val droppedTop10 = prev?.entries?.filter { it.rank <= 10 && it.key !in currTop10 }.orEmpty()
        return Digest(
            board = board,
            date = curr.resultDate ?: "",
            rises = rises,
            falls = falls,
            newEntries = newEntries,
            newTop10 = newTop10,
            droppedTop10 = droppedTop10,
            biggestRise = rises.firstOrNull(),
            biggestFall = falls.firstOrNull(),
        )
    }

    data class TrendPrediction(val predictedScore: Double, val confidence: Double)

    /**
     * 最小二乘线性外推：用近 30 天分数走势预测目标日的分数。
     * 要求至少 3 个点；置信度由残差相对波动幅度决定（0.30–0.95）。
     */
    fun predictScore(points: List<Pair<Long, Double>>, targetTimeMs: Long): TrendPrediction? {
        if (points.size < 3) return null
        val sorted = points.sortedBy { it.first }
        val t0 = sorted.first().first.toDouble()
        val xs = sorted.map { (it.first - t0) / 86_400_000.0 }
        val ys = sorted.map { it.second }
        val n = xs.size
        val meanX = xs.average()
        val meanY = ys.average()
        var sxx = 0.0
        var sxy = 0.0
        for (i in xs.indices) {
            val dx = xs[i] - meanX
            sxx += dx * dx
            sxy += dx * (ys[i] - meanY)
        }
        if (sxx == 0.0) return null
        val slope = sxy / sxx
        val intercept = meanY - slope * meanX
        val targetX = (targetTimeMs - t0) / 86_400_000.0
        val predicted = slope * targetX + intercept
        var ssRes = 0.0
        for (i in xs.indices) {
            val r = ys[i] - (slope * xs[i] + intercept)
            ssRes += r * r
        }
        val rmse = sqrt(ssRes / n)
        val range = (ys.maxOrNull() ?: 0.0) - (ys.minOrNull() ?: 0.0)
        val confidence = if (range <= 0.0) {
            0.5
        } else {
            (0.95 - (rmse / range).coerceIn(0.0, 0.45)).coerceIn(0.30, 0.95)
        }
        return TrendPrediction(predicted, confidence)
    }

    data class PredictedEntry(
        val key: String,
        val name: String,
        val vendor: String,
        val currentRank: Int,
        val currentScore: Double,
        val predictedScore: Double,
        val predictedRank: Int,
        val confidence: Double,
        val hasTrend: Boolean,
    )

    /** 预测下周前十：对当前前十模型逐个外推分数，再按预测分数重排。 */
    fun predictTop10(
        current: List<BoardEntry>,
        history: Map<String, List<Pair<Long, Double>>>,
        targetTimeMs: Long,
    ): List<PredictedEntry> {
        val predicted = current.map { entry ->
            val points = history[entry.key].orEmpty()
            val p = predictScore(points, targetTimeMs)
            PredictedEntry(
                key = entry.key,
                name = entry.name,
                vendor = entry.vendor,
                currentRank = entry.rank,
                currentScore = entry.score,
                predictedScore = p?.predictedScore ?: entry.score,
                predictedRank = entry.rank,
                confidence = p?.confidence ?: 0.5,
                hasTrend = p != null,
            )
        }.sortedByDescending { it.predictedScore }
        return predicted.mapIndexed { i, p -> p.copy(predictedRank = i + 1) }
    }

    /** 性价比 = 分数 / 每百万 token 价格（美元）。无价格返回 null。 */
    fun valueScore(entry: BoardEntry): Double? {
        val price = entry.priceUsdPerM ?: return null
        if (price <= 0.0) return null
        return entry.score / price
    }

    /** 模型家族谱系（版本换代关系，静态知识）。 */
    data class FamilyLine(val family: String, val vendor: String, val versions: List<String>)

    fun families(): List<FamilyLine> = listOf(
        FamilyLine("GPT", "OpenAI", listOf("GPT-5", "GPT-5.5", "GPT-5.6", "GPT-6", "GPT-6.1", "GPT-6.2")),
        FamilyLine("Claude", "Anthropic", listOf("Claude 4", "Claude 4.5", "Claude 4.6", "Claude 4.7", "Claude 4.8", "Claude 5", "Claude 5.1", "Claude 5.2", "Claude 5.5")),
        FamilyLine("Gemini", "Google", listOf("Gemini 3", "Gemini 3.1", "Gemini 3.5", "Gemini 3.6", "Gemini 3.7", "Gemini 3.8", "Gemini 4")),
        FamilyLine("Muse", "Meta", listOf("Muse Spark", "Muse Spark 1.1", "Muse Spark 1.2", "Muse Spark 1.3", "Muse Wonder")),
        FamilyLine("Qwen", "Alibaba", listOf("Qwen3", "Qwen3.5", "Qwen3.7", "Qwen3.8", "Qwen4")),
        FamilyLine("Kimi", "Moonshot AI", listOf("Kimi K3", "Kimi K3.1")),
        FamilyLine("DeepSeek", "DeepSeek", listOf("DeepSeek V4", "DeepSeek V4.1")),
        FamilyLine("GLM", "Zhipu AI", listOf("GLM-4", "GLM-5", "GLM-5.2", "GLM-5.3")),
        FamilyLine("Grok", "xAI", listOf("Grok 4", "Grok 4.1", "Grok 4.5", "Grok 4.7", "Grok 4.20")),
    )

    /** 榜单周报解读：模板化中文总结，数据缺失时自动降级。 */
    fun weeklySummary(digests: List<Digest>): String {
        val sb = StringBuilder()
        val allRises = digests.flatMap { it.rises }
        val allFalls = digests.flatMap { it.falls }
        val allNewTop10 = digests.flatMap { it.newTop10 }
        val allDropped = digests.flatMap { it.droppedTop10 }
        if (allRises.isEmpty() && allFalls.isEmpty() && allNewTop10.isEmpty()) {
            return "本周各榜排名相对稳定，没有出现大幅变动，头部格局保持不变。"
        }
        val winner = allRises.maxByOrNull { it.rankDelta ?: 0 }
        val loser = allFalls.minByOrNull { it.rankDelta ?: 0 }
        if (winner != null) {
            sb.append("本周最大赢家是 ${winner.entry.name}，上升 ${winner.rankDelta} 名")
            sb.append("（第 ${winner.entry.rank - (winner.rankDelta ?: 0)} 名 → 第 ${winner.entry.rank} 名）。")
        }
        if (loser != null) {
            sb.append("最大输家是 ${loser.entry.name}，下降 ${-(loser.rankDelta ?: 0)} 名")
            sb.append("（第 ${loser.entry.rank - (loser.rankDelta ?: 0)} 名 → 第 ${loser.entry.rank} 名）。")
        }
        if (allNewTop10.isNotEmpty()) {
            sb.append("新进前十：${allNewTop10.joinToString("、") { it.name }}。")
        }
        if (allDropped.isNotEmpty()) {
            sb.append("跌出前十：${allDropped.joinToString("、") { it.name }}。")
        }
        sb.append("整体来看，头部竞争依然激烈，新模型的上榜速度值得关注。")
        return sb.toString()
    }
}
