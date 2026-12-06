package com.hyfbba.airanking.data.remote

import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.BoardSnapshot
import com.hyfbba.airanking.data.Vendor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 三路 + 兜底的数据拉取客户端。
 *
 * LMArena 五榜的拉取顺序（按顺序自动切换，用户不用操心）：
 *  1. jsDelivr CDN（仓库 Actions 每 6 小时抓的 JSON，快、国内直连）
 *  2. raw.githubusercontent.com（备用中转）
 *  3. BenchLeader 镜像站直连（HTML 表格解析）
 *  4. wulong.dev 免费镜像 API
 *
 * 注意：Hugging Face 的 rows/splits API 已对该数据集停用（2026-12-06 实测 404），
 * 只有 parquet 文件可用，App 端不解析 parquet，所以不走 HF 直连；
 * HF 数据由仓库的抓数工作流（pyarrow 解析 parquet）写入中转 JSON。
 *
 * 国内榜：中转站优先，其次官网直连（JS 渲染站可能拉不到，失败即返回 null，
 * 由上层降级到本地缓存 / 内置快照，绝不虚构数据）。
 */
class RelayClient(
    private val okHttp: OkHttpClient = defaultClient(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val REPO = "hyfbba/ai-ranking-tracker"
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        private val benchLeaderPaths = mapOf(
            BoardId.TEXT to listOf("lmarena_text", ""),
            BoardId.AGENT to listOf("lmarena_agent_index"),
            BoardId.WEBDEV to listOf("lmarena_webdev", "coding"),
            BoardId.VISION to listOf("lmarena_vision"),
            BoardId.SEARCH to listOf("lmarena_search"),
        )
        private val wulongName = mapOf(
            BoardId.TEXT to "text",
            BoardId.AGENT to "agent",
            BoardId.WEBDEV to "webdev",
            BoardId.VISION to "vision",
            BoardId.SEARCH to "search",
        )
    }

    private suspend fun getText(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "AI-Ranking-Tracker/1.0 (Android)")
                .header("Accept", "application/json, text/html, */*")
                .build()
            okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string()
            }
        }.getOrNull()
    }

    /** 1/2 路：仓库中转站 JSON（jsDelivr → raw.githubusercontent）。 */
    suspend fun fetchRelay(board: BoardId): BoardSnapshot? {
        val urls = listOf(
            "https://cdn.jsdelivr.net/gh/$REPO@main/data/${board.relayFile}",
            "https://raw.githubusercontent.com/$REPO/main/data/${board.relayFile}",
        )
        for (url in urls) {
            val text = getText(url) ?: continue
            val snap = runCatching { json.decodeFromString<BoardSnapshot>(text) }.getOrNull()
            if (snap != null && snap.entries.isNotEmpty()) return snap
        }
        return null
    }

    /** 按优先级拉一个 LMArena 榜；返回 (快照, 实际来源)。 */
    suspend fun fetchLmArena(board: BoardId): BoardSnapshot? {
        return fetchRelay(board)
            ?: fetchBenchLeader(board)
            ?: fetchWulong(board)
    }
    suspend fun fetchBenchLeader(board: BoardId): BoardSnapshot? {
        for (path in benchLeaderPaths[board].orEmpty()) {
            val url = if (path.isEmpty()) "https://benchleader.com/" else "https://benchleader.com/benchmarks/$path"
            val html = getText(url) ?: continue
            val parsed = BenchLeaderParser.parse(html)
            if (parsed.entries.size >= 10) {
                return BoardSnapshot(
                    board.key, "BenchLeader", System.currentTimeMillis(),
                    parsed.resultDate, parsed.entries,
                )
            }
        }
        return null
    }

    /** 5 路：wulong.dev 免费镜像。 */
    suspend fun fetchWulong(board: BoardId): BoardSnapshot? {
        val name = wulongName[board] ?: return null
        val text = getText("https://api.wulong.dev/arena-ai-leaderboards/v1/leaderboard?name=$name")
            ?: return null
        return WulongParser.parse(text, board, "wulong.dev 镜像")
    }

    /** SuperCLUE 官网直连（JS 渲染站，最佳努力；拉不到返回 null）。 */
    suspend fun fetchSuperClue(): BoardSnapshot? {
        val html = getText("https://www.superclueai.com/") ?: return null
        // 渲染页若内嵌 JSON 表格数据则提取；否则返回 null（不猜 API）。
        val tableJson = Regex("\"models\"\\s*:\\s*(\\[.+?\\])").find(html)?.groupValues?.get(1)
            ?: return null
        return runCatching {
            val arr = json.parseToJsonElement(tableJson).jsonArray
            val entries = arr.mapNotNull { el ->
                val o = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
                val name = o["model"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val rank = o["rank"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val score = o["score"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                BoardEntry(
                    rank = rank, name = name,
                    vendor = o["org"]?.jsonPrimitive?.contentOrNull ?: Vendor.classify(name),
                    score = score,
                )
            }.sortedBy { it.rank }
            if (entries.isEmpty()) null else BoardSnapshot(
                BoardId.SUPERCLUE.key, "SuperCLUE 官网", System.currentTimeMillis(), null, entries,
            )
        }.getOrNull()
    }

    /** OpenCompass 官网直连（JS 渲染站，最佳努力；拉不到返回 null）。 */
    suspend fun fetchOpenCompass(): BoardSnapshot? {
        val html = getText("https://rank.opencompass.org.cn/leaderboard-llm") ?: return null
        val tableJson = Regex("\"data\"\\s*:\\s*(\\[.+?\\])").find(html)?.groupValues?.get(1)
            ?: return null
        return runCatching {
            val arr = json.parseToJsonElement(tableJson).jsonArray
            val entries = arr.mapNotNull { el ->
                val o = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
                val name = (o["model"] ?: o["name"])?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val rank = o["rank"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                val score = (o["score"] ?: o["total"])?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                BoardEntry(
                    rank = rank, name = name,
                    vendor = Vendor.classify(name), score = score,
                )
            }.sortedBy { it.rank }
            if (entries.isEmpty()) null else BoardSnapshot(
                BoardId.OPENCOMPASS.key, "OpenCompass 官网", System.currentTimeMillis(), null, entries,
            )
        }.getOrNull()
    }

    /** 按优先级拉一个 LMArena 榜；返回 (快照, 实际来源)。 */
    suspend fun fetchLmArena(board: BoardId): BoardSnapshot? {
        return fetchRelay(board)
            ?: fetchHf(board)
            ?: fetchBenchLeader(board)
            ?: fetchWulong(board)
    }

    /** 按优先级拉一个国内榜。 */
    suspend fun fetchDomestic(board: BoardId): BoardSnapshot? {
        return fetchRelay(board)
            ?: when (board) {
                BoardId.SUPERCLUE -> fetchSuperClue()
                BoardId.OPENCOMPASS -> fetchOpenCompass()
                else -> null
            }
    }
}
