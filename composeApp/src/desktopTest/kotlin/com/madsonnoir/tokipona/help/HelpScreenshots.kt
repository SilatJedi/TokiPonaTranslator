package com.madsonnoir.tokipona.help

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.madsonnoir.tokipona.LocalTextFont
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import com.madsonnoir.tokipona.App
import com.madsonnoir.tokipona.FakePlatform
import com.madsonnoir.tokipona.TranslatorViewModel
import com.madsonnoir.tokipona.UiTags
import com.madsonnoir.tokipona.encodePng
import com.madsonnoir.tokipona.glyphs.GlyphStyle
import com.madsonnoir.tokipona.glyphs.PALETTE
import com.madsonnoir.tokipona.glyphs.SitelenPona
import com.madsonnoir.tokipona.glyphs.sitelensitelen.SsFrame
import com.madsonnoir.tokipona.glyphs.sitelensitelen.viewport
import com.madsonnoir.tokipona.glyphs.ssLayout
import org.junit.Assume
import java.io.File
import javax.imageio.ImageIO
import java.security.MessageDigest
import java.io.ByteArrayInputStream
import kotlin.test.Test

/**
 * Makes the help's screenshots ([HelpImages]) from the real app, one test per picture, once for each platform's
 * set ([Variant]: mobile, desktop, web), at 2x. Each platform's help shows only its own set. Skipped in normal test
 * runs; run them with `./gradlew :composeApp:helpScreenshots`, which writes the PNGs to
 * composeResources/files/help/<platform>/. Run it again whenever the screens change, then look the pictures over.
 *
 * Only what's needed is made: every picture records the fingerprint ([Inputs]) of everything that decides how the
 * screens look, in screenshots.txt, and is skipped while that's unchanged (`-Pforce=true` makes them all again).
 * A remade picture that looks the same as before ([looksTheSame]) isn't rewritten, so git sees no change.
 */
@OptIn(ExperimentalTestApi::class)
class HelpScreenshots {
    /** Where the pictures go; set by the helpScreenshots task, so the tests are skipped otherwise. */
    private val out: File? = System.getProperty("help.screenshots")?.let(::File)

    /** Make every picture again, even where nothing changed (`-Pforce=true`). */
    private val force = System.getProperty("help.force") == "true"

    /**
     * One platform's set of pictures, in folder [folder] (see helpImageFolder): its usual screen [size] and the
     * bigger one used for [HelpImages.WIDE] (dp), and whether it has a share sheet (Send) or only Copy.
     */
    private class Variant(val folder: String, val size: Size, val big: Size, val canShare: Boolean)

    /** Every platform's set: a phone (Android and iOS look the same), the desktop app's window, and a browser. */
    private val variants = listOf(
        Variant("mobile", Size(412f, 860f), Size(1180f, 760f), canShare = true),
        Variant("desktop", Size(480f, 820f), Size(1180f, 760f), canShare = false), // the window the app opens at
        Variant("web", Size(1280f, 800f), Size(1280f, 800f), canShare = false),
    )

    /** The set being made. */
    private var variant = variants.first()

    /**
     * Inter (SIL Open Font License; fonts/inter in the test resources) for the app's text in the pictures, in place
     * of the system font: a neutral interface face between Roboto and Apple's system font, so the pictures look the
     * same wherever they're made (CI's Linux or a Mac) and close to the phones.
     */
    private val inter: FontFamily by lazy {
        // no declared return type: the imported Font is the desktop function that makes one, not the Font type
        fun font(file: String, weight: FontWeight) = Font(
            identity = file,
            data = checkNotNull(javaClass.getResourceAsStream("/fonts/inter/$file")) { "fonts/inter/$file is missing" }.use { it.readBytes() },
            weight = weight,
        )
        FontFamily(
            font("Inter-Regular.ttf", FontWeight.Normal),
            font("Inter-Medium.ttf", FontWeight.Medium),
            font("Inter-SemiBold.ttf", FontWeight.SemiBold),
            font("Inter-Bold.ttf", FontWeight.Bold),
        )
    }

    /** Waits this long for something on screen to settle (fonts, layouts) that the state doesn't report. */
    private val settle = 1_500L

    /**
     * A fresh app with settings kept in memory, with Send only where the platform has a share sheet. It picks its
     * own layout from the screen size, as it does for real.
     */
    private fun SkikoComposeUiTest.launch(): TranslatorViewModel {
        val viewModel = TranslatorViewModel(FakePlatform(canShare = variant.canShare))
        setContent { CompositionLocalProvider(LocalTextFont provides inter) { App(viewModel) } }
        return viewModel
    }

    /**
     * For every platform's set: runs [script] on that platform's screen (its bigger one when [big]), then saves what
     * it shows as help picture [name] in the set's folder.
     */
    private fun shot(name: String, big: Boolean = false, script: SkikoComposeUiTest.() -> Unit) {
        val root = out
        Assume.assumeTrue("help screenshots are only made by ./gradlew :composeApp:helpScreenshots", root != null)
        val manifest = Manifest(File(root!!, "screenshots.txt"))
        val fingerprint = Inputs.fingerprint
        for (each in variants) {
            val key = "${each.folder}/$name"
            val target = File(File(root, each.folder).apply { mkdirs() }, "$name.png")
            if (!force && target.exists() && manifest[key] == fingerprint) {
                println("help screenshot $key: up to date")
                continue
            }
            variant = each
            val dp = if (big) each.big else each.size
            runSkikoComposeUiTest(size = Size(dp.width * DENSITY, dp.height * DENSITY), density = Density(DENSITY)) {
                script()
                waitForIdle()
                val png = encodePng(onAllNodes(isRoot()).onFirst().captureToImage())
                if (target.exists() && looksTheSame(target.readBytes(), png)) {
                    println("help screenshot $key: made again, looks the same, kept")
                } else {
                    target.writeBytes(png)
                    println("help screenshot $key: updated")
                }
            }
            manifest[key] = fingerprint
        }
    }

    /**
     * Whether two PNGs look the same: the same size, and no more than [CHANGED_SHARE] of their pixels differ by more
     * than [CHANNEL_TOLERANCE] in a color channel (antialiasing can wobble a little from run to run).
     */
    private fun looksTheSame(old: ByteArray, new: ByteArray): Boolean {
        val a = ImageIO.read(ByteArrayInputStream(old)) ?: return false
        val b = ImageIO.read(ByteArrayInputStream(new)) ?: return false
        if (a.width != b.width || a.height != b.height) return false
        var changed = 0
        val allowed = (a.width.toLong() * a.height * CHANGED_SHARE).toLong()
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getRGB(x, y); val q = b.getRGB(x, y)
            if (p == q) continue
            for (shift in intArrayOf(0, 8, 16, 24)) {
                if (kotlin.math.abs((p shr shift and 0xFF) - (q shr shift and 0xFF)) > CHANNEL_TOLERANCE) {
                    if (++changed > allowed) return false
                    break
                }
            }
        }
        return true
    }

    /** Which fingerprint each picture was made from: `folder/name=fingerprint` lines, kept next to the pictures. */
    private class Manifest(private val file: File) {
        /** The current entries. */
        private val entries: MutableMap<String, String> = if (file.exists()) {
            file.readLines().filter { '=' in it && !it.startsWith("#") }
                .associate { it.substringBefore('=') to it.substringAfter('=') }.toSortedMap()
        } else {
            sortedMapOf()
        }

        /** The fingerprint picture [key] was made from, if recorded. */
        operator fun get(key: String): String? = entries[key]

        /** Records that picture [key] was made from [fingerprint], and saves. */
        operator fun set(key: String, fingerprint: String) {
            entries[key] = fingerprint
            file.writeText(
                "# Help screenshots and the fingerprint of the app they were made from (see HelpScreenshots).\n" +
                    entries.entries.joinToString("") { "${it.key}=${it.value}\n" },
            )
        }
    }

    /**
     * Everything that decides how the screens look, fingerprinted: the app's shared and desktop code and its
     * resources (fonts, glyphs, dictionary; not the help pictures themselves), the engine modules, this script and
     * the fake platform it uses, and the library versions. When none of it changes, no picture needs making.
     */
    private object Inputs {
        /** Fingerprint (SHA-256, hex) of every input file's path and contents. */
        val fingerprint: String by lazy {
            val root = File(System.getProperty("help.root") ?: error("help.root isn't set: run ./gradlew :composeApp:helpScreenshots"))
            val sources = listOf(
                "composeApp/src/commonMain", "composeApp/src/desktopMain", "core/src/commonMain", "sitelen/src/commonMain",
                "composeApp/src/desktopTest/kotlin/com/madsonnoir/tokipona/help/HelpScreenshots.kt",
                "composeApp/src/desktopTest/kotlin/com/madsonnoir/tokipona/FakePlatform.kt",
                "composeApp/src/desktopTest/resources/fonts",
                "gradle/libs.versions.toml",
            )
            val help = File(root, "composeApp/src/commonMain/composeResources/files/help").canonicalPath
            val files = sources.map { File(root, it) }
                .flatMap { start -> if (start.isFile) listOf(start) else start.walkTopDown().filter { it.isFile }.toList() }
                .filter { !it.canonicalPath.startsWith(help) && it.name != ".DS_Store" }
                .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
            val digest = MessageDigest.getInstance("SHA-256")
            for (file in files) {
                digest.update(file.relativeTo(root).invariantSeparatorsPath.toByteArray())
                digest.update(0)
                digest.update(file.readBytes())
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
    }

    /** Opens the page settings where they're folded away (phones' picture mode); the wide layout always shows them. */
    private fun SkikoComposeUiTest.showPageSettings() {
        if (onAllNodes(hasTestTag(UiTags.PAGE_SETTINGS_TOGGLE)).fetchSemanticsNodes().isNotEmpty()) {
            onNodeWithTag(UiTags.PAGE_SETTINGS_TOGGLE).performClick()
        }
        awaitTag(UiTags.FRAME_FIT)
    }

    /** Waits [millis] while the app keeps running. */
    private fun SkikoComposeUiTest.pause(millis: Long) {
        val end = System.currentTimeMillis() + millis
        waitUntil(timeoutMillis = millis + 5_000) { System.currentTimeMillis() >= end }
    }

    /** Waits until [condition] holds. */
    private fun SkikoComposeUiTest.await(condition: () -> Boolean) = waitUntil(timeoutMillis = 20_000, condition = condition)

    /** Waits until a node tagged [tag] exists. */
    private fun SkikoComposeUiTest.awaitTag(tag: String) = await { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    /** Types [text] and waits for its translation. */
    private fun SkikoComposeUiTest.translate(viewModel: TranslatorViewModel, text: String) {
        viewModel.onInputChange(text)
        await { viewModel.state.value.result != null && viewModel.state.value.input == text }
    }

    /** Shows [text] as sitelen sitelen and waits for its drawing. */
    private fun SkikoComposeUiTest.sitelenSitelen(viewModel: TranslatorViewModel, text: String = SENTENCES) {
        translate(viewModel, text)
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_SITELEN)
        await { viewModel.state.value.sitelenSitelenDocument != null }
        awaitTag(UiTags.ssPage(0))
        pause(settle)
    }

    /** A color set ("Spring") poured into a few glyphs' areas, and put in use. */
    private fun colorful(viewModel: TranslatorViewModel) {
        val id = viewModel.createColorSet("Spring")
        val bucket = viewModel.state.value.sitelenSitelenGlyphs?.bucket ?: return
        var next = 0
        for (glyph in listOf("tp-wg-jan", "tp-wg-pona", "tp-wg-moku", "tp-wg-kili", "tp-wg-sina", "tp-wg-mi", "tp-c-cartouche", "tp-c-e")) {
            val poured = HashSet<Int>()
            for (row in 0 until 30) for (column in 0 until 30) {
                val x = (column + 0.5) / 30; val y = (row + 0.5) / 30
                val area = bucket.areaAt(glyph, x, y) ?: continue
                if (poured.add(area)) viewModel.pourColor(id, glyph, x, y, PALETTE[(next++ * 5) % 24])
            }
        }
    }

    @Test fun translate() = shot(HelpImages.TRANSLATE) {
        translate(launch(), "Good morning, my friend!")
        pause(settle)
    }

    @Test fun detect() = shot(HelpImages.DETECT) {
        translate(launch(), "mi olin e sina.") // toki pona typed while the bar says English
        awaitTag(UiTags.AUTO_NOTE)
        pause(settle)
    }

    @Test fun gloss() = shot(HelpImages.GLOSS) {
        translate(launch(), "sina pona mute.")
        awaitTag(UiTags.GLOSS_TOGGLE)
        onNodeWithTag(UiTags.GLOSS_TOGGLE).performClick()
        pause(settle)
    }

    @Test fun sitelenPona() = shot(HelpImages.SITELEN_PONA) {
        val viewModel = launch()
        translate(viewModel, "I love you.")
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_PONA)
        pause(settle) // the font loads in the background
    }

    @Test fun glyphPaste() = shot(HelpImages.GLYPH_PASTE) {
        val viewModel = launch()
        translate(viewModel, SitelenPona.encode("mi olin e sina."))
        awaitTag(UiTags.GLYPH_NOTE)
        pause(settle)
    }

    @Test fun sitelenSitelen() = shot(HelpImages.SITELEN_SITELEN) {
        sitelenSitelen(launch())
    }

    @Test fun layoutPicker() = shot(HelpImages.LAYOUT_PICKER) {
        val viewModel = launch()
        sitelenSitelen(viewModel)
        // tap the middle of the first sentence that has other layouts
        val state = viewModel.state.value
        val page = ssLayout(state.sitelenSitelenDocument!!.paragraphs(emptyMap()), state.paper, null, state.columnScale).first()
        val placement = page.placements.first { it.key != null && it.variantCount > 1 }
        val view = page.viewport(state.frame)
        onNodeWithTag(UiTags.ssPage(0)).performTouchInput {
            val scale = minOf(width / view.width, height / view.height).toFloat()
            click(Offset(((placement.x + placement.width / 2 - view.x) * scale).toFloat(), ((placement.y + placement.height / 2 - view.y) * scale).toFloat()))
        }
        awaitTag(UiTags.LAYOUT_PICKER)
        pause(settle)
    }

    @Test fun pageSettings() = shot(HelpImages.PAGE_SETTINGS) {
        val viewModel = launch()
        sitelenSitelen(viewModel)
        viewModel.onFrameChange(SsFrame.FULL_PAGE) // so Paper and orientation show too
        showPageSettings()
        pause(settle)
    }

    @Test fun viewer() = shot(HelpImages.VIEWER) {
        val viewModel = launch()
        sitelenSitelen(viewModel)
        onNodeWithTag(UiTags.VIEWER_OPEN).performClick()
        awaitTag(UiTags.viewerPage(0))
        pause(settle)
    }

    @Test fun send() = shot(HelpImages.SEND) {
        val viewModel = launch()
        translate(viewModel, "I love you.")
        viewModel.onGlyphStyleChange(GlyphStyle.SITELEN_PONA)
        awaitTag(UiTags.COPY) // with Send beside it where there's a share sheet
        onNodeWithTag(UiTags.HELP_BUTTON).performScrollTo() // the buttons, the note and Help
        pause(settle)
    }

    @Test fun colorsMenu() = shot(HelpImages.COLORS_MENU) {
        val viewModel = launch()
        sitelenSitelen(viewModel)
        colorful(viewModel)
        showPageSettings()
        awaitTag(UiTags.COLOR_SET_MENU)
        onNodeWithTag(UiTags.COLOR_SET_MENU).performScrollTo().performClick()
        awaitTag(UiTags.colorSetItem(null))
        pause(settle)
    }

    @Test fun colorEditor() = shot(HelpImages.COLOR_EDITOR) {
        val viewModel = launch()
        sitelenSitelen(viewModel)
        colorful(viewModel)
        viewModel.onColorEditorOpen(true)
        awaitTag(UiTags.COLOR_CANVAS)
        pause(settle)
    }

    @Test fun colorPicker() = shot(HelpImages.COLOR_PICKER) {
        val viewModel = launch()
        sitelenSitelen(viewModel)
        colorful(viewModel)
        viewModel.onColorEditorOpen(true)
        awaitTag(UiTags.COLOR_CUSTOM_ADD)
        onNodeWithTag(UiTags.COLOR_CUSTOM_ADD).performClick()
        awaitTag(UiTags.COLOR_HEX_FIELD)
        onNodeWithTag(UiTags.COLOR_HEX_FIELD).performTextReplacement("#2E7D8C")
        pause(settle)
    }

    @Test fun wide() = shot(HelpImages.WIDE, big = true) {
        val viewModel = launch()
        sitelenSitelen(viewModel)
        colorful(viewModel)
        pause(settle)
    }

    private companion object {
        /** Pixels per dp in the pictures. */
        const val DENSITY = 2f

        /** Most a color channel may differ (out of 255) for two pixels to count as the same. */
        const val CHANNEL_TOLERANCE = 8

        /** Share of pixels that may differ for two pictures to still look the same. */
        const val CHANGED_SHARE = 0.001

        /** Sentences for the sitelen sitelen pictures: a name in a cartouche, a word spelled in a cloud, li and e. */
        const val SENTENCES = "jan Sonja li pona. mi moku e kili. mi wile moku e mulapisu."
    }
}
