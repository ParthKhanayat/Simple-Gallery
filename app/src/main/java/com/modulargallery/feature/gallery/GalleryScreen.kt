package com.modulargallery.feature.gallery

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.modulargallery.core.model.MediaItem
import com.modulargallery.core.ui.DateGroupedMediaGrid
import com.modulargallery.core.ui.MediaDateSection
import com.modulargallery.core.ui.MediaSortOrder
import com.modulargallery.core.ui.SelectionTopAppBar
import com.modulargallery.core.util.ShareUtils
import com.modulargallery.ui.theme.ModularGalleryTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onImageClick: (mediaId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedKeys by rememberSaveable(
        stateSaver = listSaver(
            save = { it.toList() },
            restore = { it.toSet() }
        )
    ) {
        mutableStateOf(emptySet<String>())
    }

    val allItems = remember(uiState.sections) {
        uiState.sections.flatMap { it.items }
    }
    val selectedItems = remember(allItems, selectedKeys) {
        allItems.filter { it.stableKey in selectedKeys }
    }
    val isSelectionMode = selectedItems.isNotEmpty()
    val allSelectedStarred = selectedItems.isNotEmpty() && selectedItems.all { it.isStarred }

    BackHandler(enabled = isSelectionMode) {
        selectedKeys = emptySet()
    }

    GalleryContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        selectedKeys = selectedKeys,
        selectedCount = selectedItems.size,
        isSelectionMode = isSelectionMode,
        allSelectedStarred = allSelectedStarred,
        onToggleSort = viewModel::toggleSortOrder,
        onImageClick = onImageClick,
        onEnterSelectionMode = { item -> selectedKeys = setOf(item.stableKey) },
        onToggleSelection = { item ->
            selectedKeys = if (item.stableKey in selectedKeys) {
                selectedKeys - item.stableKey
            } else {
                selectedKeys + item.stableKey
            }
        },
        onSetSelection = { newKeys -> selectedKeys = newKeys },
        onClearSelection = { selectedKeys = emptySet() },
        onSelectAll = { selectedKeys = allItems.mapTo(HashSet()) { it.stableKey } },
        onShareSelected = { ShareUtils.shareMediaItems(context, selectedItems) },
        onToggleStarSelected = {
            val keys = selectedItems.map { it.stableKey }
            viewModel.setStarredBatch(keys, starred = !allSelectedStarred)
            selectedKeys = emptySet()
        },
        onMoveSelectedToBin = {
            val trashedItems = selectedItems
            val trashedKeys = trashedItems.map { it.stableKey }
            viewModel.moveToBinBatch(trashedItems)
            selectedKeys = emptySet()
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val message = if (trashedItems.size == 1) {
                    "Moved 1 item to Bin"
                } else {
                    "Moved ${trashedItems.size} items to Bin"
                }
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.restoreFromBinBatch(trashedKeys)
                }
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GalleryContent(
    uiState: GalleryUiState,
    snackbarHostState: SnackbarHostState,
    selectedKeys: Set<String>,
    selectedCount: Int,
    isSelectionMode: Boolean,
    allSelectedStarred: Boolean,
    onToggleSort: () -> Unit,
    onImageClick: (mediaId: Long) -> Unit,
    onEnterSelectionMode: (MediaItem) -> Unit,
    onToggleSelection: (MediaItem) -> Unit,
    onSetSelection: (Set<String>) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onShareSelected: () -> Unit,
    onToggleStarSelected: () -> Unit,
    onMoveSelectedToBin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isSelectionMode) {
                SelectionTopAppBar(
                    selectedCount = selectedCount,
                    allSelectedStarred = allSelectedStarred,
                    onClearSelection = onClearSelection,
                    onSelectAll = onSelectAll,
                    onShare = onShareSelected,
                    onToggleStar = onToggleStarSelected,
                    onMoveToBin = onMoveSelectedToBin
                )
            } else {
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
            }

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
                        onImageClick = onImageClick,
                        selectedKeys = selectedKeys,
                        isSelectionMode = isSelectionMode,
                        onToggleSelection = onToggleSelection,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onSetSelection = onSetSelection
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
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
            snackbarHostState = remember { SnackbarHostState() },
            selectedKeys = emptySet(),
            selectedCount = 0,
            isSelectionMode = false,
            allSelectedStarred = false,
            onToggleSort = {},
            onImageClick = {},
            onEnterSelectionMode = {},
            onToggleSelection = {},
            onSetSelection = {},
            onClearSelection = {},
            onSelectAll = {},
            onShareSelected = {},
            onToggleStarSelected = {},
            onMoveSelectedToBin = {}
        )
    }
}
