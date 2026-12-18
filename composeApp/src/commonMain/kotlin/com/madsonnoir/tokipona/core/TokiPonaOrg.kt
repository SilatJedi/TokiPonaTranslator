package com.madsonnoir.tokipona.core

// Data GENERATED from tokipona.org word lists (nimi_pu.txt, nimi_pi_pu_ala.txt, compounds.txt, 2021-05), kept in
// composeResources/files/dictionary/tokipona-org-*.txt. Source: http://tokipona.org/compounds.txt - "If you use
// this data in your project, please provide a link back to this file." Glosses are each entry's most frequent
// translation, lightly cleaned. Regenerate rather than hand-edit; compound-overrides.txt takes priority.

/** Community-sourced compounds and glosses from tokipona.org (jan Sonja's frequency lists). */
object TokiPonaOrg {
    /** Multi-word noun phrases -> English ("tomo mani" -> "bank"). */
    val COMPOUNDS: Map<String, String> by lazy { Dictionary.pairs("tokipona-org-compounds.txt") }

    /** "X la" openers -> English ("pona la" -> "Fortunately"). Keys are X without "la". */
    val LA_PHRASES: Map<String, String> by lazy { Dictionary.pairs("tokipona-org-la-phrases.txt") }

    /** Whole-sentence phrases ("pona a" -> "Fantastic!"). */
    val SENTENCES: Map<String, String> by lazy { Dictionary.pairs("tokipona-org-sentences.txt") }

    /** English word -> toki pona, the most frequent use across all three lists ("bank" -> "tomo mani"). */
    val ENGLISH: Map<String, String> by lazy { Dictionary.pairs("tokipona-org-english.txt") }
}
