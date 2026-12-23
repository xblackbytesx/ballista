package com.xblackbytesx.ballista.icons

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Turns an icon into a one-color glyph mask (decision 30), for apps that
 * ship no monochrome icon and for icon packs drawn in color. Pure math on
 * ARGB pixels, so it is unit tested without a phone.
 *
 * Two ways in, tried in order by the loader:
 * - [fromAlpha]: the icon's own transparency is the glyph. Right for
 *   line-art packs (Arcticons) and for adaptive foregrounds that are a
 *   logo on a separate background layer.
 * - [fromLuminance]: the glyph is what differs in brightness from the
 *   icon's own background, which is read from a ring just inside its edge.
 *   Right for flat icons with a logo drawn on a colored plate.
 *
 * Both measure how much of the visible face the glyph covers and give up
 * (null) outside [MIN_COVER]..[MAX_COVER]: a near-empty mask is noise and
 * a near-full one is a blob, not a glyph. The loader then falls back to a
 * monogram.
 */
object GlyphMask {
    const val MIN_COVER = 0.03f
    const val MAX_COVER = 0.55f

    /** The glyph is inside this radius (fraction of size); the ring outside it is the icon's edge. */
    private const val INNER = 0.40f
    private const val OUTER = 0.48f

    /** Mask from transparency; [face] is the visible circle's radius as a fraction of size. */
    fun fromAlpha(px: IntArray, size: Int, face: Float = 0.5f): ByteArray? {
        val mask = ByteArray(px.size)
        for (i in px.indices) mask[i] = (px[i] ushr 24).toByte()
        return mask.takeIf { coverage(it, size, face) in MIN_COVER..MAX_COVER }
    }

    /** Mask from brightness against the icon's own background. */
    fun fromLuminance(px: IntArray, size: Int): ByteArray? {
        val c = (size - 1) / 2f
        val ring = FloatArray(px.size)
        var ringSize = 0
        for (y in 0 until size) for (x in 0 until size) {
            val r = dist(x, y, c) / size
            val p = px[y * size + x]
            if (r in INNER..OUTER && (p ushr 24) > 200) ring[ringSize++] = luma(p)
        }
        if (ringSize < 8) return null
        ring.sort(0, ringSize)
        val bg = ring[ringSize / 2]
        // How far each inner pixel is from the background, weighted by its opacity.
        val diff = FloatArray(px.size)
        val inner = FloatArray(px.size)
        var innerSize = 0
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            if (dist(x, y, c) / size > INNER) continue
            val p = px[i]
            val d = abs(luma(p) - bg) * ((p ushr 24) / 255f)
            diff[i] = d
            inner[innerSize++] = d
        }
        if (innerSize == 0) return null
        inner.sort(0, innerSize)
        // Stretch so the strongest few percent are full ink; a flat icon has no glyph.
        val top = inner[(innerSize * 0.95f).toInt().coerceAtMost(innerSize - 1)]
        if (top < 0.12f) return null
        val mask = ByteArray(px.size)
        for (i in diff.indices) {
            val v = smooth((diff[i] / top - 0.25f) / 0.45f)
            mask[i] = (v * 255f).toInt().toByte()
        }
        return mask.takeIf { coverage(it, size, INNER) in MIN_COVER..MAX_COVER }
    }

    /** Share of the circle of radius [face] (fraction of size) the mask covers, 0 to 1. */
    fun coverage(mask: ByteArray, size: Int, face: Float): Float {
        val c = (size - 1) / 2f
        var sum = 0f
        var n = 0
        for (y in 0 until size) for (x in 0 until size) {
            if (dist(x, y, c) / size > face) continue
            sum += (mask[y * size + x].toInt() and 0xFF) / 255f
            n++
        }
        return if (n == 0) 0f else sum / n
    }

    private fun dist(x: Int, y: Int, c: Float): Float {
        val dx = x - c
        val dy = y - c
        return sqrt(dx * dx + dy * dy)
    }

    /** Perceived brightness, 0 to 1 (Rec. 709 weights on the stored values). */
    private fun luma(p: Int): Float =
        (0.2126f * (p shr 16 and 0xFF) + 0.7152f * (p shr 8 and 0xFF) + 0.0722f * (p and 0xFF)) / 255f

    private fun smooth(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}
