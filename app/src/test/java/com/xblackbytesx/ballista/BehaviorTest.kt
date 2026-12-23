package com.xblackbytesx.ballista

import android.graphics.Rect
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.HomeItems
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.settings.HomeSettings
import com.xblackbytesx.ballista.settings.SearchSettings
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.system.WallpaperTone
import com.xblackbytesx.ballista.ui.LauncherEvent
import com.xblackbytesx.ballista.ui.LauncherScreen
import com.xblackbytesx.ballista.ui.common.LocalIcons
import com.xblackbytesx.ballista.ui.settings.ReorderableFavorites
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import com.xblackbytesx.ballista.ui.theme.rememberLauncherStyle
import java.text.Collator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screens in motion: what happens after the second gesture or a late catalog. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h880dp-xxhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BehaviorTest {
    @get:Rule
    val rule = createComposeRule()

    /** The first drag saves a new order; a drag after it must still move things. */
    @Test
    fun favoritesReorderMoreThanOnce() {
        val catalog = Fixtures.catalog()
        fun id(l: String) = catalog.apps.first { it.label == l }.id
        var settings by mutableStateOf(Settings(favorites = listOf(id("Phone"), id("Signal"), id("Camera"))))
        val host = object : FakeHost() {
            override fun update(transform: (Settings) -> Settings) {
                settings = transform(settings)
            }
        }
        rule.setContent {
            MaterialTheme { ReorderableFavorites(HomeItems.resolve(settings, catalog), { null }, host) }
        }
        // A frame between moves, as on a phone.
        fun dragDownOne(label: String) {
            val from = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.center
            rule.onRoot().performTouchInput { down(from) }
            rule.mainClock.advanceTimeBy(800)
            repeat(6) {
                rule.onRoot().performTouchInput { moveBy(Offset(0f, 30f)) }
                rule.waitForIdle()
            }
            rule.onRoot().performTouchInput { up() }
            rule.waitForIdle()
        }
        dragDownOne("Phone")
        assertEquals(listOf("Signal", "Phone", "Camera").map(::id), settings.favorites)
        dragDownOne("Phone")
        assertEquals(listOf("Signal", "Camera", "Phone").map(::id), settings.favorites)
    }

    /** At a cold start the catalog arrives after the first frame; "Open the only match" must see it. */
    @Test
    fun autoLaunchUsesTheCurrentCatalog() {
        var catalog by mutableStateOf(AppCatalog.EMPTY)
        val launched = ArrayList<String>()
        val callbacks = object : NoCallbacks() {
            override fun launch(app: AppEntry, bounds: Rect?): Boolean = launched.add(app.label)
        }
        launcher(Settings(search = SearchSettings(autoLaunch = true)), { catalog }, callbacks, open = true)
        catalog = Fixtures.catalog()
        rule.waitForIdle()
        rule.onNodeWithText("Search").performTextInput("vanad")
        rule.waitForIdle()
        assertEquals(listOf("Vanadium"), launched)
    }

    /** Letters the collator mixes (Ø among O) must not give the list the same header twice. */
    @Test
    fun listSurvivesInterleavedLetters() {
        val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
        val apps = listOf("Obtainium", "Ørsted", "Oz", "Aegis", "Æther", "Alarm", "2FAS", "\u200EAntenna")
            .mapIndexed { i, l -> Fixtures.app(l, pkg = "org.example.p$i") }.sortedWith(compareBy(collator) { it.label })
        launcher(Settings(), { Fixtures.catalog().copy(apps = apps) }, NoCallbacks(), open = true)
        rule.onNodeWithText("Ørsted").assertIsDisplayed()
    }

    /** Home ends Move apps, like everything else that is open. */
    @Test
    fun homeEndsMoveMode() {
        val events = MutableSharedFlow<LauncherEvent>(extraBufferCapacity = 1)
        launcher(Settings(), { Fixtures.catalog() }, NoCallbacks(), events = events)
        rule.onRoot().performTouchInput { longClick(Offset(centerX, height * 0.08f)) }
        rule.waitForIdle()
        rule.onNodeWithText("Move apps").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Drag up or down. Tap to finish.").assertIsDisplayed()
        events.tryEmit(LauncherEvent.HOME_PRESSED)
        rule.waitForIdle()
        rule.onNodeWithText("Drag up or down. Tap to finish.").assertDoesNotExist()
    }

    /** An install that changes the alphabet mid-slide cuts the gesture off; the full list must return. */
    @Test
    fun listReturnsWhenTheAlphabetChangesMidSlide() {
        var catalog by mutableStateOf(Fixtures.catalog())
        launcher(Settings(), { catalog }, NoCallbacks())
        rule.onNodeWithContentDescription("Alphabet", substring = true).performTouchInput { down(Offset(centerX, 2f)) }
        rule.waitForIdle()
        rule.onNodeWithText("Aegis").assertDoesNotExist()
        catalog = catalog.copy(apps = catalog.apps + Fixtures.app("Zulip"))
        rule.waitForIdle()
        rule.onNodeWithText("Aegis").assertIsDisplayed()
    }

    /** Decision 39: a folder in the top row opens where the thumb is, not up beside the row. */
    @Test
    fun highFoldersOpenInReach() {
        val catalog = Fixtures.catalog()
        val folder = Folder("f", "Tools", catalog.apps.take(4).map { it.id })
        val settings = Settings(folders = listOf(folder), favorites = listOf(folder.homeId), home = HomeSettings(favoritesBias = 0f))
        launcher(settings, { catalog }, NoCallbacks())
        val row = rule.onNodeWithText("Tools").fetchSemanticsNode().boundsInRoot
        rule.onNodeWithText("Tools").performClick()
        rule.waitForIdle()
        val screen = rule.onRoot().fetchSemanticsNode().size.height
        val dp = screen / 880f
        // The closed list keeps its own Aegis row, parked off screen.
        val first = rule.onAllNodesWithText("Aegis").fetchSemanticsNodes().map { it.boundsInRoot }.single { it.top < screen }
        assertTrue("row is high: ${row.bottom / dp}", row.bottom / dp < 300)
        assertTrue("first app at ${first.top / dp} dp", first.top / dp > 880 - 12 - 480)
        val last = rule.onNodeWithText("Edit folder").fetchSemanticsNode().boundsInRoot
        assertTrue("the whole panel is on screen", last.bottom < screen)
    }

    private fun launcher(
        settings: Settings,
        catalog: () -> AppCatalog,
        callbacks: NoCallbacks,
        open: Boolean = false,
        events: Flow<LauncherEvent> = emptyFlow(),
    ) {
        rule.setContent {
            val style = rememberLauncherStyle(settings.look, WallpaperTone(darkText = false, primary = null), LocalDensity.current.density)
            CompositionLocalProvider(LocalStyle provides style, LocalIcons provides FakeIcons) {
                LauncherScreen(settings, catalog(), 0L, emptyList(), callbacks, events, initiallyOpen = open)
            }
        }
        rule.waitForIdle()
    }
}
