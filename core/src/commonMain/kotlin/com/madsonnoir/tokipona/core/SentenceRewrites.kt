package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishVocabulary.adjectives
import com.madsonnoir.tokipona.core.EnglishVocabulary.feelingAdjectives
import com.madsonnoir.tokipona.core.EnglishVocabulary.stems

/** Stage 2 of [EnglishToTokiPona]: whole-sentence rewrites applied before the word rules (sense verbs, clause splits). */
internal object SentenceRewrites {
    /** A rewritten sentence; [looking] = it was "S looks X", so the toki pona gets "lukin" at the end. */
    internal class SenseRewrite(val text: String, val looking: Boolean = false)

    /**
     * Sense verbs have no toki pona verb: you say what the smell / taste / sound of something is.
     *  - "S smell(s) ADJ"      -> "S's smell is ADJ"        ("you smell bad" -> "kon sina li ike")
     *  - "S smell(s) like X"   -> "S's smell is like X"     ("it smells like fish" -> "kon ona li sama kala")
     *  - "S smell(s)" / "S stink(s)" -> "S's smell is bad" ("my feet smell" -> "kon noka mi li ike")
     *  - "I smell X"           -> "I feel the smell of X"   ("mi pilin e kon pi telo wawa")
     * Same for taste (pilin uta) and sound (kalama). "S looks/seems X" becomes "S is X", with lukin added for looks.
     * Returns null when the sentence has no sense verb to rewrite.
     */
    internal fun senseRewrite(text: String): SenseRewrite? {
        // "you look tired" -> "you are tired" + lukin ("sina wile lape lukin"); "you seem happy" -> plain "is"
        LOOK_SEEM_RE.find(text)?.let { lm ->
            val (subj, verb, rest) = lm.destructured
            val sw = subj.lowercase().split(' ')
            val r0 = rest.lowercase().split(' ').first().trim(',', '.', '!', '?')
            if (sw.first() in setOf("do", "does", "did", "can", "will", "what", "how", "why") || r0 in setOf("at", "for", "like", "into", "up", "around", "after"))
                return null
            val be = when { verb.endsWith("ed") -> if (sw.last() in setOf("you", "we", "they")) "were" else "was"
                sw.last() == "i" -> "am"; sw.last() in setOf("you", "we", "they") -> "are"; else -> "is" }
            return SenseRewrite("$subj $be $rest", looking = verb.lowercase().startsWith("look"))
        }
        val m = SENSE_VERB_RE
            .find(text) ?: return null
        val subj = m.groupValues[1].trim(); val verb = m.groupValues[2].lowercase(); val rest = m.groupValues[3].trim()
        if (subj.isEmpty() || subj.split(' ').size > 4) return null
        val sl = subj.lowercase()
        // "do you smell...", questions and modal forms are left to the normal grammar
        if (sl.split(' ').first() in setOf("do", "does", "did", "can", "will", "would", "could", "what", "how", "why")) return null
        val noun = when {
            // "scent", not "smell": "smell" is also a verb and the grammar would read it as one
            verb.startsWith("smell") || verb.startsWith("st") -> "scent"
            verb.startsWith("taste") -> "taste"
            else -> "sound"
        }
        val pastTense = verb.endsWith("ed") || verb in setOf("smelt", "stank")
        val be = if (pastTense) "was" else "is"
        val owner = mapOf(
            "i" to "my", "you" to "your", "he" to "his", "she" to "her", "it" to "its", "we" to "our",
            "they" to "their", "this" to "this", "that" to "that",
        )[sl]
        fun of(n: String) = when {
            owner == "this" || owner == "that" -> "the $n of $sl"
            owner != null -> "$owner $n"
            else -> "the $n of $subj"
        }
        val words = rest.split(' ').filter { it.isNotBlank() }
        val first = words.firstOrNull()?.lowercase()?.trim(',', '.', '!', '?')
        fun isAdj(w: String) = w in adjectives || w in feelingAdjectives || stems(w).any { it in adjectives || it in feelingAdjectives } ||
            w in setOf("bad", "good", "nice", "great", "awful", "terrible", "gross", "sweet", "sour", "bitter", "salty", "spicy", "delicious", "funny", "weird", "strange", "loud", "quiet")
        return when {
            words.isEmpty() -> if (noun == "scent") "${of("scent")} $be bad" else null
            verb.startsWith("st") -> "${of("scent")} $be bad"
            first == "like" -> "${of(noun)} $be like ${words.drop(1).joinToString(" ")}"
            isAdj(first!!) || first in setOf("so", "very", "really", "too", "kind", "pretty") -> "${of(noun)} $be $rest"
            sl in setOf("i", "we", "you", "they") && noun != "sound" -> "$subj ${if (pastTense) "felt" else "feel"} the $noun of $rest"
            else -> null
        }?.let(::SenseRewrite)
    }

    /** "and" followed by a new subject + verb joins two clauses. */
    internal fun clauseAndIndex(items: List<Item>): Int {
        for (i in items.indices) {
            if (items[i].k != K.AND) continue
            val next = items.getOrNull(i + 1) ?: continue
            if (next.k == K.PRON || next.k == K.NAME) {
                val after = items.drop(i + 2)
                if (after.any { it.k == K.VERB || it.k == K.COP || it.k == K.PREVERB || it.k == K.LIKE }) return i
            }
        }
        return -1
    }
}
