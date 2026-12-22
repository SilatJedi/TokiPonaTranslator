package com.madsonnoir.tokipona

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real app on a real Android device or emulator, with the real platform code: the parts the desktop UI
 * tests can't reach. Run with `./gradlew :androidApp:connectedDebugAndroidTest`; CI runs it on an emulator.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AndroidAppTest {
    /** Launches [MainActivity]. */
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /** A cold emulator is slow: loading the dictionary and glyphs the first time can take a while. */
    private val timeout = 30_000L

    /** The app's real settings on the device. */
    private val preferences get() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("tokipona", Context.MODE_PRIVATE)

    /** Clears saved settings so each test starts fresh. */
    @Before
    fun startWithDefaultSettings() {
        preferences.edit().clear().commit()
    }

    /** Waits until a node tagged [tag] exists. */
    private fun awaitTag(tag: String) =
        rule.waitUntil(timeoutMillis = timeout) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    /** Types the same short message every test starts from and waits for its translation. */
    private fun translateILoveYou() {
        rule.onNodeWithTag(UiTags.INPUT).performTextReplacement("I love you.")
        rule.waitUntil(timeoutMillis = timeout) {
            rule.onAllNodes(hasTestTag(UiTags.OUTPUT) and hasText("mi olin e sina.")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun translatesWithTheDictionaryFromAndroidResources() {
        translateILoveYou()
    }

    @Test
    fun sitelenSitelenGlyphDataLoads() {
        translateILoveYou()
        rule.onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
    }

    @Test
    fun copyingThePictureGoesThroughTheFileProvider() {
        translateILoveYou()
        rule.onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        awaitTag(UiTags.ssPage(0))
        rule.onNodeWithTag(UiTags.COPY).scrollToIfNeeded().performClick()
        // only reaches this status if the FileProvider (manifest entry + file_paths.xml) is wired up
        rule.waitUntil(timeoutMillis = timeout) {
            rule.onAllNodes(hasTestTag(UiTags.STATUS) and hasText("Picture copied", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun choicesAreSavedToSharedPreferences() {
        translateILoveYou()
        rule.onNodeWithTag(UiTags.style(GlyphStyle.SITELEN_SITELEN)).scrollToIfNeeded().performClick()
        // on a phone, sitelen sitelen shows in picture mode with the page settings behind a button
        awaitTag(UiTags.PAGE_SETTINGS_TOGGLE)
        rule.onNodeWithTag(UiTags.PAGE_SETTINGS_TOGGLE).performClick()
        awaitTag(UiTags.FRAME_FULL)
        rule.onNodeWithTag(UiTags.FRAME_FULL).scrollToIfNeeded().performClick() // paper sizes show only for a full page
        awaitTag(UiTags.PAPER_A4)
        rule.onNodeWithTag(UiTags.PAPER_A4).scrollToIfNeeded().performClick()
        rule.onNodeWithTag(UiTags.LANDSCAPE).scrollToIfNeeded().performClick()
        rule.waitForIdle()
        assertEquals("A4_LANDSCAPE", preferences.getString("ssPaper", null))
        assertEquals("FULL_PAGE", preferences.getString("ssFrame", null))
    }

    /** Scrolls to this node when it is in a scrolling container; picture mode doesn't scroll (all of it is on screen). */
    private fun SemanticsNodeInteraction.scrollToIfNeeded(): SemanticsNodeInteraction =
        try { performScrollTo() } catch (_: AssertionError) { this }
}
