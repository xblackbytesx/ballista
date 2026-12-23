package com.xblackbytesx.ballista.ui.settings

import com.xblackbytesx.ballista.settings.SettingsCodec
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.Icons
import com.xblackbytesx.ballista.settings.MonoColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.xblackbytesx.ballista.calendar.CalendarSource
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.icons.IconPackInfo
import com.xblackbytesx.ballista.settings.AccentSource
import com.xblackbytesx.ballista.settings.ClockStyle
import com.xblackbytesx.ballista.settings.ClockPlacement
import com.xblackbytesx.ballista.settings.WaveFocus
import com.xblackbytesx.ballista.settings.FontChoice
import com.xblackbytesx.ballista.settings.GestureAction
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.settings.HapticEngine
import com.xblackbytesx.ballista.settings.IconShape
import com.xblackbytesx.ballista.settings.Look
import com.xblackbytesx.ballista.settings.SearchSettings
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.settings.TextTone
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun SettingsHost.look(transform: (Look) -> Look) = update { it.copy(look = transform(it.look)) }

private fun pct(v: Float) = "${(v * 100).roundToInt()} %"

@Composable
fun LookPage(settings: Settings, host: SettingsHost, onBack: () -> Unit) {
    val l = settings.look
    Page(stringResource(R.string.page_look), onBack) {
        item { Section(stringResource(R.string.look_type)) }
        item {
            ChoiceRow(stringResource(R.string.look_font), FontChoice.entries, l.font, { fontName(it) }) { v -> host.look { it.copy(font = v) } }
        }
        item { SliderRow(stringResource(R.string.look_label_size), l.labelSize, 14f..36f, 21, { "${it.roundToInt()} sp" }) { v -> host.look { it.copy(labelSize = v.roundToInt().toFloat()) } } }
        item { SliderRow(stringResource(R.string.look_label_weight), l.labelWeight.toFloat(), 100f..900f, 7, { "${it.roundToInt()}" }) { v -> host.look { it.copy(labelWeight = v.roundToInt()) } } }
        item { SliderRow(stringResource(R.string.look_row_spacing), l.rowSpacing, 0f..24f, 23, { "${it.roundToInt()} dp" }) { v -> host.look { it.copy(rowSpacing = v.roundToInt().toFloat()) } } }

        item { Section(stringResource(R.string.look_clock)) }
        item {
            ChoiceRow(stringResource(R.string.look_clock_style), ClockStyle.entries, l.clock, { clockName(it) }) { v -> host.look { it.copy(clock = v) } }
        }
        item {
            ChoiceRow(stringResource(R.string.look_clock_place), ClockPlacement.entries, l.clockPlacement, {
                stringResource(if (it == ClockPlacement.ABOVE_APPS) R.string.clock_place_above else R.string.clock_place_top)
            }) { v -> host.look { it.copy(clockPlacement = v) } }
        }
        item { SliderRow(stringResource(R.string.look_clock_size), l.clockScale, 0.5f..2f, 14, { pct(it) }) { v -> host.look { it.copy(clockScale = (v * 10).roundToInt() / 10f) } } }
        item { SliderRow(stringResource(R.string.look_clock_weight), l.clockWeight.toFloat(), 100f..900f, 7, { "${it.roundToInt()}" }) { v -> host.look { it.copy(clockWeight = v.roundToInt()) } } }
        item { SwitchRow(stringResource(R.string.look_show_date), l.showDate) { v -> host.look { it.copy(showDate = v) } } }

        item { Section(stringResource(R.string.look_color)) }
        item {
            ChoiceRow(stringResource(R.string.look_text), TextTone.entries, l.text, { toneName(it) }) { v -> host.look { it.copy(text = v) } }
        }
        item {
            ChoiceRow(stringResource(R.string.look_accent), AccentSource.entries, l.accent, { accentName(it) }) { v -> host.look { it.copy(accent = v) } }
        }
        if (l.accent == AccentSource.CUSTOM) {
            item {
                SwatchRow(stringResource(R.string.look_accent_color), ACCENTS, l.accentColor) { v -> host.look { it.copy(accentColor = v) } }
            }
        }
        item { SliderRow(stringResource(R.string.look_home_dim), l.homeDim, 0f..0.9f, 17, { pct(it) }) { v -> host.look { it.copy(homeDim = v) } } }
        item { Section(stringResource(R.string.look_true_black)) }
        item { Note(stringResource(R.string.look_true_black_summary)) }
        item { SwitchRow(stringResource(R.string.look_black_menus), l.blackMenus) { v -> host.look { it.copy(blackMenus = v) } } }
        item { SwitchRow(stringResource(R.string.look_black_folders), l.blackFolders) { v -> host.look { it.copy(blackFolders = v) } } }
        item { SwitchRow(stringResource(R.string.look_black_settings), l.blackSettings) { v -> host.look { it.copy(blackSettings = v) } } }
        item { Section(stringResource(R.string.look_list)) }
        item { SliderRow(stringResource(R.string.look_list_dim), l.listDim, 0f..1f, 19, { pct(it) }, summary = stringResource(R.string.look_list_dim_summary)) { v -> host.look { it.copy(listDim = v) } } }
        item {
            SwitchRow(stringResource(R.string.look_blur), l.listBlur, stringResource(R.string.look_blur_summary)) { v -> host.look { it.copy(listBlur = v) } }
        }

        item { Section(stringResource(R.string.look_layout)) }
        item {
            ChoiceRow(stringResource(R.string.look_hand), Hand.entries, l.hand, { handName(it) }) { v -> host.look { it.copy(hand = v) } }
        }
        item {
            SliderRow(stringResource(R.string.look_wave_position), l.wavePosition, 0f..1f, 19, { pct(it) }) { v ->
                host.look { it.copy(wavePosition = (v * 20).roundToInt() / 20f) }
            }
        }
        item {
            ChoiceRow(stringResource(R.string.look_wave_focus), WaveFocus.entries, l.waveFocus, {
                stringResource(if (it == WaveFocus.CENTER) R.string.look_wave_focus_center else R.string.look_wave_focus_top)
            }) { v -> host.look { it.copy(waveFocus = v) } }
        }
        item { SliderRow(stringResource(R.string.look_wave_idle), l.waveIdleAlpha, 0f..1f, 19, { pct(it) }) { v -> host.look { it.copy(waveIdleAlpha = v) } } }
    }
}

@Composable
fun IconsPage(settings: Settings, host: SettingsHost, onBack: () -> Unit) {
    val l = settings.look
    val packs by produceState<List<IconPackInfo>?>(null) { value = host.iconPacks() }
    Page(stringResource(R.string.page_icons), onBack) {
        item { SwitchRow(stringResource(R.string.icons_show), l.showIcons) { v -> host.look { it.copy(showIcons = v) } } }
        if (l.showIcons) {
            item { SliderRow(stringResource(R.string.icons_size), l.iconSize, 20f..56f, 17, { "${it.roundToInt()} dp" }) { v -> host.look { it.copy(iconSize = v.roundToInt().toFloat()) } } }
            item {
                ChoiceRow(stringResource(R.string.icons_shape), IconShape.entries, l.iconShape, { shapeName(it) }) { v -> host.look { it.copy(iconShape = v) } }
            }
            item { Section(stringResource(R.string.icons_mono)) }
            item {
                SwitchRow(stringResource(R.string.icons_themed), l.themedIcons, stringResource(R.string.icons_themed_summary)) { v -> host.look { it.copy(themedIcons = v) } }
            }
            if (l.themedIcons) {
                item {
                    ChoiceRow(stringResource(R.string.icons_mono_color), MonoColor.entries, l.monoColor, {
                        stringResource(if (it == MonoColor.ACCENT) R.string.icons_mono_accent else R.string.icons_mono_plain)
                    }) { v -> host.look { it.copy(monoColor = v) } }
                }
                item { SwitchRow(stringResource(R.string.icons_mono_plate), l.monoPlate, stringResource(R.string.icons_mono_plate_summary)) { v -> host.look { it.copy(monoPlate = v) } } }
                if (l.monoPlate) {
                    item { SwitchRow(stringResource(R.string.icons_mono_black_plate), l.monoBlackPlate) { v -> host.look { it.copy(monoBlackPlate = v) } } }
                }
                item { SwitchRow(stringResource(R.string.icons_mono_generate), l.monoGenerate, stringResource(R.string.icons_mono_generate_summary)) { v -> host.look { it.copy(monoGenerate = v) } } }
            }
            item { Section(stringResource(R.string.icons_pack)) }
            item {
                PackRow(stringResource(R.string.icons_pack_none), l.iconPack == null) { host.look { it.copy(iconPack = null) } }
            }
            val list = packs
            if (list == null) {
                item { Note(stringResource(R.string.loading)) }
            } else if (list.isEmpty()) {
                item { Note(stringResource(R.string.icons_pack_empty)) }
            } else {
                items(list, key = { it.pkg }) { p ->
                    PackRow(p.label, l.iconPack == p.pkg) { host.look { it.copy(iconPack = p.pkg) } }
                }
            }
            if (l.iconPack != null && list != null && list.none { it.pkg == l.iconPack }) {
                item { Note(stringResource(R.string.icons_pack_missing, l.iconPack)) }
            }
        }
    }
}

@Composable
private fun PackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
fun HomePage(settings: Settings, catalog: AppCatalog, host: SettingsHost, onBack: () -> Unit, onFavorites: () -> Unit, onFolders: () -> Unit) {
    val h = settings.home
    var permission by remember { mutableStateOf(host.hasCalendarPermission()) }
    val calendars by produceState<List<CalendarSource>>(emptyList(), permission, h.agenda) {
        value = if (permission && h.agenda) host.calendars() else emptyList()
    }
    Page(stringResource(R.string.page_home), onBack) {
        item {
            val n = settings.favorites.count { catalog.find(it) != null }
            NavRow(stringResource(R.string.home_favorites), stringResource(R.string.home_favorites_summary, n), onClick = onFavorites)
        }
        item {
            val n = settings.folders.size
            NavRow(stringResource(R.string.page_folders), pluralStringResource(R.plurals.folder_count, n, n), onClick = onFolders)
        }
        item {
            // Freeform, like dragging it on home (Move apps in the long-press menu).
            SliderRow(stringResource(R.string.home_position), h.favoritesBias, 0f..1f, 0, { positionName(it) }) { v ->
                host.update { it.copy(home = it.home.copy(favoritesBias = v)) }
            }
        }
        item {
            SwitchRow(stringResource(R.string.home_status_bar), h.hideStatusBar, stringResource(R.string.home_status_bar_summary)) { on ->
                host.update { it.copy(home = it.home.copy(hideStatusBar = on)) }
            }
        }
        item { Section(stringResource(R.string.home_notifications)) }
        if (!host.hasNotificationAccess()) {
            item {
                Note(stringResource(R.string.home_notifications_access_note))
                Button(onClick = host::requestNotificationAccess, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
                    Text(stringResource(R.string.home_notifications_access))
                }
            }
        }
        item {
            SwitchRow(stringResource(R.string.home_notification_dots), h.notificationDots, stringResource(R.string.home_notification_dots_summary)) { on ->
                host.update { it.copy(home = it.home.copy(notificationDots = on)) }
            }
        }
        item {
            SwitchRow(stringResource(R.string.home_notification_previews), h.notificationPreviews, stringResource(R.string.home_notification_previews_summary)) { on ->
                host.update { it.copy(home = it.home.copy(notificationPreviews = on)) }
            }
        }
        item { Section(stringResource(R.string.home_agenda)) }
        item {
            SwitchRow(stringResource(R.string.home_agenda_show), h.agenda && permission, stringResource(R.string.home_agenda_summary)) { on ->
                if (on && !permission) {
                    host.requestCalendarPermission { granted ->
                        permission = granted
                        if (granted) host.update { it.copy(home = it.home.copy(agenda = true)) }
                    }
                } else {
                    host.update { it.copy(home = it.home.copy(agenda = on)) }
                }
            }
        }
        if (h.agenda && permission) {
            item {
                SliderRow(stringResource(R.string.home_agenda_days), h.agendaDays.toFloat(), 1f..7f, 5, { daysName(it.roundToInt()) }) { v ->
                    host.update { it.copy(home = it.home.copy(agendaDays = v.roundToInt())) }
                }
            }
            item {
                SliderRow(stringResource(R.string.home_agenda_max), h.agendaMax.toFloat(), 1f..6f, 4, { "${it.roundToInt()}" }) { v ->
                    host.update { it.copy(home = it.home.copy(agendaMax = v.roundToInt())) }
                }
            }
            if (calendars.isNotEmpty()) item { Section(stringResource(R.string.home_calendars)) }
            items(calendars, key = { "cal${it.id}" }) { c ->
                SwitchRow(c.name, c.id !in h.agendaHiddenCalendars, c.account) { on ->
                    host.update {
                        val hidden = it.home.agendaHiddenCalendars
                        it.copy(home = it.home.copy(agendaHiddenCalendars = if (on) hidden - c.id else hidden + c.id))
                    }
                }
            }
        }
    }
}

/**
 * Favorites in order: long-press a row and drag it, or use the arrows;
 * add any app from the list below.
 */
@Composable
fun FavoritesPage(
    settings: Settings,
    catalog: AppCatalog,
    host: SettingsHost,
    iconFor: @Composable (AppEntry) -> ImageBitmap?,
    onBack: () -> Unit,
) {
    val favorites = remember(settings.favorites, settings.folders, catalog) { HomeItems.resolve(settings, catalog) }
    val others = remember(settings.favorites, catalog) {
        val onHome = settings.favorites.toSet()
        catalog.visible.filterNot { it.id in onHome }
    }
    Page(stringResource(R.string.home_favorites), onBack) {
        item { Note(stringResource(R.string.favorites_intro)) }
        item(key = "reorder") {
            ReorderableFavorites(favorites, iconFor, host)
        }
        item { Section(stringResource(R.string.favorites_add)) }
        items(others, key = { "add" + it.id }) { app ->
            AppPickRow(app, iconFor, stringResource(R.string.favorites_add_one)) {
                host.haptic(Haptic.TOGGLE_ON)
                host.update { it.copy(favorites = it.favorites + app.id) }
            }
        }
    }
}

@Composable
fun AppPickRow(app: AppEntry, iconFor: @Composable (AppEntry) -> ImageBitmap?, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        iconFor(app)?.let { Image(it, null, Modifier.size(32.dp)) } ?: Spacer(Modifier.size(32.dp))
        Spacer(Modifier.width(16.dp))
        Text(app.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1)
        TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun SearchGesturesPage(settings: Settings, host: SettingsHost, onBack: () -> Unit) {
    val s = settings.search
    val g = settings.gestures
    var url by remember(s.webUrl) { mutableStateOf(s.webUrl) }
    Page(stringResource(R.string.page_search), onBack) {
        item { Section(stringResource(R.string.gestures)) }
        item {
            ChoiceRow(stringResource(R.string.gesture_up), UP_ACTIONS, g.swipeUp, { gestureName(it) }) { v ->
                host.update { it.copy(gestures = it.gestures.copy(swipeUp = v)) }
            }
        }
        item {
            ChoiceRow(stringResource(R.string.gesture_down), DOWN_ACTIONS, g.swipeDown, { gestureName(it) }) { v ->
                host.update { it.copy(gestures = it.gestures.copy(swipeDown = v)) }
            }
        }
        item {
            ChoiceRow(stringResource(R.string.gesture_double_tap), DOWN_ACTIONS, g.doubleTap, { gestureName(it) }) { v ->
                host.update { it.copy(gestures = it.gestures.copy(doubleTap = v)) }
            }
        }
        item { Note(stringResource(R.string.gesture_wave_note)) }
        item { Section(stringResource(R.string.search)) }
        item {
            SwitchRow(stringResource(R.string.search_keyboard), s.autoKeyboard) { v -> host.update { it.copy(search = it.search.copy(autoKeyboard = v)) } }
        }
        item {
            SwitchRow(stringResource(R.string.search_auto_launch), s.autoLaunch, stringResource(R.string.search_auto_launch_summary)) { v ->
                host.update { it.copy(search = it.search.copy(autoLaunch = v)) }
            }
        }
        item {
            SwitchRow(stringResource(R.string.search_hidden), s.includeHidden, stringResource(R.string.search_hidden_summary)) { v ->
                host.update { it.copy(search = it.search.copy(includeHidden = v)) }
            }
        }
        item {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(stringResource(R.string.search_web_url)) },
                supportingText = { Text(stringResource(R.string.search_web_url_help)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            )
            OutlinedButton(
                onClick = { host.update { it.copy(search = it.search.copy(webUrl = url.trim())) } },
                enabled = SearchSettings.isWebUrl(url.trim()) && url.trim() != s.webUrl,
                modifier = Modifier.padding(horizontal = 24.dp),
            ) { Text(stringResource(R.string.rename_save)) }
        }
    }
}

@Composable
fun HapticsPage(settings: Settings, host: SettingsHost, onBack: () -> Unit) {
    val h = settings.haptics
    val scope = rememberCoroutineScope()
    Page(stringResource(R.string.page_haptics), onBack) {
        item { SwitchRow(stringResource(R.string.haptics_on), h.enabled) { v -> host.update { it.copy(haptics = it.haptics.copy(enabled = v)) } } }
        if (h.enabled) {
            item {
                SliderRow(stringResource(R.string.haptics_strength), h.strength, 0.1f..1f, 8, { pct(it) }) { v ->
                    host.update { it.copy(haptics = it.haptics.copy(strength = v)) }
                    host.haptic(Haptic.DROP)
                }
            }
            item {
                ChoiceRow(stringResource(R.string.haptics_engine), HapticEngine.entries, h.engine, { engineName(it) }) { v ->
                    host.update { it.copy(haptics = it.haptics.copy(engine = v)) }
                }
            }
            item { Note(stringResource(R.string.haptics_engine_note)) }
            item { Section(stringResource(R.string.haptics_try)) }
            item {
                Row(Modifier.padding(horizontal = 24.dp)) {
                    OutlinedButton(onClick = {
                        scope.launch {
                            repeat(8) {
                                host.haptic(Haptic.LETTER)
                                delay(55)
                            }
                        }
                    }) { Text(stringResource(R.string.haptics_try_wave)) }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { host.haptic(Haptic.LONG_PRESS) }) { Text(stringResource(R.string.haptics_try_press)) }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { host.haptic(Haptic.THRESHOLD) }) { Text(stringResource(R.string.haptics_try_swipe)) }
                }
            }
        }
    }
}

/** Hidden apps (decision 9): everything hidden, each one a tap from coming back. */
@Composable
fun HiddenPage(
    settings: Settings,
    catalog: AppCatalog,
    host: SettingsHost,
    iconFor: @Composable (AppEntry) -> ImageBitmap?,
    onBack: () -> Unit,
) {
    val hidden = (catalog.apps + catalog.privateApps).filter { it.hidden }
    Page(stringResource(R.string.page_hidden), onBack) {
        item { Note(stringResource(R.string.hidden_intro)) }
        if (hidden.isEmpty()) item { Note(stringResource(R.string.hidden_empty)) }
        items(hidden, key = { it.id }) { app ->
            AppPickRow(app, iconFor, stringResource(R.string.menu_unhide)) {
                host.haptic(Haptic.TOGGLE_ON)
                host.update { it.copy(hidden = it.hidden - app.id) }
            }
        }
        // Keys of apps that are gone (uninstalled, or in a locked Private Space).
        val gone = settings.hidden.count { catalog.find(it) == null }
        if (gone > 0) item { Note(pluralStringResource(R.plurals.hidden_gone, gone, gone)) }
    }
}

/** Settings to and from a file (decision 35). */
@Composable
fun BackupPage(host: SettingsHost, onBack: () -> Unit) {
    Page(stringResource(R.string.page_backup), onBack) {
        item { Note(stringResource(R.string.backup_note)) }
        item { NavRow(stringResource(R.string.backup_export), stringResource(R.string.backup_export_summary), Icons.Outlined.FileUpload, host::exportSettings) }
        item { NavRow(stringResource(R.string.backup_import), stringResource(R.string.backup_import_summary), Icons.Outlined.FileDownload, host::importSettings) }
    }
}

/** What a picked settings file holds; nothing is replaced before Replace. */
@Composable
fun RestoreDialog(r: SettingsCodec.Restore, host: SettingsHost) {
    AlertDialog(
        onDismissRequest = host::cancelRestore,
        title = { Text(stringResource(R.string.backup_restore_title)) },
        text = {
            Text(
                stringResource(
                    R.string.backup_restore_text,
                    r.fromVersion ?: "?",
                    pluralStringResource(R.plurals.backup_home_items, r.homeItems, r.homeItems),
                    pluralStringResource(R.plurals.backup_folders, r.folders, r.folders),
                    pluralStringResource(R.plurals.backup_hidden, r.hidden, r.hidden),
                    pluralStringResource(R.plurals.backup_themes, r.themes, r.themes),
                ),
            )
        },
        confirmButton = { TextButton(onClick = host::confirmRestore) { Text(stringResource(R.string.backup_restore_confirm)) } },
        dismissButton = { TextButton(onClick = host::cancelRestore) { Text(stringResource(R.string.rename_cancel)) } },
    )
}

@Composable
fun AboutPage(host: SettingsHost, onBack: () -> Unit) {
    Page(stringResource(R.string.page_about), onBack) {
        item { Note(stringResource(R.string.about_text, host.versionName)) }
        item {
            NavRow(stringResource(R.string.about_source), SOURCE_URL) { host.openUrl(SOURCE_URL) }
        }
        item {
            NavRow(stringResource(R.string.about_license), "AGPL-3.0-or-later") { host.openUrl("$SOURCE_URL/blob/master/LICENSE") }
        }
    }
}

const val SOURCE_URL = "https://github.com/xblackbytesx/ballista"

private val UP_ACTIONS = listOf(GestureAction.SEARCH, GestureAction.APP_LIST, GestureAction.NOTIFICATIONS, GestureAction.NONE)
private val DOWN_ACTIONS = listOf(GestureAction.NOTIFICATIONS, GestureAction.SEARCH, GestureAction.APP_LIST, GestureAction.SETTINGS, GestureAction.NONE)

private val ACCENTS = listOf(
    0xFF8AB4F8, 0xFF7CE38B, 0xFFF6C177, 0xFFFF8A80, 0xFFC58AF9, 0xFF78D9EC, 0xFFF48FB1, 0xFFE6E1D3,
)

@Composable private fun fontName(f: FontChoice) = stringResource(
    when (f) {
        FontChoice.SANS -> R.string.font_sans
        FontChoice.CONDENSED -> R.string.font_condensed
        FontChoice.SERIF -> R.string.font_serif
        FontChoice.MONO -> R.string.font_mono
        FontChoice.SMALLCAPS -> R.string.font_smallcaps
    },
)

@Composable private fun clockName(c: ClockStyle) = stringResource(
    when (c) {
        ClockStyle.LARGE -> R.string.clock_large
        ClockStyle.STACKED -> R.string.clock_stacked
        ClockStyle.SMALL -> R.string.clock_small
        ClockStyle.DUO -> R.string.clock_duo
        ClockStyle.OUTLINE -> R.string.clock_outline
        ClockStyle.SEGMENT -> R.string.clock_segment
        ClockStyle.ANALOG -> R.string.clock_analog
        ClockStyle.WORDS -> R.string.clock_words
        ClockStyle.HIDDEN -> R.string.clock_hidden
    },
)

@Composable private fun toneName(t: TextTone) = stringResource(
    when (t) {
        TextTone.AUTO -> R.string.tone_auto
        TextTone.LIGHT -> R.string.tone_light
        TextTone.DARK -> R.string.tone_dark
    },
)

@Composable private fun accentName(a: AccentSource) = stringResource(
    when (a) {
        AccentSource.WALLPAPER_COLOR -> R.string.accent_wallpaper_color
        AccentSource.WALLPAPER -> R.string.accent_wallpaper
        AccentSource.CUSTOM -> R.string.accent_custom
        AccentSource.MONO -> R.string.accent_mono
    },
)

@Composable private fun handName(h: Hand) = stringResource(if (h == Hand.RIGHT) R.string.hand_right else R.string.hand_left)

@Composable private fun shapeName(s: IconShape) = stringResource(
    when (s) {
        IconShape.SYSTEM -> R.string.shape_system
        IconShape.CIRCLE -> R.string.shape_circle
        IconShape.SQUIRCLE -> R.string.shape_squircle
        IconShape.ROUNDED -> R.string.shape_rounded
        IconShape.SQUARE -> R.string.shape_square
        IconShape.TEARDROP -> R.string.shape_teardrop
    },
)

@Composable private fun gestureName(g: GestureAction) = stringResource(
    when (g) {
        GestureAction.NONE -> R.string.gesture_none
        GestureAction.SEARCH -> R.string.gesture_search
        GestureAction.APP_LIST -> R.string.gesture_app_list
        GestureAction.NOTIFICATIONS -> R.string.gesture_notifications
        GestureAction.SETTINGS -> R.string.gesture_settings
    },
)

@Composable private fun engineName(e: HapticEngine) = stringResource(if (e == HapticEngine.RICH) R.string.haptics_rich else R.string.haptics_system)

@Composable private fun positionName(v: Float) = stringResource(
    when {
        v < 0.2f -> R.string.position_top
        v > 0.8f -> R.string.position_bottom
        else -> R.string.position_middle
    },
)

@Composable private fun daysName(n: Int) = pluralStringResource(R.plurals.days, n, n)
