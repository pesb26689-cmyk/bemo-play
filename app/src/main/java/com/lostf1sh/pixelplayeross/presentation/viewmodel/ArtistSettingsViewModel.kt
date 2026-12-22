package com.lostf1sh.pixelplayeross.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lostf1sh.pixelplayeross.data.model.Artist
import com.lostf1sh.pixelplayeross.data.model.StorageFilter
import com.lostf1sh.pixelplayeross.data.preferences.UserPreferencesRepository
import com.lostf1sh.pixelplayeross.data.repository.MusicRepository
import com.lostf1sh.pixelplayeross.data.worker.SyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ArtistSettingsUiState(
    val artistDelimiters: List<String> = UserPreferencesRepository.DEFAULT_ARTIST_DELIMITERS,
    val wordDelimiters: List<String> = UserPreferencesRepository.DEFAULT_ARTIST_WORD_DELIMITERS,
    val extractArtistsFromTitle: Boolean = true,
    val groupByAlbumArtist: Boolean = false,
    val albumsCollapsedByDefault: Boolean = false,
    val rescanRequired: Boolean = false,
    val isResyncing: Boolean = false,
    /** Every artist in the library, in the order the user arranged them. */
    val artists: List<Artist> = emptyList(),
    val hiddenArtistIds: Set<Long> = emptySet()
)

@HiltViewModel
class ArtistSettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val musicRepository: MusicRepository,
    private val syncManager: SyncManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArtistSettingsUiState())
    val uiState: StateFlow<ArtistSettingsUiState> = _uiState.asStateFlow()

    val isSyncing: StateFlow<Boolean> = syncManager.isSyncing
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    init {
        viewModelScope.launch {
            userPreferencesRepository.artistDelimitersFlow.collect { delimiters ->
                _uiState.update { it.copy(artistDelimiters = delimiters) }
            }
        }

        viewModelScope.launch {
            userPreferencesRepository.artistWordDelimitersFlow.collect { delimiters ->
                _uiState.update { it.copy(wordDelimiters = delimiters) }
            }
        }

        viewModelScope.launch {
            userPreferencesRepository.extractArtistsFromTitleFlow.collect { enabled ->
                _uiState.update { it.copy(extractArtistsFromTitle = enabled) }
            }
        }

        viewModelScope.launch {
            userPreferencesRepository.groupByAlbumArtistFlow.collect { enabled ->
                _uiState.update { it.copy(groupByAlbumArtist = enabled) }
            }
        }

        viewModelScope.launch {
            userPreferencesRepository.artistAlbumsCollapsedByDefaultFlow.collect { collapsed ->
                _uiState.update { it.copy(albumsCollapsedByDefault = collapsed) }
            }
        }

        viewModelScope.launch {
            userPreferencesRepository.artistSettingsRescanRequiredFlow.collect { required ->
                _uiState.update { it.copy(rescanRequired = required) }
            }
        }

        viewModelScope.launch {
            syncManager.isSyncing.collect { syncing ->
                _uiState.update { it.copy(isResyncing = syncing) }
            }
        }

        viewModelScope.launch {
            userPreferencesRepository.hiddenArtistIdsFlow.collect { hidden ->
                _uiState.update { it.copy(hiddenArtistIds = hidden) }
            }
        }

        viewModelScope.launch {
            combine(
                musicRepository.getArtists(StorageFilter.ALL),
                userPreferencesRepository.artistCustomOrderFlow
            ) { artists, order -> arrangeArtists(artists, order) }
                .collect { arranged ->
                    _uiState.update { it.copy(artists = arranged) }
                }
        }
    }

    /** The user's own order first, then everything else by name. */
    private fun arrangeArtists(artists: List<Artist>, order: List<Long>): List<Artist> {
        if (order.isEmpty()) return artists.sortedBy { it.name.lowercase() }
        val byId = artists.associateBy { it.id }
        val placed = order.mapNotNull { byId[it] }
        val placedIds = placed.mapTo(mutableSetOf()) { it.id }
        val rest = artists.filter { it.id !in placedIds }.sortedBy { it.name.lowercase() }
        return placed + rest
    }

    fun moveArtist(artistId: Long, moveUp: Boolean) {
        val current = _uiState.value.artists
        val index = current.indexOfFirst { it.id == artistId }
        if (index < 0) return
        val target = if (moveUp) index - 1 else index + 1
        if (target !in current.indices) return
        val reordered = current.toMutableList().apply {
            add(target, removeAt(index))
        }
        viewModelScope.launch {
            userPreferencesRepository.setArtistCustomOrder(reordered.map { it.id })
        }
    }

    fun setArtistHidden(artistId: Long, hidden: Boolean) {
        val current = _uiState.value.hiddenArtistIds
        val updated = if (hidden) current + artistId else current - artistId
        viewModelScope.launch {
            userPreferencesRepository.setHiddenArtistIds(updated)
        }
    }

    fun resetArtistOrder() {
        viewModelScope.launch {
            userPreferencesRepository.setArtistCustomOrder(emptyList())
        }
    }

    fun setGroupByAlbumArtist(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setGroupByAlbumArtist(enabled)
        }
    }

    fun setAlbumsCollapsedByDefault(collapsed: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setArtistAlbumsCollapsedByDefault(collapsed)
        }
    }

    fun setArtistDelimiters(delimiters: List<String>) {
        viewModelScope.launch {
            userPreferencesRepository.setArtistDelimiters(delimiters)
        }
    }

    fun addDelimiter(delimiter: String): Boolean {
        val trimmed = delimiter.trim()
        if (trimmed.isEmpty()) return false
        
        val current = _uiState.value.artistDelimiters
        if (current.contains(trimmed)) return false
        
        viewModelScope.launch {
            userPreferencesRepository.setArtistDelimiters(current + trimmed)
        }
        return true
    }

    fun removeDelimiter(delimiter: String) {
        val current = _uiState.value.artistDelimiters
        if (current.size <= 1) return
        
        viewModelScope.launch {
            userPreferencesRepository.setArtistDelimiters(current - delimiter)
        }
    }

    fun resetDelimitersToDefault() {
        viewModelScope.launch {
            userPreferencesRepository.resetArtistDelimitersToDefault()
        }
    }

    fun addWordDelimiter(delimiter: String): Boolean {
        val trimmed = delimiter.trim()
        if (trimmed.isEmpty()) return false

        val current = _uiState.value.wordDelimiters
        if (current.any { it.equals(trimmed, ignoreCase = true) }) return false

        viewModelScope.launch {
            userPreferencesRepository.setArtistWordDelimiters(current + trimmed)
        }
        return true
    }

    fun removeWordDelimiter(delimiter: String) {
        val current = _uiState.value.wordDelimiters
        viewModelScope.launch {
            userPreferencesRepository.setArtistWordDelimiters(current - delimiter)
        }
    }

    fun resetWordDelimitersToDefault() {
        viewModelScope.launch {
            userPreferencesRepository.resetArtistWordDelimitersToDefault()
        }
    }

    fun setExtractArtistsFromTitle(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setExtractArtistsFromTitle(enabled)
        }
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            syncManager.fullSync(deepScan = false)
        }
    }
}
