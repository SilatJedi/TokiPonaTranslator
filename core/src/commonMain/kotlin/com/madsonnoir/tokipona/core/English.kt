package com.madsonnoir.tokipona.core

/** Small English grammar helpers shared by both translators. */
internal object English {

    /** Grammatical person, for verb agreement: I, you, he/she/it/they (one), and plural. */
    enum class Person { FIRST_SG, SECOND, THIRD_SG, PLURAL }

    /** Third-person verbs that don't just add -s. */
    private val IRREGULAR_3SG = mapOf("have" to "has", "be" to "is", "do" to "does", "go" to "goes")
    /** Modal verbs, which never take -s ("she can"). */
    private val MODALS = setOf("can", "must", "will", "should")

    /** Conjugates the first word of a (possibly multi-word) base-form verb phrase. */
    fun conjugate(verbPhrase: String, person: Person): String {
        if (person != Person.THIRD_SG || verbPhrase.isBlank()) return verbPhrase
        val first = verbPhrase.substringBefore(' ')
        val rest = verbPhrase.removePrefix(first)
        if (first in MODALS) return verbPhrase
        val conj = IRREGULAR_3SG[first] ?: when {
            first.endsWith("y") && first.length > 1 && first[first.length - 2] !in "aeiou" ->
                first.dropLast(1) + "ies"
            first.endsWith("s") || first.endsWith("sh") || first.endsWith("ch") ||
                first.endsWith("x") || first.endsWith("o") -> first + "es"
            else -> first + "s"
        }
        return conj + rest
    }

    /** The present tense of "to be" for [person]: am, is or are. */
    fun copula(person: Person): String = when (person) {
        Person.FIRST_SG -> "am"
        Person.THIRD_SG -> "is"
        else -> "are"
    }

    /** "do" or "does", for questions and negatives ("does not know"). */
    fun doAux(person: Person): String = if (person == Person.THIRD_SG) "does" else "do"

    /**
     * Adds "a"/"an" in front of [phrase], unless it starts with a word that never takes one (possessives, names, mass nouns...).
     */
    fun article(phrase: String): String {
        val nounPhrase = phrase.trim()
        if (nounPhrase.isBlank()) return nounPhrase
        val first = nounPhrase.substringBefore(' ')
        if (first.isEmpty()) return nounPhrase
        val noArticle = setOf(
            "my", "your", "their", "our", "this", "all", "many", "no", "which", "the",
            "everything", "nothing", "everyone", "someone", "who", "what", "now", "today",
            "tonight", "tomorrow", "yesterday", "always", "toki", "love", "water", "food", "money",
            "music", "happiness", "sadness", "alcohol", "coffee", "juice", "knowledge", "air",
        )
        if (first in noArticle || first.first().isUpperCase() || first.first().isDigit()) return nounPhrase
        return if (first.first() in "aeiou") "an $nounPhrase" else "a $nounPhrase"
    }

    /** Upper-cases the first letter. */
    fun capitalize(text: String): String = text.replaceFirstChar { it.uppercaseChar() }

    /** The plural of [noun], with the few irregular ones toki pona glosses produce. */
    fun pluralize(noun: String): String = when {
        noun == "person" -> "people"
        noun == "child" -> "children"
        noun == "man" -> "men"
        noun == "woman" -> "women"
        noun.endsWith("s") || noun.endsWith("sh") || noun.endsWith("ch") -> noun + "es"
        noun.endsWith("y") && noun.length > 1 && noun[noun.length - 2] !in "aeiou" -> noun.dropLast(1) + "ies"
        else -> noun + "s"
    }
}
