package com.hyfbba.airanking.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.hyfbba.airanking.ui.components.EmptyState
import com.hyfbba.airanking.ui.components.RankBadge
import com.hyfbba.airanking.ui.components.Sparkline
import com.hyfbba.airanking.ui.theme.AppColors
import com.hyfbba.airanking.ui.theme.Haptics
import com.hyfbba.airanking.ui.theme.rememberHaptics

/**
 * 收藏页：关注的模型（每行迷你趋势线）+ 关注提醒。
 */
@Composable
fun FavoritesScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val favorites by viewModel.favorites.collectAsState()
    val alerts = viewModel.alerts
    val sparkLines = viewModel.sparkLines
    val (haptic, hapticsOn) = rememberHaptics()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.tab_favorites),
                style = MaterialTheme.typography.displayLarge,
            )
        }

        // 关注提醒
        if (alerts.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                ) {
                    Text(text = stringResource(R.string.trend_alerts), style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    alerts.forEach { alert ->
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

        if (favorites.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.favorites_empty),
                    body = stringResource(R.string.favorites_empty_body),
                )
            }
            return@LazyColumn
        }

        items(favorites.toList(), key = { it }) { key ->
            val profile = viewModel.profileFor(key)
            val entry = profile?.boards?.values?.firstOrNull()
            val board = profile?.boards?.keys?.firstOrNull()
            if (entry != null && board != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpenModel(board, key) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RankBadge(rank = entry.rank)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${entry.vendor} · ${boardName(board)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    sparkLines[key]?.let { points ->
                        if (points.size >= 2) Sparkline(points = points, modifier = Modifier.padding(end = 8.dp))
                    }
                    AnimatedScore(score = entry.score)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "★",
                        style = MaterialTheme.typography.titleLarge,
                        color = AppColors.Gold,
                        modifier = Modifier.clickable {
                            Haptics.confirm(haptic, hapticsOn)
                            viewModel.toggleFavorite(key)
                        },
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
