package com.xblackbytesx.ballista.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.apps.HomeItem
import androidx.compose.material.icons.outlined.Folder
import com.xblackbytesx.ballista.haptics.Haptic

/**
 * Home items (apps and folders) that reorder by long-press and drag. The order is changed
 * locally while dragging (a tick per slot) and saved once on drop.
 */
@Composable
fun ReorderableFavorites(
    favorites: List<HomeItem>,
    iconFor: @Composable (com.xblackbytesx.ballista.apps.AppEntry) -> ImageBitmap?,
    host: SettingsHost,
) {
    // One state for as long as this shows: the running gestures write to it, and a
    // new one per saved order would leave them writing to the old.
    var order by remember { mutableStateOf(favorites) }
    LaunchedEffect(favorites) { order = favorites }
    var dragging by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableFloatStateOf(1f) }

    Column(Modifier.fillMaxWidth()) {
        for (app in order) key(app.id) {
            val isDragged = app.id == dragging
            Row(
                Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragged) 1f else 0f)
                    .graphicsLayer {
                        if (isDragged) {
                            translationY = offset
                            shadowElevation = 8.dp.toPx()
                        }
                    }
                    .background(if (isDragged) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface)
                    .onSizeChanged { rowHeight = it.height.toFloat().coerceAtLeast(1f) }
                    .pointerInput(app.id) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                dragging = app.id
                                offset = 0f
                                host.haptic(Haptic.LONG_PRESS)
                            },
                            onDrag = { change, delta ->
                                change.consume()
                                offset += delta.y
                                val list = order
                                val i = list.indexOfFirst { it.id == app.id }
                                val target = when {
                                    offset > rowHeight / 2 && i < list.lastIndex -> i + 1
                                    offset < -rowHeight / 2 && i > 0 -> i - 1
                                    else -> i
                                }
                                if (target != i) {
                                    order = list.toMutableList().apply { add(target, removeAt(i)) }
                                    offset += if (target > i) -rowHeight else rowHeight
                                    host.haptic(Haptic.REORDER)
                                }
                            },
                            onDragEnd = {
                                dragging = null
                                offset = 0f
                                host.haptic(Haptic.DROP)
                                val ids = order.map { it.id }
                                host.update { s ->
                                    // Keep ids of favorites that are not loaded right now (a locked Private Space) at the end.
                                    s.copy(favorites = ids + s.favorites.filterNot { it in ids })
                                }
                            },
                            onDragCancel = {
                                dragging = null
                                offset = 0f
                            },
                        )
                    }
                    .padding(start = 24.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.DragHandle, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                when (app) {
                    is HomeItem.App -> iconFor(app.app)?.let { Image(it, null, Modifier.size(32.dp)) } ?: Spacer(Modifier.size(32.dp))
                    is HomeItem.Group -> Icon(Icons.Outlined.Folder, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    if (app is HomeItem.App) app.app.label else (app as HomeItem.Group).folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                if (app is HomeItem.App) {
                    IconButton(onClick = {
                        host.haptic(Haptic.TOGGLE_OFF)
                        host.update { s -> s.copy(favorites = s.favorites - app.id) }
                    }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.menu_unfavorite))
                    }
                } else {
                    // A folder leaves home only by being deleted, on its own page.
                    Spacer(Modifier.size(48.dp))
                }
            }
        }
        if (order.isEmpty()) Note(stringResource(R.string.favorites_empty))
    }
}
