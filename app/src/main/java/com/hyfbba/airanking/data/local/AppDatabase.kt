package com.hyfbba.airanking.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

@Entity(tableName = "snapshots", primaryKeys = ["boardKey", "date"])
data class SnapshotEntity(
    val boardKey: String,
    val date: String,
    val fetchedAt: Long,
    val source: String,
    val payload: String,
)

@Entity(tableName = "history", primaryKeys = ["modelKey", "boardKey", "date"])
data class HistoryEntity(
    val modelKey: String,
    val boardKey: String,
    val date: String,
    val score: Double,
    val rank: Int,
)

@Entity(tableName = "predictions")
data class PredictionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelKey: String,
    val modelName: String,
    val boardKey: String,
    val predictedRank: Int,
    val targetDate: String,
    val createdAt: Long,
    val confidence: Double,
    val resolved: Boolean = false,
    val hit: Boolean = false,
)

@Entity(tableName = "bets")
data class BetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modelKey: String,
    val modelName: String,
    val boardKey: String,
    val predictedRank: Int,
    val targetDate: String,
    val createdAt: Long,
    val resolved: Boolean = false,
    val hit: Boolean = false,
)

@Entity(tableName = "custom_boards")
data class CustomBoardEntity(
    @PrimaryKey val id: String,
    val name: String,
    val modelKeysJson: String,
    val createdAt: Long,
)

@Entity(tableName = "recent_views", primaryKeys = ["modelKey"])
data class RecentViewEntity(
    val modelKey: String,
    val modelName: String,
    val boardKey: String,
    val viewedAt: Long,
)

@Entity(tableName = "search_history", primaryKeys = ["query"])
data class SearchHistoryEntity(
    val query: String,
    val searchedAt: Long,
)

@Dao
interface SnapshotDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SnapshotEntity)

    @Query("SELECT * FROM snapshots WHERE boardKey = :board ORDER BY date DESC LIMIT 1")
    suspend fun latest(board: String): SnapshotEntity?

    @Query("SELECT * FROM snapshots WHERE boardKey = :board ORDER BY date DESC LIMIT 1 OFFSET 1")
    suspend fun previous(board: String): SnapshotEntity?

    @Query("SELECT * FROM snapshots WHERE boardKey = :board ORDER BY date DESC")
    suspend fun all(board: String): List<SnapshotEntity>

    @Query("SELECT * FROM snapshots WHERE boardKey = :board AND date = :date LIMIT 1")
    suspend fun byDate(board: String, date: String): SnapshotEntity?

    @Query("SELECT DISTINCT date FROM snapshots WHERE boardKey = :board ORDER BY date DESC")
    suspend fun dates(board: String): List<String>

    @Query("DELETE FROM snapshots WHERE date < :cutoff AND (boardKey, date) NOT IN (SELECT boardKey, MAX(date) FROM snapshots GROUP BY boardKey)")
    suspend fun deleteOlderThan(cutoff: String)

    @Query("SELECT COALESCE(SUM(LENGTH(payload)), 0) FROM snapshots")
    suspend fun totalPayloadBytes(): Long

    @Query("SELECT COUNT(*) FROM snapshots")
    suspend fun count(): Int

    @Query("DELETE FROM snapshots WHERE rowid IN (SELECT rowid FROM snapshots ORDER BY date ASC LIMIT :excess)")
    suspend fun deleteOldest(excess: Int)
}

@Dao
interface HistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(points: List<HistoryEntity>)

    @Query("SELECT * FROM history WHERE modelKey = :modelKey AND boardKey = :board ORDER BY date ASC")
    suspend fun pointsForModel(modelKey: String, board: String): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE boardKey = :board AND date >= :since ORDER BY date ASC")
    suspend fun pointsForBoardSince(board: String, since: String): List<HistoryEntity>

    @Query("DELETE FROM history WHERE date < :cutoff")
    suspend fun deleteOlderThan(cutoff: String)
}

@Dao
interface PredictionDao {
    @Insert
    suspend fun insert(entity: PredictionEntity)

    @Query("SELECT * FROM predictions WHERE targetDate >= :today ORDER BY createdAt DESC")
    suspend fun pending(today: String): List<PredictionEntity>

    @Query("SELECT * FROM predictions WHERE resolved = 0 AND targetDate <= :today")
    suspend fun due(today: String): List<PredictionEntity>

    @Query("SELECT * FROM predictions ORDER BY createdAt DESC LIMIT 50")
    suspend fun recent(): List<PredictionEntity>

    @Query("UPDATE predictions SET resolved = 1, hit = :hit WHERE id = :id")
    suspend fun resolve(id: Long, hit: Boolean)

    @Query("DELETE FROM predictions WHERE createdAt < :before")
    suspend fun deleteOlderThan(before: Long)
}

@Dao
interface BetDao {
    @Insert
    suspend fun insert(entity: BetEntity)

    @Query("SELECT * FROM bets WHERE resolved = 0 AND targetDate <= :today")
    suspend fun due(today: String): List<BetEntity>

    @Query("SELECT * FROM bets ORDER BY createdAt DESC LIMIT 50")
    suspend fun recent(): List<BetEntity>

    @Query("UPDATE bets SET resolved = 1, hit = :hit WHERE id = :id")
    suspend fun resolve(id: Long, hit: Boolean)

    @Query("SELECT COUNT(*) FROM bets WHERE resolved = 1 AND hit = 1")
    suspend fun hits(): Int

    @Query("SELECT COUNT(*) FROM bets WHERE resolved = 1")
    suspend fun resolvedCount(): Int
}

@Dao
interface CustomBoardDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CustomBoardEntity)

    @Query("SELECT * FROM custom_boards ORDER BY createdAt ASC")
    suspend fun all(): List<CustomBoardEntity>

    @Query("DELETE FROM custom_boards WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface RecentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecentViewEntity)

    @Query("SELECT * FROM recent_views ORDER BY viewedAt DESC LIMIT 20")
    suspend fun recent(): List<RecentViewEntity>

    @Query("DELETE FROM recent_views WHERE modelKey NOT IN (SELECT modelKey FROM recent_views ORDER BY viewedAt DESC LIMIT 20)")
    suspend fun trim()
}

@Dao
interface SearchDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SearchHistoryEntity)

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 10")
    suspend fun recent(): List<SearchHistoryEntity>

    @Query("DELETE FROM search_history")
    suspend fun clear()
}

@Database(
    entities = [
        SnapshotEntity::class, HistoryEntity::class, PredictionEntity::class,
        BetEntity::class, CustomBoardEntity::class, RecentViewEntity::class,
        SearchHistoryEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun snapshotDao(): SnapshotDao
    abstract fun historyDao(): HistoryDao
    abstract fun predictionDao(): PredictionDao
    abstract fun betDao(): BetDao
    abstract fun customBoardDao(): CustomBoardDao
    abstract fun recentDao(): RecentDao
    abstract fun searchDao(): SearchDao
}
