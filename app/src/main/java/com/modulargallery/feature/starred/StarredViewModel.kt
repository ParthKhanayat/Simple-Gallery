package com.modulargallery.feature.starred

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.modulargallery.core.data.MediaRepository
import com.modulargallery.core.model.MediaItem
import com.modulargallery.core.ui.MediaDateSection
import com.modulargallery.core.ui.MediaSortOrder
import com.modulargallery.core.ui.groupMediaByDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StarredUiState(
    val isLoading: Boolean = true,
    val sections: List<MediaDateSection> = emptyList()
)

class StarredViewModel(
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val hasLoadedMedia = MutableStateFlow(false)

    val uiState: StateFlow<StarredUiState> = combine(
        mediaRepository.observeStarredMedia(),
        hasLoadedMedia
    ) { items, loaded ->
        StarredUiState(
            isLoading = !loaded && items.isEmpty(),
            sections = groupMediaByDay(items, MediaSortOrder.NEWEST_FIRST)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StarredUiState()
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            try {
                mediaRepository.refreshMedia()
            } finally {
                hasLoadedMedia.value = true
            }
        }
    }

    suspend fun exportStarredKeysJson(): String {
        return mediaRepository.exportStarredKeysJson()
    }

    suspend fun importStarredKeysJson(json: String) {
        mediaRepository.importStarredKeysJson(json)
    }

    fun setStarredBatch(stableKeys: Collection<String>, starred: Boolean) {
        viewModelScope.launch {
            mediaRepository.setStarredBatch(stableKeys, starred)
        }
    }

    fun moveToBinBatch(items: Collection<MediaItem>) {
        viewModelScope.launch {
            mediaRepository.moveToBinBatch(items)
        }
    }

    fun restoreFromBinBatch(stableKeys: Collection<String>) {
        viewModelScope.launch {
            mediaRepository.restoreFromBinBatch(stableKeys)
        }
    }

    companion object {
        fun factory(mediaRepository: MediaRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(StarredViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return StarredViewModel(mediaRepository) as T
                }
            }
        }
    }
}
