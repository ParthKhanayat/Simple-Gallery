package com.modulargallery.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.modulargallery.core.ui.DateGroupedMediaGrid
import com.modulargallery.core.ui.MediaDateSection
import com.modulargallery.core.ui.MediaSortOrder
import com.modulargallery.ui.theme.ModularGalleryTheme
import java.time.LocalDate

@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onImageClick: (mediaId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    GalleryContent(
        uiState = uiState,
        onToggleSort = viewModel::toggleSortOrder,
        onImageClick = onImageClick,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GalleryContent(
    uiState: GalleryUiState,
    onToggleSort: () -> Unit,
    onImageClick: (mediaId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(text = "Gallery")
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
            actions = {
                TextButton(onClick = onToggleSort) {
                    Icon(
                        imageVector = if (uiState.sortOrder == MediaSortOrder.NEWEST_FIRST) {
                            Icons.Rounded.ArrowDownward
                        } else {
                            Icons.Rounded.ArrowUpward
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = uiState.sortOrder.label)
                }
            }
        )

        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            uiState.sections.isEmpty() -> {
                EmptyGalleryState()
            }

            else -> {
                DateGroupedMediaGrid(
                    sections = uiState.sections,
                    onImageClick = onImageClick
                )
            }
        }
    }
}

@Composable
private fun EmptyGalleryState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.PhotoLibrary,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No Photos Yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Photos on your device will appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun GalleryScreenPreview() {
    ModularGalleryTheme {
        GalleryContent(
            uiState = GalleryUiState(
                isLoading = false,
                sortOrder = MediaSortOrder.NEWEST_FIRST,
                sections = listOf(
                    MediaDateSection(
                        date = LocalDate.now(),
                        header = "Today",
                        items = emptyList()
                    )
                )
            ),
            onToggleSort = {},
            onImageClick = {}
        )
    }
}
