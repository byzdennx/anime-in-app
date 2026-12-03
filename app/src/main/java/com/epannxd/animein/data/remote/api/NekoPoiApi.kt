package com.epannxd.animein.data.remote.api

import com.epannxd.animein.data.remote.dto.ApiResponseDto
import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 5) NEKOPOI API (Khusus usia 17+ / terkunci) — https://anime-h-ytta.vercel.app
 * Seluruh 19 endpoint resmi dipetakan lengkap.
 */
interface NekoPoiApi {
    @GET("api/home")
    suspend fun getHome(): ApiResponseDto<JsonElement>

    @GET("api/latest")
    suspend fun getLatest(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>

    @GET("api/categories")
    suspend fun getCategories(): ApiResponseDto<JsonElement>

    @GET("api/category/{cat}")
    suspend fun getByCategory(
        @Path("cat") category: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>

    @GET("api/info")
    suspend fun getInfo(): ApiResponseDto<JsonElement>

    @GET("api/genres")
    suspend fun getGenres(): ApiResponseDto<JsonElement>

    @GET("api/genre/{genre}")
    suspend fun getByGenre(
        @Path("genre") genre: String,
        @Query("page") page: Int = 1
    ): ApiResponseDto<JsonElement>

    @GET("api/hentai-list")
    suspend fun getHentaiList(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/jav-list")
    suspend fun getJavList(@Query("page") page: Int = 1): ApiResponseDto<JsonElement>

    @GET("api/schedule")
    suspend fun getSchedule(): ApiResponseDto<JsonElement>

    @GET("api/series/{slug}")
    suspend fun getSeries(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/episode/{slug}")
    suspend fun getEpisode(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/stream/extract/{slug}")
    suspend fun extractStream(@Path("slug") slug: String): ApiResponseDto<JsonElement>

    @GET("api/stream/video")
    suspend fun getStreamVideo(@Query("url") url: String): ApiResponseDto<JsonElement>

    @GET("api/stream/hls")
    suspend fun getStreamHls(@Query("url") url: String): ApiResponseDto<JsonElement>

    @GET("api/detail")
    suspend fun getDetailByUrl(@Query("url") url: String): ApiResponseDto<JsonElement>

    @GET("api/random")
    suspend fun getRandom(): ApiResponseDto<JsonElement>
}
