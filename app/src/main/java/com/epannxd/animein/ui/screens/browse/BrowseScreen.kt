package com.epannxd.animein.ui.screens.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.AnimePosterCard
import com.epannxd.animein.ui.components.ChipGenre
import com.epannxd.animein.ui.components.EmptyArchiveState
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.GlassTopBar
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
class BrowseViewModel @Inject constructor(
    private val repository: AnimeRepository
) : ViewModel() {

    private val _genres = MutableStateFlow<List<Genre>>(emptyList())
    val genres: StateFlow<List<Genre>> = _genres.asStateFlow()

    private val _selectedGenre = MutableStateFlow<String?>(null)
    val selectedGenre: StateFlow<String?> = _selectedGenre.asStateFlow()

    private val _selectedOrder = MutableStateFlow("popular")
    val selectedOrder: StateFlow<String> = _selectedOrder.asStateFlow()

    private val _selectedType = MutableStateFlow<String?>(null)
    val selectedType: StateFlow<String?> = _selectedType.asStateFlow()

    private val _selectedStatus = MutableStateFlow<String?>(null)
    val selectedStatus: StateFlow<String?> = _selectedStatus.asStateFlow()

    private val _itemsState = MutableStateFlow<UiState<List<AnimeCard>>>(UiState.Loading)
    val itemsState: StateFlow<UiState<List<AnimeCard>>> = _itemsState.asStateFlow()

    private var initializedGenre = false

    init {
        viewModelScope.launch {
            _genres.value = repository.getGenres().getOrDefault(emptyList())
        }
    }

    fun initWithGenre(genreSlug: String?) {
        if (!initializedGenre) {
            initializedGenre = true
            _selectedGenre.value = genreSlug
            loadCatalog()
        }
    }

    fun selectGenre(slug: String?) {
        _selectedGenre.value = if (_selectedGenre.value == slug) null else slug
        loadCatalog()
    }

    fun selectOrder(order: String) {
        _selectedOrder.value = order
        loadCatalog()
    }

    fun selectType(type: String?) {
        _selectedType.value = if (_selectedType.value == type) null else type
        loadCatalog()
    }

    fun selectStatus(status: String?) {
        _selectedStatus.value = if (_selectedStatus.value == status) null else status
        loadCatalog()
    }

    fun loadCatalog() {
        viewModelScope.launch {
            _itemsState.value = UiState.Loading
            val res = repository.browseCatalog(
                order = _selectedOrder.value,
                genre = _selectedGenre.value,
                type = _selectedType.value,
                status = _selectedStatus.value,
                page = 1
            )
            _itemsState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.message ?: "Server lagi ngambek, coba lagi bentar ya.") }
            )
        }
    }
}

@Composable
fun BrowseScreen(
    initialGenreSlug: String?,
    initialGenreName: String?,
    onBackClick: () -> Unit,
    onAnimeClick: (AnimeCard) -> Unit,
    viewModel: BrowseViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val selectedGenre by viewModel.selectedGenre.collectAsStateWithLifecycle()
    val selectedOrder by viewModel.selectedOrder.collectAsStateWithLifecycle()
    val selectedType by viewModel.selectedType.collectAsStateWithLifecycle()
    val selectedStatus by viewModel.selectedStatus.collectAsStateWithLifecycle()
    val itemsState by viewModel.itemsState.collectAsStateWithLifecycle()

    LaunchedEffect(initialGenreSlug) {
        viewModel.initWithGenre(initialGenreSlug)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopBar(
            title = initialGenreName ?: stringResource(R.string.browse_title),
            onBackClick = onBackClick
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (genres.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(genres) { genre ->
                            ChipGenre(
                                label = genre.name,
                                selected = selectedGenre == genre.slug,
                                onClick = { viewModel.selectGenre(genre.slug) }
                            )
                        }
                    }
                }
            }

            // Filter Order / Type / Status
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("popular" to "Populer", "latest" to "Terbaru", "title" to "A–Z")) { (key, label) ->
                            ChipGenre(
                                label = label,
                                selected = selectedOrder == key,
                                onClick = { viewModel.selectOrder(key) }
                            )
                        }
                        items(listOf("TV", "Movie", "OVA")) { type ->
                            ChipGenre(
                                label = type,
                                selected = selectedType == type,
                                onClick = { viewModel.selectType(type) }
                            )
                        }
                        items(listOf("ongoing" to "Ongoing", "completed" to "Tamat")) { (key, label) ->
                            ChipGenre(
                                label = label,
                                selected = selectedStatus == key,
                                onClick = { viewModel.selectStatus(key) }
                            )
                        }
                    }
                }
            }

            when (val state = itemsState) {
                is UiState.Loading -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            repeat(2) {
                                VintageShimmerBox(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(220.dp)
                                )
                            }
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = stringResource(R.string.error_server_ngambek),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.inkPrimary
                                )
                                VintageButton(
                                    text = stringResource(R.string.error_retry),
                                    onClick = { viewModel.loadCatalog() }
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
                        items(pairs) { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                rowItems.forEach { card ->
                                    AnimePosterCard(
                                        anime = card,
                                        onClick = { onAnimeClick(card) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}
