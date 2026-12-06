package com.hyfbba.airanking.data.remote

import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.BoardSnapshot
import com.hyfbba.airanking.data.Vendor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * LMArena 官方数据集解析。
 * 数据源：Hugging Face lmarena-ai/leaderboard-dataset，rows API，无需鉴权。
 * 字段：model_name / organization / license / rating / rating_lower /
 * rating_upper / vote_count / rank / leaderboard_publish_date。
 * 纯 Kotlin，可单元测试。
 */
object HfRowsParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(jsonText: String, board: BoardId, source: String): BoardSnapshot? {
        val root = try {
            json.parseToJsonElement(jsonText).jsonObject
        } catch (_: Exception) {
            return null
        }
        val rows = root["rows"]?.jsonArray ?: return null
        val entries = rows.mapNotNull { el ->
            val row = runCatching { el.jsonObject["row"]?.jsonObject }.getOrNull() ?: return@mapNotNull null
            val name = row["model_name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val rank = row["rank"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val rating = row["rating"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val org = row["organization"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val vendor = if (org.isNotBlank()) org else Vendor.classify(name)
            BoardEntry(
                rank = rank,
                name = name,
                vendor = vendor,
                score = rating,
                scoreLower = row["rating_lower"]?.jsonPrimitive?.doubleOrNull,
                scoreUpper = row["rating_upper"]?.jsonPrimitive?.doubleOrNull,
                battles = row["vote_count"]?.jsonPrimitive?.longOrNull,
                license = row["license"]?.jsonPrimitive?.contentOrNull,
                url = "https://lmarena.ai/leaderboard",
            )
        }.sortedBy { it.rank }
        if (entries.isEmpty()) return null
        val date = rows.firstOrNull()?.jsonObject?.get("row")?.jsonObject
            ?.get("leaderboard_publish_date")?.jsonPrimitive?.contentOrNull
        return BoardSnapshot(board.key, source, System.currentTimeMillis(), date, entries)
    }
}

/**
 * wulong.dev 免费镜像 API 解析（备用路）。
 * 响应为 {"models":[{model, vendor, license, score, rank, ...}]} 或直接数组。
 */
object WulongParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(jsonText: String, board: BoardId, source: String): BoardSnapshot? {
        val root = try {
            json.parseToJsonElement(jsonText)
        } catch (_: Exception) {
            return null
        }
        val arr = when {
            root is kotlinx.serialization.json.JsonArray -> root
            root is kotlinx.serialization.json.JsonObject && root["models"] is kotlinx.serialization.json.JsonArray ->
                root["models"]!!.jsonArray
            root is kotlinx.serialization.json.JsonObject && root["data"] is kotlinx.serialization.json.JsonArray ->
                root["data"]!!.jsonArray
            else -> return null
        }
        val entries = arr.mapNotNull { el ->
            val o = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
            val name = (o["model"] ?: o["model_name"] ?: o["name"])?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val rank = (o["rank"])?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
            val score = (o["score"] ?: o["rating"])?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val vendor = (o["vendor"] ?: o["organization"])?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() } ?: Vendor.classify(name)
            BoardEntry(
                rank = rank, name = name, vendor = vendor, score = score,
                license = o["license"]?.jsonPrimitive?.contentOrNull,
                url = "https://lmarena.ai/leaderboard",
            )
        }.sortedBy { it.rank }
        if (entries.isEmpty()) return null
        return BoardSnapshot(board.key, source, System.currentTimeMillis(), null, entries)
    }
}
