package com.xblackbytesx.ballista.icons

import android.graphics.Path
import android.graphics.RectF
import com.xblackbytesx.ballista.settings.IconShape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** The outline icons are cut to, in a square of [size] px. Null = the system's own mask. */
fun shapePath(shape: IconShape, size: Float): Path? {
    val r = RectF(0f, 0f, size, size)
    return when (shape) {
        IconShape.SYSTEM -> null
        IconShape.CIRCLE -> Path().apply { addOval(r, Path.Direction.CW) }
        IconShape.ROUNDED -> Path().apply { addRoundRect(r, size * 0.24f, size * 0.24f, Path.Direction.CW) }
        IconShape.SQUARE -> Path().apply { addRoundRect(r, size * 0.06f, size * 0.06f, Path.Direction.CW) }
        IconShape.TEARDROP -> Path().apply {
            val big = size * 0.5f
            val small = size * 0.12f
            addRoundRect(r, floatArrayOf(big, big, big, big, small, small, big, big), Path.Direction.CW)
        }
        IconShape.SQUIRCLE -> squircle(size)
    }
}

/** A superellipse |x|^n + |y|^n = 1 with n = 4, sampled finely enough to look smooth at any icon size. */
private fun squircle(size: Float): Path {
    val n = 4.0
    val half = size / 2f
    val steps = 96
    val path = Path()
    for (i in 0..steps) {
        val t = 2 * Math.PI * i / steps
        val c = cos(t)
        val s = sin(t)
        val x = half + half * (abs(c).pow(2 / n) * sign(c)).toFloat()
        val y = half + half * (abs(s).pow(2 / n) * sign(s)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
