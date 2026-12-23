package com.xblackbytesx.ballista.icons

import androidx.core.graphics.withClip
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import com.xblackbytesx.ballista.settings.IconShape

/**
 * Monochrome icons (decision 30): finds a glyph for an app and draws it in
 * the theme's colors. Kept apart from [IconLoader] so the screenshot tests
 * can run it on sample icons. Runs on the loader's background threads.
 */
object MonoIcons {
    /**
     * The monochrome chain (decision 30), first hit wins:
     * 1. the icon pack's icon, as a glyph (line art by its transparency,
     *    color packs by brightness);
     * 2. the app's own Android 13 monochrome layer;
     * 3. with [generate]: a glyph made from the app's icon, from
     *    the adaptive foreground's shape or else from brightness;
     * 4. with [generate]: a monogram, when the icon has no clear glyph.
     * Null (generate off, nothing found) leaves the app's own colored icon.
     * The result is a mask: only its alpha counts. [own] is asked for only
     * when the pack's icon gives no glyph.
     */
    fun mask(label: String, own: () -> Drawable?, fromPack: Drawable?, size: Int, generate: Boolean): Bitmap? {
        fromPack?.let { d ->
            val px = pixels(d, size, 0)
            (GlyphMask.fromAlpha(px, size) ?: GlyphMask.fromLuminance(px, size))?.let { return maskBitmap(it, size) }
        }
        val icon = own()
        (icon as? AdaptiveIconDrawable)?.monochrome?.let { return drawn(it, size, size / 4) }
        if (!generate || icon == null) return null
        (icon as? AdaptiveIconDrawable)?.foreground?.let { fg ->
            GlyphMask.fromAlpha(pixels(fg, size, size / 4), size)?.let { return maskBitmap(it, size) }
        }
        GlyphMask.fromLuminance(pixels(icon, size, 0), size)?.let { return maskBitmap(it, size) }
        return monogram(label, size)
    }

    /** [d] drawn at [size] (with [inset] bleed on every side, as adaptive layers need). */
    private fun drawn(d: Drawable, size: Int, inset: Int): Bitmap {
        val b = createBitmap(size, size)
        d.setBounds(-inset, -inset, size + inset, size + inset)
        d.draw(Canvas(b))
        return b
    }

    private fun pixels(d: Drawable, size: Int, inset: Int): IntArray {
        val b = drawn(d, size, inset)
        val px = IntArray(size * size)
        b.getPixels(px, 0, size, 0, 0, size, size)
        b.recycle()
        return px
    }

    private fun maskBitmap(mask: ByteArray, size: Int): Bitmap {
        val px = IntArray(mask.size) { (mask[it].toInt() and 0xFF) shl 24 }
        return createBitmap(size, size).apply { setPixels(px, 0, size, 0, 0, size, size) }
    }

    /** The first letter or digit of the app's name, for icons with no glyph to find. */
    private fun monogram(label: String, size: Int): Bitmap {
        val ch = label.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
        val b = createBitmap(size, size)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size * 0.46f
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            textAlign = Paint.Align.CENTER
        }
        val y = size / 2f - (p.descent() + p.ascent()) / 2f
        Canvas(b).drawText(ch, size / 2f, y, p)
        return b
    }

    /** A glyph in the theme's color, on a plate in the icon shape or on its own. */
    fun draw(canvas: Canvas, mask: Bitmap, size: Int, spec: IconSpec) {
        val tint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(spec.themedFg, PorterDuff.Mode.SRC_IN)
        }
        if (spec.plate) {
            val shape = if (spec.shape == IconShape.SYSTEM) IconShape.CIRCLE else spec.shape
            val path = shapePath(shape, size.toFloat())!!
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.themedBg })
            canvas.withClip(path) { drawBitmap(mask, 0f, 0f, tint) }
        } else {
            canvas.drawBitmap(mask, 0f, 0f, tint)
        }
        mask.recycle()
    }
}
