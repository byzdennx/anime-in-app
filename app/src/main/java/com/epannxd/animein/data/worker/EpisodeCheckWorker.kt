package com.epannxd.animein.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.epannxd.animein.data.local.db.WatchlistDao
import com.epannxd.animein.data.notifications.NotificationChannels
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.repository.AnimeRepository
import com.google.firebase.auth.FirebaseAuth
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class EpisodeCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val repository: AnimeRepository,
    private val watchlistDao: WatchlistDao,
    private val socialRepository: SocialRepository,
    private val auth: FirebaseAuth
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val prefs = repository.preferences.first()
            if (prefs.activeSource.isAdultOnly && !prefs.isAdultGateActive) {
                return Result.success()
            }
            val saved = watchlistDao.observeAll().first()
            if (saved.isEmpty()) return Result.success()

            val homeFeed = repository.getHome(forceRefresh = true).getOrNull() ?: return Result.retry()
            val latestMap = homeFeed.latestEpisodes.associateBy { it.slug }

            val trackedPrefs = applicationContext.getSharedPreferences("animein_ep_tracker", Context.MODE_PRIVATE)
            val editor = trackedPrefs.edit()

            saved.take(15).forEach { item ->
                val fresh = latestMap[item.slug] ?: return@forEach
                val epLabel = fresh.latestEpisode ?: return@forEach
                val key = "${item.sourceId}_${item.slug}"
                val prev = trackedPrefs.getString(key, null)

                if (prev != null && prev != epLabel) {
                    val deepLink = "animein://anime/${item.sourceId}/${item.slug}"
                    NotificationChannels.showNotification(
                        context = applicationContext,
                        channelKey = "episode",
                        title = "${item.title} rilis baru!",
                        body = "$epLabel sudah tersedia untuk ditonton.",
                        deepLink = deepLink
                    )
                    if (auth.currentUser != null && !item.sourceId.equals(AnimeSourceId.NEKOPOI.name, ignoreCase = true)) {
                        socialRepository.createLocalSyncedNotification(
                            channel = "episode",
                            title = "${item.title} rilis baru!",
                            body = "$epLabel sudah tersedia di arsip.",
                            deepLink = deepLink
                        )
                    }
                }
                editor.putString(key, epLabel)
            }
            editor.apply()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "animein_episode_check_15m"
    }
}
