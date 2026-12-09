package com.xblackbytesx.ballista.icons

import org.xmlpull.v1.XmlPullParser

/**
 * The parsed `appfilter.xml` of an ADW/Nova-style icon pack (decision 14).
 * The format every pack on F-Droid and elsewhere ships:
 *
 * ```
 * <resources>
 *   <iconback img1="back1" img2="back2"/>   icons for unthemed apps sit on one of these
 *   <iconmask img1="mask"/>                 and are cut by this (black = keep)
 *   <iconupon img1="upon"/>                 and get this drawn on top
 *   <scale factor="0.75"/>                  at this size
 *   <item component="ComponentInfo{pkg/pkg.Cls}" drawable="name"/>
 *   <calendar component="ComponentInfo{...}" prefix="calendar_"/>   calendar_1 .. calendar_31
 * </resources>
 * ```
 */
data class AppFilter(
    /** "pkg/cls" to drawable name. */
    val items: Map<String, String>,
    /** "pkg/cls" to drawable prefix; the day of the month is appended. */
    val calendars: Map<String, String>,
    val backs: List<String>,
    val mask: String?,
    val upon: String?,
    val scale: Float,
) {
    /** The drawable for an activity, or null when the pack does not theme it. */
    fun drawableFor(pkg: String, cls: String, dayOfMonth: Int): String? {
        val key = "$pkg/$cls"
        calendars[key]?.let { return it + dayOfMonth }
        return items[key]
    }

    /** True when unthemed icons get a back, mask or upon. */
    val reshapesOthers: Boolean get() = backs.isNotEmpty() || mask != null || upon != null

    companion object {
        val EMPTY = AppFilter(emptyMap(), emptyMap(), emptyList(), null, null, 1f)

        fun parse(parser: XmlPullParser): AppFilter {
            val items = HashMap<String, String>(2048)
            val calendars = HashMap<String, String>()
            val backs = ArrayList<String>()
            var mask: String? = null
            var upon: String? = null
            var scale = 1f
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "item" -> {
                            val c = component(parser.attr("component"))
                            val d = parser.attr("drawable")
                            // The first entry for a component wins, as in other launchers.
                            if (c != null && !d.isNullOrBlank()) items.putIfAbsent(c, d)
                        }
                        "calendar" -> {
                            val c = component(parser.attr("component"))
                            val p = parser.attr("prefix")
                            if (c != null && !p.isNullOrBlank()) calendars.putIfAbsent(c, p)
                        }
                        "iconback" -> for (i in 0 until parser.attributeCount) {
                            if (parser.getAttributeName(i).startsWith("img")) {
                                parser.getAttributeValue(i)?.takeIf { it.isNotBlank() }?.let(backs::add)
                            }
                        }
                        "iconmask" -> mask = parser.attr("img1") ?: mask
                        "iconupon" -> upon = parser.attr("img1") ?: upon
                        "scale" -> scale = parser.attr("factor")?.toFloatOrNull()?.takeIf { it in 0.1f..2f } ?: scale
                    }
                }
                event = parser.next()
            }
            return AppFilter(items, calendars, backs, mask, upon, scale)
        }

        private fun XmlPullParser.attr(name: String): String? = getAttributeValue(null, name)

        /**
         * `ComponentInfo{pkg/cls}` to `pkg/cls`, with a relative class
         * (`pkg/.Main`) made absolute. Anything else is ignored.
         */
        internal fun component(raw: String?): String? {
            if (raw == null) return null
            val inner = raw.trim().removePrefix("ComponentInfo{").removeSuffix("}").trim()
            val slash = inner.indexOf('/')
            if (slash <= 0 || slash == inner.length - 1) return null
            val pkg = inner.substring(0, slash)
            var cls = inner.substring(slash + 1)
            if (cls.startsWith('.')) cls = pkg + cls
            return "$pkg/$cls"
        }
    }
}
