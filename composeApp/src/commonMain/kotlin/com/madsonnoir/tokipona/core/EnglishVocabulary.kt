package com.madsonnoir.tokipona.core

import com.madsonnoir.tokipona.core.EnglishNormalizer.expandContractions

/** Data for [EnglishToTokiPona]: English word tables, set phrases and word-form helpers. */
internal object EnglishVocabulary {
    internal val sentenceIdioms = mapOf(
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

    internal val phrases: List<Pair<String, Item>> = listOf(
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

    internal val pronouns = mapOf(
        "i" to "mi", "me" to "mi", "myself" to "mi", "you" to "sina", "yourself" to "sina", "ya" to "sina",
        "he" to "ona", "him" to "ona", "she" to "ona", "her" to "ona", "it" to "ona", "they" to "ona",
        "them" to "ona", "we" to "mi mute", "us" to "mi mute", "yall" to "sina mute",
        "this" to "ni", "that" to "ni", "these" to "ni", "those" to "ni", "everyone" to "jan ale",
        "everybody" to "jan ale", "someone" to "jan", "somebody" to "jan", "everything" to "ijo ale",
        "something" to "ijo", "nothing" to "ijo ala", "anything" to "ijo",
    )

    internal val possessives = mapOf(
        "my" to "mi", "your" to "sina", "his" to "ona", "her" to "ona", "its" to "ona",
        "their" to "ona", "our" to "mi mute",
    )

    internal val wh = mapOf(
        "what" to "seme", "who" to "jan seme", "where" to "lon seme", "why" to "tan seme",
        "when" to "tenpo seme", "how" to "nasin seme", "which" to "seme",
    )

    internal val timeWords = mapOf(
        "today" to "tenpo suno ni", "tonight" to "tenpo pimeja ni", "tomorrow" to "tenpo suno kama",
        "yesterday" to "tenpo suno pini", "now" to "tenpo ni", "later" to "tenpo kama",
        "soon" to "tenpo kama lili", "always" to "tenpo ale", "sometimes" to "tenpo ante",
        "often" to "tenpo mute", "never" to "tenpo ala", "before" to "tenpo pini", "ago" to "tenpo pini",
        "tomorrow's" to "tenpo suno kama",
    ) + timePhrases()

    /** "this/next/last week" etc., joined into one word ("thisweek") by [expandContractions]. */
    internal fun timePhrases(): Map<String, String> {
        val units = mapOf(
            "morning" to "tenpo suno open", "afternoon" to "tenpo suno monsi", "evening" to "tenpo pimeja open",
            "night" to "tenpo pimeja", "weekend" to "tenpo pi pali ala", "week" to "tenpo esun",
            "month" to "tenpo mun", "year" to "tenpo sike", "time" to "tenpo",
        )
        val which = mapOf("this" to "ni", "next" to "kama", "last" to "pini")
        return buildMap { for ((w, tw) in which) for ((u, tu) in units) put("$w$u", "$tu $tw") }
    }

    internal val verbs = mapOf(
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
    internal val feelingAdjectives = mapOf(
        "happy" to "pilin pona", "glad" to "pilin pona", "sad" to "pilin ike", "upset" to "pilin ike",
        "angry" to "pilin ike", "mad" to "pilin ike", "tired" to "wile lape", "sleepy" to "wile lape",
        "hungry" to "wile moku", "thirsty" to "wile moku e telo", "scared" to "pilin monsuta",
        "afraid" to "pilin monsuta", "excited" to "pilin wawa", "lonely" to "pilin ike tan jan ala",
        "bored" to "pilin musi ala", "sick" to "pilin ike", "busy" to "pali mute", "late" to "kama monsi",
        "ready" to "pona", "fine" to "pona", "okay" to "pona", "ok" to "pona", "in love" to "olin",
        "sorry" to "pilin ike", "nervous" to "pilin monsuta", "anxious" to "pilin monsuta", "proud" to "pilin suli",
        "jealous" to "pilin wile jo", "calm" to "pilin awen", "confused" to "pilin nasa", "grateful" to "pilin pona",
    )

    internal val adjectives = mapOf(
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

    internal val nouns = mapOf(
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

    internal val vocatives = setOf("honey", "babe", "baby", "darling", "sweetheart", "dear", "love", "sweetie", "hun", "my love", "beautiful", "gorgeous", "handsome", "sweetpea", "boo")

    internal val dropWords = setOf("the", "a", "an", "please", "just", "really", "actually", "so", "very", "then", "well")

    internal val aux = setOf("do", "does", "did", "will", "would", "shall", "should", "gonna", "been", "being")

    internal val copulas = setOf("am", "is", "are", "was", "were", "be")

    internal val modals = mapOf("can" to "ken", "could" to "ken", "may" to "ken", "might" to "ken", "must" to "wile")

    internal val preps = mapOf(
        "in" to "lon", "at" to "lon", "on" to "lon", "inside" to "insa", "into" to "insa",
        "to" to "tawa", "toward" to "tawa", "towards" to "tawa", "for" to "tawa", "from" to "tan",
        "because" to "tan", "with" to "kepeken", "by" to "kepeken", "like" to "sama", "as" to "sama",
        "near" to "poka", "beside" to "poka", "under" to "anpa", "below" to "anpa", "above" to "sewi",
        "over" to "sewi", "behind" to "monsi", "about" to "",
    )

    // ------------------------------------------------------------------ public

    /** Greetings that can start a longer message. */
    internal val greetings = mapOf(
        "hello" to "toki!", "hi" to "toki!", "hey" to "toki!", "hiya" to "toki!", "good morning" to "suno pona!",
        "good night" to "lape pona!", "goodnight" to "lape pona!", "good evening" to "toki!",
        "goodbye" to "tawa pona!", "bye" to "tawa pona!", "thank you" to "sina pona!", "thanks" to "sina pona!",
    )

    internal fun stems(w: String): List<String> {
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

    internal val numberWords = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "twenty" to 20, "hundred" to 100,
    )

    /** nasin nanpa pona: ale=100, mute=20, luka=5, tu=2, wan=1. */
    internal fun number(n: Int): String {
        if (n <= 0) return "ala"
        var r = n
        val parts = mutableListOf<String>()
        for ((v, word) in listOf(100 to "ale", 20 to "mute", 5 to "luka", 2 to "tu", 1 to "wan")) {
            while (r >= v) { parts += word; r -= v }
        }
        return parts.joinToString(" ")
    }

    internal val placeHints = setOf(
        "america", "usa", "canada", "mexico", "utah", "ogden", "england", "france", "spain", "japan",
        "china", "germany", "italy", "brazil", "europe", "africa", "asia", "california", "texas",
        "london", "paris", "tokyo", "york", "vegas", "colorado", "idaho", "nevada", "arizona",
    )
}

// ---------------------------------------------------------------- shared by the stages

/** Part of speech of an English word, as [EnglishTagger] sees it. */
internal enum class K { PRON, NOUN, ADJ, VERB, PREVERB, PREP, POSS, WH, TIME, NEG, AUX, COP, MODAL,
    INTENS, ADV, AND, OR, BUT, NAME, NUM, OF, COMMA, DROP, UNKNOWN, LIKE, VOC }

/** One tagged English word and its toki pona. */
internal data class Item(val en: String, val tp: String, val k: K)

    // ------------------------------------------------------------------ vocabulary

// Patterns compiled once, not on every call.
internal val LOOK_SEEM_RE = Regex("^(.+?)\\s+(look|looks|looked|seem|seems|seemed)\\s+(.+)$", RegexOption.IGNORE_CASE)
internal val SENSE_VERB_RE = Regex("^(.+?)\\s+(smell|smells|smelled|smelt|stink|stinks|stank|taste|tastes|tasted|sound|sounds|sounded)(?:\\s+(.*))?$", RegexOption.IGNORE_CASE)
internal val NON_WORD_RE = Regex("[^a-z0-9' ]")
internal val WHITESPACE_RE = Regex("\\s+")
internal val ICE_CREAM_RE = Regex("(?i)\\bice cream\\b")
internal val TIME_PHRASE_RE = Regex("(?i)\\b(this|next|last)\\s+(morning|afternoon|evening|night|weekend|week|month|year|time)\\b")
internal val POSSESSIVE_RE = Regex("(\\w)'s\\b")
internal val TOKEN_RE = Regex("[A-Za-z0-9']+|,")
