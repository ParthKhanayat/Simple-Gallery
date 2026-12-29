package com.modulargallery.feature.viewer

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.modulargallery.core.model.MediaItem
import com.modulargallery.core.util.ShareUtils
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    viewModel: ViewerViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showChrome by rememberSaveable { mutableStateOf(true) }
    var showInfoSheet by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            uiState.isLoading -> {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            uiState.items.isEmpty() -> {
                ViewerEmptyState(
                    onBackClick = onBackClick,
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                val context = LocalContext.current
                val pagerState = rememberPagerState(
                    initialPage = uiState.initialIndex,
                    pageCount = { uiState.items.size }
                )
                var isCurrentPageZoomed by remember { mutableStateOf(false) }

                LaunchedEffect(pagerState.settledPage) {
                    isCurrentPageZoomed = false
                }

                val safeIndex = pagerState.currentPage.coerceIn(0, uiState.items.lastIndex)
                val currentItem = uiState.items[safeIndex]

                HorizontalPager(
                    state = pagerState,
                    key = { index -> uiState.items[index].id },
                    userScrollEnabled = !isCurrentPageZoomed,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val item = uiState.items[page]
                    ZoomableMediaPage(
                        item = item,
                        context = context,
                        isCurrentPage = page == pagerState.settledPage,
                        onSingleTap = { showChrome = !showChrome },
                        onZoomStateChanged = { zoomed ->
                            if (page == pagerState.settledPage) {
                                isCurrentPageZoomed = zoomed
                            }
                        }
                    )
                }

                AnimatedVisibility(
                    visible = showChrome,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    ViewerTopBar(
                        item = currentItem,
                        onBackClick = onBackClick
                    )
                }

                AnimatedVisibility(
                    visible = showChrome,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    ViewerBottomBar(
                        isStarred = currentItem.isStarred,
                        onToggleStar = { viewModel.toggleStar(currentItem) },
                        onShare = { ShareUtils.shareMediaItems(context, listOf(currentItem)) },
                        onDelete = {
                            val deletedItem = currentItem
                            viewModel.moveToBin(deletedItem)
                            coroutineScope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val result = snackbarHostState.showSnackbar(
                                    message = "Moved to Bin",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreFromBin(deletedItem.stableKey)
                                }
                            }
                        },
                        onInfo = { showInfoSheet = true }
                    )
                }

                if (showInfoSheet) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { showInfoSheet = false },
                        sheetState = sheetState
                    ) {
                        MediaInfoSheetContent(item = currentItem)
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (showChrome && uiState.items.isNotEmpty()) 88.dp else 16.dp
                )
        )
    }
}

@Composable
private fun ZoomableMediaPage(
    item: MediaItem,
    context: Context,
    isCurrentPage: Boolean,
    onSingleTap: () -> Unit,
    onZoomStateChanged: (Boolean) -> Unit
) {
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && (scale != 1f || offset != Offset.Zero)) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    LaunchedEffect(scale) {
        onZoomStateChanged(scale > 1.01f)
    }

    val imageRequest = remember(item.uri, context) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .crossfade(true)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = { tapOffset ->
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val targetScale = 2.5f
                            val width = size.width.toFloat()
                            val height = size.height.toFloat()
                            val maxX = ((targetScale - 1f) * width) / 2f
                            val maxY = ((targetScale - 1f) * height) / 2f
                            val centeredX = (width / 2f - tapOffset.x) * (targetScale - 1f)
                            val centeredY = (height / 2f - tapOffset.y) * (targetScale - 1f)
                            scale = targetScale
                            offset = Offset(
                                x = centeredX.coerceIn(-maxX, maxX),
                                y = centeredY.coerceIn(-maxY, maxY)
                            )
                        }
                    }
                )
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount > 1 || scale > 1.01f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val hasTransform = pressedCount > 1 || zoomChange != 1f || panChange != Offset.Zero

                            if (hasTransform) {
                                val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                                if (newScale <= 1.01f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    val maxX = ((newScale - 1f) * size.width) / 2f
                                    val maxY = ((newScale - 1f) * size.height) / 2f
                                    val newOffset = Offset(
                                        x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                                    )
                                    scale = newScale
                                    offset = newOffset
                                }

                                event.changes.forEach { change ->
                                    if (change.pressed) {
                                        change.consume()
                                    }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = item.displayName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        )
    }
}

@Composable
private fun ViewerTopBar(
    item: MediaItem,
    onBackClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.6f))
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp)
        ) {
            Text(
                text = formatDateTime(item),
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ViewerBottomBar(
    isStarred: Boolean,
    onToggleStar: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onInfo: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.6f))
            .navigationBarsPadding()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ViewerActionButton(
            icon = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            label = if (isStarred) "Unstar" else "Star",
            tint = if (isStarred) Color(0xFFFFD54F) else Color.White,
            onClick = onToggleStar
        )
        ViewerActionButton(
            icon = Icons.Outlined.Share,
            label = "Share",
            tint = Color.White,
            onClick = onShare
        )
        ViewerActionButton(
            icon = Icons.Outlined.Delete,
            label = "Delete",
            tint = Color.White,
            onClick = onDelete
        )
        ViewerActionButton(
            icon = Icons.Outlined.Info,
            label = "Info",
            tint = Color.White,
            onClick = onInfo
        )
    }
}

@Composable
private fun ViewerActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@Composable
private fun MediaInfoSheetContent(item: MediaItem) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Text(
            text = "Details",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(16.dp))
        InfoRow(label = "Filename", value = item.displayName.ifBlank { "Unknown" })
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        InfoRow(
            label = "Folder path",
            value = item.relativePath.ifBlank { item.bucketName.ifBlank { "Unknown" } }
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        InfoRow(label = "Date taken", value = formatFullDateTime(item))
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        InfoRow(label = "File size", value = formatFileSize(item.size))
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ViewerEmptyState(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color.Black)) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(4.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "No photos available",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
        }
    }
}

private fun MediaItem.effectiveTimestampMillis(): Long {
    return if (dateTaken > 0L) dateTaken else dateAdded * 1_000L
}

private fun formatDateTime(item: MediaItem): String {
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a", Locale.getDefault())
    return Instant.ofEpochMilli(item.effectiveTimestampMillis())
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}

private fun formatFullDateTime(item: MediaItem): String {
    val formatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy · h:mm a", Locale.getDefault())
    return Instant.ofEpochMilli(item.effectiveTimestampMillis())
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (unitIndex == 0) {
        "$bytes B"
    } else {
        String.format(Locale.getDefault(), "%.2f %s", value, units[unitIndex])
    }
}
