package com.hyfbba.airanking.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.net.toUri
import com.hyfbba.airanking.MainActivity
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.BoardSnapshot
import com.hyfbba.airanking.data.local.DatabaseHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 桌面小组件：显示文本榜前三名 + 第一个关注模型的排名。
 * 只读展示，不搞后台保活；由应用刷新或 WorkManager 刷新后更新。
 */
class RankingWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun updateAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val db = DatabaseHolder.get(context)
                    val entity = db.snapshotDao().latest(BoardId.TEXT.key)
                    val snap = entity?.let { runCatching { json.decodeFromString<BoardSnapshot>(it.payload) }.getOrNull() }
                    val views = buildViews(context, snap)
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(ComponentName(context, RankingWidget::class.java))
                    for (id in ids) manager.updateAppWidget(id, views)
                }
            }
        }

        private fun buildViews(context: Context, snap: BoardSnapshot?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_ranking)
            val intent = Intent(context, MainActivity::class.java).apply {
                data = "airanking://open?tab=today".toUri()
            }
            val pending = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            if (snap == null) {
                views.setTextViewText(R.id.widget_title, "AI 榜单")
                views.setTextViewText(R.id.widget_row1, "暂无数据，打开 App 刷新")
                views.setTextViewText(R.id.widget_row2, "")
                views.setTextViewText(R.id.widget_row3, "")
                views.setTextViewText(R.id.widget_time, "")
                return views
            }
            views.setTextViewText(R.id.widget_title, "文本榜 · 前三名")
            val top = snap.entries.take(3)
            val rows = listOf(R.id.widget_row1, R.id.widget_row2, R.id.widget_row3)
            for (i in rows.indices) {
                val entry = top.getOrNull(i)
                views.setTextViewText(
                    rows[i],
                    entry?.let { "${it.rank}. ${it.name}  ${String.format("%.1f", it.score)}" } ?: "",
                )
            }
            val time = snap.fetchedAt.let {
                DateTimeFormatter.ofPattern("MM月dd日 HH:mm")
                    .withZone(ZoneId.systemDefault())
                    .format(Instant.ofEpochMilli(it))
            }
            views.setTextViewText(R.id.widget_time, "更新于 $time · ${snap.source}")
            return views
        }
    }
}
