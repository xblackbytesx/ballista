package com.xblackbytesx.ballista.ui.settings

import com.xblackbytesx.ballista.settings.SettingsCodec
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import com.xblackbytesx.ballista.system.WallpaperTone
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.calendar.CalendarSource
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.icons.IconPackInfo
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.settings.Theme
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.apps.Suggestion

/** Everything the settings pages need from outside; the activity provides the real one. */
@Stable
interface SettingsHost {
    fun update(transform: (Settings) -> Settings)
    fun haptic(event: Haptic)
    fun isDefaultHome(): Boolean
    fun requestDefaultHome()
    suspend fun iconPacks(): List<IconPackInfo>
    suspend fun calendars(): List<CalendarSource>
    fun hasCalendarPermission(): Boolean
    fun requestCalendarPermission(onResult: (Boolean) -> Unit)
    fun exportTheme(theme: Theme)
    fun importTheme()
    /** All settings to a file the owner picks (decision 35). */
    fun exportSettings()
    /** Pick a settings file; when it reads, [restore] holds it until confirmed. */
    fun importSettings()
    /** A settings file waiting for the owner's yes, or null. Observable. */
    val restore: SettingsCodec.Restore?
    fun confirmRestore()
    fun cancelRestore()
    fun openUrl(url: String)
    /** A suggested folder filled from what the phone knows about its apps (decision 20). */
    suspend fun suggestFolder(kind: Suggestion, name: String): Folder
    /** Lets the system draw the real wallpaper behind the window (decision 29); needs no permission. */
    fun showWallpaper(show: Boolean)
    /** Observable: re-read when settings comes back from the system's access screen. */
    fun hasNotificationAccess(): Boolean
    fun requestNotificationAccess()
    val versionName: String
}

@Immutable
enum class SettingsPage { MAIN, THEMES, LOOK, ICONS, HOME, FAVORITES, FOLDERS, FOLDER, SEARCH, HAPTICS, HIDDEN, BACKUP, ABOUT }

@Composable
fun SettingsScreen(
    settings: Settings,
    catalog: AppCatalog,
    host: SettingsHost,
    iconFor: @Composable (com.xblackbytesx.ballista.apps.AppEntry) -> ImageBitmap?,
    start: SettingsPage = SettingsPage.MAIN,
    startFolder: String? = null,
    /** The wallpaper's colors, so theme previews use the real accent and text tone. */
    tone: WallpaperTone = WallpaperTone(darkText = false, primary = null),
) {
    var page by rememberSaveable { mutableStateOf(start) }
    var folderId by rememberSaveable { mutableStateOf(startFolder) }
    val back: () -> Unit = {
        page = when (page) {
            SettingsPage.FAVORITES, SettingsPage.FOLDERS -> SettingsPage.HOME
            SettingsPage.FOLDER -> SettingsPage.FOLDERS
            else -> SettingsPage.MAIN
        }
    }
    BackHandler(enabled = page != SettingsPage.MAIN, onBack = back)
    // Only Themes sits on the wallpaper; every other page is opaque, so the
    // wallpaper is not composited behind them for nothing.
    val onWallpaper = page == SettingsPage.THEMES
    DisposableEffect(onWallpaper) {
        host.showWallpaper(onWallpaper)
        onDispose { if (onWallpaper) host.showWallpaper(false) }
    }
    Surface(
        Modifier.fillMaxSize(),
        color = if (onWallpaper) Color.Transparent else MaterialTheme.colorScheme.surface,
        // A transparent surface has no content color of its own; keep the page's.
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally(tween(260)) { if (forward) it / 6 else -it / 6 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(260)) { if (forward) -it / 6 else it / 6 } + fadeOut(tween(150)))
            },
            label = "settings",
        ) { p ->
            when (p) {
                SettingsPage.MAIN -> MainPage(settings, catalog, host) { page = it }
                SettingsPage.THEMES -> ThemesPage(settings, host, tone, back)
                SettingsPage.LOOK -> LookPage(settings, host, back)
                SettingsPage.ICONS -> IconsPage(settings, host, back)
                SettingsPage.HOME -> HomePage(settings, catalog, host, back, { page = SettingsPage.FAVORITES }) { page = SettingsPage.FOLDERS }
                SettingsPage.FOLDERS -> FoldersPage(settings, catalog, host, back) {
                    folderId = it
                    page = SettingsPage.FOLDER
                }
                SettingsPage.FOLDER -> FolderPage(settings, catalog, folderId.orEmpty(), host, iconFor, back)
                SettingsPage.FAVORITES -> FavoritesPage(settings, catalog, host, iconFor, back)
                SettingsPage.SEARCH -> SearchGesturesPage(settings, host, back)
                SettingsPage.HAPTICS -> HapticsPage(settings, host, back)
                SettingsPage.HIDDEN -> HiddenPage(settings, catalog, host, iconFor, back)
                SettingsPage.BACKUP -> BackupPage(host, back)
                SettingsPage.ABOUT -> AboutPage(host, back)
            }
        }
    }
    host.restore?.let { RestoreDialog(it, host) }
}

@Composable
private fun MainPage(settings: Settings, catalog: AppCatalog, host: SettingsHost, go: (SettingsPage) -> Unit) {
    val isDefault = host.isDefaultHome()
    Page(stringResource(R.string.settings_title), onBack = null) {
        if (!isDefault) {
            item(key = "default") {
                Note(stringResource(R.string.settings_not_default))
                Button(onClick = host::requestDefaultHome, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
                    Text(stringResource(R.string.settings_make_default))
                }
            }
        }
        item(key = "themes") {
            val theme = settings.activeTheme()
            NavRow(
                stringResource(R.string.page_themes),
                theme?.name ?: stringResource(R.string.themes_custom),
                Icons.Outlined.Palette,
            ) { go(SettingsPage.THEMES) }
        }
        item(key = "look") { NavRow(stringResource(R.string.page_look), stringResource(R.string.page_look_summary), Icons.Outlined.TextFields) { go(SettingsPage.LOOK) } }
        item(key = "icons") { NavRow(stringResource(R.string.page_icons), stringResource(R.string.page_icons_summary), Icons.Outlined.Apps) { go(SettingsPage.ICONS) } }
        item(key = "home") { NavRow(stringResource(R.string.page_home), stringResource(R.string.page_home_summary), Icons.Outlined.Home) { go(SettingsPage.HOME) } }
        item(key = "search") { NavRow(stringResource(R.string.page_search), stringResource(R.string.page_search_summary), Icons.Outlined.Search) { go(SettingsPage.SEARCH) } }
        item(key = "haptics") { NavRow(stringResource(R.string.page_haptics), stringResource(R.string.page_haptics_summary), Icons.Outlined.Vibration) { go(SettingsPage.HAPTICS) } }
        item(key = "hidden") {
            val n = (catalog.apps + catalog.privateApps).count { it.hidden }
            NavRow(
                stringResource(R.string.page_hidden),
                pluralStringResource(R.plurals.hidden_count, n, n),
                Icons.Outlined.VisibilityOff,
            ) { go(SettingsPage.HIDDEN) }
        }
        item(key = "backup") { NavRow(stringResource(R.string.page_backup), stringResource(R.string.page_backup_summary), Icons.Outlined.SettingsBackupRestore) { go(SettingsPage.BACKUP) } }
        item(key = "about") { NavRow(stringResource(R.string.page_about), host.versionName, Icons.Outlined.Info) { go(SettingsPage.ABOUT) } }
    }
}
