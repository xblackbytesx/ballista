package com.xblackbytesx.ballista.ui.list

import androidx.compose.runtime.Immutable
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.apps.AppSearch
import com.xblackbytesx.ballista.apps.Profile
import com.xblackbytesx.ballista.apps.ProfileKind
import com.xblackbytesx.ballista.apps.sectionOf

/** One row of the app list. */
@Immutable
sealed interface ListRow {
    val key: String

    data class Header(val letter: Char) : ListRow {
        override val key get() = "h:$letter"
    }

    data class App(val app: AppEntry, val inPrivate: Boolean = false) : ListRow {
        override val key get() = "a:${app.id}"
    }

    data class PrivateSpace(val profile: Profile) : ListRow {
        override val key get() = "ps"
    }

    data class WebSearch(val query: String) : ListRow {
        override val key get() = "web"
    }
}

/** What the list shows, and where each letter of the wave jumps to. */
@Immutable
data class ListModel(
    val rows: List<ListRow>,
    val letters: List<Char>,
    /** Row index of each letter's header, same order as [letters]. */
    val letterRows: List<Int>,
    /** The first app, for the keyboard's Go key. */
    val top: AppEntry?,
    /** Only one letter's rows, while the thumb is on the wave. */
    val focused: Boolean = false,
) {
    /**
     * Only letter [i]'s header and apps, for while the thumb is on the wave
     * (decision 23). Out of range gives this model unchanged.
     */
    fun focus(i: Int): ListModel {
        val start = letterRows.getOrNull(i) ?: return this
        val end = letterRows.getOrNull(i + 1)
            ?: rows.indexOfFirst { it is ListRow.PrivateSpace }.takeIf { it > start }
            ?: rows.size
        val slice = rows.subList(start, end)
        return ListModel(slice, letters, letterRows, (slice.getOrNull(1) as? ListRow.App)?.app, focused = true)
    }

    companion object {
        /**
         * The full list (no query): letter headers and visible apps, then
         * Private Space, if there is one and it may be shown. With a query:
         * ranked matches across everything searchable, then web search.
         */
        fun build(catalog: AppCatalog, query: String, includeHidden: Boolean): ListModel {
            val q = query.trim()
            val ps = catalog.privateSpace
            val psShown = ps != null && !(ps.locked && ps.hiddenWhenLocked)
            if (q.isEmpty()) {
                val rows = ArrayList<ListRow>(catalog.apps.size + 40)
                val letters = ArrayList<Char>(30)
                val letterRows = ArrayList<Int>(30)
                // Grouped, not split where the letter changes: the collator can mix letters
                // (Ørsted between Obtainium and Oz), and a header must never appear twice.
                for ((letter, apps) in catalog.visible.groupBy { sectionOf(it.label) }) {
                    letters += letter
                    letterRows += rows.size
                    rows += ListRow.Header(letter)
                    apps.forEach { rows += ListRow.App(it) }
                }
                if (psShown) {
                    rows += ListRow.PrivateSpace(ps)
                    catalog.privateApps.filterNot { it.hidden }.forEach { rows += ListRow.App(it, inPrivate = true) }
                }
                return ListModel(rows, letters, letterRows, (rows.getOrNull(1) as? ListRow.App)?.app)
            }
            val pool = buildList {
                addAll(if (includeHidden) catalog.apps else catalog.visible)
                if (ps != null && !ps.locked) addAll(catalog.privateApps.filter { includeHidden || !it.hidden })
            }
            // Search finds apps by their own name too, after a rename.
            val ranked = AppSearch.rank(q, pool) { if (it.label == it.originalLabel) it.label else "${it.label} ${it.originalLabel}" }
            val rows = ArrayList<ListRow>(ranked.size + 1)
            ranked.forEach { rows += ListRow.App(it, inPrivate = it.profile == ProfileKind.PRIVATE) }
            rows += ListRow.WebSearch(q)
            return ListModel(rows, emptyList(), emptyList(), ranked.firstOrNull())
        }
    }
}
