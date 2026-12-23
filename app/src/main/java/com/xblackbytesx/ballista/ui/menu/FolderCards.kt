package com.xblackbytesx.ballista.ui.menu

import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.HomeItem
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.ui.common.AppIcon
import com.xblackbytesx.ballista.ui.common.BoundsHolder
import com.xblackbytesx.ballista.ui.theme.LocalStyle

/** Panel colors, matching the other menu cards. */
@Composable
private fun panelColors(): Triple<Color, Color, Color> {
    val style = LocalStyle.current
    return if (style.look.blackFolders) {
        Triple(Color.Black, Color(0xFFF7F7F5), Color(0xA0F7F7F5))
    } else if (style.darkText) {
        Triple(Color(0xFFF4F4F2), Color(0xFF15171A), Color(0xA015171A))
    } else {
        Triple(Color(0xFF1B1C20), Color(0xFFF7F7F5), Color(0xA0F7F7F5))
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val (panel, _, _) = panelColors()
    Column(
        Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(panel)
            .then(modifier)
            .padding(vertical = 8.dp),
        content = content,
    )
}

@Composable
private fun Header(text: String) {
    val (_, _, dim) = panelColors()
    Text(
        text,
        style = TextStyle(color = dim, fontSize = 13.sp, fontFamily = LocalStyle.current.font),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        maxLines = 1,
    )
}

@Composable
private fun Item(text: String, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val (_, ink, _) = panelColors()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = TextStyle(color = ink, fontSize = 16.sp, fontFamily = LocalStyle.current.font),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

/**
 * A folder, open (decision 19): its apps with icons, the cover first and
 * marked. Tap opens, long press gives the app's own menu.
 */
@Composable
fun FolderPanel(
    group: HomeItem.Group,
    onLaunch: (AppEntry, Rect?) -> Unit,
    onMenu: (AppEntry, Rect?) -> Unit,
    onEdit: () -> Unit,
) {
    val (_, ink, dim) = panelColors()
    val style = LocalStyle.current
    val apps = remember(group) { listOfNotNull(group.cover) + group.apps.filterNot { it.id == group.cover?.id } }
    Panel {
        Header(group.folder.name)
        // Only the apps scroll; the name and Edit stay in view, also on a short screen.
        Column(Modifier.weight(1f, fill = false).heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
            for (app in apps) {
                val holder = remember { BoundsHolder() }
                val quiet = remember { MutableInteractionSource() }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .onPlaced { holder.coords = it }
                        .combinedClickable(
                            interactionSource = quiet,
                            indication = null,
                            hapticFeedbackEnabled = false,
                            onClick = { onLaunch(app, holder.rect()) },
                            onLongClick = { onMenu(app, holder.rect()) },
                        )
                        .padding(horizontal = 20.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app, size = 30.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        app.label,
                        style = TextStyle(color = ink, fontSize = 18.sp, fontFamily = style.font),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (app.id == group.cover?.id) {
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.folder_cover_mark), style = TextStyle(color = style.accent, fontSize = 12.sp))
                    }
                }
            }
            if (apps.isEmpty()) {
                Text(
                    stringResource(R.string.folder_empty),
                    style = TextStyle(color = dim, fontSize = 15.sp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
        Box(Modifier.padding(vertical = 4.dp, horizontal = 20.dp).fillMaxWidth().height(1.dp).background(dim.copy(alpha = 0.25f)))
        Item(stringResource(R.string.folder_edit), onClick = onEdit)
    }
}

/** Long press on a folder. */
@Composable
fun FolderMenu(group: HomeItem.Group, onOpen: () -> Unit, onEdit: () -> Unit) {
    Panel {
        Header(group.folder.name)
        Item(stringResource(R.string.folder_open), onClick = onOpen)
        Item(stringResource(R.string.folder_edit), onClick = onEdit)
    }
}

/** "Folders…" from an app's menu: tick the folders it belongs in. */
@Composable
fun FolderPick(app: AppEntry, folders: List<Folder>, onToggle: (Folder) -> Unit, onManage: () -> Unit) {
    val style = LocalStyle.current
    Panel(Modifier.verticalScroll(rememberScrollState())) {
        Header(app.label)
        for (f in folders) {
            Item(f.name, trailing = {
                if (app.id in f.apps) Icon(Icons.Outlined.Check, contentDescription = null, tint = style.accent, modifier = Modifier.size(20.dp))
            }) { onToggle(f) }
        }
        if (folders.isEmpty()) Header(stringResource(R.string.folder_none_yet))
        Item(stringResource(R.string.folder_manage), onClick = onManage)
    }
}
