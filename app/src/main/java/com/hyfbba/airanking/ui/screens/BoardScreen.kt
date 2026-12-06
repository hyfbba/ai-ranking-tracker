package com.hyfbba.airanking.ui.screens

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.BoardStatus
import com.hyfbba.airanking.data.EntryDelta
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.SortMode
import com.hyfbba.airanking.ui.boardName
import com.hyfbba.airanking.ui.components.EmptyState
import com.hyfbba.airanking.ui.components.ErrorState
import com.hyfbba.airanking.ui.components.ModelRow
import com.hyfbba.airanking.ui.components.SearchField
import com.hyfbba.airanking.ui.components.SkeletonList
import com.hyfbba.airanking.ui.theme.Haptics
import com.hyfbba.airanking.ui.theme.rememberHaptics
import com.hyfbba.airanking.ui.theme.staggerEntrance
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * 榜单页：7 个榜横向滑动切换（与底部 Tab 联动）+ 厂商筛选 + 排序方式 + 历史快照入口 + 搜索。
 * 二级菜单：榜单切换 + 厂商筛选 + 排序方式 + 历史快照入口。
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
    onNavigate: (String) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    modifier: Modifier = Modifier,
) {
    val snapshots by viewModel.snapshots.collectAsState()
    val statuses by viewModel.statuses.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val selectedBoard = viewModel.selectedBoard
    val selectedIndex = BoardId.ALL.indexOf(selectedBoard)
    val pagerState = rememberPagerState(pageCount = { BoardId.ALL.size })
    val (haptic, hapticsOn) = rememberHaptics()
    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            viewModel.selectBoard(BoardId.ALL[page])
        }
    }
    LaunchedEffect(selectedIndex) {
        if (pagerState.currentPage != selectedIndex) {
            pagerState.animateScrollToPage(selectedIndex)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 大标题
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tab_boards),
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showSearch = true }) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search_hint))
            }
            IconButton(onClick = { onNavigate("history/${selectedBoard.key}") }) {
                Icon(Icons.Default.History, contentDescription = stringResource(R.string.history_snapshot))
            }
            Box {
                IconButton(onClick = { showSortMenu = true }) {
                    Icon(Icons.Default.Sort, contentDescription = stringResource(R.string.sort_by))
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sort_score)) },
                        onClick = { viewModel.setSortMode(SortMode.SCORE); showSortMenu = false },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sort_delta)) },
                        onClick = { viewModel.setSortMode(SortMode.DELTA); showSortMenu = false },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.sort_vendor)) },
                        onClick = { viewModel.setSortMode(SortMode.VENDOR); showSortMenu = false },
                    )
                }
            }
        }

        // 榜单切换 chips（可横向滚动）
        val chipScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(chipScroll)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BoardId.ALL.forEachIndexed { index, board ->
                val selected = index == selectedIndex
                Text(
                    text = boardName(board),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        )
                        .clickable {
                            Haptics.tick(haptic, hapticsOn)
                            viewModel.selectBoard(board)
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = viewModel.isRefreshing,
            onRefresh = { viewModel.refreshBoard(selectedBoard) },
            state = pullState,
            modifier = Modifier.fillMaxSize(),
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                val board = BoardId.ALL[page]
                BoardPage(
                    board = board,
                    viewModel = viewModel,
                    snapshots = snapshots,
                    statuses = statuses,
                    favorites = favorites,
                    onOpenModel = onOpenModel,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                )
            }
        }
    }

    // 搜索底部弹出卡片
    if (showSearch) {
        ModalBottomSheet(
            onDismissRequest = { showSearch = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            SearchSheetContent(
                viewModel = viewModel,
                onOpenModel = { board, key ->
                    showSearch = false
                    onOpenModel(board, key)
                },
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun BoardPage(
    board: BoardId,
    viewModel: AppViewModel,
    snapshots: Map<BoardId, com.hyfbba.airanking.data.BoardSnapshot>,
    statuses: Map<BoardId, BoardStatus>,
    favorites: Set<String>,
    onOpenModel: (BoardId, String) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
) {
    val snap = snapshots[board]
    val status = statuses[board]
    val entries = snap?.entries.orEmpty()
    val digest = viewModel.digests[board]
    val deltaMap: Map<String, EntryDelta> = remember(digest) {
        val map = mutableMapOf<String, EntryDelta>()
        digest?.let {
            (it.rises + it.falls).forEach { d -> map[d.entry.key] = d }
            it.newEntries.forEach { e -> map[e.key] = EntryDelta(e, null, null, true) }
        }
        map
    }
    val vendors = remember(entries) { entries.map { it.vendor }.distinct().sorted() }
    val vendorFilter = viewModel.vendorFilter
    val sortMode = viewModel.sortMode
    val sparkLines = viewModel.sparkLines

    val filtered = remember(entries, vendorFilter, sortMode, deltaMap) {
        var list = entries
        vendorFilter?.let { v -> list = list.filter { it.vendor == v } }
        when (sortMode) {
            SortMode.SCORE -> list.sortedBy { it.rank }
            SortMode.DELTA -> list.sortedByDescending { abs(deltaMap[it.key]?.rankDelta ?: 0) }
            SortMode.VENDOR -> list.sortedBy { it.vendor }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 来源与更新时间
        item {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                val sourceText = when {
                    snap == null -> stringResource(R.string.no_data)
                    status?.state == BoardStatus.State.STALE_CACHE -> "${snap.source} · ${stringResource(R.string.cached_shown)}"
                    status?.state == BoardStatus.State.SEED -> "${snap.source} · ${stringResource(R.string.seed_shown)}"
                    else -> snap.source
                }
                Text(
                    text = sourceText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                snap?.let {
                    val timeText = it.fetchedAt.let { ms ->
                        DateTimeFormatter.ofPattern("MM月dd日 HH:mm")
                            .withZone(ZoneId.systemDefault())
                            .format(Instant.ofEpochMilli(ms))
                    }
                    val dateText = it.resultDate?.let { d -> " · ${stringResource(R.string.result_date)} $d" } ?: ""
                    Text(
                        text = "${stringResource(R.string.updated_at)} $timeText$dateText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 厂商筛选
        if (vendors.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        label = stringResource(R.string.all),
                        selected = vendorFilter == null,
                        onClick = { viewModel.setVendorFilter(null) },
                    )
                    vendors.forEach { vendor ->
                        FilterChip(
                            label = vendor,
                            selected = vendorFilter == vendor,
                            onClick = { viewModel.setVendorFilter(vendor) },
                        )
                    }
                }
            }
        }

        when {
            entries.isEmpty() && status?.state == BoardStatus.State.LOADING -> {
                item { SkeletonList() }
            }
            entries.isEmpty() && status?.state == BoardStatus.State.FAILED -> {
                item {
                    ErrorState(
                        message = status.error ?: stringResource(R.string.load_failed),
                        onRetry = { viewModel.refreshBoard(board) },
                    )
                }
            }
            entries.isEmpty() -> {
                item {
                    EmptyState(
                        title = stringResource(R.string.no_data),
                        body = stringResource(R.string.no_data_body),
                        action = {
                            androidx.compose.material3.Button(onClick = { viewModel.refreshBoard(board) }) {
                                Text(stringResource(R.string.retry))
                            }
                        },
                    )
                }
            }
            else -> {
                itemsIndexed(filtered, key = { _, e -> e.key }) { index, entry ->
                    val titleModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                        with(sharedTransitionScope) {
                            Modifier.sharedElement(
                                rememberSharedContentState(key = "model-name-${entry.key}"),
                                animatedVisibilityScope,
                            )
                        }
                    } else {
                        Modifier
                    }
                    ModelRow(
                        entry = entry,
                        delta = deltaMap[entry.key],
                        sparkPoints = sparkLines[entry.key].orEmpty(),
                        isFavorite = entry.key in favorites,
                        onClick = { onOpenModel(board, entry.key) },
                        onToggleFavorite = { viewModel.toggleFavorite(entry.key) },
                        index = index,
                        titleModifier = titleModifier,
                        modifier = Modifier.staggerEntrance(index),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun SearchSheetContent(
    viewModel: AppViewModel,
    onOpenModel: (BoardId, String) -> Unit,
) {
    val results = viewModel.searchResults
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text = stringResource(R.string.search_hint), style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(12.dp))
        SearchField(
            value = viewModel.searchQuery,
            onValueChange = { viewModel.search(it) },
            onSearch = { viewModel.search(viewModel.searchQuery) },
            placeholder = stringResource(R.string.search_hint),
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (viewModel.searchQuery.isBlank()) {
            if (viewModel.searchHistoryList.isNotEmpty()) {
                Text(text = stringResource(R.string.search_history), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                viewModel.searchHistoryList.take(5).forEach { item ->
                    Text(
                        text = item.query,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.search(item.query) }
                            .padding(vertical = 8.dp),
                    )
                }
            }
            if (viewModel.recentViews.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = stringResource(R.string.recent_views), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                viewModel.recentViews.take(5).forEach { item ->
                    Text(
                        text = item.modelName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                BoardId.fromKey(item.boardKey)?.let { onOpenModel(it, item.modelKey) }
                            }
                            .padding(vertical = 8.dp),
                    )
                }
            }
        } else if (results.isEmpty()) {
            Text(
                text = stringResource(R.string.search_no_result),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            results.take(10).forEach { profile ->
                val board = profile.boards.keys.first()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenModel(board, profile.key) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = profile.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(text = profile.vendor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(text = boardName(board), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
}
