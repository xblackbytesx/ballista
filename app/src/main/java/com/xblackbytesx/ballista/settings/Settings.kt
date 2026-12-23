package com.xblackbytesx.ballista.settings

import kotlinx.serialization.Serializable

/**
 * Everything Ballista remembers, in one JSON document (decision 6). New
 * fields always get a default so older files keep loading; unknown fields
 * are ignored so a newer file still opens in an older build.
 */
@Serializable
data class Settings(
    /** What the screen looks like. Applying a theme copies its look here. */
    val look: Look = BuiltInThemes.default.look,
    /** The theme [look] came from, or null for a hand-made look. */
    val themeId: String? = BuiltInThemes.default.id,
    /** Themes the owner saved or imported. */
    val customThemes: List<Theme> = emptyList(),
    /**
     * What the home screen shows, in order: app keys
     * ([com.xblackbytesx.ballista.apps.AppKey.id]) and folders as
     * `folder:<id>` (decision 19).
     */
    val favorites: List<String> = emptyList(),
    /** The owner's folders; every one sits on the home screen. */
    val folders: List<Folder> = emptyList(),
    /** App keys that never show in the list (decision 9). */
    val hidden: Set<String> = emptySet(),
    /** App key to the owner's own label. */
    val renamed: Map<String, String> = emptyMap(),
    val home: HomeSettings = HomeSettings(),
    val gestures: GestureSettings = GestureSettings(),
    val haptics: HapticSettings = HapticSettings(),
    val search: SearchSettings = SearchSettings(),
    /** Seeded with a few favorites on the very first start. */
    val seeded: Boolean = false,
    /**
     * Which round of default changes this file has seen (decision 26).
     * Missing in older files, so it reads as 0 and [migrated] runs.
     */
    val defaultsVersion: Int = 0,
) {
    /**
     * Moves values still at an old default to the new one, once. A value
     * the owner changed is never touched: it no longer equals the old default.
     */
    fun migrated(): Settings {
        var s = this
        if (s.defaultsVersion < 1) {
            // 2026-12-09: app names 22 -> 18, haptics at full strength.
            s = s.copy(
                look = if (s.look.labelSize == 22f) s.look.copy(labelSize = 18f) else s.look,
                haptics = if (s.haptics.strength == 0.7f) s.haptics.copy(strength = 1f) else s.haptics,
            )
        }
        if (s.defaultsVersion < 2) {
            // 2026-12-09: the Ballista theme moves to the Duo clock and condensed type,
            // and the wallpaper accent to the wallpaper's own color (decision 28).
            val ballista = s.themeId == BuiltInThemes.default.id
            val theme = BuiltInThemes.all.firstOrNull { it.id == s.themeId }
            val l = s.look
            s = s.copy(
                look = l.copy(
                    clock = if (ballista && l.clock == ClockStyle.LARGE) ClockStyle.DUO else l.clock,
                    font = if (ballista && l.font == FontChoice.SANS) FontChoice.CONDENSED else l.font,
                    accent = if (l.accent == AccentSource.WALLPAPER && (theme == null || theme.look.accent == AccentSource.WALLPAPER_COLOR)) {
                        AccentSource.WALLPAPER_COLOR
                    } else {
                        l.accent
                    },
                ),
            )
        }
        if (s.defaultsVersion < 3) {
            // 2026-12-09: monochrome icons are the default (decision 36). Only an
            // untouched Ballista look moves; anything the owner changed stays.
            if (s.themeId == BuiltInThemes.default.id && s.look == BuiltInThemes.default.look.copy(themedIcons = false)) {
                s = s.copy(look = s.look.copy(themedIcons = true))
            }
        }
        // Not a default change, so on every read: an old true black becomes its four parts,
        // in saved themes too, or the look would stop matching the theme it came from.
        s = s.copy(
            look = s.look.withLegacyBlackSplit(),
            customThemes = s.customThemes.map { it.copy(look = it.look.withLegacyBlackSplit()) },
        )
        return s.copy(defaultsVersion = DEFAULTS_VERSION)
    }

    companion object {
        const val DEFAULTS_VERSION = 3
    }

    /** The theme the look still matches, if any (a tweak makes it "Custom"). */
    fun activeTheme(): Theme? = allThemes().firstOrNull { it.id == themeId && it.look == look }

    fun allThemes(): List<Theme> = BuiltInThemes.all + customThemes
}

@Serializable
data class Theme(
    val id: String,
    val name: String,
    val look: Look,
    val builtIn: Boolean = false,
)

/**
 * The visual half of the settings: everything a theme carries (decision 7).
 * Sizes are in sp/dp so a theme looks the same on any phone.
 */
@Serializable
data class Look(
    val text: TextTone = TextTone.AUTO,
    val accent: AccentSource = AccentSource.WALLPAPER_COLOR,
    /** ARGB, used when [accent] is [AccentSource.CUSTOM]. */
    val accentColor: Long = 0xFF8AB4F8,
    val font: FontChoice = FontChoice.CONDENSED,
    val clock: ClockStyle = ClockStyle.DUO,
    /** Where the clock sits: right above the apps (Niagara style) or at the top. */
    val clockPlacement: ClockPlacement = ClockPlacement.ABOVE_APPS,
    val clockWeight: Int = 300,
    val clockScale: Float = 1f,
    val showDate: Boolean = true,
    val labelSize: Float = 18f,
    val labelWeight: Int = 400,
    /** Extra space between rows on the home screen and in the list, in dp. */
    val rowSpacing: Float = 6f,
    val showIcons: Boolean = true,
    val iconSize: Float = 34f,
    /** Package of an ADW/Nova-style icon pack, or null for the apps' own icons. */
    val iconPack: String? = null,
    val iconShape: IconShape = IconShape.SYSTEM,
    /**
     * Monochrome icons (decision 30): per app the icon pack's icon, else the
     * app's own monochrome layer, else one made from its icon ([monoGenerate]).
     */
    val themedIcons: Boolean = true,
    /** The glyph's color: a contrast-safe shade of the accent, or plain white or black. */
    val monoColor: MonoColor = MonoColor.ACCENT,
    /** Glyphs sit on a plate in the icon shape; off, they stand on the wallpaper alone. */
    val monoPlate: Boolean = true,
    /** Make a glyph for apps that ship none (a monogram when the icon has no clear glyph). */
    val monoGenerate: Boolean = true,
    /** Glyph plates in pure black instead of a tint of the accent (decision 33). */
    val monoBlackPlate: Boolean = false,
    /** Pure black long-press and home menus, for OLED screens (decisions 31, 33). */
    val blackMenus: Boolean = false,
    /** Pure black folder panels (decision 33). */
    val blackFolders: Boolean = false,
    /** Pure black settings pages (decision 33). The list has its own [listDim] (decision 32). */
    val blackSettings: Boolean = false,
    /** Legacy single switch (decision 31), split by [withLegacyBlackSplit]; always false once read. */
    val trueBlack: Boolean = false,
    /** Where a letter's apps sit while the thumb is on the wave (decision 33). */
    val waveFocus: WaveFocus = WaveFocus.CENTER,
    /** Which edge the alphabet wave sits on; the list aligns to the other. */
    val hand: Hand = Hand.RIGHT,
    /** Where the alphabet strip sits, 0 = as high as it goes, 1 = as low (decision 25). */
    val wavePosition: Float = 0.8f,
    /** How much of the alphabet shows while it is not touched, 0 to 1. */
    val waveIdleAlpha: Float = 0.28f,
    /** Darkening over the wallpaper on the home screen, 0 to 1. */
    val homeDim: Float = 0f,
    /** Darkening over the wallpaper behind the app list and search, 0 to 1. */
    val listDim: Float = 0.45f,
    /** Blur the wallpaper behind the app list (cross-window blur, decision 12). */
    val listBlur: Boolean = true,
)

@Serializable enum class TextTone { AUTO, LIGHT, DARK }

/**
 * WALLPAPER_COLOR: the wallpaper's own dominant color, made legible
 * (decision 28). WALLPAPER: the system palette (Material You).
 */
@Serializable enum class AccentSource { WALLPAPER_COLOR, WALLPAPER, CUSTOM, MONO }

@Serializable enum class FontChoice { SANS, CONDENSED, SERIF, MONO, SMALLCAPS }

/** Clock styles (decision 21). WORDS spells the time in English and shows digits in other languages. */
@Serializable enum class ClockStyle { LARGE, STACKED, SMALL, DUO, OUTLINE, SEGMENT, ANALOG, WORDS, HIDDEN }

@Serializable enum class ClockPlacement { ABOVE_APPS, TOP }

/** Where the focused letter's apps sit while sliding the wave: mid-screen for the thumb, or at the top. */
@Serializable enum class WaveFocus { CENTER, TOP }

/** The old single true black switch (decision 31) as its four parts (decision 33). */
fun Look.withLegacyBlackSplit(): Look =
    if (!trueBlack) this else copy(trueBlack = false, blackMenus = true, blackFolders = true, blackSettings = true, monoBlackPlate = true)

/**
 * A folder on the home screen (decision 19). With a [cover], a tap opens
 * the cover app and a sideways swipe opens the folder; without one, a tap
 * opens the folder.
 */
@Serializable
data class Folder(
    val id: String,
    val name: String,
    /** App keys, in the order the panel shows them. */
    val apps: List<String> = emptyList(),
    /** App key of the cover, or null. */
    val cover: String? = null,
    /** Which name the home screen shows for it. */
    val label: FolderLabel = FolderLabel.FOLDER,
) {
    val homeId: String get() = FOLDER_PREFIX + id

    companion object {
        const val FOLDER_PREFIX = "folder:"
    }
}

@Serializable enum class FolderLabel { FOLDER, COVER }

@Serializable enum class MonoColor { ACCENT, PLAIN }

@Serializable enum class IconShape { SYSTEM, CIRCLE, SQUIRCLE, ROUNDED, SQUARE, TEARDROP }

@Serializable enum class Hand { RIGHT, LEFT }

@Serializable
data class HomeSettings(
    /** Upcoming events under the clock (decision 13). Needs READ_CALENDAR. */
    val agenda: Boolean = false,
    val agendaDays: Int = 2,
    val agendaMax: Int = 3,
    /** Calendar ids the owner switched off here (all others show). */
    val agendaHiddenCalendars: Set<Long> = emptySet(),
    /** Vertical position of the home block (clock and apps, or just the apps), 0 = top, 1 = bottom. */
    val favoritesBias: Float = 0.72f,
    /** Home is full screen: the status bar shows only on a swipe from the top edge (decision 38). */
    val hideStatusBar: Boolean = true,
    /** A dot on apps with notifications (decision 27). Needs notification access. */
    val notificationDots: Boolean = true,
    /** The latest notification's text under the app's name on home. */
    val notificationPreviews: Boolean = true,
)

@Serializable
data class GestureSettings(
    val swipeUp: GestureAction = GestureAction.SEARCH,
    val swipeDown: GestureAction = GestureAction.NOTIFICATIONS,
    val doubleTap: GestureAction = GestureAction.NONE,
)

@Serializable enum class GestureAction { NONE, SEARCH, APP_LIST, NOTIFICATIONS, SETTINGS }

@Serializable
data class HapticSettings(
    val enabled: Boolean = true,
    /** Scales every effect, 0.1 to 1. */
    val strength: Float = 1f,
    /** Crisp ticks through the Vibrator, or the phone's own tuned feedback. */
    val engine: HapticEngine = HapticEngine.RICH,
)

@Serializable enum class HapticEngine { RICH, SYSTEM }

@Serializable
data class SearchSettings(
    /** Show the keyboard right away when search opens. */
    val autoKeyboard: Boolean = true,
    /** Launch the only match as soon as there is exactly one. */
    val autoLaunch: Boolean = false,
    /** Hidden apps turn up in search results (marked), never in the list. */
    val includeHidden: Boolean = false,
    /** Web search; `%s` is replaced by the query. Opens in the default browser. */
    val webUrl: String = DEFAULT_WEB_URL,
) {
    companion object {
        const val DEFAULT_WEB_URL = "https://duckduckgo.com/?q=%s"

        /** A web address with a place for the query; nothing else is ever opened with what was typed. */
        fun isWebUrl(url: String): Boolean =
            "%s" in url && (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))
    }
}
