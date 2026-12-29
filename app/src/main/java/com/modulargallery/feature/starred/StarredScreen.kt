package com.modulargallery.feature.starred

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import com.modulargallery.core.ui.SelectionTopAppBar
import com.modulargallery.core.util.ShareUtils
import com.modulargallery.ui.theme.ModularGalleryTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StarredScreen(
    viewModel: StarredViewModel,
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

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val message = try {
                    val json = viewModel.exportStarredKeysJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open output stream")
                    }
                    "Starred list backed up"
                } catch (e: Exception) {
                    "Backup failed: ${e.localizedMessage ?: "Unknown error"}"
                }
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val message = try {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Could not open input stream")
                    }
                    viewModel.importStarredKeysJson(json)
                    "Starred list restored"
                } catch (e: Exception) {
                    "Restore failed: ${e.localizedMessage ?: "Invalid JSON file"}"
                }
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    StarredContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        selectedKeys = selectedKeys,
        selectedCount = selectedItems.size,
        isSelectionMode = isSelectionMode,
        allSelectedStarred = allSelectedStarred,
        onBackupClick = { backupLauncher.launch("modular-gallery-starred.json") },
        onRestoreClick = {
            restoreLauncher.launch(
                arrayOf("application/json", "text/plain", "application/octet-stream")
            )
        },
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
private fun StarredContent(
    uiState: StarredUiState,
    snackbarHostState: SnackbarHostState,
    selectedKeys: Set<String>,
    selectedCount: Int,
    isSelectionMode: Boolean,
    allSelectedStarred: Boolean,
    onBackupClick: () -> Unit,
    onRestoreClick: () -> Unit,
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
    var menuExpanded by remember { mutableStateOf(false) }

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
                        Text(text = "Starred")
                    },
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    actions = {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options"
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Backup Starred List") },
                                    onClick = {
                                        menuExpanded = false
                                        onBackupClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Restore Starred List") },
                                    onClick = {
                                        menuExpanded = false
                                        onRestoreClick()
                                    }
                                )
                            }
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
                    EmptyStarredState()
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
private fun EmptyStarredState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.StarOutline,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No Starred Photos",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tap the star icon in the viewer to keep your favorite photos here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StarredScreenPreview() {
    ModularGalleryTheme {
        StarredContent(
            uiState = StarredUiState(isLoading = false, sections = emptyList()),
            snackbarHostState = remember { SnackbarHostState() },
            selectedKeys = emptySet(),
            selectedCount = 0,
            isSelectionMode = false,
            allSelectedStarred = false,
            onBackupClick = {},
            onRestoreClick = {},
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
