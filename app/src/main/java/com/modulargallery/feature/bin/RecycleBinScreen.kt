package com.modulargallery.feature.bin

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.modulargallery.core.model.MediaItem
import com.modulargallery.ui.theme.ModularGalleryTheme
import kotlinx.coroutines.launch

@Composable
fun RecycleBinScreen(
    viewModel: RecycleBinViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedItem by remember { mutableStateOf<MediaItem?>(null) }
    var showEmptyBinDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteKeys by rememberSaveable(
        stateSaver = listSaver(
            save = { it },
            restore = { it }
        )
    ) {
        mutableStateOf(emptyList<String>())
    }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val keysToRemove = pendingDeleteKeys
        pendingDeleteKeys = emptyList()
        if (result.resultCode == Activity.RESULT_OK && keysToRemove.isNotEmpty()) {
            viewModel.removeTrashedAndRefresh(keysToRemove)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (keysToRemove.size == 1) {
                        "Deleted permanently"
                    } else {
                        "Deleted ${keysToRemove.size} items permanently"
                    }
                )
            }
        }
    }

    fun requestPermanentDelete(items: List<MediaItem>) {
        if (items.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val uris = items.map { Uri.parse(it.uri) }
                val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, uris)
                pendingDeleteKeys = items.map { it.stableKey }
                deleteRequestLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            } catch (e: Exception) {
                pendingDeleteKeys = emptyList()
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        "Unable to delete: ${e.localizedMessage ?: "Unknown error"}"
                    )
                }
            }
        } else {
            coroutineScope.launch {
                val deletedCount = viewModel.deleteLegacyItems(context.contentResolver, items)
                val message = when {
                    deletedCount == 0 -> "Could not delete selected items"
                    deletedCount == 1 -> "Deleted permanently"
                    else -> "Deleted $deletedCount items permanently"
                }
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    RecycleBinContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        selectedItem = selectedItem,
        showEmptyBinDialog = showEmptyBinDialog,
        onItemClick = { selectedItem = it },
        onDismissSheet = { selectedItem = null },
        onRestoreItem = { item ->
            selectedItem = null
            viewModel.restoreFromBin(item.stableKey)
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Restored to Gallery")
            }
        },
        onDeleteItemPermanently = { item ->
            selectedItem = null
            requestPermanentDelete(listOf(item))
        },
        onEmptyBinClick = { showEmptyBinDialog = true },
        onDismissEmptyBinDialog = { showEmptyBinDialog = false },
        onConfirmEmptyBin = {
            showEmptyBinDialog = false
            requestPermanentDelete(uiState.items)
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecycleBinContent(
    uiState: RecycleBinUiState,
    snackbarHostState: SnackbarHostState,
    selectedItem: MediaItem?,
    showEmptyBinDialog: Boolean,
    onItemClick: (MediaItem) -> Unit,
    onDismissSheet: () -> Unit,
    onRestoreItem: (MediaItem) -> Unit,
    onDeleteItemPermanently: (MediaItem) -> Unit,
    onEmptyBinClick: () -> Unit,
    onDismissEmptyBinDialog: () -> Unit,
    onConfirmEmptyBin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Text(text = "Recycle Bin")
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                actions = {
                    TextButton(
                        onClick = onEmptyBinClick,
                        enabled = uiState.items.isNotEmpty()
                    ) {
                        Text(text = "Empty Bin")
                    }
                }
            )

            BinInfoBanner()

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.items.isEmpty() -> {
                    EmptyBinState()
                }

                else -> {
                    val context = LocalContext.current
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(
                            items = uiState.items,
                            key = { it.id },
                            contentType = { "trashed_item" }
                        ) { item ->
                            TrashedThumbnailTile(
                                item = item,
                                context = context,
                                onClick = { onItemClick(item) }
                            )
                        }
                    }
                }
            }
        }

        if (selectedItem != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = onDismissSheet,
                sheetState = sheetState
            ) {
                TrashedItemActionSheet(
                    item = selectedItem,
                    onRestore = { onRestoreItem(selectedItem) },
                    onDeletePermanently = { onDeleteItemPermanently(selectedItem) }
                )
            }
        }

        if (showEmptyBinDialog) {
            val count = uiState.items.size
            AlertDialog(
                onDismissRequest = onDismissEmptyBinDialog,
                title = { Text(text = "Empty Bin?") },
                text = {
                    Text(
                        text = if (count == 1) {
                            "Permanently delete 1 item from your device? This action cannot be undone."
                        } else {
                            "Permanently delete $count items from your device? This action cannot be undone."
                        }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = onConfirmEmptyBin,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(text = "Delete All")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissEmptyBinDialog) {
                        Text(text = "Cancel")
                    }
                }
            )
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
private fun BinInfoBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Items here are hidden from your gallery until restored or permanently deleted",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun TrashedThumbnailTile(
    item: MediaItem,
    context: Context,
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
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun TrashedItemActionSheet(
    item: MediaItem,
    onRestore: () -> Unit,
    onDeletePermanently: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Text(
            text = item.displayName.ifBlank { "Deleted photo" },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = onRestore,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Outlined.RestoreFromTrash,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Restore")
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onDeletePermanently,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteForever,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Delete Permanently")
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun EmptyBinState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Recycle Bin Is Empty",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Deleted photos will stay here until you restore or permanently remove them.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RecycleBinScreenPreview() {
    ModularGalleryTheme {
        RecycleBinContent(
            uiState = RecycleBinUiState(isLoading = false, items = emptyList()),
            snackbarHostState = remember { SnackbarHostState() },
            selectedItem = null,
            showEmptyBinDialog = false,
            onItemClick = {},
            onDismissSheet = {},
            onRestoreItem = {},
            onDeleteItemPermanently = {},
            onEmptyBinClick = {},
            onDismissEmptyBinDialog = {},
            onConfirmEmptyBin = {}
        )
    }
}
