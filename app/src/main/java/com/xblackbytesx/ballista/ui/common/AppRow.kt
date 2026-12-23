package com.xblackbytesx.ballista.ui.common

import com.xblackbytesx.ballista.notifications.AppNotices
import com.xblackbytesx.ballista.notifications.Notice
import com.xblackbytesx.ballista.haptics.Haptic
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.icons.IconSpec
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.ui.theme.LocalStyle

/** Where icons come from: the real [com.xblackbytesx.ballista.icons.IconLoader], or a fake in tests. */
@Stable
interface IconSource {
    fun cached(app: AppEntry, spec: IconSpec): ImageBitmap?
    suspend fun load(app: AppEntry, spec: IconSpec): ImageBitmap?
}

val LocalIcons = staticCompositionLocalOf<IconSource> { error("no IconSource") }

/** A drawn icon and what it was drawn for. */
private class ShownIcon(val version: Long, val spec: IconSpec, val bitmap: ImageBitmap)

/**
 * An app icon at the style's size; drawn from cache in the first frame when
 * it can be. When the look or the app changes, the old picture stays until
 * the new one is ready, so icons change without a blink.
 */
@Composable
fun AppIcon(app: AppEntry, modifier: Modifier = Modifier, size: Dp? = null) {
    val style = LocalStyle.current
    val drawn = size ?: style.iconSize
    val icons = LocalIcons.current
    val spec = style.iconSpec
    var shown by remember(app.id) { mutableStateOf(icons.cached(app, spec)?.let { ShownIcon(app.version, spec, it) }) }
    if (shown?.version != app.version || shown?.spec != spec) {
        LaunchedEffect(app.id, app.version, spec) {
            icons.load(app, spec)?.let { shown = ShownIcon(app.version, spec, it) }
        }
    }
    Box(modifier.size(drawn)) {
        shown?.let { Image(it.bitmap, contentDescription = null, modifier = Modifier.size(drawn)) }
    }
}

/** Holds a row's last placement so a tap can hand the system the bounds to animate from. */
class BoundsHolder {
    var coords: LayoutCoordinates? = null

    fun rect(): Rect? = coords?.takeIf { it.isAttached }?.boundsInWindow()?.let {
        Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
    }
}

/**
 * One app: icon and label, or just the label when the look hides icons.
 * Used on the home screen and in the list alike.
 */
@Composable
fun AppRow(
    app: AppEntry,
    onClick: (Rect?) -> Unit,
    onLongClick: (Rect?) -> Unit,
    modifier: Modifier = Modifier,
    hand: Hand = Hand.RIGHT,
    dim: Boolean = false,
    trailing: String? = null,
    /** Shows a dot when not null (decision 27); the caller passes null when dots are off. */
    notices: AppNotices? = null,
    /** Shows the newest notification under the name. */
    preview: Boolean = false,
    onOpenNotice: (Notice) -> Unit = {},
    onDismissNotice: ((Notice) -> Unit)? = null,
    haptic: (Haptic) -> Unit = {},
    showDot: Boolean = true,
) {
    val style = LocalStyle.current
    val holder = remember { BoundsHolder() }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .onPlaced { holder.coords = it }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                // Ballista plays its own long-press haptic.
                hapticFeedbackEnabled = false,
                onClick = { onClick(holder.rect()) },
                onLongClick = { onLongClick(holder.rect()) },
            )
            .padding(vertical = style.rowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (hand == Hand.LEFT) Arrangement.End else Arrangement.Start,
    ) {
        val showIcon = style.look.showIcons
        val label: @Composable () -> Unit = {
            LabelBlock(hand) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(app.label, dim, trailing, Modifier.weight(1f, fill = false))
                    if (notices != null && showDot) NoticeDot()
                }
                val newest = notices?.newest
                if (preview && newest != null && newest.preview.isNotEmpty()) {
                    NoticeLine(newest, onOpenNotice, onDismissNotice, haptic)
                }
            }
        }
        if (hand == Hand.LEFT) {
            label()
            if (showIcon) {
                Spacer(Modifier.width(16.dp))
                AppIcon(app)
            }
        } else {
            if (showIcon) {
                AppIcon(app)
                Spacer(Modifier.width(16.dp))
            }
            label()
        }
    }
}

/** The name, and under it the notification preview, aligned to the hand. */
@Composable
internal fun RowScope.LabelBlock(hand: Hand, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.weight(1f, fill = false),
        horizontalAlignment = if (hand == Hand.LEFT) Alignment.End else Alignment.Start,
        content = content,
    )
}

@Composable
private fun Label(text: String, dim: Boolean, trailing: String?, modifier: Modifier = Modifier) {
    val style = LocalStyle.current
    Text(
        text = text,
        style = if (dim) style.label.copy(color = style.textDim) else style.label,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
    if (trailing != null) {
        Spacer(Modifier.width(10.dp))
        Text(trailing, style = style.small, maxLines = 1)
    }
}
