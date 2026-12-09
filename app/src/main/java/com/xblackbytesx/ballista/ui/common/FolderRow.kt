package com.xblackbytesx.ballista.ui.common

import com.xblackbytesx.ballista.notifications.AppNotices
import com.xblackbytesx.ballista.notifications.Notice
import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.apps.HomeItem
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * A folder on the home screen (decision 19). With a cover: tap opens the
 * cover app, a sideways swipe opens the folder. Without: tap opens the
 * folder. The row follows the finger a little and ticks where letting go
 * would open it, so the swipe is felt before it commits.
 */
@Composable
fun FolderRow(
    group: HomeItem.Group,
    hand: Hand,
    onTap: (Rect?) -> Unit,
    onOpen: (Rect?) -> Unit,
    onLongClick: (Rect?) -> Unit,
    haptic: (Haptic) -> Unit,
    modifier: Modifier = Modifier,
    /** Every member's notifications; a dot when not null (decision 27). */
    notices: AppNotices? = null,
    preview: Boolean = false,
    onOpenNotice: (Notice) -> Unit = {},
    showDot: Boolean = true,
) {
    val style = LocalStyle.current
    val holder = remember { BoundsHolder() }
    val interaction = remember { MutableInteractionSource() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val openNow = rememberUpdatedState(onOpen)
    val hapticNow = rememberUpdatedState(haptic)
    val openLabel = group.folder.name

    Row(
        modifier
            .fillMaxWidth()
            .onPlaced { holder.coords = it }
            .semantics {
                customActions = listOf(CustomAccessibilityAction(openLabel) { openNow.value(holder.rect()); true })
            }
            .pointerInput(group.id) {
                val threshold = 56.dp.toPx()
                var total = 0f
                var armed = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        total = 0f
                        armed = false
                    },
                    onHorizontalDrag = { change, dx ->
                        change.consume()
                        total += dx
                        val now = abs(total) >= threshold
                        if (now != armed) hapticNow.value(if (now) Haptic.THRESHOLD else Haptic.THRESHOLD_BACK)
                        armed = now
                        // Resists: the row moves a third of the finger's way, at most 40 dp.
                        scope.launch { offset.snapTo((total / 3f).coerceIn(-40.dp.toPx(), 40.dp.toPx())) }
                    },
                    onDragEnd = {
                        if (armed) openNow.value(holder.rect())
                        scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 700f)) }
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) } },
                )
            }
            .graphicsLayer { translationX = offset.value }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                hapticFeedbackEnabled = false,
                onClick = { if (group.cover != null) onTap(holder.rect()) else onOpen(holder.rect()) },
                onLongClick = { onLongClick(holder.rect()) },
            )
            .padding(vertical = style.rowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (hand == Hand.LEFT) Arrangement.End else Arrangement.Start,
    ) {
        val icon: @Composable () -> Unit = {
            if (style.look.showIcons) {
                if (group.cover != null) AppIcon(group.cover) else FolderGlyph(group)
            }
        }
        val label: @Composable () -> Unit = {
            LabelBlock(hand) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(group.label, style = style.label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (notices != null && showDot) NoticeDot()
                    Spacer(Modifier.width(6.dp))
                    // Points where the folder opens to; faint, it is a hint and not a button.
                    Icon(
                        if (hand == Hand.LEFT) Icons.AutoMirrored.Outlined.KeyboardArrowLeft else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = style.textDim.copy(alpha = 0.45f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                val newest = notices?.newest
                // Tap only: a sideways swipe on a folder row opens the folder.
                if (preview && newest != null && newest.preview.isNotEmpty()) NoticeLine(newest, onOpenNotice, null, haptic)
            }
        }
        if (hand == Hand.LEFT) {
            label()
            if (style.look.showIcons) Spacer(Modifier.width(16.dp))
            icon()
        } else {
            icon()
            if (style.look.showIcons) Spacer(Modifier.width(16.dp))
            label()
        }
    }
}

/** A folder without a cover: its first four apps, small, in a square. */
@Composable
fun FolderGlyph(group: HomeItem.Group) {
    val style = LocalStyle.current
    val cell = (style.iconSize - 3.dp) / 2
    Box(Modifier.size(style.iconSize)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (col in 0 until 2) {
                        val app = group.apps.getOrNull(row * 2 + col)
                        if (app != null) AppIcon(app, size = cell) else Spacer(Modifier.size(cell))
                    }
                }
            }
        }
    }
}

