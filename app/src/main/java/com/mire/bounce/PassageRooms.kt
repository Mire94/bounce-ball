package com.mire.bounce

/** Render-only rooms. A split route can have several separate deck runs;
 * uncovered gaps and small stepping stones must remain open to the sky.
 * Build once at level load, never allocate or scan the grid per frame. */
internal data class DeckRoom(val left: Int, val right: Int, val top: Int)
internal fun deckRooms(spans: List<SplitPassage>, grid: Array<CharArray>): List<DeckRoom> = buildList {
    for (span in spans) {
        val row = grid.getOrNull(span.top) ?: continue
        val end = span.right.coerceAtMost(row.size)
        var col = span.left.coerceAtLeast(0)
        while (col < end) {
            while (col < end && row[col] != '=') col++
            val first = col
            while (col < end && row[col] == '=') col++
            if (col-first >= 3) add(DeckRoom(first,col,span.top))
        }
    }
}
