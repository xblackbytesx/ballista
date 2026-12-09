package com.xblackbytesx.ballista.ui.wave

import kotlin.math.exp

/**
 * The wave's geometry, kept free of Android so it can be unit tested.
 * Letters sit evenly in [top, top + height]; a touch at y pulls the
 * letters near it out sideways along a bell curve.
 */
object WaveMath {
    /** Which letter a touch at [y] is on, clamped to the ends. */
    fun indexAt(y: Float, top: Float, height: Float, count: Int): Int {
        if (count <= 0) return -1
        val slot = height / count
        return ((y - top) / slot).toInt().coerceIn(0, count - 1)
    }

    /** The center of letter [i]. */
    fun centerOf(i: Int, top: Float, height: Float, count: Int): Float = top + height / count * (i + 0.5f)

    /**
     * How strongly a letter at [letterY] is pulled by a touch at [touchY],
     * 0 to 1: a Gaussian with standard deviation [spread].
     */
    fun pull(letterY: Float, touchY: Float, spread: Float): Float {
        val d = letterY - touchY
        return exp(-(d * d) / (2f * spread * spread))
    }

    /**
     * Where a letter at [letterY] is drawn while the wave is up: pushed away
     * from the touch so the enlarged letters near it get room.
     * y' = touch + d (1 + [strength] g(d)), with g the same bell. It keeps
     * the letters in order (monotonic) for strength up to about 2.2.
     */
    fun spreadY(letterY: Float, touchY: Float, spread: Float, strength: Float): Float {
        val d = letterY - touchY
        return touchY + d * (1f + strength * pull(letterY, touchY, spread))
    }
}
