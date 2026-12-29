package com.modulargallery.core.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.modulargallery.core.model.MediaItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

const val MEDIA_KEY_PREFIX = "media_"
const val HEADER_KEY_PREFIX = "header_"

private const val EDGE_THRESHOLD_FRACTION = 0.12f
private const val AUTO_SCROLL_FRAME_DELAY_MS = 16L
private val MAX_AUTO_SCROLL_PER_TICK = 24.dp

fun Modifier.photoGridDragSelection(
    gridState: LazyGridState,
    flatItems: List<MediaItem>,
    selectedKeys: Set<String>,
    isSelectionMode: Boolean,
    onSetSelection: (Set<String>) -> Unit
): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val keyToIndex = remember(flatItems) {
        flatItems.mapIndexed { index, item -> item.stableKey to index }.toMap()
    }

    val currentFlatItems by rememberUpdatedState(flatItems)
    val currentKeyToIndex by rememberUpdatedState(keyToIndex)
    val currentSelectedKeys by rememberUpdatedState(selectedKeys)
    val currentIsSelectionMode by rememberUpdatedState(isSelectionMode)
    val currentOnSetSelection by rememberUpdatedState(onSetSelection)

    var isDragging by remember { mutableStateOf(false) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var lastHoveredIndex by remember { mutableIntStateOf(-1) }
    var shouldSelect by remember { mutableStateOf(true) }
    var initialSelectionSnapshot by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastPointerPosition by remember { mutableStateOf(Offset.Zero) }
    var autoScrollSpeedPx by remember { mutableFloatStateOf(0f) }

    val maxAutoScrollPx = with(density) { MAX_AUTO_SCROLL_PER_TICK.toPx() }

    fun applySelectionRange(startIndex: Int, endIndex: Int) {
        val items = currentFlatItems
        if (startIndex !in items.indices || endIndex !in items.indices) return
        val rangeStart = min(startIndex, endIndex)
        val rangeEnd = max(startIndex, endIndex)
        val updated = initialSelectionSnapshot.toMutableSet()
        for (index in rangeStart..rangeEnd) {
            val key = items[index].stableKey
            if (shouldSelect) {
                updated.add(key)
            } else {
                updated.remove(key)
            }
        }
        currentOnSetSelection(updated)
    }

    fun updateAutoScrollSpeed(pointerY: Float, gridHeight: Float) {
        if (gridHeight <= 0f) {
            autoScrollSpeedPx = 0f
            return
        }
        val threshold = gridHeight * EDGE_THRESHOLD_FRACTION
        autoScrollSpeedPx = when {
            pointerY < threshold -> {
                val intensity = ((threshold - pointerY) / threshold).coerceIn(0f, 1f)
                -maxAutoScrollPx * (0.15f + 0.85f * intensity)
            }

            pointerY > gridHeight - threshold -> {
                val intensity =
                    ((pointerY - (gridHeight - threshold)) / threshold).coerceIn(0f, 1f)
                maxAutoScrollPx * (0.15f + 0.85f * intensity)
            }

            else -> 0f
        }
    }

    fun beginDrag(position: Offset, gridHeight: Float): Boolean {
        val hitKey = gridState.findMediaKeyAt(position) ?: return false
        val hitIndex = currentKeyToIndex[hitKey] ?: return false
        val snapshot = currentSelectedKeys
        val wasSelected = hitKey in snapshot

        isDragging = true
        dragStartIndex = hitIndex
        lastHoveredIndex = hitIndex
        initialSelectionSnapshot = snapshot
        shouldSelect = !wasSelected
        lastPointerPosition = position

        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        applySelectionRange(hitIndex, hitIndex)
        updateAutoScrollSpeed(position.y, gridHeight)
        return true
    }

    fun updateDrag(position: Offset, gridHeight: Float) {
        if (!isDragging) return
        lastPointerPosition = position
        updateAutoScrollSpeed(position.y, gridHeight)

        val hitKey = gridState.findMediaKeyAt(position) ?: return
        val hitIndex = currentKeyToIndex[hitKey] ?: return
        if (hitIndex != lastHoveredIndex) {
            lastHoveredIndex = hitIndex
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            applySelectionRange(dragStartIndex, hitIndex)
        }
    }

    fun endDrag() {
        isDragging = false
        dragStartIndex = -1
        lastHoveredIndex = -1
        autoScrollSpeedPx = 0f
        initialSelectionSnapshot = emptySet()
    }

    LaunchedEffect(isDragging, gridState) {
        if (!isDragging) return@LaunchedEffect
        while (isActive && isDragging) {
            val speed = autoScrollSpeedPx
            if (speed != 0f) {
                val scrolled = gridState.scrollBy(speed)
                if (scrolled != 0f) {
                    val hitKey = gridState.findMediaKeyAt(lastPointerPosition)
                    val hitIndex = hitKey?.let { currentKeyToIndex[it] }
                    if (hitIndex != null && hitIndex != lastHoveredIndex) {
                        lastHoveredIndex = hitIndex
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        applySelectionRange(dragStartIndex, hitIndex)
                    }
                }
            }
            delay(AUTO_SCROLL_FRAME_DELAY_MS)
        }
    }

    this
        .pointerInput(gridState) {
            detectDragGesturesAfterLongPress(
                onDragStart = { offset ->
                    beginDrag(offset, size.height.toFloat())
                },
                onDrag = { change, _ ->
                    if (isDragging) {
                        change.consume()
                        updateDrag(change.position, size.height.toFloat())
                    }
                },
                onDragEnd = {
                    endDrag()
                },
                onDragCancel = {
                    endDrag()
                }
            )
        }
        .pointerInput(gridState) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentIsSelectionMode || isDragging) return@awaitEachGesture

                val touchSlop = viewConfiguration.touchSlop
                var totalDx = 0f
                var totalDy = 0f
                var lockedToDragSelect = false

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break

                    if (!change.pressed) {
                        if (lockedToDragSelect) {
                            endDrag()
                        }
                        break
                    }

                    if (!lockedToDragSelect) {
                        if (isDragging) {
                            break
                        }
                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        val absDx = abs(totalDx)
                        val absDy = abs(totalDy)

                        if (absDx > touchSlop || absDy > touchSlop) {
                            if (absDx > absDy) {
                                val started = beginDrag(down.position, size.height.toFloat())
                                if (!started) break
                                lockedToDragSelect = true
                                change.consume()
                                updateDrag(change.position, size.height.toFloat())
                            } else {
                                break
                            }
                        }
                    } else {
                        change.consume()
                        updateDrag(change.position, size.height.toFloat())
                    }
                }
            }
        }
}

private fun LazyGridState.findMediaKeyAt(position: Offset): String? {
    val x = position.x
    val y = position.y
    return layoutInfo.visibleItemsInfo.firstOrNull { info ->
        val key = info.key as? String ?: return@firstOrNull false
        if (!key.startsWith(MEDIA_KEY_PREFIX)) return@firstOrNull false
        val left = info.offset.x.toFloat()
        val top = info.offset.y.toFloat()
        val right = left + info.size.width.toFloat()
        val bottom = top + info.size.height.toFloat()
        x in left..right && y in top..bottom
    }?.let { (it.key as String).removePrefix(MEDIA_KEY_PREFIX) }
}
