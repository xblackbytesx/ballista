package com.xblackbytesx.ballista.icons

import androidx.core.graphics.withClip
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.ProfileKind
import com.xblackbytesx.ballista.settings.IconShape
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How icons are drawn right now; part of every cache key. */
@Immutable
data class IconSpec(
    val sizePx: Int,
    val pack: String?,
    val shape: IconShape,
    val themed: Boolean,
    /** ARGB of the glyph and the plate for monochrome icons, contrast-checked (decision 30). */
    val themedFg: Int,
    val themedBg: Int,
    val plate: Boolean = true,
    val generate: Boolean = true,
    /** Which install of [pack] this is, and today's day of the month for its calendar icons. */
    val packStamp: PackStamp = PackStamp.NONE,
)

/** What changes an icon pack's pictures while its name stays the same: an update, and the date. */
@Immutable
data class PackStamp(val generation: Long, val day: Int) {
    companion object {
        val NONE = PackStamp(0, 0)
    }
}

/**
 * Renders app icons once into hardware bitmaps at the exact size they are
 * drawn, off the main thread, and keeps them in an LRU (decision 15). A
 * hardware bitmap lives in GPU memory: no upload per frame and nothing on
 * the Java heap, so scrolling the list never touches a decoder.
 */
class IconLoader(
    private val context: Context,
    private val packs: IconPacks,
    private val info: (String) -> LauncherActivityInfo?,
) {
    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val pm = context.packageManager

    // Hardware bitmaps cost no heap; the bound is the count of what is worth keeping.
    private val cache = LruCache<Key, ImageBitmap>(600)

    private data class Key(val app: String, val version: Long, val spec: IconSpec)

    /** The look the home screen draws; [use] keeps the cache to that. */
    private var homeSpec: IconSpec? = null

    /** At most four icons render at once: enough to fill a screen fast, never a thread storm. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(4)

    fun cached(app: AppEntry, spec: IconSpec): ImageBitmap? = cache.get(Key(app.id, app.version, spec))

    suspend fun load(app: AppEntry, spec: IconSpec): ImageBitmap? {
        val k = Key(app.id, app.version, spec)
        cache.get(k)?.let { return it }
        return withContext(dispatcher) {
            cache.get(k) ?: render(app, spec)?.also { cache.put(k, it) }
        }
    }

    /** The home screen now draws [spec]: icons of the look before it are not coming back. */
    fun use(spec: IconSpec) {
        if (homeSpec != null && homeSpec != spec) cache.evictAll()
        homeSpec = spec
    }

    private fun render(app: AppEntry, spec: IconSpec): ImageBitmap? = try {
        val size = spec.sizePx.coerceAtLeast(1)
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val pack = spec.pack?.let { packs.load(it, spec.packStamp.generation) }
        val fromPack = pack?.let { p ->
            p.filter.drawableFor(app.component.packageName, app.component.className, spec.packStamp.day)
                ?.let { p.drawable(it, densityDpi) }
        }
        // Read from the app's package only when the pack does not settle it.
        val own by lazy(LazyThreadSafetyMode.NONE) { info(app.id)?.getIcon(densityDpi) }
        val mono = if (spec.themed) MonoIcons.mask(app.originalLabel, { own }, fromPack, size, spec.generate) else null
        when {
            mono != null -> MonoIcons.draw(canvas, mono, size, spec)
            fromPack != null -> drawPlain(canvas, fromPack, size)
            else -> drawOwn(canvas, own ?: return null, pack, size, spec, app.id)
        }
        badged(bitmap, app).copy(Bitmap.Config.HARDWARE, false).asImageBitmap()
    } catch (e: Exception) {
        Log.w("Ballista.Icons", "icon for ${app.id} failed", e)
        null
    }

    private fun drawOwn(canvas: Canvas, own: Drawable, pack: IconPack?, size: Int, spec: IconSpec, id: String) = when {
        pack != null && pack.filter.reshapesOthers -> drawOnPackBack(canvas, own, pack, size, id)
        own is AdaptiveIconDrawable && spec.shape != IconShape.SYSTEM -> drawAdaptive(canvas, own, size, spec.shape)
        else -> drawPlain(canvas, own, size)
    }

    private fun drawPlain(canvas: Canvas, d: Drawable, size: Int) {
        d.setBounds(0, 0, size, size)
        d.draw(canvas)
    }

    /**
     * An adaptive icon cut to our own shape: both layers are drawn at 150 %
     * (the adaptive spec's 108 dp canvas around a 72 dp face) and clipped.
     */
    private fun drawAdaptive(canvas: Canvas, d: AdaptiveIconDrawable, size: Int, shape: IconShape) {
        val path = shapePath(shape, size.toFloat()) ?: return drawPlain(canvas, d, size)
        val inset = size / 4
        canvas.withClip(path) {
            for (layer in listOfNotNull(d.background, d.foreground)) {
                layer.setBounds(-inset, -inset, size + inset, size + inset)
                layer.draw(this)
            }
        }
    }

    /** An app the pack does not theme: its icon scaled onto the pack's back, masked, with the upon on top. */
    private fun drawOnPackBack(canvas: Canvas, own: Drawable, pack: IconPack, size: Int, id: String) {
        val f = pack.filter
        val back = f.backs.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(id.hashCode(), it.size)] }
            ?.let { pack.drawable(it, densityDpi) }
        val scaled = (size * f.scale).toInt()
        val off = (size - scaled) / 2
        // Draw the app's icon into its own layer so the mask cuts only it.
        val layer = canvas.saveLayer(null, null)
        own.setBounds(off, off, off + scaled, off + scaled)
        own.draw(canvas)
        f.mask?.let { pack.drawable(it, densityDpi) }?.let { mask ->
            mask.setBounds(0, 0, size, size)
            // Mask: opaque (black) areas remove the icon, as packs expect.
            val maskBitmap = createBitmap(size, size)
            mask.draw(Canvas(maskBitmap))
            canvas.drawBitmap(maskBitmap, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
            maskBitmap.recycle()
        }
        canvas.restoreToCount(layer)
        if (back != null) {
            val under = canvas.saveLayer(null, Paint().apply { blendMode = BlendMode.DST_OVER })
            back.setBounds(0, 0, size, size)
            back.draw(canvas)
            canvas.restoreToCount(under)
        }
        f.upon?.let { pack.drawable(it, densityDpi) }?.let { upon ->
            upon.setBounds(0, 0, size, size)
            upon.draw(canvas)
        }
    }

    /** Work and Private Space apps carry the system's profile badge. */
    private fun badged(bitmap: Bitmap, app: AppEntry): Bitmap {
        if (app.profile == ProfileKind.MAIN) return bitmap
        val badged = pm.getUserBadgedIcon(bitmap.toDrawable(context.resources), app.user)
        if (badged is BitmapDrawable && badged.bitmap === bitmap) return bitmap
        val out = createBitmap(bitmap.width, bitmap.height)
        badged.setBounds(0, 0, out.width, out.height)
        badged.draw(Canvas(out))
        return out
    }
}
