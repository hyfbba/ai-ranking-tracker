package com.hyfbba.airanking.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream

/**
 * 分享卡片：液态玻璃风格的榜单/模型分享图（系统分享出去）。
 * 纯 Canvas 绘制，无网络图片；生成在缓存目录，分享后可清理。
 */
object ShareCard {
    private const val BG = 0xFF121212.toInt()
    private const val CARD = 0xFF1E1E1E.toInt()
    private const val TEXT = 0xFFF5F5F7.toInt()
    private const val SECONDARY = 0xFFAEAEB2.toInt()
    private const val ACCENT = 0xFF0A84FF.toInt()
    private const val GOLD = 0xFFFFD60A.toInt()
    private const val SILVER = 0xFFC7C7CC.toInt()
    private const val BRONZE = 0xFFCD7F32.toInt()

    private fun paint(color: Int, sizeSp: Float, density: Float, bold: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = sizeSp * density
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun rankColor(rank: Int): Int = when (rank) {
        1 -> GOLD
        2 -> SILVER
        3 -> BRONZE
        else -> 0xFF8E8E93.toInt()
    }

    /** 榜单分享图：1080×1440，前 5 名。 */
    fun renderBoardCard(context: Context, boardName: String, snapshot: BoardSnapshot, topN: Int = 5): File {
        val density = context.resources.displayMetrics.density
        val w = 1080
        val h = 1440
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BG)
        val pad = 64f
        var y = 120f
        canvas.drawText(boardName, pad, y, paint(TEXT, 40f, density, true))
        y += 64f
        val dateText = snapshot.resultDate?.let { "数据日期 $it" } ?: ""
        canvas.drawText("前 $topN 名  ·  $dateText", pad, y, paint(SECONDARY, 18f, density))
        y += 40f
        canvas.drawText("来源：${snapshot.source}", pad, y, paint(SECONDARY, 16f, density))
        y += 96f
        val cardH = 150f
        val gap = 24f
        for (entry in snapshot.entries.take(topN)) {
            val rect = RectF(pad, y, w - pad, y + cardH)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD }
            canvas.drawRoundRect(rect, 48f, 48f, p)
            // 排名
            canvas.drawText(
                entry.rank.toString(), pad + 48f, y + 96f,
                paint(rankColor(entry.rank), 34f, density, true),
            )
            // 模型名
            canvas.drawText(entry.name, pad + 130f, y + 88f, paint(TEXT, 26f, density, true))
            canvas.drawText(entry.vendor, pad + 130f, y + 126f, paint(SECONDARY, 18f, density))
            // 分数
            val scoreText = String.format("%.1f", entry.score)
            val scorePaint = paint(ACCENT, 32f, density, true)
            val scoreW = scorePaint.measureText(scoreText)
            canvas.drawText(scoreText, w - pad - 48f - scoreW, y + 96f, scorePaint)
            y += cardH + gap
        }
        canvas.drawText("AI 榜单 · 数据仅供参考", pad, h - 64f, paint(SECONDARY, 16f, density))
        return save(context, bitmap, "board-${snapshot.board}")
    }

    /** 模型分享图：1080×1350。 */
    fun renderModelCard(context: Context, entry: BoardEntry, boardName: String, source: String, date: String?): File {
        val density = context.resources.displayMetrics.density
        val w = 1080
        val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BG)
        val pad = 64f
        var y = 140f
        canvas.drawText(boardName, pad, y, paint(SECONDARY, 20f, density))
        y += 110f
        canvas.drawText(entry.name, pad, y, paint(TEXT, 44f, density, true))
        y += 56f
        canvas.drawText(entry.vendor, pad, y, paint(SECONDARY, 20f, density))
        y += 140f
        canvas.drawText("总分", pad, y, paint(SECONDARY, 20f, density))
        y += 110f
        canvas.drawText(String.format("%.1f", entry.score), pad, y, paint(ACCENT, 72f, density, true))
        y += 90f
        canvas.drawText("第 ${entry.rank} 名", pad, y, paint(TEXT, 28f, density, true))
        y += 70f
        entry.scoreLower?.let { lo ->
            entry.scoreUpper?.let { hi ->
                canvas.drawText("95% 置信区间：${String.format("%.1f", lo)} – ${String.format("%.1f", hi)}", pad, y, paint(SECONDARY, 18f, density))
                y += 50f
            }
        }
        entry.battles?.let {
            canvas.drawText("对战次数：${"%,d".format(it)} 场", pad, y, paint(SECONDARY, 18f, density))
            y += 50f
        }
        entry.priceUsdPerM?.let {
            canvas.drawText("价格：\$${it} / 百万 tokens", pad, y, paint(SECONDARY, 18f, density))
            y += 50f
        }
        y += 60f
        val rect = RectF(pad, y, w - pad, y + 8f)
        canvas.drawRoundRect(rect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2C2C2E.toInt() })
        val dateText = date?.let { "数据日期 $it  ·  " } ?: ""
        canvas.drawText("${dateText}来源：$source", pad, h - 64f, paint(SECONDARY, 16f, density))
        canvas.drawText("AI 榜单", w - pad - 140f, h - 64f, paint(SECONDARY, 16f, density))
        return save(context, bitmap, "model-${entry.key}")
    }

    private fun save(context: Context, bitmap: Bitmap, name: String): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "$name-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }
}
