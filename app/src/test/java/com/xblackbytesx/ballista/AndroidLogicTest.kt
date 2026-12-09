package com.xblackbytesx.ballista

import android.content.pm.ApplicationInfo
import android.util.Xml
import com.xblackbytesx.ballista.notifications.AppNotices
import com.xblackbytesx.ballista.notifications.Notice
import com.xblackbytesx.ballista.notifications.noticeKey
import com.xblackbytesx.ballista.notifications.of
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.FolderSuggestions
import com.xblackbytesx.ballista.apps.HomeItem
import com.xblackbytesx.ballista.apps.HomeItems
import com.xblackbytesx.ballista.apps.Suggestion
import com.xblackbytesx.ballista.settings.BallistaJson
import com.xblackbytesx.ballista.settings.Folder
import com.xblackbytesx.ballista.settings.FolderLabel
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.icons.AppFilter
import com.xblackbytesx.ballista.ui.list.ListModel
import com.xblackbytesx.ballista.ui.list.ListRow
import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Logic that needs Android types (XmlPullParser, ComponentName). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AndroidLogicTest {
    @Test
    fun appFilterParsesItemsBacksAndCalendars() {
        val xml = """
            <resources>
              <iconback img1="back_a" img2="back_b"/>
              <iconmask img1="mask"/>
              <iconupon img1="upon"/>
              <scale factor="0.8"/>
              <item component="ComponentInfo{org.example.app/org.example.app.Main}" drawable="app"/>
              <item component="ComponentInfo{org.example.app/org.example.app.Main}" drawable="second_wins_not"/>
              <item component="ComponentInfo{org.rel/.Start}" drawable="rel"/>
              <item component="garbage" drawable="x"/>
              <item component=":LAUNCHER_ACTION_APP_DRAWER" drawable="drawer"/>
              <calendar component="ComponentInfo{org.cal/org.cal.Main}" prefix="cal_"/>
            </resources>
        """.trimIndent()
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        val f = AppFilter.parse(parser)
        assertEquals("app", f.drawableFor("org.example.app", "org.example.app.Main", 1))
        assertEquals("rel", f.drawableFor("org.rel", "org.rel.Start", 1))
        assertEquals("cal_17", f.drawableFor("org.cal", "org.cal.Main", 17))
        assertNull(f.drawableFor("org.none", "org.none.Main", 1))
        assertEquals(listOf("back_a", "back_b"), f.backs)
        assertEquals("mask", f.mask)
        assertEquals("upon", f.upon)
        assertEquals(0.8f, f.scale, 0.0001f)
        assertTrue(f.reshapesOthers)
        assertEquals(3, f.items.size + f.calendars.size)
    }

    @Test
    fun listHasHeadersAndLeavesHiddenAppsOut() {
        val catalog = Fixtures.catalog(hidden = setOf("Tusky"))
        val m = ListModel.build(catalog, "", includeHidden = false)
        assertEquals('#', m.letters.first())
        assertEquals(m.letters.size, m.letterRows.size)
        m.letterRows.forEachIndexed { i, row -> assertEquals(ListRow.Header(m.letters[i]), m.rows[row]) }
        assertFalse(m.rows.any { it is ListRow.App && it.app.label == "Tusky" })
        // Ölkarte files under O, after Obtainium and before Organic Maps.
        val o = m.rows.filterIsInstance<ListRow.App>().map { it.app.label }.filter { sectionOfLabel(it) == 'O' }
        assertEquals(listOf("Obtainium", "Ölkarte", "Organic Maps"), o)
    }

    @Test
    fun privateSpaceShowsUnlessHiddenWhileLocked() {
        val locked = ListModel.build(Fixtures.catalog(privateLocked = true), "", false)
        assertTrue(locked.rows.last() is ListRow.PrivateSpace)
        val gone = ListModel.build(Fixtures.catalog(privateLocked = true, privateHiddenWhenLocked = true), "", false)
        assertFalse(gone.rows.any { it is ListRow.PrivateSpace })
        val open = ListModel.build(Fixtures.catalog(privateLocked = false), "", false)
        assertEquals("WhatsApp", (open.rows.last() as ListRow.App).app.label)
        assertTrue((open.rows.last() as ListRow.App).inPrivate)
        // Search reaches into an unlocked Private Space only.
        assertEquals("WhatsApp", ListModel.build(Fixtures.catalog(privateLocked = false), "whats", false).top?.label)
        assertNull(ListModel.build(Fixtures.catalog(privateLocked = true), "whats", false).top)
    }

    @Test
    fun searchFindsHiddenOnlyWhenAskedAndRenamedByOldName() {
        val catalog = Fixtures.catalog(hidden = setOf("Tusky"))
        assertNull(ListModel.build(catalog, "tusk", includeHidden = false).top)
        assertEquals("Tusky", ListModel.build(catalog, "tusk", includeHidden = true).top?.label)
        val renamed = catalog.copy(apps = catalog.apps.map { if (it.label == "Vanadium") Fixtures.app("Vanadium", renamed = "Browser") else it })
        assertEquals("Browser", ListModel.build(renamed, "vana", false).top?.label)
        assertEquals("Browser", ListModel.build(renamed, "brow", false).top?.label)
        assertTrue(ListModel.build(catalog, "zzzz", false).rows.single() is ListRow.WebSearch)
    }

    private fun sectionOfLabel(l: String) = com.xblackbytesx.ballista.apps.sectionOf(l)

    private fun foldersSettings(): Pair<Settings, AppCatalog> {
        val catalog = Fixtures.catalog(hidden = setOf("Tusky"))
        fun id(l: String) = catalog.apps.first { it.label == l }.id
        val web = Folder("web", "Browsers", listOf(id("Vanadium"), id("Firefox"), "gone/app/0"), cover = id("Vanadium"))
        val social = Folder("social", "Social", listOf(id("Tusky"), id("Element")), cover = id("Tusky"), label = FolderLabel.COVER)
        val s = Settings(favorites = listOf(id("Phone"), web.homeId, social.homeId, "gone/app/0"), folders = listOf(web, social))
        return s to catalog
    }

    @Test
    fun homeItemsResolveFoldersCoversAndHiddenApps() {
        val (s, catalog) = foldersSettings()
        val items = HomeItems.resolve(s, catalog)
        assertEquals(listOf("Phone", "Browsers", "Social"), items.map { if (it is HomeItem.App) it.app.label else (it as HomeItem.Group).label })
        val web = items[1] as HomeItem.Group
        assertEquals("Vanadium", web.cover?.label)
        // An uninstalled member is skipped, not shown as a hole.
        assertEquals(listOf("Vanadium", "Firefox"), web.apps.map { it.label })
        // A hidden cover is no cover: the label falls back to the folder name and a tap opens the folder.
        val social = items[2] as HomeItem.Group
        assertNull(social.cover)
        assertEquals(listOf("Element"), social.apps.map { it.label })
    }

    @Test
    fun folderEditsKeepCoverAMember() {
        val (s, catalog) = foldersSettings()
        val vanadium = catalog.apps.first { it.label == "Vanadium" }.id
        val out = HomeItems.toggleMember(s, "web", vanadium)
        val web = out.folders.first { it.id == "web" }
        assertFalse(vanadium in web.apps)
        assertNull(web.cover)
        val back = HomeItems.toggleMember(out, "web", vanadium)
        assertEquals(vanadium, back.folders.first { it.id == "web" }.apps.last())

        val deleted = HomeItems.deleteFolder(s, "web")
        assertFalse(deleted.favorites.any { it == "folder:web" })
        assertEquals(listOf("social"), deleted.folders.map { it.id })

        val added = HomeItems.addFolder(s, Folder("new", "Tools"))
        assertEquals("folder:new", added.favorites.last())
    }

    @Test
    fun foldersSurviveTheSettingsJson() {
        val (s, _) = foldersSettings()
        val json = BallistaJson.encodeToString(Settings.serializer(), s)
        assertEquals(s, BallistaJson.decodeFromString(Settings.serializer(), json))
        // Settings saved before folders existed still load.
        val old = BallistaJson.decodeFromString(Settings.serializer(), """{"favorites":["a"]}""")
        assertTrue(old.folders.isEmpty())
    }

    @Test
    fun suggestionRules() {
        fun f(category: Int = ApplicationInfo.CATEGORY_UNDEFINED, browser: Boolean = false, messaging: Boolean = false, tool: Boolean = false) =
            FolderSuggestions.Facts(category, browser, messaging, tool)
        assertTrue(FolderSuggestions.matches(Suggestion.BROWSERS, f(browser = true)))
        assertTrue(FolderSuggestions.matches(Suggestion.COMMUNICATION, f(category = ApplicationInfo.CATEGORY_SOCIAL)))
        assertTrue(FolderSuggestions.matches(Suggestion.COMMUNICATION, f(messaging = true)))
        assertTrue(FolderSuggestions.matches(Suggestion.ENTERTAINMENT, f(category = ApplicationInfo.CATEGORY_VIDEO)))
        // A browser that calls itself a video app stays out of Entertainment.
        assertFalse(FolderSuggestions.matches(Suggestion.ENTERTAINMENT, f(category = ApplicationInfo.CATEGORY_VIDEO, browser = true)))
        assertTrue(FolderSuggestions.matches(Suggestion.TOOLS, f(tool = true)))
        assertFalse(FolderSuggestions.matches(Suggestion.TOOLS, f(category = ApplicationInfo.CATEGORY_PRODUCTIVITY, messaging = true)))
        assertFalse(FolderSuggestions.matches(Suggestion.TOOLS, f()))
    }

    @Test
    fun waveFocusShowsOneLetter() {
        val full = ListModel.build(Fixtures.catalog(privateLocked = false), "", false)
        val m = full.letters.indexOf('M')
        val focused = full.focus(m)
        assertEquals(ListRow.Header('M'), focused.rows.first())
        val labels = focused.rows.filterIsInstance<ListRow.App>().map { it.app.label }
        assertEquals(listOf("Maps", "Messages", "Molly", "Mull"), labels)
        // The last letter stops before Private Space.
        val last = full.focus(full.letters.lastIndex)
        assertFalse(last.rows.any { it is ListRow.PrivateSpace || (it is ListRow.App && it.inPrivate) })
        assertEquals(full, full.focus(-1))
    }

    @Test
    fun noticesGroupByAppAndFolder() {
        val (s, catalog) = foldersSettings()
        val vanadium = catalog.apps.first { it.label == "Vanadium" }
        val firefox = catalog.apps.first { it.label == "Firefox" }
        val map = mapOf(
            vanadium.noticeKey to AppNotices(listOf(Notice("v", "Download", "done", 100, true))),
            firefox.noticeKey to AppNotices(listOf(Notice("f2", "Tab", "shared", 300, true), Notice("f1", "Old", "", 50, true))),
        )
        assertEquals("v", map.of(vanadium)?.newest?.key)
        val web = HomeItems.resolve(s, catalog).first { it.id == "folder:web" } as HomeItem.Group
        // A folder shows every member's notifications, newest first.
        assertEquals(listOf("f2", "v", "f1"), map.of(web)?.items?.map { it.key })
        val social = HomeItems.resolve(s, catalog).first { it.id == "folder:social" } as HomeItem.Group
        assertNull(map.of(social))
    }
}
