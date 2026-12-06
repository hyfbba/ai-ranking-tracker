package com.hyfbba.airanking.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * 应用内更新检查：从 GitHub Releases 查最新版本。
 * 旁加载安装的必备功能；仅在设置允许时自动检查，也可手动触发。
 */
object UpdateChecker {
    data class UpdateInfo(val version: String, val url: String, val notes: String)

    private val json = Json { ignoreUnknownKeys = true }

    /** 语义化版本比较：latest 是否比 current 新。 */
    fun isNewer(latest: String, current: String): Boolean {
        val l = latest.trim().trimStart('v').split(".", "-").mapNotNull { it.toIntOrNull() }
        val c = current.trim().trimStart('v').split(".", "-").mapNotNull { it.toIntOrNull() }
        val len = maxOf(l.size, c.size)
        for (i in 0 until len) {
            val lv = l.getOrNull(i) ?: 0
            val cv = c.getOrNull(i) ?: 0
            if (lv != cv) return lv > cv
        }
        return false
    }

    suspend fun check(client: OkHttpClient, currentVersion: String): UpdateInfo? {
        return runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/hyfbba/ai-ranking-tracker/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "AI-Ranking-Tracker/$currentVersion")
                .build()
            val resp = client.newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
                .newCall(req).execute()
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val obj = json.parseToJsonElement(body).jsonObject
            val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull ?: return null
            val version = tag.trimStart('v')
            if (!isNewer(version, currentVersion)) return null
            UpdateInfo(
                version = version,
                url = obj["html_url"]?.jsonPrimitive?.contentOrNull
                    ?: "https://github.com/hyfbba/ai-ranking-tracker/releases",
                notes = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }.getOrNull()
    }
}
