package com.epannxd.animein.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.epannxd.animein.data.adblock.AdGuardEngine
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.ChangelogEntry
import com.epannxd.animein.domain.model.UserPreferences
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.BottomNavItem
import com.epannxd.animein.ui.components.GlassBottomBar
import com.epannxd.animein.ui.components.GlassMiniplayer
import com.epannxd.animein.ui.player.PlaybackManager
import com.epannxd.animein.ui.screens.about.AboutScreen
import com.epannxd.animein.ui.screens.admin.AdminDashboardScreen
import com.epannxd.animein.ui.screens.auth.LoginScreen
import com.epannxd.animein.ui.screens.browse.BrowseScreen
import com.epannxd.animein.ui.screens.chat.PublicChatScreen
import com.epannxd.animein.ui.screens.detail.DetailScreen
import com.epannxd.animein.ui.screens.dm.DmChatScreen
import com.epannxd.animein.ui.screens.dm.DmListScreen
import com.epannxd.animein.ui.screens.home.HomeScreen
import com.epannxd.animein.ui.screens.notifications.ChangelogSheet
import com.epannxd.animein.ui.screens.notifications.NotificationCenterScreen
import com.epannxd.animein.ui.screens.onboarding.OnboardingScreen
import com.epannxd.animein.ui.screens.player.PlayerScreen
import com.epannxd.animein.ui.screens.profile.ProfileScreen
import com.epannxd.animein.ui.screens.profile.PublicUserProfileScreen
import com.epannxd.animein.ui.screens.schedule.ScheduleScreen
import com.epannxd.animein.ui.screens.search.SearchScreen
import com.epannxd.animein.ui.screens.settings.SettingsScreen
import com.epannxd.animein.ui.screens.splash.SplashScreen
import com.epannxd.animein.ui.screens.watchlist.WatchlistScreen
import com.epannxd.animein.ui.theme.AnimeInTheme
import com.epannxd.animein.ui.theme.ThemedBackdrop
import com.example.BuildConfig
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppRootViewModel @Inject constructor(
    private val repository: AnimeRepository,
    authRepository: AuthRepository,
    private val socialRepository: SocialRepository,
    private val adGuardEngine: AdGuardEngine,
    val playbackManager: PlaybackManager
) : ViewModel() {
    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    @OptIn(ExperimentalCoroutinesApi::class)
    val unreadNotificationCount: StateFlow<Int> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(0)
            else socialRepository.observeNotifications()
                .map { list -> list.count { !it.read } }
                .catch { emit(0) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val changelogs: StateFlow<List<ChangelogEntry>> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(emptyList())
            else socialRepository.observeChangelogs().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun syncAdGuard(enabled: Boolean) {
        adGuardEngine.setEnabled(enabled)
    }

    fun markChangelogSeen() {
        viewModelScope.launch {
            repository.setLastSeenVersionCode(BuildConfig.VERSION_CODE)
        }
    }
}

@Composable
fun AnimeInApp(
    isInPictureInPicture: Boolean = false,
    pendingDeepLink: PendingDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onEnterPipRequested: () -> Unit = {},
    rootViewModel: AppRootViewModel = hiltViewModel()
) {
    val prefs by rootViewModel.preferences.collectAsStateWithLifecycle()
    val unreadCount by rootViewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val changelogs by rootViewModel.changelogs.collectAsStateWithLifecycle()
    val activeTrack by rootViewModel.playbackManager.activeTrack.collectAsStateWithLifecycle()
    val isPlaying by rootViewModel.playbackManager.isPlaying.collectAsStateWithLifecycle()
    val positionMs by rootViewModel.playbackManager.positionMs.collectAsStateWithLifecycle()
    val durationMs by rootViewModel.playbackManager.durationMs.collectAsStateWithLifecycle()
    val isPlayerScreenVisible by rootViewModel.playbackManager.isPlayerScreenVisible.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showChangelogSheet by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )

    LaunchedEffect(prefs.adGuardEnabled) {
        rootViewModel.syncAdGuard(prefs.adGuardEnabled)
    }

    LaunchedEffect(prefs.onboardingCompleted) {
        if (prefs.onboardingCompleted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    AnimeInTheme(themeMode = prefs.themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val destination = backStackEntry?.destination

        // Auto-tampilkan Changelog "What's New" sekali saat update ke versi baru
        LaunchedEffect(prefs.onboardingCompleted, prefs.lastSeenVersionCode, destination) {
            if (prefs.onboardingCompleted &&
                destination?.hasRoute<HomeRoute>() == true &&
                BuildConfig.VERSION_CODE > prefs.lastSeenVersionCode &&
                !isInPictureInPicture
            ) {
                showChangelogSheet = true
                rootViewModel.markChangelogSeen()
            }
        }

        // Tangani deep link masuk (cold start maupun warm intent)
        LaunchedEffect(pendingDeepLink, prefs.isAdultGateActive) {
            val dl = pendingDeepLink ?: return@LaunchedEffect
            when (dl) {
                is PendingDeepLink.Watch -> {
                    val src = AnimeSourceId.fromName(dl.source)
                    if (!src.isAdultOnly || prefs.isAdultGateActive) {
                        navController.navigate(
                            PlayerRoute(
                                slug = dl.slug,
                                episodeId = dl.episodeNumber,
                                episodeNumber = dl.episodeNumber,
                                episodeTitle = "Episode ${dl.episodeNumber}",
                                animeTitle = dl.slug.replace('-', ' '),
                                posterUrl = "",
                                sourceName = src.name,
                                initialPositionMs = 0L
                            )
                        )
                    }
                }
                is PendingDeepLink.Anime -> {
                    val src = AnimeSourceId.fromName(dl.source)
                    if (!src.isAdultOnly || prefs.isAdultGateActive) {
                        navController.navigate(
                            DetailRoute(
                                slug = dl.slug,
                                title = dl.slug.replace('-', ' '),
                                posterUrl = "",
                                sourceName = src.name
                            )
                        )
                    }
                }
                is PendingDeepLink.Dm -> {
                    navController.navigate(DmChatRoute(dl.threadId))
                }
                is PendingDeepLink.Profile -> {
                    navController.navigate(PublicUserProfileRoute(dl.uid))
                }
                is PendingDeepLink.PublicChat -> {
                    navController.navigate(PublicChatRoute)
                }
            }
            onDeepLinkConsumed()
        }

        val bottomItems = listOf(
            BottomNavItem("home", stringResource(R.string.nav_home), Icons.Outlined.Home, Icons.Filled.Home),
            BottomNavItem("search", stringResource(R.string.nav_search), Icons.Outlined.Search, Icons.Filled.Search),
            BottomNavItem("schedule", stringResource(R.string.nav_schedule), Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
            BottomNavItem("watchlist", stringResource(R.string.nav_watchlist), Icons.Outlined.Bookmarks, Icons.Filled.Bookmarks),
            BottomNavItem("profile", stringResource(R.string.nav_profile), Icons.Outlined.Person, Icons.Filled.Person)
        )

        val currentTabKey = when {
            destination?.hasRoute<HomeRoute>() == true -> "home"
            destination?.hasRoute<SearchRoute>() == true -> "search"
            destination?.hasRoute<ScheduleRoute>() == true -> "schedule"
            destination?.hasRoute<WatchlistRoute>() == true -> "watchlist"
            destination?.hasRoute<ProfileRoute>() == true -> "profile"
            else -> null
        }

        val isOnboardingFlow = destination?.hasRoute<SplashRoute>() == true ||
            destination?.hasRoute<OnboardingRoute>() == true ||
            destination?.hasRoute<LoginRoute>() == true

        ThemedBackdrop {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = SplashRoute,
                    enterTransition = { fadeIn() },
                    exitTransition = { fadeOut() }
                ) {
                    composable<SplashRoute> {
                        SplashScreen(
                            onNavigateToOnboarding = {
                                navController.navigate(OnboardingRoute) {
                                    popUpTo(SplashRoute) { inclusive = true }
                                }
                            },
                            onNavigateToLogin = {
                                navController.navigate(LoginRoute) {
                                    popUpTo(SplashRoute) { inclusive = true }
                                }
                            },
                            onNavigateToHome = {
                                navController.navigate(HomeRoute) {
                                    popUpTo(SplashRoute) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<OnboardingRoute> {
                        OnboardingScreen(
                            onFinished = {
                                navController.navigate(LoginRoute) {
                                    popUpTo(OnboardingRoute) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<LoginRoute> {
                        LoginScreen(
                            onAuthenticated = {
                                navController.navigate(HomeRoute) {
                                    popUpTo(LoginRoute) { inclusive = true }
                                }
                            },
                            onContinueGuest = {
                                navController.navigate(HomeRoute) {
                                    popUpTo(LoginRoute) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable<HomeRoute> {
                        HomeScreen(
                            onAnimeClick = { card ->
                                navController.navigate(
                                    DetailRoute(
                                        slug = card.slug,
                                        title = card.title,
                                        posterUrl = card.posterUrl,
                                        sourceName = card.sourceId.name
                                    )
                                )
                            },
                            onContinueClick = { hist ->
                                navController.navigate(
                                    PlayerRoute(
                                        slug = hist.slug,
                                        episodeId = hist.episodeId,
                                        episodeNumber = hist.episodeNumber,
                                        episodeTitle = hist.episodeTitle,
                                        animeTitle = hist.title,
                                        posterUrl = hist.posterUrl,
                                        sourceName = hist.sourceId.name,
                                        initialPositionMs = hist.positionMs
                                    )
                                )
                            },
                            onGenreClick = { genre ->
                                navController.navigate(BrowseRoute(genre.slug, genre.name))
                            },
                            onOpenBrowse = {
                                navController.navigate(BrowseRoute())
                            },
                            onOpenProfile = {
                                navController.navigate(ProfileRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenSettings = {
                                navController.navigate(SettingsRoute)
                            },
                            onOpenPublicChat = {
                                navController.navigate(PublicChatRoute)
                            },
                            onOpenNotifications = {
                                navController.navigate(NotificationsRoute)
                            },
                            unreadNotificationCount = unreadCount
                        )
                    }

                    composable<SearchRoute> {
                        SearchScreen(
                            onAnimeClick = { card ->
                                navController.navigate(
                                    DetailRoute(card.slug, card.title, card.posterUrl, card.sourceId.name)
                                )
                            },
                            onOpenBrowse = {
                                navController.navigate(BrowseRoute())
                            }
                        )
                    }

                    composable<ScheduleRoute> {
                        ScheduleScreen(
                            onAnimeClick = { card ->
                                navController.navigate(
                                    DetailRoute(card.slug, card.title, card.posterUrl, card.sourceId.name)
                                )
                            }
                        )
                    }

                    composable<WatchlistRoute> {
                        WatchlistScreen(
                            onAnimeClick = { card ->
                                navController.navigate(
                                    DetailRoute(card.slug, card.title, card.posterUrl, card.sourceId.name)
                                )
                            },
                            onContinueClick = { hist ->
                                navController.navigate(
                                    PlayerRoute(
                                        slug = hist.slug,
                                        episodeId = hist.episodeId,
                                        episodeNumber = hist.episodeNumber,
                                        episodeTitle = hist.episodeTitle,
                                        animeTitle = hist.title,
                                        posterUrl = hist.posterUrl,
                                        sourceName = hist.sourceId.name,
                                        initialPositionMs = hist.positionMs
                                    )
                                )
                            }
                        )
                    }

                    composable<ProfileRoute> {
                        ProfileScreen(
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenLogin = { navController.navigate(LoginRoute) },
                            onOpenPublicChat = { navController.navigate(PublicChatRoute) },
                            onOpenDmList = { navController.navigate(DmListRoute) },
                            onOpenNotifications = { navController.navigate(NotificationsRoute) },
                            onOpenChangelog = { showChangelogSheet = true },
                            onOpenAdminDashboard = { navController.navigate(AdminRoute) },
                            unreadNotificationCount = unreadCount
                        )
                    }

                    composable<PublicChatRoute> {
                        PublicChatScreen(
                            onBackClick = { navController.popBackStack() },
                            onOpenDmInbox = { navController.navigate(DmListRoute) },
                            onOpenUserProfile = { uid -> navController.navigate(PublicUserProfileRoute(uid)) },
                            onOpenAnimeDetail = { slug, title, poster, source ->
                                navController.navigate(DetailRoute(slug, title, poster, source))
                            }
                        )
                    }

                    composable<DmListRoute> {
                        DmListScreen(
                            onBackClick = { navController.popBackStack() },
                            onOpenThread = { tid -> navController.navigate(DmChatRoute(tid)) }
                        )
                    }

                    composable<DmChatRoute> { entry ->
                        val args = entry.toRoute<DmChatRoute>()
                        DmChatScreen(
                            threadId = args.threadId,
                            onBackClick = { navController.popBackStack() },
                            onOpenPartnerProfile = { uid -> navController.navigate(PublicUserProfileRoute(uid)) }
                        )
                    }

                    composable<PublicUserProfileRoute> { entry ->
                        val args = entry.toRoute<PublicUserProfileRoute>()
                        PublicUserProfileScreen(
                            targetUid = args.uid,
                            onBackClick = { navController.popBackStack() },
                            onOpenDmThread = { tid -> navController.navigate(DmChatRoute(tid)) }
                        )
                    }

                    composable<NotificationsRoute> {
                        NotificationCenterScreen(
                            onBackClick = { navController.popBackStack() },
                            onDeepLink = { rawUrl ->
                                if (rawUrl.startsWith("animein://chat")) {
                                    navController.navigate(PublicChatRoute)
                                } else if (rawUrl.startsWith("animein://dm/")) {
                                    val tid = rawUrl.removePrefix("animein://dm/").trim('/')
                                    if (tid.isNotBlank()) navController.navigate(DmChatRoute(tid))
                                } else if (rawUrl.startsWith("animein://anime/")) {
                                    val parts = rawUrl.removePrefix("animein://anime/").trim('/').split('/')
                                    if (parts.size >= 2) {
                                        navController.navigate(DetailRoute(parts[1], parts[1], "", parts[0]))
                                    }
                                }
                            }
                        )
                    }

                    composable<AdminRoute> {
                        AdminDashboardScreen(
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable<BrowseRoute> { entry ->
                        val args = entry.toRoute<BrowseRoute>()
                        BrowseScreen(
                            initialGenreSlug = args.genreSlug,
                            initialGenreName = args.genreName,
                            onBackClick = { navController.popBackStack() },
                            onAnimeClick = { card ->
                                navController.navigate(
                                    DetailRoute(card.slug, card.title, card.posterUrl, card.sourceId.name)
                                )
                            }
                        )
                    }

                    composable<DetailRoute> { entry ->
                        val args = entry.toRoute<DetailRoute>()
                        DetailScreen(
                            slug = args.slug,
                            fallbackTitle = args.title,
                            fallbackPoster = args.posterUrl,
                            sourceName = args.sourceName,
                            onBackClick = { navController.popBackStack() },
                            onPlayEpisode = { detail, ep, startPos ->
                                navController.navigate(
                                    PlayerRoute(
                                        slug = detail.slug,
                                        episodeId = ep.id,
                                        episodeNumber = ep.number,
                                        episodeTitle = ep.title,
                                        animeTitle = detail.title,
                                        posterUrl = detail.posterUrl,
                                        sourceName = detail.sourceId.name,
                                        initialPositionMs = startPos
                                    )
                                )
                            },
                            onGenreClick = { genre ->
                                navController.navigate(BrowseRoute(genre.slug, genre.name))
                            }
                        )
                    }

                    composable<PlayerRoute> { entry ->
                        val args = entry.toRoute<PlayerRoute>()
                        PlayerScreen(
                            slug = args.slug,
                            episodeId = args.episodeId,
                            episodeNumber = args.episodeNumber,
                            episodeTitle = args.episodeTitle,
                            animeTitle = args.animeTitle,
                            posterUrl = args.posterUrl,
                            sourceName = args.sourceName,
                            initialPositionMs = args.initialPositionMs,
                            isInPictureInPicture = isInPictureInPicture,
                            onEnterPipClick = onEnterPipRequested,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            onBackClick = { navController.popBackStack() },
                            onAboutClick = { navController.navigate(AboutRoute) },
                            onOpenLogin = { navController.navigate(LoginRoute) },
                            onOpenChangelog = { showChangelogSheet = true }
                        )
                    }

                    composable<AboutRoute> {
                        AboutScreen(
                            onBackClick = { navController.popBackStack() }
                        )
                    }
                }

                // Miniplayer + Bottom Bar kaca mengambang
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val track = activeTrack
                    AnimatedVisibility(
                        visible = track != null && !isPlayerScreenVisible && !isInPictureInPicture && !isOnboardingFlow,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        if (track != null) {
                            GlassMiniplayer(
                                track = track,
                                isPlaying = isPlaying,
                                positionMs = positionMs,
                                durationMs = durationMs,
                                onExpandClick = {
                                    navController.navigate(
                                        PlayerRoute(
                                            slug = track.slug,
                                            episodeId = track.episode.id,
                                            episodeNumber = track.episode.number,
                                            episodeTitle = track.episode.title,
                                            animeTitle = track.animeTitle,
                                            posterUrl = track.posterUrl,
                                            sourceName = track.sourceId.name,
                                            initialPositionMs = positionMs
                                        )
                                    )
                                },
                                onTogglePlayPause = { rootViewModel.playbackManager.togglePlayPause() },
                                onCloseClick = { rootViewModel.playbackManager.stopAndDismiss() },
                                modifier = Modifier.padding(bottom = if (currentTabKey == null) 14.dp else 0.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = currentTabKey != null && !isInPictureInPicture,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        GlassBottomBar(
                            items = bottomItems,
                            selectedRouteKey = currentTabKey ?: "home",
                            onItemSelected = { item ->
                                val target: Any = when (item.routeKey) {
                                    "home" -> HomeRoute
                                    "search" -> SearchRoute
                                    "schedule" -> ScheduleRoute
                                    "watchlist" -> WatchlistRoute
                                    "profile" -> ProfileRoute
                                    else -> HomeRoute
                                }
                                navController.navigate(target) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }

        if (showChangelogSheet) {
            ChangelogSheet(
                remoteEntries = changelogs,
                onDismiss = { showChangelogSheet = false }
            )
        }
    }
}
