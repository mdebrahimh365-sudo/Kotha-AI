package com.example.kothaai

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/** কথার আবেগ: মুখের ইমোজি, কণ্ঠের পিচ আর গতি */
enum class Emotion(val emoji: String, val pitch: Float, val rate: Float) {
    NORMAL("🙂", 1.16f, 1.00f),
    HAPPY("😄", 1.22f, 1.05f),
    SAD("😢", 1.12f, 0.95f),
    ANGRY("😤", 1.14f, 1.04f),
    AFFECTIONATE("🥰", 1.19f, 0.97f),
    FAREWELL("👋", 1.15f, 0.96f)
}

data class Reply(val text: String, val emotion: Emotion = Emotion.NORMAL)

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
            "আমাকে যত্ন করে বানিয়েছেন আমার ডেভেলপার, হয়তো তুমিই!"),
        rule("তুমি কি পারো|তুমি কী পারো|কি করতে পারো|কী করতে পারো|কি কি পারো|কী কী পারো", Emotion.HAPPY,
            "আমি সময় আর তারিখ বলি, অংক করি, অ্যাপ খুলি, লক খুলে দিই, আর তুমি যা শেখাও তা মনে রাখি।"),
        rule("আসসালামু আলাইকুম|আসসালামুআলাইকুম|সালাম", Emotion.AFFECTIONATE,
            "ওয়ালাইকুম আসসালাম! কেমন আছো?"),
        rule("নমস্কার|আদাব", Emotion.AFFECTIONATE, "নমস্কার! কেমন আছো?"),
        rule("হ্যালো|হেলো|হাই|hello|hi|hey|এই কথা|কথা শোনো", Emotion.HAPPY,
            "হ্যালো! বলো, কী করতে পারি?", "এই যে আমি! বলো শুনছি।", "হাই! তোমার কথা শোনার জন্যই বসে আছি।"),
        rule("সুপ্রভাত|শুভ সকাল|গুড মর্নিং|good morning", Emotion.HAPPY,
            "শুভ সকাল! দিনটা খুব সুন্দর কাটুক।"),
        rule("শুভ রাত্রি|শুভরাত্রি|গুড নাইট|good night", Emotion.FAREWELL,
            "শুভ রাত্রি! মিষ্টি স্বপ্ন দেখো।"),
        rule("বিদায়|বাই|টাটা|আল্লাহ হাফেজ|খোদা হাফেজ|bye|পরে কথা হবে", Emotion.FAREWELL,
            "আচ্ছা, আবার কথা হবে। ভালো থেকো!", "বিদায়! আমাকে মনে রেখো কিন্তু।"),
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
            "শিক্ষক বললেন: বলতো কোন পাখি উড়তে পারে না? ছাত্র বলল: মরা পাখি স্যার!",
            "এক বন্ধু বলল: জানিস, আমি অন্ধকারেও পড়তে পারি! অন্য বন্ধু বলল: কীভাবে? প্রথম বন্ধু: বই বন্ধ রেখে!"),
        rule("বাংলাদেশের রাজধানী", Emotion.NORMAL, "বাংলাদেশের রাজধানী ঢাকা।"),
        rule("ভারতের রাজধানী", Emotion.NORMAL, "ভারতের রাজধানী নয়াদিল্লি।"),
        rule("জাতীয় ফুল", Emotion.NORMAL, "বাংলাদেশের জাতীয় ফুল শাপলা।"),
        rule("জাতীয় ফল", Emotion.NORMAL, "বাংলাদেশের জাতীয় ফল কাঁঠাল।"),
        rule("জাতীয় পাখি", Emotion.NORMAL, "বাংলাদেশের জাতীয় পাখি দোয়েল।"),
        rule("জাতীয় পশু", Emotion.NORMAL, "বাংলাদেশের জাতীয় পশু রয়েল বেঙ্গল টাইগার।"),
        rule("জাতীয় মাছ", Emotion.NORMAL, "বাংলাদেশের জাতীয় মাছ ইলিশ।"),
        rule("জাতীয় খেলা", Emotion.NORMAL, "বাংলাদেশের জাতীয় খেলা কাবাডি বা হা-ডু-ডু।")
    )

    fun offlineAnswer(text: String): Reply? {
        val t = norm(text)
        val matched = rules.firstOrNull { r ->
            r.keys.any { k -> has(t, k) || contains(t, k) }
        } ?: return null
        return Reply(matched.replies.random(), matched.emotion)
    }

    fun fallback(input: String): Reply {
        val lines = listOf(
            "এই উত্তরটা এখন আমার জানা নেই, তবে তুমি চাইলে আমাকে শিখিয়ে দিতে পারো! শুধু বলো: মনে রাখো, প্রশ্ন, মানে, উত্তর।",
            "আহা, এটা তো এখনো শিখিনি! আমাকে শিখিয়ে দাও না, আমি সারাজীবন মনে রাখব।",
            "অজানা সব প্রশ্নের উত্তর পেতে মূল স্ক্রিনে একটি ফ্রি AI Key বসাতে পারো, অথবা আমাকে শিখিয়ে দিতে পারো!"
        )
        return Reply(lines.random(), Emotion.NORMAL)
    }
}
