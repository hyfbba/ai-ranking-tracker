package com.hyfbba.airanking.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.ui.theme.AppColors
import com.hyfbba.airanking.ui.theme.ScoreFontFamily
import kotlin.math.cos
import kotlin.math.sin

/** 分数历史折线图（带面积填充）。points: (日期, 分数)。 */
@Composable
fun LineChart(
    points: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(180.dp)) {
        if (points.size < 2) return@Canvas
        val values = points.map { it.second }
        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 0.0
        val range = (max - min).takeIf { it > 0.01 } ?: 1.0
        val padX = 8.dp.toPx()
        val padY = 16.dp.toPx()
        val stepX = (size.width - padX * 2) / (points.size - 1)
        val linePath = Path()
        val areaPath = Path()
        points.forEachIndexed { i, (_, v) ->
            val x = padX + i * stepX
            val y = padY + (1 - (v - min) / range) * (size.height - padY * 2)
            if (i == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, size.height - padY)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
        }
        areaPath.lineTo(padX + (points.size - 1) * stepX, size.height - padY)
        areaPath.close()
        drawPath(areaPath, color = color.copy(alpha = 0.15f))
        drawPath(linePath, color = color, style = Stroke(width = 2.5.dp.toPx()))
        // 最后一个点
        val lastX = padX + (points.size - 1) * stepX
        val lastY = padY + (1 - (values.last() - min) / range) * (size.height - padY * 2)
        drawCircle(color, radius = 5.dp.toPx(), center = Offset(lastX, lastY))
        drawCircle(Color.White, radius = 2.dp.toPx(), center = Offset(lastX, lastY))
        // 日期标签（首尾）
        drawContext.canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint().apply {
                this.color = android.graphics.Color.GRAY
                textSize = 11.sp.toPx()
            }
            drawText(points.first().first, padX, size.height - 2.dp.toPx(), paint)
            val lastLabel = points.last().first
            drawText(lastLabel, size.width - padX - paint.measureText(lastLabel), size.height - 2.dp.toPx(), paint)
        }
    }
}

data class RadarSeries(val label: String, val values: List<Float>, val color: Color)

/**
 * 六维能力雷达图（代码、数学、写作、推理、指令跟随、长文本）。
 * 支持双模型重叠对比。
 */
@Composable
fun RadarChart(
    dimensions: List<String>,
    series: List<RadarSeries>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(280.dp)) {
        if (dimensions.size < 3) return@Canvas
        val n = dimensions.size
        val cx = size.width / 2
        val cy = size.height / 2
        val radius = size.minDimension / 2 - 28.dp.toPx()
        val angleStep = (Math.PI * 2 / n).toFloat()
        val gridColor = Color.Gray.copy(alpha = 0.35f)
        // 网格（3 圈）
        for (ring in 1..3) {
            val r = radius * ring / 3
            val path = Path()
            for (i in 0 until n) {
                val a = -Math.PI.toFloat() / 2 + i * angleStep
                val x = cx + r * cos(a)
                val y = cy + r * sin(a)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = gridColor, style = Stroke(width = 1.dp.toPx()))
        }
        // 轴线
        for (i in 0 until n) {
            val a = -Math.PI.toFloat() / 2 + i * angleStep
            drawLine(
                gridColor,
                Offset(cx, cy),
                Offset(cx + radius * cos(a), cy + radius * sin(a)),
                strokeWidth = 1.dp.toPx(),
            )
        }
        // 系列多边形
        for (s in series) {
            val path = Path()
            s.values.forEachIndexed { i, v ->
                val a = -Math.PI.toFloat() / 2 + i * angleStep
                val r = radius * v.coerceIn(0f, 1f)
                val x = cx + r * cos(a)
                val y = cy + r * sin(a)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = s.color.copy(alpha = 0.25f))
            drawPath(path, color = s.color, style = Stroke(width = 2.dp.toPx()))
        }
        // 维度标签
        drawContext.canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint().apply {
                this.color = android.graphics.Color.GRAY
                textSize = 11.sp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
            }
            dimensions.forEachIndexed { i, label ->
                val a = -Math.PI.toFloat() / 2 + i * angleStep
                val x = cx + (radius + 18.dp.toPx()) * cos(a)
                val y = cy + (radius + 18.dp.toPx()) * sin(a) + 4.dp.toPx()
                drawText(label, x, y, paint)
            }
        }
    }
}

data class ScatterPoint(val name: String, val price: Double, val score: Double, val color: Color)

/** 价格-性能散点图：横轴价格、纵轴分数，气泡一眼找性价比之王。 */
@Composable
fun ScatterChart(
    points: List<ScatterPoint>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(220.dp)) {
        if (points.isEmpty()) return@Canvas
        val maxPrice = points.maxOf { it.price }.takeIf { it > 0 } ?: 1.0
        val minScore = points.minOf { it.score }
        val maxScore = points.maxOf { it.score }
        val scoreRange = (maxScore - minScore).takeIf { it > 0.01 } ?: 1.0
        val padL = 40.dp.toPx()
        val padB = 28.dp.toPx()
        val padT = 12.dp.toPx()
        val padR = 12.dp.toPx()
        // 轴
        drawLine(Color.Gray.copy(alpha = 0.4f), Offset(padL, padT), Offset(padL, size.height - padB), 1.dp.toPx())
        drawLine(Color.Gray.copy(alpha = 0.4f), Offset(padL, size.height - padB), Offset(size.width - padR, size.height - padB), 1.dp.toPx())
        for (p in points) {
            val x = padL + (p.price / maxPrice) * (size.width - padL - padR)
            val y = size.height - padB - ((p.score - minScore) / scoreRange) * (size.height - padT - padB)
            drawCircle(p.color.copy(alpha = 0.55f), radius = 9.dp.toPx(), center = Offset(x, y))
            drawCircle(p.color, radius = 5.dp.toPx(), center = Offset(x, y))
        }
        drawContext.canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint().apply {
                this.color = android.graphics.Color.GRAY
                textSize = 11.sp.toPx()
            }
            drawText("价格（美元/百万 tokens）→", padL, size.height - 6.dp.toPx(), paint)
            drawText(String.format("%.0f", maxScore), 4.dp.toPx(), padT + 4.dp.toPx(), paint)
            drawText(String.format("%.0f", minScore), 4.dp.toPx(), size.height - padB, paint)
        }
    }
}

data class BarRaceItem(val name: String, val score: Double, val color: Color)

/** 条形竞速：时间机器拖动时排名变化用动画过渡。 */
@Composable
fun BarRace(
    items: List<BarRaceItem>,
    modifier: Modifier = Modifier,
) {
    val max = items.maxOfOrNull { it.score }?.takeIf { it > 0 } ?: 1.0
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { index, item ->
            val fraction by animateFloatAsState(
                targetValue = (item.score / max).toFloat(),
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 250f),
                label = "bar-race-$index",
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(20.dp),
                )
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.width(120.dp),
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(20.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(item.color),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = String.format("%.1f", item.score),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreFontFamily),
                )
            }
        }
    }
}

/** 前三名领奖台：金银铜高低错落。 */
@Composable
fun Podium(
    top3: List<BoardEntry>,
    onClick: (BoardEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (top3.isEmpty()) return
    val ordered = listOfNotNull(
        top3.getOrNull(1)?.let { it to 96.dp },
        top3.getOrNull(0)?.let { it to 132.dp },
        top3.getOrNull(2)?.let { it to 72.dp },
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.Bottom,
    ) {
        ordered.forEach { (entry, platformHeight) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(AppColors.rankColor(entry.rank).copy(alpha = 0.2f))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = entry.rank.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = ScoreFontFamily),
                        color = AppColors.rankColor(entry.rank),
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
                Text(
                    text = String.format("%.1f", entry.score),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(platformHeight)
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .background(AppColors.rankColor(entry.rank).copy(alpha = 0.25f))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(0.dp),
                )
            }
        }
    }
}
