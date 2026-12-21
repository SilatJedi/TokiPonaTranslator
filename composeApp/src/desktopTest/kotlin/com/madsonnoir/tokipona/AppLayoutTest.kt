package com.madsonnoir.tokipona

import kotlin.test.Test
import kotlin.test.assertEquals

/** The rule that picks the compact or wide arrangement from the window size and device. */
class AppLayoutTest {
    @Test fun phonesAndNarrowWindowsAreCompact() {
        assertEquals(AppLayout.COMPACT, chooseLayout(400f, 800f, tablet = false)) // phone portrait
        assertEquals(AppLayout.COMPACT, chooseLayout(800f, 400f, tablet = false)) // phone landscape: too narrow and short
        assertEquals(AppLayout.COMPACT, chooseLayout(700f, 500f, tablet = false)) // small desktop window
    }

    @Test fun bigLandscapeDesktopWindowsAreWide() {
        assertEquals(AppLayout.WIDE, chooseLayout(1280f, 800f, tablet = false))
        assertEquals(AppLayout.WIDE, chooseLayout(1920f, 1080f, tablet = false))
        assertEquals(AppLayout.WIDE, chooseLayout(WINDOW_WIDE_MIN_DP, WINDOW_WIDE_MIN_HEIGHT_DP, tablet = false)) // edges count
    }

    @Test fun desktopWindowsThatAreTallOrShortStayCompact() {
        assertEquals(AppLayout.COMPACT, chooseLayout(1000f, 1000f, tablet = false)) // square: not landscape enough
        assertEquals(AppLayout.COMPACT, chooseLayout(900f, 1400f, tablet = false)) // portrait monitor
        assertEquals(AppLayout.COMPACT, chooseLayout(1400f, 400f, tablet = false)) // a short strip
        assertEquals(AppLayout.COMPACT, chooseLayout(1000f, 0f, tablet = false))
    }

    @Test fun tabletsAreWideFromTabletWidths() {
        assertEquals(AppLayout.WIDE, chooseLayout(1280f, 800f, tablet = true)) // landscape
        assertEquals(AppLayout.WIDE, chooseLayout(800f, 1280f, tablet = true)) // portrait
        assertEquals(AppLayout.WIDE, chooseLayout(TABLET_WIDE_MIN_DP, 960f, tablet = true))
        assertEquals(AppLayout.COMPACT, chooseLayout(500f, 800f, tablet = true)) // split screen, narrow
    }
}
