package com.hyfbba.airanking.data

import kotlinx.serialization.Serializable

/** 榜单标识。显示名走字符串资源（中英文两套），这里只保留键。 */
enum class BoardId(val key: String, val relayFile: String) {
    TEXT("text", "text-latest.json"),
    AGENT("agent", "agent-latest.json"),
    WEBDEV("webdev", "webdev-latest.json"),
    VISION("vision", "vision-latest.json"),
    SEARCH("search", "search-latest.json"),
    SUPERCLUE("superclue", "superclue-latest.json"),
    OPENCOMPASS("opencompass", "opencompass-latest.json");

    companion object {
        fun fromKey(key: String): BoardId? = entries.firstOrNull { it.key == key }
        val LM_ARENA = listOf(TEXT, AGENT, WEBDEV, VISION, SEARCH)
        val ALL = entries
    }
}

@Serializable
data class BoardEntry(
    val rank: Int,
    val name: String,
    val vendor: String,
    val score: Double,
    val scoreLower: Double? = null,
    val scoreUpper: Double? = null,
    val battles: Long? = null,
    val index: Double? = null,
    val priceUsdPerM: Double? = null,
    val effort: String? = null,
    val license: String? = null,
    val contextLength: Long? = null,
    val releaseDate: String? = null,
    val url: String? = null,
    val subscores: Map<String, Double> = emptyMap(),
) {
    /** 稳定键：厂商 + 归一化模型名，用于收藏、对比、历史追踪。 */
    val key: String
        get() = (vendor + "::" + name.lowercase().replace(Regex("[^a-z0-9]+"), "-")).trim('-')
}

@Serializable
data class BoardSnapshot(
    val board: String,
    val source: String,
    val fetchedAt: Long,
    val resultDate: String? = null,
    val entries: List<BoardEntry>,
    val note: String? = null,
)

/** 一条榜单的拉取状态（每榜单独展示，某路失败不影响其他榜）。 */
data class BoardStatus(
    val board: BoardId,
    val state: State,
    val source: String? = null,
    val fetchedAt: Long? = null,
    val resultDate: String? = null,
    val error: String? = null,
) {
    enum class State { LOADING, OK, STALE_CACHE, SEED, FAILED }
}

/** 与上一快照对比后的变化。 */
data class EntryDelta(
    val entry: BoardEntry,
    val rankDelta: Int?, // 正数=上升，负数=下降，null=新上榜或无上一期
    val scoreDelta: Double?,
    val isNew: Boolean,
)

/** 模型跨榜档案：聚合一个模型在所有榜上的出现情况。 */
data class ModelProfile(
    val key: String,
    val name: String,
    val vendor: String,
    val boards: Map<BoardId, BoardEntry>,
)
