package com.epannxd.animein.data.remote.source

import com.epannxd.animein.data.remote.api.OtakudesuApi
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
 * Implementasi 4: OTAKUDESU API (MP4/HLS full-proxy)
 */
class OtakudesuSourceImpl @Inject constructor(
    private val api: OtakudesuApi
) : AnimeSource {

    override val sourceId: AnimeSourceId = AnimeSourceId.OTAKUDESU

    override suspend fun home(): HomeFeed = withRetry {
        val data = api.getHome().requireData().asObj()
        val ongoing = CommonAnimeMapper.toCardList(
            data?.get("ongoing") ?: data?.get("recent"),
            sourceId
        )
        val completed = CommonAnimeMapper.toCardList(
            data?.get("completed") ?: data?.get("popular"),
            sourceId
        )
        val genres = runCatching { genres() }.getOrDefault(CommonAnimeMapper.defaultGenreFallback())

        HomeFeed(
            sourceId = sourceId,
            topTen = completed.ifEmpty { ongoing }.take(10),
            latestEpisodes = ongoing,
            movies = completed.take(10),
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

        val best = data.str("best_stream", "stream_url", "url")
        CommonAnimeMapper.addSourceIfValid(sources, best, "Best", "Otakudesu Proxy")

        val streamingObj = data.obj("streaming")
        streamingObj.arr("sources", "hls").forEach { src ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                src.str("url", "src"),
                src.str("quality", "resolution", "label"),
                src.str("server", "name") ?: "Otakudesu"
            )
        }
        data.arr("servers", "qualities").forEach { qObj ->
            val qLabel = qObj.str("quality", "title", "resolution")
            val direct = qObj.str("url", "src")
            CommonAnimeMapper.addSourceIfValid(sources, direct, qLabel, qObj.str("name") ?: "Otakudesu")
            qObj.arr("streams", "servers", "links").forEach { link ->
                CommonAnimeMapper.addSourceIfValid(
                    sources,
                    link.str("url", "src", "href"),
                    qLabel ?: link.str("quality"),
                    link.str("name", "server") ?: "Otakudesu Mirror"
                )
            }
        }

        StreamResult(
            animeTitle = data.str("anime_title", "title") ?: slug,
            episodeTitle = data.str("episode_title", "episode") ?: "Episode $ep",
            bestUrl = best ?: sources.firstOrNull()?.url,
            sources = sources,
            usedSource = sourceId
        )
    }

    override suspend fun schedule(): Schedule = withRetry {
        val data = api.getSchedule(day = null, posters = true).requireData()
        CommonAnimeMapper.toSchedule(data, sourceId)
    }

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
            status.equals("completed", ignoreCase = true) -> api.getCompleted(page).requireData()
            else -> api.getOngoing(page).requireData()
        }
        CommonAnimeMapper.toCardList(data, sourceId)
    }
}
