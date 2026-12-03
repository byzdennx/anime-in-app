package com.epannxd.animein.ui.screens.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.Schedule
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.AnimePosterCard
import com.epannxd.animein.ui.components.ChipGenre
import com.epannxd.animein.ui.components.EmptyArchiveState
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageShimmerBox
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val repository: AnimeRepository
) : ViewModel() {

    private val _scheduleState = MutableStateFlow<UiState<Schedule>>(UiState.Loading)
    val scheduleState: StateFlow<UiState<Schedule>> = _scheduleState.asStateFlow()

    init {
        loadSchedule()
    }

    fun loadSchedule() {
        viewModelScope.launch {
            _scheduleState.value = UiState.Loading
            val res = repository.getSchedule()
            _scheduleState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.message ?: "Jadwal lagi nggak bisa dimuat nih.") }
            )
        }
    }
}

@Composable
fun ScheduleScreen(
    onAnimeClick: (AnimeCard) -> Unit,
    viewModel: ScheduleViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val state by viewModel.scheduleState.collectAsStateWithLifecycle()
    var selectedDayIndex by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.schedule_title),
            style = MaterialTheme.typography.displayMedium,
            color = tokens.inkPrimary,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))

        when (val s = state) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    VintageShimmerBox(modifier = Modifier.fillMaxWidth().height(42.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        repeat(2) {
                            VintageShimmerBox(modifier = Modifier.weight(1f).height(210.dp))
                        }
                    }
                }
            }

            is UiState.Error -> {
                GlassCard(modifier = Modifier.padding(18.dp).fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.error_server_ngambek), style = MaterialTheme.typography.titleLarge)
                        VintageButton(text = stringResource(R.string.error_retry), onClick = { viewModel.loadSchedule() })
                    }
                }
            }

            is UiState.Success -> {
                val days = s.data.days
                if (days.isEmpty()) {
                    EmptyArchiveState(
                        title = stringResource(R.string.schedule_empty),
                        description = stringResource(R.string.error_server_ngambek),
                        actionLabel = stringResource(R.string.error_retry),
                        onActionClick = { viewModel.loadSchedule() }
                    )
                } else {
                    val safeIdx = selectedDayIndex.coerceIn(0, days.lastIndex)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(days) { idx, day ->
                            ChipGenre(
                                label = day.dayName,
                                selected = idx == safeIdx,
                                onClick = { selectedDayIndex = idx }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    val activeItems = days[safeIdx].items
                    if (activeItems.isEmpty()) {
                        EmptyArchiveState(
                            title = stringResource(R.string.schedule_empty),
                            description = "Silakan cek tab hari lain ya."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 112.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(activeItems.chunked(2)) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    pair.forEach { card ->
                                        AnimePosterCard(
                                            anime = card,
                                            onClick = { onAnimeClick(card) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
