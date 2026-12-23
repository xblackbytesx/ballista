package com.xblackbytesx.ballista.ui.menu

/**
 * Where a popout goes vertically (decision 39), in window pixels and free
 * of Compose, so it is unit tested.
 *
 * It starts right beside what opened it: below in the top half of the
 * screen, above in the bottom half. If that leaves its top above the
 * thumb's reach, it slides down by exactly the missing distance, or as far
 * as the screen allows when the card is too tall. So a card that is already
 * in reach never moves, and one from a high row, or with many items, comes
 * down just enough.
 */
object CardPlacement {
    /**
     * @property y the card's top.
     * @property beside its top right next to the anchor, where the opening animation starts.
     */
    data class Spot(val y: Int, val beside: Int)

    /**
     * @param top the highest and [bottom] the lowest pixel the card may use.
     * @param reach how far up from [bottom] a thumb comfortably gets, or null
     *   where one-handed use does not apply (tablets, open foldables).
     */
    fun vertical(anchorTop: Int, anchorBottom: Int, cardHeight: Int, top: Int, bottom: Int, gap: Int, reach: Int?): Spot {
        val lowest = (bottom - cardHeight).coerceAtLeast(top)
        val below = (anchorTop + anchorBottom) / 2 < (top + bottom) / 2
        val beside = (if (below) anchorBottom + gap else anchorTop - gap - cardHeight).coerceIn(top, lowest)
        val reachTop = if (reach == null) top else bottom - reach
        return Spot(y = maxOf(beside, minOf(reachTop, lowest)), beside = beside)
    }
}
