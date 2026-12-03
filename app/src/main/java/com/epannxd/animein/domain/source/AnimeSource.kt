package com.epannxd.animein.domain.source

import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.HomeFeed
import com.epannxd.animein.domain.model.Schedule
import com.epannxd.animein.domain.model.StreamResult

/**
 * Kontrak seragam untuk 4 backend streaming Anime-in.
 */
interface AnimeSource {
    val sourceId: AnimeSourceId

    suspend fun home(): HomeFeed

    suspend fun search(q: String, page: Int = 1): List<AnimeCard>

    suspend fun detail(slug: String): AnimeDetail

    suspend fun episodes(slug: String): List<Episode>

    suspend fun stream(slug: String, ep: String): StreamResult

    suspend fun schedule(): Schedule

    suspend fun genres(): List<Genre>

    suspend fun browse(
        letter: String? = null,
        order: String? = null,
        genre: String? = null,
        type: String? = null,
        status: String? = null,
        page: Int = 1
    ): List<AnimeCard>
}
