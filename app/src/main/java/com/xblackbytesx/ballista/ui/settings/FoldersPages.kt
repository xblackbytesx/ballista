package com.xblackbytesx.ballista.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.HomeItems
import com.xblackbytesx.ballista.apps.Suggestion
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.settings.FolderLabel
import com.xblackbytesx.ballista.settings.Settings
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun suggestionName(s: Suggestion) = stringResource(
    when (s) {
        Suggestion.COMMUNICATION -> R.string.suggest_communication
        Suggestion.BROWSERS -> R.string.suggest_browsers
        Suggestion.ENTERTAINMENT -> R.string.suggest_entertainment
        Suggestion.TOOLS -> R.string.suggest_tools
    },
)

/**
 * Folders (decision 20): the suggestions the owner can pick from (none is
 * created unasked), a blank new folder, and every existing folder.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoldersPage(settings: Settings, catalog: AppCatalog, host: SettingsHost, onBack: () -> Unit, onOpen: (String) -> Unit) {
    var naming by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val existing = settings.folders.map { it.name.lowercase() }.toSet()
    val names = Suggestion.entries.associateWith { suggestionName(it) }
    val offered = Suggestion.entries.filter { names.getValue(it).lowercase() !in existing }
    Page(stringResource(R.string.page_folders), onBack) {
        item { Note(stringResource(R.string.folders_intro)) }
        if (offered.isNotEmpty()) {
            item { Section(stringResource(R.string.folders_suggested)) }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    for (s in offered) {
                        val name = names.getValue(s)
                        AssistChip(
                            onClick = {
                                scope.launch {
                                    val folder = host.suggestFolder(s, name)
                                    host.haptic(Haptic.TOGGLE_ON)
                                    host.update { HomeItems.addFolder(it, folder) }
                                }
                            },
                            label = { Text(name) },
                            leadingIcon = { Icon(Icons.Outlined.Add, null, Modifier.padding(0.dp), tint = AssistChipDefaults.assistChipColors().leadingIconContentColor) },
                        )
                    }
                }
            }
            item { Note(stringResource(R.string.folders_suggested_note)) }
        }
        item {
            OutlinedButton(onClick = { naming = true }, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.folders_new))
            }
        }
        if (settings.folders.isNotEmpty()) item { Section(stringResource(R.string.folders_yours)) }
        items(settings.folders, key = { it.id }) { f ->
            val n = f.apps.count { catalog.find(it) != null }
            val cover = f.cover?.let(catalog::find)?.label
            val summary = pluralStringResource(R.plurals.folder_apps, n, n) +
                (cover?.let { " · " + stringResource(R.string.folder_cover_summary, it) } ?: "")
            NavRow(f.name, summary, Icons.Outlined.Folder) { onOpen(f.id) }
        }
    }
    if (naming) {
        TextDialog(stringResource(R.string.folders_new), "", onDone = { name ->
            naming = false
            val folder = Folder(id = UUID.randomUUID().toString(), name = name)
            host.update { HomeItems.addFolder(it, folder) }
            onOpen(folder.id)
        }, onCancel = { naming = false })
    }
}

/** One folder: its name, which name home shows, the cover, and its apps. */
@Composable
fun FolderPage(
    settings: Settings,
    catalog: AppCatalog,
    folderId: String,
    host: SettingsHost,
    iconFor: @Composable (AppEntry) -> ImageBitmap?,
    onBack: () -> Unit,
) {
    val folder = settings.folders.firstOrNull { it.id == folderId }
    if (folder == null) {
        Page(stringResource(R.string.page_folders), onBack) { item { Note(stringResource(R.string.folder_gone)) } }
        return
    }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val members = folder.apps.mapNotNull(catalog::find)
    val others = catalog.visible.filterNot { it.id in folder.apps }
    fun change(t: (Folder) -> Folder) = host.update { HomeItems.updateFolder(it, folderId, t) }

    Page(folder.name, onBack) {
        item {
            Row(Modifier.padding(horizontal = 16.dp)) {
                TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.menu_rename)) }
                TextButton(onClick = { deleting = true }) { Text(stringResource(R.string.folder_delete)) }
            }
        }
        item {
            ChoiceRow(stringResource(R.string.folder_label), FolderLabel.entries, folder.label, {
                stringResource(if (it == FolderLabel.FOLDER) R.string.folder_label_folder else R.string.folder_label_cover)
            }) { v -> change { it.copy(label = v) } }
        }
        item { Section(stringResource(R.string.folder_cover)) }
        item { Note(stringResource(R.string.folder_cover_intro)) }
        item { CoverRow(stringResource(R.string.folder_no_cover), folder.cover == null) { change { it.copy(cover = null) } } }
        items(members, key = { "cover" + it.id }) { app ->
            CoverRow(app.label, folder.cover == app.id) {
                host.haptic(Haptic.TOGGLE_ON)
                change { it.copy(cover = app.id) }
            }
        }
        item { Section(stringResource(R.string.folder_apps_in)) }
        if (members.isEmpty()) item { Note(stringResource(R.string.folder_empty)) }
        items(members, key = { "in" + it.id }) { app ->
            AppPickRow(app, iconFor, stringResource(R.string.folder_remove_app)) {
                host.haptic(Haptic.TOGGLE_OFF)
                host.update { HomeItems.toggleMember(it, folderId, app.id) }
            }
        }
        item { Section(stringResource(R.string.folder_add_apps)) }
        items(others, key = { "add" + it.id }) { app ->
            AppPickRow(app, iconFor, stringResource(R.string.favorites_add_one)) {
                host.haptic(Haptic.TOGGLE_ON)
                host.update { HomeItems.toggleMember(it, folderId, app.id) }
            }
        }
    }
    if (renaming) {
        TextDialog(stringResource(R.string.menu_rename), folder.name, onDone = { name ->
            renaming = false
            change { it.copy(name = name) }
        }, onCancel = { renaming = false })
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.folder_delete_title, folder.name)) },
            text = { Text(stringResource(R.string.folder_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    host.update { HomeItems.deleteFolder(it, folderId) }
                    onBack()
                }) { Text(stringResource(R.string.folder_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.rename_cancel)) } },
        )
    }
}

@Composable
private fun CoverRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
fun TextDialog(title: String, initial: String, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it.take(40) }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { onDone(text.trim()) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.rename_save)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.rename_cancel)) } },
    )
}
