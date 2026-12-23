package com.xblackbytesx.ballista

import java.util.function.Consumer
import java.time.ZoneId
import java.time.Instant
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.icons.PackStamp
import com.xblackbytesx.ballista.apps.HomeItems
import androidx.compose.runtime.Composable
import com.xblackbytesx.ballista.notifications.Notice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.Profile
import com.xblackbytesx.ballista.apps.Shortcut
import com.xblackbytesx.ballista.calendar.AgendaEvent
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.icons.IconSpec
import com.xblackbytesx.ballista.settings.GestureAction
import com.xblackbytesx.ballista.ui.LauncherCallbacks
import com.xblackbytesx.ballista.ui.LauncherEvent
import com.xblackbytesx.ballista.ui.LauncherScreen
import com.xblackbytesx.ballista.ui.common.IconSource
import com.xblackbytesx.ballista.ui.common.LocalIcons
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import com.xblackbytesx.ballista.ui.theme.rememberLauncherStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Home activity. Single task, never in recents, no state to restore:
 * Ballista always comes back to its home screen.
 */
class LauncherActivity : ComponentActivity() {
    private val app by lazy { ballista }
    private val events = MutableSharedFlow<LauncherEvent>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val minute = MutableStateFlow(System.currentTimeMillis())
    private var blurEnabled = false
    private var blurMax = 0

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            minute.value = System.currentTimeMillis()
        }
    }

    private val blurListener = Consumer<Boolean> { blurEnabled = it }

    private var hideStatusBar = true

    /**
     * Decision 38: hidden, it comes back for a moment on a swipe from the top
     * edge. Applied again on focus, since the system can show the bars when
     * another window (a dialog, the shade) takes focus.
     */
    private fun applyStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hideStatusBar) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyStatusBar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        blurMax = (resources.displayMetrics.density * 28).roundToInt()

        val iconSource = object : IconSource {
            override fun cached(app: AppEntry, spec: IconSpec) = this@LauncherActivity.app.icons.cached(app, spec)
            override suspend fun load(app: AppEntry, spec: IconSpec) = this@LauncherActivity.app.icons.load(app, spec)
        }

        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            val catalog by app.apps.catalog.collectAsStateWithLifecycle()
            val tone by app.wallpaper.tone.collectAsStateWithLifecycle()
            val now by minute.collectAsStateWithLifecycle()
            val home = settings.home
            val agendaFlow = remember(home.agenda, home.agendaDays, home.agendaMax, home.agendaHiddenCalendars) {
                if (!home.agenda) {
                    flowOf(emptyList())
                } else {
                    app.agenda.events(home.agendaDays, home.agendaMax, home.agendaHiddenCalendars, minute.map { })
                }
            }
            val agenda by agendaFlow.collectAsStateWithLifecycle(emptyList())
            val notices by app.notices.notices.collectAsStateWithLifecycle()
            val style = rememberLauncherStyle(settings.look, tone, LocalDensity.current.density, packStamp(settings.look.iconPack, now))

            LaunchedEffect(home.hideStatusBar) {
                hideStatusBar = home.hideStatusBar
                applyStatusBar()
            }
            LaunchedEffect(style.darkText) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = style.darkText
                    isAppearanceLightNavigationBars = style.darkText
                }
            }
            LaunchedEffect(style.iconSpec) { app.icons.use(style.iconSpec) }

            CompositionLocalProvider(LocalStyle provides style, LocalIcons provides iconSource) {
                LauncherScreen(
                    settings = settings,
                    catalog = catalog,
                    now = now,
                    agenda = agenda,
                    callbacks = callbacks,
                    events = events,
                    notices = notices,
                    // A fully black list hides the wallpaper anyway: no blur to pay for.
                    onListProgress = { p -> applyBlur(p, settings.look.listBlur && settings.look.listDim < 1f) },
                )
            }
        }
    }

    /** Redraws a pack's icons when the pack is updated, and its calendar icons at midnight. */
    @Composable
    private fun packStamp(pack: String?, now: Long): PackStamp {
        if (pack == null) return PackStamp.NONE
        val generation by remember(pack) { app.apps.generation(pack) }.collectAsStateWithLifecycle(0L)
        val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).dayOfMonth
        return PackStamp(generation, day)
    }

    /**
     * Blurs the wallpaper behind the open list (decision 12). The radius is
     * part of the window's background drawable, so changing it every frame
     * only redraws that drawable in step with the content.
     */
    private fun applyBlur(progress: Float, wanted: Boolean) {
        val radius = if (wanted && blurEnabled) (blurMax * progress.coerceIn(0f, 1f)).roundToInt() else 0
        window.setBackgroundBlurRadius(radius)
    }

    override fun onStart() {
        super.onStart()
        minute.value = System.currentTimeMillis()
        registerReceiver(
            timeReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
            },
            RECEIVER_NOT_EXPORTED,
        )
        windowManager.addCrossWindowBlurEnabledListener(mainExecutor, blurListener)
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(timeReceiver)
        windowManager.removeCrossWindowBlurEnabledListener(blurListener)
        // Whatever was open, the next visit starts at home.
        events.tryEmit(LauncherEvent.LEFT)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed while Ballista is already in front.
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            events.tryEmit(LauncherEvent.HOME_PRESSED)
        }
    }

    private val callbacks = object : LauncherCallbacks {
        override fun launch(app: AppEntry, bounds: Rect?) = this@LauncherActivity.app.actions.launch(app, bounds, window.decorView)

        override suspend fun shortcuts(app: AppEntry): List<Shortcut> =
            withContext(Dispatchers.IO) { this@LauncherActivity.app.actions.shortcuts(app) }

        override suspend fun shortcutIcon(shortcut: Shortcut, sizePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
            app.actions.shortcutIcon(shortcut, resources.displayMetrics.densityDpi)?.toBitmap(sizePx, sizePx)?.asImageBitmap()
        }

        override fun launchShortcut(shortcut: Shortcut, bounds: Rect?) =
            app.actions.launchShortcut(shortcut, bounds, window.decorView)

        override fun appInfo(app: AppEntry, bounds: Rect?) {
            this@LauncherActivity.app.actions.openAppInfo(app, bounds)
        }

        override fun uninstall(app: AppEntry) {
            this@LauncherActivity.app.actions.uninstall(app)
        }

        override fun setFavorite(app: AppEntry, favorite: Boolean) = edit { s ->
            s.copy(favorites = if (favorite) (s.favorites - app.id) + app.id else s.favorites - app.id)
        }

        override fun setHidden(app: AppEntry, hidden: Boolean) = edit { s ->
            s.copy(
                hidden = if (hidden) s.hidden + app.id else s.hidden - app.id,
                // A hidden app leaves the home screen too.
                favorites = if (hidden) s.favorites - app.id else s.favorites,
                // Hidden apps stay members of their folders, so unhiding puts them back.
            )
        }

        override fun rename(app: AppEntry, label: String?) = edit { s ->
            s.copy(renamed = if (label == null || label == app.originalLabel) s.renamed - app.id else s.renamed + (app.id to label))
        }

        override fun togglePrivateSpace(profile: Profile) {
            val ok = app.apps.setLocked(profile, !profile.locked)
            haptic(if (!ok) Haptic.REJECT else if (profile.locked) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
        }

        override fun privateSpaceSettings() {
            app.actions.openPrivateSpaceSettings()
        }

        override fun webSearch(query: String) = app.actions.webSearch(app.settings.current.search.webUrl, query)

        override fun openAlarms() {
            app.actions.openAlarms()
        }

        override fun openCalendar() {
            app.actions.openCalendar()
        }

        override fun openEvent(event: AgendaEvent) {
            app.actions.openEvent(event.eventId, event.begin, event.end)
        }

        override fun gesture(action: GestureAction) {
            when (action) {
                GestureAction.NOTIFICATIONS -> if (!app.actions.expandNotifications()) haptic(Haptic.REJECT)
                GestureAction.SETTINGS -> app.actions.openSettings()
                else -> Unit
            }
        }

        override fun wallpaper() {
            app.actions.openWallpaperPicker()
        }

        override fun settings() {
            app.actions.openSettings()
        }

        override fun haptic(event: Haptic) {
            app.haptics.perform(window.decorView, event)
        }

        override fun toggleFolderMember(app: AppEntry, folderId: String) = edit { s ->
            HomeItems.toggleMember(s, folderId, app.id)
        }

        override fun editFolders(folderId: String?) {
            app.actions.openFolderSettings(folderId)
        }

        override fun openNotice(notice: Notice): Boolean {
            val intent = notice.intent ?: return false
            val ok = app.actions.openNotice(intent)
            if (ok) app.notices.opened(notice)
            return ok
        }

        override fun dismissNotice(notice: Notice) {
            app.notices.dismiss(notice)
        }

        override fun setHomePosition(bias: Float) = edit { s ->
            s.copy(home = s.home.copy(favoritesBias = bias.coerceIn(0f, 1f)))
        }

        private fun edit(transform: (Settings) -> Settings) {
            app.scope.launch { app.settings.update(transform) }
        }
    }
}
