package com.example.kothaai

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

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

    private class Rule(val keys: List<String>, val emotion: Emotion, val replies: List<String>)

    private fun rule(keys: String, emotion: Emotion, vararg replies: String) =
        Rule(keys.split("|"), emotion, replies.toList())

    private val rules = listOf(
        rule("আত্মহত্যা|মরে যেতে চাই|মরে যেতে ইচ্ছে|মরে যেতে ইচ্ছা|বাঁচতে চাই না|বাঁচতে ইচ্ছে করে না|বাঁচতে ইচ্ছা করে না",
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
        rule("মন খারাপ|ভালো লাগছে না|খুব কষ্ট|কষ্ট লাগছে|একা লাগছে|আমি দুঃখিত না", Emotion.SAD,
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

    fun farewellReply() = Reply(
        listOf(
            "আচ্ছা বস, ভালো থেকো! ডাকলেই আমি হাজির।",
            "বিদায় বস! আবার কথা হবে।",
            "ঠিক আছে, আমি চুপ করে পাশেই আছি।"
        ).random(),
        Emotion.FAREWELL,
        Next.STANDBY
    )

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
