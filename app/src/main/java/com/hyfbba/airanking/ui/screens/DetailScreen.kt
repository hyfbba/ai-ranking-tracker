package com.hyfbba.airanking.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.HistoryPoint
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.boardName
import com.hyfbba.airanking.ui.components.AnimatedScore
import com.hyfbba.airanking.ui.components.DeltaChip
import com.hyfbba.airanking.ui.components.EmptyState
import com.hyfbba.airanking.ui.components.LineChart
import com.hyfbba.airanking.ui.components.RadarChart
import com.hyfbba.airanking.ui.components.RadarSeries
import com.hyfbba.airanking.ui.components.RankBadge
import com.hyfbba.airanking.ui.components.SegmentedControl
import com.hyfbba.airanking.ui.navigation.Routes
import com.hyfbba.airanking.ui.theme.AppColors
import com.hyfbba.airanking.ui.theme.Haptics
import com.hyfbba.airanking.ui.theme.ScoreFontFamily
import com.hyfbba.airanking.ui.theme.rememberHaptics
import kotlinx.coroutines.delay

/**
 * 模型详情：子页签 总览 / 分项分数 / 历史曲线 / 参数档案。
 * 共享元素过渡：模型名从榜单行变形进入详情页。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun DetailScreen(
    viewModel: AppViewModel,
    board: BoardId,
    modelKey: String,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = remember(modelKey) { viewModel.profileFor(modelKey) }
    val entry = profile?.boards?.get(board) ?: profile?.boards?.values?.firstOrNull()
    val favorites by viewModel.favorites.collectAsState()
    val compareKeys by viewModel.compareKeys.collectAsState()
    val (haptic, hapticsOn) = rememberHaptics()
    var tab by remember { mutableStateOf(0) }
    var rangeDays by remember { mutableStateOf(30) }
    var history by remember { mutableStateOf<List<HistoryPoint>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(modelKey, board) {
        if (entry != null) viewModel.recordView(modelKey, entry.name, board)
    }
    LaunchedEffect(modelKey, board, rangeDays) {
        history = viewModel.historyFor(modelKey, board, rangeDays)
    }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2500)
            notice = null
        }
    }

    val digest = viewModel.digests[board]
    val delta = remember(digest, modelKey) {
        digest?.let { (it.rises + it.falls).firstOrNull { d -> d.entry.key == modelKey } }
    }
    val isNew = digest?.newEntries?.any { it.key == modelKey } == true

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 顶栏：返回 + 分享
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                Spacer(modifier = Modifier.weight(1f))
                if (entry != null) {
                    Text(
                        text = stringResource(R.string.share),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                Haptics.tap(haptic, hapticsOn)
                                val file = viewModel.shareModelFile(context, modelKey, board, boardName(board))
                                if (file != null) {
                                    val uri = FileProvider.getUriForFile(
                                        context, "${context.packageName}.fileprovider", file,
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)))
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            }
        }

        if (entry == null) {
            item {
                EmptyState(
                    title = stringResource(R.string.model_not_found),
                    body = stringResource(R.string.no_data_body),
                    action = {
                        Button(onClick = onBack) { Text(stringResource(R.string.back)) }
                    },
                )
            }
            return@LazyColumn
        }

        // 头部：排名 + 模型名（共享元素）+ 厂商
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RankBadge(rank = entry.rank)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val nameModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
                            with(sharedTransitionScope) {
                                Modifier.sharedElement(
                                    rememberSharedContentState(key = "model-name-$modelKey"),
                                    animatedVisibilityScope,
                                )
                            }
                        } else {
                            Modifier
                        }
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = nameModifier,
                        )
                        Text(
                            text = entry.vendor,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                onNavigate(Routes.vendor(entry.vendor))
                            },
                        )
                    }
                    Text(
                        text = if (modelKey in favorites) "★" else "☆",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (modelKey in favorites) AppColors.Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable {
                            Haptics.confirm(haptic, hapticsOn)
                            viewModel.toggleFavorite(modelKey)
                        },
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    AnimatedScore(
                        score = entry.score,
                        format = "%.1f",
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.score),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (isNew) {
                        Text(text = "NEW", style = MaterialTheme.typography.labelMedium, color = AppColors.New, fontWeight = FontWeight.Bold)
                    } else {
                        DeltaChip(delta = delta)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row {
                    entry.scoreLower?.let { lo ->
                        entry.scoreUpper?.let { hi ->
                            Text(
                                text = "${stringResource(R.string.ci)} ${String.format("%.1f", lo)} – ${String.format("%.1f", hi)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                        }
                    }
                    entry.battles?.let {
                        Text(
                            text = "${stringResource(R.string.battles)} ${"%,d".format(it)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            Haptics.confirm(haptic, hapticsOn)
                            viewModel.toggleFavorite(modelKey)
                        },
                    ) {
                        Text(
                            if (modelKey in favorites) stringResource(R.string.unfollow) else stringResource(R.string.follow),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (modelKey in compareKeys) {
                                viewModel.removeCompare(modelKey)
                                notice = stringResource(R.string.removed_from_compare)
                            } else if (!viewModel.addCompare(modelKey)) {
                                Haptics.error(haptic, hapticsOn)
                                notice = stringResource(R.string.compare_full)
                            } else {
                                Haptics.confirm(haptic, hapticsOn)
                                notice = stringResource(R.string.added_to_compare)
                            }
                        },
                    ) {
                        Text(
                            if (modelKey in compareKeys) stringResource(R.string.in_compare) else stringResource(R.string.add_to_compare),
                        )
                    }
                    if (entry.url != null) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, entry.url.toUri()))
                            },
                        ) { Text(stringResource(R.string.official_site)) }
                    }
                }
                if (notice != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = notice!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // 子页签
        item {
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.tab_overview),
                    stringResource(R.string.tab_subscores),
                    stringResource(R.string.tab_history),
                    stringResource(R.string.tab_params),
                ),
                selectedIndex = tab,
                onSelect = { tab = it },
            )
        }

        when (tab) {
            0 -> {
                // 总览：能力雷达 + 所在榜单
                val radarValues = radarValuesFor(entry)
                if (radarValues != null) {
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
                                text = stringResource(R.string.radar),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.align(Alignment.Start),
                            )
                            RadarChart(
                                dimensions = stringResource(R.string.radar_dims).split("、", ", "),
                                series = listOf(
                                    RadarSeries(
                                        entry.name,
                                        radarValues,
                                        MaterialTheme.colorScheme.primary,
                                    ),
                                ),
                            )
                        }
                    }
                }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp),
                    ) {
                        Text(text = stringResource(R.string.model_on_boards), style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(8.dp))
                        profile.boards.forEach { (b, e) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (b != board) onNavigate(Routes.model(b.key, modelKey))
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(text = boardName(b), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text(
                                    text = stringResource(R.string.rank_n, e.rank),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = String.format("%.1f", e.score),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreFontFamily),
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                // 分项分数
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp),
                    ) {
                        if (entry.subscores.isEmpty()) {
                            EmptyState(title = stringResource(R.string.no_subscores), body = "")
                        } else {
                            entry.subscores.entries.sortedByDescending { it.value }.forEach { (key, value) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = subscoreLabel(key),
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.width(110.dp),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((value / 100.0).toFloat().coerceIn(0f, 1f))
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = String.format("%.1f", value),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScoreFontFamily),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                // 历史曲线：7 / 30 / 90 天切换
                item {
                    SegmentedControl(
                        options = listOf(
                            stringResource(R.string.range_7d),
                            stringResource(R.string.range_30d),
                            stringResource(R.string.range_90d),
                        ),
                        selectedIndex = when (rangeDays) {
                            7 -> 0
                            90 -> 2
                            else -> 1
                        },
                        onSelect = { rangeDays = listOf(7, 30, 90)[it] },
                    )
                }
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp),
                    ) {
                        Text(text = stringResource(R.string.score_history), style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (history.size < 2) {
                            EmptyState(title = stringResource(R.string.no_history), body = "")
                        } else {
                            LineChart(points = history.map { it.date to it.score })
                            Spacer(modifier = Modifier.height(8.dp))
                            val best = history.minByOrNull { it.rank }
                            val worst = history.maxByOrNull { it.rank }
                            Text(
                                text = stringResource(R.string.rank_best_worst, best?.rank ?: 0, worst?.rank ?: 0),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            3 -> {
                // 参数档案：只展示有的数据，绝不编造
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(16.dp),
                    ) {
                        val rows = listOfNotNull(
                            entry.contextLength?.let { stringResource(R.string.context_length) to "%,d".format(it) },
                            entry.priceUsdPerM?.let {
                                stringResource(R.string.price) to "$${it} ${stringResource(R.string.price_per_m)}"
                            },
                            entry.license?.let { stringResource(R.string.license) to it },
                            entry.releaseDate?.let { stringResource(R.string.release_date) to it },
                            entry.effort?.let { stringResource(R.string.param_effort) to it },
                            entry.index?.let { stringResource(R.string.param_index) to String.format("%.1f", it) },
                        )
                        if (rows.isEmpty()) {
                            EmptyState(title = stringResource(R.string.no_params), body = "")
                        } else {
                            rows.forEach { (label, value) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(text = value, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 分项分数标签：按当前语言显示（英文原键与中文键都归一到同一资源）。 */
@Composable
fun subscoreLabel(key: String): String {
    val res = when (key) {
        "Hard Prompts", "难题提示", "幻觉控制" -> R.string.sub_hard_prompts
        "Coding", "代码", "智能体编程" -> R.string.sub_coding
        "Math", "数学", "数理推理" -> R.string.sub_math
        "Creative Writing", "写作" -> R.string.sub_creative
        "Instruction Following", "指令跟随", "精准指令跟随" -> R.string.sub_instruction
        "Longer Query", "长查询", "长文本" -> R.string.sub_longer
        "Multi-Turn", "多轮对话" -> R.string.sub_multiturn
        else -> null
    }
    return if (res != null) stringResource(res) else key
}

/** 六维雷达值（代码、数学、写作、推理、指令跟随、长文本），0–100 归一化到 0–1。 */
fun radarValuesFor(entry: BoardEntry): List<Float>? {
    if (entry.subscores.isEmpty()) return null
    val byDim = mutableMapOf<String, Double>()
    for ((key, value) in entry.subscores) {
        val dim = when (key) {
            "Coding", "代码", "智能体编程" -> "代码"
            "Math", "数学", "数理推理" -> "数学"
            "Creative Writing", "写作" -> "写作"
            "Hard Prompts", "难题提示", "幻觉控制" -> "推理"
            "Instruction Following", "指令跟随", "精准指令跟随" -> "指令跟随"
            "Longer Query", "长查询", "长文本" -> "长文本"
            else -> null
        }
        if (dim != null) byDim[dim] = value
    }
    if (byDim.size < 3) return null
    return listOf("代码", "数学", "写作", "推理", "指令跟随", "长文本").map {
        ((byDim[it] ?: 50.0) / 100.0).toFloat().coerceIn(0f, 1f)
    }
}
