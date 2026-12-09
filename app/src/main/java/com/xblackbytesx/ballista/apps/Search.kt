package com.xblackbytesx.ballista.apps

/**
 * App search (decision 10). Ranks, best first:
 *  1. the label starts with the query ("cal" -> Calendar),
 *  2. a word in the label starts with it ("cam" -> Open Camera),
 *  3. the word initials start with it ("gm" -> Gallery Manager, "ospm" -> ...),
 *  4. the label contains it,
 *  5. its letters appear in order (a loose fuzzy match), only for queries of 3+.
 * Shorter labels win ties, then alphabetical order. Accents and case never matter.
 */
object AppSearch {
    fun <T> rank(query: String, items: List<T>, label: (T) -> String): List<T> {
        val q = foldForSearch(query.trim())
        if (q.isEmpty()) return emptyList()
        data class Hit<T>(val item: T, val score: Int, val folded: String)
        val scored = ArrayList<Hit<T>>()
        for (item in items) {
            val l = label(item)
            val folded = foldForSearch(l)
            val s = score(q, folded)
            if (s > 0) scored += Hit(item, s * 1000 - l.length.coerceAtMost(999), folded)
        }
        scored.sortWith(compareByDescending<Hit<T>> { it.score }.thenBy { it.folded })
        return scored.map { it.item }
    }

    /** 0 = no match; higher is better. Both arguments already folded. */
    fun score(q: String, label: String): Int {
        if (label.startsWith(q)) return 5
        val words = label.split(WORD_SPLIT).filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) return 4
        if (q.length >= 2 && words.size >= 2) {
            val initials = words.joinToString("") { it.take(1) }
            if (initials.startsWith(q)) return 3
        }
        if (label.contains(q)) return 2
        if (q.length >= 3 && isSubsequence(q, label)) return 1
        return 0
    }

    private fun isSubsequence(q: String, s: String): Boolean {
        var i = 0
        for (c in s) {
            if (c == q[i]) {
                i++
                if (i == q.length) return true
            }
        }
        return false
    }

    private val WORD_SPLIT = Regex("[^\\p{L}\\p{N}]+")
}
