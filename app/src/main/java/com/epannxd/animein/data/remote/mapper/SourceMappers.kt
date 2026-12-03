package com.epannxd.animein.data.remote.mapper

import com.epannxd.animein.data.remote.dto.ApiResponseDto
import com.epannxd.animein.data.remote.dto.JsonExtract.arr
import com.epannxd.animein.data.remote.dto.JsonExtract.asArr
import com.epannxd.animein.data.remote.dto.JsonExtract.asObj
import com.epannxd.animein.data.remote.dto.JsonExtract.extractSlug
import com.epannxd.animein.data.remote.dto.JsonExtract.inferQuality
import com.epannxd.animein.data.remote.dto.JsonExtract.obj
import com.epannxd.animein.data.remote.dto.JsonExtract.str
import com.epannxd.animein.data.remote.dto.JsonExtract.strList
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.Schedule
import com.epannxd.animein.domain.model.ScheduleDay
import com.epannxd.animein.domain.model.StreamSource
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.IOException

suspend fun <T> withRetry(times: Int = 2, block: suspend () -> T): T {
    var lastError: Throwable? = null
    repeat(times + 1) { attempt ->
        try {
            return block()
        } catch (t: Throwable) {
            lastError = t
            if (attempt < times && t is IOException) {
                delay(350L * (attempt + 1))
            } else if (attempt >= times) {
                throw t
            }
        }
    }
    throw lastError ?: IllegalStateException("Server lagi ngambek, coba lagi bentar ya.")
}

fun ApiResponseDto<JsonElement>.requireData(): JsonElement {
    if (!success && data == null) {
        throw IllegalStateException(error ?: message ?: "Server lagi ngambek, coba lagi bentar ya.")
    }
    return data ?: throw IllegalStateException("Data kosong dari server.")
}

object CommonAnimeMapper {

    fun toCard(obj: JsonObject, sourceId: AnimeSourceId): AnimeCard? {
        val title = obj.str("title", "name", "anime_title", "judul") ?: return null
        val slug = extractSlug(obj.str("slug", "anime_slug", "id", "url", "href"))
            .ifBlank { title.lowercase().replace(Regex("[^a-z0-9]+"), "-") }
        val poster = obj.str("poster", "thumbnail", "image", "cover", "img", "poster_url", "thumb") ?: ""
        val latestEp = obj.str("episode", "latest_episode", "current_episode", "ep", "newest_release")
        val score = obj.str("score", "rating", "mal_score")
        val type = obj.str("type", "format")
        val status = obj.str("status")
        return AnimeCard(
            slug = slug,
            title = title,
            posterUrl = poster,
            latestEpisode = latestEp,
            score = score,
            type = type,
            status = status,
            sourceId = sourceId
        )
    }

    fun toCardList(element: JsonElement?, sourceId: AnimeSourceId, vararg wrapperKeys: String): List<AnimeCard> {
        if (element == null) return emptyList()
        val directArr = element.asArr()
        if (directArr != null) {
            return directArr.mapNotNull { it.asObj()?.let { obj -> toCard(obj, sourceId) } }
        }
        val obj = element.asObj() ?: return emptyList()
        val keys = wrapperKeys.toList() + listOf("animes", "anime", "results", "list", "items", "data", "ongoing", "completed")
        for (key in keys) {
            val list = obj.arr(key)
            if (list.isNotEmpty()) {
                return list.mapNotNull { toCard(it, sourceId) }
            }
        }
        return emptyList()
    }

    fun toDetail(
        slug: String,
        element: JsonElement?,
        sourceId: AnimeSourceId,
        episodesFallback: List<Episode> = emptyList()
    ): AnimeDetail {
        val root = element.asObj()
        val infoObj = root.obj("info", "details", "detail", "anime") ?: root
        val title = root.str("title", "name") ?: infoObj.str("title", "name") ?: slug.replace("-", " ")
        val altTitle = root.str("japanese", "alternative_title", "alt_title", "english")
            ?: infoObj.str("japanese", "alternative_title", "english")
        val poster = root.str("poster", "image", "cover", "thumbnail")
            ?: infoObj.str("poster", "image", "cover") ?: ""
        val synopsis = root.str("synopsis", "description", "sinopsis", "story")
            ?: infoObj.str("synopsis", "description", "sinopsis")
            ?: "Sinopsis belum tersedia di arsip sumber ini."
        val score = root.str("score", "rating") ?: infoObj.str("score", "rating")
        val status = root.str("status") ?: infoObj.str("status")
        val type = root.str("type", "format") ?: infoObj.str("type", "format")
        val studio = root.str("studio", "studios") ?: infoObj.str("studio", "studios")
        val year = root.str("released", "year", "aired") ?: infoObj.str("released", "year", "aired")

        val genresRaw = root.arr("genres", "genre_list").ifEmpty { infoObj.arr("genres", "genre_list") }
        val genres = if (genresRaw.isNotEmpty()) {
            genresRaw.mapNotNull { g ->
                val name = g.str("name", "title", "genre") ?: return@mapNotNull null
                val gSlug = extractSlug(g.str("slug", "id", "url")).ifBlank { name.lowercase().replace(" ", "-") }
                Genre(gSlug, name)
            }
        } else {
            root.strList("genres", "genre").ifEmpty { infoObj.strList("genres", "genre") }
                .map { Genre(it.lowercase().replace(" ", "-"), it) }
        }

        val epObjs = root.arr("episodes", "episode_list", "list_episode")
            .ifEmpty { infoObj.arr("episodes", "episode_list") }
        val parsedEpisodes = if (epObjs.isNotEmpty()) {
            toEpisodeList(epObjs)
        } else {
            episodesFallback
        }

        return AnimeDetail(
            slug = slug,
            title = title,
            alternativeTitle = altTitle,
            posterUrl = poster,
            synopsis = synopsis,
            score = score,
            status = status,
            type = type,
            studio = studio,
            releaseYear = year,
            genres = genres,
            episodes = parsedEpisodes,
            sourceId = sourceId
        )
    }

    fun toEpisodeList(element: JsonElement?): List<Episode> {
        val direct = element.asArr()?.mapNotNull { it.asObj() }
            ?: element.asObj()?.arr("episodes", "episode_list", "list", "data")
            ?: emptyList()
        return toEpisodeList(direct)
    }

    fun toEpisodeList(objs: List<JsonObject>): List<Episode> {
        return objs.mapIndexedNotNull { idx, obj ->
            val rawSlug = extractSlug(obj.str("slug", "episode_slug", "id", "url", "href"))
            val number = obj.str("episode", "ep", "number", "episode_number")
                ?: Regex("(\\d+(?:\\.\\d+)?)").find(rawSlug)?.groupValues?.getOrNull(1)
                ?: (idx + 1).toString()
            val title = obj.str("title", "name", "episode_title") ?: "Episode $number"
            val id = rawSlug.ifBlank { number }
            val date = obj.str("date", "released", "release_date", "created_at")
            Episode(
                id = id,
                number = number,
                title = title,
                releaseDate = date,
                slug = rawSlug.ifBlank { id }
            )
        }
    }

    fun toSchedule(element: JsonElement?, sourceId: AnimeSourceId): Schedule {
        val daysOrder = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
        val obj = element.asObj()
        val arr = element.asArr()

        if (arr != null) {
            val days = arr.mapNotNull { dayEl ->
                val dayObj = dayEl.asObj() ?: return@mapNotNull null
                val dayName = normalizeDay(dayObj.str("day", "hari", "name", "title") ?: "Lainnya")
                val items = dayObj.arr("anime", "animes", "animeList", "list", "items")
                    .mapNotNull { toCard(it, sourceId) }
                ScheduleDay(dayName, items)
            }
            return Schedule(days)
        }

        if (obj != null) {
            // Cek apakah key langsung berupa nama hari (senin/monday, dll)
            val mapped = mutableListOf<ScheduleDay>()
            for ((k, v) in obj.entries) {
                val list = v.asArr()?.mapNotNull { it.asObj()?.let { card -> toCard(card, sourceId) } }
                if (!list.isNullOrEmpty()) {
                    mapped.add(ScheduleDay(normalizeDay(k), list))
                }
            }
            if (mapped.isNotEmpty()) {
                val sorted = mapped.sortedBy { day ->
                    val idx = daysOrder.indexOfFirst { it.equals(day.dayName, ignoreCase = true) }
                    if (idx == -1) 99 else idx
                }
                return Schedule(sorted)
            }
            val nested = obj.arr("schedule", "days", "data")
            if (nested.isNotEmpty()) {
                val days = nested.mapNotNull { dayObj ->
                    val dayName = normalizeDay(dayObj.str("day", "hari", "name") ?: "Lainnya")
                    val items = dayObj.arr("anime", "animes", "animeList", "list").mapNotNull { toCard(it, sourceId) }
                    ScheduleDay(dayName, items)
                }
                return Schedule(days)
            }
        }
        return Schedule(emptyList())
    }

    fun toGenreList(element: JsonElement?): List<Genre> {
        val arr = element.asArr()?.mapNotNull { it.asObj() }
            ?: element.asObj()?.arr("genres", "genre_list", "data", "list")
            ?: emptyList()
        if (arr.isNotEmpty()) {
            return arr.mapNotNull { g ->
                val name = g.str("name", "title", "genre") ?: return@mapNotNull null
                val slug = extractSlug(g.str("slug", "id", "url")).ifBlank { name.lowercase().replace(" ", "-") }
                Genre(slug, name)
            }
        }
        return defaultGenreFallback()
    }

    fun defaultGenreFallback(): List<Genre> = listOf(
        Genre("action", "Action"),
        Genre("adventure", "Adventure"),
        Genre("comedy", "Comedy"),
        Genre("drama", "Drama"),
        Genre("fantasy", "Fantasy"),
        Genre("isekai", "Isekai"),
        Genre("mystery", "Mystery"),
        Genre("romance", "Romance"),
        Genre("sci-fi", "Sci-Fi"),
        Genre("slice-of-life", "Slice of Life"),
        Genre("sports", "Sports"),
        Genre("supernatural", "Supernatural")
    )

    private fun normalizeDay(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("mon") || lower.contains("senin") -> "Senin"
            lower.contains("tue") || lower.contains("selasa") -> "Selasa"
            lower.contains("wed") || lower.contains("rabu") -> "Rabu"
            lower.contains("thu") || lower.contains("kamis") -> "Kamis"
            lower.contains("fri") || lower.contains("jum") -> "Jumat"
            lower.contains("sat") || lower.contains("sabtu") -> "Sabtu"
            lower.contains("sun") || lower.contains("minggu") -> "Minggu"
            else -> raw.replaceFirstChar { it.uppercase() }
        }
    }

    fun addSourceIfValid(
        target: MutableList<StreamSource>,
        url: String?,
        quality: String?,
        serverName: String
    ) {
        if (url.isNullOrBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) return
        if (target.any { it.url == url }) return
        val q = quality?.takeIf { it.isNotBlank() } ?: inferQuality(url)
        val isHls = url.contains(".m3u8", ignoreCase = true) || q.contains("hls", ignoreCase = true)
        target.add(
            StreamSource(
                label = "$serverName · $q",
                quality = q,
                url = url,
                isHls = isHls,
                serverName = serverName
            )
        )
    }
}
