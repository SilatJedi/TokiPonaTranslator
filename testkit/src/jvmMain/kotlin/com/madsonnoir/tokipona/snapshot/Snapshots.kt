package com.madsonnoir.tokipona.snapshot

import java.io.File
import kotlin.test.fail

/**
 * Golden-file checks. Goldens live in `src/jvmTest/snapshots/` and are committed.
 *
 * - A mismatch fails the test and writes the new output to `build/snapshots/` (plus any review files).
 * - A missing golden is written and the test fails once, so a new snapshot is always reviewed.
 * - When a change is intended, accept it: `./gradlew jvmTest -PupdateSnapshots=true`.
 */
object Snapshots {
    /** Rewrite goldens instead of comparing (-PupdateSnapshots=true). */
    private val update = System.getProperty("snapshots.update") == "true"
    /** The committed golden files. */
    private val goldens = File("src/jvmTest/snapshots")
    /** Where actual outputs and review sheets are written. */
    val output = File("build/snapshots")

    /** Compares [actual] with golden [name]; [review] files (name to content) are written to [output] for a look. */
    fun check(name: String, actual: String, review: Map<String, String> = emptyMap()) {
        output.mkdirs()
        review.forEach { (file, content) -> File(output, file).writeText(content) }
        val golden = File(goldens, name)
        if (update || !golden.exists()) {
            val isNew = !golden.exists()
            golden.parentFile.mkdirs()
            golden.writeText(actual)
            if (isNew && !update) fail("New snapshot written: ${golden.path}. Review it, then commit it.")
            return
        }
        val expected = golden.readText()
        if (expected == actual) return
        File(output, name).writeText(actual)
        val e = expected.lines(); val a = actual.lines()
        val i = (0 until maxOf(e.size, a.size)).first { e.getOrNull(it) != a.getOrNull(it) }
        fail(
            "Snapshot $name differs at line ${i + 1}:\n  expected: ${e.getOrNull(i)}\n  actual:   ${a.getOrNull(i)}\n" +
                "New output: ${File(output, name).path}. If the change is intended, run with -PupdateSnapshots=true.",
        )
    }
}
