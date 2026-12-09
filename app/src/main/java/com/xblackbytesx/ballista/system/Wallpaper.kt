package com.xblackbytesx.ballista.system

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What Ballista needs to know about the wallpaper to stay legible on it. */
@Immutable
data class WallpaperTone(
    /** The wallpaper is light enough that dark text reads better. */
    val darkText: Boolean,
    /** Its most prominent color, ARGB, or null when unknown. */
    val primary: Int?,
    /** Its colors, most prominent first (primary, secondary, tertiary), for the accent (decision 28). */
    val colors: List<Int> = listOfNotNull(primary),
)

/**
 * The system wallpaper's colors, live (decision 12). The wallpaper app
 * computes them; we only read the hints, so no wallpaper permission and no
 * bitmap decoding is needed.
 */
class Wallpaper(context: Context) {
    private val manager = WallpaperManager.getInstance(context)
    private val _tone = MutableStateFlow(WallpaperTone(darkText = false, primary = null))
    val tone: StateFlow<WallpaperTone> = _tone

    fun start() {
        update(manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM))
        manager.addOnColorsChangedListener({ colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) update(colors)
        }, Handler(Looper.getMainLooper()))
    }

    private fun update(colors: WallpaperColors?) {
        _tone.value = WallpaperTone(
            darkText = colors != null && colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0,
            primary = colors?.primaryColor?.toArgb(),
            colors = listOfNotNull(colors?.primaryColor, colors?.secondaryColor, colors?.tertiaryColor).map { it.toArgb() },
        )
    }
}
