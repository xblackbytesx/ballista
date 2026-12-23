# Ballista: agent guide and decision register

A fast, minimal, open source home screen for Android: a clock, an agenda,
a short list of favorites, and an alphabet along the edge that reaches
every other app. This file is the contract: the decisions and why they
were made. Record new decisions here when they are made, with the date
and the reason, and keep it true to the code. Never use em dashes.

## Status

Version 0.2.1, prepared 2026-12-23 (0.1.0 and 0.2.0 were released 2026-12-09). The owner runs it daily
on a phone (Android 16+, GrapheneOS); the logic is unit tested and the
screens are checked as Robolectric screenshots. Parts that depend on a
particular phone or setup (Private Space, work profiles, icon packs,
blur, the notification gesture) have had less real-world use than the
everyday home screen, wave, folders, notifications and looks.

Built:
- Home: clock (nine styles, right on top of the apps or at the top),
  date, agenda from the calendar provider, favorites and folders with
  covers, notification dots and previews; long press on empty space for
  Wallpaper, Move apps, Folders and Settings; full screen (status bar hidden).
- The alphabet wave with haptic ticks, the app list with letter headers,
  search (apps, then web), Private Space (lock, unlock, its apps), work
  profile apps (badged).
- App menu: shortcuts, Add to home, Rename, Folders, Hide, App info,
  Uninstall.
- Folders (added 2026-12-09): suggested Communication, Browsers,
  Entertainment and Tools (created only when picked), blank folders,
  covers, a panel per folder, editing in Settings > Home screen > Folders.
- Themes: six built in, save the current look, export and import as files.
- Look, Icons (packs, shapes, monochrome icons for every app), Home screen (favorites order,
  position, agenda), Search and gestures, Haptics, Hidden apps, About.

## How it is built

- One app module (`:app`) and `:baselineprofile` (records a Baseline
  Profile on a phone over adb: `make baseline-profile ADB_DEVICE=ip:port`;
  the result goes in `app/src/main/generated/baselineProfiles/` and is
  committed).
- `make test | build | release | install | lint | screenshots | keystore`, all in
  Docker (`docker/`). CI (`.github/workflows/android.yml`) runs the tests
  and builds a debug APK on every push and a signed release APK on a
  `vX.Y.Z` tag, attached to the GitHub release for Obtainium.
- The Gradle wrapper (`./gradlew`, 9.9.4, distribution pinned by
  SHA-256, jar checked in CI by `wrapper-validation`) is for Android
  Studio and builds without Docker. Docker and CI install Gradle
  themselves and call `gradle`; keep the wrapper's version in step with
  `GRADLE_VERSION` in `docker/Dockerfile` and the workflow
  (`./gradlew wrapper --gradle-version X --gradle-distribution-sha256-sum ...`).
- Toolchain: AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00 (Compose
  1.13, Material3 1.5), compileSdk 37.2 (Compose 1.13 requires 37.1+),
  targetSdk 37, minSdk 36, JDK 21, Gradle 9.9.4, Robolectric 4.18.1
  (tests at SDK 36), Roborazzi 1.82.0.
- Package map (`com.xblackbytesx.ballista`):
  - `apps/` the catalog (`AppRepository`), keys, search, sections, and
    every outbound action (`AppActions`).
  - `icons/` icon packs (`AppFilter`, `IconPacks`), shapes, `IconLoader`.
  - `settings/` the settings model, built-in themes, store, theme files.
  - `calendar/`, `haptics/`, `system/` (wallpaper colors).
  - `ui/` `LauncherScreen` (the one screen), `wave/`, `list/`, `home/`,
    `menu/`, `common/`, `theme/`, `settings/`.
- Tests: `LogicTest` (pure JVM), `AndroidLogicTest`, `MonoIconsTest`,
  `BehaviorTest` (gestures and late data) and `ScreenshotTest`
  (Robolectric); shared stand-ins in `Fakes.kt` and `Fixtures.kt`. Screenshots land in `app/build/screenshots` or
  `build-output/screenshots`; review them by eye after UI changes.

## Decisions

Settled 2026-12-09 when the project started:

1. **Name and license.** Ballista, AGPL-3.0-or-later from the first
   commit; `LICENSE` is the verbatim text. An open answer to the
   Niagara-style minimal launcher: the genre's layout and gestures, our
   own code, name, icon and look. No Google services, no network
   permission at all.
2. **Application id `com.xblackbytesx.ballista`** (`.debug` for debug
   builds so both install side by side).
3. **Android 16 (API 36) and newer only.** No compatibility code. Newer
   APIs are used where they change the experience: Private Space
   (`LauncherUserInfo`, quiet mode, `ACCESS_HIDDEN_PROFILES`), haptic
   composition primitives and the Android 14 feedback constants,
   cross-window blur, predictive back, edge-to-edge.
4. **No dependency injection framework.** `BallistaApp` builds the few
   long-lived objects once; activities reach them through `ballista`.
5. **The app catalog comes from `LauncherApps`** for every profile,
   refreshed by its callback and the profile broadcasts, never polled.
   An app's key is `package/class#profileSerial`, stable across restarts.
   A per-package generation counter (bumped on every change) invalidates
   icon caches; no per-app package manager calls at load.
6. **Settings are one JSON document** (`files/settings.json`) through
   DataStore with kotlinx.serialization. Every field has a default and
   unknown keys are ignored, so files move between versions both ways. A
   file that does not parse is replaced, never a crash at Home. The first
   value is read synchronously at process start so the first frame is
   already in the right look.
7. **Themes are complete looks.** `Look` holds everything visual (type,
   clock, colors, icons, layout, dim and blur); a theme is a named `Look`.
   Applying one copies it into the settings; any tweak afterwards makes
   the look "Custom" (shown as such) until saved as a new theme.
   Behavior (favorites, gestures, haptics, search) is not part of a theme.
   Built in: Ballista, Monolith, Paper, Terminal, Halo, Void (decision 31).
8. **Theme files** are `{"ballistaTheme": 1, "name", "look"}` JSON
   (`*.ballista-theme.json`), exported and imported through the system
   file picker. A newer format version is refused; numbers are clamped to
   the ranges the settings offer; unknown enum values fall back to the
   default.
9. **Hidden apps** leave the list and the home screen but stay findable:
   Settings > Hidden apps lists every one with Unhide, and an opt-in
   search setting shows them (marked) in results. The first start puts
   the default dialer, messages, browser and camera on home, resolved
   through system defaults, never by package name.
10. **Search** ranks prefix, word start, initials, substring, then a
    loose in-order match (3+ letters); accents and case never matter;
    renamed apps are found by both names. The last row searches the web
    with a configurable URL (DuckDuckGo by default) in the default
    browser. Go opens the top result.
11. **Swipe down for notifications** uses the hidden
    `StatusBarManager.expandNotificationsPanel` by reflection, with
    `EXPAND_STATUS_BAR`. There is no public API; if a release blocks it,
    the gesture rejects with a haptic and does nothing.
12. **Legibility follows the wallpaper.** Text tone (light or dark) comes
    from `WallpaperColors` hints, the accent from Material You dynamic
    colors, both live. Light text gets a soft shadow. Behind the open
    list the wallpaper is dimmed and, when the phone allows cross-window
    blur, blurred through `Window.setBackgroundBlurRadius` driven by the
    list's progress. The public wallpaper zoom API does not exist, so
    there is no zoom.
13. **The agenda** reads `CalendarContract.Instances` (whatever sync
    adapter feeds it: DAVx5, Etar, Fossify), with READ_CALENDAR asked
    only when switched on. It refreshes on provider changes (observer)
    and every minute; declined and invisible calendars are skipped, and
    calendars can be switched off one by one.
14. **Icon packs use the ADW/Nova `appfilter.xml` format** (the one every
    pack ships): items, calendar icons (prefix + day of month), and
    iconback/iconmask/iconupon/scale for apps a pack does not cover.
    Packs are found through the six theme intent actions.
15. **Icons render once per look** into hardware bitmaps at the exact
    drawn size, off the main thread (four at a time), in an LRU keyed by
    app, version, look and day. Adaptive icons can take our own shapes
    (circle, squircle, rounded, square, teardrop); monochrome icons are
    decision 30; work and Private Space apps
    keep the system badge.
16. **Haptics** have two engines. Crisp (default): Vibrator composition
    primitives (low tick per letter, click at thresholds, rise and click
    on long press) with touch usage, so the system's Touch feedback switch
    still applies; used only when the phone supports every primitive.
    Phone default: `performHapticFeedback` with the Android 14 constants.
    Strength scales every effect; letter ticks are rate limited (14 ms).
17. **The alphabet wave** shows the letters present, faint at rest
    (theme setting). Touching it opens the list; letters near the finger
    bulge along a Gaussian, the current one grows and takes the accent,
    and every new letter ticks and jumps the list. Touch position and the
    wave's presence are read only in the draw phase. It excludes itself
    from the back gesture (the system honors up to 200 dp per edge).
18. **One screen, one progress value.** Home and the list are one
    composition driven by a single 0..1 value: swipe up follows the
    finger, pulling down at the top of the list follows it closed,
    predictive back previews closing, Home closes, leaving the app snaps
    back. The list stays composed and is placed off screen while closed,
    so opening it builds nothing.

Added 2026-12-09, second session (folders and clocks):

19. **Folders live on the home screen.** `Settings.favorites` is the home
    order and holds app keys and `folder:<id>` entries; `Settings.folders`
    holds each folder's name, member keys, optional cover and which name
    home shows (folder or cover). A folder always stays on home and
    leaves it only by being deleted. With a cover, a tap opens the cover
    app and a sideways swipe (56 dp, ticking at the threshold and back)
    opens the folder panel; without one, a tap opens the panel and the
    icon is a 2x2 of its first apps. Long press offers Open and Edit; a
    TalkBack custom action opens it too. Members that are uninstalled or
    hidden are skipped, not removed, so they come back; a hidden cover
    counts as no cover. A cover is always a member: removing it clears
    the cover. An app can sit in several folders and on home as well.
20. **Suggested folders are opt-in and use no package lists.** Nothing
    is created unasked: Settings shows the suggestions as chips and each
    tap creates one, filled from the category apps declare
    (`ApplicationInfo.category`) and from intent handlers (web browsers,
    `smsto:`/`mailto:`/dial for communication, calculator, files and
    camera for tools). The default browser and SMS app become the cover.
    Suggestions are a start, edited afterwards; the rules are pure
    (`FolderSuggestions.matches`) and tested.
21. **Clock styles**: Large, Stacked, Small, Duo (bold accent hours),
    Outline, Segments (seven-segment, unlit segments faint), Analog,
    Words, Hidden. All take size, weight and colors from the look, so
    themes restyle them; the drawn ones map weight to line thickness.
    Words is English only and shows digits in other languages until the
    strings are translated.
22. **The clock sits right on top of the apps** by default (Niagara
    style): clock, date and agenda move with the favorites as one block,
    placed by the home position slider. "At the top" keeps the first
    version's layout. The placement is part of the look, so themes carry
    it.

Added 2026-12-09, third session (the wave's feel, after the owner
compared it with Niagara):

23. **The wave is wide, sticky and focused.** The strip is a compact
    column of 17 dp per letter (about 460 dp for a full alphabet) placed
    a bit below the middle (vertical bias 0.3), not the full screen
    height. The crest stands 104 dp in from the edge with a 60 dp bell,
    letters grow up to 2.35x, and the letters part vertically around the
    thumb (`WaveMath.spreadY`, strength 0.75, order-preserving) so the
    big ones never overlap. Once grabbed, the wave sticks to the thumb:
    the gesture keeps tracking outside the strip, the letter follows the
    thumb's height (clamped at the ends), and pulling inward drags the
    crest along (up to 200 dp, widening the bell) and springs back on
    release. While the thumb is down the list shows only the current
    letter's header and apps (`ListModel.focus`); letting go brings the
    full list back at that letter. Rows fade and slide between the two
    (`animateItem`). Tuning constants sit at the bottom of
    `AlphabetWave.kt`; device feel decides them.

24. **Wave frames stay cheap, and smoothness is judged on an optimized build.**
    After the owner saw a poor frame rate while sliding (on the debug
    APK): the focused list is a `derivedStateOf` read only inside
    `AppList`, so a letter change recomposes the list and nothing else;
    the jump uses `requestScrollToItem` (applied in the same layout pass,
    no coroutine); rows only fade in (no fade-out, no placement
    animation, which kept the old letter's rows alive and animated every
    row); and the wave canvas has its own unclipped layer, so a wave
    frame re-records only the letters. (Superseded by decision 34: the
    `fast` build type described next was removed.) A `fast` build type
    (`make fast`) is release-optimized (R8, not debuggable, Baseline
    Profile) but signed with the debug key under the `.debug` id, so it
    installs over the debug build; it is profileable for traces. Debug
    builds of Compose are far slower than release and are never the
    measure of smoothness.

Added 2026-12-09, fourth session (notifications and new defaults):

25. **The alphabet's position is a setting** (`Look.wavePosition`, 0 =
    highest, 1 = lowest, in Look > Layout as "Alphabet position"),
    default 0.8: the strip sits low, where the thumb rests. It is part of
    the look, so themes carry it.
26. **New defaults: app names 18, haptics at full strength.** Settings
    files store every value (`encodeDefaults`), so a changed default only
    reaches new installs. `Settings.defaultsVersion` plus
    `Settings.migrated()` moves a value still at the old default to the
    new one exactly once (labelSize 22 to 18, strength 0.7 to 1); a value
    the owner set by hand is left alone, and the Ballista theme still
    matches afterwards. Future default changes add a step there.
27. **Notification dots and previews** come from a
    `NotificationListenerService` (`NoticeListener`), active only once
    the owner grants notification access (Settings > Home screen >
    Notifications). Counted like app badges: no ongoing or
    foreground-service notifications, no group summaries, nothing on a
    channel whose dot the owner switched off (`Ranking.canShowBadge`);
    secret notifications count but show no text. Held in memory only
    (`NoticeStore`), never written or sent. Home shows a dot after the
    name and the newest one under it ("Anna: Are we on?"); a folder
    shows its members' together. Tapping the preview sends its content
    intent (and clears it when it is auto-cancel); swiping it sideways
    dismisses it, with a tick at the threshold, except on folder rows,
    where the sideways swipe opens the folder. The list shows dots only.
    Dots and previews have separate switches.

28. **New default look: Duo clock, condensed type, wallpaper-color
    accent** (2026-12-09). The accent defaults to `WALLPAPER_COLOR`: the
    wallpaper's own colors (`WallpaperColors` primary, secondary,
    tertiary, most prominent first), taking the first with real color
    (HSL chroma 0.1 or more), keeping its hue, bringing saturation to
    0.5-0.85 and setting lightness for the text tone (0.70 on dark
    wallpapers, 0.36 on light ones), in `WallpaperAccent`. A colorless
    wallpaper falls back to the system palette, which stays selectable as
    "System palette" (`WALLPAPER`, the decision 12 behavior). Paper and
    Halo use it too. Defaults step 2 in `Settings.migrated()`: on the
    Ballista theme Large becomes Duo and Sans becomes Condensed; the
    system-palette accent becomes the wallpaper color wherever the theme
    now uses it (or the look is hand-made).

29. **Theme previews sit on the real wallpaper.** Apps cannot read the
    wallpaper picture without extra permissions, but a window can ask
    the system to draw it behind itself (`FLAG_SHOW_WALLPAPER`, no
    permission). Settings sets that flag and a transparent window
    background only while the Themes page is up (other pages stay opaque,
    so the wallpaper is not composited for nothing). The page heading and
    buttons sit on panels; each card previews its theme over the part of
    the wallpaper behind it, with the real accent and text tone
    (`WallpaperTone` passed in) and the theme's own clock component at
    55 percent.

30. **Monochrome icons for every app, contrast-checked.** The
    "Monochrome icons" switch (`Look.themedIcons`) runs a chain per app
    (`MonoIcons`): the icon pack's icon as a glyph (line art such as
    Arcticons by its transparency, color packs by brightness), else the
    app's Android 13 monochrome layer, else, with "Make one for every
    app" (`monoGenerate`, default on), a glyph made from the app's icon
    (`GlyphMask`: the adaptive foreground's shape, or what differs in
    brightness from the icon's own background, read from a ring inside
    its edge), else its initial. A mask covering under 3 or over 55
    percent of the face is noise or a blob and is refused. Android 16
    QPR2 generates themed icons itself, but whether third-party
    launchers receive them is unverified, so Ballista does not rely on
    it. Colors (`monoColors`): with the accent, a deep (or on light
    wallpapers pale) plate in the accent's hue and a glyph shade held to
    4.5:1 on it; without a plate (`monoPlate`), 3:1 against the
    wallpaper's main color (WCAG 1.4.11; the wallpaper is a picture, so
    this is an approximation); "Plain" uses the text color. Every
    wallpaper-derived accent is held to 3:1 the same way (`Contrast`,
    WCAG 2.x relative luminance). Glyphs are made once per icon in the
    loader's background cache.
31. **True black** for OLED: menus, folder panels and settings in pure
    black (settings: black page, near-black panels), and black glyph
    plates. Split into separate switches by decision 33. The built-in
    Void theme turns all of it on, with accent glyphs on black circles.
32. **Each surface keeps its own darkness, and the clock's accent reads.**
    The list backdrop is only "Darken the wallpaper behind the list"
    (0 clear to 1 black), never forced by true black; the wallpaper blur
    is skipped only at 1, where nothing shows. Void sets it to 1 as a
    starting point. The clock uses `clockAccent`: a wallpaper accent is
    held to 3:1 (WCAG AA, large text) against every wallpaper color
    Android reports, not only the first (`Contrast.atLeastAll`); 4.5:1
    would bleach it to white on mid-tone wallpapers. A launcher cannot
    see the pixels under the clock, so when any reported color is under
    4.5:1 the accent digits (Duo hours, Words minutes) get a soft halo in
    the opposite tone. Drawn accents (Segment colon, Analog hand) use the
    same color without the halo.

Added 2026-12-09, release preparation:

33. **Each black surface is its own switch, and a wave letter sits
    mid-screen.** Look > Colors > True black has Menus (`blackMenus`),
    Folder panels (`blackFolders`) and Settings (`blackSettings`);
    Icons has Black plates (`monoBlackPlate`). The first single
    `trueBlack` field is still read: settings and theme files that have
    it on get all four (`withLegacyBlackSplit`, on every read and in
    `sanitized`). While sliding the wave, the focused letter's rows are
    centered vertically (`Look.waveFocus`, default `CENTER`, as Niagara
    does, in thumb reach; `TOP` is the earlier layout) through the
    list's `Arrangement.Center`, which only acts when the rows are
    shorter than the screen. On release the header's on-screen offset is
    read from the list's layout info and the full list scrolls to that
    letter at the same offset (`requestScrollToItem(row, -offset)`), so
    nothing moves under the thumb; near either end of the list it clamps.
34. **Two standard build types; release is the one to run.** The
    nonstandard `fast` type (decision 24) is gone. `debug` is for the
    debugger, tests and lint (`.debug` id, so it installs next to the
    app); everything else, the owner's phone included, uses `release`:
    R8, not debuggable, signed with the release key. `make keystore`
    writes the key and a git-ignored `keystore.properties`, so local
    `make release` builds carry the same signature as CI releases and
    Obtainium can take over updating them; without a key `make release`
    leaves an unsigned APK and says so. `keystore.properties` is a Java
    properties file: a backslash in a password must be written `\\`
    (`make keystore` does this). `buildToolsVersion` is pinned to the
    37.0.0 the image and CI install, so no build downloads another. CI attaches the R8 `mapping.txt`
    to each release, for reading crash traces. The APK carries no
    dependency metadata block (`dependenciesInfo`), which F-Droid and
    IzzyOnDroid reject. No Baseline Profile is recorded yet; until one
    is, release builds rely on the Compose libraries' own profiles.
35. **Settings export and import** (Settings > Backup). One JSON file,
    `{"ballistaSettings": 1, "app": "<version>", "settings": {...}}`
    (`SettingsCodec`), through the system file picker (no permission):
    look, saved themes, home items, folders, hidden and renamed apps,
    gestures, haptics, search and agenda choices. Permissions and the
    Home role are not settings and stay per install. Debug and release
    have different app ids and so separate settings; this file is how
    a setup moves between them or to another phone. Apps are stored by
    key (`package/class#profile`): the same in every build on one phone;
    elsewhere main-profile apps match and missing ones are skipped as
    usual. Import reads and checks the whole file first (newer format,
    a theme file or anything else is refused with a reason; numbers are
    clamped; old defaults and `trueBlack` migrate; `seeded` is set so
    first-start favorites are never added on top), then shows what it
    holds and replaces everything only after Replace.
36. **Monochrome icons are the default** (`Look.themedIcons = true`),
    so the Ballista theme starts with accent glyphs on plates. Defaults
    step 3 in `Settings.migrated()` switches it on only where the look
    is still the untouched Ballista theme (so it keeps matching and does
    not turn "Custom"); any changed look keeps its icons. Monolith and
    Halo pin `themedIcons = false`, their look before this change. The
    screenshot test icons follow the icon spec (plate and glyph in the
    theme's colors), so README pictures show the real default.
37. **Search hides while the wave holds a letter.** The search field
    fades out (120 ms, alpha in the draw phase) while the list is focused
    on one letter and fades back when the wave lets go; opened by swipe
    up or a search gesture it is always there. It keeps its slot instead
    of leaving the layout, so the list's viewport never changes height
    and decision 33's release keeps the letter exactly in place. The cost:
    a centered letter sits about half the field's height below the
    screen's true middle.

Added 2026-12-09, after the first release:

38. **The home block moves freely, and home is full screen.** Long press
    on empty space > Move apps enters a move mode: an overlay over
    everything (the wave included) takes one vertical drag anywhere and
    a tap or Back to finish; the block (the clock when it sits right on
    top, and the apps) shows a dashed accent outline. The drag is a
    `translationY` read in the draw phase; on lift it becomes
    `favoritesBias` (the same value as the Home screen slider, now
    freeform instead of 9 steps), measured against the two weighted
    spacers' heights. Within 20 dp of top, middle or bottom it snaps
    there with a threshold tick. The wave keeps its own position
    (`wavePosition`). `HomeSettings.hideStatusBar` (default on; a new
    field, so existing files get it without a migration) hides the
    status bar with transient-by-swipe behavior, reapplied when the
    window regains focus; Settings keeps its bar. Insets are the system
    bars united with the display cutout, so nothing slides under the
    camera when the bar is gone.

Added 2026-12-23, full review:

39. **Popouts open in the thumb's reach.** The owner could not reach the
    panel of a folder high on the home screen one-handed. Every popout
    (folder panel, app, folder and home menus) still starts beside its
    row, below it in the top half and above it in the bottom half. If its
    top is then more than 480 dp above the bottom edge, it slides down by
    exactly the missing distance, or as far as the screen allows when it
    is too tall (`CardPlacement`, pure and tested). So one already in
    reach never moves, and one from a high row or with many items comes
    down just enough. The reach is a length, not a share of the screen,
    because thumbs do not grow with phones; `THUMB_REACH` in `Menus.kt`
    is the one number to tune, and device feel decides it. From 600 dp
    smallest width (tablets, open foldables) nothing slides. The card
    glides from its row to its place, so it is clear what opened it, and
    is opaque, because it often covers rows of text.
40. **What the review settled.** Rules to keep:
    - The list groups apps by letter instead of splitting where the
      letter changes: the collator mixes letters (Æther among the As),
      and a repeated header key crashed Home.
    - State that running gestures or collectors write to is remembered
      without keys. A keyed `remember` hands the UI a new state while the
      gesture keeps the old one (favorites could be reordered only once
      per visit; "Open the only match" saw only the first catalog).
    - DataStore runs on its own IO scope, and the agenda is queried off
      the main thread, also when the provider reports a change.
    - Imported settings are made safe (`Settings.sanitized`): ids unique,
      folders on home, the search address http(s) with `%s`.
    - Notification and Private Space intents get our right to open a
      screen only while Ballista is visible.
    - An icon pack's update and the date are part of `IconSpec`
      (`PackStamp`), so its icons follow both without a restart.

## Roadmap

In order of the owner's stated interest:
- Per-app icon picker from a pack; bundled fonts (OFL) for themes.
- Double tap to lock (needs an accessibility service; opt-in).
- A widget slot under the clock; media controls.
- Translations; F-Droid / IzzyOnDroid (check their policies on
  AI-assisted code before submitting).

## Conventions

- American English in code, strings and docs; no em dashes.
- Every user-facing string in `res/values/strings.xml`.
- The launcher is Home: nothing may crash at startup or on a missing app,
  handler or profile. Guard every outbound call (`AppActions.guard`).
- Animations read state in layout or draw, never in composition.
- The owner does all git operations; hand over a commit message.
