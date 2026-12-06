package com.hyfbba.airanking.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hyfbba.airanking.AiRankingApp
import com.hyfbba.airanking.MainActivity
import com.hyfbba.airanking.R
import com.hyfbba.airanking.widget.RankingWidget
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

const val CHANNEL_ID = "rank_alerts"
const val DAILY_REFRESH_WORK = "daily-refresh"

/** 通知渠道：排名提醒。 */
fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = NotificationChannel(
        CHANNEL_ID,
        "排名提醒",
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply { description = "关注的模型排名变动时提醒" }
    manager.createNotificationChannel(channel)
}

/**
 * 每日自动刷新（可选，默认关闭）+ 变化通知。
 * WorkManager 触发，不常驻、不保活、不做前台服务。
 */
class RefreshWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as AiRankingApp
        val repo = app.repository
        return try {
            repo.refreshAll()
            val prefs = app.prefs
            val notifyEnabled = prefs.notifyEnabled.first()
            val threshold = prefs.alertThreshold.first()
            if (notifyEnabled) {
                val alerts = repo.checkFollowedAlerts(threshold)
                if (alerts.isNotEmpty()) postAlertNotification(alerts.size, alerts.first().name)
            }
            RankingWidget.updateAll(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun postAlertNotification(count: Int, firstName: String) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            data = "airanking://open?tab=today".toUri()
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (count == 1) "$firstName 排名有变化" else "$firstName 等 $count 个关注模型排名有变化"
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("关注的模型有变化")
            .setContentText(text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.notify(1001, notification) }
    }
}

/** 开/关每日自动刷新（默认关闭，省电）。 */
fun scheduleDailyRefresh(context: Context, enabled: Boolean) {
    val wm = WorkManager.getInstance(context)
    if (!enabled) {
        wm.cancelUniqueWork(DAILY_REFRESH_WORK)
        return
    }
    val request = PeriodicWorkRequestBuilder<RefreshWorker>(24, TimeUnit.HOURS)
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build(),
        )
        .build()
    wm.enqueueUniquePeriodicWork(DAILY_REFRESH_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
}
