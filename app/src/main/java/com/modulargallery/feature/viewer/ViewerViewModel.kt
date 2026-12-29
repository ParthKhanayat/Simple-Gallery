package com.modulargallery.feature.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.modulargallery.core.data.MediaRepository
import com.modulargallery.core.model.MediaItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ViewerUiState(
    val isLoading: Boolean = true,
    val items: List<MediaItem> = emptyList(),
    val initialIndex: Int = 0
)

class ViewerViewModel(
    private val mediaRepository: MediaRepository,
    private val source: String,
    private val initialMediaId: Long
) : ViewModel() {

    private var hasResolvedInitialIndex = false
    private var resolvedInitialIndex = 0

    val uiState: StateFlow<ViewerUiState> = mediaFlowForSource(source)
        .map { items ->
            if (!hasResolvedInitialIndex && items.isNotEmpty()) {
                resolvedInitialIndex = items
                    .indexOfFirst { it.id == initialMediaId }
                    .takeIf { it >= 0 } ?: 0
                hasResolvedInitialIndex = true
            }

            ViewerUiState(
                isLoading = false,
                items = items,
                initialIndex = resolvedInitialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ViewerUiState()
        )

    fun toggleStar(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.toggleStar(item.stableKey)
        }
    }

    fun moveToBin(item: MediaItem) {
        viewModelScope.launch {
            mediaRepository.moveToBin(item)
        }
    }

    fun restoreFromBin(stableKey: String) {
        viewModelScope.launch {
            mediaRepository.restoreFromBin(stableKey)
        }
    }

    private fun mediaFlowForSource(source: String): Flow<List<MediaItem>> {
        return when {
            source == SOURCE_GALLERY -> mediaRepository.observeGalleryMedia()
            source == SOURCE_STARRED -> mediaRepository.observeStarredMedia()
            source.startsWith(SOURCE_ALBUM_PREFIX) -> {
                val bucketId = source.removePrefix(SOURCE_ALBUM_PREFIX)
                mediaRepository.observeGalleryMedia().map { items ->
                    items.filter { it.bucketId == bucketId }
                }
            }
            else -> mediaRepository.observeGalleryMedia()
        }
    }

    companion object {
        const val SOURCE_GALLERY = "gallery"
        const val SOURCE_STARRED = "starred"
        const val SOURCE_ALBUM_PREFIX = "album/"

        fun albumSource(bucketId: String): String = "$SOURCE_ALBUM_PREFIX$bucketId"

        fun factory(
            mediaRepository: MediaRepository,
            source: String,
            initialMediaId: Long
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(ViewerViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return ViewerViewModel(
                        mediaRepository = mediaRepository,
                        source = source,
                        initialMediaId = initialMediaId
                    ) as T
                }
            }
        }
    }
}
