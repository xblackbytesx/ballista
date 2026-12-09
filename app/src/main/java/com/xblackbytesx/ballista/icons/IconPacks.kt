package com.xblackbytesx.ballista.icons

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.Xml
import androidx.compose.runtime.Immutable
import java.util.concurrent.ConcurrentHashMap

/** An installed icon pack, for the picker. */
@Immutable
data class IconPackInfo(val pkg: String, val label: String)

/**
 * A loaded icon pack: its parsed appfilter plus a way to fetch drawables
 * by name. Drawables are looked up by name because that is what the format
 * stores (decision 14).
 */
class IconPack(
    val pkg: String,
    private val res: Resources,
    val filter: AppFilter,
) {
    private val ids = ConcurrentHashMap<String, Int>()

    @SuppressLint("DiscouragedApi") // The format names drawables; there is no other way.
    fun drawable(name: String, densityDpi: Int): Drawable? {
        val id = ids.getOrPut(name) { res.getIdentifier(name, "drawable", pkg) }
        if (id == 0) return null
        return try {
            res.getDrawableForDensity(id, densityDpi, null)
        } catch (_: Resources.NotFoundException) {
            null
        }
    }
}

/** Finds installed icon packs and loads one at a time. */
class IconPacks(private val context: Context) {
    private val pm = context.packageManager

    @Volatile private var loaded: IconPack? = null

    fun installed(): List<IconPackInfo> {
        val seen = LinkedHashMap<String, IconPackInfo>()
        for (action in ACTIONS) {
            val found = try {
                pm.queryIntentActivities(Intent(action), PackageManager.MATCH_ALL)
            } catch (_: RuntimeException) {
                emptyList()
            }
            for (ri in found) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg !in seen) {
                    val label = ri.activityInfo.applicationInfo.loadLabel(pm).toString()
                    seen[pkg] = IconPackInfo(pkg, label)
                }
            }
        }
        return seen.values.sortedBy { it.label.lowercase() }
    }

    /** The pack in [pkg], parsed once and kept until another is asked for. Blocking. */
    @SuppressLint("DiscouragedApi")
    fun load(pkg: String): IconPack? {
        loaded?.takeIf { it.pkg == pkg }?.let { return it }
        return try {
            val res = pm.getResourcesForApplication(pkg)
            val xmlId = res.getIdentifier("appfilter", "xml", pkg)
            val filter = if (xmlId != 0) {
                res.getXml(xmlId).use { AppFilter.parse(it) }
            } else {
                res.assets.open("appfilter.xml").use { stream ->
                    val parser = Xml.newPullParser()
                    parser.setInput(stream, null)
                    AppFilter.parse(parser)
                }
            }
            IconPack(pkg, res, filter).also { loaded = it }
        } catch (e: Exception) {
            // Uninstalled, or a pack without an appfilter: apps keep their own icons.
            Log.w("Ballista.Icons", "icon pack $pkg unusable", e)
            null
        }
    }

    private companion object {
        val ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
            "com.teslacoilsw.launcher.THEME",
            "com.fede.launcher.THEME_ICONPACK",
            "com.anddoes.launcher.THEME",
        )
    }
}
