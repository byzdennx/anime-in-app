package com.epannxd.animein.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationChannels {
    const val CHANNEL_EPISODE = "animein_episode"
    const val CHANNEL_ANIME = "animein_anime"
    const val CHANNEL_DM = "animein_dm"
    const val CHANNEL_SYSTEM = "animein_system"

    fun ensureAllCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_EPISODE,
                "Episode Baru",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Kabar episode terbaru dari anime di arsipmu."
            },
            NotificationChannel(
                CHANNEL_ANIME,
                "Anime Baru",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Rekomendasi & rilis musim baru di server."
            },
            NotificationChannel(
                CHANNEL_DM,
                "DM Masuk",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pesan pribadi dari teman yang saling follow."
            },
            NotificationChannel(
                CHANNEL_SYSTEM,
                "Changelog & System",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Catatan pembaruan app & pengumuman EpannXD."
            }
        )
        nm.createNotificationChannels(channels)
    }

    fun channelIdForKey(key: String?): String = when (key?.lowercase()) {
        "episode" -> CHANNEL_EPISODE
        "anime" -> CHANNEL_ANIME
        "dm" -> CHANNEL_DM
        else -> CHANNEL_SYSTEM
    }

    fun showNotification(
        context: Context,
        channelKey: String,
        title: String,
        body: String,
        deepLink: String? = null,
        notificationId: Int = (System.currentTimeMillis() and 0xFFFFFF).toInt()
    ) {
        ensureAllCreated(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!deepLink.isNullOrBlank()) {
                action = Intent.ACTION_VIEW
                data = Uri.parse(deepLink)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelIdForKey(channelKey))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
