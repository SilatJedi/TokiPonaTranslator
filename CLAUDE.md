# Working on Toki Pona Translator

This is the master prompt for AI assistants (and a checklist for people) working in this repo. Read README.md
first: it explains what the app does, the module layout, how to run it and every test command. This file is how
work is done here.

## The project in one paragraph
An offline English ↔ toki pona translator for Android, iOS, desktop and web (Kotlin Multiplatform, Compose
Multiplatform, Kotlin/Wasm), written for messaging. `core` translates (pure Kotlin), `sitelen` encodes sitelen pona
and lays out and draws sitelen sitelen, including color sets and the paint bucket (pure Kotlin), `composeApp` is
the shared Compose UI with per-platform code, `androidApp` is the Android shell, and `testkit` helps the JVM tests.

## Rules
1. **Never guess.** Before writing code against an API (Compose, Material 3, Gradle, the Kotlin stdlib), confirm
   its package, signature and status (deprecated? experimental?) from the library's source or docs, not memory.
   If something can't be verified, say so plainly instead of presenting it as known.
2. **Shared code must build on every platform.** `commonMain` (core, sitelen, composeApp) can't use JVM-only APIs
   (`toSortedMap`, `String.format`, `java.*`, `synchronized`…). Compiling for the JVM alone won't catch them;
   building for iOS or JS will. Use common equivalents (`entries.sortedBy { it.key }`, …).
3. **One piece at a time.** Finish a change, report it, and let the owner review and commit before the next.
4. **Tests come with the change:**
   - engine changes (core, sitelen): unit tests in that module's `jvmTest`;
   - UI changes: a test in `composeApp/src/desktopTest/.../AppUiTest.kt`, using tags from `UiTags` (never on-screen
     wording);
   - visible behavior: a Witness case (`witness/Witness.kt`); when a case changes, bump its `version` so it runs
     again;
   - a failing test with no message: read `composeApp/build/test-results/desktopTest/TEST-*.xml` for the full one.
5. **Last step of every change set:** `python3 tools/check_unused_imports.py` (it misses imports used only as
   member functions; the IDE's warnings are the final word).
6. **Names are written out.** No abbreviated names (`width`, not `w`; `viewModel`, not `vm`), except conventional
   ones: `i`, `j`, `x`, `y`, `it`, `id`, `dp`, `px`, `png`, `url`, `uri`, `svg`, `dx`, `dy`, `min…`/`max…`.
7. **Document everything.** Every class, function and property gets a KDoc line in plain words; say why, not just
   what, where it isn't obvious. Keep README.md current when features change.
8. **American English** everywhere: UI text, comments, docs, dictionary entries, test texts.
9. **UI text** is short and plain; segmented-button labels are capitalized ("Fit to Message").
10. **Don't break saved data.** Setting keys (`ssFrame`, `ssPaper`, `colorSets`…) and stored formats (color sets
    carry a version header) never change meaning; add a migration when a format changes.
11. **Use current APIs, not deprecated ones.** When writing code, check that what you call isn't deprecated (rule 1)
    and use its replacement, as named in its deprecation note. Fix deprecation warnings as they appear rather than
    letting them pile up. If something deprecated is the only way to do the job, keep it, add a comment saying why,
    and suppress the warning only at that spot.

## Things that are easy to get wrong
- **Compose scopes:** inside `Column`/`Row` content, `BoxWithConstraints`'s `maxWidth`/`maxHeight` can't be
  reached; read them into a `val` first. A `clip` also stops touches, so put `pointerInput` before `clip` when
  edges and corners must respond.
- **Coloring:** a glyph's fillable areas come from `SsBucket` (the glyph drawn onto a grid and split at its lines);
  fills are pour points plus colors. White is never painted over a colored area (it would leave seams). The li box
  and the cloud or capsule around spelled-out words are drawn in code and fill whole (`SsColorSet.LI_BOX`,
  `SsColorSet.CLOUD`, which both the cloud and the capsule use).
- **Platform differences:** Send exists only where there's a share sheet (`PlatformServices.canShare`); Android's
  system Back is handled with `SystemBackHandler`; per-platform files are `*.android.kt`, `*.ios.kt`,
  `*.desktop.kt`, `*.wasmJs.kt`.
- **Help screenshots** (`composeResources/files/help/<mobile|desktop|web>/`) are generated, never hand-edited:
  `./gradlew :composeApp:helpScreenshots` (CI does it on pushes to `main` and commits changes). They use the Inter
  font from the test resources so they look the same on any machine; `help/screenshots.txt` records which code
  each was made from, so unchanged ones are skipped. When a topic's screen changes, update its script in
  `HelpScreenshots.kt` and its text in `HelpContent.kt`.
- **Snapshots:** an intended change to translations or sitelen sitelen drawings is accepted with
  `./gradlew jvmTest -PupdateSnapshots=true`; review the diff before committing the goldens.

## Changelists (Android Studio)
When asked to sort changes into changelists ("changelist task"):
1. The IDE must be closed (it overwrites `.idea/workspace.xml` on exit). Ask if unsure.
2. Back up `.idea/workspace.xml` first.
3. Build the lists from `git status`, not from what the IDE last recorded, so every changed and new file is in one.
4. Changelists hold whole files; when one file has several pieces of work, say so and ask which list it goes in.
5. Name each list after the piece of work, keep the XML valid (parse it afterward), and report what went where.

## Commands you'll use most
| What | Command |
|---|---|
| Engine tests | `./gradlew :core:jvmTest :sitelen:jvmTest` |
| UI tests | `./gradlew :composeApp:desktopTest` |
| iOS compile check (shared code) | `./gradlew :composeApp:compileKotlinIosSimulatorArm64` |
| Witness Tests | `./gradlew :composeApp:witness` (`-Pcase=<id>`, `-Pall=true`) |
| Help screenshots | `./gradlew :composeApp:helpScreenshots` (`-Pforce=true` remakes all) |
| Unused imports | `python3 tools/check_unused_imports.py` |
| Pre-commit hook (once per clone) | `git config core.hooksPath .githooks` |
| Publish a release (desktop installers + web) | `git tag v1.2.0 && git push origin v1.2.0` |
