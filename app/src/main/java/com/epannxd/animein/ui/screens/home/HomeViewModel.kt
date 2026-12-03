package com.epannxd.animein.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.HomeFeed
import com.epannxd.animein.domain.model.RankTier
import com.epannxd.animein.domain.model.StreakStatus
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.domain.model.UserPreferences
import com.epannxd.animein.domain.model.UserRankProgress
import com.epannxd.animein.domain.model.WatchHistoryItem
import com.epannxd.animein.domain.repository.AnimeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: AnimeRepository
) : ViewModel() {

    private val _feedState = MutableStateFlow<UiState<HomeFeed>>(UiState.Loading)
    val feedState: StateFlow<UiState<HomeFeed>> = _feedState.asStateFlow()

    val latestContinueItem: StateFlow<WatchHistoryItem?> = repository.watchHistory
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val streakStatus: StateFlow<StreakStatus> = repository.streakStatus
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StreakStatus())

    val rankProgress: StateFlow<UserRankProgress> = repository.rankProgress
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            UserRankProgress(RankTier.MURID, RankTier.PEMBACA, 0, 0, 0.05f, listOf(RankTier.MURID))
        )

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    init {
        viewModelScope.launch {
            repository.preferences
                .map { it.activeSource }
                .distinctUntilChanged()
                .collect {
                    loadHome(forceRefresh = false)
                }
        }
    }

    fun loadHome(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _feedState.value = UiState.Loading
            val res = repository.getHome(forceRefresh)
            _feedState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.message ?: "Server lagi ngambek, coba lagi bentar ya.", it) }
            )
        }
    }

    fun switchSourceQuick(sourceId: AnimeSourceId) {
        viewModelScope.launch {
            repository.setActiveSource(sourceId)
        }
    }
}
