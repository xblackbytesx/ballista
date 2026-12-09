package com.xblackbytesx.ballista.system

import kotlin.math.abs

/**
 * An accent taken straight from the wallpaper's own colors (decision 28),
 * rather than the system palette. Pure math on ARGB ints, so it is unit
 * tested without a phone.
 *
 * The wallpaper's colors come most prominent first. The first one with
 * real color in it wins (a gray sky with an orange boat gives orange); its
 * hue is kept, saturation is brought into a lively range, and lightness is
 * set so it reads against the text tone: light on dark wallpapers, deeper
 * on light ones. No colorful candidate (a black-and-white photo) gives
 * null, and the caller falls back to the system palette.
 */
object WallpaperAccent {
    /** Below this HSL chroma a color counts as gray. */
    private const val MIN_CHROMA = 0.1f

    fun from(colors: List<Int>, darkText: Boolean): Int? {
        val pick = colors.firstOrNull { chroma(it) >= MIN_CHROMA } ?: return null
        val (h, s, _) = hsl(pick)
        return argbFromHsl(h, s.coerceIn(0.5f, 0.85f), if (darkText) 0.36f else 0.7f)
    }

    fun chroma(argb: Int): Float {
        val (_, s, l) = hsl(argb)
        return s * (1f - abs(2f * l - 1f))
    }

    /** Hue in degrees, saturation and lightness 0..1. */
    fun hsl(argb: Int): Triple<Float, Float, Float> {
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val l = (max + min) / 2f
        val d = max - min
        if (d == 0f) return Triple(0f, 0f, l)
        val s = d / (1f - abs(2f * l - 1f))
        val h = when (max) {
            r -> 60f * (((g - b) / d) % 6f)
            g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return Triple(h, s.coerceIn(0f, 1f), l)
    }

    fun argbFromHsl(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun ch(v: Float) = ((v + m) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
}
