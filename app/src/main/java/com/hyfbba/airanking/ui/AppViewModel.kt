package com.hyfbba.airanking.ui

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.hyfbba.airanking.AiRankingApp
import com.hyfbba.airanking.BuildConfig
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.Analytics
import com.hyfbba.airanking.data.BetStats
import com.hyfbba.airanking.data.BoardId
import com.hyfbba.airanking.data.BoardSnapshot
import com.hyfbba.airanking.data.CacheManager
import com.hyfbba.airanking.data.FollowAlert
import com.hyfbba.airanking.data.ModelProfile
import com.hyfbba.airanking.data.ShareCard
import com.hyfbba.airanking.data.UpdateChecker
import com.hyfbba.airanking.data.local.BetEntity
import com.hyfbba.airanking.data.local.CustomBoardEntity
import com.hyfbba.airanking.data.local.RecentViewEntity
import com.hyfbba.airanking.data.local.SearchHistoryEntity
import com.hyfbba.airanking.widget.RankingWidget
import com.hyfbba.airanking.work.scheduleDailyRefresh
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class SettingsState(
    val accent: String = "blue",
    val themeMode: String = "system",
    val language: String = "system",
    val smoothMode: String = "auto",
    val hapticsEnabled: Boolean = true,
    val alertThreshold: Int = 10,
    val retentionDays: Int = 90,
    val autoRefresh: Boolean = false,
    val notifyEnabled: Boolean = true,
    val updateCheckAuto: Boolean = true,
)

enum class SortMode { SCORE, DELTA, VENDOR }

class AppViewModel(private val app: AiRankingApp) : ViewModel() {
    private val repo = app.repository
    private val prefs = app.prefs

    val snapshots: StateFlow<Map<BoardId, BoardSnapshot>> = repo.snapshots
    val statuses = repo.statuses

    val settings: StateFlow<SettingsState> = combine(
        prefs.accent, prefs.themeMode, prefs.language, prefs.smoothMode,
        prefs.hapticsEnabled, prefs.alertThreshold, prefs.retentionDays,
        prefs.autoRefresh, prefs.notifyEnabled, prefs.updateCheckAuto,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SettingsState(
            accent = values[0] as String,
            themeMode = values[1] as String,
            language = values[2] as String,
            smoothMode = values[3] as String,
            hapticsEnabled = values[4] as Boolean,
            alertThreshold = values[5] as Int,
            retentionDays = values[6] as Int,
            autoRefresh = values[7] as Boolean,
            notifyEnabled = values[8] as Boolean,
            updateCheckAuto = values[9] as Boolean,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsState())

    val favorites: StateFlow<Set<String>> =
        prefs.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val compareKeys: StateFlow<Set<String>> =
        prefs.compareKeys.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    var selectedBoard by mutableStateOf(BoardId.TEXT)
        private set
    var vendorFilter by mutableStateOf<String?>(null)
        private set
    var sortMode by mutableStateOf(SortMode.SCORE)
        private set
    var searchQuery by mutableStateOf("")
        private set
    var searchResults by mutableStateOf<List<ModelProfile>>(emptyList())
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var digests by mutableStateOf<Map<BoardId, Analytics.Digest?>>(emptyMap())
        private set
    var alerts by mutableStateOf<List<FollowAlert>>(emptyList())
        private set
    var sparkLines by mutableStateOf<Map<String, List<Float>>>(emptyMap())
        private set
    var updateInfo by mutableStateOf<UpdateChecker.UpdateInfo?>(null)
        private set
    var cacheSizeText by mutableStateOf("")
        private set
    var lastFreedText by mutableStateOf<String?>(null)
        private set
    var predictions by mutableStateOf<List<Analytics.PredictedEntry>>(emptyList())
        private set
    var betStats by mutableStateOf(BetStats(0, 0, 0, 0.0))
        private set
    var recentBets by mutableStateOf<List<BetEntity>>(emptyList())
        private set
    var recentViews by mutableStateOf<List<RecentViewEntity>>(emptyList())
        private set
    var searchHistoryList by mutableStateOf<List<SearchHistoryEntity>>(emptyList())
        private set
    var customBoards by mutableStateOf<List<CustomBoardEntity>>(emptyList())
        private set
    var weeklySummary by mutableStateOf("")
        private set
    var timeMachineDates by mutableStateOf<List<String>>(emptyList())
        private set
    var timeMachineSnapshot by mutableStateOf<BoardSnapshot?>(null)
        private set
    var timeMachineDate by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            repo.init()
            repo.pruneCache()
            applyLanguage(settings.value.language)
            refreshAll()
            loadDigests()
            loadAlerts()
            loadSparkLines(selectedBoard)
            loadRecentAndHistory()
            loadCustomBoards()
            loadBetStats()
            loadWeeklySummary()
            refreshCacheSize()
            if (settings.value.updateCheckAuto) checkUpdate()
        }
        viewModelScope.launch {
            prefs.language.collect { applyLanguage(it) }
        }
        viewModelScope.launch {
            prefs.autoRefresh.collect { scheduleDailyRefresh(app, it) }
        }
    }

    /** 语言切换：立即生效（Activity 重建，不是 App 重启）；默认中文优先。 */
    private fun applyLanguage(language: String) {
        val locale = when (language) {
            "en" -> Locale.ENGLISH
            "zh" -> Locale.SIMPLIFIED_CHINESE
            else -> if (Locale.getDefault().language == "en") Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE
        }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.create(locale))
    }

    fun refreshAll() {
        viewModelScope.launch {
            isRefreshing = true
            repo.refreshAll()
            isRefreshing = false
            loadDigests()
            loadAlerts()
            loadSparkLines(selectedBoard)
            refreshCacheSize()
            RankingWidget.updateAll(app)
        }
    }

    fun refreshBoard(board: BoardId) {
        viewModelScope.launch {
            isRefreshing = true
            repo.refreshBoard(board)
            isRefreshing = false
            loadDigests()
            loadAlerts()
            loadSparkLines(board)
            RankingWidget.updateAll(app)
        }
    }

    fun selectBoard(board: BoardId) {
        selectedBoard = board
        vendorFilter = null
        loadSparkLines(board)
    }

    fun setVendorFilter(vendor: String?) {
        vendorFilter = vendor
    }

    fun setSortMode(mode: SortMode) {
        sortMode = mode
    }

    fun toggleFavorite(key: String) {
        viewModelScope.launch {
            val current = favorites.value
            prefs.setFavorites(if (key in current) current - key else current + key)
        }
    }

    /** 对比最多 3 个；满了返回 false。 */
    fun addCompare(key: String): Boolean {
        val current = compareKeys.value
        if (key in current) return true
        if (current.size >= 3) return false
        viewModelScope.launch { prefs.setCompareKeys(current + key) }
        return true
    }

    fun removeCompare(key: String) {
        viewModelScope.launch { prefs.setCompareKeys(compareKeys.value - key) }
    }

    fun search(query: String) {
        searchQuery = query
        searchResults = repo.searchAll(query)
        if (query.isNotBlank()) {
            viewModelScope.launch {
                repo.recordSearch(query)
                loadRecentAndHistory()
            }
        }
    }

    fun clearSearchQuery() {
        searchQuery = ""
        searchResults = emptyList()
    }

    private fun loadDigests() {
        viewModelScope.launch {
            val map = mutableMapOf<BoardId, Analytics.Digest?>()
            for (board in BoardId.ALL) {
                map[board] = repo.digest(board)
            }
            digests = map
        }
    }

    private fun loadAlerts() {
        viewModelScope.launch {
            alerts = repo.checkFollowedAlerts(settings.value.alertThreshold)
        }
    }

    fun loadSparkLines(board: BoardId) {
        viewModelScope.launch {
            val snap = repo.snapshotFor(board) ?: return@launch
            val map = mutableMapOf<String, List<Float>>()
            for (entry in snap.entries.take(20)) {
                val points = repo.historyPoints(entry.key, board, 7)
                if (points.size >= 2) {
                    map[entry.key] = points.map { it.score.toFloat() }
                }
            }
            sparkLines = map
        }
    }

    fun recordView(modelKey: String, modelName: String, board: BoardId) {
        viewModelScope.launch {
            repo.recordView(modelKey, modelName, board)
            loadRecentAndHistory()
        }
    }

    private fun loadRecentAndHistory() {
        viewModelScope.launch {
            recentViews = repo.recentViews()
            searchHistoryList = repo.searchHistory()
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repo.clearSearchHistory()
            loadRecentAndHistory()
        }
    }

    private fun loadCustomBoards() {
        viewModelScope.launch { customBoards = repo.customBoards() }
    }

    fun addCustomBoard(name: String, modelKeys: List<String>) {
        viewModelScope.launch {
            repo.addCustomBoard(name, modelKeys)
            loadCustomBoards()
        }
    }

    fun deleteCustomBoard(id: String) {
        viewModelScope.launch {
            repo.deleteCustomBoard(id)
            loadCustomBoards()
        }
    }

    fun makePrediction(board: BoardId) {
        viewModelScope.launch {
            predictions = repo.makePrediction(board)
        }
    }

    fun placeBet(modelKey: String, modelName: String, board: BoardId, predictedRank: Int) {
        viewModelScope.launch {
            repo.placeBet(modelKey, modelName, board, predictedRank)
            loadBetStats()
        }
    }

    private fun loadBetStats() {
        viewModelScope.launch {
            betStats = repo.betStats()
            recentBets = repo.recentBets()
        }
    }

    private fun loadWeeklySummary() {
        viewModelScope.launch {
            val ds = BoardId.ALL.mapNotNull { repo.digest(it) }
            weeklySummary = Analytics.weeklySummary(ds)
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            cacheSizeText = CacheManager.formatMb(repo.cacheSizeBytes())
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = repo.clearCache()
            lastFreedText = app.getString(R.string.cache_freed, CacheManager.formatMb(freed))
            refreshCacheSize()
        }
    }

    fun checkUpdate() {
        viewModelScope.launch {
            UpdateChecker.check(app.okHttp, BuildConfig.VERSION_NAME)?.let { updateInfo = it }
        }
    }

    fun dismissUpdate() {
        updateInfo = null
    }

    // ---- 设置 ----
    fun setAccent(value: String) = viewModelScope.launch { prefs.setAccent(value) }
    fun setThemeMode(value: String) = viewModelScope.launch { prefs.setThemeMode(value) }
    fun setLanguage(value: String) = viewModelScope.launch { prefs.setLanguage(value) }
    fun setSmoothMode(value: String) = viewModelScope.launch { prefs.setSmoothMode(value) }
    fun setHapticsEnabled(value: Boolean) = viewModelScope.launch { prefs.setHapticsEnabled(value) }
    fun setAlertThreshold(value: Int) = viewModelScope.launch {
        prefs.setAlertThreshold(value)
        loadAlerts()
    }
    fun setRetentionDays(value: Int) = viewModelScope.launch {
        prefs.setRetentionDays(value)
        repo.pruneCache()
        refreshCacheSize()
    }
    fun setAutoRefresh(value: Boolean) = viewModelScope.launch { prefs.setAutoRefresh(value) }
    fun setNotifyEnabled(value: Boolean) = viewModelScope.launch { prefs.setNotifyEnabled(value) }
    fun setUpdateCheckAuto(value: Boolean) = viewModelScope.launch { prefs.setUpdateCheckAuto(value) }

    suspend fun historyFor(modelKey: String, board: BoardId, days: Int) =
        repo.historyPoints(modelKey, board, days)

    fun profileFor(key: String): ModelProfile? = repo.modelProfile(key)

    fun loadTimeMachineDates(board: BoardId) {
        viewModelScope.launch {
            timeMachineDates = repo.snapshotDates(board)
            timeMachineDates.firstOrNull()?.let { loadTimeMachineSnapshot(board, it) }
        }
    }

    fun loadTimeMachineSnapshot(board: BoardId, date: String) {
        viewModelScope.launch {
            timeMachineDate = date
            timeMachineSnapshot = repo.snapshotOn(board, date)
        }
    }

    // ---- 分享 ----
    fun shareBoardFile(context: Context, board: BoardId, boardName: String): File? {
        val snap = snapshots.value[board] ?: return null
        return ShareCard.renderBoardCard(context, boardName, snap)
    }

    fun shareModelFile(context: Context, modelKey: String, board: BoardId, boardName: String): File? {
        val entry = snapshots.value[board]?.entries?.firstOrNull { it.key == modelKey } ?: return null
        val snap = snapshots.value[board] ?: return null
        return ShareCard.renderModelCard(context, entry, boardName, snap.source, snap.resultDate)
    }
}

class AppViewModelFactory(private val app: AiRankingApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AppViewModel(app) as T
    }
}
