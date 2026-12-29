package com.modulargallery.feature.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.modulargallery.core.data.MediaRepository
import com.modulargallery.core.model.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class GallerySortOrder(val label: String) {
    NEWEST_FIRST("Newest First"),
    OLDEST_FIRST("Oldest First")
}

data class GallerySection(
    val date: LocalDate,
    val header: String,
    val items: List<MediaItem>
)

data class GalleryUiState(
    val isLoading: Boolean = true,
    val sortOrder: GallerySortOrder = GallerySortOrder.NEWEST_FIRST,
    val sections: List<GallerySection> = emptyList()
)

class GalleryViewModel(
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val sortOrder = MutableStateFlow(GallerySortOrder.NEWEST_FIRST)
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
            GallerySortOrder.NEWEST_FIRST -> GallerySortOrder.OLDEST_FIRST
            GallerySortOrder.OLDEST_FIRST -> GallerySortOrder.NEWEST_FIRST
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

    private fun groupMediaByDay(
        items: List<MediaItem>,
        currentSortOrder: GallerySortOrder
    ): List<GallerySection> {
        if (items.isEmpty()) return emptyList()

        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)

        val comparator = when (currentSortOrder) {
            GallerySortOrder.NEWEST_FIRST -> compareByDescending<MediaItem> { it.effectiveTimestampMillis() }
                .thenByDescending { it.id }

            GallerySortOrder.OLDEST_FIRST -> compareBy<MediaItem> { it.effectiveTimestampMillis() }
                .thenBy { it.id }
        }

        val sortedItems = items.sortedWith(comparator)

        return sortedItems
            .groupBy { item ->
                Instant.ofEpochMilli(item.effectiveTimestampMillis())
                    .atZone(zoneId)
                    .toLocalDate()
            }
            .map { (date, dayItems) ->
                GallerySection(
                    date = date,
                    header = formatDateHeader(date, today),
                    items = dayItems
                )
            }
    }

    private fun MediaItem.effectiveTimestampMillis(): Long {
        // MediaStore DATE_TAKEN is in milliseconds; DATE_ADDED is in seconds.
        return if (dateTaken > 0L) dateTaken else dateAdded * 1_000L
    }

    private fun formatDateHeader(date: LocalDate, today: LocalDate): String {
        val locale = Locale.getDefault()
        return when {
            date == today -> "Today"
            date == today.minusDays(1) -> "Yesterday"
            date.year == today.year -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
            else -> date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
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
