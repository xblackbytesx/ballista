package com.xblackbytesx.ballista

import java.time.LocalDate
import com.xblackbytesx.ballista.settings.importProblem
import com.xblackbytesx.ballista.settings.ImportProblem
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import android.provider.Settings as AndroidSettings
import android.content.ActivityNotFoundException
import com.xblackbytesx.ballista.settings.SettingsCodec
import androidx.core.graphics.drawable.toDrawable
import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.calendar.CalendarSource
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.icons.IconPackInfo
import com.xblackbytesx.ballista.icons.IconSpec
import com.xblackbytesx.ballista.settings.IconShape
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.settings.Theme
import com.xblackbytesx.ballista.settings.ThemeCodec
import com.xblackbytesx.ballista.ui.settings.SettingsHost
import com.xblackbytesx.ballista.ui.settings.SettingsPage
import com.xblackbytesx.ballista.apps.FolderSuggestions
import com.xblackbytesx.ballista.apps.Suggestion
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.ui.settings.SettingsScreen
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ballista's settings: its own task, so Home stays exactly where it was. */
class SettingsActivity : ComponentActivity() {
    private val app by lazy { ballista }
    /** The theme file waiting for a place to go; kept across a rotation in the file picker. */
    private var pendingExport: String? = null
    private var permissionResult: ((Boolean) -> Unit)? = null
    private var defaultHome by mutableStateOf(false)
    private var noticeAccess by mutableStateOf(false)

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument(ThemeCodec.MIME)) { uri ->
        val text = pendingExport
        pendingExport = null
        if (uri != null && text != null) lifecycleScope.launch { write(uri, text, R.string.themes_exported, R.string.themes_export_failed) }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch { import(uri) }
    }

    /** A read settings file, held until the owner confirms (decision 35). */
    private var restore by mutableStateOf<SettingsCodec.Restore?>(null)

    private val settingsExportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument(SettingsCodec.MIME)) { uri ->
        if (uri != null) {
            val text = SettingsCodec.encode(app.settings.current, BuildConfig.VERSION_NAME)
            lifecycleScope.launch { write(uri, text, R.string.backup_exported, R.string.backup_export_failed) }
        }
    }

    private val settingsImportLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch { readSettings(uri) }
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionResult?.invoke(granted)
        permissionResult = null
    }

    private val homeRoleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        defaultHome = app.actions.isDefaultHome()
    }

    private val host = object : SettingsHost {
        override fun update(transform: (Settings) -> Settings) {
            app.scope.launch { app.settings.update(transform) }
        }

        override fun haptic(event: Haptic) = app.haptics.perform(window.decorView, event)

        override fun isDefaultHome() = defaultHome

        override fun requestDefaultHome() {
            val intent = app.actions.homeRoleIntent()
            if (intent != null) homeRoleLauncher.launch(intent) else app.actions.openHomeSettings()
        }

        override suspend fun iconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) { app.iconPacks.installed() }

        override suspend fun calendars(): List<CalendarSource> = withContext(Dispatchers.IO) { app.agenda.calendars() }

        override fun hasCalendarPermission() = app.agenda.hasPermission()

        override fun requestCalendarPermission(onResult: (Boolean) -> Unit) {
            permissionResult = onResult
            permissionLauncher.launch(Manifest.permission.READ_CALENDAR)
        }

        override fun exportTheme(theme: Theme) {
            pendingExport = ThemeCodec.encode(theme)
            exportLauncher.launch(ThemeCodec.fileName(theme))
        }

        override fun importTheme() = importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))

        override fun exportSettings() = settingsExportLauncher.launch(SettingsCodec.fileName(LocalDate.now()))

        override fun importSettings() = settingsImportLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))

        override val restore: SettingsCodec.Restore? get() = this@SettingsActivity.restore

        override fun confirmRestore() {
            val r = this@SettingsActivity.restore ?: return
            this@SettingsActivity.restore = null
            lifecycleScope.launch {
                app.settings.update { r.settings }
                toast(R.string.backup_restored)
            }
        }

        override fun cancelRestore() {
            this@SettingsActivity.restore = null
        }

        override fun openUrl(url: String) {
            open(Intent(Intent.ACTION_VIEW, url.toUri()))
        }

        override suspend fun suggestFolder(kind: Suggestion, name: String): Folder = withContext(Dispatchers.Default) {
            FolderSuggestions(this@SettingsActivity).build(kind, name, app.apps.catalog.value)
        }

        override fun hasNotificationAccess() = noticeAccess

        override fun requestNotificationAccess() {
            val detail = Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(AndroidSettings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, app.notices.component.flattenToString())
            if (!open(detail)) open(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        override fun showWallpaper(show: Boolean) {
            if (show) {
                window.setBackgroundDrawable(android.graphics.Color.TRANSPARENT.toDrawable())
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            } else {
                window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
                window.setBackgroundDrawable(android.graphics.Color.BLACK.toDrawable())
            }
        }

        override val versionName: String = BuildConfig.VERSION_NAME
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        defaultHome = app.actions.isDefaultHome()
        pendingExport = savedInstanceState?.getString(STATE_EXPORT)
        val startFolders = intent.getBooleanExtra(EXTRA_FOLDERS, false)
        val startFolder = intent.getStringExtra(EXTRA_FOLDER_ID)
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            val catalog by app.apps.catalog.collectAsStateWithLifecycle()
            val tone by app.wallpaper.tone.collectAsStateWithLifecycle()
            val black = settings.look.blackSettings
            val scheme = remember(black, LocalConfiguration.current) { colors(black) }
            MaterialTheme(colorScheme = scheme) {
                SettingsScreen(
                    settings,
                    catalog,
                    host,
                    iconFor = { iconFor(it) },
                    start = if (startFolders) {
                        if (startFolder != null) SettingsPage.FOLDER else SettingsPage.FOLDERS
                    } else {
                        SettingsPage.MAIN
                    },
                    startFolder = startFolder,
                    tone = tone,
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_EXPORT, pendingExport)
    }

    /** Opens [intent], or says it could not: no app on the phone may handle it. */
    private fun open(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    override fun onResume() {
        super.onResume()
        defaultHome = app.actions.isDefaultHome()
        noticeAccess = app.notices.hasAccess()
    }

    /** The system palette, dark; with true black (decision 31) a black page and near-black panels. */
    private fun colors(black: Boolean): ColorScheme {
        val dark = dynamicDarkColorScheme(this)
        if (!black) return dark
        return dark.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF080808),
            surfaceContainer = Color(0xFF0E0E0E),
            surfaceContainerHigh = Color(0xFF151515),
            surfaceContainerHighest = Color(0xFF1C1C1C),
        )
    }

    /** Settings lists use the phone's own icons in a fixed shape, not the look's. */
    @Composable
    private fun iconFor(entry: AppEntry): ImageBitmap? {
        val px = with(LocalDensity.current) { 32 * density }.toInt()
        val spec = remember(px) { IconSpec(px, null, IconShape.SYSTEM, themed = false, themedFg = 0, themedBg = 0) }
        var bitmap by remember(entry.id, entry.version) { mutableStateOf(app.icons.cached(entry, spec)) }
        if (bitmap == null) LaunchedEffect(entry.id, entry.version) { bitmap = app.icons.load(entry, spec) }
        return bitmap
    }

    private suspend fun write(uri: Uri, text: String, done: Int, failed: Int) {
        val ok = withContext(Dispatchers.IO) {
            runCatching { contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) } != null }.getOrDefault(false)
        }
        toast(if (ok) done else failed)
    }

    private suspend fun readSettings(uri: Uri) {
        val text = read(uri, SettingsCodec.MAX_BYTES) ?: return toast(R.string.import_unreadable)
        val result = withContext(Dispatchers.Default) { SettingsCodec.decode(text) }
        result.importProblem?.let { return refuse(it, R.string.backup_import_failed) }
        restore = result.getOrThrow()
    }

    private suspend fun import(uri: Uri) {
        val text = read(uri, MAX_THEME_BYTES) ?: return toast(R.string.import_unreadable)
        val result = ThemeCodec.decode(text) { "custom-" + UUID.randomUUID() }
        result.importProblem?.let { return refuse(it, R.string.themes_import_failed) }
        val theme = result.getOrThrow()
        app.settings.update { it.copy(customThemes = it.customThemes + theme) }
        Toast.makeText(this, getString(R.string.themes_imported, theme.name), Toast.LENGTH_SHORT).show()
    }

    /** At most [max] bytes: a wrong pick (a video, say) is cut off and then refused, never loaded whole. */
    private suspend fun read(uri: Uri, max: Int): String? = withContext(Dispatchers.IO) {
        runCatching { contentResolver.openInputStream(uri)?.use { it.readNBytes(max).decodeToString() } }.getOrNull()
    }

    private fun refuse(problem: ImportProblem, unreadable: Int) =
        toast(if (problem == ImportProblem.NEWER) R.string.import_newer else unreadable)

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    companion object {
        /** A theme is a few hundred bytes. */
        private const val MAX_THEME_BYTES = 64 * 1024
        private const val STATE_EXPORT = "pendingExport"
        const val EXTRA_FOLDERS = "com.xblackbytesx.ballista.FOLDERS"
        const val EXTRA_FOLDER_ID = "com.xblackbytesx.ballista.FOLDER_ID"
    }
}
