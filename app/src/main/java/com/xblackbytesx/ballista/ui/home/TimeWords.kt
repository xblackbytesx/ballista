package com.xblackbytesx.ballista.ui.home

/**
 * The time in English words for the WORDS clock (decision 21):
 * 9:41 -> ("nine", "forty-one"), 9:05 -> ("nine", "oh five"), 21:00 -> ("nine", "o'clock").
 * Always the 12-hour reading, as people say it.
 */
object TimeWords {
    private val ones = listOf(
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    )
    private val tens = listOf("", "", "twenty", "thirty", "forty", "fifty")

    fun of(hour24: Int, minute: Int): Pair<String, String> {
        val h = (hour24 % 12).let { if (it == 0) 12 else it }
        val m = when {
            minute == 0 -> "o'clock"
            minute < 10 -> "oh " + ones[minute]
            minute < 20 -> ones[minute]
            minute % 10 == 0 -> tens[minute / 10]
            else -> tens[minute / 10] + "-" + ones[minute % 10]
        }
        return ones[h] to m
    }
}
