package com.xblackbytesx.ballista

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.xblackbytesx.ballista.settings.SettingsCodec
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.core.graphics.createBitmap
import com.github.takahirom.roborazzi.captureRoboImage
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.Profile
import com.xblackbytesx.ballista.apps.Shortcut
import com.xblackbytesx.ballista.calendar.AgendaEvent
import com.xblackbytesx.ballista.calendar.CalendarSource
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.icons.IconPackInfo
import com.xblackbytesx.ballista.icons.IconSpec
import com.xblackbytesx.ballista.settings.BuiltInThemes
import com.xblackbytesx.ballista.settings.GestureAction
import com.xblackbytesx.ballista.settings.HomeSettings
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.settings.Theme
import com.xblackbytesx.ballista.system.WallpaperTone
import com.xblackbytesx.ballista.ui.LauncherCallbacks
import com.xblackbytesx.ballista.ui.LauncherScreen
import com.xblackbytesx.ballista.ui.common.IconSource
import com.xblackbytesx.ballista.ui.common.LocalIcons
import com.xblackbytesx.ballista.ui.settings.SettingsHost
import com.xblackbytesx.ballista.ui.settings.SettingsPage
import com.xblackbytesx.ballista.ui.settings.SettingsScreen
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import com.xblackbytesx.ballista.ui.theme.rememberLauncherStyle
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import com.xblackbytesx.ballista.notifications.AppNotices
import com.xblackbytesx.ballista.notifications.Notice
import com.xblackbytesx.ballista.notifications.noticeKey
import com.xblackbytesx.ballista.settings.ClockStyle
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.settings.Look
import androidx.compose.ui.test.swipeRight
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every main screen as a picture (build/screenshots, or -PballistaScreenshots):
 * home in each built-in theme, the list, search, the wave mid-drag, the app
 * menu, and settings. Made-up apps; icons are plain colored discs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h880dp-xxhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val out = File(System.getProperty("ballista.screenshots") ?: "build/screenshots").apply { mkdirs() }

    // 09:41 today, so the clock reads the same in every picture.
    private val now = LocalDate.now().atTime(9, 41).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    // The fake wallpaper's navy and moon, as the system would report them.
    private val WALLPAPER_TONE = WallpaperTone(darkText = false, primary = 0xFF2B3A5C.toInt(), colors = listOf(0xFF2B3A5C.toInt(), 0xFF8C8577.toInt()))

    private val favoriteLabels = listOf("Phone", "Messages", "Signal", "Vanadium", "Camera", "Organic Maps")

    private fun settingsFor(theme: Theme = BuiltInThemes.default, agenda: Boolean = false): Settings {
        val catalog = Fixtures.catalog()
        return Settings(
            look = theme.look,
            themeId = theme.id,
            favorites = favoriteLabels.mapNotNull { l -> catalog.apps.firstOrNull { it.label == l }?.id },
            home = HomeSettings(agenda = agenda),
            seeded = true,
        )
    }

    private val agenda = listOf(
        AgendaEvent(1, "Standup", now + 50 * 60_000, now + 65 * 60_000, false, 0xFF7CB342.toInt(), 1),
        AgendaEvent(2, "Dentist", now + 6 * 3_600_000, now + 7 * 3_600_000, false, 0xFFE67C73.toInt(), 1),
        AgendaEvent(3, "Anna's birthday", now + 24 * 3_600_000, now + 48 * 3_600_000, true, 0xFF8E24AA.toInt(), 2),
    )

    @Composable
    private fun Wallpaper(content: @Composable () -> Unit) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFF3B4A6B), Color(0xFF1B2333), Color(0xFF0E1117)), Offset.Zero, Offset(900f, 2600f))),
        ) {
            // A soft moon, so blur and dim have something to show.
            Canvas(Modifier.fillMaxSize()) { drawCircle(Color(0x33F6E7C1), radius = size.width * 0.35f, center = Offset(size.width * 0.8f, size.height * 0.28f)) }
            content()
        }
    }

    private fun launcher(
        name: String,
        settings: Settings = settingsFor(),
        catalog: AppCatalog = Fixtures.catalog(),
        open: Boolean = false,
        query: String = "",
        events: List<AgendaEvent> = emptyList(),
        notices: Map<String, AppNotices> = emptyMap(),
        before: () -> Unit = {},
    ) {
        rule.setContent {
            val style = rememberLauncherStyle(settings.look, WALLPAPER_TONE, LocalDensity.current.density)
            CompositionLocalProvider(LocalStyle provides style, LocalIcons provides FakeIcons) {
                Wallpaper {
                    LauncherScreen(settings, catalog, now, events, NoCallbacks, emptyFlow(), notices = notices, initiallyOpen = open, initialQuery = query)
                }
            }
        }
        rule.waitForIdle()
        before()
        rule.onRoot().captureRoboImage(File(out, "$name.png").path)
    }

    @Test
    fun homeEveryTheme() {
        var settings by mutableStateOf(settingsFor())
        rule.setContent {
            val style = rememberLauncherStyle(settings.look, WALLPAPER_TONE, LocalDensity.current.density)
            CompositionLocalProvider(LocalStyle provides style, LocalIcons provides FakeIcons) {
                Wallpaper {
                    LauncherScreen(settings, Fixtures.catalog(), now, agenda, NoCallbacks, emptyFlow())
                }
            }
        }
        for (theme in BuiltInThemes.all) {
            settings = settingsFor(theme, agenda = theme.id == "ballista" || theme.id == "paper")
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(File(out, "home-${theme.id}.png").path)
        }
    }

    @Test
    fun list() = launcher("list", open = true, catalog = Fixtures.catalog(privateLocked = false))

    @Test
    fun search() = launcher("search", open = true, query = "ma")

    @Test
    fun waveMidDrag() = launcher("wave", before = {
        rule.onNodeWithContentDescription("Alphabet", substring = true).performTouchInput {
            down(Offset(centerX, height * 0.15f))
            moveTo(Offset(centerX, height * 0.42f))
        }
        rule.mainClock.advanceTimeBy(600)
    })

    /** The thumb has wandered inward and down: the crest follows it, the list shows only that letter. */
    @Test
    fun waveThumbInward() = launcher("wave-inward", before = {
        rule.onNodeWithContentDescription("Alphabet", substring = true).performTouchInput {
            down(Offset(centerX, height * 0.2f))
            moveTo(Offset(centerX - 120f, height * 0.4f))
            moveTo(Offset(centerX - 260f, height * 0.62f))
        }
        rule.mainClock.advanceTimeBy(600)
    })

    /**
     * Decision 33: while sliding, the letter's apps sit mid-screen; on release
     * the full list returns with them exactly where they were.
     */
    @Test
    fun waveReleaseKeepsPlace() {
        val labels = Fixtures.catalog().apps.map { it.label }.toSet()
        var label = ""
        var before = 0f
        launcher("wave-centered", before = {
            rule.onNodeWithContentDescription("Alphabet", substring = true).performTouchInput {
                down(Offset(centerX, height * 0.15f))
                moveTo(Offset(centerX, height * 0.42f))
            }
            rule.mainClock.advanceTimeBy(600)
            val node = rule.onAllNodes(hasText("", substring = true)).fetchSemanticsNodes()
                .first { n -> n.config.getOrNull(SemanticsProperties.Text)?.joinToString().orEmpty() in labels }
            label = node.config[SemanticsProperties.Text].joinToString()
            before = node.boundsInRoot.top
        })
        // Decision 37: search is hidden while the wave holds a letter (the shot above).
        val rootHeight = rule.onRoot().fetchSemanticsNode().size.height
        // Centered: the focused apps are well below the top of the list.
        assertTrue("top=$before", before > rootHeight * 0.25f)
        rule.onNodeWithContentDescription("Alphabet", substring = true).performTouchInput { up() }
        rule.mainClock.advanceTimeBy(600)
        val after = rule.onAllNodesWithText(label).fetchSemanticsNodes().first().boundsInRoot.top
        rule.onRoot().captureRoboImage(File(out, "wave-released.png").path)
        assertEquals("$label moved", before, after, 2f)
    }

    /** Decision 38: Move apps from the home menu, then a drag carries the block up. */
    @Test
    fun homeMove() {
        var before = 0f
        launcher("home-move", before = {
            rule.onRoot().performTouchInput { longClick(Offset(centerX, height * 0.08f)) }
            rule.mainClock.advanceTimeBy(500)
            rule.onNodeWithText("Move apps").performClick()
            rule.mainClock.advanceTimeBy(500)
            before = rule.onAllNodesWithText("Signal").fetchSemanticsNodes().first().boundsInRoot.top
            rule.onRoot().performTouchInput {
                down(Offset(centerX, height * 0.7f))
                moveTo(Offset(centerX, height * 0.6f))
                moveTo(Offset(centerX, height * 0.45f))
                up()
            }
            rule.mainClock.advanceTimeBy(500)
        })
        val after = rule.onAllNodesWithText("Signal").fetchSemanticsNodes().first().boundsInRoot.top
        assertTrue("before=$before after=$after", after < before - 200f)
        // A tap finishes; the block stays where it was dropped.
        rule.onRoot().performTouchInput { click(Offset(centerX, height * 0.5f)) }
        rule.mainClock.advanceTimeBy(500)
        assertEquals(after, rule.onAllNodesWithText("Signal").fetchSemanticsNodes().first().boundsInRoot.top, 2f)
        rule.onNodeWithText("Drag up or down. Tap to finish.").assertDoesNotExist()
    }

    @Test
    fun appMenu() = launcher("menu", before = {
        rule.onNodeWithText("Signal").performTouchInput { longClick() }
        rule.mainClock.advanceTimeBy(500)
    })

    /** Home with folders: one with a cover (Browsers), one without (Tools), clock right on top. */
    private fun folderSettings(look: Look = BuiltInThemes.default.look): Settings {
        val catalog = Fixtures.catalog()
        fun id(l: String) = catalog.apps.first { it.label == l }.id
        val browsers = Folder("b", "Browsers", listOf(id("Vanadium"), id("Firefox"), id("Mull")), cover = id("Vanadium"))
        val talk = Folder("c", "Communication", listOf(id("Signal"), id("Molly"), id("Element"), id("K-9 Mail")), cover = id("Signal"))
        val tools = Folder("t", "Tools", listOf(id("Calculator"), id("Files"), id("Termux"), id("Recorder")))
        return settingsFor().copy(
            look = look,
            favorites = listOf(id("Phone"), talk.homeId, browsers.homeId, id("Camera"), tools.homeId),
            folders = listOf(browsers, talk, tools),
        )
    }

    @Test
    fun homeFolders() = launcher("home-folders", settings = folderSettings())

    /** Dots and previews: a missed call on Phone, a message in the Communication folder, a dot on Camera. */
    @Test
    fun homeNotifications() {
        val catalog = Fixtures.catalog()
        fun app(l: String) = catalog.apps.first { it.label == l }
        val notices = mapOf(
            app("Phone").noticeKey to AppNotices(listOf(Notice("p", "Missed call", "Anna", now - 60_000, true))),
            app("Molly").noticeKey to AppNotices(listOf(Notice("m", "Anna", "Are we still on for tonight?", now, true))),
            app("Camera").noticeKey to AppNotices(listOf(Notice("c", "", "", now, true))),
        )
        launcher("home-notifications", settings = folderSettings(), notices = notices)
    }

    @Test
    fun folderPanel() = launcher("folder-panel", settings = folderSettings(), before = {
        rule.onNodeWithText("Browsers").performTouchInput { swipeRight() }
        rule.mainClock.advanceTimeBy(600)
    })

    @Test
    fun clockStyles() {
        var look by mutableStateOf(BuiltInThemes.default.look)
        rule.setContent {
            val style = rememberLauncherStyle(look, WALLPAPER_TONE, LocalDensity.current.density)
            CompositionLocalProvider(LocalStyle provides style, LocalIcons provides FakeIcons) {
                Wallpaper {
                    LauncherScreen(folderSettings(look), Fixtures.catalog(), now, emptyList(), NoCallbacks, emptyFlow())
                }
            }
        }
        for (c in ClockStyle.entries.filter { it != ClockStyle.HIDDEN }) {
            look = BuiltInThemes.default.look.copy(clock = c)
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(File(out, "clock-${c.name.lowercase()}.png").path)
        }
    }

    /** True black (decision 31): the list on pure black, and a menu card in black. */
    @Test
    fun voidList() = launcher("void-list", settings = settingsFor(BuiltInThemes.all.first { it.id == "void" }), open = true)

    @Test
    fun voidMenu() = launcher("void-menu", settings = settingsFor(BuiltInThemes.all.first { it.id == "void" }), before = {
        rule.onNodeWithText("Signal").performTouchInput { longClick() }
        rule.mainClock.advanceTimeBy(500)
    })

    /** Decision 35: an imported file is summarized and waits for Replace. */
    @Test
    fun settingsRestoreDialog() {
        val file = SettingsCodec.encode(settingsFor().copy(hidden = setOf("a/b#0", "c/d#0")), "0.1.0")
        FakeHost.restore = SettingsCodec.decode(file).getOrThrow()
        try {
            rule.setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    SettingsScreen(settingsFor(), Fixtures.catalog(), FakeHost, iconFor = { FakeIcons.cached(it, SPEC) }, start = SettingsPage.BACKUP, tone = WALLPAPER_TONE)
                }
            }
            rule.waitForIdle()
            rule.onNodeWithText("Replace all settings?").assertExists()
            rule.onRoot().captureRoboImage(File(out, "settings-restore.png").path)
        } finally {
            FakeHost.restore = null
        }
    }

    @Test
    fun settingsPages() {
        var page by mutableStateOf(SettingsPage.MAIN)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                key(page) {
                    // Themes sits on the wallpaper; the test wallpaper stands in for the phone's.
                    Wallpaper {
                        SettingsScreen(settingsFor(), Fixtures.catalog(), FakeHost, iconFor = { FakeIcons.cached(it, SPEC) }, start = page, tone = WALLPAPER_TONE)
                    }
                }
            }
        }
        for (p in listOf(SettingsPage.MAIN, SettingsPage.THEMES, SettingsPage.LOOK, SettingsPage.ICONS, SettingsPage.FOLDERS, SettingsPage.BACKUP)) {
            page = p
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(File(out, "settings-${p.name.lowercase()}.png").path)
        }
    }

    private object FakeIcons : IconSource {
        private val palette = listOf(0xFF5C9DFF, 0xFF4CC38A, 0xFFF2A65A, 0xFFE5636B, 0xFFB085F5, 0xFF46C2D6, 0xFFE8C547)
        private val cache = HashMap<String, ImageBitmap>()

        override fun cached(app: AppEntry, spec: IconSpec): ImageBitmap = cache.getOrPut("${app.id}|${spec.hashCode()}") {
            val size = spec.sizePx.coerceAtLeast(8)
            val bmp = createBitmap(size, size)
            val c = android.graphics.Canvas(bmp)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            // Monochrome (the default look, decision 36): the letter as a glyph in the
            // theme's colors, on a plate or bare, as the real loader draws it.
            p.color = if (spec.themed) spec.themedBg else palette[Math.floorMod(app.label.hashCode(), palette.size)].toInt()
            if (!spec.themed || spec.plate) c.drawCircle(size / 2f, size / 2f, size / 2f, p)
            p.color = if (spec.themed) spec.themedFg else android.graphics.Color.WHITE
            p.textSize = size * 0.5f
            p.textAlign = android.graphics.Paint.Align.CENTER
            c.drawText(app.label.take(1), size / 2f, size * 0.68f, p)
            bmp.asImageBitmap().also { check(it.asAndroidBitmap().width == size) }
        }

        override suspend fun load(app: AppEntry, spec: IconSpec) = cached(app, spec)
    }

    private object NoCallbacks : LauncherCallbacks {
        override fun launch(app: AppEntry, bounds: Rect?) = true
        override suspend fun shortcuts(app: AppEntry) = emptyList<Shortcut>()
        override suspend fun shortcutIcon(shortcut: Shortcut, sizePx: Int): ImageBitmap? = null
        override fun launchShortcut(shortcut: Shortcut, bounds: Rect?) = Unit
        override fun appInfo(app: AppEntry, bounds: Rect?) = Unit
        override fun uninstall(app: AppEntry) = Unit
        override fun setFavorite(app: AppEntry, favorite: Boolean) = Unit
        override fun setHidden(app: AppEntry, hidden: Boolean) = Unit
        override fun setHomePosition(bias: Float) = Unit
        override fun rename(app: AppEntry, label: String?) = Unit
        override fun togglePrivateSpace(profile: Profile) = Unit
        override fun privateSpaceSettings() = Unit
        override fun webSearch(query: String) = Unit
        override fun openAlarms() = Unit
        override fun openCalendar() = Unit
        override fun openEvent(event: AgendaEvent) = Unit
        override fun gesture(action: GestureAction) = Unit
        override fun wallpaper() = Unit
        override fun settings() = Unit
        override fun haptic(event: Haptic) = Unit
        override fun toggleFolderMember(app: AppEntry, folderId: String) = Unit
        override fun editFolders(folderId: String?) = Unit
        override fun openNotice(notice: com.xblackbytesx.ballista.notifications.Notice) = true
        override fun dismissNotice(notice: com.xblackbytesx.ballista.notifications.Notice) = Unit
    }

    private object FakeHost : SettingsHost {
        override fun update(transform: (Settings) -> Settings) = Unit
        override fun haptic(event: Haptic) = Unit
        override fun isDefaultHome() = false
        override fun requestDefaultHome() = Unit
        override suspend fun iconPacks() = listOf(IconPackInfo("org.example.pack", "Arcticons"))
        override suspend fun calendars() = emptyList<CalendarSource>()
        override fun hasCalendarPermission() = false
        override fun requestCalendarPermission(onResult: (Boolean) -> Unit) = Unit
        override fun exportTheme(theme: Theme) = Unit
        override fun importTheme() = Unit
        override fun exportSettings() = Unit
        override fun importSettings() = Unit
        override var restore: SettingsCodec.Restore? = null
        override fun confirmRestore() = Unit
        override fun cancelRestore() = Unit
        override fun openUrl(url: String) = Unit
        override suspend fun suggestFolder(kind: com.xblackbytesx.ballista.apps.Suggestion, name: String) =
            com.xblackbytesx.ballista.settings.Folder("s", name)
        override fun hasNotificationAccess() = false
        override fun requestNotificationAccess() = Unit
        override fun showWallpaper(show: Boolean) = Unit
        override val versionName = "0.1.0"
    }

    private companion object {
        val SPEC = IconSpec(96, null, com.xblackbytesx.ballista.settings.IconShape.SYSTEM, false, 0, 0)
    }
}
