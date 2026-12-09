package com.xblackbytesx.ballista.settings

/**
 * Themes that ship with Ballista (decision 7). Each one is a complete
 * [Look]; the owner can start from one, tweak, and save it as their own.
 */
object BuiltInThemes {
    val default = Theme(
        id = "ballista",
        name = "Ballista",
        builtIn = true,
        look = Look(),
    )

    private val monolith = Theme(
        id = "monolith",
        name = "Monolith",
        builtIn = true,
        look = Look(
            // Kept as before monochrome became the default (decision 36).
            themedIcons = false,
            font = FontChoice.CONDENSED,
            clock = ClockStyle.STACKED,
            clockWeight = 200,
            clockScale = 1.15f,
            labelSize = 30f,
            labelWeight = 300,
            rowSpacing = 2f,
            showIcons = false,
            accent = AccentSource.MONO,
            waveIdleAlpha = 0f,
            listDim = 0.6f,
        ),
    )

    private val paper = Theme(
        id = "paper",
        name = "Paper",
        builtIn = true,
        look = Look(
            font = FontChoice.SERIF,
            clock = ClockStyle.LARGE,
            clockWeight = 400,
            labelSize = 21f,
            iconShape = IconShape.CIRCLE,
            themedIcons = true,
            iconSize = 30f,
            accent = AccentSource.WALLPAPER_COLOR,
            homeDim = 0.1f,
        ),
    )

    private val terminal = Theme(
        id = "terminal",
        name = "Terminal",
        builtIn = true,
        look = Look(
            font = FontChoice.MONO,
            clock = ClockStyle.SMALL,
            clockWeight = 500,
            labelSize = 18f,
            labelWeight = 500,
            rowSpacing = 0f,
            iconShape = IconShape.SQUARE,
            themedIcons = true,
            iconSize = 26f,
            accent = AccentSource.CUSTOM,
            accentColor = 0xFF7CE38B,
            text = TextTone.LIGHT,
            homeDim = 0.55f,
            listDim = 0.8f,
            listBlur = false,
        ),
    )

    private val halo = Theme(
        id = "halo",
        name = "Halo",
        builtIn = true,
        look = Look(
            // Kept as before monochrome became the default (decision 36).
            themedIcons = false,
            font = FontChoice.SANS,
            clock = ClockStyle.LARGE,
            clockWeight = 200,
            clockScale = 1.25f,
            labelSize = 23f,
            labelWeight = 300,
            rowSpacing = 10f,
            iconShape = IconShape.SQUIRCLE,
            iconSize = 40f,
            accent = AccentSource.WALLPAPER_COLOR,
            waveIdleAlpha = 0.18f,
        ),
    )

    /** True black for OLED (decision 31): black panels and list, accent glyphs on black plates. */
    private val void = Theme(
        id = "void",
        name = "Void",
        builtIn = true,
        look = Look(
            blackMenus = true,
            blackFolders = true,
            blackSettings = true,
            monoBlackPlate = true,
            themedIcons = true,
            iconShape = IconShape.CIRCLE,
            listDim = 1f,
            listBlur = false,
            waveIdleAlpha = 0.22f,
        ),
    )

    val all: List<Theme> = listOf(default, monolith, paper, terminal, halo, void)
}
