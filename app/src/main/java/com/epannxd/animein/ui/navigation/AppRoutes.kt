package com.epannxd.animein.ui.navigation

import kotlinx.serialization.Serializable

sealed interface PendingDeepLink {
    data class Watch(val source: String, val slug: String, val episodeNumber: String) : PendingDeepLink
    data class Anime(val source: String, val slug: String) : PendingDeepLink
    data class Dm(val threadId: String) : PendingDeepLink
    data class Profile(val uid: String) : PendingDeepLink
    data object PublicChat : PendingDeepLink
}

@Serializable
data object SplashRoute

@Serializable
data object OnboardingRoute

@Serializable
data object LoginRoute

@Serializable
data object HomeRoute

@Serializable
data object SearchRoute

@Serializable
data object ScheduleRoute

@Serializable
data object WatchlistRoute

@Serializable
data object ProfileRoute

@Serializable
data object PublicChatRoute

@Serializable
data object DmListRoute

@Serializable
data class DmChatRoute(val threadId: String)

@Serializable
data class PublicUserProfileRoute(val uid: String)

@Serializable
data object NotificationsRoute

@Serializable
data object AdminRoute

@Serializable
data class BrowseRoute(
    val genreSlug: String? = null,
    val genreName: String? = null
)

@Serializable
data class DetailRoute(
    val slug: String,
    val title: String,
    val posterUrl: String,
    val sourceName: String
)

@Serializable
data class PlayerRoute(
    val slug: String,
    val episodeId: String,
    val episodeNumber: String,
    val episodeTitle: String,
    val animeTitle: String,
    val posterUrl: String,
    val sourceName: String,
    val initialPositionMs: Long = 0L
)

@Serializable
data object SettingsRoute

@Serializable
data object AboutRoute
