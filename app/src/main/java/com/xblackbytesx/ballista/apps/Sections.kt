package com.xblackbytesx.ballista.apps

import java.text.Normalizer

/**
 * The letter an app files under in the list and on the wave: its first
 * letter without accents and upper-cased ("Élan" under E, "ätsch" under A),
 * any other script's own first letter, and `#` for digits and symbols.
 */
fun sectionOf(label: String): Char {
    val first = label.trimStart().firstOrNull() ?: return '#'
    if (!first.isLetter()) return '#'
    val base = Normalizer.normalize(first.toString(), Normalizer.Form.NFD).first()
    return base.uppercaseChar()
}

/** The plain form search and sorting compare: no accents, lower case. */
fun foldForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING, "")
        .lowercase()

private val COMBINING = Regex("\\p{Mn}+")
