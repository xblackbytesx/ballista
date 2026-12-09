package com.xblackbytesx.ballista

import com.xblackbytesx.ballista.apps.AppKey
import com.xblackbytesx.ballista.apps.AppSearch
import com.xblackbytesx.ballista.apps.foldForSearch
import com.xblackbytesx.ballista.apps.sectionOf
import com.xblackbytesx.ballista.apps.sectionsOf
import com.xblackbytesx.ballista.settings.BallistaJson
import com.xblackbytesx.ballista.settings.BuiltInThemes
import com.xblackbytesx.ballista.settings.FontChoice
import com.xblackbytesx.ballista.settings.Look
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.settings.Theme
import com.xblackbytesx.ballista.settings.ThemeCodec
import com.xblackbytesx.ballista.ui.wave.WaveMath
import com.xblackbytesx.ballista.ui.home.TimeWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.xblackbytesx.ballista.settings.SettingsCodec
import com.xblackbytesx.ballista.settings.withLegacyBlackSplit
import com.xblackbytesx.ballista.system.Contrast
import com.xblackbytesx.ballista.icons.GlyphMask
import com.xblackbytesx.ballista.system.WallpaperAccent
import com.xblackbytesx.ballista.settings.AccentSource
import com.xblackbytesx.ballista.settings.ClockStyle
import com.xblackbytesx.ballista.notifications.Notice

/** Pure logic: no Android types involved. */
class LogicTest {
    @Test
    fun sectionsFoldAccentsAndGroupSymbols() {
        assertEquals('E', sectionOf("élan"))
        assertEquals('O', sectionOf("Ölkarte"))
        assertEquals('#', sectionOf("2FAS"))
        assertEquals('#', sectionOf("  "))
        assertEquals('#', sectionOf("@home"))
        assertEquals('Ж', sectionOf("журнал"))
        assertEquals(
            listOf('#' to 0, 'A' to 1, 'B' to 3),
            sectionsOf(listOf("2FAS", "Aegis", "alarm", "Bitwarden")).map { it.letter to it.firstIndex },
        )
    }

    @Test
    fun searchRanksPrefixThenWordThenInitialsThenContains() {
        val labels = listOf("Organic Maps", "Maps", "Mail", "Gallery Manager", "Bitmapper", "Some Mega App")
        assertEquals(listOf("Maps", "Organic Maps", "Bitmapper"), AppSearch.rank("map", labels) { it }.take(3))
        assertEquals("Gallery Manager", AppSearch.rank("gm", labels) { it }.first())
        assertEquals(listOf("Mail", "Maps"), AppSearch.rank("ma", labels) { it }.take(2)) // shorter label first among prefixes
        assertTrue(AppSearch.rank("", labels) { it }.isEmpty())
        assertEquals("Ölkarte", AppSearch.rank("olk", listOf("Ölkarte", "Tusky")) { it }.single())
        // Loose subsequence only from three letters on.
        assertEquals(listOf("Bitwarden"), AppSearch.rank("btw", listOf("Bitwarden", "Tusky")) { it })
        assertTrue(AppSearch.rank("bw", listOf("Bitwarden")) { it }.isEmpty())
    }

    @Test
    fun foldStripsAccentsAndCase() {
        assertEquals("cafe creme", foldForSearch("Café Crème"))
    }

    @Test
    fun appKeysRoundTrip() {
        val k = AppKey("org.example.app", "org.example.app.Main", 11)
        assertEquals(k, AppKey.parse(k.id))
        assertNull(AppKey.parse("nonsense"))
        assertNull(AppKey.parse("a/b#x"))
    }

    @Test
    fun themesRoundTripAndRefuseNewerFormats() {
        val theme = Theme("x", "My Mono", Look(font = FontChoice.MONO, labelSize = 19f))
        val text = ThemeCodec.encode(theme)
        val back = ThemeCodec.decode(text) { "new-id" }.getOrThrow()
        assertEquals("new-id", back.id)
        assertEquals("My Mono", back.name)
        assertEquals(theme.look, back.look)
        assertTrue(ThemeCodec.decode(text.replace("\"ballistaTheme\": 1", "\"ballistaTheme\": 9")) { "n" }.isFailure)
        assertTrue(ThemeCodec.decode("{\"hello\": 1}") { "n" }.isFailure)
        assertTrue(ThemeCodec.decode("not json") { "n" }.isFailure)
        assertEquals("my-mono.ballista-theme.json", ThemeCodec.fileName(theme))
    }

    @Test
    fun importedThemesAreClampedAndUnknownFieldsIgnored() {
        val text = """{"ballistaTheme":1,"name":"Wild","look":{"labelSize":400,"iconSize":-3,"font":"COMIC","future":true}}"""
        val t = ThemeCodec.decode(text) { "n" }.getOrThrow()
        assertEquals(40f, t.look.labelSize)
        assertEquals(16f, t.look.iconSize)
        // An unknown enum value falls back to the default.
        assertEquals(Look().font, t.look.font)
    }

    @Test
    fun settingsLoadFromOlderAndNewerFiles() {
        val old = BallistaJson.decodeFromString(Settings.serializer(), """{"favorites":["a/b#0"]}""")
        assertEquals(listOf("a/b#0"), old.favorites)
        assertEquals(BuiltInThemes.default.look, old.look)
        val newer = BallistaJson.decodeFromString(Settings.serializer(), """{"somethingNew":{"x":1},"hidden":["c/d#0"]}""")
        assertEquals(setOf("c/d#0"), newer.hidden)
        val all = Settings()
        assertEquals(all, BallistaJson.decodeFromString(Settings.serializer(), BallistaJson.encodeToString(Settings.serializer(), all)))
    }

    @Test
    fun activeThemeFollowsTheLook() {
        val s = Settings()
        assertEquals("ballista", s.activeTheme()?.id)
        assertNull(s.copy(look = s.look.copy(labelSize = 30f)).activeTheme())
        assertEquals(BuiltInThemes.all.map { it.id }.toSet().size, BuiltInThemes.all.size)
    }

    @Test
    fun waveFindsLettersAndPullsNeighbors() {
        assertEquals(0, WaveMath.indexAt(-50f, 0f, 260f, 26))
        assertEquals(25, WaveMath.indexAt(999f, 0f, 260f, 26))
        assertEquals(3, WaveMath.indexAt(35f, 0f, 260f, 26))
        assertEquals(35f, WaveMath.centerOf(3, 0f, 260f, 26), 0.001f)
        assertEquals(1f, WaveMath.pull(100f, 100f, 30f), 0.0001f)
        assertTrue(WaveMath.pull(130f, 100f, 30f) in 0.5f..0.7f)
        assertTrue(WaveMath.pull(400f, 100f, 30f) < 0.001f)
    }

    @Test
    fun timeInWords() {
        assertEquals("nine" to "forty-one", TimeWords.of(9, 41))
        assertEquals("nine" to "oh five", TimeWords.of(21, 5))
        assertEquals("twelve" to "o'clock", TimeWords.of(0, 0))
        assertEquals("twelve" to "fifteen", TimeWords.of(12, 15))
        assertEquals("one" to "thirty", TimeWords.of(13, 30))
    }

    @Test
    fun waveSpreadKeepsLettersInOrder() {
        val ys = (0 until 27).map { WaveMath.spreadY(it * 17f, 200f, 60f, 1.1f) }
        assertTrue(ys.zipWithNext().all { (a, b) -> b > a })
        // Neighbors of the touch get more room than letters far away.
        assertTrue(ys[12] - ys[11] > ys[26] - ys[25])
        assertEquals(200f, WaveMath.spreadY(200f, 200f, 60f, 1.1f), 0.001f)
    }

    @Test
    fun oldDefaultsMoveOnceAndOwnChoicesStay() {
        // A file from before decision 26: the old defaults written out.
        val old = BallistaJson.decodeFromString(
            Settings.serializer(),
            """{"themeId":"ballista","look":{"labelSize":22.0},"haptics":{"strength":0.7}}""",
        ).migrated()
        assertEquals(18f, old.look.labelSize)
        assertEquals(1f, old.haptics.strength)
        assertEquals(Settings.DEFAULTS_VERSION, old.defaultsVersion)
        // Still the Ballista theme, not "Custom".
        assertEquals("ballista", old.activeTheme()?.id)

        val chosen = BallistaJson.decodeFromString(
            Settings.serializer(),
            """{"look":{"labelSize":24.0},"haptics":{"strength":0.4}}""",
        ).migrated()
        assertEquals(24f, chosen.look.labelSize)
        assertEquals(0.4f, chosen.haptics.strength)

        // Runs once: a later 22 chosen by hand stays 22.
        val later = chosen.copy(look = chosen.look.copy(labelSize = 22f)).migrated()
        assertEquals(22f, later.look.labelSize)
    }

    @Test
    fun noticePreviewText() {
        assertEquals("Anna: Are we on?", Notice("k", "Anna", "Are we on?", 0, true).preview)
        assertEquals("3 new messages", Notice("k", "3 new messages", "", 0, true).preview)
        assertEquals("", Notice("k", "", "", 0, true).preview)
    }

    @Test
    fun wallpaperAccentKeepsHueAndReads() {
        // A gray wallpaper with an orange second color: orange wins.
        val orange = WallpaperAccent.from(listOf(0xFF808080.toInt(), 0xFFB5651D.toInt()), darkText = false)!!
        val (h, s, l) = WallpaperAccent.hsl(orange)
        assertTrue(h in 20f..35f)
        assertTrue(s >= 0.5f)
        assertEquals(0.7f, l, 0.01f)
        // On a light wallpaper the same hue comes out deep enough for dark text.
        assertEquals(0.36f, WallpaperAccent.hsl(WallpaperAccent.from(listOf(0xFFB5651D.toInt()), darkText = true)!!).third, 0.01f)
        // Nothing colorful: no accent, the caller uses the system palette.
        assertNull(WallpaperAccent.from(listOf(0xFF101010.toInt(), 0xFFEEEEEE.toInt()), darkText = false))
        assertNull(WallpaperAccent.from(emptyList(), darkText = false))
        // HSL round trip.
        val c = 0xFF3B4A6B.toInt()
        val (ch, cs, cl) = WallpaperAccent.hsl(c)
        assertEquals(c, WallpaperAccent.argbFromHsl(ch, cs, cl))
    }

    @Test
    fun secondDefaultsStep() {
        fun read(json: String) = BallistaJson.decodeFromString(Settings.serializer(), json).migrated()
        val ballista = read("""{"themeId":"ballista","defaultsVersion":1,"look":{"labelSize":18.0,"clock":"LARGE","font":"SANS","accent":"WALLPAPER"}}""")
        assertEquals(ClockStyle.DUO, ballista.look.clock)
        assertEquals(FontChoice.CONDENSED, ballista.look.font)
        assertEquals(AccentSource.WALLPAPER_COLOR, ballista.look.accent)
        assertEquals("ballista", ballista.activeTheme()?.id)
        // Halo keeps its own clock and type; only the accent moves, and it still matches.
        val halo = BuiltInThemes.all.first { it.id == "halo" }
        val oldHalo = halo.look.copy(accent = AccentSource.WALLPAPER)
        val migrated = Settings(look = oldHalo, themeId = "halo", defaultsVersion = 1).migrated()
        assertEquals(halo.look, migrated.look)
        // A hand-picked Large clock after the step stays.
        assertEquals(ClockStyle.LARGE, ballista.copy(look = ballista.look.copy(clock = ClockStyle.LARGE)).migrated().look.clock)
    }

    @Test
    fun wcagContrast() {
        assertEquals(21f, Contrast.ratio(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01f)
        assertEquals(1f, Contrast.ratio(0xFF777777.toInt(), 0xFF777777.toInt()), 0.001f)
        // A known pair: #767676 on white is the classic 4.54:1.
        assertEquals(4.54f, Contrast.ratio(0xFF767676.toInt(), 0xFFFFFFFF.toInt()), 0.02f)
        // Nudging keeps the hue and reaches the target, on dark and on light.
        val blue = 0xFF3B6FB6.toInt()
        for (bg in listOf(0xFF101418.toInt(), 0xFF2B3A5C.toInt(), 0xFFF2EFE8.toInt(), 0xFF3B6FB6.toInt())) {
            val c = Contrast.atLeast(blue, bg, 4.5f)
            assertTrue(Contrast.ratio(c, bg) >= 4.5f)
            if (WallpaperAccent.hsl(c).second > 0.05f) assertEquals(WallpaperAccent.hsl(blue).first, WallpaperAccent.hsl(c).first, 2f)
        }
    }

    @Test
    fun glyphMaskFindsGlyphsAndRefusesBlobs() {
        val n = 64
        val c = (n - 1) / 2f
        fun icon(f: (Int, Int, Float) -> Int) = IntArray(n * n) { i ->
            val x = i % n
            val y = i / n
            f(x, y, kotlin.math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / n)
        }
        // Line art: a small white ring on transparent.
        val ring = icon { _, _, r -> if (r in 0.18f..0.24f) 0xFFFFFFFF.toInt() else 0 }
        assertTrue(GlyphMask.fromAlpha(ring, n) != null)
        // Fully opaque: no glyph by transparency.
        assertNull(GlyphMask.fromAlpha(IntArray(n * n) { 0xFF3A76F0.toInt() }, n))
        // A white square on a teal disc: found by brightness, in the middle only.
        val flat = icon { x, y, r ->
            when {
                r > 0.49f -> 0
                x in 24..40 && y in 24..40 -> 0xFFFFFFFF.toInt()
                else -> 0xFF1F8A70.toInt()
            }
        }
        val m = GlyphMask.fromLuminance(flat, n)!!
        assertTrue((m[32 * n + 32].toInt() and 0xFF) > 200)
        assertTrue((m[32 * n + 12].toInt() and 0xFF) < 30)
        // A plain disc has nothing to find.
        assertNull(GlyphMask.fromLuminance(icon { _, _, r -> if (r > 0.49f) 0 else 0xFF1F8A70.toInt() }, n))
    }

    @Test
    fun legacyTrueBlackSplitsIntoItsParts() {
        val l = com.xblackbytesx.ballista.settings.Look(trueBlack = true).withLegacyBlackSplit()
        assertTrue(l.blackMenus && l.blackFolders && l.blackSettings && l.monoBlackPlate && !l.trueBlack)
        val m = com.xblackbytesx.ballista.settings.Settings(look = com.xblackbytesx.ballista.settings.Look(trueBlack = true)).migrated()
        assertTrue(m.look.blackMenus && !m.look.trueBlack)
        // Untouched when it was off.
        assertEquals(com.xblackbytesx.ballista.settings.Look(), com.xblackbytesx.ballista.settings.Look().withLegacyBlackSplit())
    }

    @Test
    fun settingsFileRoundTripsAndRefusesBadFiles() {
        val s = com.xblackbytesx.ballista.settings.Settings(
            favorites = listOf("pkg/Main#0", "folder:x"),
            hidden = setOf("pkg/Other#0"),
            renamed = mapOf("pkg/Main#0" to "Mine"),
            seeded = true,
        ).migrated()
        val r = SettingsCodec.decode(SettingsCodec.encode(s, "0.1.0")).getOrThrow()
        assertEquals(s, r.settings)
        assertEquals("0.1.0", r.fromVersion)
        assertEquals(2, r.homeItems)
        // Imported settings never re-seed, and are brought into range.
        val wild = SettingsCodec.encode(s.copy(seeded = false, look = s.look.copy(labelSize = 400f, trueBlack = true)), "0.0.1")
        val w = SettingsCodec.decode(wild).getOrThrow().settings
        assertTrue(w.seeded)
        assertEquals(40f, w.look.labelSize, 0f)
        assertTrue(w.look.blackMenus && !w.look.trueBlack)
        // A newer format, a theme file and junk are refused with a reason.
        assertTrue(SettingsCodec.decode(SettingsCodec.encode(s, "9").replace("\"ballistaSettings\": 1", "\"ballistaSettings\": 2")).isFailure)
        assertTrue(SettingsCodec.decode("""{"ballistaTheme": 1, "name": "x", "look": {}}""").isFailure)
        assertTrue(SettingsCodec.decode("not json").isFailure)
    }

    @Test
    fun monochromeBecomesTheDefaultOnlyForUntouchedLooks() {
        val ballista = com.xblackbytesx.ballista.settings.BuiltInThemes.default
        val old = Settings(look = ballista.look.copy(themedIcons = false), themeId = ballista.id, defaultsVersion = 2).migrated()
        assertTrue(old.look.themedIcons)
        assertEquals("ballista", old.activeTheme()?.id)
        // A look the owner changed keeps its icons.
        val mine = Settings(look = ballista.look.copy(themedIcons = false, labelSize = 24f), themeId = ballista.id, defaultsVersion = 2).migrated()
        assertTrue(!mine.look.themedIcons)
        // Other built-in themes kept their icons.
        val halo = com.xblackbytesx.ballista.settings.BuiltInThemes.all.first { it.id == "halo" }
        assertTrue(!halo.look.themedIcons)
        assertEquals("halo", Settings(look = halo.look, themeId = "halo", defaultsVersion = 2).migrated().activeTheme()?.id)
    }
}
