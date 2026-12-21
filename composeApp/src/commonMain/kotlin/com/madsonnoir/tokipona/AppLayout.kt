package com.madsonnoir.tokipona

/** How the screen is arranged. */
enum class AppLayout {
    /** One scrolling column: phones, narrow or tall windows. */
    COMPACT,

    /** Text box across the top, tools on the left, translation and pictures filling the rest: tablets and big windows. */
    WIDE,
}

/** Narrowest window a tablet uses [AppLayout.WIDE] at. */
const val TABLET_WIDE_MIN_DP = 600f

/** Narrowest desktop or web window that uses [AppLayout.WIDE]. */
const val WINDOW_WIDE_MIN_DP = 840f

/** Shortest desktop or web window that uses [AppLayout.WIDE]: below this the tools panel would be cramped. */
const val WINDOW_WIDE_MIN_HEIGHT_DP = 480f

/** How much wider than tall a desktop or web window must be for [AppLayout.WIDE]. */
const val WINDOW_WIDE_MIN_ASPECT = 1.2f

/**
 * Picks the layout for a window [widthDp] by [heightDp]. A [tablet] uses the wide layout whenever it is at
 * least [TABLET_WIDE_MIN_DP] wide; a desktop or web window only when it is big enough and clearly landscape,
 * since a tall or small window reads better as one column.
 */
fun chooseLayout(widthDp: Float, heightDp: Float, tablet: Boolean): AppLayout = when {
    tablet -> if (widthDp >= TABLET_WIDE_MIN_DP) AppLayout.WIDE else AppLayout.COMPACT
    widthDp >= WINDOW_WIDE_MIN_DP && heightDp >= WINDOW_WIDE_MIN_HEIGHT_DP &&
        heightDp > 0 && widthDp / heightDp >= WINDOW_WIDE_MIN_ASPECT -> AppLayout.WIDE
    else -> AppLayout.COMPACT
}
