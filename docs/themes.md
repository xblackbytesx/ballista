# Theme files

A Ballista theme is a small JSON file, `<name>.ballista-theme.json`. Export
one from Settings > Themes, edit it in any text editor, and import it back
or send it to someone.

```json
{
  "ballistaTheme": 1,
  "name": "Void",
  "look": {
    "text": "AUTO",
    "accent": "WALLPAPER_COLOR",
    "accentColor": 4287280376,
    "font": "CONDENSED",
    "clock": "DUO",
    "clockPlacement": "ABOVE_APPS",
    "clockWeight": 300,
    "clockScale": 1.0,
    "showDate": true,
    "labelSize": 18.0,
    "labelWeight": 400,
    "rowSpacing": 6.0,
    "showIcons": true,
    "iconSize": 34.0,
    "iconPack": null,
    "iconShape": "CIRCLE",
    "themedIcons": true,
    "monoColor": "ACCENT",
    "monoPlate": true,
    "monoGenerate": true,
    "monoBlackPlate": true,
    "blackMenus": true,
    "blackFolders": true,
    "blackSettings": true,
    "waveFocus": "CENTER",
    "hand": "RIGHT",
    "wavePosition": 0.8,
    "waveIdleAlpha": 0.22,
    "homeDim": 0.0,
    "listDim": 1.0,
    "listBlur": false
  }
}
```

## Fields

| Field | Values |
|---|---|
| `text` | `AUTO` (from the wallpaper), `LIGHT`, `DARK` |
| `accent` | `WALLPAPER_COLOR` (the wallpaper's own color), `WALLPAPER` (system palette), `CUSTOM` (uses `accentColor`), `MONO` (the text color) |
| `accentColor` | ARGB as a number, e.g. `0xFF7CE38B` = `4286374795` |
| `font` | `SANS`, `CONDENSED`, `SERIF`, `MONO`, `SMALLCAPS` |
| `clock` | `LARGE`, `STACKED`, `SMALL`, `DUO`, `OUTLINE`, `SEGMENT`, `ANALOG`, `WORDS`, `HIDDEN` |
| `clockPlacement` | `ABOVE_APPS` (right on top of the home apps) or `TOP` |
| `clockWeight`, `labelWeight` | 100 to 900 |
| `clockScale` | 0.5 to 2 |
| `showDate`, `showIcons` | `true` or `false` |
| `labelSize` | 12 to 40 (sp) |
| `rowSpacing` | 0 to 24 (dp) |
| `iconSize` | 16 to 64 (dp) |
| `iconPack` | an icon pack's package name, or `null` |
| `iconShape` | `SYSTEM`, `CIRCLE`, `SQUIRCLE`, `ROUNDED`, `SQUARE`, `TEARDROP` |
| `themedIcons` | `true` (default): monochrome icons for every app; `false`: the apps' own icons |
| `monoColor` | `ACCENT` (a contrast-checked shade of the accent) or `PLAIN` (the text color) |
| `monoPlate`, `monoBlackPlate` | glyphs on a plate in the icon shape; the plate in pure black |
| `monoGenerate` | `true`: make a glyph for apps that ship none |
| `blackMenus`, `blackFolders`, `blackSettings` | pure black menus, folder panels, settings |
| `waveFocus` | `CENTER` or `TOP`: where a letter's apps sit while sliding the alphabet |
| `hand` | `RIGHT` or `LEFT`: the side the alphabet is on |
| `wavePosition` | 0 (alphabet as high as it goes) to 1 (as low) |
| `waveIdleAlpha`, `listDim` | 0 to 1 (`listDim` 1 is a pure black list) |
| `homeDim` | 0 to 0.9 |
| `listBlur` | `true`: blur the wallpaper behind the list, where the phone allows |

Numbers outside a range are clamped; an unknown value falls back to the
default; missing fields take their defaults. A file with a higher
`ballistaTheme` than the app knows is refused. An icon pack that is not
installed is ignored until it is. Files from early versions may carry
`"trueBlack": true`; it is read as all three black switches plus black
plates.
