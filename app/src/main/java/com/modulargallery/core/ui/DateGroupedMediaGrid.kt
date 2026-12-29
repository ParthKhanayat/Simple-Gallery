package com.modulargallery.core.ui

import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.modulargallery.core.model.MediaItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class MediaSortOrder(val label: String) {
    NEWEST_FIRST("Newest First"),
    OLDEST_FIRST("Oldest First")
}

data class MediaDateSection(
    val date: LocalDate,
    val header: String,
    val items: List<MediaItem>
)

fun groupMediaByDay(
    items: List<MediaItem>,
    sortOrder: MediaSortOrder = MediaSortOrder.NEWEST_FIRST
): List<MediaDateSection> {
    if (items.isEmpty()) return emptyList()

    val zoneId = ZoneId.systemDefault()
    val today = LocalDate.now(zoneId)

    val comparator = when (sortOrder) {
        MediaSortOrder.NEWEST_FIRST -> compareByDescending<MediaItem> { it.effectiveTimestampMillis() }
            .thenByDescending { it.id }

        MediaSortOrder.OLDEST_FIRST -> compareBy<MediaItem> { it.effectiveTimestampMillis() }
            .thenBy { it.id }
    }

    return items
        .sortedWith(comparator)
        .groupBy { item ->
            Instant.ofEpochMilli(item.effectiveTimestampMillis())
                .atZone(zoneId)
                .toLocalDate()
        }
        .map { (date, dayItems) ->
            MediaDateSection(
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

@Composable
fun DateGroupedMediaGrid(
    sections: List<MediaDateSection>,
    onImageClick: (mediaId: Long) -> Unit,
    modifier: Modifier = Modifier,
    selectedKeys: Set<String> = emptySet(),
    isSelectionMode: Boolean = false,
    onToggleSelection: (MediaItem) -> Unit = {},
    onEnterSelectionMode: (MediaItem) -> Unit = {},
    onSetSelection: (Set<String>) -> Unit = {}
) {
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    val flatItems = remember(sections) {
        sections.flatMap { it.items }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(3),
        modifier = modifier
            .fillMaxSize()
            .photoGridDragSelection(
                gridState = gridState,
                flatItems = flatItems,
                selectedKeys = selectedKeys,
                isSelectionMode = isSelectionMode,
                onSetSelection = onSetSelection
            ),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        sections.forEach { section ->
            item(
                key = "$HEADER_KEY_PREFIX${section.date}",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "date_header"
            ) {
                DateHeader(title = section.header)
            }

            items(
                items = section.items,
                key = { "$MEDIA_KEY_PREFIX${it.stableKey}" },
                contentType = { "media_item" }
            ) { item ->
                MediaThumbnailTile(
                    item = item,
                    context = context,
                    isSelected = item.stableKey in selectedKeys,
                    isSelectionMode = isSelectionMode,
                    onClick = {
                        if (isSelectionMode) {
                            onToggleSelection(item)
                        } else {
                            onImageClick(item.id)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DateHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    )
}

@Composable
private fun MediaThumbnailTile(
    item: MediaItem,
    context: Context,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val imageRequest = remember(item.uri, context) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(300)
            .crossfade(true)
            .build()
    }

    val inset by animateDpAsState(
        targetValue = if (isSelectionMode && isSelected) 6.dp else 0.dp,
        label = "selectionInset"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isSelectionMode && isSelected) 8.dp else 0.dp,
        label = "selectionCorner"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(inset)
                .clip(RoundedCornerShape(cornerRadius))
        )

        if (isSelectionMode) {
            SelectionBadge(
                isSelected = isSelected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            )
        }

        if (item.isStarred) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(if (isSelectionMode && isSelected) 10.dp else 6.dp)
                    .size(22.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Starred",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectionBadge(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    if (isSelected) {
        Box(
            modifier = modifier
                .size(24.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary,
                    shape = CircleShape
                )
                .border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(24.dp)
                .background(
                    color = Color.Black.copy(alpha = 0.25f),
                    shape = CircleShape
                )
                .border(
                    width = 1.5.dp,
                    color = Color.White.copy(alpha = 0.9f),
                    shape = CircleShape
                )
        )
    }
}
