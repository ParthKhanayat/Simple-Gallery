package com.modulargallery.feature.gallery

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

data class GalleryUiState(
    val isLoading: Boolean = true,
    val sortOrder: MediaSortOrder = MediaSortOrder.NEWEST_FIRST,
    val sections: List<MediaDateSection> = emptyList()
)

class GalleryViewModel(
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val sortOrder = MutableStateFlow(MediaSortOrder.NEWEST_FIRST)
    private val hasLoadedMedia = MutableStateFlow(false)

    val uiState: StateFlow<GalleryUiState> = combine(
        mediaRepository.observeGalleryMedia(),
        sortOrder,
        hasLoadedMedia
    ) { items, currentSortOrder, loaded ->
        GalleryUiState(
            isLoading = !loaded && items.isEmpty(),
            sortOrder = currentSortOrder,
            sections = groupMediaByDay(items, currentSortOrder)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GalleryUiState()
    )

    init {
        refresh()
    }

    fun toggleSortOrder() {
        sortOrder.value = when (sortOrder.value) {
            MediaSortOrder.NEWEST_FIRST -> MediaSortOrder.OLDEST_FIRST
            MediaSortOrder.OLDEST_FIRST -> MediaSortOrder.NEWEST_FIRST
        }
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
                    require(modelClass.isAssignableFrom(GalleryViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return GalleryViewModel(mediaRepository) as T
                }
            }
        }
    }
}
