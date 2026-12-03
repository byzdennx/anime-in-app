package com.epannxd.animein.data.notifications

import com.epannxd.animein.data.repository.AuthRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AnimeInMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var authRepository: AuthRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        serviceScope.launch {
            authRepository.syncFcmToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val channel = data["channel"] ?: "system"
        val title = message.notification?.title ?: data["title"] ?: "Anime-in"
        val body = message.notification?.body ?: data["body"] ?: "Ada pembaruan baru di arsipmu."
        val deepLink = data["deepLink"]

        NotificationChannels.showNotification(
            context = applicationContext,
            channelKey = channel,
            title = title,
            body = body,
            deepLink = deepLink
        )
    }
}
