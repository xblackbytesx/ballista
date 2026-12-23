package com.xblackbytesx.ballista.ui.menu

import android.graphics.Rect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndSelectAll
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.Shortcut
import com.xblackbytesx.ballista.ui.theme.LocalStyle

/** A menu card's colors: an opaque panel, since it often covers rows of text. */
private data class CardColors(val panel: Color, val text: Color, val dim: Color)

@Composable
private fun cardColors(): CardColors {
    val style = LocalStyle.current
    return if (style.look.blackMenus) {
        // Decision 31: pure black, so OLED pixels are off behind every menu.
        CardColors(Color.Black, Color(0xFFF7F7F5), Color(0xA0F7F7F5))
    } else if (style.darkText) {
        CardColors(Color(0xFFF4F4F2), Color(0xFF15171A), Color(0xA015171A))
    } else {
        CardColors(Color(0xFF1B1C20), Color(0xFFF7F7F5), Color(0xA0F7F7F5))
    }
}

/**
 * How far up from the bottom edge a thumb comfortably gets, one-handed.
 * A length and not a share of the screen: thumbs do not grow with phones
 * (480 dp is about 7.5 cm). Device feel decides it (decision 39).
 */
private val THUMB_REACH = 480.dp

/** From this width on (tablets, open foldables) nobody holds it in one hand. */
private const val TWO_HANDED_WIDTH_DP = 600

/**
 * Places [content] next to [anchor] (window pixels), pulled down into the
 * thumb's reach when that would leave it too high ([CardPlacement]), and
 * always inside the screen, clear of the bars and the cutout. It glides
 * from the anchor to its place, so it is clear what opened it. Without an
 * anchor it sits in the middle, above the keyboard.
 */
@Composable
fun AnchoredCard(anchor: Rect?, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 900f)) }
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val insets = if (anchor == null) bars.union(WindowInsets.ime) else bars
    val oneHanded = LocalConfiguration.current.smallestScreenWidthDp < TWO_HANDED_WIDTH_DP
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.18f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
    ) {
        Layout(
            content = { Box(Modifier.widthIn(max = 320.dp)) { content() } },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val margin = 12.dp.roundToPx()
            val left = insets.getLeft(this, layoutDirection) + margin
            val right = constraints.maxWidth - insets.getRight(this, layoutDirection) - margin
            val top = insets.getTop(this) + margin
            val bottom = constraints.maxHeight - insets.getBottom(this) - margin
            val card = measurables.first().measure(
                Constraints(maxWidth = (right - left).coerceAtLeast(0), maxHeight = (bottom - top).coerceAtLeast(0)),
            )
            val farthest = (right - card.width).coerceAtLeast(left)
            val x = (anchor?.left ?: ((left + right - card.width) / 2)).coerceIn(left, farthest)
            val spot = if (anchor == null) {
                val y = ((top + bottom - card.height) / 2).coerceAtLeast(top)
                CardPlacement.Spot(y, y)
            } else {
                CardPlacement.vertical(
                    anchorTop = anchor.top,
                    anchorBottom = anchor.bottom,
                    cardHeight = card.height,
                    top = top,
                    bottom = bottom,
                    gap = margin / 2,
                    reach = if (oneHanded) THUMB_REACH.roundToPx() else null,
                )
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                card.placeWithLayer(x, spot.y) {
                    val a = appear.value
                    alpha = a.coerceIn(0f, 1f)
                    scaleX = 0.92f + 0.08f * a
                    scaleY = 0.92f + 0.08f * a
                    translationY = (spot.beside - spot.y) * (1f - a)
                }
            }
        }
    }
}

/** One row of a menu card. */
@Composable
private fun MenuItem(text: String, icon: ImageBitmap? = null, iconSpace: Boolean = false, onClick: () -> Unit) {
    val c = cardColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(icon, null, Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
        } else if (iconSpace) {
            Spacer(Modifier.width(36.dp))
        }
        Text(text, style = TextStyle(color = c.text, fontSize = 16.sp, fontFamily = LocalStyle.current.font))
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    val c = cardColors()
    Column(
        Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(c.panel)
            // Landscape and large fonts: every item stays reachable.
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
    ) { content() }
}

/** The app's long-press menu: its shortcuts, then what Ballista can do with it. */
@Composable
fun AppMenu(
    app: AppEntry,
    isFavorite: Boolean,
    loadShortcuts: suspend () -> List<Shortcut>,
    loadIcon: suspend (Shortcut) -> ImageBitmap?,
    onShortcut: (Shortcut) -> Unit,
    onFavorite: (Boolean) -> Unit,
    onRename: () -> Unit,
    onFolders: () -> Unit,
    onHide: (Boolean) -> Unit,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val c = cardColors()
    val shortcuts by produceState(emptyList<Pair<Shortcut, ImageBitmap?>>(), app.id) {
        val list = loadShortcuts()
        value = list.map { it to null }
        value = list.map { it to loadIcon(it) }
    }
    Card {
        Text(
            app.label,
            style = TextStyle(color = c.dim, fontSize = 13.sp, fontFamily = LocalStyle.current.font),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            maxLines = 1,
        )
        for ((s, icon) in shortcuts) {
            MenuItem(s.label, icon = icon, iconSpace = true) { onShortcut(s) }
        }
        if (shortcuts.isNotEmpty()) {
            Box(Modifier.padding(vertical = 4.dp, horizontal = 18.dp).fillMaxWidth().height(1.dp).background(c.dim.copy(alpha = 0.25f)))
        }
        MenuItem(stringResource(if (isFavorite) R.string.menu_unfavorite else R.string.menu_favorite)) { onFavorite(!isFavorite) }
        MenuItem(stringResource(R.string.menu_rename), onClick = onRename)
        MenuItem(stringResource(R.string.menu_folders), onClick = onFolders)
        MenuItem(stringResource(if (app.hidden) R.string.menu_unhide else R.string.menu_hide)) { onHide(!app.hidden) }
        MenuItem(stringResource(R.string.menu_app_info), onClick = onInfo)
        MenuItem(stringResource(R.string.menu_uninstall), onClick = onUninstall)
    }
}

/** Long press on an empty part of the home screen. */
@Composable
fun HomeMenu(onWallpaper: () -> Unit, onSettings: () -> Unit, onFolders: () -> Unit, onMove: () -> Unit) {
    Card {
        MenuItem(stringResource(R.string.menu_wallpaper), onClick = onWallpaper)
        MenuItem(stringResource(R.string.menu_home_move), onClick = onMove)
        MenuItem(stringResource(R.string.menu_home_folders), onClick = onFolders)
        MenuItem(stringResource(R.string.menu_settings), onClick = onSettings)
    }
}

/** Renaming an app: type a label, or go back to the app's own. */
@Composable
fun RenameCard(app: AppEntry, onDone: (String?) -> Unit, onCancel: () -> Unit) {
    val c = cardColors()
    val state = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        state.setTextAndSelectAll(app.label)
        focus.requestFocus()
        ready = true
    }
    Card {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp).width(260.dp)) {
            Text(stringResource(R.string.rename_title), style = TextStyle(color = c.dim, fontSize = 13.sp))
            Spacer(Modifier.height(8.dp))
            BasicTextField(
                state = state,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = TextStyle(color = c.text, fontSize = 20.sp, fontFamily = LocalStyle.current.font),
                cursorBrush = SolidColor(LocalStyle.current.accent),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(1.dp).background(c.dim.copy(alpha = 0.4f)))
        }
        MenuItem(stringResource(R.string.rename_save)) {
            if (ready) onDone(state.text.toString().trim().ifEmpty { null })
        }
        if (app.label != app.originalLabel) {
            MenuItem(stringResource(R.string.rename_reset, app.originalLabel)) { onDone(null) }
        }
        MenuItem(stringResource(R.string.rename_cancel), onClick = onCancel)
    }
}
