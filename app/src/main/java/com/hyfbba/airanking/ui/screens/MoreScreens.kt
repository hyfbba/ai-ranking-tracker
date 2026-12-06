package com.hyfbba.airanking.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.Analytics
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.EntryDelta
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.boardName
import com.hyfbba.airanking.ui.components.BarRace
import com.hyfbba.airanking.ui.components.BarRaceItem
import com.hyfbba.airanking.ui.components.EmptyState
import com.hyfbba.airanking.ui.components.RankBadge
import com.hyfbba.airanking.ui.components.ScatterChart
import com.hyfbba.airanking.ui.components.ScatterPoint
import com.hyfbba.airanking.ui.components.SearchField
import com.hyfbba.airanking.ui.components.SegmentedControl
import com.hyfbba.airanking.ui.navigation.Routes
import com.hyfbba.airanking.ui.theme.AppColors
import com.hyfbba.airanking.ui.theme.Haptics
import com.hyfbba.airanking.ui.theme.ScoreFontFamily
import com.hyfbba.airanking.ui.theme.rememberHaptics
import kotlinx.serialization.json.Json

private val moreScreensJson = Json { ignoreUnknownKeys = true }

/** 子页面顶栏：返回 + 标题。 */
@Composable
fun SubPageTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val (haptic, hapticsOn) = rememberHaptics()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "‹ ${stringResource(R.string.back)}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    Haptics.tap(haptic, hapticsOn)
                    onBack()
                }
                .padding(horizontal = 8.dp, vertical = 8.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

private fun cardModifier() = Modifier
    .fillMaxWidth()
    .clip(RoundedCornerShape(24.dp))
    .background(MaterialTheme.colorScheme.surface)
    .padding(16.dp)

/** 变化日报：每榜的上升 / 下降 / 新进前十 / 跌出前十 / 新上榜。 */
@Composable
fun DigestScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val digests = viewModel.digests
    val hasAny = digests.values.any {
        it != null && (it.rises.isNotEmpty() || it.falls.isNotEmpty() || it.newEntries.isNotEmpty())
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.daily_digest), onBack) }
        if (!hasAny) {
            item {
                EmptyState(title = stringResource(R.string.digest_empty), body = "")
            }
            return@LazyColumn
        }
        BoardId.ALL.forEach { board ->
            val digest = digests[board] ?: return@forEach
            if (digest.rises.isEmpty() && digest.falls.isEmpty() && digest.newEntries.isEmpty()) return@forEach
            item {
                Column(modifier = cardModifier()) {
                    Text(text = boardName(board), style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    DigestGroup(
                        title = stringResource(R.string.digest_rises),
                        deltas = digest.rises,
                        color = AppColors.Up,
                        onOpenModel = { onOpenModel(board, it) },
                    )
                    DigestGroup(
                        title = stringResource(R.string.digest_falls),
                        deltas = digest.falls,
                        color = AppColors.Down,
                        onOpenModel = { onOpenModel(board, it) },
                    )
                    if (digest.newTop10.isNotEmpty()) {
                        DigestLabel(title = stringResource(R.string.digest_new_top10))
                        digest.newTop10.forEach { entry ->
                            DigestRow(
                                name = entry.name,
                                detail = stringResource(R.string.rank_n, entry.rank),
                                isNew = true,
                                onClick = { onOpenModel(board, entry.key) },
                            )
                        }
                    }
                    if (digest.droppedTop10.isNotEmpty()) {
                        DigestLabel(title = stringResource(R.string.digest_dropped_top10))
                        digest.droppedTop10.forEach { entry ->
                            DigestRow(
                                name = entry.name,
                                detail = stringResource(R.string.rank_n, entry.rank),
                                isNew = false,
                                onClick = { onOpenModel(board, entry.key) },
                            )
                        }
                    }
                    if (digest.newEntries.isNotEmpty()) {
                        DigestLabel(title = stringResource(R.string.digest_new_entries))
                        digest.newEntries.take(5).forEach { entry ->
                            DigestRow(
                                name = entry.name,
                                detail = stringResource(R.string.rank_n, entry.rank),
                                isNew = true,
                                onClick = { onOpenModel(board, entry.key) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DigestLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun DigestGroup(
    title: String,
    deltas: List<EntryDelta>,
    color: androidx.compose.ui.graphics.Color,
    onOpenModel: (String) -> Unit,
) {
    if (deltas.isEmpty()) return
    DigestLabel(title = title)
    deltas.take(5).forEach { d ->
        val oldRank = d.entry.rank + (d.rankDelta ?: 0)
        DigestRow(
            name = d.entry.name,
            detail = stringResource(R.string.rank_change, oldRank, d.entry.rank),
            isNew = false,
            accent = color,
            onClick = { onOpenModel(d.entry.key) },
        )
    }
}

@Composable
private fun DigestRow(
    name: String,
    detail: String,
    isNew: Boolean,
    accent: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isNew) {
            Text(
                text = "NEW",
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.New,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        Text(text = name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 榜单周报解读：模板化中文总结 + 每榜最大赢家/输家。 */
@Composable
fun WeeklyScreen(viewModel: AppViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val digests = viewModel.digests.values.filterNotNull()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.weekly_report), onBack) }
        item {
            Column(modifier = cardModifier()) {
                Text(
                    text = viewModel.weeklySummary.ifBlank { stringResource(R.string.digest_stable) },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        digests.forEach { digest ->
            val winner = digest.biggestRise
            val loser = digest.biggestFall
            if (winner == null && loser == null) return@forEach
            item {
                Column(modifier = cardModifier()) {
                    Text(text = boardName(digest.board), style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    winner?.let {
                        Text(
                            text = "最大赢家：${it.entry.name} 上升 ${it.rankDelta} 名（第 ${it.entry.rank} 名）",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppColors.Up,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                    loser?.let {
                        Text(
                            text = "最大输家：${it.entry.name} 下降 ${-(it.rankDelta ?: 0)} 名（第 ${it.entry.rank} 名）",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AppColors.Down,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 性价比榜：分数 / 价格排序 + 价格-性能散点图。 */
@Composable
fun ValueBoardScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshots by viewModel.snapshots.collectAsState()
    val priced = remember(snapshots) {
        snapshots.flatMap { (board, snap) ->
            snap.entries.mapNotNull { entry ->
                Analytics.valueScore(entry)?.let { value -> Triple(board, entry, value) }
            }
        }.sortedByDescending { it.third }
    }
    val palette = listOf(
        MaterialTheme.colorScheme.primary, AppColors.AccentOrange,
        AppColors.AccentPurple, AppColors.AccentGreen,
    )
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.value_board), onBack) }
        if (priced.isEmpty()) {
            item { EmptyState(title = stringResource(R.string.value_empty), body = "") }
            return@LazyColumn
        }
        item {
            Column(modifier = cardModifier()) {
                Text(text = stringResource(R.string.scatter), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                ScatterChart(
                    points = priced.take(20).mapIndexed { index, (_, entry, _) ->
                        ScatterPoint(
                            entry.name,
                            entry.priceUsdPerM ?: 0.0,
                            entry.score,
                            palette[index % palette.size],
                        )
                    },
                )
            }
        }
        itemsIndexed(priced.take(30)) { index, (board, entry, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onOpenModel(board, entry.key) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RankBadge(rank = index + 1)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${entry.vendor} · ${boardName(board)} · \$${entry.priceUsdPerM} / 百万 tokens",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = String.format("%.1f", value),
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = ScoreFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = String.format("%.1f", entry.score),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** 预测擂台：下注预测下周排名，猜对得分（本地积分与准确率）；第二页签是排名预测。 */
@Composable
fun ArenaScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tab by remember { mutableStateOf(0) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.arena), onBack) }
        item {
            SegmentedControl(
                options = listOf(stringResource(R.string.arena), stringResource(R.string.prediction)),
                selectedIndex = tab,
                onSelect = { tab = it },
            )
        }
        if (tab == 0) {
            item { ArenaBetContent(viewModel, onOpenModel) }
        } else {
            item { PredictionContent(viewModel, onOpenModel) }
            item {
                OutlinedButton(onClick = { onNavigate(Routes.PREDICTION) }) {
                    Text(stringResource(R.string.view_prediction))
                }
            }
        }
    }
}

@Composable
fun ArenaBetContent(viewModel: AppViewModel, onOpenModel: (BoardId, String) -> Unit) {
    val snapshots by viewModel.snapshots.collectAsState()
    val stats = viewModel.betStats
    val bets = viewModel.recentBets
    val (haptic, hapticsOn) = rememberHaptics()
    var board by remember { mutableStateOf(BoardId.TEXT) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var predictedRank by remember { mutableStateOf(1) }
    var notice by remember { mutableStateOf<String?>(null) }
    val top10 = snapshots[board]?.entries?.take(10).orEmpty()
    val selected = top10.firstOrNull { it.key == selectedKey }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(modifier = cardModifier()) {
            Text(text = stringResource(R.string.arena_points), style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                Text(
                    text = "${stats.points} 分",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(text = "命中 ${stats.hits} / ${stats.total}", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "${stringResource(R.string.prediction_accuracy)} ${String.format("%.0f%%", stats.accuracy * 100)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Column(modifier = cardModifier()) {
            Text(text = stringResource(R.string.arena_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BoardId.ALL.forEach { b ->
                    val selectedBoard = b == board
                    Text(
                        text = boardName(b),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedBoard) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedBoard) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selectedBoard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                Haptics.tick(haptic, hapticsOn)
                                board = b
                                selectedKey = null
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = stringResource(R.string.arena_choose_model), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            top10.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            Haptics.tap(haptic, hapticsOn)
                            selectedKey = entry.key
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (selectedKey == entry.key) "●" else "○",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(text = entry.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        text = "第 ${entry.rank} 名",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = stringResource(R.string.arena_predicted_rank), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { if (predictedRank > 1) predictedRank-- }) { Text("−") }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.arena_bet, predictedRank),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = ScoreFontFamily),
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(onClick = { if (predictedRank < 10) predictedRank++ }) { Text("+") }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    val entry = selected ?: return@Button
                    viewModel.placeBet(entry.key, entry.name, board, predictedRank)
                    Haptics.confirm(haptic, hapticsOn)
                    notice = stringResource(R.string.arena_bet_placed)
                },
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.arena_place_bet))
            }
            if (notice != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = notice!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        Column(modifier = cardModifier()) {
            Text(text = stringResource(R.string.arena_my_bets), style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            if (bets.isEmpty()) {
                Text(text = stringResource(R.string.arena_no_bets), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                bets.take(10).forEach { bet ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenModel(BoardId.fromKey(bet.boardKey) ?: BoardId.TEXT, bet.modelKey) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = bet.modelName, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "${stringResource(R.string.arena_bet, bet.predictedRank)} · ${bet.targetDate}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = when {
                                !bet.resolved -> stringResource(R.string.arena_pending)
                                bet.hit -> stringResource(R.string.arena_hit)
                                else -> stringResource(R.string.arena_miss)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                !bet.resolved -> MaterialTheme.colorScheme.onSurfaceVariant
                                bet.hit -> AppColors.Up
                                else -> MaterialTheme.colorScheme.error
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 排名预测内容：选榜 → 生成预测 → 下周前十预测列表（带置信度）。 */
@Composable
fun PredictionContent(viewModel: AppViewModel, onOpenModel: (BoardId, String) -> Unit) {
    var board by remember { mutableStateOf(BoardId.TEXT) }
    val (haptic, hapticsOn) = rememberHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(modifier = cardModifier()) {
            Text(text = stringResource(R.string.prediction), style = MaterialTheme.typography.titleLarge)
            Text(
                text = stringResource(R.string.prediction_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BoardId.ALL.forEach { b ->
                    val selectedBoard = b == board
                    Text(
                        text = boardName(b),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedBoard) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedBoard) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selectedBoard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                Haptics.tick(haptic, hapticsOn)
                                board = b
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    Haptics.confirm(haptic, hapticsOn)
                    viewModel.makePrediction(board)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.prediction_generate))
            }
            Text(
                text = stringResource(R.string.prediction_check),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        val predictions = viewModel.predictions
        Column(modifier = cardModifier()) {
            if (predictions.isEmpty()) {
                Text(text = stringResource(R.string.prediction_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                predictions.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenModel(board, p.key) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RankBadge(rank = p.predictedRank)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = p.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${stringResource(R.string.current_rank_label, p.currentRank)} → ${stringResource(R.string.predicted_rank_label, p.predictedRank)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format("%.1f", p.predictedScore),
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = ScoreFontFamily),
                            )
                            Text(
                                text = "${stringResource(R.string.prediction_confidence)} ${String.format("%.0f%%", p.confidence * 100)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 排名预测页（完整版）。 */
@Composable
fun PredictionScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.prediction), onBack) }
        item { PredictionContent(viewModel, onOpenModel) }
    }
}

/** 模型家族谱系：版本换代关系，在榜版本高亮。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilyScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshots by viewModel.snapshots.collectAsState()
    val allNames = remember(snapshots) {
        snapshots.values.flatMap { it.entries.map { e -> e.name } }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.family_tree), onBack) }
        items(Analytics.families()) { family ->
            Column(modifier = cardModifier()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = family.family, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Text(text = family.vendor, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    family.versions.forEach { version ->
                        val present = allNames.any { it.contains(version) }
                        Text(
                            text = version,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (present) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (present) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (present) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 自定义榜单：创建（起名 + 选模型）与管理。 */
@Composable
fun CustomBoardsScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    val (haptic, hapticsOn) = rememberHaptics()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.custom_boards), onBack) }
        item {
            Column(modifier = cardModifier()) {
                Text(text = stringResource(R.string.custom_create), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(stringResource(R.string.custom_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = stringResource(R.string.custom_pick_models), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SearchField(
                    value = viewModel.searchQuery,
                    onValueChange = { viewModel.search(it) },
                    onSearch = { viewModel.search(viewModel.searchQuery) },
                    placeholder = stringResource(R.string.search_hint),
                )
                viewModel.searchResults.take(8).forEach { profile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                Haptics.tap(haptic, hapticsOn)
                                selected = if (profile.key in selected) selected - profile.key else selected + profile.key
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (profile.key in selected) "●" else "○",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Text(text = profile.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(text = profile.vendor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (selected.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.custom_selected, selected.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (name.isNotBlank() && selected.isNotEmpty()) {
                            Haptics.confirm(haptic, hapticsOn)
                            viewModel.addCustomBoard(name.trim(), selected.toList())
                            name = ""
                            selected = emptySet()
                            viewModel.clearSearchQuery()
                        }
                    },
                    enabled = name.isNotBlank() && selected.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.custom_create))
                }
            }
        }
        val boards = viewModel.customBoards
        if (boards.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.custom_board_empty),
                    body = stringResource(R.string.custom_board_empty_body),
                )
            }
        } else {
            items(boards) { board ->
                Column(modifier = cardModifier()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = board.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.delete),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable {
                                Haptics.error(haptic, hapticsOn)
                                viewModel.deleteCustomBoard(board.id)
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val keys = runCatching {
                        moreScreensJson.decodeFromString<List<String>>(board.modelKeysJson)
                    }.getOrDefault(emptyList())
                    keys.forEach { key ->
                        val profile = viewModel.profileFor(key)
                        val entry = profile?.boards?.values?.firstOrNull()
                        val b = profile?.boards?.keys?.firstOrNull()
                        if (entry != null && b != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenModel(b, key) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RankBadge(rank = entry.rank)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(text = entry.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(
                                    text = String.format("%.1f", entry.score),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreFontFamily),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 时间机器：按日期回看历史快照，条形竞速展示当天前十。 */
@Composable
fun HistoryScreen(
    viewModel: AppViewModel,
    board: BoardId,
    onOpenModel: (BoardId, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(board) { viewModel.loadTimeMachineDates(board) }
    val dates = viewModel.timeMachineDates
    val snapshot = viewModel.timeMachineSnapshot
    val selectedDate = viewModel.timeMachineDate
    val palette = listOf(
        AppColors.AccentOrange, MaterialTheme.colorScheme.primary,
        AppColors.AccentPurple, AppColors.AccentGreen, AppColors.Gold,
    )
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar("${stringResource(R.string.time_machine)} · ${boardName(board)}", onBack) }
        item {
            Text(
                text = stringResource(R.string.time_machine_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (dates.isEmpty()) {
            item { EmptyState(title = stringResource(R.string.history_empty), body = "") }
            return@LazyColumn
        }
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                dates.forEach { date ->
                    val selected = date == selectedDate
                    Text(
                        text = date,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                            .clickable { viewModel.loadTimeMachineSnapshot(board, date) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
        snapshot?.let { snap ->
            item {
                Column(modifier = cardModifier()) {
                    Text(
                        text = "${snap.resultDate ?: selectedDate} · ${snap.source}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BarRace(
                        items = snap.entries.take(10).mapIndexed { index, entry ->
                            BarRaceItem(entry.name, entry.score, palette[index % palette.size])
                        },
                    )
                }
            }
            items(snap.entries.take(20)) { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onOpenModel(board, entry.key) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RankBadge(rank = entry.rank)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(text = entry.vendor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = String.format("%.1f", entry.score),
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = ScoreFontFamily),
                    )
                }
            }
        }
    }
}

/** 厂商一览：全部厂商 + 模型数 + 平均分。 */
@Composable
fun VendorsScreen(
    viewModel: AppViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshots by viewModel.snapshots.collectAsState()
    val vendors = remember(snapshots) {
        snapshots.values.flatMap { it.entries }
            .groupBy { it.vendor }
            .map { (vendor, entries) ->
                Triple(vendor, entries.size, entries.map { it.score }.average())
            }.sortedByDescending { it.third }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(stringResource(R.string.vendors), onBack) }
        if (vendors.isEmpty()) {
            item { EmptyState(title = stringResource(R.string.no_data), body = stringResource(R.string.no_data_body)) }
            return@LazyColumn
        }
        items(vendors) { (vendor, count, avg) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onNavigate(Routes.vendor(vendor)) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = vendor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = stringResource(R.string.vendors_count, count),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${stringResource(R.string.vendor_avg)} ${String.format("%.1f", avg)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 厂商页：旗下模型跨榜汇总。 */
@Composable
fun VendorScreen(
    viewModel: AppViewModel,
    vendor: String,
    onOpenModel: (BoardId, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshots by viewModel.snapshots.collectAsState()
    val entries = remember(snapshots, vendor) {
        snapshots.flatMap { (board, snap) ->
            snap.entries.filter { it.vendor == vendor }.map { board to it }
        }.sortedBy { it.second.rank }
    }
    val avg = entries.map { it.second.score }.average().takeIf { entries.isNotEmpty() } ?: 0.0
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { SubPageTopBar(vendor, onBack) }
        item {
            Column(modifier = cardModifier()) {
                Text(
                    text = "${stringResource(R.string.vendors_count, entries.size)} · ${stringResource(R.string.vendor_avg)} ${String.format("%.1f", avg)}",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (entries.isEmpty()) {
            item { EmptyState(title = stringResource(R.string.no_data), body = stringResource(R.string.no_data_body)) }
            return@LazyColumn
        }
        items(entries, key = { (board, entry) -> "${board.key}:${entry.key}" }) { (board, entry) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onOpenModel(board, entry.key) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RankBadge(rank = entry.rank)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = entry.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text(text = boardName(board), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = String.format("%.1f", entry.score),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = ScoreFontFamily),
                )
            }
        }
    }
}
