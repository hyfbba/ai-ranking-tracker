package com.hyfbba.airanking.data

import android.content.Context
import com.hyfbba.airanking.data.local.AppDatabase
import java.io.File
import java.time.LocalDate

/**
 * 缓存自我管理：上限 + LRU 淘汰 + 快照保留策略 + 一键清理。
 * 安静的自我管理：不常驻、不弹广告、不扫全盘。
 */
object CacheManager {
    const val MAX_SNAPSHOT_ROWS = 700
    const val DEFAULT_RETENTION_DAYS = 90

    /** 当前缓存占用（快照数据库 + 应用缓存目录），单位字节。 */
    suspend fun cacheSizeBytes(context: Context, db: AppDatabase): Long {
        val dbBytes = runCatching { db.snapshotDao().totalPayloadBytes() }.getOrDefault(0L)
        return dbBytes + dirSize(context.cacheDir)
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        file.listFiles()?.forEach { total += dirSize(it) }
        return total
    }

    /**
     * 按保留天数清理旧快照与历史点，并把快照总行数压到上限以下。
     * 每榜最新一条快照永不删除（保证离线可用）。
     */
    suspend fun prune(db: AppDatabase, retentionDays: Int): Int {
        val cutoff = LocalDate.now().minusDays(retentionDays.toLong()).toString()
        db.snapshotDao().deleteOlderThan(cutoff)
        db.historyDao().deleteOlderThan(cutoff)
        val count = db.snapshotDao().count()
        if (count > MAX_SNAPSHOT_ROWS) {
            db.snapshotDao().deleteOldest(count - MAX_SNAPSHOT_ROWS)
        }
        return count
    }

    /** 一键清理：清旧快照 + 分享图临时文件 + 网络缓存。返回释放的字节数。 */
    suspend fun clearCache(context: Context, db: AppDatabase, retentionDays: Int): Long {
        val before = cacheSizeBytes(context, db)
        prune(db, retentionDays)
        context.cacheDir.resolve("share").let { dir ->
            if (dir.exists()) dir.listFiles()?.forEach { it.delete() }
        }
        context.cacheDir.resolve("okhttp").let { dir ->
            if (dir.exists()) dir.listFiles()?.forEach { it.deleteRecursively() }
        }
        val after = cacheSizeBytes(context, db)
        return (before - after).coerceAtLeast(0L)
    }

    fun formatMb(bytes: Long): String {
        val mb = bytes / 1024.0 / 1024.0
        return if (mb < 0.1) {
            "${bytes / 1024} KB"
        } else {
            String.format("%.1f MB", mb)
        }
    }
}
