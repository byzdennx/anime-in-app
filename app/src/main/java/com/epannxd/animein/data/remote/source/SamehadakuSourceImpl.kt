package com.epannxd.animein.data.remote.source

import com.epannxd.animein.data.remote.api.SamehadakuApi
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
 * Implementasi 1: SAMEHADAKU API (MP4 direct co-proxied: best_stream + servers[].streams[].url)
 */
class SamehadakuSourceImpl @Inject constructor(
    private val api: SamehadakuApi
) : AnimeSource {

    override val sourceId: AnimeSourceId = AnimeSourceId.SAMEHADAKU

    override suspend fun home(): HomeFeed = withRetry {
        val data = api.getHome().requireData().asObj()
        val topTen = CommonAnimeMapper.toCardList(
            data?.get("top10") ?: data?.get("popular") ?: data?.get("trending"),
            sourceId
        ).ifEmpty {
            data?.arr("top10", "top_10", "popular")?.mapNotNull { CommonAnimeMapper.toCard(it, sourceId) }
                ?: emptyList()
        }
        val latest = CommonAnimeMapper.toCardList(
            data?.get("latest") ?: data?.get("recent") ?: data?.get("ongoing"),
            sourceId
        ).ifEmpty {
            data?.arr("latest", "recent", "episodes", "ongoing")
                ?.mapNotNull { CommonAnimeMapper.toCard(it, sourceId) } ?: emptyList()
        }
        val movies = CommonAnimeMapper.toCardList(
            data?.get("movies") ?: data?.get("movie"),
            sourceId
        ).ifEmpty {
            data?.arr("movies", "movie")?.mapNotNull { CommonAnimeMapper.toCard(it, sourceId) }
                ?: emptyList()
        }
        HomeFeed(
            sourceId = sourceId,
            topTen = topTen.take(10),
            latestEpisodes = latest,
            movies = movies,
            genres = CommonAnimeMapper.defaultGenreFallback()
        )
    }

    override suspend fun search(q: String, page: Int): List<AnimeCard> = withRetry {
        val data = api.search(q, page).requireData()
        CommonAnimeMapper.toCardList(data, sourceId)
    }

    override suspend fun detail(slug: String): AnimeDetail = withRetry {
        val data = api.getDetail(slug).requireData()
        val baseDetail = CommonAnimeMapper.toDetail(slug, data, sourceId)
        val eps = if (baseDetail.episodes.isEmpty()) {
            runCatching { episodes(slug) }.getOrDefault(emptyList())
        } else {
            baseDetail.episodes
        }
        baseDetail.copy(episodes = eps)
    }

    override suspend fun episodes(slug: String): List<Episode> = withRetry {
        val data = api.getEpisodes(slug).requireData()
        CommonAnimeMapper.toEpisodeList(data)
    }

    override suspend fun stream(slug: String, ep: String): StreamResult = withRetry {
        val data = api.getEpisodeStream(slug, ep).requireData().asObj()
        val sources = mutableListOf<StreamSource>()

        val bestUrl = data.str("best_stream", "bestStream", "stream_url", "url")
            ?: data.obj("best_stream")?.str("url")
        CommonAnimeMapper.addSourceIfValid(sources, bestUrl, "Best", "Samehadaku Proxy")

        // servers[].streams[].url
        data.arr("servers").forEach { serverObj ->
            val serverName = serverObj.str("name", "server", "title") ?: "Server"
            serverObj.arr("streams", "qualities", "sources").forEach { st ->
                val url = st.str("url", "src", "link")
                val quality = st.str("quality", "resolution", "label")
                CommonAnimeMapper.addSourceIfValid(sources, url, quality, serverName)
            }
        }

        // Fallback jika endpoint stream langsung menaruh array streams/sources
        data.arr("streams", "sources").forEach { st ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                st.str("url", "src"),
                st.str("quality", "label"),
                st.str("server", "name") ?: "Samehadaku"
            )
        }

        val resolvedBest = bestUrl ?: sources.firstOrNull()?.url
        StreamResult(
            animeTitle = data.str("anime_title", "title") ?: slug,
            episodeTitle = data.str("episode_title", "episode") ?: "Episode $ep",
            bestUrl = resolvedBest,
            sources = sources,
            usedSource = sourceId
        )
    }

    override suspend fun schedule(): Schedule = withRetry {
        val data = api.getSchedule().requireData()
        CommonAnimeMapper.toSchedule(data, sourceId)
    }

    override suspend fun genres(): List<Genre> = CommonAnimeMapper.defaultGenreFallback()

    override suspend fun browse(
        letter: String?,
        order: String?,
        genre: String?,
        type: String?,
        status: String?,
        page: Int
    ): List<AnimeCard> = withRetry {
        val data = api.getList(
            letter = letter,
            order = order,
            genre = genre,
            type = type,
            status = status,
            page = page
        ).requireData()
        CommonAnimeMapper.toCardList(data, sourceId)
    }
}
