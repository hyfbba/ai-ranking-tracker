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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.boardName
import com.hyfbba.airanking.ui.components.EmptyState
import com.hyfbba.airanking.ui.components.RadarChart
import com.hyfbba.airanking.ui.components.RadarSeries
import com.hyfbba.airanking.ui.components.SearchField
import com.hyfbba.airanking.ui.theme.AppColors
import com.hyfbba.airanking.ui.theme.Haptics
import com.hyfbba.airanking.ui.theme.ScoreFontFamily
import com.hyfbba.airanking.ui.theme.rememberHaptics

/**
 * 对比页：最多同时对比 3 个模型。
 * 六维雷达重叠对比 + 各榜分数对照表。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val compareKeys by viewModel.compareKeys.collectAsState()
    val (haptic, hapticsOn) = rememberHaptics()
    var showAddSheet by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val profiles = compareKeys.mapNotNull { viewModel.profileFor(it) }
    val radarColors = listOf(
        MaterialTheme.colorScheme.primary,
        AppColors.AccentOrange,
        AppColors.AccentPurple,
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.tab_compare),
                    style = MaterialTheme.typography.displayLarge,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { showAddSheet = true }) {
                    Text(stringResource(R.string.compare_add))
                }
            }
        }

        if (profiles.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.compare_empty),
                    body = stringResource(R.string.compare_empty_body),
                    action = {
                        Button(onClick = { showAddSheet = true }) {
                            Text(stringResource(R.string.compare_add))
                        }
                    },
                )
            }
            return@LazyColumn
        }

        // 已选模型卡片
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEachIndexed { index, profile ->
                    val entry = profile.boards.values.first()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable {
                                onOpenModel(profile.boards.keys.first(), profile.key)
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 颜色点
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(radarColors[index % radarColors.size])
                                .padding(6.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = profile.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(text = profile.vendor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = String.format("%.1f", entry.score),
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = ScoreFontFamily),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "✕",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable {
                                Haptics.tap(haptic, hapticsOn)
                                viewModel.removeCompare(profile.key)
                            },
                        )
                    }
                }
            }
        }

        // 六维雷达重叠对比
        if (profiles.size >= 2) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.compare_radar),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.align(Alignment.Start),
                    )
                    val series = profiles.mapIndexedNotNull { index, profile ->
                        val first = profile.boards.values.firstOrNull() ?: return@mapIndexedNotNull null
                        radarValuesFor(first)?.let {
                            RadarSeries(profile.name, it, radarColors[index % radarColors.size])
                        }
                    }
                    if (series.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_subscores),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        RadarChart(
                            dimensions = stringResource(R.string.radar_dims).split("、", ", "),
                            series = series,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        series.forEach { s ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(s.color)
                                        .padding(5.dp),
                                )
                                Text(text = s.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // 各榜分数对照表
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
            ) {
                Text(text = stringResource(R.string.compare_scores), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                val boards = profiles.flatMap { it.boards.keys }.distinct()
                boards.forEach { board ->
                    Text(
                        text = boardName(board),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    profiles.forEach { profile ->
                        val e: BoardEntry? = profile.boards[board]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = profile.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                text = e?.let { stringResource(R.string.compare_rank_score, it.rank, it.score) }
                                    ?: "—",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreFontFamily),
                                color = if (e == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        if (notice != null) {
            item {
                Text(
                    text = notice!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    // 添加模型底部弹出卡片
    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false; viewModel.clearSearchQuery() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(text = stringResource(R.string.search_models_hint), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                SearchField(
                    value = viewModel.searchQuery,
                    onValueChange = { viewModel.search(it) },
                    onSearch = { viewModel.search(viewModel.searchQuery) },
                    placeholder = stringResource(R.string.search_hint),
                )
                Spacer(modifier = Modifier.height(12.dp))
                viewModel.searchResults.take(10).forEach { profile ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (viewModel.addCompare(profile.key)) {
                                    Haptics.confirm(haptic, hapticsOn)
                                    showAddSheet = false
                                    viewModel.clearSearchQuery()
                                } else {
                                    Haptics.error(haptic, hapticsOn)
                                    notice = stringResource(R.string.compare_full)
                                    showAddSheet = false
                                }
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = profile.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(text = profile.vendor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = if (profile.key in compareKeys) "✓" else "+",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
