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
    // word | noun | modifier | transitive verb | intransitive verb
    private const val RAW = """
a|ah|ah||
akesi|reptile|reptilian||
ala|nothing|not||
alasa|hunt|hunting|hunt|hunt
ale|everything|all||
ali|everything|all||
anpa|bottom|low|defeat|bow down
ante|difference|different|change|change
anu|or|||
awen|stay|lasting|keep|stay
e||||
en|and|||
esun|market|commercial|trade|shop
ijo|thing|of something||
ike|badness|bad|make bad|
ilo|tool|mechanical|use|
insa|inside|inner||
jaki|dirt|gross|pollute|
jan|person|human|personify|
jelo|yellow|yellow|make yellow|
jo|possession||have|have things
kala|fish|fishy||swim
kalama|sound|loud|play|make noise
kama|event|coming|bring|come
kasi|plant|plant|grow|grow
ken|possibility|possible|enable|
kepeken|use||use|
kili|fruit|fruity||
kiwen|stone|hard|harden|
ko|paste|squishy||
kon|air|spiritual||breathe
kule|color|colorful|paint|
kulupu|group|communal|gather|
kute|ear|listening|hear|listen
la||||
lape|sleep|sleepy||sleep
laso|blue|blue||
lawa|head|main|lead|lead
len|clothing|clothed|dress|
lete|cold|cold|cool|
li||||
lili|smallness|small|shrink|
linja|line|long||
lipu|document|paper||
loje|red|red||
lon|truth|real||exist
luka|hand|five|touch|
lukin|eye|visual|see|look
lupa|hole|||
ma|land|outdoor||
mama|parent|parental|create|
mani|money|monetary||
meli|woman|female||
mi|I|my||
mije|man|male||
moku|food|edible|eat|eat
moli|death|dead|kill|die
monsi|back|rear||
mu|moo|||moo
mun|moon|lunar||
musi|game|fun|entertain|play
mute|many|many||
nanpa|number|-th|count|
nasa|weirdness|weird|confuse|
nasin|way|customary|guide|
nena|hill|bumpy||
ni|this|this||
nimi|name|||
noka|leg|lower||
o||||
olin|love|beloved|love|love
ona|they|their||
open|beginning|first|open|begin
pakala|mistake|broken|break|break
pali|work|working|make|work
palisa|stick|long||
pan|bread|grain||
pana|gift||give|give
pi||||
pilin|feeling|emotional|feel|feel
pimeja|black|dark|darken|
pini|end|finished|finish|end
pipi|bug|buggy||
poka|side|nearby||
poki|container|||
pona|goodness|good|fix|
pu|the official toki pona book|||
sama|sameness|same||
seli|fire|hot|heat|
selo|skin|outer||
seme|what|which||
sewi|sky|divine||
sijelo|body|physical||
sike|circle|round||
sin|newness|new|renew|
sina|you|your||
sinpin|face|front||
sitelen|picture|written|write|write
sona|knowledge|wise|know|know
soweli|animal|furry||
suli|size|big|enlarge|grow
suno|sun|bright|light up|shine
supa|table|flat||
suwi|candy|sweet|sweeten|
tan|cause|||
taso|only|only||
tawa|movement|moving|move|go
telo|water|wet|wash|
tenpo|time|temporal||
toki|language|talking|say|talk
tomo|house|domestic||
tu|two|two|divide|
unpa|intimacy|intimate||
uta|mouth|oral|kiss|
utala|fight|fighting|fight|fight
walo|white|white|whiten|
wan|one|one|unite|
waso|bird|avian||fly
wawa|strength|strong|strengthen|
weka|absence|away|remove|leave
wile|desire|wanted|want|want
kin|reality|indeed||
namako|spice|spicy|spice up|
oko|eye|visual|see|look
kipisi|piece|split|cut|
leko|square|square||
monsuta|monster|scary|scare|
tonsi|nonbinary person|nonbinary||
jasima|reflection|opposite|mirror|
kijetesantakalu|raccoon|raccoon-like||
soko|mushroom|fungal||
meso|middle|average||
epiku|awesomeness|epic||
kokosila|speaking another language|||speak another language
lanpan|catch|caught|take|
misikeke|medicine|medical|heal|
n|hmm|||
ku|the toki pona dictionary|||
yupekosi|botched remake|botched|botch|
samu|word-making|coined|coin|make up words
apeja|shame|ashamed|shame|feel ashamed
mulapisu|pizza|pizza||
majuna|old age|old||
powe|pretense|fake|fake|pretend
misa|rodent|rodent||
isipin|thought|imaginary|imagine|think
unu|purple|purple||
pake|barrier|blocked|block|stop
linluwi|network|online|network|
kapesi|brown|brown||
wa|wow|||
kiki|spike|spiky|sharpen|
sutopatikuna|platypus|platypus||
kan|company|together|accompany|
waleja|context|contextual||
kuntu|laughter|funny|laugh at|laugh
ete|beyond|beyond|exceed|
loka|limb|limb||
po|four|four||
taki|attraction|sticky|attach|stick
oke|okay|okay||
ke|alright|||
teje|right|right||
soto|left|left||
pata|sibling|sibling||
kamalawala|revolution|revolutionary|overthrow|rebel
likujo|collection|seven||
peto|crying|tearful|cry over|cry
pomotolo|tomato|tomato||
usawi|magic|magical|enchant|
kese|queerness|queer||
san|three|three||
ewe|stone|stone||
nimisin|new word|coined||
su|storybook|of the storybooks||
wuwojiti|forbidden syllable|rule-breaking|break the syllable rules|
omekapo|goodbye|||
nja|meow|||meow
mijomi|gay man|gay||
melome|lesbian|lesbian||
puwa|fluff|fluffy|fluff up|
owe|totalitarianism|Orwellian||
jami|yumminess|yummy||
wekama|short absence|away for now||be right back
kulijo|coolness|cool||
pika|electricity|electric|electrify|
ojuta|ligma joke|||
penpo|pure toki pona|in pure toki pona||
wasoweli|bird-beast|bird-beast||
"""

    val entries: Map<String, Entry> = RAW.trim().lines()
        .filter { it.isNotBlank() }
        .associate { line ->
            val p = line.split('|').map { it.trim() } + List(5) { "" }
            p[0] to Entry(p[0], p[1], p[2], p[3], p[4])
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

    private val HAND_COMPOUNDS: Map<String, String> = mapOf(
        "jan pona" to "friend", "jan lili" to "child", "jan olin" to "sweetheart",
        "jan sona" to "expert", "jan pali" to "worker", "jan utala" to "soldier",
        "jan sewi" to "god", "jan ale" to "everyone", "jan ante" to "someone else",
        "jan seme" to "who", "jan suli" to "adult", "jan musi" to "performer",
        "mama meli" to "mother", "mama mije" to "father", "meli olin" to "wife",
        "mije olin" to "husband", "telo nasa" to "alcohol", "tomo tawa" to "car",
        "tomo tawa kon" to "airplane", "tomo tawa telo" to "boat",
        "tomo moku" to "restaurant", "tomo telo" to "bathroom", "tomo lape" to "bedroom",
        "tomo pali" to "workplace", "ma tomo" to "city", "telo suli" to "ocean",
        "moku suwi" to "dessert", "ilo toki" to "phone", "ilo sitelen" to "pen",
        "ilo lukin" to "screen", "ilo nanpa" to "computer", "ilo musi" to "toy",
        "kalama musi" to "music", "pilin pona" to "happiness", "pilin ike" to "sadness",
        "tenpo suno" to "day", "tenpo pimeja" to "night", "tenpo ni" to "now",
        "tenpo pini" to "the past", "tenpo kama" to "the future", "tenpo suli" to "a long time",
        "tenpo lili" to "a moment", "tenpo seme" to "when", "tenpo ale" to "always",
        "tenpo suno ni" to "today", "tenpo pimeja ni" to "tonight",
        "tenpo suno kama" to "tomorrow", "tenpo suno pini" to "yesterday",
        "pona lukin" to "beautiful", "ike lukin" to "ugly", "ijo ala" to "nothing",
        "ijo ale" to "everything", "ijo seme" to "what", "nasin seme" to "how",
        "ma seme" to "where", "toki pona" to "toki pona", "lipu sona" to "textbook",
        "soweli lili" to "pet", "sike mama" to "egg", "nimi mi" to "my name",
        "kili loje" to "apple", "telo wawa" to "coffee", "telo kili" to "juice",
        "misa suli" to "capybara",
    )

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
