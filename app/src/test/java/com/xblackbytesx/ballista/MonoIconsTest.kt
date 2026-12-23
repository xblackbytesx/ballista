package com.xblackbytesx.ballista

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.xblackbytesx.ballista.icons.IconSpec
import com.xblackbytesx.ballista.icons.MonoIcons
import com.xblackbytesx.ballista.settings.IconShape
import com.xblackbytesx.ballista.settings.Look
import com.xblackbytesx.ballista.settings.MonoColor
import com.xblackbytesx.ballista.system.Contrast
import com.xblackbytesx.ballista.system.WallpaperAccent
import com.xblackbytesx.ballista.system.WallpaperTone
import com.xblackbytesx.ballista.ui.theme.monoColors
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Monochrome icons (decision 30) on made-up icons of every kind the chain
 * meets, plus the contrast promise. Writes `mono-icons.png`: one row per
 * icon, columns original, accent on plate, accent without plate, plain,
 * light wallpaper, true black.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MonoIconsTest {
    private val size = 144
    private val out = File(System.getProperty("ballista.screenshots") ?: "build/screenshots").apply { mkdirs() }
    private val navy = 0xFF2B3A5C.toInt()
    private val sand = 0xFFE8E2D4.toInt()

    private fun bitmap(draw: Canvas.(Float) -> Unit): Bitmap = createBitmap(size, size).also { Canvas(it).draw(size.toFloat()) }

    private fun paint(color: Long, stroke: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toInt()
        if (stroke > 0f) {
            style = Paint.Style.STROKE
            strokeWidth = stroke
        }
    }

    private fun Bitmap.d(): Drawable = BitmapDrawable(null, this)

    /** Name, own icon, pack icon. */
    private val samples: List<Triple<String, Drawable, Drawable?>> by lazy {
        listOf(
            // A logo on its own foreground layer over a colored background: the foreground's shape.
            Triple(
                "Signal",
                AdaptiveIconDrawable(
                    ColorDrawable(0xFF3A76F0.toInt()),
                    bitmap { s -> drawCircle(s / 2, s / 2, s * 0.17f, paint(0xFFFFFFFF, s * 0.05f)); drawCircle(s * 0.6f, s * 0.6f, s * 0.05f, paint(0xFFFFFFFF)) }.d(),
                ),
                null,
            ),
            // A full-bleed white foreground with a red logo: found by brightness.
            Triple(
                "Vanadium",
                AdaptiveIconDrawable(
                    ColorDrawable(0xFFFFFFFF.toInt()),
                    bitmap { s -> drawColor(0xFFFFFFFF.toInt()); drawRect(RectF(s * 0.38f, s * 0.34f, s * 0.62f, s * 0.66f), paint(0xFFD93025)) }.d(),
                ),
                null,
            ),
            // An old flat icon: an envelope on a teal disc.
            Triple(
                "K-9 Mail",
                bitmap { s ->
                    drawCircle(s / 2, s / 2, s * 0.48f, paint(0xFF1F8A70))
                    drawRect(RectF(s * 0.28f, s * 0.34f, s * 0.72f, s * 0.64f), paint(0xFFF4F1E8, s * 0.045f))
                    drawLine(s * 0.28f, s * 0.36f, s / 2, s * 0.52f, paint(0xFFF4F1E8, s * 0.045f))
                    drawLine(s * 0.72f, s * 0.36f, s / 2, s * 0.52f, paint(0xFFF4F1E8, s * 0.045f))
                }.d(),
                null,
            ),
            // A photo-like gradient with no clear glyph: the monogram.
            Triple(
                "Photos",
                bitmap { s ->
                    for (y in 0 until s.toInt()) drawLine(0f, y.toFloat(), s, y.toFloat(), paint(0xFF000000 or (0x40 + y).toLong() shl 16 or (0x90L - y / 3) shl 8 or 0x60L))
                }.d(),
                null,
            ),
            // Line art from an icon pack (Arcticons style): its own strokes.
            Triple(
                "Weather",
                ColorDrawable(0xFF888888.toInt()),
                bitmap { s ->
                    drawCircle(s * 0.42f, s * 0.42f, s * 0.14f, paint(0xFFFFFFFF, s * 0.03f))
                    drawRoundRect(RectF(s * 0.3f, s * 0.5f, s * 0.78f, s * 0.7f), s * 0.1f, s * 0.1f, paint(0xFFFFFFFF, s * 0.03f))
                }.d(),
            ),
            // An app with its own Android 13 monochrome layer: used as it is.
            Triple(
                "Clock",
                AdaptiveIconDrawable(
                    ColorDrawable(0xFF202124.toInt()),
                    bitmap { s -> drawCircle(s / 2, s / 2, s * 0.2f, paint(0xFFFBBC04)) }.d(),
                    bitmap { s -> drawCircle(s / 2, s / 2, s * 0.2f, paint(0xFF000000, s * 0.04f)); drawLine(s / 2, s / 2, s / 2, s * 0.36f, paint(0xFF000000, s * 0.04f)) }.d(),
                ),
                null,
            ),
        )
    }

    private fun spec(look: Look, darkText: Boolean): IconSpec {
        val tone = WallpaperTone(darkText = darkText, primary = if (darkText) sand else navy, colors = listOf(if (darkText) sand else navy))
        val accent = Color(WallpaperAccent.from(listOf(0xFF3B6FB6.toInt()), darkText)!!)
        val text = if (darkText) Color(0xFF15171A) else Color(0xFFF7F7F5)
        val (fg, bg) = monoColors(look, accent, text, darkText, tone)
        return IconSpec(size, null, look.iconShape, true, fg, bg, plate = look.monoPlate, generate = look.monoGenerate)
    }

    @Test
    fun everyKindOfIconGetsAGlyph() {
        for ((name, own, pack) in samples) {
            assertNotNull(name, MonoIcons.mask(name, { own }, pack, size, generate = true))
        }
        // Without "make one", only the pack icon and the app's own layer count.
        assertNull(MonoIcons.mask("Signal", { samples[0].second }, null, size, generate = false))
        assertNotNull(MonoIcons.mask("Clock", { samples[5].second }, null, size, generate = false))
    }

    @Test
    fun monoColorsKeepTheirContrast() {
        val looks = listOf(
            Look(themedIcons = true),
            Look(themedIcons = true, monoPlate = false),
            Look(themedIcons = true, monoColor = MonoColor.PLAIN),
            Look(themedIcons = true, blackMenus = true, monoBlackPlate = true),
        )
        for (look in looks) for (dark in listOf(false, true)) {
            val s = spec(look, dark)
            val against = if (look.monoPlate) s.themedBg else if (dark) sand else navy
            val need = if (look.monoPlate) Contrast.GLYPH_ON_PLATE else Contrast.GRAPHIC
            val r = Contrast.ratio(s.themedFg, against)
            assertTrue("$look dark=$dark ratio=$r", r >= need)
        }
    }

    /** Decision 32: Duo hours read as text on every wallpaper color, or get a halo. */
    @Test
    fun clockAccentReadsOnTheWallpaper() {
        val look = Look()
        // A blue accent on a dark blue wallpaper of two shades: nudged to 3:1 against both, then clear enough for no halo.
        val blues = WallpaperTone(darkText = false, primary = 0xFF1B2438.toInt(), colors = listOf(0xFF1B2438.toInt(), 0xFF2B3A5C.toInt()))
        val accent = Color(WallpaperAccent.from(blues.colors, false)!!)
        val (c, halo) = monoClock(look, accent, blues)
        assertTrue(Contrast.worst(c.toArgb(), blues.colors) >= Contrast.LARGE_TEXT)
        assertTrue(halo == null || Contrast.worst(c.toArgb(), blues.colors) < Contrast.TEXT)
        // Light sky over dark land: no single shade serves both, so the halo comes on.
        val mixed = WallpaperTone(darkText = false, primary = 0xFFD8E6F2.toInt(), colors = listOf(0xFFD8E6F2.toInt(), 0xFF1E2A1A.toInt()))
        val (_, halo2) = monoClock(look, Color(0xFF8FB3E0), mixed)
        assertNotNull(halo2)
    }

    private fun monoClock(look: Look, accent: Color, tone: WallpaperTone) =
        com.xblackbytesx.ballista.ui.theme.clockAccent(look, accent, tone.darkText, tone, 3f)

    @Test
    fun sheet() {
        val columns = listOf(
            null to false,
            Look(themedIcons = true, iconShape = IconShape.SQUIRCLE) to false,
            Look(themedIcons = true, monoPlate = false) to false,
            Look(themedIcons = true, monoColor = MonoColor.PLAIN, iconShape = IconShape.SQUIRCLE) to false,
            Look(themedIcons = true, iconShape = IconShape.SQUIRCLE) to true,
            Look(themedIcons = true, blackMenus = true, monoBlackPlate = true, iconShape = IconShape.CIRCLE) to false,
        )
        val cell = size + 24
        val sheet = createBitmap(cell * columns.size, cell * samples.size)
        val c = Canvas(sheet)
        samples.forEachIndexed { row, (name, own, pack) ->
            columns.forEachIndexed { col, (look, dark) ->
                val bg = when {
                    look?.monoBlackPlate == true -> 0xFF000000.toInt()
                    dark -> sand
                    else -> navy
                }
                c.drawRect(RectF(col * cell.toFloat(), row * cell.toFloat(), (col + 1) * cell.toFloat(), (row + 1) * cell.toFloat()), Paint().apply { color = bg })
                val icon = createBitmap(size, size)
                val ic = Canvas(icon)
                if (look == null) {
                    (pack ?: own).apply { setBounds(0, 0, size, size); draw(ic) }
                } else {
                    val mask = MonoIcons.mask(name, { own }, pack, size, generate = true)!!
                    MonoIcons.draw(ic, mask, size, spec(look, dark))
                }
                c.drawBitmap(icon, col * cell + 12f, row * cell + 12f, null)
            }
        }
        FileOutputStream(File(out, "mono-icons.png")).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
