package com.madsonnoir.tokipona.core

/**
 * One toki pona word and the English it can stand for, by role.
 *
 * @param noun  gloss when the word heads a noun phrase ("jan" -> "person")
 * @param mod   gloss when the word modifies another ("jan" -> "human")
 * @param verb  transitive gloss, used when the predicate has an "e" object ("moku" -> "eat")
 * @param intrans gloss when the word is a predicate with no object ("lape" -> "sleep").
 *              Blank means "use a copula": "ona li pona" -> "they are good".
 */
data class Entry(
    val word: String,
    val noun: String,
    val mod: String,
    val verb: String,
    val intrans: String,
)

object Lexicon {
    /** Every word: toki-pona-words.txt (word | noun | modifier | transitive verb | intransitive verb). */
    val entries: Map<String, Entry> by lazy {
        Dictionary.lines("toki-pona-words.txt").associate { line ->
            val p = line.split('|').map { it.trim() } + List(5) { "" }
            p[0] to Entry(p[0], p[1], p[2], p[3], p[4])
        }
    }

    val PARTICLES = setOf("li", "e", "la", "pi", "o", "en", "anu", "a")
    val PREPOSITIONS = setOf("lon", "tawa", "tan", "kepeken", "sama", "poka")
    val PREVERBS = mapOf(
        "wile" to "want to", "ken" to "can", "kama" to "come to", "awen" to "keep",
        "sona" to "know how to", "alasa" to "try to", "lukin" to "try to",
        "open" to "start to", "pini" to "stop",
    )

    /**
     * Multi-word expressions read as one idea. Longest match wins. The tokipona.org list fills in
     * everything; the hand-picked glosses below override it.
     */
    val COMPOUNDS: Map<String, String> by lazy { TokiPonaOrg.COMPOUNDS + HAND_COMPOUNDS }

    private val HAND_COMPOUNDS: Map<String, String> by lazy { Dictionary.pairs("compound-overrides.txt") }

    fun get(word: String): Entry? = entries[word]
    fun isWord(word: String): Boolean = word in entries

    /**
     * The official words (pu + ku suli). Only these are trusted as "already toki pona" when they turn up
     * in English input; rarer words like "owe" or "su" are real English words too.
     */
    val CORE: Set<String> by lazy { (PU_ORDER + KU_SULI_ORDER + listOf("ali", "e", "li")).toSet() }

    /** UCSUR / sitelen pona order is the pu word list order, which is alphabetical. */
    val PU_ORDER: List<String> = listOf(
        "a","akesi","ala","alasa","ale","anpa","ante","anu","awen","e","en","esun","ijo","ike","ilo",
        "insa","jaki","jan","jelo","jo","kala","kalama","kama","kasi","ken","kepeken","kili","kiwen",
        "ko","kon","kule","kulupu","kute","la","lape","laso","lawa","len","lete","li","lili","linja",
        "lipu","loje","lon","luka","lukin","lupa","ma","mama","mani","meli","mi","mije","moku","moli",
        "monsi","mu","mun","musi","mute","nanpa","nasa","nasin","nena","ni","nimi","noka","o","olin",
        "ona","open","pakala","pali","palisa","pan","pana","pi","pilin","pimeja","pini","pipi","poka",
        "poki","pona","pu","sama","seli","selo","seme","sewi","sijelo","sike","sin","sina","sinpin",
        "sitelen","sona","soweli","suli","suno","supa","suwi","tan","taso","tawa","telo","tenpo",
        "toki","tomo","tu","unpa","uta","utala","walo","wan","waso","wawa","weka","wile",
    )

    /** ku suli words that follow pu in UCSUR, starting at U+F1978. */
    val KU_SULI_ORDER: List<String> = listOf(
        "namako","kin","oko","kipisi","leko","monsuta","tonsi","jasima","kijetesantakalu",
        "soko","meso","epiku","kokosila","lanpan","n","misikeke","ku",
    )
}
