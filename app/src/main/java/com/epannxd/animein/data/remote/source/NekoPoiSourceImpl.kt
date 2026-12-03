package com.epannxd.animein.data.remote.source

import com.epannxd.animein.data.remote.api.NekoPoiApi
import com.epannxd.animein.data.remote.dto.JsonExtract.arr
import com.epannxd.animein.data.remote.dto.JsonExtract.asArr
import com.epannxd.animein.data.remote.dto.JsonExtract.asObj
import com.epannxd.animein.data.remote.dto.JsonExtract.obj
import com.epannxd.animein.data.remote.dto.JsonExtract.str
import com.epannxd.animein.data.remote.mapper.CommonAnimeMapper
import com.epannxd.animein.data.remote.mapper.requireData
import com.epannxd.animein.data.remote.mapper.withRetry
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.HomeFeed
import com.epannxd.animein.domain.model.Schedule
import com.epannxd.animein.domain.model.StreamResult
import com.epannxd.animein.domain.model.StreamSource
import com.epannxd.animein.domain.source.AnimeSource
import javax.inject.Inject

/**
 * Implementasi 5: NEKOPOI API (khusus usia 17+ yang terverifikasi & tidak terkunci).
 */
class NekoPoiSourceImpl @Inject constructor(
    private val api: NekoPoiApi
) : AnimeSource {

    override val sourceId: AnimeSourceId = AnimeSourceId.NEKOPOI

    override suspend fun home(): HomeFeed = withRetry {
        val data = api.getHome().requireData().asObj()
        val latest = CommonAnimeMapper.toCardList(
            data?.get("latest") ?: data?.get("recent") ?: data?.get("episodes") ?: data,
            sourceId
        )
        val series = CommonAnimeMapper.toCardList(
            data?.get("series") ?: data?.get("popular") ?: data?.get("hentai"),
            sourceId
        ).ifEmpty {
            runCatching { CommonAnimeMapper.toCardList(api.getHentaiList(1).requireData(), sourceId) }
                .getOrDefault(emptyList())
        }
        val jav = CommonAnimeMapper.toCardList(
            data?.get("jav") ?: data?.get("movies"),
            sourceId
        )
        val genres = runCatching { genres() }.getOrDefault(CommonAnimeMapper.defaultGenreFallback())

        HomeFeed(
            sourceId = sourceId,
            topTen = series.ifEmpty { latest }.take(10),
            latestEpisodes = latest.ifEmpty { series },
            movies = jav.ifEmpty { series.take(10) },
            genres = genres
        )
    }

    override suspend fun search(q: String, page: Int): List<AnimeCard> = withRetry {
        val data = api.search(q, page).requireData()
        CommonAnimeMapper.toCardList(data, sourceId)
    }

    override suspend fun detail(slug: String): AnimeDetail = withRetry {
        val primary = runCatching { api.getSeries(slug).requireData() }.getOrNull()
            ?: api.getEpisode(slug).requireData()
        val parsed = CommonAnimeMapper.toDetail(slug, primary, sourceId)
        val eps = parsed.episodes.ifEmpty {
            listOf(Episode(id = slug, number = "1", title = parsed.title, slug = slug))
        }
        parsed.copy(episodes = eps)
    }

    override suspend fun episodes(slug: String): List<Episode> = withRetry {
        val seriesRes = runCatching { api.getSeries(slug).requireData() }.getOrNull()
        val eps = CommonAnimeMapper.toEpisodeList(seriesRes)
        if (eps.isNotEmpty()) eps else listOf(Episode(id = slug, number = "1", title = "Episode 1", slug = slug))
    }

    override suspend fun stream(slug: String, ep: String): StreamResult = withRetry {
        val epSlug = ep.ifBlank { slug }
        val extracted = runCatching { api.extractStream(epSlug).requireData().asObj() }.getOrNull()
        val epData = extracted ?: runCatching { api.getEpisode(epSlug).requireData().asObj() }.getOrNull()

        val sources = mutableListOf<StreamSource>()
        val directBest = epData.str("best_stream", "stream_url", "video_url", "hls_url", "url")
        CommonAnimeMapper.addSourceIfValid(sources, directBest, "HD", "NekoPoi Direct")

        epData.arr("streams", "sources", "servers", "links", "mirrors").forEach { item ->
            val u = item.str("url", "src", "file", "link", "href")
            val q = item.str("quality", "resolution", "label")
            val s = item.str("server", "name", "provider") ?: "NekoPoi"
            CommonAnimeMapper.addSourceIfValid(sources, u, q, s)
        }

        epData.obj("streaming")?.arr("sources", "hls", "mp4")?.forEach { item ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                item.str("url", "src", "file"),
                item.str("quality", "resolution"),
                item.str("server", "name") ?: "NekoPoi"
            )
        }

        // Resolve via stream/video or stream/hls if only indirect URL exists
        if (sources.isEmpty() && !directBest.isNullOrBlank()) {
            val resolved = runCatching { api.getStreamHls(directBest).requireData().asObj() }.getOrNull()
                ?: runCatching { api.getStreamVideo(directBest).requireData().asObj() }.getOrNull()
            CommonAnimeMapper.addSourceIfValid(
                sources,
                resolved.str("url", "stream_url", "hls"),
                "Auto",
                "NekoPoi Proxy"
            )
        }

        StreamResult(
            animeTitle = epData.str("series_title", "anime_title", "title") ?: slug,
            episodeTitle = epData.str("episode_title", "title") ?: "Episode $epSlug",
            bestUrl = sources.firstOrNull()?.url ?: directBest,
            sources = sources,
            usedSource = sourceId
        )
    }

    override suspend fun schedule(): Schedule = withRetry {
        val data = api.getSchedule().requireData()
        CommonAnimeMapper.toSchedule(data, sourceId)
    }

    override suspend fun genres(): List<Genre> = withRetry {
        val data = api.getGenres().requireData()
        val parsed = CommonAnimeMapper.toGenreList(data)
        if (parsed.isNotEmpty()) parsed else CommonAnimeMapper.defaultGenreFallback()
    }

    override suspend fun browse(
        letter: String?,
        order: String?,
        genre: String?,
        type: String?,
        status: String?,
        page: Int
    ): List<AnimeCard> = withRetry {
        val data = when {
            !genre.isNullOrBlank() -> api.getByGenre(genre, page).requireData()
            type.equals("jav", ignoreCase = true) -> api.getJavList(page).requireData()
            type.equals("hentai", ignoreCase = true) -> api.getHentaiList(page).requireData()
            type.equals("random", ignoreCase = true) -> api.getRandom().requireData()
            else -> api.getLatest(page).requireData()
        }
        val arr = data.asArr()
        if (arr != null) {
            CommonAnimeMapper.toCardList(arr, sourceId)
        } else {
            CommonAnimeMapper.toCardList(data, sourceId)
        }
    }
}
