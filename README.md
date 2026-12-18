# toki pona translator (KMP)

Android, iOS, Desktop and Web (Compose Multiplatform, Kotlin/Wasm). Translates English <-> toki pona
offline and draws toki pona as sitelen pona or sitelen sitelen pictures you can send to someone, who
can bring the text back into the app to read it.

## Features
- **Offline translation** both ways. The app guesses which language you typed ("Looks like toki pona…")
  and handles greetings, names, idioms and unknown words without crashing on odd input.
- **Three views** of the toki pona: Latin letters, sitelen pona (bundled nasin nanpa font) and
  sitelen sitelen (Jonathan Gabel's script, drawn by a port of Olaf Janssen's renderer).
- **Send / copy** shares a picture (PNG) of the glyph view, or plain text in the Latin view.
- **sitelen sitelen pages**: sentences flow onto US Letter pages in columns, top to bottom then left to
  right. A line break in your text starts a new column.
  - **Fit to message / Full page**: crop each page to its drawings, or keep the whole sheet.
  - **Tap a sentence** to cycle through its other layouts; long-press to reset it. The picture you send
    uses the layouts you picked.
  - **Captions** under each sentence: any mix of Latin, sitelen pona and English. The English caption is
    your original English when you wrote in English, otherwise a translation back from toki pona.
  - Words with no sitelen sitelen glyph are spelled out with syllable glyphs inside a cartoon cloud.
- Settings (frame, captions) are remembered between launches.

## How the glyph messages work
sitelen pona is encoded in the UCSUR private-use block (U+F1900...). Most chat apps can't show those
characters, so **Send picture** sends an image, with the text attached as a caption where the platform
allows. The recipient pastes the sitelen pona text (or the Latin) into the app, which decodes and
translates it. Names go in cartouches: one glyph per syllable in sitelen pona, syllable glyphs in
sitelen sitelen (with forbidden syllables like ti/ji/wo/wu swapped for the nearest allowed one).

## Running
- **Android / Desktop**: open in Android Studio and run `composeApp`, or `./gradlew :composeApp:run`
  for desktop.
- **Web (Wasm)**: `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` opens the app in your browser
  with live reload. `./gradlew :composeApp:wasmJsBrowserDistribution` builds a static site into
  `composeApp/build/dist/wasmJs/productionExecutable/`, which you can host on any web server.
  Needs a browser with WebAssembly GC (current Chrome, Edge, Firefox and Safari 18.2+).
- **iOS**: create an Xcode app in `iosApp/` (or copy one from the KMP wizard), use
  `iosApp/iosApp/iOSApp.swift`, and add a Run Script build phase:
  `cd "$SRCROOT/.." && ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode`

### Platform notes
| | Share | Copy picture | Settings |
|---|---|---|---|
| Android | share sheet (FileProvider) | clipboard image | SharedPreferences |
| iOS | UIActivityViewController | UIPasteboard | NSUserDefaults |
| Desktop | saves to ~/Pictures and copies | clipboard image + text | java.util.prefs |
| Web | Web Share where the browser supports files, else download + copy | async Clipboard API | localStorage |

On the web, clipboard access needs HTTPS (or localhost), and some browsers ask permission the first time.

## Layout
- `core/Lexicon.kt`: 120 pu words + ku suli, glosses by role, compounds ("jan pona" = friend)
- `core/TokiPonaToEnglish.kt`: li/e/la/pi/o grammar, preverbs, X ala X questions, names
- `core/EnglishToTokiPona.kt`: idioms, greetings, feelings, time-word "la", wh-questions, imperatives,
  numbers, name tokiponization, stemming, unknown-word reporting; keeps line breaks and records which
  English sentence produced each toki pona sentence
- `core/LanguageGuess.kt`: decides which direction to translate
- `core/TokiPonaOrg.kt`: generated from the tokipona.org word lists - ~270 compounds ("tomo mani" = bank),
  "X la" openers, and an English -> toki pona index used when the hand-written maps don't know a word.
  Hand-written glosses always win.
- `glyphs/SitelenPona.kt`, `glyphs/SitelenPonaImage.kt`: UCSUR encode/decode and the sitelen pona picture
- `glyphs/sitelensitelen/`: the sitelen sitelen engine
  - `SsParser.kt` -> `SsLayout.kt` (tries every down/across packing; keeps layouts whose smallest word
    glyph is at least 35% of the largest, picks the shape closest to 0.75; all variants are kept for
    tapping) -> `SsRenderer.kt` (draw ops) -> `SsOcclusion.kt` (shrinks glyphs more than 20% hidden)
  - `ContainerArt.kt`: decorated containers (e, o, pi, kepeken, lon, tan, tawa, sama, poka)
  - `SsPage.kt`: paper sizes, column flow, line/column/page breaks, fit-to-message viewport
- `glyphs/SitelenSitelen.kt`: Compose drawing, page view, tap handling; `glyphs/SsCaptions.kt`: captions
- `Platform.kt`: `expect` functions for fonts, PNG encoding, share/copy and settings, with actuals in
  `androidMain`, `iosMain`, `desktopMain` and `wasmJsMain`
- `desktopTest/`: `TranslatorTest.kt`, `SitelenSitelenTest.kt` and the other regression, UI and snapshot tests

## Testing

- `./gradlew :composeApp:desktopTest` runs the common unit tests, the desktop Compose UI tests and the snapshot tests.
- **Snapshots** (`composeApp/src/desktopTest/snapshots/`): `translations.txt` holds every line of `translation-corpus.txt`
  translated both ways, and `sitelen-sitelen.txt` holds the drawing (one line per shape) for a set of sentences that
  cover each container rule. A change shows up as a failing test; the new output goes to `composeApp/build/snapshots/`,
  along with `sitelen-sitelen.svg` to look at. To accept an intended change:
  `./gradlew :composeApp:desktopTest -PupdateSnapshots=true`, then commit the updated goldens.
- **Witness Tests**: `./gradlew :composeApp:witness` drives the real app for visual QA (see `composeApp/build.gradle.kts`).
- **Unused imports**: `python3 tools/check_unused_imports.py --check $(git ls-files '*.kt')`. Drop `--check` to remove them.
- **CI** (`.github/workflows/ci.yml`) runs all of the above except Witness Tests, plus the desktop, Android, web and iOS builds,
  on every push to `main` and on pull requests. On failure, test reports and snapshot output are attached to the run.

## Customizing
`EnglishToTokiPona(customNames = mapOf("sarah" to "Sala"))` pins name spellings.

The word data is plain text in `composeApp/src/commonMain/composeResources/files/dictionary/` (no code changes needed):
- `english-words.txt`: English -> toki pona, in `[sections]` (`[verbs]`, `[nouns]`, `[adjectives]`, `[sentence-idioms]`, ...)
- `toki-pona-words.txt`: each toki pona word's English, as `word|noun|modifier|verb|intransitive`
- `compound-overrides.txt`: hand-picked glosses for multi-word phrases (`jan pona=friend`); these beat the tokipona.org lists
- `tokipona-org-*.txt`: generated from tokipona.org; regenerate rather than hand-edit

After an edit, run the tests: `DictionaryTest` catches malformed lines, and the snapshot diff shows every
translation the edit changed (accept with `-PupdateSnapshots=true`). Add a test line for each fix.
`SsPageLayout` holds the page margins, column count and gaps; `PaperSize` has Letter and A4.

## Credits
sitelen sitelen glyphs are jan Same's vectorization of Jonathan Gabel's design, rendered by a Kotlin
port of Olaf Janssen's sitelen-sitelen-renderer (MIT). sitelen pona uses the nasin nanpa font (OFL).
See THIRD_PARTY_NOTICES.md.
