package com.epannxd.animein.di

import android.content.Context
import androidx.room.Room
import com.epannxd.animein.data.adblock.AdBlockInterceptor
import com.epannxd.animein.data.local.db.AnimeInDatabase
import com.epannxd.animein.data.local.db.CachedFeedDao
import com.epannxd.animein.data.local.db.SearchHistoryDao
import com.epannxd.animein.data.local.db.StreakDao
import com.epannxd.animein.data.local.db.UserStatsDao
import com.epannxd.animein.data.local.db.WatchHistoryDao
import com.epannxd.animein.data.local.db.WatchlistDao
import com.epannxd.animein.data.remote.api.KuronimeApi
import com.epannxd.animein.data.remote.api.MirainimeApi
import com.epannxd.animein.data.remote.api.NekoPoiApi
import com.epannxd.animein.data.remote.api.OtakudesuApi
import com.epannxd.animein.data.remote.api.SamehadakuApi
import com.epannxd.animein.data.remote.source.KuronimeSourceImpl
import com.epannxd.animein.data.remote.source.MirainimeSourceImpl
import com.epannxd.animein.data.remote.source.NekoPoiSourceImpl
import com.epannxd.animein.data.remote.source.OtakudesuSourceImpl
import com.epannxd.animein.data.remote.source.SamehadakuSourceImpl
import com.epannxd.animein.data.repository.AnimeRepositoryImpl
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.domain.source.AnimeSource
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.CertificatePinner
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideHttpCache(@ApplicationContext context: Context): Cache {
        val cacheDir = File(context.cacheDir, "animein_http_cache")
        return Cache(cacheDir, 30L * 1024L * 1024L)
    }

    @Provides
    @Singleton
    fun provideCertificatePinner(): CertificatePinner =
        CertificatePinner.Builder()
            // Pin Root CA stabil (anti-bricking saat rotasi leaf cert CDN)
            .add(
                "api.github.com",
                "sha256/r/mIkG3eEpVdm+u/ko/cwxzOMo1bk4TyHIlByibiA5E=", // DigiCert Global Root CA
                "sha256/i7WTqTvh0OioIruIfFR4kMPnBqrS2rdiVPl/s2uC/CY=", // DigiCert Global Root G2
                "sha256/x4QzPSC810K5/cMjb05Qm4k3Bw5zBn4lTdO/nEW/Td4=", // USERTrust RSA
                "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M="  // ISRG Root X1
            )
            .add(
                "*.vercel.app",
                "sha256/C5+lpZ7tcVwmwQIMcRtPbsQtWLABXhQzejna0wHFr8M=", // ISRG Root X1
                "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=", // ISRG Root X2
                "sha256/hxqRlPTu1bMS/0DITB1SSu0vd4u/8l8TjPgfaAp63Gc=", // GTS Root R1
                "sha256/mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c="  // GTS Root R4
            )
            .build()

    @Provides
    @Singleton
    fun provideOkHttpClient(
        adBlockInterceptor: AdBlockInterceptor,
        cache: Cache,
        certificatePinner: CertificatePinner
    ): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .cache(cache)
            .certificatePinner(certificatePinner)
            .addInterceptor(adBlockInterceptor)
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideSamehadakuApi(client: OkHttpClient, json: Json): SamehadakuApi =
        buildRetrofit(AnimeSourceId.SAMEHADAKU.baseUrl, client, json).create(SamehadakuApi::class.java)

    @Provides
    @Singleton
    fun provideKuronimeApi(client: OkHttpClient, json: Json): KuronimeApi =
        buildRetrofit(AnimeSourceId.KURONIME.baseUrl, client, json).create(KuronimeApi::class.java)

    @Provides
    @Singleton
    fun provideMirainimeApi(client: OkHttpClient, json: Json): MirainimeApi =
        buildRetrofit(AnimeSourceId.MIRAINIME.baseUrl, client, json).create(MirainimeApi::class.java)

    @Provides
    @Singleton
    fun provideOtakudesuApi(client: OkHttpClient, json: Json): OtakudesuApi =
        buildRetrofit(AnimeSourceId.OTAKUDESU.baseUrl, client, json).create(OtakudesuApi::class.java)

    @Provides
    @Singleton
    fun provideNekoPoiApi(client: OkHttpClient, json: Json): NekoPoiApi =
        buildRetrofit(AnimeSourceId.NEKOPOI.baseUrl, client, json).create(NekoPoiApi::class.java)

    @Provides
    @Singleton
    fun provideAnimeSourcesMap(
        samehadaku: SamehadakuSourceImpl,
        kuronime: KuronimeSourceImpl,
        mirainime: MirainimeSourceImpl,
        otakudesu: OtakudesuSourceImpl,
        nekoPoi: NekoPoiSourceImpl
    ): Map<AnimeSourceId, AnimeSource> = mapOf(
        AnimeSourceId.SAMEHADAKU to samehadaku,
        AnimeSourceId.KURONIME to kuronime,
        AnimeSourceId.MIRAINIME to mirainime,
        AnimeSourceId.OTAKUDESU to otakudesu,
        AnimeSourceId.NEKOPOI to nekoPoi
    )
}

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFirestore(@ApplicationContext context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    @Provides
    @Singleton
    fun provideFirebaseFunctions(): FirebaseFunctions =
        FirebaseFunctions.getInstance("us-central1")

    @Provides
    @Singleton
    fun provideFirebaseMessaging(): FirebaseMessaging =
        FirebaseMessaging.getInstance()
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AnimeInDatabase =
        Room.databaseBuilder(context, AnimeInDatabase::class.java, "animein.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides fun provideWatchlistDao(db: AnimeInDatabase): WatchlistDao = db.watchlistDao()
    @Provides fun provideWatchHistoryDao(db: AnimeInDatabase): WatchHistoryDao = db.watchHistoryDao()
    @Provides fun provideSearchHistoryDao(db: AnimeInDatabase): SearchHistoryDao = db.searchHistoryDao()
    @Provides fun provideStreakDao(db: AnimeInDatabase): StreakDao = db.streakDao()
    @Provides fun provideUserStatsDao(db: AnimeInDatabase): UserStatsDao = db.userStatsDao()
    @Provides fun provideCachedFeedDao(db: AnimeInDatabase): CachedFeedDao = db.cachedFeedDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindAnimeRepository(impl: AnimeRepositoryImpl): AnimeRepository
}
