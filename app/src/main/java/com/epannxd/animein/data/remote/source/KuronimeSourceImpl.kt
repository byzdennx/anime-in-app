package com.epannxd.animein.data.remote.source

import com.epannxd.animein.data.remote.api.KuronimeApi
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
 * Implementasi 2: KURONIME API (HLS .m3u8 via streaming.hls[].url)
 */
class KuronimeSourceImpl @Inject constructor(
    private val api: KuronimeApi
) : AnimeSource {

    override val sourceId: AnimeSourceId = AnimeSourceId.KURONIME

    override suspend fun home(): HomeFeed = withRetry {
        // Kuronime tidak punya endpoint /home khusus; kurasi via search populer
        val latest = runCatching { search("2025") }.getOrDefault(emptyList())
        val top = runCatching { search("a") }.getOrDefault(emptyList())
        HomeFeed(
            sourceId = sourceId,
            topTen = top.take(10),
            latestEpisodes = latest.ifEmpty { top },
            movies = emptyList(),
            genres = CommonAnimeMapper.defaultGenreFallback()
        )
    }

    override suspend fun search(q: String, page: Int): List<AnimeCard> = withRetry {
        val data = api.search(q).requireData()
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
        val episodeSlug = if (ep.contains(slug)) ep else ep
        val data = api.getEpisodeStream(episodeSlug).requireData().asObj()
        val sources = mutableListOf<StreamSource>()

        val streamingObj = data.obj("streaming")
        streamingObj.arr("hls").forEach { hls ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                hls.str("url", "src"),
                hls.str("quality", "resolution") ?: "Auto HLS",
                hls.str("server", "name") ?: "Kuronime HLS"
            )
        }
        streamingObj.arr("sources", "mp4").forEach { mp4 ->
            CommonAnimeMapper.addSourceIfValid(
                sources,
                mp4.str("url", "src"),
                mp4.str("quality", "resolution"),
                "Kuronime MP4"
            )
        }

        val best = data.str("best_stream", "url") ?: sources.firstOrNull()?.url
        StreamResult(
            animeTitle = data.str("anime_title", "title") ?: slug,
            episodeTitle = data.str("episode_title", "episode") ?: "Episode $ep",
            bestUrl = best,
            sources = sources,
            usedSource = sourceId
        )
    }

    override suspend fun schedule(): Schedule = Schedule(emptyList())

    override suspend fun genres(): List<Genre> = CommonAnimeMapper.defaultGenreFallback()

    override suspend fun browse(
        letter: String?,
        order: String?,
        genre: String?,
        type: String?,
        status: String?,
        page: Int
    ): List<AnimeCard> = withRetry {
        val q = genre ?: letter ?: "a"
        search(q, page)
    }
}
