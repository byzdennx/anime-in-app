package com.epannxd.animein.ui.screens.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.StreamResult
import com.epannxd.animein.domain.model.StreamSource
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.player.PlaybackManager
import com.google.firebase.auth.FirebaseUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val repository: AnimeRepository,
    val playbackManager: PlaybackManager,
    private val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    private val _streamState = MutableStateFlow<UiState<StreamResult>>(UiState.Loading)
    val streamState: StateFlow<UiState<StreamResult>> = _streamState.asStateFlow()

    private val _episodes = MutableStateFlow<List<Episode>>(emptyList())
    val episodes: StateFlow<List<Episode>> = _episodes.asStateFlow()

    private val _currentEpisode = MutableStateFlow<Episode?>(null)
    val currentEpisode: StateFlow<Episode?> = _currentEpisode.asStateFlow()

    val currentUser: StateFlow<FirebaseUser?> = authRepository.currentUser

    fun loadEpisode(
        slug: String,
        episodeId: String,
        episodeNumber: String,
        episodeTitle: String,
        animeTitle: String,
        posterUrl: String,
        sourceId: AnimeSourceId,
        initialPositionMs: Long = 0L,
        forceReload: Boolean = false
    ) {
        val active = playbackManager.activeTrack.value
        val alreadyLoadedSame = !forceReload &&
            active != null &&
            active.slug == slug &&
            (active.episode.id == episodeId || active.episode.number == episodeNumber)

        val fallbackEp = Episode(
            id = episodeId,
            number = episodeNumber,
            title = episodeTitle,
            slug = episodeId
        )
        _currentEpisode.value = if (alreadyLoadedSame) active!!.episode else fallbackEp

        viewModelScope.launch {
            if (_episodes.value.isEmpty()) {
                val eps = repository.getEpisodes(slug, sourceId).getOrDefault(emptyList())
                _episodes.value = eps
                eps.firstOrNull { it.id == episodeId || it.number == episodeNumber }?.let {
                    _currentEpisode.value = it
                }
            }

            if (alreadyLoadedSame && active != null) {
                _streamState.value = UiState.Success(
                    StreamResult(
                        animeTitle = active.animeTitle,
                        episodeTitle = active.episode.title,
                        bestUrl = active.selectedSource.url,
                        sources = active.availableSources,
                        usedSource = active.sourceId
                    )
                )
                return@launch
            }

            _streamState.value = UiState.Loading
            val res = repository.getStreamWithFallback(
                slug = slug,
                episodeId = episodeId,
                animeTitle = animeTitle,
                sourceOverride = sourceId
            )

            _streamState.value = res.fold(
                onSuccess = { result ->
                    val defaultSource = result.sources.firstOrNull { it.url == result.bestUrl }
                        ?: result.sources.firstOrNull()
                        ?: result.bestUrl?.let { url ->
                            StreamSource(
                                label = "Utama",
                                quality = if (url.contains(".m3u8")) "Auto HLS" else "HD",
                                url = url,
                                isHls = url.contains(".m3u8", ignoreCase = true),
                                serverName = result.usedSource.displayName
                            )
                        }

                    if (defaultSource != null) {
                        playbackManager.loadAndPlay(
                            slug = slug,
                            animeTitle = animeTitle,
                            posterUrl = posterUrl,
                            sourceId = sourceId,
                            episode = _currentEpisode.value ?: fallbackEp,
                            selectedSource = defaultSource,
                            availableSources = result.sources.ifEmpty { listOf(defaultSource) },
                            initialPositionMs = initialPositionMs
                        )
                    }
                    UiState.Success(result)
                },
                onFailure = {
                    UiState.Error(it.message ?: "Proyektor macet, server belum merespon.")
                }
            )
        }
    }

    fun selectStreamSource(source: StreamSource) {
        playbackManager.switchStreamSourcePreservingPosition(source)
    }

    fun hasPreviousEpisode(): Boolean {
        val list = _episodes.value
        val cur = _currentEpisode.value ?: return false
        val idx = list.indexOfFirst { it.id == cur.id || it.number == cur.number }
        return idx > 0
    }

    fun hasNextEpisode(): Boolean {
        val list = _episodes.value
        val cur = _currentEpisode.value ?: return false
        val idx = list.indexOfFirst { it.id == cur.id || it.number == cur.number }
        return idx in 0 until (list.size - 1)
    }

    fun getAdjacentEpisode(delta: Int): Episode? {
        val list = _episodes.value
        val cur = _currentEpisode.value ?: return null
        val idx = list.indexOfFirst { it.id == cur.id || it.number == cur.number }
        return list.getOrNull(idx + delta)
    }

    fun shareToPublicChat(
        slug: String,
        animeTitle: String,
        posterUrl: String,
        sourceId: AnimeSourceId,
        episodeNumber: String,
        note: String,
        onDone: (String) -> Unit
    ) {
        val user = authRepository.currentUser.value ?: run {
            onDone("Masuk pakai Google dulu untuk berbagi ke Ruang Publik.")
            return
        }
        viewModelScope.launch {
            val profile = authRepository.observeCurrentUserProfile(user.uid)
                .catch { emit(null) }
                .firstOrNull()
            val detail = AnimeDetail(
                slug = slug,
                title = animeTitle,
                posterUrl = posterUrl,
                synopsis = "",
                sourceId = sourceId
            )
            socialRepository.sendPublicChatMessage(
                rawText = note,
                senderProfile = profile,
                sharedAnime = detail,
                sharedEpisode = episodeNumber
            ).onSuccess {
                onDone("Berhasil dibagikan ke Ruang Publik!")
            }.onFailure {
                onDone(it.message ?: "Gagal membagikan anime.")
            }
        }
    }
}
