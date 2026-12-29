package com.modulargallery.feature.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.modulargallery.core.data.MediaRepository
import com.modulargallery.core.model.Album
import com.modulargallery.core.model.MediaItem
import com.modulargallery.core.ui.MediaDateSection
import com.modulargallery.core.ui.MediaSortOrder
import com.modulargallery.core.ui.groupMediaByDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlbumsUiState(
    val isLoading: Boolean = true,
    val albums: List<Album> = emptyList()
)

class AlbumsViewModel(
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val hasLoadedMedia = MutableStateFlow(false)

    val uiState: StateFlow<AlbumsUiState> = combine(
        mediaRepository.observeAlbums(),
        hasLoadedMedia
    ) { albums, loaded ->
        AlbumsUiState(
            isLoading = !loaded && albums.isEmpty(),
            albums = albums
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AlbumsUiState()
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

    companion object {
        fun factory(mediaRepository: MediaRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(AlbumsViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return AlbumsViewModel(mediaRepository) as T
                }
            }
        }
    }
}

data class AlbumDetailUiState(
    val isLoading: Boolean = true,
    val sections: List<MediaDateSection> = emptyList()
)

class AlbumDetailViewModel(
    private val mediaRepository: MediaRepository,
    bucketId: String
) : ViewModel() {

    val uiState: StateFlow<AlbumDetailUiState> = mediaRepository.observeGalleryMedia()
        .map { items ->
            val albumItems = items.filter { it.bucketId == bucketId }
            AlbumDetailUiState(
                isLoading = false,
                sections = groupMediaByDay(albumItems, MediaSortOrder.NEWEST_FIRST)
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AlbumDetailUiState()
        )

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
        fun factory(
            mediaRepository: MediaRepository,
            bucketId: String
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(AlbumDetailViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return AlbumDetailViewModel(
                        mediaRepository = mediaRepository,
                        bucketId = bucketId
                    ) as T
                }
            }
        }
    }
}
