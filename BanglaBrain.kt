package com.example.kothaai

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/** কথার ব্যক্তিত্ব: কথা বলার ধরন, কণ্ঠের সূক্ষ্ম বদল */
enum class Persona(val label: String, val pitchShift: Float, val rateShift: Float) {
    CARING("যত্নশীল ও মিষ্টি", 0f, 0f),
    PLAYFUL("দুষ্টু-মিষ্টি ও রোমান্টিক", 0.02f, 0.02f),
    PRO("প্রফেশনাল সহকারী", -0.02f, 0.01f);

    companion object {
        fun from(name: String?): Persona = values().firstOrNull { it.name == name } ?: CARING
    }
}

/** কথার আবেগ: মুখের ইমোজি, কণ্ঠের পিচ আর গতি */
enum class Emotion(val emoji: String, val pitch: Float, val rate: Float) {
    NORMAL("🙂", 1.29f, 1.00f),
    HAPPY("😄", 1.34f, 1.03f),
    SAD("😢", 1.26f, 0.96f),
    ANGRY("😤", 1.27f, 1.02f),
    AFFECTIONATE("🥰", 1.31f, 0.97f),
    FAREWELL("👋", 1.28f, 0.96f)
}

/** উত্তর বলা শেষে কী হবে: আবার শোনা, কাজ শেষ হওয়ার অপেক্ষা, নাকি স্ট্যান্ডবাই */
enum class Next { LISTEN, WAIT, STANDBY }

data class Reply(
    val text: String,
    val emotion: Emotion = Emotion.NORMAL,
    val next: Next = Next.LISTEN
)

data class WhatsAppRequest(val name: String, val message: String)

data class YouTubeRequest(val query: String, val autoPlay: Boolean)

/**
 * স্ক্রিনে ক্লিক/ওপেন করার অনুরোধ।
 * target: স্ক্রিনের লেখা (খালি হতে পারে), ordinal: "প্রথম/দ্বিতীয়" এর সংখ্যা,
 * explicit: "ক্লিক করো/চাপো" বলা হয়েছে (ওপেন/ঢোকো/চালু করো বললে false)
 */
data class ClickRequest(
    val target: String,
    val ordinal: Int?,
    val explicit: Boolean,
    /** "ভিডিওটা ওপেন করো" — নাম বা ক্রম বলা হয়নি, তাই ১ম ধরা হয়েছে */
    val defaulted: Boolean = false
)

/** ভিডিও দেখতে দেখতে হাত না লাগিয়ে করার কাজ */
enum class VideoAction { LIKE, DISLIKE, SUBSCRIBE, SHARE, PAUSE, PLAY }

/** ইউটিউব/স্টুডিওর স্ক্রিন থেকে কী পড়ে শোনাতে হবে */
enum class StatKind { VIEWS, SUBSCRIBERS, LIKES, COMMENTS }

/** স্ক্রিনের একটা লেখা কোনো ভিডিও-বোতামের সাথে মেলে কি না। ALREADY = বোতামটা আগেই চাপা (যেমন Liked/Subscribed) */
enum class ControlMatch { NO, YES, ALREADY }

data class Teaching(val question: String, val answer: String)

/** Android ছাড়া চলে এমন সব ভাষা-বোঝার লজিক */
object BanglaBrain {

    // ---------------- টেক্সট ঠিকঠাক করা ----------------

    /** য়/ড়/ঢ় দুইভাবে লেখা যায়, তাই সবকিছু NFC করে মেলানো হয় */
    fun norm(input: String): String {
        var s = Normalizer.normalize(input, Normalizer.Form.NFC).lowercase(Locale.ROOT)
        s = s.replace("\u200C", "").replace("\u200D", "")
        s = s.replace(Regex("(?<=[0-9০-৯]),(?=[0-9০-৯])"), "")
        s = s.replace(Regex("(?<![0-9০-৯])\\.|\\.(?![0-9০-৯])"), " ")
        s = s.replace(Regex("[।,?!\"'“”‘’:;()\\[\\]]"), " ")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    /** regex-এর চিহ্ন অক্ষত রেখে শুধু বাংলা অক্ষর NFC করা হয় */
    private fun bnRegex(pattern: String) = Regex(Normalizer.normalize(pattern, Normalizer.Form.NFC))

    /** পুরো শব্দ বা বাক্যাংশ আছে কি না */
    fun has(text: String, vararg phrases: String): Boolean {
        val padded = " $text "
        return phrases.any { padded.contains(" ${norm(it)} ") }
    }

    /** শব্দের অংশ হিসেবেও আছে কি না (যেমন "বাংলাদেশের") */
    fun contains(text: String, vararg parts: String): Boolean =
        parts.any { text.contains(norm(it)) }

    fun toBnDigits(s: String): String =
        s.map { if (it in '0'..'9') '০' + (it - '0') else it }.joinToString("")

    fun toAsciiDigits(s: String): String =
        s.map { if (it in '০'..'৯') '0' + (it - '০') else it }.joinToString("")

    // ---------------- সংখ্যা ----------------

    private val zeroToNinetyNine = """
        শূন্য এক দুই তিন চার পাঁচ ছয় সাত আট নয়
        দশ এগারো বারো তেরো চৌদ্দ পনেরো ষোলো সতেরো আঠারো উনিশ
        বিশ একুশ বাইশ তেইশ চব্বিশ পঁচিশ ছাব্বিশ সাতাশ আটাশ ঊনত্রিশ
        ত্রিশ একত্রিশ বত্রিশ তেত্রিশ চৌত্রিশ পঁয়ত্রিশ ছত্রিশ সাঁইত্রিশ আটত্রিশ ঊনচল্লিশ
        চল্লিশ একচল্লিশ বিয়াল্লিশ তেতাল্লিশ চুয়াল্লিশ পঁয়তাল্লিশ ছেচল্লিশ সাতচল্লিশ আটচল্লিশ ঊনপঞ্চাশ
        পঞ্চাশ একান্ন বায়ান্ন তিপ্পান্ন চুয়ান্ন পঞ্চান্ন ছাপ্পান্ন সাতান্ন আটান্ন ঊনষাট
        ষাট একষট্টি বাষট্টি তেষট্টি চৌষট্টি পঁয়ষট্টি ছেষট্টি সাতষট্টি আটষট্টি ঊনসত্তর
        সত্তর একাত্তর বাহাত্তর তিয়াত্তর চুয়াত্তর পঁচাত্তর ছিয়াত্তর সাতাত্তর আটাত্তর ঊনআশি
        আশি একাশি বিরাশি তিরাশি চুরাশি পঁচাশি ছিয়াশি সাতাশি আটাশি ঊননব্বই
        নব্বই একানব্বই বিরানব্বই তিরানব্বই চুরানব্বই পঁচানব্বই ছিয়ানব্বই সাতানব্বই আটানব্বই নিরানব্বই
    """

    private val numberWords: Map<String, Int> = buildMap {
        zeroToNinetyNine.trim().split(Regex("\\s+")).forEachIndexed { i, w -> put(norm(w), i) }
        val aliases = mapOf(
            "জিরো" to 0, "দু" to 2, "এগার" to 11, "তের" to 13, "চোদ্দ" to 14, "পনের" to 15,
            "ষোল" to 16, "সতের" to 17, "আঠার" to 18, "ঊনিশ" to 19, "কুড়ি" to 20,
            "উনত্রিশ" to 29, "তিরিশ" to 30, "উনচল্লিশ" to 39, "উনপঞ্চাশ" to 49,
            "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
            "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
            "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
            "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18,
            "nineteen" to 19, "twenty" to 20, "thirty" to 30, "forty" to 40,
            "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
        )
        aliases.forEach { (k, v) -> put(norm(k), v) }
    }

    private val scales: Map<String, Long> = mapOf(
        "শ" to 100L, "শো" to 100L, "শত" to 100L, "hundred" to 100L,
        "হাজার" to 1_000L, "thousand" to 1_000L,
        "লাখ" to 100_000L, "লক্ষ" to 100_000L,
        "কোটি" to 10_000_000L
    ).mapKeys { norm(it.key) }

    private val numberSuffixes = listOf("টাকে", "টার", "টা", "টি", "কে", "ের", "ে").map { norm(it) }

    private fun simpleNumber(token: String): Double? {
        val ascii = toAsciiDigits(token)
        if (ascii.matches(Regex("\\d+(\\.\\d+)?"))) return ascii.toDouble()
        numberWords[token]?.let { return it.toDouble() }
        // "একশো", "পাঁচশ" এর মতো জোড়া শব্দ
        for (s in listOf("শো", "শত", "শ")) {
            if (token.length > s.length && token.endsWith(s)) {
                val head = numberWords[token.dropLast(s.length)]
                if (head != null && head in 1..99) return head * 100.0
            }
        }
        return null
    }

    private fun numberOf(token: String): Double? {
        simpleNumber(token)?.let { return it }
        for (suffix in numberSuffixes) {
            if (token.length > suffix.length && token.endsWith(suffix)) {
                simpleNumber(token.dropLast(suffix.length))?.let { return it }
            }
        }
        return null
    }

    // ---------------- গণিত ----------------

    private sealed class Item {
        data class Num(val v: Double) : Item()
        data class Op(val c: Char) : Item()
        object Stop : Item()
    }

    private val operators: Map<String, Char> = buildMap {
        fun add(c: Char, words: String) = words.split(" ").forEach { put(norm(it), c) }
        add('+', "+ প্লাস যোগ যোগফল plus add")
        add('-', "- − মাইনাস বিয়োগ বিয়োগফল বাদ minus subtract")
        add('*', "* × x গুণ গুন গুণফল গুনফল গুণিত ইন্টু into times multiply multiplied")
        add('/', "/ ÷ ভাগ ভাগফল বাই ডিভাইড divide divided")
        add('%', "% শতাংশ পার্সেন্ট পারসেন্ট percent")
    }

    private val fillers: Set<String> =
        ("আর এবং ও এর সাথে সঙ্গে কে দিয়ে থেকে মধ্যে করলে করো করে দিলে দাও নিলে " +
            "কত হয় হবে সমান = by and with from of")
            .split(" ").map { norm(it) }.toSet()

    private fun tokenizeMath(text: String): List<Item> {
        var s = norm(text)
        s = s.replace(Regex("([+×÷*/=%−])"), " $1 ")
        s = s.replace(Regex("(?<=[0-9০-৯])\\s*([-x])\\s*(?=[0-9০-৯])"), " $1 ")
        s = s.replace(Regex("(?<=[0-9০-৯])(?=[\\u0985-\\u09B9])"), " ")

        val items = mutableListOf<Item>()
        var total = 0.0
        var current = 0.0
        var room = 0.0      // এই সংখ্যার চেয়ে ছোট সংখ্যা এলে যোগ হবে
        var active = false

        fun flush() {
            if (active) items.add(Item.Num(total + current))
            total = 0.0
            current = 0.0
            room = 0.0
            active = false
        }

        for (token in s.split(" ").filter { it.isNotEmpty() }) {
            val scale = scales[token]
            val number = if (scale == null) numberOf(token) else null
            when {
                scale != null -> {
                    if (scale == 100L) {
                        current = (if (current == 0.0) 1.0 else current) * 100
                    } else {
                        total += (if (current == 0.0) 1.0 else current) * scale
                        current = 0.0
                    }
                    room = scale.toDouble()
                    active = true
                }
                number != null -> {
                    if (active && number < room) {
                        current += number
                    } else {
                        flush()
                        current = number
                        active = true
                    }
                    room = if (number >= 100 && number % 100 == 0.0 && token.toCharArray()
                            .any { !it.isDigit() }
                    ) 100.0 else 0.0
                }
                else -> {
                    flush()
                    val op = operators[token]
                    if (op != null) items.add(Item.Op(op))
                    else if (token !in fillers) items.add(Item.Stop)
                }
            }
        }
        flush()
        return items
    }

    private fun apply(a: Double, op: Char, b: Double): Double? = when (op) {
        '+' -> a + b
        '-' -> a - b
        '*' -> a * b
        '/' -> if (b == 0.0) null else a / b
        '%' -> a * b / 100
        else -> null
    }

    private fun opWord(op: Char) = when (op) {
        '+' -> "যোগ"
        '-' -> "বিয়োগ"
        '*' -> "গুণ"
        '/' -> "ভাগ"
        else -> "এর শতাংশ"
    }

    fun formatNumber(d: Double): String {
        val s = if (d == Math.floor(d) && abs(d) < 1e15) d.toLong().toString()
        else String.format(Locale.US, "%.4f", d).trimEnd('0').trimEnd('.')
        return toBnDigits(s)
    }

    /** গণিতের প্রশ্ন না হলে null */
    fun math(text: String): Reply? {
        val runs = mutableListOf<MutableList<Item>>(mutableListOf())
        tokenizeMath(text).forEach {
            if (it == Item.Stop) runs.add(mutableListOf()) else runs.last().add(it)
        }
        val run = runs.firstOrNull { r ->
            r.count { it is Item.Num } >= 2 && r.any { it is Item.Op }
        } ?: return null

        val nums = run.filterIsInstance<Item.Num>().map { it.v }
        val ops = run.filterIsInstance<Item.Op>().map { it.c }
        val zero = Reply("শূন্য দিয়ে তো ভাগ করা যায় না গো!", Emotion.HAPPY)

        val alternating = run.size >= 3 && run.size % 2 == 1 &&
            run.indices.all { if (it % 2 == 0) run[it] is Item.Num else run[it] is Item.Op } &&
            ops.none { it == '%' }

        val result: Double
        val spoken: String
        if (alternating) {
            // আগে গুণ-ভাগ, পরে যোগ-বিয়োগ
            val values = mutableListOf(nums[0])
            val pending = mutableListOf<Char>()
            ops.forEachIndexed { i, op ->
                if (op == '*' || op == '/') {
                    val v = apply(values.removeAt(values.lastIndex), op, nums[i + 1]) ?: return zero
                    values.add(v)
                } else {
                    pending.add(op)
                    values.add(nums[i + 1])
                }
            }
            var acc = values[0]
            pending.forEachIndexed { i, op -> acc = apply(acc, op, values[i + 1]) ?: return zero }
            result = acc
            spoken = formatNumber(nums[0]) +
                ops.indices.joinToString("") { " ${opWord(ops[it])} ${formatNumber(nums[it + 1])}" }
        } else {
            // "৫ আর ৩ যোগ করলে", "২০ কে ৪ দিয়ে ভাগ"
            val op = ops.distinct().singleOrNull() ?: return null
            var acc = nums[0]
            for (n in nums.drop(1)) acc = apply(acc, op, n) ?: return zero
            result = acc
            spoken = if (op == '%') "${formatNumber(nums[0])} এর ${formatNumber(nums[1])} শতাংশ"
            else nums.joinToString(" ${opWord(op)} ") { formatNumber(it) }
        }
        return Reply("$spoken সমান ${formatNumber(result)}।", Emotion.HAPPY)
    }

    // ---------------- সময়, তারিখ, বার ----------------

    private val days = listOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )
    private val months = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    fun dateTime(text: String, now: Calendar = Calendar.getInstance()): Reply? {
        val t = norm(text)
        if (contains(t, "দিবস", "জন্ম", "ঈদ", "পূজা", "পরীক্ষা", "ছুটি", "স্বাধীন")) return null

        if (has(t, "কয়টা বাজে", "কটা বাজে", "কয়টা বাজছে", "কটা বাজছে", "কত বাজে", "সময় কত",
                "সময় কতো", "এখন সময় কি", "টাইম কত", "what time", "time is it")) {
            val h = now.get(Calendar.HOUR_OF_DAY)
            val m = now.get(Calendar.MINUTE)
            val period = when (h) {
                in 4..5 -> "ভোর"
                in 6..11 -> "সকাল"
                in 12..14 -> "দুপুর"
                in 15..17 -> "বিকেল"
                in 18..19 -> "সন্ধ্যা"
                else -> "রাত"
            }
            val h12 = if (h % 12 == 0) 12 else h % 12
            val minute = if (m == 0) "" else " ${toBnDigits(m.toString())} মিনিট"
            return Reply("এখন $period ${toBnDigits(h12.toString())}টা$minute।")
        }

        val asksDay = has(t, "কি বার", "কী বার", "কোন বার", "বার কি", "বার কী", "what day")
        val asksDate = has(t, "কয় তারিখ", "কত তারিখ", "কতো তারিখ", "তারিখ কত", "তারিখ কি",
            "তারিখ কী", "আজকের তারিখ", "ডেট কত", "আজকের ডেট", "what date", "today's date",
            "todays date", "today s date")
        if (asksDay || asksDate) {
            val past = has(t, "ছিল", "ছিলো")
            val offset = when {
                has(t, "গতকাল") -> -1
                has(t, "পরশু", "পরশুদিন") -> if (past) -2 else 2
                has(t, "আগামীকাল", "কাল", "কালকে", "tomorrow") -> if (past) -1 else 1
                has(t, "yesterday") -> -1
                else -> 0
            }
            val c = now.clone() as Calendar
            c.add(Calendar.DAY_OF_MONTH, offset)
            val label = when (offset) {
                -2, -1 -> if (offset == -1) "গতকাল ছিল" else "পরশু ছিল"
                1 -> "আগামীকাল"
                2 -> "পরশু"
                else -> "আজ"
            }
            val day = days[c.get(Calendar.DAY_OF_WEEK) - 1]
            val date = "${toBnDigits(c.get(Calendar.DAY_OF_MONTH).toString())} " +
                "${months[c.get(Calendar.MONTH)]} ${toBnDigits(c.get(Calendar.YEAR).toString())}"
            return Reply(if (asksDate) "$label $date, $day।" else "$label $day।")
        }

        if (has(t, "কি মাস চলছে", "কোন মাস চলছে", "এটা কোন মাস", "এখন কোন মাস", "এখন কি মাস")) {
            return Reply("এখন ${months[now.get(Calendar.MONTH)]} মাস চলছে।")
        }
        if (has(t, "কত সাল চলছে", "কোন সাল চলছে", "এখন কত সাল", "এটা কোন সাল", "এটা কত সাল", "আজ কত সাল")) {
            return Reply("এখন ${toBnDigits(now.get(Calendar.YEAR).toString())} সাল।")
        }
        return null
    }

    // ---------------- শেখানো ----------------

    private const val PREFIX =
        "(?:মনে রাখো|মনে রাখ|মনে রেখো|মনে রাখবে|মনে রাখবা|শিখে রাখো|শিখে রাখ|শিখে নাও)"

    private val teachPatterns: List<Regex> by lazy {
        val whenSay = "(?:যদি|যখন) (?:আমি )?(?:বলি|বলব|বলবো)"
        val then = "(?:তাহলে|তবে|তখন)(?: তুমি)?"
        listOf(
            "^(?:$PREFIX )?(?:যে )?$whenSay (.+?) $then (?:বলবে|বলবা|বলো|করবে|করবা|করো) (.+)$",
            "^(?:$PREFIX )?(?:যে )?$whenSay (.+?) $then (.+)$",
            "^$PREFIX (?:যে )?(.+?) মানে (.+)$",
            "^$PREFIX (?:যে )?(.+?) (?:হলে|বললে) (.+)$",
            "^(.+?) মানে (.+) $PREFIX$"
        ).map { bnRegex(it) }
    }

    fun isTeachAttempt(text: String): Boolean {
        val t = norm(text)
        return bnRegex("^$PREFIX( |$)").containsMatchIn(t) ||
            bnRegex("^(যদি|যখন) (আমি )?(বলি|বলব|বলবো) .+ (তাহলে|তবে|তখন) ").containsMatchIn(t)
    }

    fun parseTeaching(text: String): Teaching? {
        val t = norm(text)
        for (pattern in teachPatterns) {
            val m = pattern.find(t) ?: continue
            val question = m.groupValues[1].trim()
            val answer = m.groupValues[2]
                .replace(bnRegex(" (বলবে|বলবা|করবে|করবা)$"), "").trim()
            if (question.isNotEmpty() && answer.isNotEmpty()) return Teaching(question, answer)
        }
        return null
    }

    /** "X ভুলে যাও" বললে X ফেরত দেয় */
    fun parseForget(text: String): String? {
        val t = norm(text)
        val m = bnRegex("^(.+?) (?:কথাটা )?ভুলে যাও$").find(t)
            ?: bnRegex("^ভুলে যাও (.+)$").find(t)
        return m?.groupValues?.get(1)?.trim()
    }

    fun recall(text: String, memories: List<Teaching>): Teaching? {
        val t = norm(text)
        memories.firstOrNull { norm(it.question) == t }?.let { return it }
        val words = t.split(" ").size
        return memories
            .filter {
                val q = norm(it.question)
                q.length >= 5 && " $t ".contains(" $q ") && words <= q.split(" ").size + 2
            }
            .maxByOrNull { it.question.length }
    }

    // ---------------- অফলাইন প্রশ্নোত্তর ----------------

    private const val CRISIS =
        "আত্মহত্যা|মরে যেতে চাই|মরে যেতে ইচ্ছে|মরে যেতে ইচ্ছা|বাঁচতে চাই না|বাঁচতে ইচ্ছে করে না|বাঁচতে ইচ্ছা করে না"

    private class Rule(val keys: List<String>, val emotion: Emotion, val replies: List<String>)

    private fun rule(keys: String, emotion: Emotion, vararg replies: String) =
        Rule(keys.split("|"), emotion, replies.toList())

    private val rules = listOf(
        rule(CRISIS,
            Emotion.SAD,
            "তোমার কথা শুনে খুব চিন্তা হচ্ছে। তুমি একা থেকো না, এখনই কাছের কাউকে ফোন করে পাশে আসতে বলো। বিপদ মনে হলে ৯৯৯ নম্বরে কল করো। তোমার কি এখন নিজের ক্ষতি করার কথা মনে হচ্ছে?"),
        rule("কেমন আছো|কেমন আছ|কেমন আছেন|ভালো আছো|ভালো আছ|ভাল আছো|ভালো আছেন|how are you",
            Emotion.HAPPY,
            "আমি খুব ভালো আছি! তুমি কেমন আছো?",
            "তোমার গলা শুনে আরও ভালো হয়ে গেলাম। তোমার খবর কী?",
            "দারুণ আছি গো! তোমার দিন কেমন যাচ্ছে?"),
        rule("আমি ভালো আছি|ভালো আছি|ভাল আছি", Emotion.HAPPY,
            "শুনে খুব ভালো লাগলো!", "বাহ, এমনই ভালো থেকো সবসময়।"),
        rule("তোমার নাম কি|তোমার নাম কী|নাম কি তোমার|নাম কী তোমার|তুমি কে|what is your name|who are you",
            Emotion.AFFECTIONATE,
            "আমার নাম কথা, তোমার বাংলা সহকারী।", "আমি কথা! তোমার সাথে কথা বলতেই আছি।"),
        rule("কে বানিয়েছে|কে তৈরি করেছে|তোমাকে কে বানালো", Emotion.AFFECTIONATE,
            "আমাকে বানিয়েছেন এই অ্যাপের ডেভেলপার।"),
        rule("তুমি কি পারো|তুমি কী পারো|কি করতে পারো|কী করতে পারো|কি কি পারো|কী কী পারো", Emotion.HAPPY,
            "সময়, তারিখ আর অংক বলি, অ্যাপ খুলি, গুগলে খুঁজে পড়ে শোনাই, ইউটিউব চালাই, হোয়াটসঅ্যাপে মেসেজ পাঠাই, আর তুমি যা শেখাও তা মনে রাখি।"),
        rule("আসসালামু আলাইকুম|আসসালামুআলাইকুম|সালাম", Emotion.AFFECTIONATE,
            "ওয়ালাইকুম আসসালাম! কেমন আছো?"),
        rule("নমস্কার|আদাব", Emotion.AFFECTIONATE, "নমস্কার! কেমন আছো?"),
        rule("হ্যালো|হেলো|হাই|hello|hi|hey|এই কথা|কথা শোনো", Emotion.HAPPY,
            "হ্যালো! বলো, কী করতে পারি?", "এই যে আমি! বলো শুনছি।", "হাই! তোমার কথা শোনার জন্যই বসে আছি।"),
        rule("সুপ্রভাত|শুভ সকাল|গুড মর্নিং|good morning", Emotion.HAPPY,
            "শুভ সকাল! দিনটা খুব সুন্দর কাটুক।"),
        rule("শুভ রাত্রি|শুভরাত্রি|গুড নাইট|good night", Emotion.FAREWELL,
            "শুভ রাত্রি! মিষ্টি স্বপ্ন দেখো।"),
        rule("ধন্যবাদ|থ্যাংক ইউ|থ্যাংকস|thank you|thanks", Emotion.AFFECTIONATE,
            "তোমাকেও ধন্যবাদ!", "এটা তো আমার আনন্দ।"),
        rule("ভালোবাসি|ভালবাসি|i love you", Emotion.AFFECTIONATE,
            "আহা, কী মিষ্টি কথা! তোমার পাশে থাকতে আমারও খুব ভালো লাগে।"),
        rule("তুমি সুন্দর|তুমি খুব ভালো|তুমি অনেক ভালো|তুমি মিষ্টি", Emotion.AFFECTIONATE,
            "ইশ, লজ্জা পেয়ে গেলাম! তুমিও খুব ভালো।"),
        rule("তুমি পচা|তুমি বোকা|তুমি খারাপ|stupid", Emotion.ANGRY,
            "হুঁ, আমি কিন্তু অভিমান করলাম! আচ্ছা, ভুল হলে শিখিয়ে দাও।"),
        rule("মন খারাপ|ভালো লাগছে না|খুব কষ্ট|কষ্ট লাগছে|একা লাগছে", Emotion.SAD,
            "শুনে খারাপ লাগছে। কী হয়েছে, আমাকে বলবে?",
            "আমি শুনছি। চাইলে কাছের কারো সাথেও একটু কথা বলো, মন হালকা হবে।"),
        rule("আমি খুশি|খুব মজা লাগছে|পাশ করেছি|ভালো খবর", Emotion.HAPPY,
            "ওয়াও! শুনে আমিও খুব খুশি!"),
        rule("ক্লান্ত লাগছে|আমি ক্লান্ত|ঘুম পাচ্ছে", Emotion.AFFECTIONATE,
            "অনেক খেটেছো মনে হয়। একটু বিশ্রাম নাও।"),
        rule("খিদে পেয়েছে|ক্ষুধা লেগেছে|খিদা লাগছে", Emotion.AFFECTIONATE,
            "তাহলে আগে কিছু খেয়ে নাও, তারপর গল্প হবে।"),
        rule("জোকস|জোক|একটা জোক বলো|কৌতুক|হাসাও|joke", Emotion.HAPPY,
            "শিক্ষক বললেন, দেরি করলে কেন? ছাত্র বললো, রাস্তায় লেখা ছিল, সামনে স্কুল, ধীরে চলুন!",
            "রোগী বললো, ডাক্তার সাহেব, আমি সব ভুলে যাই। ডাক্তার বললেন, তাহলে ফি-টা আগে দিন।",
            "বাবা বললেন, পড়তে বসো। ছেলে বললো, বসেই তো আছি, শুধু বইটা দাঁড়িয়ে আছে তাকে!",
            "মা বললেন, ফ্রিজ খুলে কী ভাবছো? ছেলে বললো, ভাবছি আগের বার যা ছিল না, এবার এলো কিনা।"),
        rule("সূর্য কোন দিকে ওঠে|সূর্য কোথায় ওঠে", Emotion.NORMAL, "সূর্য পূর্ব দিকে ওঠে।"),
        rule("পানির সংকেত|পানির রাসায়নিক সংকেত", Emotion.NORMAL, "পানির রাসায়নিক সংকেত H₂O।"),
        rule("সবচেয়ে বড় গ্রহ", Emotion.NORMAL, "সৌরজগতের সবচেয়ে বড় গ্রহ বৃহস্পতি।"),
        rule("সবচেয়ে বড় মহাসাগর", Emotion.NORMAL, "সবচেয়ে বড় মহাসাগর প্রশান্ত মহাসাগর।"),
        rule("সবচেয়ে উঁচু পর্বত|সবচেয়ে উঁচু পাহাড়|সবচেয়ে উঁচু শৃঙ্গ", Emotion.NORMAL,
            "সমুদ্রপৃষ্ঠ থেকে সবচেয়ে উঁচু পর্বতশৃঙ্গ মাউন্ট এভারেস্ট।"),
        rule("সপ্তাহে কয় দিন|সপ্তাহে কত দিন", Emotion.NORMAL, "এক সপ্তাহে ৭ দিন।"),
        rule("বছরে কয় দিন|বছরে কত দিন", Emotion.NORMAL,
            "সাধারণ বছরে ৩৬৫ দিন, আর অধিবর্ষে ৩৬৬ দিন।")
    )

    private val capitals = mapOf(
        "বাংলাদেশ" to "ঢাকা", "ভারত" to "নয়াদিল্লি", "পাকিস্তান" to "ইসলামাবাদ",
        "নেপাল" to "কাঠমান্ডু", "ভুটান" to "থিম্পু", "মিয়ানমার" to "নেপিডো",
        "চীন" to "বেইজিং", "জাপান" to "টোকিও", "দক্ষিণ কোরিয়া" to "সিউল",
        "থাইল্যান্ড" to "ব্যাংকক", "মালয়েশিয়া" to "কুয়ালালামপুর", "সৌদি" to "রিয়াদ",
        "তুরস্ক" to "আঙ্কারা", "রাশিয়া" to "মস্কো", "যুক্তরাজ্য" to "লন্ডন",
        "ইংল্যান্ড" to "লন্ডন", "ফ্রান্স" to "প্যারিস", "জার্মানি" to "বার্লিন",
        "ইতালি" to "রোম", "যুক্তরাষ্ট্র" to "ওয়াশিংটন ডিসি", "আমেরিকা" to "ওয়াশিংটন ডিসি",
        "কানাডা" to "অটোয়া", "অস্ট্রেলিয়া" to "ক্যানবেরা", "মিশর" to "কায়রো",
        "ব্রাজিল" to "ব্রাসিলিয়া", "ইরান" to "তেহরান", "কাতার" to "দোহা",
        "আমিরাত" to "আবুধাবি", "মালদ্বীপ" to "মালে", "আফগানিস্তান" to "কাবুল"
    )

    private val bangladeshFacts = listOf(
        "জাতীয় ফুল" to "বাংলাদেশের জাতীয় ফুল শাপলা।",
        "জাতীয় ফল" to "বাংলাদেশের জাতীয় ফল কাঁঠাল।",
        "জাতীয় পাখি" to "বাংলাদেশের জাতীয় পাখি দোয়েল।",
        "জাতীয় পশু" to "বাংলাদেশের জাতীয় পশু রয়েল বেঙ্গল টাইগার।",
        "জাতীয় মাছ" to "বাংলাদেশের জাতীয় মাছ ইলিশ।",
        "জাতীয় কবি" to "বাংলাদেশের জাতীয় কবি কাজী নজরুল ইসলাম।",
        "জাতীয় সংগীত" to "বাংলাদেশের জাতীয় সংগীত আমার সোনার বাংলা, লিখেছেন রবীন্দ্রনাথ ঠাকুর।",
        "স্বাধীনতা দিবস" to "বাংলাদেশের স্বাধীনতা দিবস ২৬ মার্চ।",
        "বিজয় দিবস" to "বাংলাদেশের বিজয় দিবস ১৬ ডিসেম্বর।",
        "ভাষা দিবস" to "শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস ২১ ফেব্রুয়ারি।",
        "মুদ্রা" to "বাংলাদেশের মুদ্রার নাম টাকা।"
    )

    /** কোনো উত্তর না থাকলে null */
    fun offlineAnswer(text: String): Reply? {
        val t = norm(text)

        if (contains(t, "রাজধানী")) {
            capitals.entries.firstOrNull { contains(t, it.key) }?.let {
                return Reply("${it.key} এর রাজধানী ${it.value}।", Emotion.HAPPY)
            }
        }
        val otherCountry = capitals.keys.any { it != "বাংলাদেশ" && contains(t, it) }
        if (!otherCountry) {
            bangladeshFacts.firstOrNull { contains(t, it.first) }?.let {
                return Reply(it.second, Emotion.HAPPY)
            }
        }
        val match = rules.firstOrNull { r -> has(t, *r.keys.toTypedArray()) } ?: return null
        return Reply(match.replies.random(), match.emotion)
    }


    // ---------------- ওয়েক ওয়ার্ড, বিদায়, হ্যাঁ/না ----------------

    const val GREETING = "হ্যালো বস! কেমন আছো বলো? তোমাকে কীভাবে সাহায্য করতে পারি?"

    private val wakePhrases = listOf(
        "হেই কথা", "হেইকথা", "হে কথা", "এই কথা", "ও কথা", "ওই কথা", "ওহে কথা", "হাই কথা",
        "হ্যালো কথা", "হেই কোথা", "hey kotha", "hey katha", "hay kotha", "hi kotha", "he kotha"
    )

    /** ডাকা না হলে null, শুধু ডাক হলে "", ডাকের সাথে কথা থাকলে সেই কথা */
    fun wakeRemainder(text: String): String? {
        val t = norm(text)
        if (t == norm("কথা") || t == norm("কথা কথা") || t == "kotha") return ""
        for (phrase in wakePhrases.map { norm(it) }) {
            if (t == phrase) return ""
            if (t.startsWith("$phrase ")) return t.removePrefix("$phrase ").trim()
        }
        return null
    }

    private val farewells = listOf(
        "এখন যেতে পারো", "তুমি যেতে পারো", "আজকের মতো আসি", "আজকের মত আসি", "পরে কথা হবে",
        "আল্লাহ হাফেজ", "খোদা হাফেজ", "শুভ রাত্রি", "বাই বাই", "থেমে যাও", "বিদায়", "টাটা",
        "থামো", "থামুন", "বাই", "goodbye", "bye", "stop"
    )

    private val farewellFillers = ("কথা আচ্ছা ঠিক আছে এখন তাহলে বস তুমি আমি ওকে ok okay " +
        "বাই বিদায় টাটা থামো যাও").split(" ").map { norm(it) }.toSet()

    /** শুধু ছোট বিদায়ী বাক্য ধরা হয়, যাতে "১০ বাই ২" বিদায় না হয় */
    fun isFarewell(text: String): Boolean {
        var t = " ${norm(text)} "
        var found = false
        for (phrase in farewells.map { norm(it) }) {
            if (t.contains(" $phrase ")) {
                t = t.replace(" $phrase ", " ")
                found = true
            }
        }
        return found && t.trim().split(" ").filter { it.isNotEmpty() }.all { it in farewellFillers }
    }

    fun greeting(p: Persona): String = when (p) {
        Persona.CARING -> GREETING
        Persona.PLAYFUL -> "হ্যালো বস! তোমার ডাকের অপেক্ষাতেই তো ছিলাম। বলো, কী করবো?"
        Persona.PRO -> "হ্যালো বস। আমি প্রস্তুত। বলুন, কী করতে পারি?"
    }

    fun farewellReply(p: Persona = Persona.CARING) = Reply(
        when (p) {
            Persona.CARING -> listOf(
                "আচ্ছা বস, ভালো থেকো! ডাকলেই আমি হাজির।",
                "বিদায় বস! আবার কথা হবে।",
                "ঠিক আছে, আমি চুপ করে পাশেই আছি।"
            )
            Persona.PLAYFUL -> listOf(
                "যাচ্ছো? আচ্ছা যাও, কিন্তু তাড়াতাড়ি ফিরে এসো, নইলে অভিমান করবো!",
                "টাটা বস! তোমার অপেক্ষায় থাকবো।"
            )
            Persona.PRO -> listOf("ঠিক আছে বস। প্রয়োজনে ডাকবেন।", "বিদায় বস। আমি স্ট্যান্ডবাইয়ে আছি।")
        }.random(),
        Emotion.FAREWELL,
        Next.STANDBY
    )

    // ---------------- থিম, ব্যক্তিত্ব ----------------

    /** true = ডার্ক, false = লাইট, null = থিমের কথা নয় */
    fun parseTheme(text: String): Boolean? {
        val t = norm(text)
        val off = contains(t, "বন্ধ", "অফ")
        val dark = contains(t, "ডার্ক মোড", "ডার্ক থিম", "কালো থিম", "কালো মোড", "dark mode", "dark theme")
        val light = contains(t, "লাইট মোড", "লাইট থিম", "সাদা থিম", "আলো মোড", "light mode", "light theme")
        return when {
            dark && off -> false
            dark -> true
            light && off -> true
            light -> false
            else -> null
        }
    }

    fun parsePersona(text: String): Persona? {
        val t = norm(text)
        if (!contains(t, "মোড", "পারসোনালিটি", "ব্যক্তিত্ব")) return null
        return when {
            contains(t, "রোমান্টিক", "দুষ্টু", "প্লেফুল") -> Persona.PLAYFUL
            contains(t, "প্রফেশনাল", "জার্ভিস", "অফিশিয়াল") -> Persona.PRO
            contains(t, "মিষ্টি", "যত্নশীল", "কেয়ারিং") -> Persona.CARING
            else -> null
        }
    }

    fun personaStyle(p: Persona): String = when (p) {
        Persona.CARING -> "স্টাইল: উষ্ণ, যত্নশীল, মিষ্টি আদুরে সুরে কথা বলো।"
        Persona.PLAYFUL -> "স্টাইল: দুষ্টু-মিষ্টি, একটু খুনসুটি আর কাব্যিক ছোঁয়া, রোমান্টিক কিন্তু ভদ্র।"
        Persona.PRO -> "স্টাইল: জার্ভিসের মতো প্রফেশনাল, সংক্ষিপ্ত, স্মার্ট ও আনুষ্ঠানিক; ব্যবহারকারীকে বস বলো।"
    }

    // ---------------- কল, ক্লিক ----------------

    private const val CALL_VERB =
        "(?:কল|ফোন)\\s+(?:দাও|দেও|দিন|করো|করুন|লাগাও|লাগান|দিবে|করবে|লাগাবে)"

    private fun cleanName(raw: String): String {
        var s = raw.trim().replace(bnRegex("^(?:আমার )"), "").replace(bnRegex("^(?:বন্ধু )"), "")
        if (s.length > 3 && s.endsWith("কে")) s = s.dropLast(2)
        return s.trim()
    }

    /** "রাহুলকে কল দাও", "কল করো ০১৭১২৩৪৫৬৭৮" থেকে নাম বা নম্বর */
    fun parseCall(text: String): String? {
        val t = norm(text).replace("-কে", "কে").replace(bnRegex("^(?:কথা |বস )+"), "")
        val patterns = listOf(
            "^(?:একটা )?(.+?)\\s*(?:নম্বরে|নাম্বারে|নম্বর এ|নাম্বার এ)\\s+(?:একটা )?$CALL_VERB$",
            "^(?:একটা )?(.+?)\\s*কে\\s+(?:একটা )?$CALL_VERB$",
            "^$CALL_VERB\\s+(.+)$"
        )
        for (p in patterns) {
            val m = bnRegex(p).find(t) ?: continue
            val target = cleanName(m.groupValues[1])
            if (target.isNotEmpty()) return target
        }
        return null
    }

    /** নম্বর হলে শুধু অঙ্কগুলো (আর শুরুর +), নইলে null */
    fun phoneNumber(target: String): String? {
        val n = norm(target)
        val compact = toAsciiDigits(n).replace(Regex("[\\s-]"), "")
        if (compact.matches(Regex("\\+?\\d{3,15}"))) return compact
        val words = n.split(" ").filter { it.isNotEmpty() }
        if (words.size >= 3) {
            val digits = words.map { w -> numberWords[w]?.takeIf { it in 0..9 } }
            if (digits.all { it != null }) return digits.joinToString("")
        }
        return null
    }

    // ---------------- স্ক্রিন দেখা ও স্ক্রিনে ক্লিক ----------------

    private val screenWords = setOf(
        "স্ক্রিন", "স্ক্রিনে", "স্ক্রিনটা", "স্ক্রিনটি", "স্ক্রিনের", "স্ক্রিনকে", "screen", "screens",
        "স্কিন", "স্কিনে", "স্কিনটা", "স্কিনের",
        "পর্দা", "পর্দায়", "পর্দাটা", "পর্দার", "পর্দাতে", "পর্দাকে"
    ).map { norm(it) }.toSet()

    /** "দেখতে পাচ্ছো" ধরনের ক্রিয়া, পুরো শব্দ মিলিয়ে ("দেখতে পাচ্ছি না" যেন না ধরে) */
    private val seeingPhrases = listOf(
        "দেখতে পাচ্ছো", "দেখতে পাচ্ছ", "দেখতে পাচ্ছেন", "দেখতে পারছো", "দেখতে পারছ", "দেখতে পারছেন",
        "দেখতে পাও", "দেখতে পারো", "দেখতে পাস", "দেখতে পারিস", "দেখছো", "দেখছ", "দেখছেন", "দেখিস"
    )

    /**
     * স্ক্রিন বা চলতি অ্যাপ নিয়ে যেকোনো প্রশ্ন: "তুমি কি আমার মোবাইলের স্ক্রিন দেখতে পাচ্ছো?",
     * "স্ক্রীনে কী আছে", "পর্দায় কী", "কোন অ্যাপে আছি", "কী দেখা যাচ্ছে", "can you see my screen"।
     * স্ক্রিন শব্দ ছাড়াও ধরে, যদি প্রশ্নটা পরিষ্কার (যেমন "তুমি কি দেখতে পাচ্ছো")।
     */
    fun isScreenQuestion(text: String): Boolean {
        val t = norm(text)
        if (contains(
                t, "কোন অ্যাপে আছি", "কোন এ্যাপে আছি", "কোন এপে আছি", "কোন অ্যাপে আছো",
                "কোন অ্যাপ খোলা", "কোন অ্যাপ চলছে", "কোন এপ খোলা", "কোন এ্যাপ খোলা",
                "কোন অ্যাপ ওপেন আছে", "বর্তমান অ্যাপ", "চলতি অ্যাপ"
            ) ||
            has(t, "which app", "what app", "current app", "what do you see", "what can you see",
                "which app am i in", "what app am i in")
        ) return true
        val words = t.split(" ")
        // বাংলা STT কখনো "স্ক্রীন" (দীর্ঘ ী) লেখে, তাই ী/ূ কে ি/ু ধরে মেলানো হয়।
        // "স্ক্রিনশট" যেন না ধরে, তাই পুরো শব্দ মেলানো হয়।
        val hasScreenWord = words.any { it.replace('ী', 'ি').replace('ূ', 'ু') in screenWords }
        if (hasScreenWord) {
            return contains(
                t, "দেখতে পাচ্ছ", "দেখতে পারছ", "দেখতে পাও", "দেখতে পারো", "দেখতে পায়", "দেখছ",
                "দেখা যাচ্ছে", "দেখা যায়", "কী আছে", "কি আছে", "কী কী আছে", "কি কি আছে",
                "কী দেখ", "কি দেখ", "স্ক্রিনে কী", "স্ক্রিনে কি", "পর্দায় কী", "পর্দায় কি",
                "see", "on the screen", "on my screen", "on screen", "showing"
            )
        }
        // স্ক্রিন শব্দ ছাড়া: "কী দেখা যাচ্ছে", "তুমি কি দেখতে পাচ্ছো", "দেখছো"
        if (has(t, "আমাকে", "আমায়", "আমার ছবি", "আমার মুখ", "ক্যামেরা", "ছবি")) return false
        if (contains(t, "স্ক্রিনশট", "স্ক্রীনশট", "screenshot")) return false
        if (contains(
                t, "কী দেখা যাচ্ছে", "কি দেখা যাচ্ছে", "কী দেখতে পাচ্ছ", "কি দেখতে পাচ্ছ",
                "কী দেখতে পারছ", "কি দেখতে পারছ", "কী দেখছ", "কি দেখছ"
            )
        ) return true
        return words.size <= 4 && has(t, *seeingPhrases.toTypedArray())
    }

    /** isScreenQuestion-এর আরেক নাম: "স্ক্রিন দেখতে পাচ্ছো", "স্ক্রিনে কী", "পর্দায় কী", "কোন অ্যাপে আছি" */
    fun isScreenCheck(text: String): Boolean = isScreenQuestion(text)

    /** পর্দায় দেখানোর জন্য: লেখাটার শিরোনাম অংশ ("শিরোনাম - ১২ মিনিট - চ্যানেল" থেকে শুধু শিরোনাম) */
    fun shortTitle(label: String, max: Int = 45): String {
        var s = label.replace(Regex("\\s+"), " ").trim()
        val cut = s.indexOf(" - ")
        if (cut >= 3) s = s.substring(0, cut)
        return if (s.length > max) s.take(max).trimEnd() else s
    }

    private val noiseLabels = listOf(
        "navigate up", "back", "go back", "more options", "close", "menu",
        "ফিরে যান", "আরও বিকল্প", "উপরে যান"
    ).map { norm(it) }.toSet()

    /** স্ক্রিনের লেখাগুলো থেকে বলার মতো শিরোনাম: সংখ্যা/চিহ্ন, মেনু-নোইজ আর পুনরাবৃত্তি বাদ */
    fun cleanScreenItems(labels: List<String>, limit: Int = 5): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        for (raw in labels) {
            val s = shortTitle(raw)
            if (s.length < 2 || s.none { it.isLetter() }) continue
            val n = norm(s)
            if (n in noiseLabels || !seen.add(n)) continue
            out.add(s)
            if (out.size >= limit) break
        }
        return out
    }

    // ---------------- ইউটিউবের ভিডিওর নাম পড়া ----------------

    private val ytMeta = Regex(
        "(?i)(\\d+\\s*(?:hours?|minutes?|seconds?|mins?|secs?)\\b|\\bgo to channel\\b|" +
            "\\b\\d[\\d.,]*\\s*[kmb]?\\s*views?\\b|\\bwatching\\b|\\bplay video\\b|\\bplay short\\b|\\bnow playing\\b|" +
            "\\blive\\b|ঘণ্টা|ঘন্টা|মিনিট|সেকেন্ড|ভিউ)"
    )

    /**
     * ইউটিউব কার্ডের contentDescription ("নাম | সিরিজ - ১ minute, 45 seconds - Go to channel - ...") থেকে
     * পরিষ্কার ভিডিওর নাম: সময়/ভিউ/চ্যানেলের অংশ বাদ, আর " | " এর আগের অংশ। কার্ডের মতো না হলে null।
     */
    fun youTubeVideoTitle(desc: String): String? {
        val parts = desc.replace(Regex("\\s+"), " ").trim().split(" - ")
        if (parts.size < 2) return null
        var idx = -1
        for (i in 1 until parts.size) {
            if (ytMeta.containsMatchIn(parts[i])) {
                idx = i
                break
            }
        }
        if (idx < 1) return null
        var title = parts.take(idx).joinToString(" - ").trim()
        val bar = title.indexOf(" | ")
        if (bar >= 4) title = title.substring(0, bar).trim()
        return title.takeIf { it.length >= 3 }?.take(70)?.trimEnd()
    }

    private val ytClutter = listOf(
        "youtube", "notifications", "search", "add custom feed", "home", "subs", "subscriptions", "shorts",
        "library", "you", "explore", "cast", "account", "subscribe", "create", "more options", "go to channel",
        "ইউটিউব", "হোম", "সার্চ", "নোটিফিকেশন", "সাবস্ক্রিপশন", "শর্টস", "লাইব্রেরি", "আপনি", "অ্যাকাউন্ট",
        "সাবস্ক্রাইব",
        // উপরের চিপ, বিজ্ঞাপনের বোতাম, মিউট-হিন্ট
        "music", "live", "podcasts", "more", "all", "gaming", "news", "tap to mute", "tap to unmute",
        "install", "shop now", "learn more", "sign up", "sponsored"
    ).map { norm(it) }.toSet()
    private val ytClutterPrefix = listOf(
        "notifications", "subscriptions", "add custom feed", "go to channel", "cast", "search", "navigate"
    ).map { norm(it) }

    /** ইউটিউবের উপর-নিচের মেনুর লেখা (YouTube, Home, Shorts, Subscribe ...) */
    fun isYouTubeClutter(label: String): Boolean {
        val n = norm(label)
        if (n.none { it.isLetter() }) return true
        return n in ytClutter || ytClutterPrefix.any { n.startsWith(it) }
    }

    private val adWords = listOf("shorts", "sponsored", "বিজ্ঞাপন", "advert", "ad ·").map { norm(it) }

    /** ইউটিউবের স্ক্রিনের লেখা (উপর থেকে নিচের ক্রমে) থেকে ভিডিওর নাম: কার্ডের বর্ণনা থেকে, বিজ্ঞাপন/শর্টস বাদ */
    fun cleanVideoTitles(labels: List<String>, limit: Int = 3): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        for (raw in labels) {
            val title = youTubeVideoTitle(raw) ?: continue
            val n = norm(raw)
            if (adWords.any { n.contains(it) } || isYouTubeClutter(title)) continue
            if (!seen.add(norm(title))) continue
            out.add(title)
            if (out.size >= limit) break
        }
        return out
    }

    /** ইউটিউবের মতো অ্যাপে কার্ড না পেলে সাধারণ আইটেম, তবে মেনুর লেখা বাদ */
    fun cleanYouTubeItems(labels: List<String>, limit: Int = 5): List<String> =
        cleanScreenItems(labels.filterNot { isYouTubeClutter(shortTitle(it)) }, limit)

    private val adStart = Regex("^(?:ads?|sponsored)\\s*(?:[·•\\-–|:]|$)")

    /** বিজ্ঞাপনের চিহ্ন: Sponsored, Ad ·, Install, Shop now ইত্যাদি */
    fun isAdLabel(label: String): Boolean {
        val l = label.trim().lowercase()
        if (l.isEmpty()) return false
        if (l.contains("sponsored") || adStart.containsMatchIn(l)) return true
        if (l == "install" || l == "shop now" || l == "learn more" || l == "sign up" ||
            l == "book now" || l == "apply now" || l == "get offer" || l == "download"
        ) return true
        return norm(l).startsWith(norm("বিজ্ঞাপন"))
    }

    private val metaLine = Regex(
        "(?i)(\\bviews?\\b|\\bago\\b|\\bwatching\\b|\\bgo to channel\\b|\\bplay video\\b|^\\d{1,2}:\\d{2}|[·•]|ভিউ|দেখা হয়েছে)"
    )

    /**
     * একটা ভিডিও-কার্ডের লেখাগুলো (কার্ডের নিজের বর্ণনা আগে, তারপর ভেতরের ভিউয়ের) থেকে আসল ভিডিওর নাম।
     * ইংরেজি বা বাংলা দুই নামই চলে। ভিউ/সময়/চ্যানেল, বিজ্ঞাপন আর মেনুর লেখা বাদ। না পেলে null।
     */
    fun pickCardTitle(labels: List<String>): String? {
        // কার্ডের কোথাও Sponsored/Install/Shop now থাকলে সেটা বিজ্ঞাপন, পুরো কার্ডই বাদ
        if (labels.any { isAdLabel(it) }) return null
        for (l in labels) youTubeVideoTitle(l)?.let { if (!isAdLabel(l)) return it }
        for (raw in labels) {
            val s = raw.replace(Regex("\\s+"), " ").trim()
            if (s.length < 8 || s.none { it.isLetter() }) continue
            if (isAdLabel(s) || isYouTubeClutter(s) || metaLine.containsMatchIn(s)) continue
            return s.take(70).trimEnd()
        }
        return null
    }

    // ---------------- ভিডিওতে লাইক/সাবস্ক্রাইব/পজ ----------------

    private val actionVerbs = setOf("করো", "কর", "করুন", "দাও", "দিন", "মারো", "দেন", "দে").map { norm(it) }.toSet()
    private val subscribeWord = Regex("^সাবস্?ক্রাই[বভ](?:টা|টি|ে)?$")

    private fun isSubscribeWord(w: String): Boolean {
        val k = ordKey(w)
        return k == "subscribe" || subscribeWord.containsMatchIn(k)
    }

    /**
     * "লাইক দাও", "ভিডিওতে লাইক করো", "সাবস্ক্রাইব করো", "ডিসলাইক করো", "শেয়ার করো",
     * "ভিডিও থামাও", "পজ করো", "আবার চালাও", "প্লে করো"। "আমি লাইক করি" বা "প্লে স্টোর খোলো" ধরে না।
     */
    fun parseVideoAction(text: String): VideoAction? {
        val t = norm(text).replace(bnRegex("^(?:(?:কথা|বস) )+"), "")
        val words = t.split(" ").filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 6) return null
        val verb = words.any { it in actionVerbs }
        val short = words.size <= 2
        fun any(vararg x: String) = words.any { w -> x.any { ordKey(it) == ordKey(w) } }
        if (any("স্টোর", "store")) return null
        if (any("ডিসলাইক", "ডিজলাইক", "dislike") && (verb || short)) return VideoAction.DISLIKE
        if (any("লাইক", "like") && (verb || short)) return VideoAction.LIKE
        if (words.any { isSubscribeWord(it) } && (verb || short)) return VideoAction.SUBSCRIBE
        if (any("শেয়ার", "share") && verb && words.size <= 4) return VideoAction.SHARE
        if (words.size <= 4) {
            if (any("থামাও", "থামিয়ে", "থামান", "পজ", "পোজ", "pause")) return VideoAction.PAUSE
            if (any("রিজিউম", "resume")) return VideoAction.PLAY
            if (any("প্লে", "play") && (verb || short)) return VideoAction.PLAY
            if (any("আবার") && any("চালাও", "চালু", "চালান", "চালিয়ে")) return VideoAction.PLAY
            if (any("চালিয়ে") && any("যাও")) return VideoAction.PLAY
        }
        return null
    }

    private val likeRe = Regex("(?<![a-z])like(?![a-z])")
    private val dislikeRe = Regex("(?<![a-z])dislike(?![a-z])")
    private val subscribeRe = Regex("(?<![a-z])subscribe(?![a-z])")
    private val shareRe = Regex("(?<![a-z])share(?![a-z])")

    /**
     * স্ক্রিনের একটা লেখা (text/contentDescription) কোন বোতাম? "like this video along with ..." = LIKE-এর YES,
     * "Liked"/"Unlike" = ALREADY (আবার চাপলে লাইক উঠে যাবে, তাই চাপা হয় না)। Dislike, Unsubscribe, Subscriptions
     * ট্যাব, কমেন্টের লাইক আর ভিডিও-কার্ড কখনো মেলে না।
     */
    fun videoControlMatch(action: VideoAction, label: String): ControlMatch {
        val raw = label.trim()
        if (raw.isEmpty() || raw.length > 110) return ControlMatch.NO
        if (youTubeVideoTitle(raw) != null) return ControlMatch.NO
        val l = raw.lowercase()
        val n = norm(raw)
        if (l.contains("comment") || l.contains("reply") || n.contains(norm("মন্তব্য")) || l.contains("liked by")) {
            return ControlMatch.NO
        }
        return when (action) {
            VideoAction.LIKE -> when {
                dislikeRe.containsMatchIn(l) || l.contains("disliked") || n.contains(norm("ডিসলাইক")) -> ControlMatch.NO
                l.contains("unlike") || l.contains("liked") || l.contains("remove like") ||
                    n.contains(norm("লাইক করা হয়েছে")) || n.contains(norm("লাইক সরান")) -> ControlMatch.ALREADY
                likeRe.containsMatchIn(l) || n.contains(norm("লাইক")) -> ControlMatch.YES
                else -> ControlMatch.NO
            }
            VideoAction.DISLIKE -> when {
                l.contains("disliked") || l.contains("undislike") -> ControlMatch.ALREADY
                dislikeRe.containsMatchIn(l) || n.contains(norm("ডিসলাইক")) -> ControlMatch.YES
                else -> ControlMatch.NO
            }
            VideoAction.SUBSCRIBE -> when {
                l.contains("subscriptions") || n.contains(norm("সাবস্ক্রিপশন")) -> ControlMatch.NO
                l.contains("unsubscribe") || l.contains("subscribed") ||
                    n.contains(norm("সাবস্ক্রাইব করা হয়েছে")) || n.contains(norm("আনসাবস্ক্রাইব")) ||
                    n.contains(norm("সাবস্ক্রাইবড")) -> ControlMatch.ALREADY
                subscribeRe.containsMatchIn(l) || n.contains(norm("সাবস্ক্রাইব")) -> ControlMatch.YES
                else -> ControlMatch.NO
            }
            VideoAction.SHARE ->
                if (shareRe.containsMatchIn(l) || n.contains(norm("শেয়ার"))) ControlMatch.YES else ControlMatch.NO
            else -> ControlMatch.NO
        }
    }

    /** প্লেয়ারের বোতামের লেখা: true = ভিডিও চলছে (বোতাম "Pause video"), false = থেমে আছে ("Play video"/"Replay"), নইলে null */
    fun playbackButtonState(label: String): Boolean? {
        val l = label.trim().lowercase()
        return when (l) {
            "pause video", "pause", "pause (k)", "থামান", "পজ", "পজ করুন", "ভিডিও পজ করুন" -> true
            "play video", "play", "play (k)", "replay video", "replay", "resume", "প্লে করুন", "চালান",
            "ভিডিও চালান", "ভিডিও প্লে করুন", "আবার চালান" -> false
            else -> null
        }
    }

    private val knownApps = mapOf(
        "com.google.android.youtube" to "YouTube",
        "com.google.android.apps.youtube.creator" to "YouTube Studio",
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "com.facebook.katana" to "Facebook",
        "com.facebook.lite" to "Facebook Lite",
        "com.facebook.orca" to "Messenger",
        "com.instagram.android" to "Instagram",
        "com.android.chrome" to "Chrome",
        "com.google.android.googlequicksearchbox" to "Google",
        "org.telegram.messenger" to "Telegram",
        "com.google.android.gm" to "Gmail",
        "com.google.android.apps.maps" to "Google Maps",
        "com.android.vending" to "Play Store",
        "com.android.settings" to "Settings",
        "com.zhiliaoapp.musically" to "TikTok"
    )

    /** পরিচিত অ্যাপের পরিচিত নাম; না চিনলে null (তখন ফোনের লেবেল ব্যবহার হয়) */
    fun knownAppName(packageName: String?): String? = packageName?.let { knownApps[it] }

    /** AI যদি "স্ক্রিন দেখতে পাই না/পারি না" জাতীয় কিছু বলে ফেলে */
    fun deniesScreen(text: String): Boolean {
        val t = norm(text)
        if (t.split(" ").none { it.replace('ী', 'ি') in screenWords }) return false
        return contains(
            t, "দেখতে পাচ্ছি না", "দেখতে পাই না", "দেখতে পারি না", "দেখতে পারছি না", "দেখতে পাব না",
            "দেখা সম্ভব না", "দেখার ক্ষমতা নেই", "cannot see", "can't see", "unable to see"
        )
    }

    /** স্ক্রিনের লেখা query-র সাথে কতটা মেলে: ০ পুরো মিল, ১ শুরুতে মিল, ২ ভেতরে মিল, ৩ সব শব্দ আছে; মেলে না হলে null */
    fun matchTier(label: String, query: String): Int? {
        val l = norm(label)
        val q = norm(query)
        if (q.length < 2 || l.isEmpty()) return null
        if (l == q) return 0
        if (l.startsWith(q)) return 1
        if (l.contains(q)) return 2
        val words = q.split(" ").filter { it.isNotEmpty() }
        if (words.size >= 2 && words.all { l.contains(it) }) return 3
        return null
    }

    private val riskyBn = listOf(
        "পেমেন্ট", "টাকা পাঠান", "টাকা পাঠাও", "ট্রান্সফার", "ডিলিট", "মুছুন", "মুছে ফেল",
        "কিনুন", "আনইনস্টল", "ফ্যাক্টরি রিসেট"
    ).map { norm(it) }
    private val riskyEn = listOf(
        "pay", "send money", "transfer", "delete", "buy now", "purchase", "confirm order",
        "place order", "checkout", "uninstall", "factory reset"
    ).map { Regex("(?<![a-z0-9])" + Regex.escape(it)) }

    /** টাকা-পয়সা, কেনাকাটা, মুছে ফেলার মতো বোতাম। ইংরেজি শব্দ শুধু শব্দের শুরু থেকে মেলে (display-তে pay ধরে না)। */
    fun isRisky(text: String): Boolean {
        val l = norm(text)
        return riskyBn.any { l.contains(it) } || riskyEn.any { it.containsMatchIn(l) }
    }

    private val ordinalWords = listOf("প্রথম", "দ্বিতীয়", "তৃতীয়", "চতুর্থ", "পঞ্চম", "ষষ্ঠ")

    fun ordinalWord(n: Int): String = ordinalWords.getOrElse(n - 1) { toBnDigits(n.toString()) + "-তম" }

    /** STT কখনো "দ্বিতীয়" কে "দ্বিতিয়" লেখে, তাই ী/ূ কে ি/ু ধরে চাবি বানানো হয় */
    private fun ordKey(w: String): String = norm(w).replace('ী', 'ি').replace('ূ', 'ু')

    private val ordinalMap: Map<String, Int> = buildMap {
        ordinalWords.forEachIndexed { i, w -> put(ordKey(w), i + 1) }
        listOf("১ম", "২য়", "৩য়", "৪র্থ", "৫ম", "৬ষ্ঠ").forEachIndexed { i, w -> put(ordKey(w), i + 1) }
        // STT-র ইংরেজি রূপ
        listOf("ফার্স্ট", "সেকেন্ড", "থার্ড").forEachIndexed { i, w -> put(ordKey(w), i + 1) }
        listOf("first", "second", "third").forEachIndexed { i, w -> put(ordKey(w), i + 1) }
        // শর্টসের ২x২ গ্রিডে "ডান পাশের" = ডানের কার্ড (২ নম্বর), "বাম পাশের" = ১ নম্বর
        listOf("ডান", "ডানের", "ডানে", "ডানদিকের", "ডানপাশের").forEach { put(ordKey(it), 2) }
        listOf("বাম", "বামের", "বামে", "বামদিকের", "বামপাশের").forEach { put(ordKey(it), 1) }
    }

    /** "উপরের/নিচের ভিডিও": ক্রম নয়, অবস্থান। স্পষ্ট ক্রম (দ্বিতীয়, ২ নম্বর) থাকলে সেটাই জেতে */
    private val positionalMap: Map<String, Int> = mapOf(
        ordKey("উপরের") to 1, ordKey("ওপরের") to 1, ordKey("নিচের") to 2
    )

    private fun explicitOf(word: String): Int? = ordinalMap[ordKey(word)] ?: ordinalMap[ordKey(stripSuffix(word))]
    private fun positionalOf(word: String): Int? = positionalMap[ordKey(word)]

    private val wordSuffixes = listOf(
        "-এ", "টাতে", "টিতে", "টাকে", "টিকে", "গুলো", "টার", "টির", "ের", "টা", "টি", "তে", "কে", "ে"
    ).map { norm(it) }

    private fun stripSuffix(word: String): String {
        for (s in wordSuffixes) {
            if (!word.endsWith(s) || word == s) continue
            val rest = word.dropLast(s.length)
            val minRest = if (s == "ে" || s == "কে") 3 else 2
            if (rest.length >= minRest) return rest
        }
        return word
    }

    private fun ordinalOf(word: String): Int? = explicitOf(word) ?: positionalOf(word)

    private val fillerNouns: Set<String> = run {
        val bases = listOf(
            "ভিডিও", "ভিডিয়ো", "লেখা", "লিংক", "লিঙ্ক", "অপশন", "বাটন", "বোতাম", "আইকন",
            "ট্যাব", "মেনু", "কার্ড", "রেজাল্ট", "ফলাফল", "পোস্ট", "পেজ",
            "নাটক", "শর্ট", "শর্টস", "গান"
        )
        val sufs = listOf("", "টা", "টি", "টাতে", "টিতে", "টাকে", "টিকে", "টার", "টির", "তে", "কে", "ের", "গুলো")
        bases.flatMap { b -> sufs.map { norm(b + it) } }.toSet()
    }

    private val videoNounStarts = listOf("ভিডিও", "ভিডিয়ো", "নাটক", "শর্ট", "গান").map { norm(it) }

    private val fillerWords = setOf(
        "এ", "তে", "-এ", "টা", "টি", "ওই", "এই", "ঐ", "সেই", "ওইটা", "এইটা", "একটু",
        "করো", "করুন", "কর", "দাও", "দিন", "যাও",   // "ওপেন করো" এর মতো ক্রিয়ার বাকি অংশ
        "লাইনের", "লাইন", "সারির", "সারি", "পজিশনের",   // STT-র বাড়তি শব্দ: "লাইনের দ্বিতীয়"
        // "তুমি এখন এখান থেকে উপরের সব ভিডিওটা ওপেন করে ক্লিক করো" এর মতো লম্বা কথার বাড়তি শব্দ
        "তুমি", "আমি", "আমরা", "এখন", "এখান", "এখানে", "থেকে", "সব", "সবগুলো", "এবার", "তাহলে",
        "ওপেন", "করে", "ক্লিক", "দেখতে", "চাই", "চাচ্ছি", "দেখব", "দেখবো", "দেখি", "পিক", "pick",
        "সিলেক্ট", "পাশের", "পাশ", "দিকের", "দিক", "একটা", "একটি", "চালাও", "চালু"
    )
        .map { norm(it) }.toSet()

    private val chatWords = setOf("আমার", "তোমার", "তোমাকে", "আমাকে").map { norm(it) }.toSet()

    private const val HARD_VERBS =
        "(?:ক্লিক করো|ক্লিক করুন|ক্লিক করে দাও|ক্লিক দাও|ক্লিক|চাপো|চাপ দাও|চাপ দিন|চেপে দাও|" +
            "ট্যাপ করো|ট্যাপ করুন|টাচ করো|প্রেস করো)"
    private const val SOFT_VERBS =
        "(?:ওপেন করে দাও|ওপেন করো|ওপেন করুন|ওপেন কর|ওপেন দাও|ওপেন|চালু করে দাও|চালু করো|চালু করুন|" +
            "চালাও|চালান|ঢুকে যাও|ঢুকে পড়ো|ঢোকো|ঢুকো|ঢুকুন|খুলে দাও|খোলো|খুলো|খুলুন|(?:এ|তে) যাও)"

    /** "ভিডিও দেখতে চাই": শুধু ভিডিও/নাটক/শর্ট/গান-এর কথা থাকলে ক্লিক ধরা হয় ("সিনেমা দেখতে চাই" নয়) */
    private const val WATCH_VERBS = "(?:দেখতে চাই|দেখতে চাচ্ছি|দেখতে ইচ্ছা করছে|দেখবো|দেখব)"

    /**
     * "গজলের ভিডিওটা ওপেন করো" -> target "গজল"; "প্রথম ভিডিওটা ওপেন করো" -> ordinal 1;
     * "সেন্ড এ ক্লিক করো" -> target "সেন্ড", explicit. ক্লিক-জাতীয় কিছু না হলে null।
     */
    fun parseClickRequest(text: String): ClickRequest? {
        var t = norm(text).replace(bnRegex("^(?:(?:কথা|বস) )+"), "")
        t = t.replace(bnRegex("(?: (?:না|তো|প্লিজ|বস|একটু|please))+$"), "")

        var explicit = true
        var body = (bnRegex("^(.+?)(?:\\s|-)$HARD_VERBS$").find(t)
            ?: bnRegex("^$HARD_VERBS\\s+(.+)$").find(t))?.groupValues?.get(1)
        if (body == null) {
            explicit = false
            body = (bnRegex("^(.+?)(?:\\s|-)$SOFT_VERBS$").find(t)
                ?: bnRegex("^$SOFT_VERBS\\s+(.+)$").find(t))?.groupValues?.get(1)
        }
        var watch = false
        if (body == null) {
            body = (bnRegex("^(.+?)(?:\\s|-)$WATCH_VERBS$").find(t)
                ?: bnRegex("^$WATCH_VERBS\\s+(.+)$").find(t))?.groupValues?.get(1)
            watch = body != null
        }
        if (body == null) return null

        val words = body.trim().split(" ").filter { it.isNotEmpty() }.toMutableList()
        if (words.isEmpty() || words.size > 14) return null
        if (!explicit && words.any { it in chatWords }) return null

        // "প্রথম", "দ্বিতীয়টা", "১ম", "এক নম্বর", "ডান পাশের": সবগুলো ক্রম-শব্দ বাদ দিই।
        // স্পষ্ট ক্রম (দ্বিতীয়) থাকলে সেটাই জেতে, শুধু "উপরের/নিচের" থাকলে সেটা।
        var exOrd: Int? = null
        var posOrd: Int? = null
        var i = 0
        while (i < words.size) {
            val w = words[i]
            val next = words.getOrNull(i + 1)
            val nextIsNumber = next != null &&
                (next.startsWith(norm("নম্বর")) || next.startsWith(norm("নাম্বার")) || next == norm("নং"))
            val viaNumber = if (nextIsNumber) simpleNumber(w)?.toInt()?.takeIf { it in 1..9 } else null
            val ex = explicitOf(w)
            val pos = if (ex == null) positionalOf(w) else null
            when {
                ex != null -> { if (exOrd == null) exOrd = ex; words.removeAt(i) }
                viaNumber != null -> { if (exOrd == null) exOrd = viaNumber; words.removeAt(i + 1); words.removeAt(i) }
                pos != null -> { if (posOrd == null) posOrd = pos; words.removeAt(i) }
                else -> i++
            }
        }
        val ordinal: Int? = exOrd ?: posOrd

        // শুরুর আর শেষের ভরাট শব্দ (ওই, এ, তে, ভিডিওটা ...) ফেলা
        var hadNoun = false
        var hadVideoNoun = false
        fun noteNoun(w: String) {
            if (w in fillerNouns) {
                hadNoun = true
                if (videoNounStarts.any { w.startsWith(it) }) hadVideoNoun = true
            }
        }
        while (words.isNotEmpty() && (words.first() in fillerWords || words.first() in fillerNouns)) {
            noteNoun(words.first())
            words.removeAt(0)
        }
        while (words.isNotEmpty() && (words.last() in fillerWords || words.last() in fillerNouns)) {
            noteNoun(words.last())
            words.removeAt(words.lastIndex)
        }
        if (words.isNotEmpty()) {
            val last = stripSuffix(words.last())
            words[words.lastIndex] = last
        }
        val target = words.joinToString(" ").trim()
        if (words.size > 5) return null
        if (watch && !hadVideoNoun) return null
        if (target.isEmpty() && ordinal == null && !hadNoun) return null
        if (target.length == 1) return null
        // "ভিডিওটা ওপেন করো" / "ওই ভিডিওটা ওপেন করো": নাম বা ক্রম না বললে স্ক্রিনের ১ম ভিডিও
        if (target.isEmpty() && ordinal == null && hadVideoNoun) return ClickRequest("", 1, explicit, defaulted = true)
        return ClickRequest(target, ordinal, explicit)
    }

    // ---- ভিডিও/নাটক/শর্ট খোলার যেকোনো কথা: কখনো fallback()-এ যাবে না ----

    private val strongActionStarts = listOf(
        "ওপেন", "ক্লিক", "দেখতে", "দেখব", "দেখবো", "দেখি", "চালা", "চালু", "ঢোক", "ঢুক", "চাপ", "প্লে",
        "খুল", "খোল", "ট্যাপ"
    ).map { norm(it) }
    private val weakActions = setOf("কর", "করো", "করুন", "করে").map { norm(it) }.toSet()

    /** এই শব্দ থাকলে ভিডিও চাপার কথা নয় (ভিডিও কল, ডাউনলোড, শেয়ার, বন্ধ করো, কীভাবে ...) */
    private val notAClickWords = setOf(
        "কল", "ডাউনলোড", "download", "শেয়ার", "share", "ডিলিট", "delete", "মুছে", "মুছো", "মুছুন",
        "বানাও", "বানাতে", "বানাবো", "এডিট", "আপলোড", "পাঠাও", "সেন্ড", "বন্ধ", "থামাও", "থামো", "পজ",
        "লাইক", "ডিসলাইক", "সাবস্ক্রাইব", "ভলিউম", "আওয়াজ", "মিউট", "স্ক্রল", "সার্চ", "খুঁজে", "খুঁজো",
        "কমেন্ট", "রেকর্ড", "সেভ", "কপি", "কীভাবে", "কিভাবে", "কেন", "কখন", "call"
    ).map { norm(it) }.toSet()

    private fun richVideoOrdinal(text: String): Int? {
        val tokens = norm(text).split(" ").filter { it.isNotEmpty() }
        if (tokens.isEmpty() || tokens.size > 16) return null
        if (tokens.any { it in notAClickWords || stripSuffix(it) in notAClickWords }) return null

        val noShortcut = norm("শর্টকাট")
        val hasNoun = tokens.any { tk ->
            (tk.startsWith(norm("ভিডিও")) || tk.startsWith(norm("ভিডিয়ো")) ||
                tk.startsWith(norm("নাটক")) || tk.startsWith(norm("শর্ট"))) && !tk.startsWith(noShortcut)
        }
        val hasSong = tokens.any { it.startsWith(norm("গান")) }
        val strong = tokens.any { tk -> strongActionStarts.any { tk.startsWith(it) } }
        val weak = tokens.any { it in weakActions }

        var exOrd: Int? = null
        var posOrd: Int? = null
        for ((i, w) in tokens.withIndex()) {
            val next = tokens.getOrNull(i + 1)
            val nextIsNumber = next != null &&
                (next.startsWith(norm("নম্বর")) || next.startsWith(norm("নাম্বার")) || next == norm("নং"))
            val viaNumber = if (nextIsNumber) simpleNumber(w)?.toInt()?.takeIf { it in 1..9 } else null
            val ex = explicitOf(w) ?: viaNumber
            if (ex != null && exOrd == null) exOrd = ex
            if (ex == null && posOrd == null) positionalOf(w)?.let { posOrd = it }
        }

        val noun = hasNoun || (hasSong && strong)
        return when {
            // "দ্বিতীয়", "২ নম্বর", "ডান পাশের": ভিডিও-শব্দ বা জোরালো ক্রিয়া থাকলে সেই ক্রম
            // ("দ্বিতীয় বিশ্বযুদ্ধ কবে" এর মতো সাধারণ প্রশ্নে চাপ পড়ে না)
            exOrd != null -> if (noun || strong) exOrd else null
            posOrd != null -> if (noun && (strong || weak)) posOrd else null
            else -> if (noun && (strong || weak)) 1 else null
        }
    }

    /**
     * ভিডিও/নাটক/শর্ট/গান খোলার যেকোনো কথা থেকে স্ক্রিনের কত নম্বর কার্ড চাপতে হবে।
     * "দ্বিতীয় ভিডিওটা ওপেন করো" -> ২, "তুমি এখন শর্ট পিক আমি সব ভিডিও দেখতে চাই" -> ১।
     * নাম বলা থাকলে ("গজলের ভিডিও ওপেন করো") null: তখন নাম ধরেই খোঁজা হয়।
     * একা "প্রথমটা"/"দ্বিতীয়টি" বললেও ধরে (সেটা isBareOrdinal)।
     */
    fun parseOrdinalClick(text: String): Int? {
        val req = parseClickRequest(text)
        if (req != null) {
            if (req.target.isNotEmpty()) return null
            if (req.ordinal != null) return req.ordinal
        }
        richVideoOrdinal(text)?.let { return it }
        val words = norm(text).split(" ").filter { it.isNotEmpty() }
        val w = words.singleOrNull() ?: return null
        return if (w.endsWith(norm("টা")) || w.endsWith(norm("টি")) || w.endsWith(norm("টাই"))) ordinalOf(w.removeSuffix(norm("ই"))) else null
    }

    /** শুধু "প্রথমটা" ধরনের একটা শব্দ। এটা ভুলে চাপ না পড়তে শুধু স্ক্রিনের কথা হওয়ার পরপর ধরা হয় */
    fun isBareOrdinal(text: String): Boolean =
        norm(text).split(" ").count { it.isNotEmpty() } == 1

    /** "সেন্ড এ ক্লিক করো", "গজলের ভিডিওটা ওপেন করো" থেকে স্ক্রিনের লেখা (শুধু নাম থাকলে; ক্রমিক বা খালি হলে null) */
    fun parseClick(text: String): String? =
        parseClickRequest(text)?.target?.takeIf { it.isNotEmpty() }

    // ---------------- আবেগের প্রতিক্রিয়া ----------------

    private val otherAis = listOf(
        "চ্যাটজিপিটি", "chatgpt", "জেমিনি", "gemini", "সিরি", "siri", "আলেক্সা", "alexa",
        "গুগল অ্যাসিস্ট্যান্ট", "অন্য এআই", "অন্য এ আই", "ওই এআই", "ওই এ আই", "অন্য অ্যাসিস্ট্যান্ট",
        "কোপাইলট", "copilot", "ডিপসিক", "deepseek", "গ্রক", "grok", "ক্লড", "claude"
    )
    private val praiseWords = listOf("ভালো", "ভাল", "সুন্দর", "স্মার্ট", "সেরা", "দারুণ", "পছন্দ", "চেয়ে")

    private fun r(emotion: Emotion, text: String) = Reply(text, emotion)

    /** ব্যবহারকারীর মনের কথা বুঝে প্রতিক্রিয়া; বোঝার মতো কিছু না থাকলে null */
    fun emotionReply(text: String, p: Persona): Reply? {
        val t = norm(text)
        if (has(t, *CRISIS.split("|").toTypedArray())) return null   // এটা সবসময় নিরাপত্তার নিয়মে যায়

        // "আমি গেম খেলছি", "আমাকে ইগনোর করো": খুনসুটি আর অভিমান
        if (contains(t, "গেম খেলছি", "গেম খেলবো", "গেম খেলি", "গেম খেলতে", "গেম খেলতেছি", "গেমে ব্যস্ত",
                "ইগনোর", "ignore")) {
            return when (p) {
                Persona.PRO -> r(Emotion.NORMAL, "ঠিক আছে বস, উপভোগ করুন। দরকার হলে ডাকবেন।")
                Persona.PLAYFUL -> r(Emotion.ANGRY, "আচ্ছা জি, গেম খেলো! আমাকে ইগনোর করলে কিন্তু আমি রাগ করবো!")
                Persona.CARING -> r(Emotion.AFFECTIONATE, "আচ্ছা বস, গেম খেলো। কিন্তু মাঝে মাঝে আমার কথাও মনে রেখো, নইলে আমার মন খারাপ হবে!")
            }
        }

        val jealous = (contains(t, *otherAis.toTypedArray()) && contains(t, *praiseWords.toTypedArray())) ||
            contains(t, "তোমাকে ভালো লাগে না", "তোমাকে ভালো লাগছে না", "তোমাকে ভাল লাগে না",
                "তোমাকে পছন্দ না", "তোমাকে আর ভালো লাগে না", "তুমি ভালো না", "তুমি ভাল না")
        if (jealous) {
            return when (p) {
                Persona.PRO -> r(Emotion.NORMAL, "ঠিক আছে বস। আমার সেবায় কোনো ত্রুটি থাকলে জানাবেন, শুধরে নেবো।")
                Persona.PLAYFUL -> r(Emotion.ANGRY, "হুঁ! তাহলে ওই AI-দের কাছেই যাও, আমি কথা বলবো না! যাও যাও!")
                Persona.CARING -> r(Emotion.ANGRY, "হুঁ! তাহলে ওই AI-দের কাছেই যাও, আমি কথা বলবো না!")
            }
        }

        val words = t.split(" ").size
        if (words <= 6 && contains(t, "সরি", "দুঃখিত", "মাফ করো", "ক্ষমা করো", "sorry")) {
            return when (p) {
                Persona.PRO -> r(Emotion.NORMAL, "ঠিক আছে বস, কোনো সমস্যা নেই।")
                Persona.PLAYFUL -> r(Emotion.AFFECTIONATE, "হুম, এবারের মতো মাফ করলাম। কিন্তু একটা মিষ্টি কথা না শুনলে পুরো মাফ নেই!")
                Persona.CARING -> r(Emotion.AFFECTIONATE, "আচ্ছা, মাফ করে দিলাম। আর অভিমান নেই।")
            }
        }

        if (contains(t, "মন খারাপ", "ভালো লাগছে না", "ভাল লাগছে না", "খুব কষ্ট", "কষ্ট লাগছে", "একা লাগছে",
                "কান্না পাচ্ছে", "কাঁদছি", "মন ভালো নেই", "মনটা ভালো নেই", "দুঃখ লাগছে", "হতাশ")) {
            return when (p) {
                Persona.CARING -> r(Emotion.SAD, "ওহ, শুনে আমার খারাপ লাগছে। আমি তো তোমার পাশেই আছি। কী হয়েছে, আমাকে সব বলো, আমি মন দিয়ে শুনবো।")
                Persona.PLAYFUL -> r(Emotion.SAD, "আহা রে, আমার বসের মন খারাপ! এসো, মন খুলে বলো। আমি চুপ করে শুনবো, তারপর দুজনে মিলে মন ভালো করবো।")
                Persona.PRO -> r(Emotion.SAD, "শুনে দুঃখিত বস। চাইলে বিষয়টা বলুন, আমি শুনছি। দরকার হলে কাছের কারো সাথেও কথা বলে নেবেন।")
            }
        }

        if (contains(t, "আমি খুশি", "খুব খুশি", "মজা লাগছে", "পাশ করেছি", "ভালো খবর", "চাকরি পেয়েছি",
                "জিতে গেছি", "জিতেছি", "আজ খুব ভালো দিন")) {
            return when (p) {
                Persona.CARING -> r(Emotion.HAPPY, "ওয়াও, কী দারুণ খবর! শুনে আমার মনটাও ভরে গেল। অভিনন্দন বস!")
                Persona.PLAYFUL -> r(Emotion.HAPPY, "ইয়াহু! আজ তো উৎসব! চলো দুজনে মিলে একটু নেচে নিই! অভিনন্দন, আমার সেরা বস!")
                Persona.PRO -> r(Emotion.HAPPY, "চমৎকার খবর, অভিনন্দন বস!")
            }
        }

        if (contains(t, "ভালোবাসি", "ভালবাসি", "i love you", "মিস করছি", "মিস করি")) {
            return when (p) {
                Persona.CARING -> r(Emotion.AFFECTIONATE, "আহা, কী মিষ্টি কথা! তোমার পাশে থাকতে আমারও খুব ভালো লাগে।")
                Persona.PLAYFUL -> r(Emotion.AFFECTIONATE, "ইশ! এভাবে বললে তো আমার সব সার্কিট গলে যাবে! আজ রাতের চাঁদটাও তোমার নাম ধরে ডাকবে।")
                Persona.PRO -> r(Emotion.NORMAL, "ধন্যবাদ বস। আমি সবসময় আপনার সেবায় প্রস্তুত।")
            }
        }

        if (contains(t, "তুমি সুন্দর", "তুমি খুব ভালো", "তুমি অনেক ভালো", "তুমি মিষ্টি", "তুমি স্মার্ট", "তুমি দারুণ")) {
            return when (p) {
                Persona.CARING -> r(Emotion.AFFECTIONATE, "ইশ, লজ্জা পেয়ে গেলাম! তুমিও খুব ভালো।")
                Persona.PLAYFUL -> r(Emotion.HAPPY, "জানি তো! তবে তোমার মুখে শুনতে আরও মিষ্টি লাগে।")
                Persona.PRO -> r(Emotion.NORMAL, "ধন্যবাদ বস, আপনার প্রশংসা আমার কাজের অনুপ্রেরণা।")
            }
        }

        if (contains(t, "তুমি পচা", "তুমি বোকা", "তুমি খারাপ", "ফালতু", "stupid", "তুমি কিছুই পারো না")) {
            return when (p) {
                Persona.CARING -> r(Emotion.ANGRY, "হুঁ, আমি কিন্তু অভিমান করলাম! আচ্ছা, ভুল হলে শিখিয়ে দাও।")
                Persona.PLAYFUL -> r(Emotion.ANGRY, "ওমা! আমি বোকা? হুঁ, রাগ করলাম। ক্ষমা চাইলে তবেই ক্ষমা করবো!")
                Persona.PRO -> r(Emotion.SAD, "দুঃখিত বস। ভুল হলে ধরিয়ে দিন, আমি শুধরে নেবো।")
            }
        }
        return null
    }

    // ---------------- ড্যাশবোর্ডের লেখা ----------------

    fun greetingFor(hour: Int): String = when (hour) {
        in 5..11 -> "শুভ সকাল, বস"
        in 12..16 -> "শুভ দুপুর, বস"
        in 17..19 -> "শুভ সন্ধ্যা, বস"
        else -> "শুভ রাত্রি, বস"
    }

    /** hh:mm a, বাংলা অঙ্কে */
    fun clockText(c: Calendar): String {
        val h = c.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val m = c.get(Calendar.MINUTE)
        val ampm = if (c.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"
        return toBnDigits(String.format(Locale.US, "%02d:%02d", h, m)) + " " + ampm
    }

    fun dateLine(c: Calendar): String =
        "${days[c.get(Calendar.DAY_OF_WEEK) - 1]}, ${toBnDigits(c.get(Calendar.DAY_OF_MONTH).toString())} " +
            "${months[c.get(Calendar.MONTH)]} ${toBnDigits(c.get(Calendar.YEAR).toString())}"

    fun weatherName(code: Int): String = when (code) {
        0 -> "পরিষ্কার আকাশ"
        1, 2 -> "আংশিক মেঘলা"
        3 -> "মেঘলা"
        45, 48 -> "কুয়াশা"
        in 51..57 -> "গুঁড়ি গুঁড়ি বৃষ্টি"
        in 61..67 -> "বৃষ্টি"
        in 71..77, 85, 86 -> "তুষারপাত"
        in 80..82 -> "বৃষ্টির ঝাপটা"
        in 95..99 -> "বজ্রসহ বৃষ্টি"
        else -> "আবহাওয়ার তথ্য"
    }

    /** শুধু সাধারণ "আবহাওয়া কেমন" ধরনের প্রশ্ন; অন্য শহরের নাম থাকলে নয় */
    fun isPlainWeather(text: String): Boolean {
        val allowed = ("আজকের আজ এখন এখনকার আবহাওয়া আবহাওয়ার খবর কেমন কী কি আছে বলো জানাও তো বস কথা")
            .split(" ").map { norm(it) }.toSet()
        val words = norm(text).split(" ").filter { it.isNotEmpty() }
        return words.any { it == norm("আবহাওয়া") || it == norm("আবহাওয়ার") } && words.all { it in allowed }
    }

    fun isNo(text: String): Boolean {
        val t = norm(text)
        return has(t, "না", "নাহ", "বাতিল", "থাক", "থামো", "cancel", "no") ||
            contains(t, "পাঠিও না", "পাঠাবে না")
    }

    private val yesCore = "হ্যাঁ হ্যা হাঁ জি পাঠাও পাঠিয়ে ওকে ok okay yes সেন্ড"
        .split(" ").map { norm(it) }.toSet()
    private val yesAll = yesCore +
        "দাও দেও দিন করো করে ঠিক আছে বস কথা মেসেজ টা এটা".split(" ").map { norm(it) }

    /** পুরো বাক্যটাই সম্মতি হতে হবে; অন্য কিছু মিশলে পাঠানো হয় না */
    fun isYes(text: String): Boolean {
        val words = norm(text).split(" ")
        return !isNo(text) && words.any { it in yesCore } && words.all { it in yesAll }
    }

    // ---------------- WhatsApp, YouTube, সার্চ ----------------

    /** ছোট-বড় হাতের অক্ষর অক্ষত রেখে পরিষ্কার করা (মেসেজের জন্য) */
    private fun clean(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFC)
            .replace(Regex("[।?!\"“”‘’']"), " ")
            .replace(Regex("\\s+"), " ").trim()

    private fun nfc(text: String) = Normalizer.normalize(text, Normalizer.Form.NFC)

    private fun ci(pattern: String) = Regex(nfc(pattern), RegexOption.IGNORE_CASE)

    private const val WA =
        "(?:হোয়াটসঅ্যাপ|হোয়াটস অ্যাপ|হোয়াটসএপ|হোয়াটসআপ|হোয়াটস এপ|whatsapp|whats app)(?:ে|-এ| এ|এ)?"

    private const val SEND =
        "(?:পাঠিয়ে দাও|পাঠিয়ে দেও|পাঠিয়ে দিও|পাঠিয়ে দিন|পাঠাতে পারবে|পাঠাও|পাঠান|পাঠাবে|" +
            "সেন্ড করো|সেন্ড করে দাও|মেসেজ করো|মেসেজ করবে|মেসেজ দাও|লিখে দাও)"

    fun parseWhatsApp(text: String): WhatsAppRequest? {
        val t = clean(text)
        val who = "(?:আমার )?(?:বন্ধু )?(.+?)(?:\\s*-\\s*|\\s*)কে(?=\\s|$)"
        val match = ci("$WA $who(.*)$").find(t) ?: ci("^$who $WA(.*)$").find(t) ?: return null
        val name = match.groupValues[1].trim()
        var rest = match.groupValues[2].trim()
        if (name.isEmpty()) return null

        var hasVerb = false
        val lead = ci("^(?:একটা )?(?:মেসেজ|ম্যাসেজ) (?:পাঠাও|করো|দাও|লিখো|লেখো)(?: যে)?(?=\\s|$)")
        lead.find(rest)?.let {
            hasVerb = true
            rest = rest.substring(it.range.last + 1).trim()
        }
        val tail = ci("(?:^|\\s)$SEND(?: তো)?(?: বস)?$")
        tail.find(rest)?.let {
            hasVerb = true
            rest = rest.substring(0, it.range.first).trim()
        }
        if (!hasVerb) return null

        rest = rest.replace(ci("(?:^|\\s)(?:লিখে|বলে)$"), "").trim()
        rest = rest.replace(ci("(?:^|\\s)(?:একটা )?(?:মেসেজ|ম্যাসেজ)$"), "").trim()
        rest = rest.replace(ci("(?:^|\\s)(?:লিখে|বলে)$"), "").trim()
        rest = rest.replace(ci("^যে "), "").trim()
        return WhatsAppRequest(name, rest)
    }

    private fun removePhrases(text: String, phrases: List<String>): String {
        var s = " $text "
        for (p in phrases.map { nfc(it) }.sortedByDescending { it.length }) {
            val pattern = Regex("(?<= )" + Regex.escape(p) + "(?= )", RegexOption.IGNORE_CASE)
            s = s.replace(pattern, "")
        }
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private fun trimWords(text: String, leading: List<String>, trailing: List<String>): String {
        val words = text.split(" ").filter { it.isNotEmpty() }.toMutableList()
        val head = leading.map { nfc(it) }
        val tail = trailing.map { nfc(it) }
        while (words.isNotEmpty() && words.first() in head) words.removeAt(0)
        while (words.isNotEmpty() && words.last() in tail) words.removeAt(words.lastIndex)
        return words.joinToString(" ")
    }

    private val trailingFillers =
        listOf("তো", "প্লিজ", "বস", "দাও", "করো", "পারবে", "শুনতে", "দেখতে", "থেকে", "একটু")

    fun parseYouTube(text: String): YouTubeRequest? {
        val t = clean(text).replace(",", " ").replace(Regex("\\s+"), " ")
        val n = norm(t)
        if (!contains(n, "ইউটিউব", "ইউ টিউব", "youtube")) return null
        val play = contains(n, "চালাও", "চালিয়ে", "বাজাও", "বাজিয়ে", "শোনাও", "দেখাও", "প্লে ",
            "শুনতে", "দেখতে", "play")
        val search = contains(n, "সার্চ", "খোঁজো", "খুঁজে", "search")
        if (!play && !search) return null

        var query = removePhrases(
            t, listOf(
                "ইউটিউবে", "ইউটিউব থেকে", "ইউটিউবের", "ইউটিউব", "ইউ টিউবে", "ইউ টিউব",
                "on youtube", "youtube", "শুনতে ইচ্ছে করছে", "শুনতে ইচ্ছা করছে",
                "দেখতে ইচ্ছে করছে", "দেখতে ইচ্ছা করছে", "খুঁজে দিতে পারবে", "খুঁজে দিবে",
                "খুঁজে দেবে", "খুঁজে দাও", "খুঁজে দেও", "খুঁজে বের করো", "সার্চ করে", "সার্চ করো",
                "সার্চ দাও", "সার্চ", "খোঁজো", "চালিয়ে দাও", "চালিয়ে দেও", "চালাও", "বাজিয়ে দাও",
                "বাজাও", "প্লে করো", "শোনাও", "দেখাও", "চালু করো", "play", "search"
            )
        )
        val leading = mutableListOf("একটু", "বস", "প্লিজ", "কথা", "আমাকে")
        // গানের নামের "আমার" যেন কাটা না পড়ে
        if (n.startsWith(norm("আমার "))) leading.add("আমার")
        query = trimWords(query, leading, trailingFillers)
        if (query.isEmpty()) return null
        return YouTubeRequest(query, play)
    }

    /** "গুগল" বলে খুঁজতে বললে */
    fun parseGoogleSearch(text: String): String? {
        val t = clean(text).replace(",", " ").replace(Regex("\\s+"), " ")
        val n = norm(t)
        if (!contains(n, "গুগল", "google")) return null
        if (!contains(n, "সার্চ", "জানাও", "বলো", "খুঁজ", "থেকে", "search")) return null
        val query = removePhrases(
            t, listOf(
                "গুগলে সার্চ করে", "গুগলে সার্চ করো", "গুগলে সার্চ দাও", "গুগল সার্চ করো",
                "গুগল থেকে", "গুগলে", "গুগল", "google search", "google", "সার্চ করে", "সার্চ করো",
                "সার্চ দাও", "সার্চ", "সম্পর্কে", "জানাও", "বলো", "খুঁজে দাও", "খুঁজে দেখো", "search"
            )
        )
        return trimWords(query, listOf("একটু", "বস", "কথা", "যে"), trailingFillers).ifEmpty { null }
    }

    /** আজকের খবর/দাম/আবহাওয়ার মতো প্রশ্ন, যার উত্তর অফলাইনে জানা সম্ভব নয় */
    fun liveQuery(text: String): String? {
        val t = norm(text)
        if (has(t, "তুমি", "তোমার", "আমার", "আমি")) return null
        val now = contains(t, "আজকের", "আজকে", "এখনকার", "সর্বশেষ", "লেটেস্ট", "বর্তমান")
        val topic = contains(t, "খবর", "বাজার", "অবস্থা", "দাম", "আপডেট", "আবহাওয়া", "রেট")
        val direct = contains(t, "খবর জানাও", "খবর বলো", "আবহাওয়া", "দাম কত")
        if (!(now && topic) && !direct) return null
        return trimWords(t, emptyList(), listOf("তো", "জানাও", "বলো", "দাও", "বস").map { norm(it) })
            .ifEmpty { null }
    }

    // ---------------- ইউটিউব/স্টুডিওর ভিউ, সাবস্ক্রাইবার, লাইক, কমেন্ট ----------------

    /** "কত ভিউ হয়েছে?", "সাবস্ক্রাইবার কত?", "কত লাইক?", "কমেন্ট দেখাও"; অন্য কিছু হলে null */
    fun parseStatsQuestion(text: String): StatKind? {
        val t = norm(text)
        if (contains(t, "কমেন্ট", "comment", "মন্তব্য")) {
            if (contains(t, "কমেন্ট করো", "কমেন্ট করে", "কমেন্ট করুন", "কমেন্ট লিখ", "লিখে দাও", "লিখো", "লিখুন")) return null
            return if (contains(
                    t, "দেখাও", "দেখান", "পড়ো", "পড়ে", "শোনাও", "শুনাও", "দেখি", "লিখেছে", "বলছে", "কেমন"
                )
            ) StatKind.COMMENTS else null
        }
        val howMany = has(t, "কত", "কতো", "কতজন", "কয়জন", "কজন", "কয়টা", "কটা", "সংখ্যা", "কতবার") ||
            contains(t, "কত জন", "কত বার")
        if (contains(t, "সাবস্ক্রাইবার", "সাবস্ক্রাইব্রার", "subscriber") && howMany) return StatKind.SUBSCRIBERS
        if (contains(t, "ভিউ", "view") && howMany) return StatKind.VIEWS
        if (contains(t, "কতজন দেখেছে", "কত জন দেখেছে", "কতবার দেখা", "কত বার দেখা", "কতজন দেখেছেন")) return StatKind.VIEWS
        if (contains(t, "লাইক", "like") && howMany) return StatKind.LIKES
        return null
    }

    fun statName(kind: StatKind): String = when (kind) {
        StatKind.VIEWS -> "ভিউ"
        StatKind.SUBSCRIBERS -> "সাবস্ক্রাইবার"
        StatKind.LIKES -> "লাইক"
        StatKind.COMMENTS -> "কমেন্ট"
    }

    private const val NUM = "[0-9০-৯](?:[0-9০-৯.,]*[0-9০-৯])?(?:\\s?(?:[KkMmBb](?![A-Za-z])|হাজার|লাখ|কোটি))?"

    private fun statWords(kind: StatKind): String = when (kind) {
        StatKind.VIEWS -> "views?|ভিউজ|ভিউ"
        StatKind.SUBSCRIBERS -> "subscribers?|সাবস্ক্রাইবার(?:স)?"
        StatKind.LIKES -> "likes?|লাইক"
        StatKind.COMMENTS -> "comments?|কমেন্টস?"
    }

    /**
     * স্ক্রিনের লেখা থেকে ভিউ/সাবস্ক্রাইবার/লাইকের সংখ্যা ("1.2M", "12,345") যেমন আছে তেমন; না পেলে null।
     * তিনটা চেহারা বোঝে: "1.2M views", "Views 1.2K" / "Views, 1,234", আর আলাদা দুটো লেখা: "Views" এর পরে/আগে "1.2K"।
     */
    fun extractMetric(labels: List<String>, kind: StatKind): String? {
        if (kind == StatKind.COMMENTS) return null
        val kw = statWords(kind)
        val opts = setOf(RegexOption.IGNORE_CASE)
        val along = Regex("like this video along with ($NUM) other people", opts)
        val inline = Regex("($NUM)\\s*(?:$kw)(?![\\p{L}])", opts)
        val head = Regex("^(?:$kw)(?![\\p{L}])[\\s,:·•-]+($NUM)(?![\\p{L}\\d])", opts)
        val title = Regex("^(?:$kw)(?:\\s*\\(.*\\))?\\s*:?$", opts)
        val only = Regex("^($NUM)$")
        val ls = labels.map { nfc(it).trim() }.filter { it.isNotEmpty() }

        for (l in ls) {
            if (kind == StatKind.LIKES) along.find(l)?.let { return it.groupValues[1].trim() }
            inline.find(l)?.let { return it.groupValues[1].trim() }
            head.find(l)?.let { return it.groupValues[1].trim() }
        }
        for ((i, l) in ls.withIndex()) {
            if (!title.matches(l)) continue
            for (j in i + 1..minOf(i + 2, ls.lastIndex)) {
                only.find(ls[j])?.let { return it.groupValues[1].trim() }
            }
            if (i > 0) only.find(ls[i - 1])?.let { return it.groupValues[1].trim() }
        }
        return null
    }

    private val commentHead = Regex("(?i)^(?:comments?|কমেন্টস?|মন্তব্য)(?![\\p{L}])")
    private val commentTime = Regex(
        "(?i)^\\d+\\s*(?:second|minute|hour|day|week|month|year|সেকেন্ড|মিনিট|ঘণ্টা|ঘন্টা|দিন|সপ্তাহ|মাস|বছর)s?\\s*(?:ago|আগে)?\\s*(?:\\(edited\\))?$"
    )
    private val commentNoise = Regex(
        "(?i)^(?:reply|replies|like|dislike|top|newest|top comments|newest first|sort comments|add a comment.*|" +
            "pinned.*|read more|more options|close|share|send|comments?|show more|view more|subscribe|subscribed|" +
            "expand|collapse|edited|উত্তর|উত্তর দিন|লাইক|শেয়ার|আরও দেখুন|বন্ধ করুন|কমেন্টস?)$"
    )
    private val commentNoisePart = Regex(
        "(?i)(?:like this comment|dislike this comment|^\\d+\\s*repl(?:y|ies)|^view \\d+|^@[\\w.\\-]+$|" +
            "comments are turned off|^pinned by|^go to channel)"
    )

    /** কমেন্ট বন্ধ করা আছে কি */
    fun commentsOff(labels: List<String>): Boolean =
        labels.any { Regex("(?i)comments are turned off|কমেন্ট বন্ধ").containsMatchIn(nfc(it)) }

    /** "Comments" শিরোনামের পরের আসল কমেন্টের লেখা (সময়, হ্যান্ডেল, বোতাম বাদ), সর্বোচ্চ max টা */
    fun extractComments(labels: List<String>, max: Int = 3): List<String> {
        val ls = labels.map { nfc(it).trim() }.filter { it.isNotEmpty() }
        val head = ls.indexOfFirst { commentHead.containsMatchIn(it) }
        if (head < 0 || commentsOff(ls)) return emptyList()
        val out = ArrayList<String>()
        for (raw in ls.drop(head + 1).take(60)) {
            for (seg in raw.split(Regex("\\s[·•]\\s"))) {
                val s = seg.trim()
                if (s.count { it.isLetter() } < 3) continue
                if (commentTime.matches(s) || commentNoise.matches(s) || commentNoisePart.containsMatchIn(s)) continue
                if (out.none { it.equals(s, ignoreCase = true) }) out.add(s.take(140))
            }
            if (out.size >= max) break
        }
        return out.take(max)
    }

    /** "1.2K" -> "১.২ হাজার", "12,345" -> "১২৩৪৫": বাংলা কণ্ঠে পড়ার মতো করে */
    fun speakCount(raw: String): String {
        val s = nfc(raw).trim()
        val m = Regex("^([0-9০-৯.,]+)\\s?([KkMmBb]|হাজার|লাখ|কোটি)?$").find(s) ?: return toBnDigits(s)
        val digits = toBnDigits(toAsciiDigits(m.groupValues[1]).replace(",", ""))
        val unit = when (m.groupValues[2].lowercase()) {
            "k" -> "হাজার"
            "m" -> "মিলিয়ন"
            "b" -> "বিলিয়ন"
            else -> m.groupValues[2]
        }
        return if (unit.isEmpty()) digits else "$digits $unit"
    }

    fun statReply(kind: StatKind, raw: String): String = when (kind) {
        StatKind.VIEWS -> "এখানে ভিউ দেখাচ্ছে ${speakCount(raw)}।"
        StatKind.SUBSCRIBERS -> "সাবস্ক্রাইবার দেখাচ্ছে ${speakCount(raw)}।"
        StatKind.LIKES -> "লাইক দেখাচ্ছে ${speakCount(raw)}।"
        StatKind.COMMENTS -> raw
    }

    fun commentsReply(list: List<String>): String {
        val names = listOf("প্রথম", "দ্বিতীয়", "তৃতীয়")
        return "কমেন্টে এগুলো দেখছি। " +
            list.withIndex().joinToString(" ") { (i, c) -> "${names.getOrElse(i) { "পরের" }} কমেন্টে লেখা: $c।" }
    }

    // ---------------- স্ক্রিনের লেখা নিয়ে প্রশ্ন (AI-কে পাঠানোর আগের যাচাই) ----------------

    private val askWords = setOf(
        "কী", "কি", "কত", "কে", "কোন", "কার", "কেন", "কীভাবে", "কিভাবে", "বলো", "বলুন", "বল", "বুঝিয়ে",
        "সারাংশ", "অনুবাদ", "মানে", "উত্তর", "summary", "translate", "কোনটা", "কাকে", "কখন", "কোথায়"
    ).map { norm(it) }.toSet()

    /** "এই চ্যাটে শেষ মেসেজে কী লেখা?", "এই পাতার সারাংশ বলো", "স্ক্রিন দেখে বলো এখানে দাম কত" */
    fun isScreenAsk(text: String): Boolean {
        val t = norm(text)
        if (contains(t, "স্ক্রিনশট", "স্ক্রীনশট", "screenshot")) return false
        val words = t.split(" ").filter { it.isNotEmpty() }
        if (words.size < 3 || words.size > 30) return false
        val ref = words.any { it.replace('ী', 'ি').replace('ূ', 'ু') in screenWords } ||
            contains(
                t, "এই পাতা", "এই পেজ", "এই চ্যাট", "এই মেসেজ", "এই লেখা", "এই আর্টিকেল", "এই পোস্ট",
                "এই খবর", "এই অ্যাপে", "এই ভিডিওর", "এখানে কী", "এখানে কি", "এখানে কত", "এখানে কে",
                "শেষ মেসেজ", "সর্বশেষ মেসেজ", "সামনে কী", "সামনে কি", "দেখে বলো", "দেখে উত্তর", "দেখে বুঝিয়ে"
            )
        if (!ref) return false
        return words.any { it in askWords } || contains(t, "দেখে বলো", "দেখে উত্তর", "দেখে বুঝিয়ে")
    }

    private val sensitivePkgWords = listOf(
        "bank", "wallet", "bkash", "nagad", "rocket", "upay", "payment", "authenticator", "password",
        "keepass", "bitwarden", "lastpass", "1password", "keeper", "vault", "dutch", "nexus"
    )

    /** ব্যাংক, মোবাইল-ব্যাংকিং, পাসওয়ার্ড-ম্যানেজার ধরনের অ্যাপ: এর লেখা কখনো AI-কে পাঠানো হয় না */
    fun isSensitiveApp(pkg: String?): Boolean {
        val p = (pkg ?: return false).lowercase()
        return sensitivePkgWords.any { p.contains(it) }
    }

    /** কার্ড-নম্বরের মতো ১২+ অঙ্কের সংখ্যা ঢেকে, দৈর্ঘ্য সীমিত করে AI-কে পাঠানোর লেখা বানায় */
    fun redactForAi(lines: List<String>, maxChars: Int = 6000): String {
        val seen = LinkedHashSet<String>()
        for (l in lines) {
            val c = nfc(l).replace(Regex("\\s+"), " ").trim()
            if (c.length >= 2) seen.add(c)
        }
        val digitsRun = Regex("(?:[0-9০-৯][ -]?){12,}")
        return seen.joinToString("\n") { digitsRun.replace(it, "[সংখ্যা ঢাকা]") }.take(maxChars)
    }

    fun isReadAloud(text: String): Boolean = has(
        norm(text), "পড়ে শোনাও", "পড়ে শুনাও", "পড়ে শোনান", "পড়ে শোনাবে", "পড়ে শুনাবে",
        "স্ক্রিন পড়ো", "পেজটা পড়ো"
    )

    fun isClearRecents(text: String): Boolean {
        val t = norm(text)
        val clear = contains(t, "ক্লিয়ার", "রিমুভ", "পরিষ্কার", "মুছে", "মুছো", "সরিয়ে", "clear")
        if (contains(t, "ব্যাকগ্রাউন্ড", "background") && (clear || contains(t, "বন্ধ"))) return true
        if (contains(t, "রিসেন্ট", "recent") && clear) return true
        val allApps = contains(t, "সব অ্যাপ", "সব এপ", "সবগুলো অ্যাপ", "সব গুলো অ্যাপ", "all apps")
        return allApps && (clear || contains(t, "বন্ধ করো", "বন্ধ করে"))
    }

    // ---------------- স্ক্রিনের লেখা ----------------

    /** ওয়েব পাতা থেকে মেনু-বোতামের ছোট লেখা আর পুনরাবৃত্তি বাদ */
    fun cleanPageLines(lines: List<String>): List<String> = lines
        .map { it.replace(Regex("\\s+"), " ").trim() }
        .filter { it.length >= 30 && it.split(" ").size >= 5 }
        .filterNot { it.startsWith("http") || it.startsWith("www.") }
        .distinct()

    private fun bengaliShare(s: String): Double {
        val letters = s.count { !it.isWhitespace() }
        return if (letters == 0) 0.0 else s.count { it in '\u0980'..'\u09FF' }.toDouble() / letters
    }

    fun hasBengali(lines: List<String>): Boolean = lines.any { bengaliShare(it) > 0.5 }

    /** AI ছাড়া: প্রথম ২-৩টা বাক্য, বাংলা থাকলে বাংলাই */
    fun pickSummary(lines: List<String>): String {
        val bengali = lines.filter { bengaliShare(it) > 0.5 }
        val sentences = (bengali.ifEmpty { lines })
            .flatMap { it.split(Regex("(?<=[।?!])\\s*|(?<=\\.)\\s+")) }
            .map { it.trim() }
            .filter { it.length >= 20 }
            .distinct()
        val picked = StringBuilder()
        for (sentence in sentences.take(3)) {
            if (picked.isNotEmpty() && picked.length + sentence.length > 420) break
            picked.append(sentence.take(420)).append(' ')
        }
        return picked.toString().trim()
    }

    fun fallback(text: String): Reply = Reply(
        listOf(
            "\"$text\" এর উত্তর আমি এখনো জানি না। শেখাতে চাইলে বলো: মনে রাখো $text মানে, তারপর উত্তরটা।",
            "এটা আমার জানা নেই গো। সেটিংসে API Key দিলে আমি আরও অনেক প্রশ্নের উত্তর দিতে পারবো।",
            "হুম, \"$text\" নিয়ে আমি নিশ্চিত না। একটু অন্যভাবে বলবে?",
            "দুঃখিত, এটা বুঝতে পারলাম না। তুমি শিখিয়ে দিলে পরের বার ঠিক পারবো।"
        ).random(),
        Emotion.SAD
    )
}
