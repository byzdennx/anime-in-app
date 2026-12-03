package com.epannxd.animein.data.remote.api

import com.epannxd.animein.data.remote.dto.ApiResponseDto
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 1) SAMEHADAKU API — https://samehadaku-unofficial.vercel.app
 */
interface SamehadakuApi {
    @GET("api/home")
    suspend fun getHome(): ApiResponseDto<JsonElement>

    @GET("api/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}")
    suspend fun getDetail(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/episodes")
    suspend fun getEpisodes(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/episode/{ep}/stream")
    suspend fun getEpisodeStream(
        @Path("slug") slug: String,
        @Path("ep") ep: String
    ): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/streams")
    suspend fun getAnimeStreams(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/schedule")
    suspend fun getSchedule(): ApiResponseDto<JsonElement>

    @GET("api/batch")
    suspend fun getBatch(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/list")
    suspend fun getList(
        @Query("letter") letter: String? = null,
        @Query("order") order: String? = null,
        @Query("genre") genre: String? = null,
        @Query("type") type: String? = null,
        @Query("status") status: String? = null,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>
}

/**
 * 2) KURONIME API — https://kuro-wheat.vercel.app
 */
interface KuronimeApi {
    @GET("api/search")
    suspend fun search(@Query("q") query: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}")
    suspend fun getDetail(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/episodes")
    suspend fun getEpisodes(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/episode/{slug}/stream")
    suspend fun getEpisodeStream(@Path("slug") episodeSlug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/streams")
    suspend fun getAnimeStreams(
        @Path("slug") slug: String,
        @Query("concurrency") concurrency: Int = 3
    ): ApiResponseDto<JsonElement>
}

/**
 * 3) MIRAINIME API — https://mirai-wheat.vercel.app
 */
interface MirainimeApi {
    @GET("api/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}")
    suspend fun getDetail(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/episodes")
    suspend fun getEpisodes(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/episode/{ep}/stream")
    suspend fun getEpisodeStream(
        @Path("slug") slug: String,
        @Path("ep") ep: String
    ): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/streams")
    suspend fun getAnimeStreams(
        @Path("slug") slug: String,
        @Query("ep") ep: String? = null,
        @Query("concurrency") concurrency: Int = 3
    ): ApiResponseDto<JsonElement>

    @GET("api/latest")
    suspend fun getLatest(): ApiResponseDto<JsonElement>

    @GET("api/ongoing")
    suspend fun getOngoing(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/upcoming")
    suspend fun getUpcoming(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/list")
    suspend fun getList(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/genres")
    suspend fun getGenres(): ApiResponseDto<JsonElement>

    @GET("api/genre/{slug}")
    suspend fun getByGenre(
        @Path("slug") slug: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>
}

/**
 * 4) OTAKUDESU API — https://otakudesuu-wheat.vercel.app
 */
interface OtakudesuApi {
    @GET("api/home")
    suspend fun getHome(): ApiResponseDto<JsonElement>

    @GET("api/ongoing")
    suspend fun getOngoing(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/completed")
    suspend fun getCompleted(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}")
    suspend fun getDetail(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/episodes")
    suspend fun getEpisodes(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/episode/{ep}/stream")
    suspend fun getEpisodeStream(
        @Path("slug") slug: String,
        @Path("ep") ep: String
    ): ApiResponseDto<JsonElement>

    @GET("api/anime/{slug}/streams")
    suspend fun getAnimeStreams(
        @Path("slug") slug: String,
        @Query("ep") ep: String? = null,
        @Query("concurrency") concurrency: Int = 3
    ): ApiResponseDto<JsonElement>

    @GET("api/genres")
    suspend fun getGenres(): ApiResponseDto<JsonElement>

    @GET("api/genre/{slug}")
    suspend fun getByGenre(
        @Path("slug") slug: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>

    @GET("api/schedule")
    suspend fun getSchedule(
        @Query("day") day: String? = null,
        @Query("posters") posters: Boolean = true
    ): ApiResponseDto<JsonElement>
}
