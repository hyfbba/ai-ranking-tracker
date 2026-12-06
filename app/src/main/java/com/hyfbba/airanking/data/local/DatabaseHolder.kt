package com.hyfbba.airanking.data.local

import android.content.Context
import androidx.room.Room

/** Room 单例：应用进程内唯一实例（widget 与定时任务共用）。 */
object DatabaseHolder {
    @Volatile
    private var instance: AppDatabase? = null

    fun get(context: Context): AppDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "ai-ranking.db",
            ).build().also { instance = it }
        }
    }
}
