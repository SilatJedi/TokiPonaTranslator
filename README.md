# Toki Pona Translator (KMP)

An offline English ↔ Toki Pona translator for Android, iOS, desktop and the web (Kotlin Multiplatform,
Compose Multiplatform, Kotlin/Wasm). It shows toki pona in Latin letters, sitelen pona or sitelen sitelen,
and sends any of them as a picture, so you can message someone in glyphs and they can paste the text back in
to read it.

## Features
- **Offline translation, both ways.** No network, no AI service: rule-based grammar plus a dictionary.
  - Detects which language you typed ("Looks like toki pona…") and translates that way, whatever the toggle says.
  - Handles greetings, pet names and names (`Sarah` → `jan Sala`), idioms ("I like X" → "X li pona tawa mi"),
    numbers, questions, commands and feelings; unknown words are kept and reported, never a crash.
  - Pasted sitelen pona glyphs are decoded and translated. Text pasted from web pages or phones with
    unusual spaces (no-break, zero-width…) works like plain text.
  - **Swap** turns the translation into the input; swapping straight back restores what you wrote.
- **Three views** of the toki pona: Latin letters, sitelen pona (bundled nasin nanpa font) and sitelen sitelen
  (Jonathan Gabel's script, drawn by a Kotlin port of Olaf Janssen's renderer).
- **Send / Copy** shares or copies a PNG of the glyph view (with the text as a caption where the platform
  allows), or exactly the text in the Latin view. Send appears only where there's a share sheet (Android, iOS,
  browsers that can share files); on desktop, Copy is the one button.
- **sitelen sitelen pages**: sentences flow down columns, then across, on Letter or A4 pages, portrait or landscape. A line break in
  your text starts a new column.
  - **Fit to Message / Full Page**: crop each page to its drawings, or show the whole sheet.
  - **Letter / A4** paper in **portrait or landscape** (shown with Full page).
  - **Column width**: a slider with one position per column count, from thin (many columns) to wide (few), e.g.
    8 down to 3 on Letter portrait. The columns fill the page inside its margins, so landscape gets more columns
    instead of stretched ones.
  - **Line thickness**: 50% to 150% of the default, in 10% steps; used on screen and in the picture you send.
  - **Margins** are always 0.5 in on every side, on Letter and A4, portrait or landscape.
  - **Tap a sentence** to choose from a grid of its layouts; hover over or long-press one to see it larger
    (green check uses it, red X goes back). Picks stay until you change the text, and the picture you send uses them.
  - **Captions** under each sentence: any mix of Latin, sitelen pona and English. The English caption is your
    original English when you wrote in English, otherwise a translation back from toki pona.
  - Words with no glyph are spelled out in syllables inside a capsule (sitelen sitelen's convention for this, a
    rounded box like li's) or, with the check box under the captions turned off, a cartoon cloud. Names go in cartouches.
  - **Colors**: a dropdown picks a color set (or Black and white); used on screen and in the picture you send.
    **Edit colors** opens the coloring screen: pick a glyph from the grid (with search), pick a color, and tap inside
    the large glyph to fill the enclosed area there up to its lines, like a paint bucket (the eraser empties it).
    The capsule or cloud around spelled-out words (one color for both) and the li box fill whole. **+** opens a color picker (saturation and
    brightness square, hue strip, hex code); its colors join the palette and are kept for every set. On Android,
    the system Back gesture leaves the coloring screen too. New, Copy, Rename and Delete manage the
    sets; there's no limit to how many. Changes are saved as you paint.
- Frame, paper, orientation, caption, capsule and color choices are remembered between launches.
- **Help**: the ⓘ button in the top bar (and Help under Send/Copy) opens a guide to the whole app: a list of topics,
  each a few steps with screenshots. Each platform shows its own screenshots (phones, desktop window, browser);
  CI makes them on every push to `main` and commits any that changed (`./gradlew :composeApp:helpScreenshots` makes
  them locally; `-Pforce=true` remakes all). Each picture records the fingerprint of the code it was made from
  (`help/screenshots.txt`), so unchanged ones are skipped, and one that comes out looking the same isn't rewritten.
- **Wide layout** for tablets and big landscape windows: the text box across the top, tools (writing, page
  settings, Send/Copy) on the left, and the translation and pictures filling the rest. Tablets use it from 600 dp
  wide; desktop and web only when the window is at least 840×480 dp and clearly landscape (width ≥ 1.2× height).
  It switches live as you resize or rotate.
- **Seeing the whole picture**: the wide layout fits each sitelen sitelen page into the space beside the tools,
  one page at a time with page buttons. On phones and narrow windows, **picture mode** takes over while sitelen
  sitelen is showing: the text box shrinks to one line (it grows while you type), the translation folds to one line,
  page settings sit behind a button, and the picture fills the rest. The **full-screen viewer** (button at the top
  right of the picture) fits pages to the screen, with swipe or arrows between pages and pinch or +/- to zoom.
- **Material 3 interface** that follows the system light or dark theme: a language bar with a swap button,
  an input card with a clear button, example phrases to try on the empty screen, a result card with the
  word-by-word gloss folded away, segmented controls for the writing and page settings, and a centered,
  width-limited layout on desktop and web.

## How the glyph messages work
sitelen pona is encoded in the UCSUR private-use block (U+F1900…). Most chat apps can't show those characters,
so **Send** sends a picture, with the text attached as a caption where the platform allows. The recipient pastes
the sitelen pona text (or the Latin) into the app, which decodes and translates it. Names are written in
cartouches: one glyph per syllable in sitelen pona, syllable glyphs in sitelen sitelen (syllables toki pona
doesn't allow, like ti/ji/wo/wu, become the nearest allowed one, and the app says so).

## Running
| Platform | How |
|---|---|
| Android | Run the **androidApp** configuration in Android Studio, or `./gradlew :androidApp:installDebug` |
| Desktop | `./gradlew :composeApp:run`; installer: `./gradlew :composeApp:packageDistributionForCurrentOS` |
| Web | `./gradlew :composeApp:wasmJsBrowserDevelopmentRun` (opens a browser, live reload). `./gradlew :composeApp:wasmJsBrowserDistribution` builds a static site into `composeApp/build/dist/wasmJs/productionExecutable/`. Needs WebAssembly GC: current Chrome, Edge, Firefox, Safari 18.2+ |
| iOS | Create an Xcode app in `iosApp/` (or copy one from the KMP wizard), use `iosApp/iosApp/iOSApp.swift`, and add a Run Script build phase: `cd "$SRCROOT/.." && ./gradlew :composeApp:embedAndSignAppleFrameworkForXcode`. Apple Silicon simulators and devices only |

Built with Kotlin 2.4, Compose Multiplatform 1.13, AGP 9.2 and Gradle 9.4; Android targets SDK 37 (minimum 26).
Building needs JDK 17 or newer.

### Platform notes
| | Send | Copy | Settings |
|---|---|---|---|
| Android | share sheet (picture via the FileProvider in `androidApp`) | clipboard | SharedPreferences |
| iOS | UIActivityViewController | UIPasteboard | NSUserDefaults |
| Desktop | not shown (no share sheet; Copy does it) | clipboard (picture + text) | java.util.prefs |
| Web | Web Share, shown only where the browser can share files | async Clipboard API | localStorage |

On the web, the clipboard needs HTTPS (or localhost), and some browsers ask permission the first time.

## Project layout
Five Gradle modules:

| Module | What it holds | Depends on |
|---|---|---|
| `core` | the translation engine and dictionary loader (`com.madsonnoir.tokipona.core`); pure Kotlin | nothing |
| `sitelen` | sitelen sitelen parsing, layout and rendering, and sitelen pona encoding (`…glyphs`); pure Kotlin | `core` |
| `composeApp` | the shared app: Compose UI, `TranslatorViewModel`, platform code, bundled data; desktop, iOS and web entry points | `core`, `sitelen` |
| `androidApp` | the Android app: `MainActivity`, manifest, FileProvider, Android resources | `composeApp` |
| `testkit` | helpers for the JVM tests: golden-file snapshots, test dictionary | `core` |

### core: translation
- `TokiPonaToEnglish`: li/e/la/pi/o grammar, preverbs (`wile`, `ken`…), "X ala X" questions, names, "X li pona
  tawa Y" (Y likes X), "kama" + noun (become), time phrases, and set phrases.
- `EnglishToTokiPona`: runs four stateless stages (`EnglishNormalizer` → `SentenceRewrites` → `EnglishTagger` →
  `ClauseBuilder`) over word lists in `EnglishVocabulary`. Keeps line breaks and records which English sentence
  produced each toki pona sentence (for captions).
- `Lexicon` (toki pona words, compounds, grammar words), `TokiPonaOrg` (the tokipona.org lists), `LanguageGuess`
  (which language was typed), `English` (agreement and articles), `normalizeSpaces` (pasted-text spaces).
- `Dictionary` loads the word data from text files at start-up (see [Customizing](#customizing)). Both translators
  are stateless, so one instance can be shared across threads.

### sitelen: glyphs
- `SitelenPona`: Latin ↔ UCSUR glyphs, with names in cartouches.
- `sitelensitelen/`: `SsParser` → `SsLayoutEngine` (tries every down/across packing and keeps the legible ones;
  every layout is kept for tapping) → `SsRenderer` (a flat list of draw operations) → `SsOcclusion` (shrinks
  glyphs that are too hidden, closes gaps). `SsGlyphs`/`SsDocument` run that pipeline and cache drawings;
  `ContainerArt` describes the decorated containers; `SsPage` flows sentences onto pages; `RenderConfig` holds
  the visual tuning.

### composeApp: the app
- `TranslatorViewModel`: the screen state (`UiState`); debounced translation off the main thread, direction
  detection, swap, settings and export.
- `App.kt`: the screen. `glyphs/`: the glyph views (`GlyphText`, `SitelenSitelenView`), the sitelen pona
  picture and the captions.
- `Platform.kt`: `PlatformServices` (share, copy, settings), the real `SystemPlatform`, and the `expect`
  functions implemented in `androidMain`, `iosMain`, `desktopMain` and `wasmJsMain`. Tests pass a fake.

## Testing
| What | Command | Where |
|---|---|---|
| Engine unit + snapshot tests | `./gradlew :core:jvmTest :sitelen:jvmTest` | `core/src/jvmTest`, `sitelen/src/jvmTest` |
| Desktop UI tests (fake platform) | `./gradlew :composeApp:desktopTest` | `composeApp/src/desktopTest` |
| Android device tests (real app) | `./gradlew :androidApp:connectedDebugAndroidTest`, with an emulator or phone | `androidApp/src/androidTest` |
| Witness Tests (watch the app run) | `./gradlew :composeApp:witness` | `composeApp/src/desktopTest/.../witness` |

- **Snapshots**: `core`'s `translations.txt` holds every line of `translation-corpus.txt` translated both ways;
  `sitelen`'s `sitelen-sitelen.txt` holds the drawing (one line per shape) of sentences that cover every container
  rule. A change fails the test and writes the new output to that module's `build/snapshots/`, plus
  `sitelen-sitelen.svg` to look at. To accept an intended change: `./gradlew jvmTest -PupdateSnapshots=true`, then
  commit the updated goldens.
- **Android device tests** check what the desktop tests can't: the dictionary and glyphs loading from the app's
  Android resources, copying a picture through the FileProvider, and settings in SharedPreferences.
- **Witness Tests** script the real desktop app at human speed for visual QA. Only cases that haven't passed yet
  run (`composeApp/witness-ledger.txt`); `-Pall=true` runs every case, `-Pcase=<id>` one case. Reports go to
  `composeApp/build/witness/`.
- **Pre-commit hook** (`.githooks/pre-commit`): checks imports in staged Kotlin files and runs the engine tests.
  Turn it on once per clone with `git config core.hooksPath .githooks`; skip it once with `git commit --no-verify`.
- **Unused imports**: `python3 tools/check_unused_imports.py --check $(git ls-files '*.kt')` (drop `--check` to fix).
- **CI** (`.github/workflows/ci.yml`), on every push to `main` and on pull requests: import check, engine and UI
  tests, desktop/Android/web builds, Android device tests on an emulator, and the iOS compile. Failed runs attach
  test reports and snapshot output.

## Releases
Push a version tag to publish a GitHub release: `git tag v1.2.0 && git push origin v1.2.0`. The release workflow
(`.github/workflows/release.yml`) runs the tests, builds the macOS `.dmg`, Windows `.msi` and Linux `.deb` installers
(each on its own OS) and the web app (a zipped static site), and attaches them to a release named after the tag, with
notes from the commits. Tags must be `vMAJOR.MINOR.PATCH` (MAJOR 1-255, MINOR 0-255, PATCH 0-65535: the Windows
installer's limits); the version goes into the installers. Mobile builds aren't released yet (Android has only
debug builds, iOS has no Xcode project). The installers aren't code-signed, so macOS and Windows warn when they're
first opened.

## Customizing
The word data is plain text in `composeApp/src/commonMain/composeResources/files/dictionary/`; no code changes needed:
- `english-words.txt`: English → toki pona, in `[sections]` (`[verbs]`, `[nouns]`, `[adjectives]`, `[sentence-idioms]`…)
- `toki-pona-words.txt`: each toki pona word's English, as `word|noun|modifier|verb|intransitive`
- `compound-overrides.txt`: hand-picked glosses for multi-word phrases (`jan pona=friend`); these beat the tokipona.org lists
- `tokipona-org-*.txt`: generated from tokipona.org; regenerate rather than hand-edit

After an edit, run the engine tests: `DictionaryTest` catches malformed lines, and the translation snapshot shows
every translation the edit changed (accept with `-PupdateSnapshots=true`). Add a test line for each fix.

Also: `EnglishToTokiPona(customNames = mapOf("sarah" to "Sala"))` pins name spellings; `SsPageLayout` holds the page
margins, column count and gaps; `RenderConfig` tunes how sitelen sitelen glyphs are sized and overlapped.
Color sets (`SsColors.kt`, `SsBucket.kt`) work like a paint bucket. Each glyph is drawn once onto a grid the way
it looks (white, ink, outside), and its white is split into the areas its lines enclose. A fill is a pour point
(as fractions of the glyph's viewBox) and a color; drawing paints that point's area clipped to the white shapes,
before the lines. A set maps glyph id → its pours (a container's tall and wide versions share the base container's).
Sets are saved as small text files in the app's settings store (`SsColorSetStore`), split into parts so no stored
value gets too long; sets in the first format (whole shapes) are turned into pours when the glyphs load.

## Credits
sitelen sitelen glyphs are jan Same's vectorization of Jonathan Gabel's design, drawn by a Kotlin port of Olaf
Janssen's sitelen-sitelen-renderer (MIT). sitelen pona uses the nasin nanpa font (OFL). Dictionary compounds and
glosses include data from tokipona.org. See THIRD_PARTY_NOTICES.md.
