package com.hyfbba.airanking.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.FollowAlert
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.boardName
import com.hyfbba.airanking.ui.components.AnimatedScore
import com.hyfbba.airanking.ui.components.Podium
import com.hyfbba.airanking.ui.components.RankBadge
import com.hyfbba.airanking.ui.components.Sparkline
import com.hyfbba.airanking.ui.formatChineseDate
import com.hyfbba.airanking.ui.theme.Spacing
import java.time.LocalDate
import kotlin.math.abs

/**
 * 今日首页：焦点卡 + 前三名领奖台 + 你的关注（迷你趋势线）+ 变化日报入口。
 * 原「动态」Tab 的内容（日报、提醒、趋势预警）并入本页。
 */
@Composable
fun TodayScreen(
    viewModel: AppViewModel,
    onNavigate: (String) -> Unit,
    onOpenModel: (BoardId, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshots by viewModel.snapshots.collectAsState()
    val digests = viewModel.digests
    val alerts = viewModel.alerts
    val favorites by viewModel.favorites.collectAsState()
    val sparkLines = viewModel.sparkLines
    val today = LocalDate.now()
    val textSnap = snapshots[BoardId.TEXT]
    val top3 = textSnap?.entries?.take(3).orEmpty()

    // 今日焦点：新进前十 > 最大涨幅 > 最大跌幅（按当天轮换）
    val allDigests = digests.values.filterNotNull()
    val focusText: String? = run {
        val newTop10 = allDigests.flatMap { it.newTop10 }
        val rises = allDigests.flatMap { it.rises }
        val falls = allDigests.flatMap { it.falls }
        val candidates = listOfNotNull(
            newTop10.firstOrNull()?.let { "${it.name} 新进前十" },
            rises.maxByOrNull { it.rankDelta ?: 0 }?.let {
                "${it.entry.name} 上升 ${it.rankDelta} 名，来到第 ${it.entry.rank} 名"
            },
            falls.minByOrNull { it.rankDelta ?: 0 }?.let {
                "${it.entry.name} 下降 ${-(it.rankDelta ?: 0)} 名，来到第 ${it.entry.rank} 名"
            },
        )
        if (candidates.isEmpty()) null else candidates[today.dayOfYear % candidates.size]
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = Spacing.s16, end = Spacing.s16, top = Spacing.s8, bottom = 120.dp,
        ),
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.tab_today),
                    style = MaterialTheme.typography.displayLarge,
                )
                Text(
                    text = formatChineseDate(today.year, today.monthValue, today.dayOfMonth),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 趋势预警（置顶）
        if (alerts.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(Spacing.s16),
                ) {
                    Text(
                        text = stringResource(R.string.trend_alerts),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(modifier = Modifier.height(Spacing.s8))
                    alerts.take(3).forEach { alert ->
                        Text(
                            text = alertText(alert, viewModel.settings.value.alertThreshold),
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (alert.kind) {
                                FollowAlert.Kind.DROPPED_OUT, FollowAlert.Kind.RANK_DOWN ->
                                    MaterialTheme.colorScheme.error
                                FollowAlert.Kind.RANK_UP -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // 今日焦点卡
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(Spacing.s16),
            ) {
                Text(
                    text = stringResource(R.string.today_focus),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(Spacing.s8))
                Text(
                    text = focusText ?: stringResource(R.string.digest_stable),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 前三名领奖台
        if (top3.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(Spacing.s16),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.podium),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = boardName(BoardId.TEXT),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(Spacing.s16))
                    Podium(top3 = top3, onClick = { onOpenModel(BoardId.TEXT, it.key) })
                }
            }
        }

        // 你的关注（每行迷你趋势线）
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(Spacing.s16),
            ) {
                Text(text = stringResource(R.string.your_favorites), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(Spacing.s8))
                if (favorites.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_followed_yet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    favorites.take(5).forEach { key ->
                        val profile = viewModel.profileFor(key)
                        val entry = profile?.boards?.values?.firstOrNull()
                        val board = profile?.boards?.keys?.firstOrNull()
                        if (entry != null && board != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenModel(board, key) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RankBadge(rank = entry.rank)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text(text = entry.vendor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                sparkLines[key]?.let { points ->
                                    if (points.size >= 2) Sparkline(points = points, modifier = Modifier.padding(end = 8.dp))
                                }
                                AnimatedScore(score = entry.score)
                            }
                        }
                    }
                }
            }
        }

        // 新模型雷达
        val newEntries = allDigests.flatMap { it.newEntries }
        if (newEntries.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(Spacing.s16),
                ) {
                    Text(text = stringResource(R.string.new_models), style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(Spacing.s8))
                    newEntries.take(5).forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = entry.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                text = "第 ${entry.rank} 名",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 变化日报入口
        item {
            val rises = allDigests.sumOf { it.rises.size }
            val falls = allDigests.sumOf { it.falls.size }
            val newTop10 = allDigests.sumOf { it.newTop10.size }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onNavigate("digest") }
                    .padding(Spacing.s16),
            ) {
                Text(text = stringResource(R.string.daily_digest), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(Spacing.s8))
                Text(
                    text = "今日 $rises 个上升 · $falls 个下降 · $newTop10 个新进前十",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 榜单周报解读
        if (viewModel.weeklySummary.isNotBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onNavigate("weekly") }
                        .padding(Spacing.s16),
                ) {
                    Text(text = stringResource(R.string.weekly_report), style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(Spacing.s8))
                    Text(
                        text = viewModel.weeklySummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 快捷入口：性价比榜 / 预测擂台 / 家族谱系 / 自定义榜单
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
            ) {
                listOf(
                    R.string.value_board to "value",
                    R.string.arena to "arena",
                    R.string.family_tree to "family",
                    R.string.custom_boards to "custom",
                ).forEach { (labelRes, route) ->
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { onNavigate(route) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun alertText(alert: FollowAlert, threshold: Int): String = when (alert.kind) {
    FollowAlert.Kind.DROPPED_OUT -> stringResource(R.string.alert_dropped_out, alert.name, threshold, alert.oldRank, alert.newRank)
    FollowAlert.Kind.RANK_DOWN -> stringResource(R.string.alert_rank_down, alert.name, alert.oldRank - alert.newRank, alert.oldRank, alert.newRank)
    FollowAlert.Kind.RANK_UP -> stringResource(R.string.alert_rank_up, alert.name, alert.newRank - alert.oldRank, alert.oldRank, alert.newRank)
}
