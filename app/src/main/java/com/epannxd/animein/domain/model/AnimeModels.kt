package com.epannxd.animein.domain.model

import kotlinx.serialization.Serializable

/**
 * Daftar 5 sumber API streaming anime yang didukung Anime-in
 * (4 utama + 1 NekoPoi khusus usia 17+ terkunci).
 */
@Serializable
enum class AnimeSourceId(
    val displayName: String,
    val baseUrl: String,
    val tagline: String,
    val isAdultOnly: Boolean = false
) {
    SAMEHADAKU(
        displayName = "Samehadaku",
        baseUrl = "https://samehadaku-unofficial.vercel.app/",
        tagline = "MP4 direct & jadwal lengkap"
    ),
    KURONIME(
        displayName = "Kuronime",
        baseUrl = "https://kuro-wheat.vercel.app/",
        tagline = "HLS .m3u8 adaptif cepat"
    ),
    MIRAINIME(
        displayName = "Mirainime",
        baseUrl = "https://mirai-wheat.vercel.app/",
        tagline = "Multi-mirror MP4, GDrive & HLS"
    ),
    OTAKUDESU(
        displayName = "Otakudesu",
        baseUrl = "https://otakudesuu-wheat.vercel.app/",
        tagline = "Proxy penuh stabil & ringan"
    ),
    NEKOPOI(
        displayName = "NekoPoi 17+",
        baseUrl = "https://anime-h-ytta.vercel.app/",
        tagline = "Katalog dewasa 17+ (terkunci verifikasi usia)",
        isAdultOnly = true
    );

    companion object {
        fun fromName(value: String?): AnimeSourceId =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SAMEHADAKU

        fun publicSources(): List<AnimeSourceId> = entries.filter { !it.isAdultOnly }
    }
}

/**
 * Empat tema visual yang dapat ditukar runtime tanpa restart.
 */
@Serializable
enum class AppThemeMode(val id: String, val displayName: String) {
    VINTAGE_GLASS("vintage_glass", "Vintage Glass"),
    LIQUID_GLASS("liquid_glass", "Liquid Glass"),
    COMIC_STYLE("comic_style", "Comic Style"),
    MONO_INK("mono_ink", "Mono Ink");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: VINTAGE_GLASS
    }
}

/**
 * Tier Rank penonton dengan gaya penamaan arsip klasik.
 */
enum class RankTier(
    val title: String,
    val minMinutes: Int,
    val minEpisodes: Int,
    val sealCode: String,
    val description: String
) {
    MURID("Murid", 0, 0, "I", "Baru melangkah ke ruang proyektor."),
    PEMBACA("Pembaca", 30, 2, "II", "Mulai rajin mencatat judul favorit."),
    PENJAGA_ARSIP("Penjaga Arsip", 180, 10, "III", "Kolektor tekun dengan selera terkurasi."),
    MASTER_ARSIP("Master Arsip", 600, 30, "IV", "Pustakawan anime yang khatam lintas musim."),
    DEWA_ARSIP("Dewa Arsip", 1500, 75, "V", "Legenda ruang arsip Anime-in.");

    companion object {
        fun resolve(totalMinutes: Int, totalEpisodes: Int): RankTier {
            return entries.lastOrNull {
                totalMinutes >= it.minMinutes && totalEpisodes >= it.minEpisodes
            } ?: MURID
        }
    }
}

data class AnimeCard(
    val slug: String,
    val title: String,
    val posterUrl: String,
    val latestEpisode: String? = null,
    val score: String? = null,
    val type: String? = null,
    val status: String? = null,
    val sourceId: AnimeSourceId
)

data class HomeFeed(
    val sourceId: AnimeSourceId,
    val topTen: List<AnimeCard>,
    val latestEpisodes: List<AnimeCard>,
    val movies: List<AnimeCard>,
    val genres: List<Genre>
)

data class AnimeDetail(
    val slug: String,
    val title: String,
    val alternativeTitle: String? = null,
    val posterUrl: String,
    val synopsis: String,
    val score: String? = null,
    val status: String? = null,
    val type: String? = null,
    val studio: String? = null,
    val releaseYear: String? = null,
    val genres: List<Genre> = emptyList(),
    val episodes: List<Episode> = emptyList(),
    val sourceId: AnimeSourceId
)

data class Episode(
    val id: String,
    val number: String,
    val title: String,
    val releaseDate: String? = null,
    val slug: String
)

data class StreamSource(
    val label: String,
    val quality: String,
    val url: String,
    val isHls: Boolean,
    val serverName: String
)

data class StreamResult(
    val animeTitle: String,
    val episodeTitle: String,
    val bestUrl: String?,
    val sources: List<StreamSource>,
    val usedSource: AnimeSourceId,
    val fallbackUsed: Boolean = false
)

data class ScheduleDay(
    val dayName: String,
    val items: List<AnimeCard>
)

data class Schedule(
    val days: List<ScheduleDay>
)

@Serializable
data class Genre(
    val slug: String,
    val name: String
)

data class WatchlistItem(
    val slug: String,
    val title: String,
    val posterUrl: String,
    val sourceId: AnimeSourceId,
    val type: String?,
    val score: String?,
    val addedAt: Long
)

data class WatchHistoryItem(
    val slug: String,
    val title: String,
    val posterUrl: String,
    val episodeId: String,
    val episodeNumber: String,
    val episodeTitle: String,
    val positionMs: Long,
    val durationMs: Long,
    val sourceId: AnimeSourceId,
    val updatedAt: Long
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class StreakStatus(
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val todayWatchedSeconds: Int = 0,
    val isTodayCompleted: Boolean = false,
    val freezeAvailableThisWeek: Boolean = true,
    val streakWasBrokenRecently: Boolean = false
)

data class UserRankProgress(
    val currentTier: RankTier,
    val nextTier: RankTier?,
    val totalMinutes: Int,
    val totalEpisodes: Int,
    val xpProgress: Float,
    val unlockedTiers: List<RankTier>
)

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.VINTAGE_GLASS,
    val activeSource: AnimeSourceId = AnimeSourceId.SAMEHADAKU,
    val autoFallback: Boolean = true,
    val adGuardEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val guestMode: Boolean = false,
    val birthDateIso: String? = null,
    val verifiedAge17: Boolean = false,
    val adultContentEnabled: Boolean = false,
    val adultGateUnlockedAtMs: Long = 0L,
    val adultPinHash: String? = null,
    val playerFlagSecure: Boolean = false,
    val lastSeenVersionCode: Int = 0
) {
    val isAdultGateActive: Boolean
        get() {
            if (!verifiedAge17 || !adultContentEnabled) return false
            val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
            return adultGateUnlockedAtMs > 0L && (System.currentTimeMillis() - adultGateUnlockedAtMs) <= sevenDaysMs
        }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val cause: Throwable? = null) : UiState<Nothing>
}
