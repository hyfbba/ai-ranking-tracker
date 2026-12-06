package com.hyfbba.airanking.data

import android.content.Context
import com.hyfbba.airanking.data.local.AppDatabase
import com.hyfbba.airanking.data.local.BetEntity
import com.hyfbba.airanking.data.local.CustomBoardEntity
import com.hyfbba.airanking.data.local.HistoryEntity
import com.hyfbba.airanking.data.local.PredictionEntity
import com.hyfbba.airanking.data.local.PreferencesStore
import com.hyfbba.airanking.data.local.RecentViewEntity
import com.hyfbba.airanking.data.local.SearchHistoryEntity
import com.hyfbba.airanking.data.local.SnapshotEntity
import com.hyfbba.airanking.data.remote.RelayClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class HistoryPoint(val date: String, val score: Double, val rank: Int)

data class FollowAlert(
    val modelKey: String,
    val name: String,
    val board: BoardId,
    val kind: Kind,
    val oldRank: Int,
    val newRank: Int,
) {
    enum class Kind { DROPPED_OUT, RANK_DOWN, RANK_UP }
}

data class BetStats(val total: Int, val hits: Int, val points: Int, val accuracy: Double)

/**
 * 数据仓库：三路拉取 → 本地快照 → 历史 → 提醒/预测/擂台/自定义榜单。
 * 单进程、无后台服务；所有网络请求只在用户刷新或 WorkManager 定时任务里发生。
 */
class BoardRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val client: RelayClient,
    private val prefs: PreferencesStore,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val memory = mutableMapOf<BoardId, BoardSnapshot>()
    private val memoryPrev = mutableMapOf<BoardId, BoardSnapshot>()

    private val _snapshots = MutableStateFlow<Map<BoardId, BoardSnapshot>>(emptyMap())
    val snapshots: StateFlow<Map<BoardId, BoardSnapshot>> = _snapshots.asStateFlow()

    private val _statuses = MutableStateFlow<Map<BoardId, BoardStatus>>(
        BoardId.ALL.associateWith { BoardStatus(it, BoardStatus.State.LOADING) },
    )
    val statuses: StateFlow<Map<BoardId, BoardStatus>> = _statuses.asStateFlow()

    fun today(): String = LocalDate.now().toString()

    /** 首次启动：本地快照 → 内置种子，全部进内存。 */
    suspend fun init() {
        for (board in BoardId.ALL) {
            val snap = loadLatest(board) ?: SeedData.seedSnapshot(board)?.also { saveSnapshot(board, it) }
            if (snap != null) memory[board] = snap
        }
        _snapshots.value = memory.toMap()
        updateStatusesFromMemory()
    }

    private fun updateStatusesFromMemory() {
        _statuses.value = BoardId.ALL.associateWith { board ->
            val snap = memory[board]
            if (snap == null) {
                BoardStatus(board, BoardStatus.State.FAILED, error = "暂无数据")
            } else if (snap.source.contains("内置快照")) {
                BoardStatus(board, BoardStatus.State.SEED, snap.source, snap.fetchedAt, snap.resultDate)
            } else {
                BoardStatus(board, BoardStatus.State.OK, snap.source, snap.fetchedAt, snap.resultDate)
            }
        }
    }

    private fun setStatus(status: BoardStatus) {
        _statuses.value = _statuses.value + (status.board to status)
    }

    fun snapshotFor(board: BoardId): BoardSnapshot? = memory[board]

    fun previousSnapshot(board: BoardId): BoardSnapshot? = memoryPrev[board]

    suspend fun loadPreviousFromDb(board: BoardId): BoardSnapshot? {
        val entity = db.snapshotDao().previous(board.key) ?: return null
        return runCatching { json.decodeFromString<BoardSnapshot>(entity.payload) }.getOrNull()
    }

    private suspend fun loadLatest(board: BoardId): BoardSnapshot? {
        val entity = db.snapshotDao().latest(board.key) ?: return null
        return runCatching { json.decodeFromString<BoardSnapshot>(entity.payload) }.getOrNull()
    }

    suspend fun snapshotDates(board: BoardId): List<String> = db.snapshotDao().dates(board.key)

    suspend fun snapshotOn(board: BoardId, date: String): BoardSnapshot? {
        val entity = db.snapshotDao().byDate(board.key, date) ?: return null
        return runCatching { json.decodeFromString<BoardSnapshot>(entity.payload) }.getOrNull()
    }

    private suspend fun saveSnapshot(board: BoardId, snap: BoardSnapshot) {
        val date = snap.resultDate ?: today()
        db.snapshotDao().insert(
            SnapshotEntity(board.key, date, snap.fetchedAt, snap.source, json.encodeToString(snap)),
        )
        val points = snap.entries.map {
            HistoryEntity(it.key, board.key, date, it.score, it.rank)
        }
        if (points.isNotEmpty()) db.historyDao().insertAll(points)
    }

    /** 刷新单个榜：按三路顺序拉取，失败则降级到本地缓存 / 内置快照。 */
    suspend fun refreshBoard(board: BoardId): BoardStatus {
        setStatus(BoardStatus(board, BoardStatus.State.LOADING))
        val prev = memory[board] ?: loadLatest(board)
        val fetched = if (board in BoardId.LM_ARENA) {
            client.fetchLmArena(board)
        } else {
            client.fetchDomestic(board)
        }
        if (fetched != null && fetched.entries.isNotEmpty()) {
            if (prev != null) memoryPrev[board] = prev
            saveSnapshot(board, fetched)
            memory[board] = fetched
            _snapshots.value = memory.toMap()
            val status = BoardStatus(board, BoardStatus.State.OK, fetched.source, fetched.fetchedAt, fetched.resultDate)
            setStatus(status)
            return status
        }
        val cached = loadLatest(board)
        if (cached != null) {
            memory[board] = cached
            _snapshots.value = memory.toMap()
            val status = BoardStatus(board, BoardStatus.State.STALE_CACHE, cached.source, cached.fetchedAt, cached.resultDate, error = "拉取失败，显示上次缓存")
            setStatus(status)
            return status
        }
        val seed = SeedData.seedSnapshot(board)
        if (seed != null) {
            memory[board] = seed
            _snapshots.value = memory.toMap()
            val status = BoardStatus(board, BoardStatus.State.SEED, seed.source, seed.fetchedAt, seed.resultDate, error = "拉取失败，显示内置快照")
            setStatus(status)
            return status
        }
        val status = BoardStatus(board, BoardStatus.State.FAILED, error = "全部数据源不可达，点击重试")
        setStatus(status)
        return status
    }

    /** 刷新全部榜（顺序拉取，避免并发冲击），并结算到期的预测与擂台。 */
    suspend fun refreshAll(): Map<BoardId, BoardStatus> {
        val result = mutableMapOf<BoardId, BoardStatus>()
        for (board in BoardId.ALL) {
            result[board] = refreshBoard(board)
        }
        resolveDue()
        return result
    }

    /** 内存紧张时释放：上一期快照只留数据库里，内存里丢掉。 */
    fun releaseMemory() {
        memoryPrev.clear()
    }

    /** 变化日报：当前快照 vs 上一期。 */
    suspend fun digest(board: BoardId): Analytics.Digest? {
        val curr = memory[board] ?: return null
        val prev = memoryPrev[board] ?: loadPreviousFromDb(board)
        return Analytics.buildDigest(board, prev, curr)
    }

    /** 关注模型的提醒：跌出前 N 名 / 连续下跌 / 大幅上升。 */
    suspend fun checkFollowedAlerts(threshold: Int): List<FollowAlert> {
        val favorites = prefs.favorites.first()
        if (favorites.isEmpty()) return emptyList()
        val alerts = mutableListOf<FollowAlert>()
        for (board in BoardId.ALL) {
            val curr = memory[board] ?: continue
            val prev = memoryPrev[board] ?: loadPreviousFromDb(board) ?: continue
            val prevMap = prev.entries.associateBy { it.key }
            for (entry in curr.entries) {
                if (entry.key !in favorites) continue
                val old = prevMap[entry.key] ?: continue
                val rankDelta = old.rank - entry.rank
                when {
                    old.rank <= threshold && entry.rank > threshold ->
                        alerts += FollowAlert(entry.key, entry.name, board, FollowAlert.Kind.DROPPED_OUT, old.rank, entry.rank)
                    rankDelta <= -3 ->
                        alerts += FollowAlert(entry.key, entry.name, board, FollowAlert.Kind.RANK_DOWN, old.rank, entry.rank)
                    rankDelta >= 3 ->
                        alerts += FollowAlert(entry.key, entry.name, board, FollowAlert.Kind.RANK_UP, old.rank, entry.rank)
                }
            }
        }
        return alerts
    }

    /** 全榜搜索（按模型名 / 厂商名）。 */
    fun searchAll(query: String): List<ModelProfile> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val found = mutableMapOf<String, MutableMap<BoardId, BoardEntry>>()
        for ((board, snap) in memory) {
            for (entry in snap.entries) {
                if (entry.name.lowercase().contains(q) || entry.vendor.lowercase().contains(q)) {
                    found.getOrPut(entry.key) { mutableMapOf() }[board] = entry
                }
            }
        }
        return found.map { (key, boards) ->
            val first = boards.values.first()
            ModelProfile(key, first.name, first.vendor, boards)
        }.sortedBy { it.name }
    }

    fun modelProfile(key: String): ModelProfile? {
        val boards = mutableMapOf<BoardId, BoardEntry>()
        for ((board, snap) in memory) {
            snap.entries.firstOrNull { it.key == key }?.let { boards[board] = it }
        }
        if (boards.isEmpty()) return null
        val first = boards.values.first()
        return ModelProfile(key, first.name, first.vendor, boards)
    }

    /** 模型分数/排名历史（最近 days 天），用于详情曲线与迷你趋势线。 */
    suspend fun historyPoints(modelKey: String, board: BoardId, days: Int): List<HistoryPoint> {
        val since = LocalDate.now().minusDays(days.toLong()).toString()
        return db.historyDao().pointsForModel(modelKey, board.key)
            .filter { it.date >= since }
            .map { HistoryPoint(it.date, it.score, it.rank) }
    }

    /** 预测用时间序列：(时间毫秒, 分数)，最近 30 天。 */
    suspend fun historySeries(modelKey: String, board: BoardId, days: Int = 30): List<Pair<Long, Double>> {
        val since = LocalDate.now().minusDays(days.toLong()).toString()
        return db.historyDao().pointsForModel(modelKey, board.key)
            .filter { it.date >= since }
            .map {
                val ms = LocalDate.parse(it.date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                ms to it.score
            }.sortedBy { it.first }
    }

    /** 生成下周前十预测并入库（目标日 = 今天 + 7 天）。 */
    suspend fun makePrediction(board: BoardId): List<Analytics.PredictedEntry> {
        val curr = memory[board] ?: return emptyList()
        val top10 = curr.entries.filter { it.rank <= 10 }
        val history = top10.associate { it.key to historySeries(it.key, board) }
        val target = LocalDate.now().plusDays(7)
        val targetMs = target.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val predicted = Analytics.predictTop10(top10, history, targetMs)
        val targetDate = target.toString()
        for (p in predicted) {
            db.predictionDao().insert(
                PredictionEntity(
                    modelKey = p.key, modelName = p.name, boardKey = board.key,
                    predictedRank = p.predictedRank, targetDate = targetDate,
                    createdAt = System.currentTimeMillis(), confidence = p.confidence,
                ),
            )
        }
        return predicted
    }

    suspend fun recentPredictions(): List<PredictionEntity> = db.predictionDao().recent()

    /** 结算到期的预测与擂台：预测排名与实际排名相差 ≤1 即算命中。 */
    suspend fun resolveDue() {
        val todayStr = today()
        for (pred in db.predictionDao().due(todayStr)) {
            val board = BoardId.fromKey(pred.boardKey) ?: continue
            val snap = memory[board] ?: loadLatest(board) ?: continue
            val actual = snap.entries.firstOrNull { it.key == pred.modelKey }?.rank
            val hit = actual != null && kotlin.math.abs(actual - pred.predictedRank) <= 1
            db.predictionDao().resolve(pred.id, hit)
        }
        for (bet in db.betDao().due(todayStr)) {
            val board = BoardId.fromKey(bet.boardKey) ?: continue
            val snap = memory[board] ?: loadLatest(board) ?: continue
            val actual = snap.entries.firstOrNull { it.key == bet.modelKey }?.rank
            val hit = actual != null && kotlin.math.abs(actual - bet.predictedRank) <= 1
            db.betDao().resolve(bet.id, hit)
        }
    }

    suspend fun placeBet(modelKey: String, modelName: String, board: BoardId, predictedRank: Int) {
        db.betDao().insert(
            BetEntity(
                modelKey = modelKey, modelName = modelName, boardKey = board.key,
                predictedRank = predictedRank,
                targetDate = LocalDate.now().plusDays(7).toString(),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun betStats(): BetStats {
        val hits = db.betDao().hits()
        val resolved = db.betDao().resolvedCount()
        return BetStats(
            total = resolved,
            hits = hits,
            points = hits * 10,
            accuracy = if (resolved == 0) 0.0 else hits.toDouble() / resolved,
        )
    }

    suspend fun recentBets(): List<BetEntity> = db.betDao().recent()

    suspend fun customBoards(): List<CustomBoardEntity> = db.customBoardDao().all()

    suspend fun addCustomBoard(name: String, modelKeys: List<String>): String {
        val id = UUID.randomUUID().toString()
        db.customBoardDao().insert(
            CustomBoardEntity(id, name, Json.encodeToString(modelKeys), System.currentTimeMillis()),
        )
        return id
    }

    suspend fun deleteCustomBoard(id: String) = db.customBoardDao().delete(id)

    suspend fun recordView(modelKey: String, modelName: String, board: BoardId) {
        db.recentDao().insert(RecentViewEntity(modelKey, modelName, board.key, System.currentTimeMillis()))
        db.recentDao().trim()
    }

    suspend fun recentViews(): List<RecentViewEntity> = db.recentDao().recent()

    suspend fun recordSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        db.searchDao().insert(SearchHistoryEntity(q, System.currentTimeMillis()))
    }

    suspend fun searchHistory(): List<SearchHistoryEntity> = db.searchDao().recent()

    suspend fun clearSearchHistory() = db.searchDao().clear()

    suspend fun cacheSizeBytes(): Long = CacheManager.cacheSizeBytes(context, db)

    suspend fun clearCache(): Long {
        val retention = prefs.retentionDays.first()
        return CacheManager.clearCache(context, db, retention)
    }

    suspend fun pruneCache() {
        val retention = prefs.retentionDays.first()
        CacheManager.prune(db, retention)
    }
}
