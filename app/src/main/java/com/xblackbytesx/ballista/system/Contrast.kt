package com.xblackbytesx.ballista.system

import kotlin.math.pow

/**
 * WCAG 2.x contrast (decision 30), on ARGB ints so it is unit tested
 * without a phone. Icons are graphical objects: WCAG 1.4.11 asks 3:1
 * against what they sit on; text asks 4.5:1 (1.4.3). Ballista holds
 * glyphs on plates to [GLYPH_ON_PLATE] and accents on the wallpaper to
 * [GRAPHIC].
 */
object Contrast {
    /** WCAG 1.4.11, non-text contrast. */
    const val GRAPHIC = 3f

    /** Glyph on its plate: the 4.5:1 text level, so small icons stay crisp. */
    const val GLYPH_ON_PLATE = 4.5f

    /** Text, WCAG 1.4.3. */
    const val TEXT = 4.5f

    /** Large text (the clock), WCAG 1.4.3: 3:1 is AA. */
    const val LARGE_TEXT = 3f

    /** WCAG relative luminance, 0 (black) to 1 (white). */
    fun luminance(argb: Int): Float {
        fun lin(c: Int): Float {
            val s = c / 255f
            return if (s <= 0.04045f) s / 12.92f else ((s + 0.055f) / 1.055f).pow(2.4f)
        }
        return 0.2126f * lin(argb shr 16 and 0xFF) + 0.7152f * lin(argb shr 8 and 0xFF) + 0.0722f * lin(argb and 0xFF)
    }

    /** The WCAG contrast ratio, 1 to 21. */
    fun ratio(a: Int, b: Int): Float {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    /** The weakest contrast of [color] against any of [backgrounds]. */
    fun worst(color: Int, backgrounds: List<Int>): Float = backgrounds.minOfOrNull { ratio(color, it) } ?: 21f

    /**
     * Like [atLeast], but against every one of [backgrounds] at once (a
     * wallpaper's main colors, decision 32). When no lightness serves them
     * all, the one with the best worst case is returned.
     */
    fun atLeastAll(color: Int, backgrounds: List<Int>, target: Float, lighterFirst: Boolean): Int {
        if (backgrounds.isEmpty() || worst(color, backgrounds) >= target) return color
        val (h, s, l) = WallpaperAccent.hsl(color)
        var best = color
        var bestRatio = worst(color, backgrounds)
        for (dir in if (lighterFirst) listOf(1, -1) else listOf(-1, 1)) {
            var step = 1
            while (true) {
                val nl = l + dir * step * 0.01f
                if (nl < 0f || nl > 1f) break
                val c = WallpaperAccent.argbFromHsl(h, s, nl)
                val r = worst(c, backgrounds)
                if (r >= target) return c
                if (r > bestRatio) {
                    best = c
                    bestRatio = r
                }
                step++
            }
        }
        return best
    }

    /**
     * [color] with its hue and saturation kept and its lightness moved,
     * the least needed, until it reaches [target] against [background].
     * It tries the direction away from the background first (lighter on
     * dark, darker on light). If no lightness reaches the target, the best
     * found is returned; pure white or black always reaches 4.5 against
     * something at least that dark or light.
     */
    fun atLeast(color: Int, background: Int, target: Float): Int {
        if (ratio(color, background) >= target) return color
        val (h, s, l) = WallpaperAccent.hsl(color)
        val lighterFirst = luminance(background) < 0.18f
        var best = color
        var bestRatio = ratio(color, background)
        for (dir in if (lighterFirst) listOf(1, -1) else listOf(-1, 1)) {
            var step = 1
            while (true) {
                val nl = l + dir * step * 0.01f
                if (nl < 0f || nl > 1f) break
                val c = WallpaperAccent.argbFromHsl(h, s, nl)
                val r = ratio(c, background)
                if (r >= target) return c
                if (r > bestRatio) {
                    best = c
                    bestRatio = r
                }
                step++
            }
        }
        return best
    }
}
