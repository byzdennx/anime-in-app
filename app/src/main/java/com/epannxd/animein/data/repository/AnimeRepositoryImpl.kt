package com.epannxd.animein.data.repository

import android.content.Context
import com.epannxd.animein.data.adblock.AdGuardEngine
import com.epannxd.animein.data.local.db.CachedFeedDao
import com.epannxd.animein.data.local.db.CachedFeedEntity
import com.epannxd.animein.data.local.db.SearchHistoryDao
import com.epannxd.animein.data.local.db.SearchHistoryEntity
import com.epannxd.animein.data.local.db.StreakDao
import com.epannxd.animein.data.local.db.StreakEntity
import com.epannxd.animein.data.local.db.UserStatsDao
import com.epannxd.animein.data.local.db.UserStatsEntity
import com.epannxd.animein.data.local.db.WatchHistoryDao
import com.epannxd.animein.data.local.db.WatchHistoryEntity
import com.epannxd.animein.data.local.db.WatchlistDao
import com.epannxd.animein.data.local.db.WatchlistEntity
import com.epannxd.animein.data.local.prefs.UserPreferencesDataStore
import com.epannxd.animein.data.security.SecurityHelper
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.AppThemeMode
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.HomeFeed
import com.epannxd.animein.domain.model.RankTier
import com.epannxd.animein.domain.model.Schedule
import com.epannxd.animein.domain.model.StreakStatus
import com.epannxd.animein.domain.model.StreamResult
import com.epannxd.animein.domain.model.UserPreferences
import com.epannxd.animein.domain.model.UserRankProgress
import com.epannxd.animein.domain.model.WatchHistoryItem
import com.epannxd.animein.domain.model.WatchlistItem
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.domain.source.AnimeSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cache
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class CachedHomePayload(
    val sourceId: String,
    val topTen: List<CachedCard>,
    val latest: List<CachedCard>,
    val movies: List<CachedCard>,
    val genres: List<Genre>
)

@Serializable
private data class CachedCard(
    val slug: String,
    val title: String,
    val posterUrl: String,
    val latestEpisode: String? = null,
    val score: String? = null,
    val type: String? = null,
    val status: String? = null
)

@Singleton
class AnimeRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sources: Map<AnimeSourceId, @JvmSuppressWildcards AnimeSource>,
    private val prefsDataStore: UserPreferencesDataStore,
    private val securityHelper: SecurityHelper,
    private val watchlistDao: WatchlistDao,
    private val historyDao: WatchHistoryDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val streakDao: StreakDao,
    private val userStatsDao: UserStatsDao,
    private val cachedFeedDao: CachedFeedDao,
    private val adGuardEngine: AdGuardEngine,
    private val httpCache: Cache,
    private val json: Json
) : AnimeRepository {

    override val preferences: Flow<UserPreferences> = prefsDataStore.preferences

    override val adGuardBlockedCount: StateFlow<Int> = adGuardEngine.blockedCount

    override val watchlist: Flow<List<WatchlistItem>> = watchlistDao.observeAll().map { list ->
        list.map {
            WatchlistItem(
                slug = it.slug,
                title = it.title,
                posterUrl = it.posterUrl,
                sourceId = AnimeSourceId.fromName(it.sourceId),
                type = it.type,
                score = it.score,
                addedAt = it.addedAt
            )
        }
    }

    override val watchHistory: Flow<List<WatchHistoryItem>> = historyDao.observeAll().map { list ->
        list.map {
            WatchHistoryItem(
                slug = it.slug,
                title = it.title,
                posterUrl = it.posterUrl,
                episodeId = it.episodeId,
                episodeNumber = it.episodeNumber,
                episodeTitle = it.episodeTitle,
                positionMs = it.positionMs,
                durationMs = it.durationMs,
                sourceId = AnimeSourceId.fromName(it.sourceId),
                updatedAt = it.updatedAt
            )
        }
    }

    override val searchHistory: Flow<List<String>> = searchHistoryDao.observeRecentQueries()

    override val streakStatus: Flow<StreakStatus> = streakDao.observeStreak().map { entity ->
        val today = currentEpochDay()
        val currentWeek = today / 7L
        val e = entity ?: StreakEntity()
        val isTodayDone = e.lastCompletedEpochDay == today
        val isBroken = e.lastCompletedEpochDay in 0L until (today - 1L) && e.currentStreak > 0
        val effectiveStreak = if (isBroken) 0 else e.currentStreak
        StreakStatus(
            currentStreak = effectiveStreak,
            bestStreak = e.bestStreak,
            todayWatchedSeconds = if (e.activeEpochDay == today) e.todayWatchedSeconds else 0,
            isTodayCompleted = isTodayDone,
            freezeAvailableThisWeek = e.lastFreezeWeekEpoch < currentWeek,
            streakWasBrokenRecently = isBroken || e.streakWasBrokenRecently
        )
    }

    override val rankProgress: Flow<UserRankProgress> = userStatsDao.observeStats().map { entity ->
        val stats = entity ?: UserStatsEntity()
        val totalMinutes = (stats.totalWatchedSeconds / 60L).toInt()
        val totalEpisodes = stats.totalEpisodesCompleted
        val currentTier = RankTier.resolve(totalMinutes, totalEpisodes)
        val allTiers = RankTier.entries
        val nextIdx = allTiers.indexOf(currentTier) + 1
        val nextTier = allTiers.getOrNull(nextIdx)
        val xpProgress = if (nextTier == null) {
            1f
        } else {
            val minRange = (nextTier.minMinutes - currentTier.minMinutes).coerceAtLeast(1)
            val epRange = (nextTier.minEpisodes - currentTier.minEpisodes).coerceAtLeast(1)
            val minFrac = ((totalMinutes - currentTier.minMinutes).toFloat() / minRange).coerceIn(0f, 1f)
            val epFrac = ((totalEpisodes - currentTier.minEpisodes).toFloat() / epRange).coerceIn(0f, 1f)
            ((minFrac + epFrac) / 2f).coerceIn(0.05f, 1f)
        }
        UserRankProgress(
            currentTier = currentTier,
            nextTier = nextTier,
            totalMinutes = totalMinutes,
            totalEpisodes = totalEpisodes,
            xpProgress = xpProgress,
            unlockedTiers = allTiers.take(allTiers.indexOf(currentTier) + 1)
        )
    }

    private suspend fun resolvedActiveSourceId(): AnimeSourceId {
        val prefs = prefsDataStore.preferences.first()
        val requested = prefs.activeSource
        return if (requested.isAdultOnly && !prefs.isAdultGateActive) {
            AnimeSourceId.SAMEHADAKU
        } else {
            requested
        }
    }

    private suspend fun activeSource(): AnimeSource = sources.getValue(resolvedActiveSourceId())

    override suspend fun getHome(forceRefresh: Boolean): Result<HomeFeed> = withContext(Dispatchers.IO) {
        val prefSourceId = resolvedActiveSourceId()
        val source = sources.getValue(prefSourceId)

        if (!forceRefresh) {
            val cached = cachedFeedDao.getBySource(prefSourceId.name)
            val isFresh = cached != null && (System.currentTimeMillis() - cached.cachedAt) < TimeUnit.MINUTES.toMillis(15)
            if (isFresh) {
                runCatching { decodeCachedFeed(cached.payloadJson, prefSourceId) }.getOrNull()?.let {
                    return@withContext Result.success(it)
                }
            }
        }

        val primaryResult = runCatching { source.home() }
        if (primaryResult.isSuccess) {
            val feed = primaryResult.getOrThrow()
            saveFeedCache(feed)
            return@withContext Result.success(feed)
        }

        // Fallback hanya ke sumber publik (bukan sumber 17+)
        val fallbackFeed = sources.values
            .firstOrNull { it.sourceId != prefSourceId && !it.sourceId.isAdultOnly }
            ?.let { alt -> runCatching { alt.home() }.getOrNull() }
        if (fallbackFeed != null) {
            return@withContext Result.success(fallbackFeed)
        }

        val stale = cachedFeedDao.getBySource(prefSourceId.name)
        if (stale != null) {
            runCatching { decodeCachedFeed(stale.payloadJson, prefSourceId) }.getOrNull()?.let {
                return@withContext Result.success(it)
            }
        }

        Result.failure(primaryResult.exceptionOrNull() ?: IllegalStateException("Server lagi ngambek, coba lagi bentar ya."))
    }

    override suspend fun search(query: String, page: Int): Result<List<AnimeCard>> = withContext(Dispatchers.IO) {
        runCatching { activeSource().search(query, page) }
    }

    override suspend fun getDetail(slug: String, sourceOverride: AnimeSourceId?): Result<AnimeDetail> =
        withContext(Dispatchers.IO) {
            val prefs = prefsDataStore.preferences.first()
            val effectiveId = sourceOverride ?: resolvedActiveSourceId()
            if (effectiveId.isAdultOnly && !prefs.isAdultGateActive) {
                return@withContext Result.failure(
                    IllegalStateException("Konten 17+ sedang terkunci. Aktifkan dulu di Pengaturan.")
                )
            }
            val src = sources.getValue(effectiveId)
            runCatching { src.detail(slug) }
        }

    override suspend fun getEpisodes(slug: String, sourceOverride: AnimeSourceId?): Result<List<Episode>> =
        withContext(Dispatchers.IO) {
            val prefs = prefsDataStore.preferences.first()
            val effectiveId = sourceOverride ?: resolvedActiveSourceId()
            if (effectiveId.isAdultOnly && !prefs.isAdultGateActive) {
                return@withContext Result.failure(
                    IllegalStateException("Konten 17+ sedang terkunci.")
                )
            }
            val src = sources.getValue(effectiveId)
            runCatching { src.episodes(slug) }
        }

    override suspend fun getStreamWithFallback(
        slug: String,
        episodeId: String,
        animeTitle: String,
        sourceOverride: AnimeSourceId?
    ): Result<StreamResult> = withContext(Dispatchers.IO) {
        val prefs = prefsDataStore.preferences.first()
        val primaryId = sourceOverride ?: resolvedActiveSourceId()
        if (primaryId.isAdultOnly && !prefs.isAdultGateActive) {
            return@withContext Result.failure(
                IllegalStateException("Konten 17+ sedang terkunci. Verifikasi usia dulu di Pengaturan.")
            )
        }
        val primarySource = sources.getValue(primaryId)

        val primaryAttempt = runCatching { primarySource.stream(slug, episodeId) }
        val primaryData = primaryAttempt.getOrNull()
        if (primaryData != null && (!primaryData.bestUrl.isNullOrBlank() || primaryData.sources.isNotEmpty())) {
            return@withContext Result.success(primaryData)
        }

        if (!prefs.autoFallback || primaryId.isAdultOnly) {
            return@withContext Result.failure(
                primaryAttempt.exceptionOrNull() ?: IllegalStateException("Stream lagi ngambek nih.")
            )
        }

        val epDigits = Regex("(\\d+)").find(episodeId)?.groupValues?.getOrNull(1) ?: "1"
        val cleanTitle = animeTitle.replace(Regex("\\(.*?\\)"), "").trim()

        for (candidate in sources.values) {
            if (candidate.sourceId == primaryId || candidate.sourceId.isAdultOnly) continue
            val fallbackStream = runCatching {
                val matches = candidate.search(cleanTitle, 1)
                val bestMatch = matches.firstOrNull {
                    it.title.contains(cleanTitle, ignoreCase = true) ||
                        cleanTitle.contains(it.title, ignoreCase = true)
                } ?: matches.firstOrNull() ?: return@runCatching null

                val eps = candidate.episodes(bestMatch.slug)
                val targetEp = eps.firstOrNull { it.number == epDigits } ?: eps.firstOrNull() ?: return@runCatching null
                val res = candidate.stream(bestMatch.slug, targetEp.id)
                if (!res.bestUrl.isNullOrBlank() || res.sources.isNotEmpty()) {
                    res.copy(fallbackUsed = true)
                } else null
            }.getOrNull()

            if (fallbackStream != null) {
                return@withContext Result.success(fallbackStream)
            }
        }

        Result.failure(
            primaryAttempt.exceptionOrNull() ?: IllegalStateException("Semua server lagi ngambek, coba lagi bentar ya.")
        )
    }

    override suspend fun getSchedule(): Result<Schedule> = withContext(Dispatchers.IO) {
        val src = activeSource()
        val primary = runCatching { src.schedule() }.getOrNull()
        if (primary != null && primary.days.isNotEmpty()) {
            return@withContext Result.success(primary)
        }
        val alt = runCatching { sources.getValue(AnimeSourceId.SAMEHADAKU).schedule() }.getOrNull()
            ?: runCatching { sources.getValue(AnimeSourceId.OTAKUDESU).schedule() }.getOrNull()
        if (alt != null && alt.days.isNotEmpty()) {
            Result.success(alt)
        } else {
            Result.failure(IllegalStateException("Jadwal rilis belum bisa dimuat saat ini."))
        }
    }

    override suspend fun getGenres(): Result<List<Genre>> = withContext(Dispatchers.IO) {
        runCatching { activeSource().genres() }
    }

    override suspend fun browseCatalog(
        letter: String?,
        order: String?,
        genre: String?,
        type: String?,
        status: String?,
        page: Int
    ): Result<List<AnimeCard>> = withContext(Dispatchers.IO) {
        runCatching { activeSource().browse(letter, order, genre, type, status, page) }
    }

    override fun isInWatchlist(slug: String): Flow<Boolean> = watchlistDao.observeExists(slug)

    override suspend fun toggleWatchlist(detail: AnimeDetail) {
        if (watchlistDao.exists(detail.slug)) {
            watchlistDao.deleteBySlug(detail.slug)
        } else {
            watchlistDao.upsert(
                WatchlistEntity(
                    slug = detail.slug,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    sourceId = detail.sourceId.name,
                    type = detail.type,
                    score = detail.score
                )
            )
        }
    }

    override suspend fun removeFromWatchlist(slug: String) {
        watchlistDao.deleteBySlug(slug)
    }

    override suspend fun saveWatchProgress(
        slug: String,
        title: String,
        posterUrl: String,
        episodeId: String,
        episodeNumber: String,
        episodeTitle: String,
        positionMs: Long,
        durationMs: Long,
        sourceId: AnimeSourceId
    ) {
        historyDao.upsert(
            WatchHistoryEntity(
                slug = slug,
                title = title,
                posterUrl = posterUrl,
                episodeId = episodeId,
                episodeNumber = episodeNumber,
                episodeTitle = episodeTitle,
                positionMs = positionMs,
                durationMs = durationMs,
                sourceId = sourceId.name
            )
        )
    }

    override suspend fun deleteHistoryItem(slug: String) {
        historyDao.deleteBySlug(slug)
    }

    override suspend fun saveSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            searchHistoryDao.upsert(SearchHistoryEntity(trimmed))
        }
    }

    override suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    override suspend fun recordWatchSeconds(seconds: Int, completedEpisode: Boolean) {
        if (seconds <= 0 && !completedEpisode) return
        val today = currentEpochDay()

        val prevStats = userStatsDao.getStats() ?: UserStatsEntity()
        userStatsDao.upsert(
            prevStats.copy(
                totalWatchedSeconds = prevStats.totalWatchedSeconds + seconds.coerceAtLeast(0),
                totalEpisodesCompleted = prevStats.totalEpisodesCompleted + if (completedEpisode) 1 else 0
            )
        )

        val prev = streakDao.getStreak() ?: StreakEntity()
        val wasBroken = prev.lastCompletedEpochDay in 0L until (today - 1L) && prev.currentStreak > 0
        val baseStreak = if (wasBroken) 0 else prev.currentStreak
        val baseTodaySeconds = if (prev.activeEpochDay == today) prev.todayWatchedSeconds else 0
        val newTodaySeconds = baseTodaySeconds + seconds.coerceAtLeast(0)

        var newStreak = baseStreak
        var newLastCompleted = prev.lastCompletedEpochDay
        var brokenFlag = wasBroken

        if (newTodaySeconds >= 60 && prev.lastCompletedEpochDay != today) {
            newStreak = if (prev.lastCompletedEpochDay == today - 1L) baseStreak + 1 else 1
            newLastCompleted = today
            brokenFlag = false
        }

        streakDao.upsert(
            prev.copy(
                currentStreak = newStreak,
                bestStreak = maxOf(prev.bestStreak, newStreak),
                lastCompletedEpochDay = newLastCompleted,
                activeEpochDay = today,
                todayWatchedSeconds = newTodaySeconds,
                streakWasBrokenRecently = brokenFlag
            )
        )
    }

    override suspend fun useWeeklyStreakFreeze(): Boolean {
        val today = currentEpochDay()
        val currentWeek = today / 7L
        val prev = streakDao.getStreak() ?: StreakEntity()
        if (prev.lastFreezeWeekEpoch >= currentWeek) return false

        streakDao.upsert(
            prev.copy(
                lastCompletedEpochDay = today - 1L,
                lastFreezeWeekEpoch = currentWeek,
                streakWasBrokenRecently = false
            )
        )
        return true
    }

    override suspend fun setThemeMode(mode: AppThemeMode) = prefsDataStore.setThemeMode(mode)

    override suspend fun setActiveSource(source: AnimeSourceId) {
        val prefs = prefsDataStore.preferences.first()
        if (source.isAdultOnly && !prefs.isAdultGateActive) return
        prefsDataStore.setActiveSource(source)
    }

    override suspend fun setAutoFallback(enabled: Boolean) = prefsDataStore.setAutoFallback(enabled)

    override suspend fun setAdGuardEnabled(enabled: Boolean) {
        adGuardEngine.setEnabled(enabled)
        prefsDataStore.setAdGuardEnabled(enabled)
    }

    override suspend fun setGuestMode(enabled: Boolean) = prefsDataStore.setGuestMode(enabled)

    override suspend fun saveBirthDateAndVerify(birthDateIso: String): Int {
        val age = calculateAgeFromIso(birthDateIso)
        prefsDataStore.saveVerifiedBirthDate(birthDateIso, age >= 17)
        return age
    }

    override suspend fun unlockAdultGate(pinInput: String?): Boolean {
        val prefs = prefsDataStore.preferences.first()
        if (!prefs.verifiedAge17) return false
        val savedHash = prefs.adultPinHash
        if (!savedHash.isNullOrBlank()) {
            if (pinInput.isNullOrBlank() || securityHelper.hashPin(pinInput) != savedHash) {
                return false
            }
        }
        prefsDataStore.setAdultContentEnabled(true)
        return true
    }

    override suspend fun setAdultContentEnabled(enabled: Boolean, pin: String?) {
        if (!enabled) {
            prefsDataStore.setAdultContentEnabled(false)
            return
        }
        unlockAdultGate(pin)
    }

    override suspend fun setAdultPin(pin: String?) {
        if (pin.isNullOrBlank()) {
            prefsDataStore.setAdultPinHash(null)
        } else {
            prefsDataStore.setAdultPinHash(securityHelper.hashPin(pin))
        }
    }

    override suspend fun verifyAdultPin(pin: String): Boolean {
        val prefs = prefsDataStore.preferences.first()
        val savedHash = prefs.adultPinHash ?: return true
        return securityHelper.hashPin(pin) == savedHash
    }

    override suspend fun setPlayerFlagSecure(enabled: Boolean) =
        prefsDataStore.setPlayerFlagSecure(enabled)

    override suspend fun setLastSeenVersionCode(code: Int) =
        prefsDataStore.setLastSeenVersionCode(code)

    override suspend fun completeOnboarding() = prefsDataStore.completeOnboarding()

    override suspend fun clearCaches() {
        withContext(Dispatchers.IO) {
            cachedFeedDao.clearAll()
            runCatching { httpCache.evictAll() }
            runCatching { context.cacheDir.listFiles()?.forEach { if (it.name.contains("image_cache")) it.deleteRecursively() } }
        }
    }

    private fun calculateAgeFromIso(iso: String): Int {
        val parts = iso.split("-")
        if (parts.size != 3) return 0
        val year = parts[0].toIntOrNull() ?: return 0
        val month = (parts[1].toIntOrNull() ?: return 0) - 1
        val day = parts[2].toIntOrNull() ?: return 0

        val now = Calendar.getInstance()
        var age = now.get(Calendar.YEAR) - year
        val currentMonth = now.get(Calendar.MONTH)
        val currentDay = now.get(Calendar.DAY_OF_MONTH)
        if (currentMonth < month || (currentMonth == month && currentDay < day)) {
            age--
        }
        return age.coerceAtLeast(0)
    }

    private suspend fun saveFeedCache(feed: HomeFeed) {
        val payload = CachedHomePayload(
            sourceId = feed.sourceId.name,
            topTen = feed.topTen.map { it.toCached() },
            latest = feed.latestEpisodes.map { it.toCached() },
            movies = feed.movies.map { it.toCached() },
            genres = feed.genres
        )
        cachedFeedDao.upsert(
            CachedFeedEntity(
                sourceId = feed.sourceId.name,
                payloadJson = json.encodeToString(payload)
            )
        )
    }

    private fun decodeCachedFeed(raw: String, sourceId: AnimeSourceId): HomeFeed {
        val p = json.decodeFromString<CachedHomePayload>(raw)
        return HomeFeed(
            sourceId = sourceId,
            topTen = p.topTen.map { it.toDomain(sourceId) },
            latestEpisodes = p.latest.map { it.toDomain(sourceId) },
            movies = p.movies.map { it.toDomain(sourceId) },
            genres = p.genres
        )
    }

    private fun AnimeCard.toCached() = CachedCard(slug, title, posterUrl, latestEpisode, score, type, status)

    private fun CachedCard.toDomain(sourceId: AnimeSourceId) =
        AnimeCard(slug, title, posterUrl, latestEpisode, score, type, status, sourceId)

    private fun currentEpochDay(): Long = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())
}
