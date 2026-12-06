package com.hyfbba.airanking.ui.navigation

import android.net.Uri
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.screens.ArenaScreen
import com.hyfbba.airanking.ui.screens.BoardScreen
import com.hyfbba.airanking.ui.screens.CompareScreen
import com.hyfbba.airanking.ui.screens.CustomBoardsScreen
import com.hyfbba.airanking.ui.screens.DetailScreen
import com.hyfbba.airanking.ui.screens.DigestScreen
import com.hyfbba.airanking.ui.screens.FamilyScreen
import com.hyfbba.airanking.ui.screens.FavoritesScreen
import com.hyfbba.airanking.ui.screens.HistoryScreen
import com.hyfbba.airanking.ui.screens.PredictionScreen
import com.hyfbba.airanking.ui.screens.SettingsScreen
import com.hyfbba.airanking.ui.screens.TodayScreen
import com.hyfbba.airanking.ui.screens.ValueBoardScreen
import com.hyfbba.airanking.ui.screens.VendorScreen
import com.hyfbba.airanking.ui.screens.VendorsScreen
import com.hyfbba.airanking.ui.screens.WeeklyScreen
import com.hyfbba.airanking.ui.theme.GlassRoot
import com.hyfbba.airanking.ui.theme.Haptics
import com.hyfbba.airanking.ui.theme.glassPanel
import com.hyfbba.airanking.ui.theme.rememberHaptics
import kotlin.math.roundToInt

/**
 * 二级导航：一级是底部 Tab（今日 / 榜单 / 对比 / 收藏 / 设置），
 * 二级是各页内的子页面（详情、日报、周报、性价比榜、擂台、谱系、自定义榜单、
 * 历史快照 / 时间机器、厂商页、预测）。
 */
object Routes {
    const val TODAY = "today"
    const val BOARDS = "boards"
    const val COMPARE = "compare"
    const val FAVORITES = "favorites"
    const val SETTINGS = "settings"
    const val DIGEST = "digest"
    const val WEEKLY = "weekly"
    const val VALUE = "value"
    const val ARENA = "arena"
    const val FAMILY = "family"
    const val CUSTOM = "custom"
    const val VENDORS = "vendors"
    const val PREDICTION = "prediction"

    fun model(boardKey: String, modelKey: String) =
        "model/$boardKey/${Uri.encode(modelKey)}"
    fun history(boardKey: String) = "history/$boardKey"
    fun vendor(vendor: String) = "vendor/${Uri.encode(vendor)}"

    val MAIN = listOf(TODAY, BOARDS, COMPARE, FAVORITES, SETTINGS)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppRoot(viewModel: AppViewModel) {
    GlassRoot {
        SharedTransitionLayout {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val showBottomBar = currentRoute in Routes.MAIN
            val navigate: (String) -> Unit = { route -> navController.navigate(route) }
            val openModel: (BoardId, String) -> Unit = { board, key ->
                navController.navigate(Routes.model(board.key, key))
            }
            val goBack: () -> Unit = { navController.popBackStack() }

            Scaffold(
                bottomBar = {
                    if (showBottomBar) {
                        GlassTabBar(
                            currentRoute = currentRoute ?: Routes.TODAY,
                            onSelect = { route ->
                                navController.navigate(route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                },
                containerColor = MaterialTheme.colorScheme.background,
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Routes.TODAY,
                    modifier = Modifier.padding(innerPadding),
                ) {
                    composable(Routes.TODAY) {
                        TodayScreen(viewModel, onNavigate = navigate, onOpenModel = openModel)
                    }
                    composable(Routes.BOARDS) {
                        BoardScreen(
                            viewModel = viewModel,
                            onOpenModel = openModel,
                            onNavigate = navigate,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this,
                        )
                    }
                    composable(Routes.COMPARE) {
                        CompareScreen(viewModel, onOpenModel = openModel, onNavigate = navigate)
                    }
                    composable(Routes.FAVORITES) {
                        FavoritesScreen(viewModel, onOpenModel = openModel)
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(viewModel, onNavigate = navigate)
                    }
                    composable(
                        route = "model/{boardKey}/{modelKey}",
                        arguments = listOf(
                            navArgument("boardKey") { type = NavType.StringType },
                            navArgument("modelKey") { type = NavType.StringType },
                        ),
                    ) { entry ->
                        val board = BoardId.fromKey(
                            entry.arguments?.getString("boardKey").orEmpty(),
                        ) ?: BoardId.TEXT
                        val key = Uri.decode(entry.arguments?.getString("modelKey").orEmpty())
                        DetailScreen(
                            viewModel = viewModel,
                            board = board,
                            modelKey = key,
                            onBack = goBack,
                            onNavigate = navigate,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedVisibilityScope = this,
                        )
                    }
                    composable(Routes.DIGEST) {
                        DigestScreen(viewModel, onOpenModel = openModel, onBack = goBack)
                    }
                    composable(Routes.WEEKLY) {
                        WeeklyScreen(viewModel, onBack = goBack)
                    }
                    composable(Routes.VALUE) {
                        ValueBoardScreen(viewModel, onOpenModel = openModel, onBack = goBack)
                    }
                    composable(Routes.ARENA) {
                        ArenaScreen(viewModel, onOpenModel = openModel, onNavigate = navigate, onBack = goBack)
                    }
                    composable(Routes.FAMILY) {
                        FamilyScreen(viewModel, onOpenModel = openModel, onBack = goBack)
                    }
                    composable(Routes.CUSTOM) {
                        CustomBoardsScreen(viewModel, onOpenModel = openModel, onBack = goBack)
                    }
                    composable(Routes.VENDORS) {
                        VendorsScreen(viewModel, onNavigate = navigate, onBack = goBack)
                    }
                    composable(
                        route = "history/{boardKey}",
                        arguments = listOf(navArgument("boardKey") { type = NavType.StringType }),
                    ) { entry ->
                        val board = BoardId.fromKey(
                            entry.arguments?.getString("boardKey").orEmpty(),
                        ) ?: BoardId.TEXT
                        HistoryScreen(viewModel, board = board, onOpenModel = openModel, onBack = goBack)
                    }
                    composable(
                        route = "vendor/{vendor}",
                        arguments = listOf(navArgument("vendor") { type = NavType.StringType }),
                    ) { entry ->
                        val vendor = Uri.decode(entry.arguments?.getString("vendor").orEmpty())
                        VendorScreen(viewModel, vendor = vendor, onOpenModel = openModel, onBack = goBack)
                    }
                    composable(Routes.PREDICTION) {
                        PredictionScreen(viewModel, onOpenModel = openModel, onBack = goBack)
                    }
                }
            }
        }
    }
}

/**
 * 底部毛玻璃 Tab 栏：选中 pill 用弹簧滑动（TG 式），切换时 tick 轻震。
 * 玻璃只用在功能层，内容卡片不用玻璃。
 */
@Composable
private fun GlassTabBar(
    currentRoute: String,
    onSelect: (String) -> Unit,
) {
    val (haptic, hapticsOn) = rememberHaptics()
    val tabs = listOf(
        Routes.TODAY to R.string.tab_today,
        Routes.BOARDS to R.string.tab_boards,
        Routes.COMPARE to R.string.tab_compare,
        Routes.FAVORITES to R.string.tab_favorites,
        Routes.SETTINGS to R.string.tab_settings,
    )
    val selectedIndex = tabs.indexOfFirst { it.first == currentRoute }.coerceAtLeast(0)
    var tabRects by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    val targetRect = tabRects.getOrNull(selectedIndex)
    val pillX by animateIntAsState(
        targetValue = targetRect?.first ?: 0,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "tab-pill-x",
    )
    val pillW by animateIntAsState(
        targetValue = targetRect?.second ?: 0,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "tab-pill-w",
    )
    val density = LocalDensity.current
    val innerPadPx = with(density) { 4.dp.roundToPx() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .glassPanel(RoundedCornerShape(28.dp))
            .padding(4.dp),
    ) {
        if (pillW > 0) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(pillX + innerPadPx, 0) }
                    .size(width = with(density) { pillW.toDp() }, height = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, (route, labelRes) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .onGloballyPositioned { coords ->
                            val rect = coords.positionInParent().x.roundToInt() to coords.size.width
                            val updated = tabRects.toMutableList()
                            while (updated.size <= index) updated.add(0 to 0)
                            updated[index] = rect
                            if (updated != tabRects) tabRects = updated
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            if (index != selectedIndex) {
                                Haptics.tick(haptic, hapticsOn)
                                onSelect(route)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (index == selectedIndex) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (index == selectedIndex) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}
