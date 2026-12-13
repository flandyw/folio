package com.folio.notes.progress

/** Keep a pair together when three columns would leave one figure alone. */
internal fun statColumns(count: Int, widthDp: Float, fontScale: Float): Int {
    require(count > 0)
    val fit = ((widthDp + 12f) / (144f * fontScale.coerceAtLeast(1f) + 12f)).toInt()
        .coerceIn(1, minOf(4, count))
    return if (fit > 2 && count % fit == 1) fit - 1 else fit
}
