package com.madsonnoir.tokipona.help

/**
 * Which set of help screenshots this platform shows, so the pictures match what the user sees: "mobile" (Android
 * and iOS, which Compose draws alike), "desktop" or "web". Each set is a folder in composeResources/files/help/.
 */
internal expect val helpImageFolder: String

/**
 * The screenshots the help uses: one PNG per name in each platform's folder ([helpImageFolder]). They're made from
 * the real app by `./gradlew :composeApp:helpScreenshots` (see HelpScreenshots in desktopTest), so run that again
 * after the screens change. A missing one shows a placeholder.
 */
internal object HelpImages {
    const val TRANSLATE = "translate"
    const val DETECT = "detect"
    const val GLOSS = "gloss"
    const val SITELEN_PONA = "sitelen-pona"
    const val GLYPH_PASTE = "glyph-paste"
    const val SITELEN_SITELEN = "sitelen-sitelen"
    const val LAYOUT_PICKER = "layout-picker"
    const val PAGE_SETTINGS = "page-settings"
    const val VIEWER = "viewer"
    const val SEND = "send"
    const val COLORS_MENU = "colors-menu"
    const val COLOR_EDITOR = "color-editor"
    const val COLOR_PICKER = "color-picker"
    const val WIDE = "wide"

    /** Every screenshot, so the generator can check it made them all. */
    val ALL = listOf(
        TRANSLATE, DETECT, GLOSS, SITELEN_PONA, GLYPH_PASTE, SITELEN_SITELEN, LAYOUT_PICKER,
        PAGE_SETTINGS, VIEWER, SEND, COLORS_MENU, COLOR_EDITOR, COLOR_PICKER, WIDE,
    )
}

/** One step of a help topic: what to do or know, with a screenshot ([image], a [HelpImages] name) when it helps. */
internal class HelpStep(val text: String, val image: String? = null)

/** A help topic: [title] and [summary] in the list, then its [steps] on its own page. [id] is stable, for tests. */
internal class HelpTopic(val id: String, val title: String, val summary: String, val steps: List<HelpStep>)

/** The whole guide, in the order a new user meets things. */
internal val HELP_TOPICS: List<HelpTopic> = listOf(
    HelpTopic(
        "translate", "Translating", "Type English or toki pona and the translation appears.",
        listOf(
            HelpStep(
                "Type in the box at the top. The translation appears underneath as soon as you pause, so you can keep " +
                    "typing without waiting.",
                HelpImages.TRANSLATE,
            ),
            HelpStep("Nothing typed yet? Tap one of the examples under \"Try one\" to see how it works."),
            HelpStep("The X at the end of the box clears it."),
        ),
    ),
    HelpTopic(
        "languages", "Switching languages", "Translate either way; the app notices which language you typed.",
        listOf(
            HelpStep(
                "The bar above the box shows which way you're translating. The round button between the two " +
                    "languages swaps them, and the translation moves into the box so you can keep going back and forth.",
            ),
            HelpStep("Swap straight back and you get exactly what you wrote before, not a translation of a translation."),
            HelpStep(
                "You don't always have to swap: if you type toki pona while the bar says English (or the other way " +
                    "round), the app notices, translates it the right way, and says so under the box.",
                HelpImages.DETECT,
            ),
        ),
    ),
    HelpTopic(
        "words", "Word by word", "See what each toki pona word means.",
        listOf(
            HelpStep(
                "Under the translation, \"Show word by word\" lists each toki pona word with its meanings. It's a good " +
                    "way to learn the words and to check what a translation really says.",
                HelpImages.GLOSS,
            ),
            HelpStep("Words the dictionary doesn't know are named in a note under the translation (\"Not in the dictionary\")."),
        ),
    ),
    HelpTopic(
        "writing", "Latin, sitelen pona and sitelen sitelen", "Choose how the toki pona is written.",
        listOf(
            HelpStep(
                "\"Writing\" switches the toki pona between Latin letters, sitelen pona (one glyph per word, written " +
                    "in lines) and sitelen sitelen (pictures that group each sentence's words).",
                HelpImages.SITELEN_PONA,
            ),
            HelpStep("With sitelen pona, \"Include Latin toki pona\" adds the letters under the glyphs."),
            HelpStep(
                "Names are written in a cartouche: a box holding one glyph per syllable. Words with no glyph of their " +
                    "own are spelled out the same way inside a capsule: a rounded box.",
            ),
        ),
    ),
    HelpTopic(
        "reading", "Reading a glyph message", "Paste sitelen pona you were sent to read and translate it.",
        listOf(
            HelpStep(
                "When someone sends you sitelen pona from this app, the glyph text comes with the picture (as its " +
                    "caption, or alongside it). Paste it into the box: the app reads the glyphs back into Latin letters " +
                    "and translates them.",
                HelpImages.GLYPH_PASTE,
            ),
        ),
    ),
    HelpTopic(
        "pictures", "sitelen sitelen pictures", "How the pictures are laid out, on phones and big screens.",
        listOf(
            HelpStep(
                "With sitelen sitelen chosen, each sentence becomes a picture, and the pictures flow down columns on a " +
                    "page. A line break in your text starts a new column.",
                HelpImages.SITELEN_SITELEN,
            ),
            HelpStep(
                "On a phone, the screen makes room for the picture: the box shrinks to one line until you tap it, the " +
                    "translation folds to one line, and the page settings wait behind the \"Page settings\" button.",
            ),
        ),
    ),
    HelpTopic(
        "layouts", "Choosing a sentence's layout", "Most sentences can be drawn several ways; pick the one you like.",
        listOf(
            HelpStep(
                "Tap a sentence in the picture. A grid shows every way it can be drawn, with the one in use checked. Tap " +
                    "one to use it.",
                HelpImages.LAYOUT_PICKER,
            ),
            HelpStep(
                "To see a layout larger first, hover over it with a mouse or long-press it. In the large view, the green " +
                    "check uses it and the red X goes back to the grid.",
            ),
            HelpStep("Your choices stay until you change the text, and the picture you send uses them."),
        ),
    ),
    HelpTopic(
        "page", "Page settings", "Picture size, paper, columns, line thickness and captions.",
        listOf(
            HelpStep(
                "\"Picture\": Fit to Message crops each page to the drawing; Full Page shows the whole sheet. With Full " +
                    "Page you can also choose Letter or A4 paper, in portrait or landscape.",
                HelpImages.PAGE_SETTINGS,
            ),
            HelpStep("\"Column width\" makes the columns thinner (more of them) or wider (fewer). \"Default\" puts it back."),
            HelpStep("\"Line thickness\" makes the glyphs' lines thinner or bolder, on screen and in the picture you send."),
            HelpStep(
                "\"Captions under each sentence\" adds Latin letters, sitelen pona, the English, or any mix. The English is " +
                    "your own when you wrote in English.",
            ),
            HelpStep(
                "\"Use a capsule, not a cloud\" sets what goes around words with no glyph of their own: a capsule, which is " +
                    "the usual way in sitelen sitelen, or a cartoon cloud.",
            ),
            HelpStep("These choices are remembered next time you open the app."),
        ),
    ),
    HelpTopic(
        "viewer", "Full-screen view", "See the pages large, zoom in and turn pages.",
        listOf(
            HelpStep(
                "The full-screen button above the picture opens the pages on their own. Zoom in and out, move between " +
                    "pages with the arrows, and close it with the X. Tapping a sentence here chooses its layout too.",
                HelpImages.VIEWER,
            ),
        ),
    ),
    HelpTopic(
        "send", "Sending and copying", "Share your message as a picture or text.",
        listOf(
            HelpStep(
                "\"Send picture\" opens your device's share sheet with the glyphs as a picture; \"Copy\" puts the picture " +
                    "on the clipboard. In the Latin view they send or copy the text instead. On a computer there's only " +
                    "Copy, since it does the same job.",
                HelpImages.SEND,
            ),
            HelpStep(
                "The sitelen pona text travels with the picture, so whoever gets it can paste it into this app to read " +
                    "and translate it.",
            ),
        ),
    ),
    HelpTopic(
        "colors", "Colors", "Draw sitelen sitelen in color.",
        listOf(
            HelpStep(
                "In the page settings, \"Colors\" chooses a color set for the pictures, or Black and white. The picture " +
                    "you send uses it too.",
                HelpImages.COLORS_MENU,
            ),
            HelpStep("\"Edit colors\" opens the coloring screen, where you make and paint color sets. You can have as many as you like."),
        ),
    ),
    HelpTopic(
        "coloring", "Coloring glyphs", "Paint each glyph like a coloring book.",
        listOf(
            HelpStep(
                "At the top, choose the color set to paint, or make one with +. The other buttons copy, rename and " +
                    "delete the set.",
                HelpImages.COLOR_EDITOR,
            ),
            HelpStep(
                "Pick a glyph from the list. It's grouped under Words, Syllables, Containers and Punctuation; search by " +
                    "name, or untick the kinds you don't need.",
            ),
            HelpStep(
                "Pick a color, then tap inside the large glyph. Like a paint bucket, the color fills the area you tapped, " +
                    "up to the lines around it. Tap again with another color to change it, or with the eraser to make it " +
                    "white again. \"Clear glyph\" empties the whole glyph.",
            ),
            HelpStep(
                "Containers (the boxes around groups of words), the li box, and the capsule or cloud around spelled-out words can be " +
                    "colored too. Everything is saved as you paint; the back arrow returns to the translator.",
            ),
        ),
    ),
    HelpTopic(
        "custom", "Custom colors", "Make any color you want.",
        listOf(
            HelpStep(
                "The + after the palette opens the color picker. Drag in the square to choose how strong and how bright " +
                    "the color is, and along the strip below it to choose its hue. Or type a color code, like #2E7D8C.",
                HelpImages.COLOR_PICKER,
            ),
            HelpStep("\"Use color\" adds it to the palette, ready to paint with. Your custom colors are kept for every color set."),
        ),
    ),
    HelpTopic(
        "tablets", "Tablets and big windows", "Everything side by side when there's room.",
        listOf(
            HelpStep(
                "On a tablet, or a big computer window, the app spreads out: the box across the top, writing and page " +
                    "settings with Send and Copy on the left, and the translation and pictures filling the rest. Each " +
                    "page is fitted into that space so you see it whole, with arrows to turn pages.",
                HelpImages.WIDE,
            ),
        ),
    ),
)
