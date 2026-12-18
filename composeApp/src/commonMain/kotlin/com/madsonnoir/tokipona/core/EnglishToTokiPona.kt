package com.madsonnoir.tokipona.core

/**
 * Rule-based English -> toki pona.
 *
 * Handles simple sentences well (subject, verb, objects, prepositions, adjectives, possessives,
 * negation, yes/no and wh- questions, imperatives, time words, names) and falls back to
 * [bracketed] English for words it can't place. Over-literal output is expected for complex
 * English; that's the nature of toki pona's 120-ish word vocabulary.
 *
 * Edge cases handled:
 *  - "I like X"        -> "X li pona tawa mi"   (toki pona has no verb "like")
 *  - "I'm sorry"       -> "mi pakala"           (the idiomatic apology)
 *  - "I miss you"      -> "mi wile lukin e sina"
 *  - "I'm happy/sad/tired/hungry" -> "mi pilin pona", "mi pilin ike", "mi wile lape", "mi wile moku"
 *  - "mi"/"sina" subjects drop "li", everything else uses it ("mi mute li ...")
 *  - time words move to the front as "... la"  ("I'll see you tomorrow" -> "tenpo suno kama la mi lukin e sina")
 *  - names become toki pona names with a head noun ("Sarah" -> "jan Sala", "in Canada" -> "lon ma Kanata")
 *  - "Do you X?"       -> "sina X ala X?"
 *  - numbers           -> nasin nanpa pona (20 = mute, 5 = luka, 2 = tu, 1 = wan, 100 = ale)
 *  - contractions, plural/tense endings ("eating", "loved", "dogs") are stripped before lookup
 */
class EnglishToTokiPona(private val customNames: Map<String, String> = emptyMap()) {

    private enum class K { PRON, NOUN, ADJ, VERB, PREVERB, PREP, POSS, WH, TIME, NEG, AUX, COP, MODAL,
        INTENS, ADV, AND, OR, BUT, NAME, NUM, OF, COMMA, DROP, UNKNOWN, LIKE, VOC }

    private data class Item(val en: String, val tp: String, val k: K)

    // ------------------------------------------------------------------ vocabulary

    private val sentenceIdioms = mapOf(
        "hello" to "toki!", "hi" to "toki!", "hey" to "toki!", "good morning" to "suno pona!",
        "sounds good" to "pona!", "that sounds good" to "pona!", "sounds great" to "pona a!",
        "that sounds great" to "pona a!", "that sounds fun" to "musi a!", "sounds like a plan" to "pona!",
        "that sounds bad" to "ike a!", "sorry" to "mi pakala.", "i am sorry" to "mi pakala.",
        "i am so sorry" to "mi pakala mute.", "happy birthday" to "tenpo suno mama pona!",
        "happy anniversary" to "tenpo sike olin pona!", "merry christmas" to "tenpo musi pona!",
        "good night" to "lape pona!", "goodnight" to "lape pona!", "goodbye" to "tawa pona!",
        "bye" to "tawa pona!", "see you" to "tawa pona!", "see you later" to "mi lukin e sina lon tenpo kama!",
        "thank you" to "sina pona!", "thanks" to "sina pona!", "thank you so much" to "sina pona mute!",
        "how are you" to "sina pilin seme?", "how are you doing" to "sina pilin seme?",
        "how was your day" to "tenpo suno sina li seme?", "i love you" to "mi olin e sina.",
        "i love you too" to "mi kin li olin e sina.", "i love you so much" to "mi olin mute e sina.",
        "love you" to "mi olin e sina.", "i miss you" to "mi wile lukin e sina.",
        "yes" to "lon.", "yeah" to "lon.", "no" to "ala.", "ok" to "pona.", "okay" to "pona.",
        "welcome" to "kama pona!", "i do not know" to "mi sona ala.", "sorry" to "mi pakala.",
        "i am sorry" to "mi pakala.", "what" to "seme?", "good job" to "pali pona!", "cool" to "pona!",
        "i am home" to "mi kama lon tomo.", "sleep well" to "lape pona!", "enjoy your meal" to "moku pona!",
        "congratulations" to "pona a!", "wow" to "a!", "haha" to "a a a!", "lol" to "a a a!",
        "me too" to "mi kin.", "good" to "pona.", "great" to "pona mute!", "awesome" to "epiku!",
    )

    private val phrases: List<Pair<String, Item>> = listOf(
        "going to" to Item("going to", "", K.AUX),
        "want to" to Item("want to", "wile", K.PREVERB),
        "wanna" to Item("wanna", "wile", K.PREVERB),
        "need to" to Item("need to", "wile", K.PREVERB),
        "have to" to Item("have to", "wile", K.PREVERB),
        "has to" to Item("has to", "wile", K.PREVERB),
        "able to" to Item("able to", "ken", K.PREVERB),
        "try to" to Item("try to", "lukin", K.PREVERB),
        "start to" to Item("start to", "open", K.PREVERB),
        "begin to" to Item("begin to", "open", K.PREVERB),
        "know how to" to Item("know how to", "sona", K.PREVERB),
        "a lot of" to Item("a lot of", "mute", K.ADJ),
        "lots of" to Item("lots of", "mute", K.ADJ),
        "a lot" to Item("a lot", "mute", K.INTENS),
        "so much" to Item("so much", "mute", K.INTENS),
        "very much" to Item("very much", "mute", K.INTENS),
        "my love" to Item("my love", "jan olin", K.VOC),
        "my dear" to Item("my dear", "jan olin", K.VOC),
        "my darling" to Item("my darling", "jan olin", K.VOC),
        "my sweetheart" to Item("my sweetheart", "jan olin", K.VOC),
        "my wife" to Item("my wife", "meli olin mi", K.NOUN),
        "my husband" to Item("my husband", "mije olin mi", K.NOUN),
        "a little" to Item("a little", "lili", K.INTENS),
        "next to" to Item("next to", "poka", K.PREP),
        "because of" to Item("because of", "tan", K.PREP),
        "right now" to Item("right now", "tenpo ni", K.TIME),
        "this morning" to Item("this morning", "tenpo suno ni", K.TIME),
        "in the morning" to Item("in the morning", "tenpo suno open", K.TIME),
        "at night" to Item("at night", "tenpo pimeja", K.TIME),
        "every day" to Item("every day", "tenpo suno ale", K.TIME),
        "each other" to Item("each other", "ona", K.PRON),
        "of course" to Item("of course", "lon a", K.ADV),
        "ice cream" to Item("ice cream", "moku lete", K.NOUN),
        "video game" to Item("video game", "musi", K.NOUN),
        "living room" to Item("living room", "tomo", K.NOUN),
        "let us" to Item("let us", "mi mute o", K.DROP),
    )

    private val pronouns = mapOf(
        "i" to "mi", "me" to "mi", "myself" to "mi", "you" to "sina", "yourself" to "sina", "ya" to "sina",
        "he" to "ona", "him" to "ona", "she" to "ona", "her" to "ona", "it" to "ona", "they" to "ona",
        "them" to "ona", "we" to "mi mute", "us" to "mi mute", "yall" to "sina mute",
        "this" to "ni", "that" to "ni", "these" to "ni", "those" to "ni", "everyone" to "jan ale",
        "everybody" to "jan ale", "someone" to "jan", "somebody" to "jan", "everything" to "ijo ale",
        "something" to "ijo", "nothing" to "ijo ala", "anything" to "ijo",
    )

    private val possessives = mapOf(
        "my" to "mi", "your" to "sina", "his" to "ona", "her" to "ona", "its" to "ona",
        "their" to "ona", "our" to "mi mute",
    )

    private val wh = mapOf(
        "what" to "seme", "who" to "jan seme", "where" to "lon seme", "why" to "tan seme",
        "when" to "tenpo seme", "how" to "nasin seme", "which" to "seme",
    )

    private val timeWords = mapOf(
        "today" to "tenpo suno ni", "tonight" to "tenpo pimeja ni", "tomorrow" to "tenpo suno kama",
        "yesterday" to "tenpo suno pini", "now" to "tenpo ni", "later" to "tenpo kama",
        "soon" to "tenpo kama lili", "always" to "tenpo ale", "sometimes" to "tenpo ante",
        "often" to "tenpo mute", "never" to "tenpo ala", "before" to "tenpo pini", "ago" to "tenpo pini",
        "tomorrow's" to "tenpo suno kama",
    ) + timePhrases()

    /** "this/next/last week" etc., joined into one word ("thisweek") by [expandContractions]. */
    private fun timePhrases(): Map<String, String> {
        val units = mapOf(
            "morning" to "tenpo suno open", "afternoon" to "tenpo suno monsi", "evening" to "tenpo pimeja open",
            "night" to "tenpo pimeja", "weekend" to "tenpo pi pali ala", "week" to "tenpo esun",
            "month" to "tenpo mun", "year" to "tenpo sike", "time" to "tenpo",
        )
        val which = mapOf("this" to "ni", "next" to "kama", "last" to "pini")
        return buildMap { for ((w, tw) in which) for ((u, tu) in units) put("$w$u", "$tu $tw") }
    }

    private val verbs = mapOf(
        "wake" to "pini lape", "woke" to "pini lape", "nap" to "lape lili", "smell" to "kon", "sniff" to "kon",
        "love" to "olin", "adore" to "olin", "want" to "wile", "need" to "wile", "eat" to "moku",
        "drink" to "moku", "go" to "tawa", "walk" to "tawa", "come" to "kama", "arrive" to "kama",
        "see" to "lukin", "look" to "lukin", "watch" to "lukin", "read" to "lukin", "know" to "sona",
        "think" to "pilin", "feel" to "pilin", "say" to "toki", "speak" to "toki", "talk" to "toki",
        "tell" to "toki", "chat" to "toki", "text" to "toki", "make" to "pali", "do" to "pali",
        "work" to "pali", "build" to "pali", "create" to "pali", "give" to "pana", "send" to "pana",
        "have" to "jo", "own" to "jo", "hold" to "jo", "sleep" to "lape", "nap" to "lape",
        "rest" to "lape", "write" to "sitelen", "draw" to "sitelen", "hear" to "kute", "listen" to "kute",
        "play" to "musi", "fight" to "utala", "die" to "moli", "kill" to "moli", "live" to "awen",
        "stay" to "awen", "wait" to "awen", "keep" to "awen", "help" to "pona", "fix" to "pona",
        "break" to "pakala", "open" to "open", "start" to "open", "begin" to "open", "finish" to "pini",
        "stop" to "pini", "end" to "pini", "close" to "pini", "buy" to "esun", "sell" to "esun",
        "shop" to "esun", "use" to "kepeken", "hug" to "luka", "touch" to "luka", "kiss" to "uta",
        "cook" to "seli", "hunt" to "alasa", "search" to "alasa", "learn" to "kama sona",
        "teach" to "pana e sona tawa", "miss" to "wile lukin", "sing" to "kalama musi",
        "dance" to "tawa musi", "run" to "tawa wawa", "drive" to "tawa", "fly" to "tawa kon",
        "swim" to "tawa lon telo", "cry" to "pana e telo oko", "laugh" to "kalama musi",
        "smile" to "pilin pona", "call" to "toki tawa", "find" to "kama jo", "get" to "kama jo",
        "take" to "kama jo", "bring" to "kama e", "leave" to "weka", "understand" to "sona",
        "remember" to "sona", "forget" to "weka e sona", "meet" to "kama lukin", "show" to "pana lukin",
        "wash" to "telo", "clean" to "weka e jaki", "change" to "ante", "grow" to "kama suli",
        "become" to "kama", "try" to "lukin", "hate" to "ike tawa", "worry" to "pilin ike",
        "move" to "tawa", "return" to "kama sin", "count" to "nanpa", "paint" to "kule",
        "lead" to "lawa", "hurt" to "pakala", "win" to "anpa", "lose" to "weka", "pay" to "pana e mani",
        "feed" to "pana e moku tawa", "breathe" to "kon", "visit" to "kama lukin", "enjoy" to "pilin pona",
    )

    /** Predicate adjectives that toki pona says with a verb phrase. */
    private val feelingAdjectives = mapOf(
        "happy" to "pilin pona", "glad" to "pilin pona", "sad" to "pilin ike", "upset" to "pilin ike",
        "angry" to "pilin ike", "mad" to "pilin ike", "tired" to "wile lape", "sleepy" to "wile lape",
        "hungry" to "wile moku", "thirsty" to "wile moku e telo", "scared" to "pilin monsuta",
        "afraid" to "pilin monsuta", "excited" to "pilin wawa", "lonely" to "pilin ike tan jan ala",
        "bored" to "pilin musi ala", "sick" to "pilin ike", "busy" to "pali mute", "late" to "kama monsi",
        "ready" to "pona", "fine" to "pona", "okay" to "pona", "ok" to "pona", "in love" to "olin",
        "sorry" to "pilin ike", "nervous" to "pilin monsuta", "anxious" to "pilin monsuta", "proud" to "pilin suli",
        "jealous" to "pilin wile jo", "calm" to "pilin awen", "confused" to "pilin nasa", "grateful" to "pilin pona",
    )

    private val adjectives = mapOf(
        "messy" to "jaki", "easy" to "pona", "yummy" to "pona moku", "tasty" to "pona moku", "sexy" to "pona lukin mute",
        "good" to "pona", "nice" to "pona", "great" to "pona", "kind" to "pona", "well" to "pona",
        "bad" to "ike", "evil" to "ike", "mean" to "ike", "big" to "suli", "large" to "suli",
        "huge" to "suli", "important" to "suli", "tall" to "suli", "small" to "lili", "little" to "lili",
        "tiny" to "lili", "short" to "lili", "young" to "lili", "beautiful" to "pona lukin",
        "pretty" to "pona lukin", "gorgeous" to "pona lukin", "handsome" to "pona lukin",
        "ugly" to "ike lukin", "cute" to "suwi", "sweet" to "suwi", "adorable" to "suwi",
        "delicious" to "pona moku", "tasty" to "pona moku", "hot" to "seli", "warm" to "seli",
        "cold" to "lete", "cool" to "lete", "new" to "sin", "old" to "sin ala", "strong" to "wawa",
        "powerful" to "wawa", "weird" to "nasa", "strange" to "nasa", "crazy" to "nasa",
        "funny" to "musi", "fun" to "musi", "red" to "loje", "blue" to "laso", "green" to "laso",
        "yellow" to "jelo", "white" to "walo", "black" to "pimeja", "dark" to "pimeja",
        "bright" to "suno", "colorful" to "kule", "same" to "sama", "different" to "ante",
        "other" to "ante", "another" to "ante", "all" to "ale", "every" to "ale", "many" to "mute",
        "much" to "mute", "few" to "lili", "some" to "", "done" to "pini", "finished" to "pini",
        "broken" to "pakala", "dead" to "moli", "awesome" to "epiku", "amazing" to "epiku",
        "first" to "nanpa wan", "second" to "nanpa tu", "last" to "pini", "dirty" to "jaki",
        "gross" to "jaki", "real" to "lon", "true" to "lon", "here" to "lon ni", "there" to "lon ni",
        "away" to "weka", "only" to "taso", "also" to "kin", "too" to "kin", "again" to "sin",
        "spicy" to "namako", "scary" to "monsuta", "full" to "pona", "soft" to "ko", "hard" to "kiwen",
        "long" to "linja", "round" to "sike", "loud" to "kalama", "quiet" to "kalama ala",
        "free" to "mani ala", "safe" to "pona", "wrong" to "ike", "right" to "pona", "correct" to "lon",
        "best" to "pona nanpa wan", "favorite" to "pona nanpa wan", "fast" to "tawa wawa",
        "slow" to "tawa lili", "far" to "weka", "near" to "poka", "close" to "poka",
    )

    private val nouns = mapOf(
        "smell" to "kon", "scent" to "kon", "odor" to "kon", "odour" to "kon", "aroma" to "kon", "stench" to "kon",
        "taste" to "pilin uta", "flavor" to "pilin uta", "flavour" to "pilin uta",
        // everyday words the core lists missed
        "perfume" to "telo kon", "cologne" to "telo kon", "soap" to "ko pi weka jaki", "shampoo" to "ko pi linja lawa",
        "toothbrush" to "ilo pi kiwen uta", "blanket" to "len lape", "pillow" to "supa lawa", "sofa" to "supa monsi",
        "fridge" to "poki lete", "refrigerator" to "poki lete", "stove" to "ilo seli", "microwave" to "ilo seli",
        "dishes" to "supa moku", "cheese" to "ko jelo", "pasta" to "pan linja", "salad" to "kasi moku",
        "sandwich" to "pan", "burger" to "pan soweli", "beef" to "moku soweli", "pork" to "moku soweli",
        "bacon" to "moku soweli", "icecream" to "ko lete suwi", "ice" to "telo kiwen", "banana" to "kili jelo",
        "orange" to "kili jelo loje", "laptop" to "ilo sona", "tablet" to "ilo sona lili", "email" to "lipu ilo",
        "train" to "tomo tawa linja", "bike" to "ilo tawa noka", "bicycle" to "ilo tawa noka", "mall" to "tomo esun suli",
        "nurse" to "jan pi pona sijelo", "grandpa" to "mama mama mije", "grandfather" to "mama mama mije",
        "aunt" to "meli pi kulupu mama", "uncle" to "mije pi kulupu mama", "cousin" to "jan pi kulupu mama",
        "neighbor" to "jan poka", "neighbour" to "jan poka", "afternoon" to "tenpo suno monsi",
        "weekend" to "tenpo pi pali ala", "birthday" to "tenpo suno mama", "anniversary" to "tenpo sike olin",
        "holiday" to "tenpo musi", "christmas" to "tenpo musi pi tenpo lete", "headache" to "pilin ike lawa",
        "cough" to "kalama kon", "fever" to "seli sijelo", "pills" to "misikeke", "pill" to "misikeke",
        "dentist" to "jan pi kiwen uta", "haircut" to "kipisi linja", "bill" to "lipu mani", "budget" to "nasin mani",
        "people" to "jan", "person" to "jan", "human" to "jan", "guy" to "jan", "girl" to "meli",
        "boy" to "mije", "lady" to "meli", "woman" to "meli", "man" to "mije", "wife" to "meli olin",
        "husband" to "mije olin", "partner" to "jan olin", "girlfriend" to "meli olin",
        "boyfriend" to "mije olin", "love" to "olin", "friend" to "jan pona", "buddy" to "jan pona",
        "child" to "jan lili", "kid" to "jan lili", "baby" to "jan lili", "son" to "mije lili",
        "daughter" to "meli lili", "mom" to "mama meli", "mother" to "mama meli", "mum" to "mama meli",
        "dad" to "mama mije", "father" to "mama mije", "parent" to "mama", "family" to "kulupu mama",
        "dog" to "soweli", "cat" to "soweli", "animal" to "soweli", "pet" to "soweli", "bird" to "waso",
        "fish" to "kala", "bug" to "pipi", "home" to "tomo", "house" to "tomo", "room" to "tomo",
        "building" to "tomo", "car" to "tomo tawa", "bus" to "tomo tawa", "plane" to "tomo tawa kon",
        "boat" to "tomo tawa telo", "phone" to "ilo toki", "computer" to "ilo nanpa", "tv" to "ilo lukin",
        "music" to "kalama musi", "song" to "kalama musi", "movie" to "sitelen tawa", "film" to "sitelen tawa",
        "picture" to "sitelen", "photo" to "sitelen", "book" to "lipu", "letter" to "lipu",
        "paper" to "lipu", "message" to "toki", "word" to "nimi", "name" to "nimi", "day" to "tenpo suno",
        "night" to "tenpo pimeja", "morning" to "tenpo suno open", "evening" to "tenpo pimeja open",
        "time" to "tenpo", "year" to "sike suno", "week" to "tenpo suno luka tu",
        "world" to "ma", "country" to "ma", "land" to "ma", "city" to "ma tomo", "town" to "ma tomo",
        "outside" to "ma", "heart" to "pilin", "feeling" to "pilin", "coffee" to "telo wawa",
        "tea" to "telo kasi", "beer" to "telo nasa", "wine" to "telo nasa", "alcohol" to "telo nasa",
        "water" to "telo", "juice" to "telo kili", "milk" to "telo walo", "food" to "moku",
        "dinner" to "moku", "lunch" to "moku", "breakfast" to "moku open", "meal" to "moku",
        "pizza" to "pan", "bread" to "pan", "rice" to "pan", "fruit" to "kili", "apple" to "kili loje",
        "vegetable" to "kili", "candy" to "moku suwi", "dessert" to "moku suwi", "money" to "mani",
        "job" to "pali", "work" to "pali", "game" to "musi", "god" to "jan sewi", "sky" to "sewi",
        "sun" to "suno", "moon" to "mun", "star" to "mun", "tree" to "kasi", "flower" to "kasi",
        "plant" to "kasi", "thing" to "ijo", "stuff" to "ijo", "way" to "nasin", "road" to "nasin",
        "street" to "nasin", "idea" to "sona", "knowledge" to "sona", "language" to "toki",
        "body" to "sijelo", "head" to "lawa", "face" to "sinpin", "eye" to "oko", "hand" to "luka",
        "leg" to "noka", "foot" to "noka", "mouth" to "uta", "lips" to "uta", "skin" to "selo",
        "clothes" to "len", "shirt" to "len", "bed" to "supa lape", "table" to "supa",
        "chair" to "supa monsi", "door" to "lupa", "window" to "lupa", "fire" to "seli",
        "air" to "kon", "spirit" to "kon", "soul" to "kon", "color" to "kule", "group" to "kulupu",
        "team" to "kulupu", "store" to "esun", "shop" to "esun", "market" to "esun", "number" to "nanpa",
        "line" to "linja", "hair" to "linja lawa", "ball" to "sike", "circle" to "sike", "box" to "poki",
        "cup" to "poki", "bag" to "poki", "tool" to "ilo", "mountain" to "nena", "hill" to "nena",
        "nose" to "nena", "ocean" to "telo suli", "sea" to "telo suli", "lake" to "telo",
        "river" to "telo", "rain" to "telo sewi", "snow" to "ko lete", "mushroom" to "soko",
        "raccoon" to "kijetesantakalu", "medicine" to "misikeke", "problem" to "pakala",
        "mistake" to "pakala", "dream" to "lape", "story" to "toki", "joke" to "toki musi",
        "fun" to "musi", "party" to "musi", "gift" to "pana", "present" to "pana", "kiss" to "uta",
        "hug" to "luka", "life" to "lon", "death" to "moli", "war" to "utala", "peace" to "utala ala",
        "school" to "tomo sona", "teacher" to "jan sona", "doctor" to "jan misikeke", "boss" to "jan lawa",
        "stage" to "supa", "show" to "musi", "band" to "kulupu kalama", "guitar" to "ilo kalama",
        "drum" to "ilo kalama", "app" to "ilo", "cake" to "pan suwi", "cookie" to "pan suwi",
        "chocolate" to "moku suwi", "sugar" to "suwi", "meat" to "moku soweli", "egg" to "sike mama",
        "kitchen" to "tomo moku", "bathroom" to "tomo telo", "bedroom" to "tomo lape", "office" to "tomo pali",
        "restaurant" to "tomo moku", "hospital" to "tomo misikeke", "church" to "tomo sewi",
        "hope" to "wile", "wish" to "wile", "art" to "sitelen", "secret" to "sona len",
    )

    private val vocatives = setOf("honey", "babe", "baby", "darling", "sweetheart", "dear", "love", "sweetie", "hun", "my love", "beautiful", "gorgeous", "handsome", "sweetpea", "boo")
    private val dropWords = setOf("the", "a", "an", "please", "just", "really", "actually", "so", "very", "then", "well")
    private val aux = setOf("do", "does", "did", "will", "would", "shall", "should", "gonna", "been", "being")
    private val copulas = setOf("am", "is", "are", "was", "were", "be")
    private val modals = mapOf("can" to "ken", "could" to "ken", "may" to "ken", "might" to "ken", "must" to "wile")
    private val preps = mapOf(
        "in" to "lon", "at" to "lon", "on" to "lon", "inside" to "insa", "into" to "insa",
        "to" to "tawa", "toward" to "tawa", "towards" to "tawa", "for" to "tawa", "from" to "tan",
        "because" to "tan", "with" to "kepeken", "by" to "kepeken", "like" to "sama", "as" to "sama",
        "near" to "poka", "beside" to "poka", "under" to "anpa", "below" to "anpa", "above" to "sewi",
        "over" to "sewi", "behind" to "monsi", "about" to "",
    )

    // ------------------------------------------------------------------ public

    /** Line breaks are kept: each line is translated on its own (they become column breaks in sitelen sitelen). */
    fun translate(text: String): Translation {
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size <= 1) return translateLine(text)
        val parts = lines.map { translateLine(it) }
        return Translation(parts.joinToString("\n") { it.output }, "", parts.flatMap { it.unknown }, parts.flatMap { it.sources })
    }

    private fun translateLine(text: String): Translation {
        val unknown = mutableListOf<String>()
        val out = mutableListOf<String>()
        val sources = mutableListOf<Pair<String, String>>()
        SENTENCE_RE.findAll(text).forEach { m ->
            val chunk = m.value.trim()
            if (chunk.isEmpty()) return@forEach
            val question = chunk.endsWith("?")
            val exclaim = chunk.endsWith("!")
            val tp = translateSentence(chunk.trimEnd('.', '!', '?'), question, exclaim, unknown)
            out += tp
            sources += tp to chunk
        }
        return Translation(out.joinToString(" "), "", unknown, sources)
    }

    // ------------------------------------------------------------------ sentence level


    /**
     * Sense verbs have no toki pona verb: you say what the smell / taste / sound of something is.
     *  - "S smell(s) ADJ"      -> "S's smell is ADJ"        ("you smell bad" -> "kon sina li ike")
     *  - "S smell(s) like X"   -> "S's smell is like X"     ("it smells like fish" -> "kon ona li sama kala")
     *  - "S smell(s)" / "S stink(s)" -> "S's smell is bad" ("my feet smell" -> "kon noka mi li ike")
     *  - "I smell X"           -> "I feel the smell of X"   ("mi pilin e kon pi telo wawa")
     * Same for taste (pilin uta) and sound (kalama).
     */
    /** A rewritten sentence; [looking] = it was "S looks X", so the toki pona gets "lukin" at the end. */
    private class SenseRewrite(val text: String, val looking: Boolean = false)

    private fun senseRewrite(text: String): SenseRewrite? {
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

    /** [rewritten]: this sentence already came out of [senseRewrite], so don't rewrite it again. */
    private fun translateSentence(
        raw: String,
        question: Boolean,
        exclaim: Boolean,
        unknown: MutableList<String>,
        rewritten: Boolean = false,
    ): String {
        val expanded = expandContractions(raw)
        val key = expanded.lowercase().replace(NON_WORD_RE, " ").replace(WHITESPACE_RE, " ").trim()
        sentenceIdioms[key]?.let { return it }

        // "you smell bad" -> "your smell is bad" -> "kon sina li ike" (toki pona says it with a noun)
        if (!rewritten) senseRewrite(expanded.trim())?.let { r ->
            val out = translateSentence(r.text, question, exclaim, unknown, rewritten = true)
            // "looks" = "is ... to the eye": put lukin after the description, before the end mark
            val body = out.trimEnd('.', '!', '?')
            return if (!r.looking || body.endsWith(" lukin")) out else "$body lukin" + out.substring(body.length)
        }

        // "hello honey", "hi, how are you?", "good morning my love": greeting + pet name or + sentence
        for (g in greetings.keys.sortedByDescending { it.length }) {
            if (!key.startsWith("$g ")) continue
            val greeting = greetings.getValue(g)
            val rest = expanded.trim().split(WHITESPACE_RE).drop(g.split(" ").size).joinToString(" ").trimStart(',', ' ')
            if (rest.isBlank()) return greeting
            vocativeOf(rest.trimEnd('.', '!', '?', ','))?.let { return "$it o, $greeting" }
            return greeting + " " + translateSentence(rest.trimEnd('.', '!', '?'), question, exclaim, unknown)
        }
        // "Good morning, my love" / "Sarah, I love you": idiom plus vocative
        val commaParts = expanded.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (commaParts.size == 2) {
            for ((a, b) in listOf(commaParts[0] to commaParts[1], commaParts[1] to commaParts[0])) {
                val idiom = sentenceIdioms[a.lowercase().replace(NON_WORD_RE, " ").replace(WHITESPACE_RE, " ").trim()] ?: continue
                val v = vocativeOf(b) ?: continue
                return "$v o, $idiom"
            }
        }
        sentenceIdioms[key.removeSuffix(" too").removeSuffix(" so much")]?.let { if (key.endsWith(" too")) return it.replace("mi ", "mi kin ") }

        val items = tag(expanded, unknown)
        // "but" splits sentences: "X but Y" -> "X. taso Y"
        val butIdx = items.indexOfFirst { it.k == K.BUT }
        if (butIdx > 0) {
            val a = clause(items.subList(0, butIdx), false)
            val b = clause(items.subList(butIdx + 1, items.size), question)
            return "$a. taso $b" + if (question) "?" else "."
        }
        val andSplit = clauseAndIndex(items)
        if (andSplit > 0) {
            val a = clause(items.subList(0, andSplit), false)
            val b = clause(items.subList(andSplit + 1, items.size), question)
            return "$a. $b" + if (question) "?" else if (exclaim) "!" else "."
        }
        val end = when { question -> "?"; exclaim -> "!"; else -> "." }
        return clause(items, question) + end
    }

    private fun vocativeOf(s: String): String? {
        val w = s.lowercase().removePrefix("my ").trim()
        if (w in vocatives) return "jan olin"
        // a capitalized single word is a name, unless it's an ordinary word ("Hi", "Thanks", "You")
        val isKnownWord = w in greetings || w in sentenceIdioms || w in pronouns || lookupContent(w) != null ||
            w in wh || w in timeWords || w in dropWords
        if (s.split(" ").size == 1 && s.first().isUpperCase() && !isKnownWord) return "jan ${tokiponize(s)}"
        return null
    }

    /** Greetings that can start a longer message. */
    private val greetings = mapOf(
        "hello" to "toki!", "hi" to "toki!", "hey" to "toki!", "hiya" to "toki!", "good morning" to "suno pona!",
        "good night" to "lape pona!", "goodnight" to "lape pona!", "good evening" to "toki!",
        "goodbye" to "tawa pona!", "bye" to "tawa pona!", "thank you" to "sina pona!", "thanks" to "sina pona!",
    )

    /** "and" followed by a new subject + verb joins two clauses. */
    private fun clauseAndIndex(items: List<Item>): Int {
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

    private fun expandContractions(s: String): String {
        var r = s.replace('’', '\'').replace(ICE_CREAM_RE, "icecream")
            .replace(TIME_PHRASE_RE) {
                (it.groupValues[1] + it.groupValues[2]).lowercase()
            }
        val rules = listOf(
            "won't" to "will not", "can't" to "can not", "cannot" to "can not", "n't" to " not",
            "'m" to " am", "'re" to " are", "'ll" to " will", "'ve" to " have", "'d" to " would",
            "let's" to "let us", "it's" to "it is", "that's" to "that is", "what's" to "what is",
            "where's" to "where is", "who's" to "who is", "how's" to "how is", "he's" to "he is",
            "she's" to "she is", "there's" to "there is", "y'all" to "yall", "gonna" to "going to",
            "wanna" to "want to", "gotta" to "have to",
        )
        for ((a, b) in rules) r = r.replace(a, b, ignoreCase = true)
        return r.replace(POSSESSIVE_RE) { "${it.groupValues[1]} 's" } // possessive marker
    }

    // ------------------------------------------------------------------ tagging

    private fun tag(s: String, unknown: MutableList<String>): List<Item> {
        val rawTokens = TOKEN_RE.findAll(s).map { it.value }.toList()
        val items = mutableListOf<Item>()
        var i = 0
        while (i < rawTokens.size) {
            val t = rawTokens[i]
            // multi-word phrases, longest first
            var matched = false
            for (len in 3 downTo 2) {
                if (i + len > rawTokens.size) continue
                val p = rawTokens.subList(i, i + len).joinToString(" ").lowercase()
                if (p == "going to" && !nextIsVerb(rawTokens.getOrNull(i + 2))) continue
                val hit = phrases.firstOrNull { it.first == p }?.second
                    ?: feelingAdjectives[p]?.let { Item(p, it, K.ADJ) }
                if (hit != null) { items += hit; i += len; matched = true; break }
            }
            if (matched) continue
            items += tagWord(t, i == 0, items.lastOrNull(), unknown)
            i++
        }
        return items
    }

    private fun tagWord(t: String, sentenceStart: Boolean, prev: Item?, unknown: MutableList<String>): Item {
        if (t == ",") return Item(t, "", K.COMMA)
        if (t == "'s") return Item(t, "", K.POSS) // resolved later
        val w = t.lowercase()

        customNames[w]?.let { return Item(t, it, K.NAME) }
        if (t.all { it.isDigit() }) return Item(t, number(t.toInt()), K.NUM)
        numberWords[w]?.let { return Item(t, number(it), K.NUM) }

        when (w) {
            "not", "no", "never" -> return Item(w, "ala", K.NEG)
            "and" -> return Item(w, "en", K.AND)
            "or" -> return Item(w, "anu", K.OR)
            "but", "however" -> return Item(w, "taso", K.BUT)
            "of" -> return Item(w, "pi", K.OF)
            "like", "likes", "liked" -> return if (prev == null || prev.k in setOf(K.PRON, K.NAME, K.NOUN, K.NEG, K.AUX, K.MODAL, K.TIME, K.ADV, K.PREVERB))
                Item(w, "pona tawa", K.LIKE) else Item(w, "sama", K.PREP)
            "very", "really", "so", "too" -> if (prev?.k == K.ADJ || prev?.k == K.VERB) return Item(w, if (w == "too") "kin" else "mute", K.INTENS)
        }
        if (w in vocatives && (sentenceStart || prev?.k == K.COMMA)) return Item(t, "jan olin", K.VOC)
        if (w in dropWords) return Item(w, "", K.DROP)
        if (w in copulas) return Item(w, "", K.COP)
        if (w in aux) return Item(w, "", K.AUX)
        modals[w]?.let { return Item(w, it, K.MODAL) }
        wh[w]?.let { return Item(w, it, K.WH) }
        timeWords[w]?.let { return Item(w, it, K.TIME) }
        possessives[w]?.let {
            // "her" is a possessive before a noun/adjective, an object pronoun otherwise (resolved later)
            return Item(w, it, K.POSS)
        }
        pronouns[w]?.let { return Item(w, it, K.PRON) }
        preps[w]?.let { return if (it.isEmpty()) Item(w, "", K.DROP) else Item(w, it, K.PREP) }

        // Capitalized non-initial word, or an unknown capitalized initial word -> name
        val looksLikeName = t.first().isUpperCase() && w != "i"
        if (looksLikeName && !sentenceStart && lookupContent(w) == null) {
            return Item(t, tokiponize(t), K.NAME)
        }

        lookupContent(w)?.let { return it }
        for (stem in stems(w)) lookupContent(stem)?.let { return it.copy(en = w) }

        if (looksLikeName) return Item(t, tokiponize(t), K.NAME)
        if (w !in unknown) unknown += w
        return Item(w, "[$w]", K.UNKNOWN)
    }

    private fun nextIsVerb(t: String?): Boolean {
        val w = t?.lowercase() ?: return false
        return verbs.containsKey(w) || stems(w).any { verbs.containsKey(it) }
    }

    private fun lookupContent(w: String): Item? {
        feelingAdjectives[w]?.let { return Item(w, it, K.ADJ) }
        verbs[w]?.let { return Item(w, it, K.VERB) }
        nouns[w]?.let { return Item(w, it, K.NOUN) }
        adjectives[w]?.let { return if (it.isEmpty()) Item(w, "", K.DROP) else Item(w, it, K.ADJ) }
        if (w in Lexicon.CORE && w !in Lexicon.PARTICLES) return Item(w, w, K.NOUN) // already toki pona
        // last resort: the tokipona.org frequency lists ("bank" -> "tomo mani", "pizza" -> "mulapisu")
        TokiPonaOrg.ENGLISH[w]?.let { return Item(w, it, K.NOUN) }
        return null
    }

    private fun stems(w: String): List<String> {
        val out = mutableListOf<String>()
        if (w.endsWith("ies")) out += w.dropLast(3) + "y"
        if (w.endsWith("es")) out += w.dropLast(2)
        if (w.endsWith("s")) out += w.dropLast(1)
        if (w.endsWith("ied")) out += w.dropLast(3) + "y"
        if (w.endsWith("ed")) { out += w.dropLast(2); out += w.dropLast(1); out += w.dropLast(3) }
        if (w.endsWith("ing")) { out += w.dropLast(3); out += w.dropLast(3) + "e"; out += w.dropLast(4) }
        if (w.endsWith("ly")) out += w.dropLast(2)
        if (w.endsWith("er")) { out += w.dropLast(2); out += w.dropLast(1) }
        if (w.endsWith("est")) out += w.dropLast(3)
        val irregular = mapOf(
            "went" to "go", "gone" to "go", "ate" to "eat", "eaten" to "eat", "saw" to "see", "seen" to "see",
            "had" to "have", "has" to "have", "made" to "make", "said" to "say", "told" to "tell",
            "gave" to "give", "given" to "give", "came" to "come", "knew" to "know", "known" to "know",
            "thought" to "think", "felt" to "feel", "slept" to "sleep", "wrote" to "write", "heard" to "hear",
            "bought" to "buy", "sold" to "sell", "took" to "take", "got" to "get", "found" to "find",
            "left" to "leave", "drank" to "drink", "sang" to "sing", "ran" to "run", "brought" to "bring",
            "kept" to "keep", "met" to "meet", "taught" to "teach", "children" to "child", "men" to "man",
            "women" to "woman", "feet" to "foot", "better" to "good", "worse" to "bad", "loving" to "love",
        )
        irregular[w]?.let { out.add(0, it) }
        return out
    }

    private val numberWords = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "twenty" to 20, "hundred" to 100,
    )

    /** nasin nanpa pona: ale=100, mute=20, luka=5, tu=2, wan=1. */
    fun number(n: Int): String {
        if (n <= 0) return "ala"
        var r = n
        val parts = mutableListOf<String>()
        for ((v, word) in listOf(100 to "ale", 20 to "mute", 5 to "luka", 2 to "tu", 1 to "wan")) {
            while (r >= v) { parts += word; r -= v }
        }
        return parts.joinToString(" ")
    }

    /** Turns an English name into a toki pona-shaped name: "Sarah" -> "Sala", "James" -> "Jemesi"-ish. */
    fun tokiponize(name: String): String {
        customNames[name.lowercase()]?.let { return it }
        var s = name.lowercase().filter { it.isLetter() }
        val digraphs = listOf(
            "th" to "t", "ph" to "p", "sh" to "s", "ch" to "s", "ck" to "k", "qu" to "kw", "ee" to "i",
            "ea" to "i", "oo" to "u", "ou" to "u", "ay" to "e", "ey" to "e", "ai" to "e", "ie" to "i",
            "ce" to "se", "ci" to "si", "ge" to "je", "gi" to "ji",
        )
        for ((a, b) in digraphs) s = s.replace(a, b)
        val sb = StringBuilder()
        for ((idx, c) in s.withIndex()) {
            val next = s.getOrNull(idx + 1)
            sb.append(
                when (c) {
                    'b' -> 'p'; 'd' -> 't'; 'g' -> 'k'; 'c' -> 'k'; 'f' -> 'p'; 'v' -> 'w'; 'r' -> 'l'
                    'z' -> 's'; 'q' -> 'k'; 'x' -> 's'; 'h' -> ' '
                    'y' -> if (next == null || next !in "aeiou") 'i' else 'j'
                    else -> c
                }
            )
        }
        s = sb.toString().replace(" ", "")
        // collapse doubled letters
        s = s.fold(StringBuilder()) { acc, c -> if (acc.isNotEmpty() && acc.last() == c) acc else acc.append(c) }.toString()

        val vowels = "aeiou"
        val out = StringBuilder()
        for ((idx, c) in s.withIndex()) {
            val next = s.getOrNull(idx + 1)
            if (c in vowels) {
                // two vowels in a row: toki pona wants a consonant between them, drop the second
                if (out.isNotEmpty() && out.last() in vowels && idx > 0) continue
                out.append(c)
            } else {
                val coda = next == null || next !in vowels
                when {
                    coda && (c == 'n' || c == 'm') && out.isNotEmpty() && out.last() in vowels -> out.append('n')
                    coda -> { /* consonant cluster or final consonant: drop it */ }
                    else -> out.append(c)
                }
            }
        }
        var r = out.toString()
            .replace("ti", "si").replace("ji", "si").replace("wo", "o").replace("wu", "u")
            .replace("nn", "n").replace("nm", "m")
        if (r.isEmpty()) r = "a"
        return r.replaceFirstChar { it.uppercaseChar() }
    }

    // ------------------------------------------------------------------ clause level

    private fun clause(input: List<Item>, question: Boolean): String {
        var items = input.filter { it.k != K.DROP }.toMutableList()

        // vocative: "Honey, ..." / "Sarah, ..." / "..., babe"
        var vocative: String? = null
        if (items.size >= 2 && items[0].k in setOf(K.VOC, K.NAME) && items[1].k == K.COMMA) {
            vocative = voc(items[0]); items = items.drop(2).toMutableList()
        } else if (items.size >= 2 && items.last().k in setOf(K.VOC, K.NAME) && items[items.size - 2].k == K.COMMA) {
            vocative = voc(items.last()); items = items.dropLast(2).toMutableList()
        }
        items = items.filter { it.k != K.COMMA }.toMutableList()
        if (items.isNotEmpty() && items[0].k == K.VOC && items.size == 1) return "${voc(items[0])} o"

        // time words go to the front as "X la"
        val times = items.filter { it.k == K.TIME }.map { it.tp }
        items = items.filter { it.k != K.TIME }.toMutableList()

        // fix "her": possessive only when followed by a noun/adjective
        items = items.mapIndexed { idx, it ->
            if (it.k == K.POSS && it.en == "her") {
                val n = items.getOrNull(idx + 1)
                if (n == null || n.k !in setOf(K.NOUN, K.ADJ, K.NAME, K.UNKNOWN, K.NUM)) Item("her", "ona", K.PRON) else it
            } else it
        }.toMutableList()

        // leading wh-word
        var whItem: Item? = null
        if (items.isNotEmpty() && items[0].k == K.WH) { whItem = items.removeAt(0) }

        // yes/no inversion: "Are you ...", "Do you ...", "Can you ..."
        var yesNo = false
        var copula = false
        var modal: String? = null
        if (items.isNotEmpty() && items[0].k in setOf(K.COP, K.AUX, K.MODAL) && (question || whItem != null)) {
            yesNo = whItem == null
            val first = items.removeAt(0)
            if (first.k == K.COP) copula = true
            if (first.k == K.MODAL) modal = first.tp
        }

        // imperative: starts with a verb (or "let us")
        val letUs = input.any { it.en == "let us" }
        val imperative = letUs || (!question && whItem == null && items.isNotEmpty() &&
            (items[0].k == K.VERB || items[0].k == K.PREVERB || (items[0].k == K.AUX && items.getOrNull(1)?.k == K.NEG)))
        if (items.isNotEmpty() && items[0].k == K.AUX && imperative) items.removeAt(0) // "don't ..."

        // subject
        var idx = 0
        val subjItems = mutableListOf<Item>()
        val npKinds = setOf(K.PRON, K.NOUN, K.ADJ, K.POSS, K.NAME, K.NUM, K.UNKNOWN, K.OF, K.AND, K.OR, K.VOC)
        if (!imperative) {
            // "who loves you": wh-word is the subject
            if (whItem?.en == "who" && items.firstOrNull()?.k in setOf(K.VERB, K.LIKE, K.PREVERB, K.MODAL)) {
                subjItems += Item("who", "jan seme", K.NOUN); whItem = null
            } else if (whItem?.en == "what" && items.firstOrNull()?.k in setOf(K.VERB)) {
                subjItems += Item("what", "seme", K.NOUN); whItem = null
            } else {
                while (idx < items.size && items[idx].k in npKinds) {
                    // stop an "adjective" run that is really the complement: "you are happy" handled by COP split
                    subjItems += items[idx]; idx++
                }
            }
        }
        var rest = items.drop(idx).toMutableList()

        // inverted question: "are you happy" -> subject already consumed, copula flag set
        // statement copula: "I am happy"
        var negated = false
        val preverbs = mutableListOf<String>()
        if (modal != null) preverbs += modal
        loop@ while (rest.isNotEmpty()) {
            when (rest[0].k) {
                K.COP -> { copula = true; rest.removeAt(0) }
                K.AUX -> rest.removeAt(0)
                K.NEG -> { negated = true; rest.removeAt(0) }
                K.MODAL -> { preverbs += rest[0].tp; rest.removeAt(0) }
                K.PREVERB -> { preverbs += rest[0].tp; rest.removeAt(0) }
                K.ADV -> break@loop
                else -> break@loop
            }
        }
        // "keep going", "stop eating": verb used as preverb before another verb
        if (rest.size >= 2 && rest[0].k == K.VERB && rest[1].k == K.VERB && rest[0].tp in setOf("awen", "pini", "open", "lukin", "wile")) {
            preverbs += rest.removeAt(0).tp
        }

        val subjTp = if (subjItems.isEmpty()) "" else np(subjItems)

        // "I like X" -> "X li pona tawa mi"
        if (rest.firstOrNull()?.k == K.LIKE) {
            rest.removeAt(0)
            val objTp = if (rest.isEmpty()) (if (whItem?.en == "what") "seme" else "ni") else np(rest.filter { it.k in npKinds })
            val pred = (if (negated) "pona ala tawa" else if (yesNo) "pona ala pona tawa" else "pona tawa")
            val who = subjTp.ifEmpty { "sina" }
            return prefix(times, vocative) + "${liJoin(objTp)} $pred $who"
        }

        val predicate = StringBuilder()
        val verbItem = rest.firstOrNull()?.takeIf { it.k == K.VERB }
        if (verbItem != null) rest.removeAt(0)

        // split remaining into: adverbs, objects, prepositional phrases
        val objects = mutableListOf<MutableList<Item>>()
        val prepPhrases = mutableListOf<Pair<String, MutableList<Item>>>()
        val advs = mutableListOf<String>()
        var curObj: MutableList<Item>? = null
        var curPrep: MutableList<Item>? = null
        for (it in rest) {
            when (it.k) {
                K.PREP -> { val n = mutableListOf<Item>(); curPrep = n; prepPhrases += it.tp to n; curObj = null }
                K.INTENS, K.ADV -> advs += it.tp
                K.NEG -> negated = true
                K.AUX, K.COP -> {}
                K.AND -> {
                    if (curPrep != null) curPrep.add(it) else curObj = null
                }
                K.WH -> {
                    if (curPrep != null) curPrep.add(Item(it.en, "seme", K.NOUN))
                    else { curObj = mutableListOf(Item(it.en, it.tp, K.NOUN)); objects += curObj }
                }
                K.VERB -> { // second verb ("I want to go eat"): treat as part of the verb chain
                    if (curPrep != null) curPrep.add(Item(it.en, it.tp, K.NOUN))
                    else { curObj = mutableListOf(Item(it.en, it.tp, K.NOUN)); objects += curObj }
                }
                else -> {
                    if (curPrep != null) curPrep.add(it)
                    else {
                        var target = curObj
                        if (target == null) { target = mutableListOf(); objects += target; curObj = target }
                        target.add(it)
                    }
                }
            }
        }

        val head: String
        val headRest: String
        if (verbItem != null) {
            val parts = verbItem.tp.split(" ")
            head = parts.first()
            headRest = parts.drop(1).joinToString(" ")
        } else if (copula || objects.isNotEmpty() || prepPhrases.isNotEmpty() || preverbs.isNotEmpty()) {
            // copula: the first "object" chunk is really the complement
            val complement = objects.firstOrNull()
            if (complement != null) {
                objects.removeAt(0)
                val compTp = np(complement)
                head = compTp.substringBefore(' ')
                headRest = compTp.substringAfter(' ', "")
            } else if (prepPhrases.isNotEmpty()) {
                val (p, np0) = prepPhrases.removeAt(0)
                head = p
                headRest = np(np0)
            } else {
                head = "lon"; headRest = ""
            }
        } else {
            // no verb at all: a bare noun phrase ("my beautiful wife")
            val np0 = np(input.filter { it.k in npKinds })
            return prefix(times, vocative) + np0.ifEmpty { input.joinToString(" ") { it.tp }.trim() }
        }

        // wh-questions placed where toki pona wants them
        var whPrefix = ""
        when (whItem?.en) {
            "what", "which" -> {
                if (verbItem != null && objects.isEmpty()) objects += mutableListOf(Item("what", "seme", K.NOUN))
            }
            "who" -> {
                if (verbItem != null && objects.isEmpty()) objects += mutableListOf(Item("who", "jan seme", K.NOUN))
            }
            "where" -> if (!(head == "lon" && headRest.isEmpty())) prepPhrases += "lon" to mutableListOf(Item("where", "seme", K.NOUN))
            "why" -> whPrefix = "tan seme la "
            "when" -> whPrefix = "tenpo seme la "
            "how" -> prepPhrases += "kepeken" to mutableListOf(Item("how", "nasin seme", K.NOUN))
        }

        var headRest2 = headRest
        if (whItem?.en == "where" && head == "lon" && headRest.isEmpty()) headRest2 = "seme"

        // motion verbs take their destination directly: "go home" -> "tawa tomo", not "tawa e tomo"
        var motionTarget = ""
        if (head == "tawa" && headRest.isEmpty()) {
            if (objects.isNotEmpty()) { motionTarget = np(objects.removeAt(0)) }
            else if (prepPhrases.firstOrNull()?.first == "tawa") { motionTarget = np(prepPhrases.removeAt(0).second) }
        } else if (head == "kama" && headRest.isEmpty() && objects.isNotEmpty()) {
            motionTarget = "tawa " + np(objects.removeAt(0))
        }

        // assemble predicate: preverbs, head (ala / X ala X), rest of head, adverbs, objects, preps
        val chain = preverbs + head
        val first = chain.first()
        // copula complements negate at the end: "ona li pilin pona ala", not "pilin ala pona"
        val negateWhole = verbItem == null && preverbs.isEmpty() && headRest2.isNotBlank() && !yesNo
        predicate.append(first)
        if (yesNo) predicate.append(" ala $first") else if (negated && !negateWhole) predicate.append(" ala")
        if (chain.size > 1) predicate.append(" " + chain.drop(1).joinToString(" "))
        if (headRest2.isNotBlank()) predicate.append(" $headRest2")
        if (negateWhole && negated) predicate.append(" ala")
        if (motionTarget.isNotBlank()) predicate.append(" $motionTarget")
        if (advs.isNotEmpty()) predicate.append(" " + advs.joinToString(" "))
        for (o in objects) if (o.isNotEmpty()) {
            val oTp = if (o.size == 1 && o[0].tp == "seme") "seme" else np(o)
            // a verb that ends in a preposition ("toki tawa" = talk to) takes its object directly: no "e"
            val endsInPrep = predicate.split(' ').lastOrNull() in Lexicon.PREPOSITIONS && advs.isEmpty()
            predicate.append(if (endsInPrep) " $oTp" else " e $oTp")
        }
        for ((p, np0) in prepPhrases) predicate.append(" $p ${np(np0)}")

        // "what is this?" -> "ni li seme?", "who are you?" -> "sina jan seme?"
        if (verbItem == null && whItem != null && whItem.en in setOf("what", "who", "which") && copula) {
            val q = if (whItem.en == "who") "jan seme" else "seme"
            val subj = if (subjTp.isEmpty()) np(objects.flatten()) else subjTp
            return prefix(times, vocative) + whPrefix + "${liJoin(subj.ifEmpty { "ni" })} $q"
        }

        val body = when {
            imperative && letUs -> "mi mute o $predicate"
            imperative -> "o $predicate"
            subjTp.isEmpty() -> predicate.toString()
            else -> "${liJoin(subjTp)} $predicate"
        }
        return prefix(times, vocative) + whPrefix + body
    }

    private fun voc(item: Item): String = if (item.k == K.NAME) "jan ${item.tp}" else item.tp

    private fun prefix(times: List<String>, vocative: String?): String {
        val sb = StringBuilder()
        if (vocative != null) sb.append("$vocative o, ")
        for (t in times) sb.append("$t la ")
        return sb.toString()
    }

    /** "mi" and "sina" alone take no "li"; every other subject does. */
    private fun liJoin(subj: String): String = if (subj == "mi" || subj == "sina") subj else "$subj li"

    // ------------------------------------------------------------------ noun phrases

    private fun np(items: List<Item>): String {
        val clean = items.filter { it.k !in setOf(K.DROP, K.COMMA, K.NEG, K.AUX, K.COP) }
        if (clean.isEmpty()) return ""

        // coordination
        val andIdx = clean.indexOfFirst { it.k == K.AND }
        if (andIdx > 0) return np(clean.subList(0, andIdx)) + " en " + np(clean.subList(andIdx + 1, clean.size))
        val orIdx = clean.indexOfFirst { it.k == K.OR }
        if (orIdx > 0) return np(clean.subList(0, orIdx)) + " anu " + np(clean.subList(orIdx + 1, clean.size))

        // "X of Y" -> "X pi Y"
        val ofIdx = clean.indexOfFirst { it.k == K.OF }
        if (ofIdx > 0) {
            val headTp = np(clean.subList(0, ofIdx))
            val modTp = np(clean.subList(ofIdx + 1, clean.size))
            if (modTp.isEmpty()) return headTp
            // "a lot of food" -> "moku mute"
            if (clean.subList(0, ofIdx).all { it.k == K.ADJ }) return "$modTp $headTp"
            return if (' ' in modTp) "$headTp pi $modTp" else "$headTp $modTp"
        }

        // "Sarah 's car" -> "tomo tawa pi jan Sala"
        val possIdx = clean.indexOfFirst { it.k == K.POSS && it.en == "'s" }
        if (possIdx > 0) {
            val owner = np(clean.subList(0, possIdx))
            val owned = np(clean.subList(possIdx + 1, clean.size))
            if (owned.isEmpty()) return owner
            return if (' ' in owner) "$owned pi $owner" else "$owned $owner"
        }

        val poss = clean.filter { it.k == K.POSS }.map { it.tp }
        val nums = clean.filter { it.k == K.NUM }.map { it.tp }
        val names = clean.filter { it.k == K.NAME }
        val contentWords = clean.filter { it.k in setOf(K.NOUN, K.PRON, K.UNKNOWN, K.VOC) }
        val adjs = clean.filter { it.k == K.ADJ || it.k == K.INTENS }.map { it.tp }

        if (contentWords.isEmpty() && names.isNotEmpty()) {
            val name = names.joinToString(" ") { it.tp }
            val headNoun = if (names.first().en.lowercase() in placeHints) "ma" else "jan"
            return listOf("$headNoun $name").plus(adjs).joinToString(" ")
        }
        if (contentWords.isEmpty()) {
            // only adjectives: "happy", "very good"
            return (adjs + nums + poss).joinToString(" ")
        }

        // English puts the head noun last: "coffee cup" -> head "cup", modifier "coffee"
        val headItem = contentWords.last()
        val nounMods = contentWords.dropLast(1).map { it.tp }
        val head = headItem.tp

        val single = mutableListOf<String>()
        val multi = mutableListOf<String>()
        for (m in (nounMods + adjs).reversed()) if (' ' in m && m != "nanpa wan" && m != "nanpa tu") multi += m else single += m
        val parts = mutableListOf(head)
        parts += single
        parts += nums
        if (names.isNotEmpty()) parts += names.joinToString(" ") { it.tp }
        parts += poss.map { if (' ' in it && multi.isEmpty()) it else it }
        for (m in multi) parts += "pi $m"
        return parts.joinToString(" ").replace(WHITESPACE_RE, " ").trim()
    }

    private val placeHints = setOf(
        "america", "usa", "canada", "mexico", "utah", "ogden", "england", "france", "spain", "japan",
        "china", "germany", "italy", "brazil", "europe", "africa", "asia", "california", "texas",
        "london", "paris", "tokyo", "york", "vegas", "colorado", "idaho", "nevada", "arizona",
    )
}

// Patterns compiled once, not on every call.
private val SENTENCE_RE = Regex("[^.!?\\n]+[.!?]*")
private val LOOK_SEEM_RE = Regex("^(.+?)\\s+(look|looks|looked|seem|seems|seemed)\\s+(.+)$", RegexOption.IGNORE_CASE)
private val SENSE_VERB_RE = Regex("^(.+?)\\s+(smell|smells|smelled|smelt|stink|stinks|stank|taste|tastes|tasted|sound|sounds|sounded)(?:\\s+(.*))?$", RegexOption.IGNORE_CASE)
private val NON_WORD_RE = Regex("[^a-z0-9' ]")
private val WHITESPACE_RE = Regex("\\s+")
private val ICE_CREAM_RE = Regex("(?i)\\bice cream\\b")
private val TIME_PHRASE_RE = Regex("(?i)\\b(this|next|last)\\s+(morning|afternoon|evening|night|weekend|week|month|year|time)\\b")
private val POSSESSIVE_RE = Regex("(\\w)'s\\b")
private val TOKEN_RE = Regex("[A-Za-z0-9']+|,")
