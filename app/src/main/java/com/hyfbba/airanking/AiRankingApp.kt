package com.hyfbba.airanking

import android.app.Application
import android.content.ComponentCallbacks2
import com.hyfbba.airanking.data.BoardRepository
import com.hyfbba.airanking.data.local.DatabaseHolder
import com.hyfbba.airanking.data.local.PreferencesStore
import com.hyfbba.airanking.data.remote.RelayClient
import com.hyfbba.airanking.work.createNotificationChannel
import okhttp3.OkHttpClient

/**
 * 金标联盟公平运行内存机制：
 * - 单进程（manifest 未声明任何额外进程）
 * - 无后台服务、无保活、无自启
 * - onTrimMemory 释放非必要缓存（上一期快照、分享图临时文件）
 * - 状态由 DataStore / Room 持久化，系统杀进程后可恢复
 */
class AiRankingApp : Application(), ComponentCallbacks2 {

    val database by lazy { DatabaseHolder.get(this) }
    val prefs: PreferencesStore by lazy { PreferencesStore(this) }
    val relayClient: RelayClient by lazy { RelayClient() }
    val okHttp: OkHttpClient by lazy { RelayClient.defaultClient() }

    private var _repository: BoardRepository? = null
    val repository: BoardRepository
        get() = _repository ?: BoardRepository(this, database, relayClient, prefs).also { _repository = it }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            _repository?.releaseMemory()
            cacheDir.resolve("share").listFiles()?.forEach { it.delete() }
        }
    }
}
