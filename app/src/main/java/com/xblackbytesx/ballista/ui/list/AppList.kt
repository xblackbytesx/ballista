package com.xblackbytesx.ballista.ui.list

import com.xblackbytesx.ballista.settings.WaveFocus
import com.xblackbytesx.ballista.notifications.AppNotices
import com.xblackbytesx.ballista.notifications.of
import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.Profile
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.ui.common.AppRow
import com.xblackbytesx.ballista.ui.theme.LocalStyle

/**
 * The full list with search on top. Rows carry stable keys and content
 * types so scrolling reuses compositions instead of creating them.
 * Search hides while the wave focuses a letter (decision 37).
 */
@Composable
fun AppList(
    /** Read here, not by the caller, so a wave letter change recomposes only the list. */
    model: () -> ListModel,
    query: TextFieldState,
    listState: LazyListState,
    hand: Hand,
    focus: FocusRequester,
    closeConnection: NestedScrollConnection,
    contentPadding: PaddingValues,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onMenu: (AppEntry, Rect?) -> Unit,
    onPrivateToggle: (Profile) -> Unit,
    onPrivateSettings: () -> Unit,
    onWebSearch: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
    /** Notification dots in the list; empty when dots are off. */
    notices: Map<String, AppNotices> = emptyMap(),
) {
    val style = LocalStyle.current
    val model = model()
    val edgePad = Modifier.padding(start = if (hand == Hand.LEFT) 56.dp else 28.dp, end = if (hand == Hand.LEFT) 28.dp else 56.dp)
    Column(modifier.fillMaxSize()) {
        // Faded, not removed: the field keeps its slot so the list does not move
        // when the wave lets go, and the letter stays where it was (decision 33).
        val searchAlpha by animateFloatAsState(if (model.focused) 0f else 1f, tween(120), label = "search")
        SearchField(
            query,
            focus,
            onGo,
            edgePad
                .padding(top = contentPadding.calculateTopPadding() + 12.dp)
                .graphicsLayer { alpha = searchAlpha },
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(closeConnection),
            contentPadding = PaddingValues(top = 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp),
            // A focused letter sits mid-screen, in thumb reach (decision 33); a letter
            // longer than the screen starts at the top as usual.
            verticalArrangement = if (model.focused && style.look.waveFocus == WaveFocus.CENTER) Arrangement.Center else Arrangement.Top,
        ) {
            items(model.rows, key = { it.key }, contentType = { it::class }) { row ->
                // New rows fade in when the wave changes letter or lets go. Fade-in only:
                // fade-out keeps the old letter's rows composed and placement animates every
                // row, which cost frames while sliding (decision 24).
                val item = Modifier.animateItem(fadeInSpec = tween(120), placementSpec = null, fadeOutSpec = null)
                when (row) {
                    is ListRow.Header -> Text(
                        row.letter.toString(),
                        style = style.small.copy(color = style.accent, fontSize = 13.sp),
                        textAlign = if (hand == Hand.LEFT) TextAlign.End else TextAlign.Start,
                        modifier = item.then(edgePad).fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                    )
                    is ListRow.App -> AppRow(
                        app = row.app,
                        hand = hand,
                        dim = row.app.hidden,
                        trailing = if (row.app.hidden) stringResource(R.string.list_hidden_mark) else null,
                        onClick = { onLaunch(row.app, it) },
                        onLongClick = { onMenu(row.app, it) },
                        modifier = item.then(edgePad),
                        notices = notices.of(row.app),
                    )
                    is ListRow.PrivateSpace -> PrivateHeader(row.profile, hand, onPrivateToggle, onPrivateSettings, edgePad)
                    is ListRow.WebSearch -> Row(
                        edgePad
                            .fillMaxWidth()
                            .clickable { onWebSearch(row.query) }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Search, null, tint = style.textDim)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.list_web_search, row.query), style = style.small, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(state: TextFieldState, focus: FocusRequester, onGo: () -> Unit, modifier: Modifier) {
    val style = LocalStyle.current
    BasicTextField(
        state = state,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focus),
        textStyle = style.label.copy(fontSize = 20.sp),
        cursorBrush = SolidColor(style.accent),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Go,
        ),
        onKeyboardAction = KeyboardActionHandler { onGo() },
        decorator = { inner ->
            Column {
                Box(Modifier.padding(vertical = 10.dp)) {
                    if (state.text.isEmpty()) {
                        Text(stringResource(R.string.list_search_hint), style = style.label.copy(fontSize = 20.sp, color = style.textDim))
                    }
                    inner()
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(style.textDim.copy(alpha = 0.3f)),
                )
            }
        },
    )
}

@Composable
private fun PrivateHeader(
    profile: Profile,
    hand: Hand,
    onToggle: (Profile) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier,
) {
    val style = LocalStyle.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 28.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (hand == Hand.LEFT) Arrangement.End else Arrangement.Start,
    ) {
        Text(
            stringResource(R.string.list_private_space),
            style = style.small.copy(color = style.accent),
            modifier = Modifier.clickable(onClick = onSettings).padding(vertical = 8.dp),
        )
        Spacer(Modifier.width(14.dp))
        Icon(
            if (profile.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
            contentDescription = stringResource(if (profile.locked) R.string.list_private_unlock else R.string.list_private_lock),
            tint = style.text,
            modifier = Modifier
                .clickable { onToggle(profile) }
                .padding(8.dp),
        )
    }
}
