package com.modulargallery.feature.bin

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.modulargallery.core.data.MediaRepository
import com.modulargallery.core.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecycleBinUiState(
    val isLoading: Boolean = true,
    val items: List<MediaItem> = emptyList()
)

class RecycleBinViewModel(
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val hasLoadedMedia = MutableStateFlow(false)

    val uiState: StateFlow<RecycleBinUiState> = combine(
        mediaRepository.observeTrashedMedia(),
        hasLoadedMedia
    ) { items, loaded ->
        RecycleBinUiState(
            isLoading = !loaded && items.isEmpty(),
            items = items
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = RecycleBinUiState()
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

    fun restoreFromBin(stableKey: String) {
        viewModelScope.launch {
            mediaRepository.restoreFromBin(stableKey)
        }
    }

    fun removeTrashedAndRefresh(stableKeys: List<String>) {
        viewModelScope.launch {
            mediaRepository.removeTrashedEntries(stableKeys)
            mediaRepository.refreshMedia()
        }
    }

    suspend fun deleteLegacyItems(
        contentResolver: ContentResolver,
        items: List<MediaItem>
    ): Int = withContext(Dispatchers.IO) {
        val deletedKeys = mutableListOf<String>()
        items.forEach { item ->
            val deleted = try {
                contentResolver.delete(Uri.parse(item.uri), null, null) > 0
            } catch (_: Exception) {
                false
            }
            if (deleted) {
                deletedKeys.add(item.stableKey)
            }
        }

        if (deletedKeys.isNotEmpty()) {
            mediaRepository.removeTrashedEntries(deletedKeys)
            mediaRepository.refreshMedia()
        }

        deletedKeys.size
    }

    companion object {
        fun factory(mediaRepository: MediaRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(RecycleBinViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return RecycleBinViewModel(mediaRepository) as T
                }
            }
        }
    }
}
