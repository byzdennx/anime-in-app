package com.epannxd.animein.domain.repository

import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.AppThemeMode
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.HomeFeed
import com.epannxd.animein.domain.model.Schedule
import com.epannxd.animein.domain.model.StreakStatus
import com.epannxd.animein.domain.model.StreamResult
import com.epannxd.animein.domain.model.UserPreferences
import com.epannxd.animein.domain.model.UserRankProgress
import com.epannxd.animein.domain.model.WatchHistoryItem
import com.epannxd.animein.domain.model.WatchlistItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AnimeRepository {
    val preferences: Flow<UserPreferences>
    val watchlist: Flow<List<WatchlistItem>>
    val watchHistory: Flow<List<WatchHistoryItem>>
    val searchHistory: Flow<List<String>>
    val streakStatus: Flow<StreakStatus>
    val rankProgress: Flow<UserRankProgress>
    val adGuardBlockedCount: StateFlow<Int>

    suspend fun getHome(forceRefresh: Boolean = false): Result<HomeFeed>
    suspend fun search(query: String, page: Int = 1): Result<List<AnimeCard>>
    suspend fun getDetail(slug: String, sourceOverride: AnimeSourceId? = null): Result<AnimeDetail>
    suspend fun getEpisodes(slug: String, sourceOverride: AnimeSourceId? = null): Result<List<Episode>>
    suspend fun getStreamWithFallback(
        slug: String,
        episodeId: String,
        animeTitle: String,
        sourceOverride: AnimeSourceId? = null
    ): Result<StreamResult>
    suspend fun getSchedule(): Result<Schedule>
    suspend fun getGenres(): Result<List<Genre>>
    suspend fun browseCatalog(
        letter: String? = null,
        order: String? = null,
        genre: String? = null,
        type: String? = null,
        status: String? = null,
        page: Int = 1
    ): Result<List<AnimeCard>>

    // Watchlist & History
    fun isInWatchlist(slug: String): Flow<Boolean>
    suspend fun toggleWatchlist(detail: AnimeDetail)
    suspend fun removeFromWatchlist(slug: String)
    suspend fun saveWatchProgress(
        slug: String,
        title: String,
        posterUrl: String,
        episodeId: String,
        episodeNumber: String,
        episodeTitle: String,
        positionMs: Long,
        durationMs: Long,
        sourceId: AnimeSourceId
    )
    suspend fun deleteHistoryItem(slug: String)

    // Search History
    suspend fun saveSearchQuery(query: String)
    suspend fun clearSearchHistory()

    // Streak & Rank
    suspend fun recordWatchSeconds(seconds: Int, completedEpisode: Boolean)
    suspend fun useWeeklyStreakFreeze(): Boolean

    // Preferences, Age Gate & System
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setActiveSource(source: AnimeSourceId)
    suspend fun setAutoFallback(enabled: Boolean)
    suspend fun setAdGuardEnabled(enabled: Boolean)
    suspend fun setGuestMode(enabled: Boolean)
    suspend fun saveBirthDateAndVerify(birthDateIso: String): Int
    suspend fun unlockAdultGate(pinInput: String? = null): Boolean
    suspend fun setAdultContentEnabled(enabled: Boolean, pin: String? = null)
    suspend fun setAdultPin(pin: String?)
    suspend fun verifyAdultPin(pin: String): Boolean
    suspend fun setPlayerFlagSecure(enabled: Boolean)
    suspend fun setLastSeenVersionCode(code: Int)
    suspend fun completeOnboarding()
    suspend fun clearCaches()
}
