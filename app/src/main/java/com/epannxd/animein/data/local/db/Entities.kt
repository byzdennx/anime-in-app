package com.epannxd.animein.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watchlist")
data class WatchlistEntity(
    @PrimaryKey val slug: String,
    val title: String,
    val posterUrl: String,
    val sourceId: String,
    val type: String?,
    val score: String?,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val slug: String,
    val title: String,
    val posterUrl: String,
    val episodeId: String,
    val episodeNumber: String,
    val episodeTitle: String,
    val positionMs: Long,
    val durationMs: Long,
    val sourceId: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)

/**
 * Menyimpan status streak harian dan riwayat freeze mingguan (singleton row id = 1).
 */
@Entity(tableName = "streak")
data class StreakEntity(
    @PrimaryKey val id: Int = 1,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastCompletedEpochDay: Long = -1L,
    val activeEpochDay: Long = -1L,
    val todayWatchedSeconds: Int = 0,
    val lastFreezeWeekEpoch: Long = -1L,
    val streakWasBrokenRecently: Boolean = false
)

/**
 * Menyimpan statistik total menit & episode selesai untuk Rank / Leveling.
 */
@Entity(tableName = "user_stats")
data class UserStatsEntity(
    @PrimaryKey val id: Int = 1,
    val totalWatchedSeconds: Long = 0L,
    val totalEpisodesCompleted: Int = 0
)

/**
 * Cache JSON ringan untuk beranda per sumber agar cepat saat dibuka ulang.
 */
@Entity(tableName = "cached_feed")
data class CachedFeedEntity(
    @PrimaryKey val sourceId: String,
    val payloadJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)
