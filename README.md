# Ballista

A fast, minimal home screen for Android. A clock, your next few events,
a short list of favorites and folders, and an alphabet along the edge that reaches
every other app in one slide. Open source, no Google services, no network.

[![Android](https://github.com/xblackbytesx/ballista/actions/workflows/android.yml/badge.svg)](https://github.com/xblackbytesx/ballista/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/xblackbytesx/ballista?sort=semver)](https://github.com/xblackbytesx/ballista/releases/latest)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](LICENSE)
[![Android 16+](https://img.shields.io/badge/Android-16%2B-3DDC84?logo=android&logoColor=white)](#install)
[![Obtainium](https://img.shields.io/badge/Get_it_on-Obtainium-7B61FF)](#install)

<table>
  <tr>
    <td><img src="docs/screenshots/home-ballista.png" alt="Home: the clock, the agenda and six favorites, with the alphabet faint on the right"></td>
    <td><img src="docs/screenshots/wave.png" alt="A thumb on the alphabet: a wide wave swells out around H and the list shows only the H apps"></td>
    <td><img src="docs/screenshots/menu.png" alt="The long-press menu of an app"></td>
  </tr>
  <tr>
    <td align="center">Home</td>
    <td align="center">The alphabet wave</td>
    <td align="center">Long press</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home-monolith.png" alt="The Monolith theme: a stacked thin clock and large text-only favorites"></td>
    <td><img src="docs/screenshots/home-terminal.png" alt="The Terminal theme: monospace type, green accent, a small clock"></td>
    <td><img src="docs/screenshots/settings-themes.png" alt="Settings, Themes: each theme previewed over your own wallpaper"></td>
  </tr>
  <tr>
    <td align="center">Monolith theme</td>
    <td align="center">Terminal theme</td>
    <td align="center">Themes</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home-notifications.png" alt="Home with folders and notifications: a missed call under Phone, a message under the Communication folder, dots after the names"></td>
    <td><img src="docs/screenshots/folder-panel.png" alt="The Browsers folder open after a sideways swipe: Vanadium marked as cover, Firefox and Mull"></td>
    <td><img src="docs/screenshots/clock-segment.png" alt="The Segments clock style above the home apps"></td>
  </tr>
  <tr>
    <td align="center">Folders and notifications</td>
    <td align="center">Swipe a cover sideways</td>
    <td align="center">Segments clock</td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/mono-icons.png" alt="Sample icons turned into monochrome glyphs: on accent plates, bare, plain, on a light wallpaper and on true black"></td>
    <td><img src="docs/screenshots/void-menu.png" alt="The Void theme: a pure black long-press menu over the list"></td>
    <td><img src="docs/screenshots/list.png" alt="The full app list with letter headers"></td>
  </tr>
  <tr>
    <td align="center">Monochrome icons</td>
    <td align="center">True black menu</td>
    <td align="center">All apps</td>
  </tr>
</table>

## Features

**Home**
- A clock right on top of your apps (or at the top, if you prefer) in
  nine styles: large, stacked, small, duo, outline, segments, analog,
  words, or none. The date, and an agenda of your next events
  from the calendars on the phone (DAVx5, Etar, Fossify, anything that
  syncs into Android's calendar). Tap the clock for alarms, an event to
  open it.
- Favorites in a single column, placed where your thumb reaches.
- Notification dots, and the newest message right under the app's name.
  Tap it to open, swipe it away to dismiss. Read on the phone only;
  Ballista has no network permission.
- Folders with covers: tap a folder to open its cover app, swipe it
  sideways for everything inside. Pick from suggested Communication,
  Browsers, Entertainment and Tools folders (filled from what your apps
  say about themselves), or make your own.
- Swipe up for search, down for notifications, double tap for whatever
  you choose.
- Long press an empty spot and pick Move apps to drag the clock and
  favorites anywhere up or down; they pull toward the top, middle and
  bottom. The alphabet stays put.
- Full screen at home: the status bar is hidden until you swipe down
  from the top edge (one switch to bring it back).

**Every app, one slide away**
- Slide along the alphabet at the edge: a wide wave swells out around
  your thumb and sticks to it, so you can drift up, down and inward and
  keep scrolling. While you slide, the list shows just that letter's
  apps, centered in thumb reach (or at the top), with a tick per letter;
  let go and the full list and search appear around them, nothing jumps.
- Search as you type: prefix, word start and initials ("om" finds
  Organic Maps), accents ignored. Go opens the top match; the last row
  searches the web with the engine you set (DuckDuckGo by default).
- Private Space and work profile apps, with lock and unlock right in the
  list.
- Export all your settings to one file and import them on another
  build or phone (Settings > Backup).
- Hide apps you don't want to see. They stay installed and are a tap
  away under Settings > Hidden apps, or in search if you allow it.
- Folders and menus open within reach of your thumb, also from the top
  rows.
- Long press for app shortcuts, Add to home, Rename, Folders, Hide, App
  info and Uninstall.

**Your look**
- The accent comes from your wallpaper's own dominant color, tuned to
  stay readable (or the system palette, a color you pick, or none).
- Monochrome icons for every app, on by default: your icon pack's (Arcticons looks
  great), the app's own, or one Ballista makes from its icon, in a
  contrast-checked shade of your wallpaper accent, on a plate or bare
  ([how they come out](docs/screenshots/mono-icons.png)).
- True black for OLED screens, surface by surface: menus, folder
  panels, settings and icon plates each have their own switch, and the
  app list its own darkness slider, from clear to black. The Void theme
  puts it all together.
- A readable clock: accent digits are held to WCAG contrast against the
  wallpaper's colors, with a soft halo when the wallpaper is mixed.
- Themes bundle a whole look: font, clock, colors, icon pack and shape,
  layout, dimming and blur. Six ship with Ballista; save your own, and
  export or import them as small files ([format](docs/themes.md)).
- Icon packs in the ADW/Nova format (Arcticons, Lawnicons and the rest),
  including calendar icons that show today's date.
- Icon shapes, or no icons at all.
- Text and accent follow your wallpaper, or set them yourself. The
  wallpaper blurs behind the open list.

**Feel**
- Crisp haptics on the phone's own vibration primitives: a light tick
  per letter, a click when a swipe commits, a rise and click on long
  press. Adjustable, or switch to your phone's default feedback.
- Predictive back and edge-to-edge. Release builds are fully optimized
  (R8, with the Compose libraries' startup profiles); a Baseline Profile
  of Ballista's own screens can be recorded with `make baseline-profile`.

You need Android 16 or newer. Ballista asks for the calendar only if you
turn the agenda on, reads notifications only if you grant notification
access for dots and previews (kept in memory, never stored), and has no
internet permission at all. It runs on
GrapheneOS and other Android builds without Google services.

## Install

Add `https://github.com/xblackbytesx/ballista` to
[Obtainium](https://github.com/ImranR98/Obtainium). It installs the signed
APK from the latest release and keeps it up to date. Every
[release](https://github.com/xblackbytesx/ballista/releases) has the APK
attached too.

Then open **Ballista settings** and tap **Make Ballista the Home app**.
Private Space and app shortcuts only open up to the Home app.

## Build

Everything runs in Docker, no local toolchain needed:

```sh
make keystore     # once: your release key (back it up; see Release signing)
make release      # the APK to use -> build-output/ballista-release.apk
make install      # adb install it on the connected phone
make build        # debug APK, for development only -> build-output/ballista-debug.apk
make test         # unit tests, Robolectric included
make screenshots  # every screen as a picture -> build-output/screenshots/
make lint
make baseline-profile ADB_DEVICE=192.168.1.50:5555   # record a Baseline Profile on your phone
```

Use the release build on your phone. Debug builds are debuggable and
unoptimized, and Compose in particular runs much slower in them; they
are for a debugger and tests only. Debug installs as
`com.xblackbytesx.ballista.debug`, next to the release app.

### Release signing

`make keystore` creates `keystore/release.jks` and a git-ignored
`keystore.properties`, so `make release` signs with the same key as the
GitHub releases and Obtainium can update a locally built install. If
you write `keystore.properties` by hand, double every backslash in the
passwords (`\\`): it is a Java properties file, where `\` is an escape. For
CI, add these as repository secrets (Settings > Secrets and variables >
Actions): `RELEASE_KEYSTORE_BASE64` (the printed `.base64` file),
`RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` (`ballista`) and
`RELEASE_KEY_PASSWORD`. Pushing a `vX.Y.Z` tag then publishes a signed
release with the APK and its R8 mapping file.

Or with your own JDK 21 and Android SDK (API 37.2), or Android Studio:
`./gradlew :app:assembleDebug`. The wrapper downloads Gradle 9.9.4 and
checks it against its published SHA-256.

## Documentation

| | |
|---|---|
| [AGENTS.md](AGENTS.md) | The design decisions, with the reasons, and the roadmap |
| [docs/themes.md](docs/themes.md) | The theme file format |

## About the pictures

The screenshots are rendered by `make screenshots` from made-up apps with
plain placeholder icons over a placeholder wallpaper; the monochrome
sheet runs the real glyph code on drawn sample icons.

## License

[AGPL-3.0-or-later](LICENSE).
