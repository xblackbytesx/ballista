package com.xblackbytesx.ballista.ui.theme

import com.xblackbytesx.ballista.system.Contrast
import com.xblackbytesx.ballista.settings.MonoColor
import android.content.Context
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xblackbytesx.ballista.icons.IconSpec
import com.xblackbytesx.ballista.icons.PackStamp
import com.xblackbytesx.ballista.settings.AccentSource
import com.xblackbytesx.ballista.settings.FontChoice
import com.xblackbytesx.ballista.settings.Look
import com.xblackbytesx.ballista.settings.TextTone
import com.xblackbytesx.ballista.system.WallpaperTone
import com.xblackbytesx.ballista.system.WallpaperAccent

/**
 * A [Look] resolved against the wallpaper and the screen: concrete colors,
 * text styles and icon size. Built once per look or wallpaper change and
 * handed down through [LocalStyle], so rows never redo this work.
 */
@Immutable
data class LauncherStyle(
    val look: Look,
    val darkText: Boolean,
    val text: Color,
    val textDim: Color,
    val accent: Color,
    /** The accent for clock digits: held to text contrast (decision 32). */
    val clockAccent: Color,
    /** A soft opposite-tone glow behind accent digits, set when the wallpaper's colors disagree. */
    val clockHalo: Shadow?,
    val font: FontFamily,
    val label: TextStyle,
    val clock: TextStyle,
    val small: TextStyle,
    val iconSize: Dp,
    val rowPadding: Dp,
    val iconSpec: IconSpec,
)

val LocalStyle = staticCompositionLocalOf<LauncherStyle> { error("no LauncherStyle") }

@Composable
fun rememberLauncherStyle(look: Look, tone: WallpaperTone, density: Float, packStamp: PackStamp = PackStamp.NONE): LauncherStyle {
    val context = LocalContext.current
    return remember(look, tone, density, packStamp) { resolveStyle(context, look, tone, density, packStamp) }
}

/** What a color on the home screen sits on: the wallpaper's main color, or black/white by text tone. */
private fun wallpaperBehind(tone: WallpaperTone, darkText: Boolean): Int =
    tone.colors.firstOrNull() ?: if (darkText) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()

/** A wallpaper-derived accent, nudged to at least 3:1 against the wallpaper (WCAG 1.4.11, decision 30). */
private fun Color.onWallpaper(tone: WallpaperTone, darkText: Boolean): Color =
    Color(Contrast.atLeast(toArgb(), wallpaperBehind(tone, darkText), Contrast.GRAPHIC))

/**
 * The clock's accent (decision 32). Big bold digits in the wallpaper's own
 * hue are the likeliest thing to vanish into it, so a wallpaper-derived
 * accent is held to 3:1 (WCAG AA for large text) against every main
 * wallpaper color, not only the first; going further would bleach it to
 * white on mid-tone wallpapers. Android does not tell a launcher what is
 * under the clock, so whenever any color is below 4.5:1 (the normal-text
 * level) the digits also get a soft halo in the opposite tone. A custom
 * accent keeps its color and gets the halo when it needs it.
 */
internal fun clockAccent(look: Look, accent: Color, darkText: Boolean, tone: WallpaperTone, density: Float): Pair<Color, Shadow?> {
    val behind = tone.colors.ifEmpty { listOf(wallpaperBehind(tone, darkText)) }
    val fromWallpaper = look.accent == AccentSource.WALLPAPER || look.accent == AccentSource.WALLPAPER_COLOR
    val c = if (fromWallpaper) Contrast.atLeastAll(accent.toArgb(), behind, Contrast.LARGE_TEXT, lighterFirst = !darkText) else accent.toArgb()
    if (Contrast.worst(c, behind) >= Contrast.TEXT) return Color(c) to null
    val haloColor = if (Contrast.luminance(c) > 0.18f) Color.Black else Color.White
    return Color(c) to Shadow(haloColor.copy(alpha = 0.6f), Offset.Zero, 14f * density)
}

/**
 * Glyph and plate colors for monochrome icons (decision 30). With the
 * accent: the plate is a deep (or, on light wallpapers, pale) tint of the
 * accent's hue and the glyph a contrasting shade of it, held to 4.5:1 on
 * the plate, or to 3:1 against the wallpaper without a plate. Plain: the
 * text color on a neutral plate. Black plates (decision 33) are black.
 */
internal fun monoColors(look: Look, accent: Color, text: Color, darkText: Boolean, tone: WallpaperTone): Pair<Int, Int> {
    val useAccent = look.monoColor == MonoColor.ACCENT && look.accent != AccentSource.MONO
    val (h, s, _) = WallpaperAccent.hsl(accent.toArgb())
    val plate = when {
        look.monoBlackPlate -> 0xFF000000.toInt()
        !useAccent -> if (darkText) 0xFFF2F2F2.toInt() else 0xFF1C1D21.toInt()
        darkText -> WallpaperAccent.argbFromHsl(h, minOf(s, 0.3f), 0.94f)
        else -> WallpaperAccent.argbFromHsl(h, minOf(s, 0.35f), 0.13f)
    }
    val start = if (useAccent) WallpaperAccent.argbFromHsl(h, s.coerceIn(0.45f, 0.9f), if (darkText) 0.32f else 0.8f) else text.toArgb()
    val glyph = if (look.monoPlate) {
        Contrast.atLeast(start, plate, Contrast.GLYPH_ON_PLATE)
    } else {
        Contrast.atLeast(start, wallpaperBehind(tone, darkText), Contrast.GRAPHIC)
    }
    return glyph to plate
}

private fun systemAccent(context: Context, darkText: Boolean): Color =
    if (darkText) dynamicLightColorScheme(context).primary else dynamicDarkColorScheme(context).primary

fun resolveStyle(context: Context, look: Look, tone: WallpaperTone, density: Float, packStamp: PackStamp = PackStamp.NONE): LauncherStyle {
    val darkText = when (look.text) {
        TextTone.AUTO -> tone.darkText
        TextTone.LIGHT -> false
        TextTone.DARK -> true
    }
    val text = if (darkText) Color(0xFF15171A) else Color(0xFFF7F7F5)
    val textDim = text.copy(alpha = 0.66f)
    val accent = when (look.accent) {
        AccentSource.MONO -> text
        AccentSource.CUSTOM -> Color(look.accentColor.toInt())
        AccentSource.WALLPAPER -> systemAccent(context, darkText).onWallpaper(tone, darkText)
        // Straight from the wallpaper; a colorless one falls back to the system palette.
        AccentSource.WALLPAPER_COLOR ->
            (WallpaperAccent.from(tone.colors, darkText)?.let { Color(it) } ?: systemAccent(context, darkText)).onWallpaper(tone, darkText)
    }
    val (monoFg, monoBg) = monoColors(look, accent, text, darkText, tone)
    val (clockAccent, clockHalo) = clockAccent(look, accent, darkText, tone, density)
    val family = fontFamily(look.font)
    // A soft shadow keeps light text readable on busy wallpapers; dark text does without.
    val shadow = if (darkText) null else Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1f), 8f)
    val iconPx = (look.iconSize * density).toInt()
    return LauncherStyle(
        look = look,
        darkText = darkText,
        text = text,
        textDim = textDim,
        accent = accent,
        clockAccent = clockAccent,
        clockHalo = clockHalo,
        font = family,
        label = TextStyle(
            color = text,
            fontFamily = family,
            fontWeight = FontWeight(look.labelWeight),
            fontSize = look.labelSize.sp,
            shadow = shadow,
        ),
        clock = TextStyle(
            color = text,
            fontFamily = family,
            fontWeight = FontWeight(look.clockWeight),
            fontSize = (64 * look.clockScale).sp,
            shadow = shadow,
        ),
        small = TextStyle(
            color = textDim,
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            shadow = shadow,
        ),
        iconSize = look.iconSize.dp,
        rowPadding = (6f + look.rowSpacing).dp,
        iconSpec = IconSpec(
            sizePx = iconPx,
            pack = look.iconPack,
            shape = look.iconShape,
            themed = look.themedIcons,
            themedFg = monoFg,
            themedBg = monoBg,
            plate = look.monoPlate,
            generate = look.monoGenerate,
            packStamp = packStamp,
        ),
    )
}

/**
 * System font families with every weight, so the weight sliders work on
 * whatever the phone ships (AOSP and GrapheneOS: Roboto, Noto Serif,
 * Droid Sans Mono). Bundled fonts are on the roadmap.
 */
fun fontFamily(choice: FontChoice): FontFamily {
    val name = when (choice) {
        FontChoice.SANS -> return FontFamily.SansSerif
        FontChoice.SERIF -> return FontFamily.Serif
        FontChoice.MONO -> return FontFamily.Monospace
        FontChoice.CONDENSED -> "sans-serif-condensed"
        FontChoice.SMALLCAPS -> "sans-serif-smallcaps"
    }
    return FontFamily((100..900 step 100).map { Font(DeviceFontFamilyName(name), FontWeight(it)) })
}
