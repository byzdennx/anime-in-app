package com.epannxd.animein.ui.screens.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.domain.model.AnimeCard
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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: AnimeRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _resultsState = MutableStateFlow<UiState<List<AnimeCard>>?>(null)
    val resultsState: StateFlow<UiState<List<AnimeCard>>?> = _resultsState.asStateFlow()

    val searchHistory: StateFlow<List<String>> = repository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            _query
                .debounce(450)
                .distinctUntilChanged()
                .collect { q ->
                    if (q.trim().length >= 2) {
                        executeSearch(q.trim(), saveHistory = false)
                    } else if (q.isBlank()) {
                        _resultsState.value = null
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun submitSearch(customQuery: String? = null) {
        val q = (customQuery ?: _query.value).trim()
        if (q.isEmpty()) return
        _query.value = q
        viewModelScope.launch {
            executeSearch(q, saveHistory = true)
        }
    }

    private suspend fun executeSearch(q: String, saveHistory: Boolean) {
        _resultsState.value = UiState.Loading
        if (saveHistory) repository.saveSearchQuery(q)
        val res = repository.search(q, 1)
        _resultsState.value = res.fold(
            onSuccess = { UiState.Success(it) },
            onFailure = { UiState.Error(it.message ?: "Server lagi ngambek, coba lagi bentar ya.") }
        )
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onAnimeClick: (AnimeCard) -> Unit,
    onOpenBrowse: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val query by viewModel.query.collectAsStateWithLifecycle()
    val resultsState by viewModel.resultsState.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.nav_search),
                    style = MaterialTheme.typography.displayMedium,
                    color = tokens.inkPrimary
                )
                Surface(
                    onClick = onOpenBrowse,
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.glassSurface,
                    border = BorderStroke(tokens.borderWidth, tokens.glassBorder),
                    modifier = Modifier.testTag("search_open_browse_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = stringResource(R.string.browse_title),
                            tint = tokens.accentPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.browse_title),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Glass Search Bar
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.inkSecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = tokens.accentPrimary
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.search_clear_history),
                                    tint = tokens.inkSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        focusedTextColor = tokens.inkPrimary,
                        unfocusedTextColor = tokens.inkPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input_field")
                )
            }
        }

        // Riwayat pencarian
        if (history.isNotEmpty() && resultsState == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.search_recent),
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.inkPrimary
                        )
                        Text(
                            text = stringResource(R.string.search_clear_history),
                            style = MaterialTheme.typography.labelLarge,
                            color = tokens.accentPrimary,
                            modifier = Modifier
                                .clickable { viewModel.clearHistory() }
                                .padding(6.dp)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        history.forEach { term ->
                            ChipGenre(
                                label = term,
                                onClick = { viewModel.submitSearch(term) }
                            )
                        }
                    }
                }
            }
        }

        when (val state = resultsState) {
            null -> {
                item {
                    EmptyArchiveState(
                        title = stringResource(R.string.search_empty_title),
                        description = stringResource(R.string.search_empty_desc)
                    )
                }
            }

            is UiState.Loading -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        repeat(2) {
                            VintageShimmerBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(230.dp)
                            )
                        }
                    }
                }
            }

            is UiState.Error -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.error_server_ngambek),
                                style = MaterialTheme.typography.titleLarge
                            )
                            VintageButton(
                                text = stringResource(R.string.error_retry),
                                onClick = { viewModel.submitSearch() }
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        EmptyArchiveState(
                            title = stringResource(R.string.search_no_result_title),
                            description = stringResource(R.string.search_no_result_desc)
                        )
                    }
                } else {
                    val pairs = state.data.chunked(2)
                    items(pairs) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            pair.forEach { anime ->
                                AnimePosterCard(
                                    anime = anime,
                                    onClick = { onAnimeClick(anime) },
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
