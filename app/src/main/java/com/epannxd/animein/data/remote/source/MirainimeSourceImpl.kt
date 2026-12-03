package com.epannxd.animein.data.remote.source

import com.epannxd.animein.data.remote.api.MirainimeApi
import com.epannxd.animein.data.remote.dto.JsonExtract.arr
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
 * Implementasi 3: MIRAINIME API (MP4 streaming.sources[] + GDrive + HLS)
 */
class MirainimeSourceImpl @Inject constructor(
    private val api: MirainimeApi
) : AnimeSource {

    override val sourceId: AnimeSourceId = AnimeSourceId.MIRAINIME

    override suspend fun home(): HomeFeed = withRetry {
        val latest = runCatching {
            CommonAnimeMapper.toCardList(api.getLatest().requireData(), sourceId)
        }.getOrDefault(emptyList())
        val ongoing = runCatching {
            CommonAnimeMapper.toCardList(api.getOngoing(1).requireData(), sourceId)
        }.getOrDefault(emptyList())
        val genres = runCatching { genres() }.getOrDefault(CommonAnimeMapper.defaultGenreFallback())

        HomeFeed(
            sourceId = sourceId,
            topTen = ongoing.take(10),
            latestEpisodes = latest.ifEmpty { ongoing },
            movies = emptyList(),
            genres = genres
        )
    }

    override suspend fun search(q: String, page: Int): List<AnimeCard> = withRetry {
        val data = api.search(q, page).requireData()
        CommonAnimeMapper.toCardList(data, sourceId)
    }

    override suspend fun detail(slug: String): AnimeDetail = withRetry {
        val data = api.getDetail(slug).requireData()
        val detail = CommonAnimeMapper.toDetail(slug, data, sourceId)
        val eps = if (detail.episodes.isEmpty()) {
            runCatching { episodes(slug) }.getOrDefault(emptyList())
        } else {
            detail.episodes
        }
        detail.copy(episodes = eps)
    }

    override suspend fun episodes(slug: String): List<Episode> = withRetry {
        val data = api.getEpisodes(slug).requireData()
        CommonAnimeMapper.toEpisodeList(data)
    }

    override suspend fun stream(slug: String, ep: String): StreamResult = withRetry {
        val data = api.getEpisodeStream(slug, ep).requireData().asObj()
        val sources = mutableListOf<StreamSource>()

        val streamingObj = data.obj("streaming")
        streamingObj.arr("sources").forEach { src ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                src.str("url", "src", "file"),
                src.str("quality", "label", "size"),
                src.str("provider", "server", "name") ?: "Mirai MP4"
            )
        }
        streamingObj.arr("hls").forEach { hls ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                hls.str("url", "src"),
                hls.str("quality") ?: "Auto HLS",
                "Mirai HLS"
            )
        }
        streamingObj.arr("gdrive").forEach { gd ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                gd.str("url", "src"),
                gd.str("quality"),
                "GDrive Mirror"
            )
        }
        // Fallback flat
        val best = data.str("best_stream", "url")
        CommonAnimeMapper.addSourceIfValid(sources, best, "Best", "Mirainime")

        StreamResult(
            animeTitle = data.str("anime_title", "title") ?: slug,
            episodeTitle = data.str("episode_title", "episode") ?: "Episode $ep",
            bestUrl = best ?: sources.firstOrNull()?.url,
            sources = sources,
            usedSource = sourceId
        )
    }

    override suspend fun schedule(): Schedule = Schedule(emptyList())

    override suspend fun genres(): List<Genre> = withRetry {
        val data = api.getGenres().requireData()
        CommonAnimeMapper.toGenreList(data)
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
            status.equals("ongoing", ignoreCase = true) -> api.getOngoing(page).requireData()
            status.equals("upcoming", ignoreCase = true) -> api.getUpcoming(page).requireData()
            else -> api.getList(page).requireData()
        }
        CommonAnimeMapper.toCardList(data, sourceId)
    }
}
