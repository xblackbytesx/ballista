package com.xblackbytesx.ballista.ui.settings

import androidx.compose.ui.res.stringArrayResource
import androidx.compose.runtime.CompositionLocalProvider
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.ui.home.Clock
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.settings.Theme
import com.xblackbytesx.ballista.system.WallpaperTone
import com.xblackbytesx.ballista.ui.theme.resolveStyle
import java.util.UUID

/**
 * Themes (decision 7): tap one to apply it; save the current look as your
 * own; export any theme as a file and import one someone shared.
 */
@Composable
fun ThemesPage(settings: Settings, host: SettingsHost, tone: WallpaperTone, onBack: () -> Unit) {
    var naming by remember { mutableStateOf(false) }
    val active = settings.activeTheme()
    // The page sits on the real wallpaper (decision 29): the heading and buttons on
    // a panel so they read on any picture, the cards open onto the wallpaper itself.
    Page(stringResource(R.string.page_themes), onBack, titleOnPanel = true) {
        item(key = "intro") {
            Column(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f))
                    .padding(vertical = 8.dp),
            ) {
                Note(stringResource(R.string.themes_intro))
                if (active == null) Note(stringResource(R.string.themes_modified))
                Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    OutlinedButton(onClick = { naming = true }) { Text(stringResource(R.string.themes_save_current)) }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = host::importTheme) { Text(stringResource(R.string.themes_import)) }
                }
            }
        }
        items(settings.allThemes(), key = { it.id }) { theme ->
            ThemeCard(
                theme = theme,
                tone = tone,
                selected = active?.id == theme.id,
                onApply = {
                    host.haptic(Haptic.TOGGLE_ON)
                    host.update { it.copy(look = theme.look, themeId = theme.id) }
                },
                onExport = { host.exportTheme(theme) },
                onDelete = if (theme.builtIn) null else {
                    { host.update { s -> s.copy(customThemes = s.customThemes.filterNot { it.id == theme.id }) } }
                },
            )
        }
    }
    if (naming) {
        NameDialog(
            onDone = { name ->
                naming = false
                val theme = Theme(id = "custom-" + UUID.randomUUID(), name = name, look = settings.look)
                host.update { it.copy(customThemes = it.customThemes + theme, themeId = theme.id) }
            },
            onCancel = { naming = false },
        )
    }
}

@Composable
private fun ThemeCard(theme: Theme, tone: WallpaperTone, selected: Boolean, onApply: () -> Unit, onExport: () -> Unit, onDelete: (() -> Unit)?) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val style = remember(theme.look, tone) { resolveStyle(context, theme.look, tone, density) }
    // The real clock of the theme, smaller, for the preview.
    val small = remember(style) {
        style.copy(
            clock = style.clock.copy(fontSize = style.clock.fontSize * 0.55f),
            small = style.small.copy(fontSize = style.small.fontSize * 0.85f),
        )
    }
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = onApply),
    ) {
        // A small home screen in the theme's own clock and type, over the real
        // wallpaper behind the card, dimmed as the theme dims home.
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = theme.look.homeDim))
                .padding(20.dp),
        ) {
            CompositionLocalProvider(LocalStyle provides small) {
                Clock(PREVIEW_TIME, Hand.RIGHT, onClockClick = onApply, onDateClick = onApply)
            }
            Spacer(Modifier.height(12.dp))
            for (label in stringArrayResource(R.array.themes_preview_apps)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    if (theme.look.showIcons) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(style.accent))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(label, style = style.label.copy(fontSize = style.label.fontSize * 0.7f))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(theme.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (selected) Text(stringResource(R.string.themes_active), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
            TextButton(onClick = onExport) { Text(stringResource(R.string.themes_export)) }
            if (onDelete != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.themes_delete)) }
        }
    }
}

@Composable
private fun NameDialog(onDone: (String) -> Unit, onCancel: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.themes_name_title)) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { onDone(name.trim()) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.rename_save)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.rename_cancel)) } },
    )
}

/** 09:41 today, the time every preview shows. */
private val PREVIEW_TIME: Long = java.time.LocalDate.now().atTime(9, 41).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
