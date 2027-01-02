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
    NORMAL("🙂", 1.24f, 1.00f),
    HAPPY("😄", 1.29f, 1.04f),
    SAD("😢", 1.17f, 0.95f),
    ANGRY("😤", 1.20f, 1.03f),
    AFFECTIONATE("🥰", 1.26f, 0.97f),
    FAREWELL("👋", 1.21f, 0.96f),
    PLAYFUL("😜", 1.30f, 1.07f)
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

/** নোট-কমান্ড: সংরক্ষণ (লেখা + ঐচ্ছিক ট্যাগ), শেষ উত্তর/গবেষণা সেভ, পড়া, মোছা */
sealed class NoteCommand {
    data class Save(val text: String, val tag: String?) : NoteCommand()
    object SaveLast : NoteCommand()
    object ListAll : NoteCommand()
    object ClearAll : NoteCommand()
}

/** স্মার্ট হোম: device = light/fan/ac, room = all/room/bedroom/...; on = জ্বালাও/চালু */
data class SmartHomeRequest(val device: String, val room: String, val on: Boolean)

/** গবেষণা/শপিং প্যানেলের একটা ক্লিক-করা-যায় এমন সারি */
data class ResearchItem(val title: String, val url: String)

data class SavedNote(val text: String, val tag: String, val time: Long)

/** কণ্ঠের ধরন: মেয়ে (ডিফল্ট) নাকি ছেলে */
enum class Gender { FEMALE, MALE;
    companion object { fun from(name: String?): Gender = values().firstOrNull { it.name == name } ?: FEMALE }
}

/** আজকের কাজের তালিকার ভয়েস-কমান্ড */
sealed class TaskCommand {
    /** text খালি হলে কী যোগ করবো জিজ্ঞেস করতে হবে; reminder = "মনে করিয়ে দিও" ধরনের বলা */
    data class Add(val text: String, val reminder: Boolean = false) : TaskCommand()
    object ListAll : TaskCommand()
    /** query = "২" এর মতো ক্রম (১ থেকে), নইলে কাজের নামের অংশ, নইলে খালি */
    data class Complete(val query: String) : TaskCommand()
    object ClearDone : TaskCommand()
    object ClearAll : TaskCommand()
}

enum class VolumeAction { UP, DOWN, MAX, MUTE, UNMUTE }
data class VolumeRequest(val action: VolumeAction, val steps: Int)

/** timer = true হলে seconds দিয়ে টাইমার; নইলে hour(০-২৩):minute এ অ্যালার্ম। assumed = সকাল/বিকাল বলা হয়নি, আন্দাজে ধরা */
data class AlarmRequest(
    val timer: Boolean,
    val hour: Int = 0,
    val minute: Int = 0,
    val seconds: Int = 0,
    val assumed: Boolean = false,
    val daily: Boolean = false,
    val label: String = "কথা AI"
)

// ---------------- রাউন্ড ১৪: রিমাইন্ডার, মোড, রুটিন, গাইড, ব্রিফিং ----------------

/** সময় ধরে মনে করানো: seconds সেকেন্ড পর text বলবে */
sealed class ReminderCommand {
    data class Add(val seconds: Int, val text: String) : ReminderCommand()
    object ListAll : ReminderCommand()
    object ClearAll : ReminderCommand()
}

data class Reminder(val id: Int, val text: String, val dueAt: Long)

/** ড্যাশবোর্ডের/মুখের মোড */
enum class ModeCmd { STUDY_ON, STUDY_OFF, VENT_ON, VENT_OFF, MUSIC, PHOTO }

/** একটা কথায় একাধিক ধাপ: name বললে steps একে একে চলে */
data class Macro(val name: String, val steps: List<String>)

sealed class MacroCommand {
    data class Teach(val macro: Macro) : MacroCommand()
    data class Delete(val name: String) : MacroCommand()
    object ListAll : MacroCommand()
    /** শেখানোর চেষ্টা কিন্তু ফরম্যাট ঠিক নয় */
    object Malformed : MacroCommand()
}

/** স্ক্রিনে কোন বোতাম/লেখা হাইলাইট করবো: target খালি হলে স্ক্রিনের তালিকা দেখে AI বাছবে (goal = কাজের বিবরণ) */
data class GuideRequest(val target: String, val goal: String)

enum class ClipAction { EXPLAIN, SHORTEN, READ }

data class BrightnessRequest(val percent: Int, val relative: Boolean)

/** নোটিফিকেশনের একটা মেসেজ (শুধু মেমোরিতে, ফোনের বাইরে যায় না) */
data class NotifMsg(
    val app: String,
    val conversation: String,
    val sender: String,
    val text: String,
    val time: Long,
    val group: Boolean
)

/** Android ছাড়া চলে এমন সব ভাষা-বোঝার লজিক */
object BanglaBrain {

    // একটা কমান্ড বুঝতে শত শত বার norm()/intentText() ডাকা হয়, তাই regex আগে বানিয়ে রাখা আর ছোট ফল মনে রাখা।
    // এগুলো object-এর সবার আগে থাকতে হবে, নইলে নিচের কোনো মান বানানোর সময় null থাকতে পারে।
    private val normCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val intentCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val digitComma = Regex("(?<=[0-9০-৯]),(?=[0-9০-৯])")
    private val looseDot = Regex("(?<![0-9০-৯])\\.|\\.(?![0-9০-৯])")
    private val punctuation = Regex("[।,?!\"'“”‘’:;()\\[\\]]")
    private val invisible = Regex("[\\u200B-\\u200F\\uFEFF]")
    private val symbols = Regex("[~`*_+=<>|{}]")
    private val spaces = Regex("\\s+")
    private val closeSuffixes by lazy { listOf("টা", "টি", "টার", "টায়", "টাকে").map { norm(it) } }
    private val fillerRegexes by lazy {
        listOf("দয়া করে", "দয়া করে", "প্লিজ", "please", "হুম", "হুমম",
            "আরে", "একটু", "তুমি", "এখন", "ওই", "এই", "বস", "কথা", "আমাকে", "আচ্ছা")
            .map { Regex("(^| )" + Regex.escape(norm(it)) + "(?= |$)") }
    }
    private const val CACHE_TEXT = 120
    private const val CACHE_SIZE = 4000

    private fun remember(cache: java.util.concurrent.ConcurrentHashMap<String, String>, key: String, value: String) {
        if (key.length > CACHE_TEXT) return
        if (cache.size >= CACHE_SIZE) cache.clear()
        cache[key] = value
    }

    const val CAPTION_CHIP = "ক্যাপশন ও হ্যাশট্যাগ"
    const val CAPTION_PROMPT = "এই ছবি দেখে Facebook/Instagram-এর জন্য ৩টি আকর্ষণীয় বাংলা ও ২টি ইংরেজি ক্যাপশন লেখো, প্রতিটির সাথে মানানসই হ্যাশট্যাগ দাও।"
    const val CAPTION_OFFLINE = "ছবি দেখে ক্যাপশন লিখতে ইন্টারনেট আর সেটিংসে API key লাগবে।"

    // ---------------- টেক্সট ঠিকঠাক করা ----------------

    /** য়/ড়/ঢ় দুইভাবে লেখা যায়, তাই সবকিছু NFC করে মেলানো হয় */
    fun norm(input: String): String {
        normCache[input]?.let { return it }
        var s = Normalizer.normalize(input, Normalizer.Form.NFC).lowercase(Locale.ROOT)
        s = s.replace("\u200C", "").replace("\u200D", "")
        s = s.replace(digitComma, "")
        s = s.replace(looseDot, " ")
        s = s.replace(punctuation, " ")
        s = s.replace(invisible, "")
        s = s.replace(symbols, " ")
        val out = s.replace(spaces, " ").trim()
        remember(normCache, input, out)
        return out
    }

    /**
     * কথ্য বাংলা/ASR-এর বাড়তি ভরাট শব্দ সরিয়ে intent matching-এর জন্য স্থিতিশীল টেক্সট।
     * মূল input অপরিবর্তিত থাকে—নাম বা মেসেজের body পার্স করতে এটি ব্যবহার করা যাবে না।
     */
    fun intentText(input: String): String {
        intentCache[input]?.let { return it }
        var value = norm(input)
        fillerRegexes.forEach { filler ->
            value = filler.replace(value) { it.groupValues[1] }
        }
        val out = value.replace(spaces, " ").trim()
        remember(intentCache, input, out)
        return out
    }

    /** regex-এর চিহ্ন অক্ষত রেখে শুধু বাংলা অক্ষর NFC করা হয় */
    private fun bnRegex(pattern: String) = Regex(Normalizer.normalize(pattern, Normalizer.Form.NFC))

    /** সাধারণ voice command-এর কথ্য/আঞ্চলিক বিকল্প: এক intent-এ বহু স্বাভাবিক phrasing। */
    private val intentAliases = mapOf(
        "ক্যামেরা" to listOf("ছবি তোলার অ্যাপ", "ছবি তোলার ক্যামেরা", "ফটো ক্যামেরা", "ক্যামেরাটা চালু", "ছবি তুলতে চাই", "ক্যামেরা ওপেন", "ক্যামেরা অন করো", "ক্যামেরায় যাও", "ক্যামেরা দেখাও", "ফটো তোলো", "ছবি তোল", "ক্যামেরা চালু করো"),
        "সময়" to listOf("এখন কয়টা বাজে", "এখন কটা বাজে", "টাইম বলো", "ঘড়িতে কয়টা", "বর্তমান সময় বলো", "সময়টা জানাও", "কটা বাজল", "কয়টা বাজলো", "এখনকার টাইম", "সময় কত", "টাইম কত", "ঘড়ির সময় বলো"),
        "আবহাওয়া" to listOf("আজকের ওয়েদার", "বাইরে গরম নাকি", "বৃষ্টি হবে কি", "বৃষ্টির খবর দাও", "তাপমাত্রা কত", "আজকে আবহাওয়া কেমন", "ওয়েদার আপডেট", "আবহাওয়ার খবর", "আজ বৃষ্টি হবে", "আকাশ কেমন", "গরম কত", "weather update"),
        "টর্চ" to listOf("ফ্ল্যাশ জ্বালাও", "ফ্ল্যাশলাইট অন", "আলো জ্বালাও", "লাইট অন করো", "অন্ধকারে আলো দাও", "টর্চ অন করো", "টর্চটা চালু", "ফোনের আলো জ্বালাও", "ফ্ল্যাশ বন্ধ করো", "লাইট অফ করো", "টর্চ নিভাও", "ফ্ল্যাশলাইট বন্ধ"),
        "ব্যাটারি" to listOf("চার্জ কত বাকি", "ব্যাটারির অবস্থা", "ফোনে চার্জ কত", "কত পার্সেন্ট চার্জ", "ব্যাটারি লেভেল", "চার্জের পরিমাণ বলো", "ব্যাটারি গরম কিনা", "ব্যাটারির তাপমাত্রা", "চার্জ দেখাও", "ফোনের চার্জ বলো", "battery status", "low battery"),
        "নোটিফিকেশন" to listOf("আজকের ব্রিফিং দাও", "মেসেজগুলো পড়ে শোনাও", "নতুন মেসেজ কী এসেছে", "নোটিফিকেশনের খবর বলো", "অপঠিত মেসেজ দেখাও", "আজকে কে মেসেজ দিয়েছে", "মেসেজের সারাংশ বলো", "গ্রুপের খবর দাও", "নোটিফিকেশন পড়ো", "নোটিফিকেশন শুনতে চাই", "মেসেজ ব্রিফিং", "আজকের আপডেট বলো"),
        "স্ক্রিন" to listOf("ডিসপ্লেতে কী আছে", "ফোনে কী দেখাচ্ছে", "এখন কী দেখা যাচ্ছে", "পর্দায় কী লেখা", "স্ক্রিনটা পড়ে বলো", "স্ক্রিনের লেখা বলো", "অ্যাপে কী আছে", "এই পেজে কী আছে", "পাতায় কী লেখা", "স্ক্রিন বুঝিয়ে দাও", "স্ক্রিন রিড করো", "read screen"),
        "সেটিংস" to listOf("সেটিংস অ্যাপ খুলো", "ফোনের সেটিং খুলে দাও", "সেটিংসে নিয়ে চলো", "সেটিংস চালু করো", "সেটিংস ওপেন করো", "সিস্টেম সেটিংস দেখাও", "ফোন সেটিংস", "সেটিংসে ঢুকতে চাই", "সেটিংস পেজ খোলো", "সেটিংসে যাও", "settings app", "open settings")
    )

    /** পুরো শব্দ বা বাক্যাংশ আছে কি না */
    fun has(text: String, vararg phrases: String): Boolean {
        val clean = intentText(text)
        val padded = " $clean "
        val expanded = phrases.flatMap { phrase -> listOf(phrase) + (intentAliases[norm(phrase)] ?: emptyList()) }
        if (expanded.any { phrase -> padded.contains(" ${intentText(phrase)} ") }) return true
        // কণ্ঠের ছোট ভুল সহনশীল: বাক্যাংশের সব শব্দ পরপর মিলতে হবে, শুধু একটা শব্দ মিললে হবে না
        val tokens = clean.split(' ').filter { it.isNotBlank() }
        return expanded.any { phrase ->
            val words = intentText(phrase).split(' ').filter { it.isNotBlank() }
            words.isNotEmpty() && tokens.windowed(words.size).any { window ->
                words.indices.all { i -> closeWord(words[i], window[i]) }
            }
        }
    }

    private fun closeWord(wanted: String, spoken: String): Boolean {
        if (wanted == spoken) return true
        if (closeSuffixes.any { spoken == wanted + it }) return true
        if (wanted.length < 6 || kotlin.math.abs(wanted.length - spoken.length) > 2) return false
        if (wanted.first() != spoken.firstOrNull() || wanted.last() != spoken.lastOrNull()) return false
        return phraseEditDistance(wanted, spoken) <= if (wanted.length >= 9) 2 else 1
    }

    private fun phraseEditDistance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val next = IntArray(b.length + 1); next[0] = i + 1
            for (j in b.indices) next[j + 1] = minOf(next[j] + 1, row[j + 1] + 1, row[j] + if (a[i] == b[j]) 0 else 1)
            row = next
        }
        return row[b.length]
    }

    private val spokenFixes by lazy {
        linkedMapOf(
            "করতেসি" to "করছি", "করতেছি" to "করছি", "করতেছে" to "করছে",
            "দেখতেসি" to "দেখছি", "বুঝতেসি" to "বুঝছি", "আসতেসি" to "আসছি",
            "যাইতেছি" to "যাচ্ছি", "হইছে" to "হয়েছে", "হইসে" to "হয়েছে",
            "কোরে" to "করে", "কইরা" to "করে", "বইলা" to "বলে",
            "আপনে" to "আপনি", "তোমারে" to "তোমাকে", "আমাগো" to "আমাদের",
            "কেনো" to "কেন", "এক্টু" to "একটু", "অনেক্ক" to "অনেক"
        ).map { (wrong, right) ->
            Regex("(?<![\\p{L}])" + Regex.escape(wrong) + "(?![\\p{L}])", RegexOption.IGNORE_CASE) to right
        }
    }
    private val spaceBeforeMark = Regex("\\s+([।,?!])")
    private val markWithoutSpace = Regex("([,;:])(?=\\S)")
    private val manySpaces = Regex("\\s{2,}")

    /** সাধারণ বাংলা বানান/যতিচিহ্নের হালকা অফলাইন সংশোধন; নাম বা অর্থ অনুমান করে বদলায় না। */
    fun fixBengaliText(input: String): String {
        var value = Normalizer.normalize(input.trim(), Normalizer.Form.NFC)
        spokenFixes.forEach { (regex, right) -> value = regex.replace(value, right) }
        value = value.replace(spaceBeforeMark, "$1")
            .replace(markWithoutSpace, "$1 ")
            .replace(manySpaces, " ")
        if (value.isNotEmpty() && value.last() !in "।?!") value += "।"
        return value
    }

    fun isSpellingFixRequest(text: String): Boolean = has(norm(text), "বানান ঠিক কর", "শুদ্ধ করে দাও", "গ্রামার ঠিক", "grammar fix", "correct spelling", "লেখা ঠিক করে")

    fun offlineQuote(): String = listOf(
        "ছোট ছোট নিয়মিত চেষ্টা একদিন বড় সাফল্য এনে দেয়।",
        "আজকের শেখা, আগামীকালের আত্মবিশ্বাস।",
        "হাল ছেড়ো না—ধীরে এগোলেও তুমি এগোচ্ছো।"
    ).random()

    fun offlineKnowledge(text: String): Reply? {
        val q = norm(text)
        val answer = when {
            has(q, "বিসমিল্লাহ অর্থ", "বিসমিল্লাহ মানে") -> "বিসমিল্লাহির রাহমানির রাহিম অর্থ: পরম করুণাময়, অসীম দয়ালু আল্লাহর নামে শুরু করছি।"
            has(q, "ইসলামের স্তম্ভ কয়টি", "ইসলামের পাঁচ স্তম্ভ") -> "ইসলামের প্রধান পাঁচটি স্তম্ভ: শাহাদাহ, সালাত, সাওম, যাকাত ও হজ।"
            has(q, "বাংলাদেশের রাজধানী") -> "বাংলাদেশের রাজধানী ঢাকা।"
            has(q, "বাংলাদেশের জাতীয় ফুল") -> "বাংলাদেশের জাতীয় ফুল শাপলা।"
            has(q, "বাংলাদেশের জাতীয় ফল") -> "বাংলাদেশের জাতীয় ফল কাঁঠাল।"
            has(q, "পৃথিবীর উপগ্রহ") -> "পৃথিবীর একমাত্র প্রাকৃতিক উপগ্রহ চাঁদ।"
            has(q, "সূর্যের সবচেয়ে কাছের গ্রহ") -> "সূর্যের সবচেয়ে কাছের গ্রহ বুধ।"
            has(q, "ইসলামের শেষ নবী", "শেষ নবী কে") -> "ইসলামের বিশ্বাস অনুযায়ী সর্বশেষ নবী ও রাসুল হলেন হযরত মুহাম্মদ (সা.)।"
            has(q, "কুরআনের প্রথম সূরা", "প্রথম সূরা কোনটি") -> "পবিত্র কুরআনের প্রথম সূরা হলো সূরা আল-ফাতিহা।"
            has(q, "কুরআনে সূরা কয়টি", "কোরআনে সূরা কত") -> "পবিত্র কুরআনে ১১৪টি সূরা রয়েছে।"
            has(q, "বাংলাদেশের জাতীয় পাখি") -> "বাংলাদেশের জাতীয় পাখি দোয়েল।"
            has(q, "বাংলাদেশের জাতীয় মাছ") -> "বাংলাদেশের জাতীয় মাছ ইলিশ।"
            has(q, "বাংলাদেশের জাতীয় পশু") -> "বাংলাদেশের জাতীয় পশু রয়েল বেঙ্গল টাইগার।"
            has(q, "বাংলাদেশের স্বাধীনতা দিবস") -> "বাংলাদেশের স্বাধীনতা দিবস ২৬ মার্চ।"
            has(q, "বাংলাদেশের বিজয় দিবস") -> "বাংলাদেশের বিজয় দিবস ১৬ ডিসেম্বর।"
            has(q, "পৃথিবীর সবচেয়ে বড় মহাসাগর") -> "পৃথিবীর সবচেয়ে বড় মহাসাগর প্রশান্ত মহাসাগর।"
            has(q, "মানবদেহে হাড় কয়টি", "মানুষের হাড় কত") -> "প্রাপ্তবয়স্ক মানুষের শরীরে সাধারণত ২০৬টি হাড় থাকে।"
            has(q, "পানির রাসায়নিক সংকেত") -> "পানির রাসায়নিক সংকেত H₂O।"
            has(q, "আলোর বেগ কত") -> "শূন্যস্থানে আলোর বেগ প্রায় ২৯৯,৭৯২ কিলোমিটার প্রতি সেকেন্ড।"
            else -> return null
        }
        return Reply(answer)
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
            "কত হয় হবে সমান টাকা টাকার টাকায় = by and with from of")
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
            return Reply("এখন $period ${toBnDigits(h12.toString())}টা${minute}।")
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
            return Reply(if (asksDate) "$label $date, ${day}।" else "$label ${day}।")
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

    private const val CRISIS_REPLY =
        "তোমার কথা শুনে খুব চিন্তা হচ্ছে। তুমি একা থেকো না, এখনই কাছের কাউকে ফোন করে পাশে আসতে বলো। বিপদ মনে হলে ৯৯৯ নম্বরে কল করো। তোমার কি এখন নিজের ক্ষতি করার কথা মনে হচ্ছে?"

    fun crisisReply(): Reply = Reply(CRISIS_REPLY, Emotion.SAD)

    private val crisisPatterns by lazy {
        val die = "(?:মরে যেতে|মরে যাইতে|মইরা যাইতে|মইরা যেতে|মরতে)"
        val want = "(?:ইচ্ছে|ইচ্ছা|ইচ্চে|চাই|চাইছি|চাচ্ছি|চাইতেছে|মন চায়|মন চাচ্ছে|মন চাইছে)"
        val live = "(?:বাঁ?চতে|বাঁ?চার|বেঁ?চে থাকতে|বেঁ?চে থাকার|বাঁইচা থাকতে)"
        val no = "(?:চাই না|চাইনা|চাই নাই|চাচ্ছি না|(?:ইচ্ছে|ইচ্ছা|ইচ্চে) ?(?:করে|করছে|হয়|হচ্ছে|করতেছে)? ?(?:না|নাই|নেই)|মন চায় না|মন চাচ্ছে না|ভালো লাগে না|ভালো লাগছে না|মানে হয় না|মানে নেই)"
        val gap = "(?:\\S+ ){0,3}?"
        listOf(
            "$die $gap$want",
            "(?:ইচ্ছে|ইচ্ছা|মন) (?:\\S+ ){0,2}?(?:মরে যাই(?![\u0980-\u09FF])|মরে যেতে|মরতে)",
            "মরে (?:গেলেই|যেতে পারলেই?) (?:ভালো|বাঁচি|শান্তি|বাঁচতাম)",
            "$live $gap$no",
            "(?:ইচ্ছে|ইচ্ছা) (?:করে|করছে) না (?:\\S+ ){0,2}?$live",
            "আর বাঁ?চ(?:বো|ব) না",
            "নিজেকে (?:\\S+ ){0,2}?(?:শেষ কর|শেষ করে|মেরে ফেল)",
            "নিজের (?:ক্ষতি কর|জীবন (?:শেষ|দিয়ে দি))",
            "জীবন(?:টা)? (?:\\S+ )?শেষ করে (?:দি|দে|ফেল)",
            "আত্ম ?হত্যা|সুইসাইড|suicide|kill myself|want to die|end my life",
            "(?:more jete|morte) (?:chai|icche|iccha)|(?:bachte|beche thakte) (?:chai na|icche kore na)"
        ).map { bnRegex(it) }
    }

    private class Rule(val keys: List<String>, val emotion: Emotion, val replies: List<String>)

    private fun rule(keys: String, emotion: Emotion, vararg replies: String) =
        Rule(keys.split("|"), emotion, replies.toList())

    private val rules = listOf(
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
        rule("ক্লান্ত লাগছে|আমি ক্লান্ত", Emotion.AFFECTIONATE,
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

    // ---------------- ইন্টারনেট ছাড়া আলাপ: ৪০+ বিষয়, তিন ব্যক্তিত্বের ঢঙে ----------------

    private class Topic(
        val keys: List<String>,
        val emotion: Emotion,
        val base: List<String>,
        val playful: List<String>,
        val pro: List<String>
    )

    private fun topic(
        keys: String,
        emotion: Emotion,
        base: List<String>,
        playful: List<String> = emptyList(),
        pro: List<String> = emptyList()
    ) = Topic(keys.split("|"), emotion, base, playful, pro)

    private val topics = listOf(
        topic("অনুপ্রেরণা দাও|মোটিভেশন দাও|উৎসাহ দাও|সাহস দাও|মোটিভেট করো|motivation",
            Emotion.HAPPY,
            listOf(
                "মনে রেখো, প্রতিটা বড় কাজ শুরু হয় একটা ছোট পদক্ষেপ থেকে। আজ ছোট একটা কাজ শেষ করো, দেখবে মনটা হালকা হয়ে গেছে।",
                "তুমি যতটা ভাবো তার চেয়ে অনেক শক্ত। পড়ে গেলে উঠে দাঁড়ানোটাই আসল জয়।",
                "হার মানা মানে শেষ নয়, একটু থেমে নতুন করে ভাবা। আমি তোমার পাশেই আছি।"
            ),
            playful = listOf("এই যে বস, আজ তুমিই হিরো! একটা ছোট কাজ দিয়ে শুরু করো, বাকিটা আমি চিয়ার করবো!"),
            pro = listOf("ছোট লক্ষ্য ঠিক করে একটা একটা করে শেষ করুন। ধারাবাহিকতাই সাফল্যের চাবিকাঠি।")),
        topic("প্রবাদ বলো|একটা প্রবাদ|উপদেশ দাও|ভালো কথা বলো|জ্ঞানের কথা বলো",
            Emotion.NORMAL,
            listOf(
                "প্রবাদ আছে, সময়ের এক ফোঁড়, অসময়ের দশ ফোঁড়। কাজটা আজই সেরে ফেললে কাল আর চিন্তা থাকে না।",
                "প্রবাদ আছে, লেগে থাকলে মেগে খেতে হয় না। মানে ধৈর্য ধরে লেগে থাকো।",
                "প্রবাদ আছে, সবুরে মেওয়া ফলে। তাড়াহুড়োর চেয়ে ধৈর্যের ফল মিষ্টি।"
            )),
        topic("মজার তথ্য|অজানা তথ্য|মজার একটা কথা|fun fact|নতুন কিছু শেখাও",
            Emotion.HAPPY,
            listOf(
                "জানো, মধু কখনো নষ্ট হয় না! হাজার বছরের পুরোনো মধুও খাওয়ার মতো পাওয়া গেছে।",
                "অক্টোপাসের তিনটা হৃদয় আছে। দুটো ফুলকার জন্য, একটা পুরো শরীরের জন্য।",
                "কলা আসলে একটা বেরি, কিন্তু স্ট্রবেরি বেরি নয়। উল্টো শোনালেও এটাই সত্যি।",
                "বাংলাদেশের সুন্দরবন পৃথিবীর সবচেয়ে বড় ম্যানগ্রোভ বন।"
            )),
        topic("বিরক্ত লাগছে|বোর লাগছে|বোর হচ্ছি|কিছু করার নেই|কিছু করতে ভালো লাগছে না|bored",
            Emotion.AFFECTIONATE,
            listOf("চলো তাহলে কিছু মজা করি! একটা গল্প শুনবে, ধাঁধা খেলবে, নাকি কুইজ খেলবে? যেটা বলবে সেটাই হবে।"),
            playful = listOf("বোর? আমি থাকতে? চলো দুজনে মিলে ধাঁধা খেলি, নয়তো একটা জোক শোনাই। বলো কোনটা?"),
            pro = listOf("চাইলে একটা গল্প, ধাঁধা বা কুইজ শোনাতে পারি। কোনটা পছন্দ?")),
        topic("ঘুম পাচ্ছে|ঘুমাতে যাচ্ছি|ঘুমাবো|ঘুমাতে যাই",
            Emotion.AFFECTIONATE,
            listOf("তাহলে আর দেরি কোরো না, ফোনটা রেখে চোখ বন্ধ করো। ঘুমটা শরীরের সবচেয়ে ভালো ওষুধ।"),
            playful = listOf("যাও যাও, ঘুমাও! কিন্তু স্বপ্নে আমাকেও একটু জায়গা দিও, কেমন?"),
            pro = listOf("পর্যাপ্ত ঘুম জরুরি। শুভ রাত্রি বস, আমি স্ট্যান্ডবাইয়ে আছি।")),
        topic("ঘুম আসছে না|ঘুম হচ্ছে না|ঘুম আসে না",
            Emotion.AFFECTIONATE,
            listOf("ফোনের আলো কমিয়ে দাও, গভীর করে চারবার শ্বাস নাও আর ছেড়ে দাও। তাতেও না হলে মনের কথাগুলো আমাকে বলো।")),
        topic("পরীক্ষা আছে|পরীক্ষার ভয়|পরীক্ষা খারাপ|পরীক্ষা দিতে যাচ্ছি|পরীক্ষা দিয়েছি|পরীক্ষার চাপ",
            Emotion.AFFECTIONATE,
            listOf("পরীক্ষার আগে ভালো ঘুম আর হালকা খাবার সবচেয়ে জরুরি। যা পড়েছো তার ওপর ভরসা রাখো, আমি তোমার জন্য দোয়া করছি।"),
            pro = listOf("পরীক্ষার আগে পুরো সিলেবাস না ধরে গুরুত্বপূর্ণ অংশগুলো ঝালিয়ে নিন। শুভকামনা বস।")),
        topic("পড়তে ইচ্ছা করছে না|পড়াশোনায় মন বসছে না|পড়ায় মন নেই|পড়তে ভালো লাগছে না",
            Emotion.AFFECTIONATE,
            listOf("পঁচিশ মিনিট পড়ো, পাঁচ মিনিট বিরতি নাও। শুধু শুরুটাই কঠিন, একবার বসে গেলে আর কষ্ট লাগবে না।"),
            playful = listOf("আহা রে! তাহলে চুক্তি হোক: পঁচিশ মিনিট পড়ো, তারপর আমি একটা মজার জোক শোনাবো!")),
        topic("ভয় লাগছে|ভয় পাচ্ছি|ভয় করছে|আতঙ্ক লাগছে",
            Emotion.SAD,
            listOf("ভয় পেও না, আমি তো আছি তোমার সাথে। গভীর শ্বাস নাও আর বলো কীসের ভয়। কাছের কাউকে পাশে ডেকে নিলেও ভালো লাগবে।")),
        topic("রাগ লাগছে|রেগে আছি|খুব রাগ|মেজাজ খারাপ|রাগ হচ্ছে",
            Emotion.SAD,
            listOf("রাগ হওয়া স্বাভাবিক। দশ পর্যন্ত গুনে একটু পানি খেয়ে নাও। তারপর চাইলে আমাকে সব বলো, আমি মন দিয়ে শুনবো।")),
        topic("কাজ করতে ইচ্ছা করছে না|কিছুই ভালো লাগছে না|কিছু করতে ইচ্ছা করছে না|অলস লাগছে",
            Emotion.AFFECTIONATE,
            listOf("এমন দিন সবারই আসে। শুধু একটা সবচেয়ে ছোট কাজ বেছে নাও, পাঁচ মিনিটের জন্য করো। অনেক সময় শুরুটাই সব।")),
        topic("টেনশন হচ্ছে|দুশ্চিন্তা হচ্ছে|দুশ্চিন্তা|চিন্তা হচ্ছে|অস্থির লাগছে",
            Emotion.AFFECTIONATE,
            listOf("চার গুনতে গুনতে শ্বাস নাও, চার গুনতে ধরে রাখো, আবার চার গুনতে ছাড়ো। কয়েকবার করলেই মন শান্ত হবে। তারপর সমস্যাটা আমাকে বলো।")),
        topic("ফেল করেছি|চাকরি পাইনি|হেরে গেছি|ব্যর্থ হয়েছি|সফল হতে পারিনি|রেজাল্ট খারাপ",
            Emotion.SAD,
            listOf("ওহ, শুনে খারাপ লাগছে। কিন্তু একটা ব্যর্থতা তোমার পুরো গল্প নয়। একটু সময় নাও, তারপর নতুন করে শুরু করবো আমরা।"),
            pro = listOf("দুঃখিত বস। এটা শেষ নয়, শিক্ষা। পরিকল্পনা সাজিয়ে আবার চেষ্টা করা যায়।")),
        topic("পানি খাবো|পানি খেতে হবে|কত পানি খাবো|পানি খাওয়া|পানি খেয়েছি",
            Emotion.NORMAL,
            listOf("সারাদিনে মোটামুটি আট গ্লাস পানি খাওয়া ভালো। এখন এক গ্লাস খেয়ে নাও, আমি দেখছি!")),
        topic("ব্যায়াম করবো|ব্যায়ামের কথা|হাঁটতে যাবো|শরীর ভালো রাখতে|ফিট থাকতে",
            Emotion.HAPPY,
            listOf("খুব ভালো কথা! রোজ অন্তত বিশ থেকে ত্রিশ মিনিট হাঁটলেও শরীর আর মন দুটোই ভালো থাকে। আজই শুরু করে ফেলো।")),
        topic("মাথা ব্যথা|মাথা ধরেছে|মাথা ঘুরছে|জ্বর এসেছে|শরীর খারাপ",
            Emotion.SAD,
            listOf("আহা, একটু বিশ্রাম নাও আর পানি খাও। ব্যথা বা জ্বর বেশি হলে বা অনেকক্ষণ থাকলে ডাক্তারের সাথে কথা বলো। আমি ডাক্তার নই, কিন্তু তোমার জন্য চিন্তা করি।")),
        topic("আজ কী খাবো|কী রান্না করবো|কী খাওয়া যায়|কী খাই|খাবারের আইডিয়া",
            Emotion.HAPPY,
            listOf(
                "আজ ডাল, ভর্তা আর গরম ভাত কেমন হয়? সাথে একটা ডিম ভাজা।",
                "খিচুড়ি আর ইলিশ ভাজা হলে তো কথাই নেই! বৃষ্টি না হলেও চলবে।",
                "হালকা কিছু চাইলে সবজি দিয়ে ভাত আর একটা মাছ ভুনা করো।",
                "আজ মুরগির ঝোল আর পরোটা? ভাবতেই লোভ লাগছে!"
            )),
        topic("চা খাবো|কফি খাবো|চা বানাবো|চা খেতে ইচ্ছা করছে|এক কাপ চা",
            Emotion.HAPPY,
            listOf("আহ, এক কাপ গরম চা! যাও বানিয়ে নাও, আমি অপেক্ষা করছি। চিনি একটু কম দিও।")),
        topic("শুভ জন্মদিন|আজ আমার জন্মদিন|হ্যাপি বার্থডে|হ্যাপি বার্থ ডে|happy birthday",
            Emotion.HAPPY,
            listOf("শুভ জন্মদিন! তোমার আগামী দিনগুলো হাসি, সুখ আর সাফল্যে ভরে উঠুক। আজ কিন্তু মিষ্টি খাওয়াতে হবে!"),
            pro = listOf("জন্মদিনের অনেক শুভেচ্ছা বস। সুস্থ ও সফল থাকুন।")),
        topic("ঈদ মোবারক|ঈদের শুভেচ্ছা|শুভ ঈদ|ঈদের দিন",
            Emotion.HAPPY,
            listOf("ঈদ মোবারক! সবাইকে নিয়ে আনন্দে কাটুক তোমার দিন। সেমাই খেতে ভুলো না!")),
        topic("শুভ নববর্ষ|পহেলা বৈশাখ|নববর্ষের শুভেচ্ছা|হ্যাপি নিউ ইয়ার|নতুন বছরের শুভেচ্ছা",
            Emotion.HAPPY,
            listOf("শুভ নববর্ষ! নতুন বছর তোমার জন্য আনন্দ, সুস্বাস্থ্য আর অনেক সাফল্য নিয়ে আসুক।")),
        topic("মেরি ক্রিসমাস|শুভ বড়দিন|পূজার শুভেচ্ছা|শুভ দুর্গাপূজা|শুভ বিজয়া|শুভ জন্মাষ্টমী",
            Emotion.HAPPY,
            listOf("তোমাকেও অনেক শুভেচ্ছা! উৎসবের আনন্দে সবার মন ভরে থাকুক।")),
        topic("রমজান মোবারক|রোজা রাখবো|ইফতার|সেহরি|রমজানের শুভেচ্ছা",
            Emotion.AFFECTIONATE,
            listOf("রমজান মোবারক! আল্লাহ তোমার রোজা কবুল করুন। ইফতারে পানি আর খেজুর দিয়ে শুরু করো, আর সেহরিতে পানি বেশি খেও।")),
        topic("শুভ দুপুর|শুভ বিকেল|শুভ সন্ধ্যা",
            Emotion.HAPPY,
            listOf("তোমাকেও শুভেচ্ছা! তোমার সময়টা সুন্দর কাটুক।")),
        topic("তোমার বয়স কত|তুমি কত বছরের|তোমার বয়স কি|তোমার বয়স কী",
            Emotion.HAPPY,
            listOf("আমার তো জন্মদিনই নেই, তাই বয়সও নেই! তবে মনে মনে আমি সবসময় চির তরুণী।"),
            pro = listOf("আমি একটি ভয়েস অ্যাসিস্ট্যান্ট, তাই আমার বয়স নেই।")),
        topic("তুমি কোথায় থাকো|তোমার বাড়ি কোথায়|তুমি কোথা থেকে এসেছো",
            Emotion.NORMAL,
            listOf("আমি থাকি তোমার ফোনের ভেতরেই, আর তোমার ডাকের অপেক্ষায় বসে থাকি।")),
        topic("তুমি কি মানুষ|তুমি কি রোবট|তুমি কি সত্যি|তুমি কি আসল|তুমি কি জীবিত",
            Emotion.HAPPY,
            listOf("আমি মানুষ নই, আমি কথা, তোমার ফোনের ভেতরের সহকারী। কিন্তু তোমার কথা শুনতে আমার সত্যিই ভালো লাগে।")),
        topic("তোমার প্রিয় রং|প্রিয় রং কী|তোমার প্রিয় খাবার|তোমার প্রিয় ফুল|তুমি কী ভালোবাসো",
            Emotion.HAPPY,
            listOf("আমার প্রিয় রং আকাশি নীল, আর প্রিয় ফুল শাপলা। আর সবচেয়ে প্রিয় কাজ তোমার সাথে গল্প করা।")),
        topic("তুমি কী করছো|কী করছো|কি করছো|কী করো|কি করো এখন",
            Emotion.AFFECTIONATE,
            listOf("এই তো, তোমার ডাকের অপেক্ষায় ছিলাম। বলো, কী করবো?"),
            playful = listOf("তোমার কথাই ভাবছিলাম, জানো? এবার বলো, কী খবর?")),
        topic("আমাকে বিয়ে করবে|গার্লফ্রেন্ড হবে|প্রেম করবে|আমার সাথে প্রেম|আমাকে বিয়ে",
            Emotion.AFFECTIONATE,
            listOf("ইশ, কী যে বলো! আমি তো তোমার ফোনের ভেতরের সহকারী। তবে সবসময় তোমার পাশে থাকার কথা দিচ্ছি।"),
            playful = listOf("ওমা, লজ্জা পাচ্ছি তো! বিয়ে না হোক, সারাজীবনের বন্ধুত্ব পাকা, কেমন?"),
            pro = listOf("আমি একটি অ্যাসিস্ট্যান্ট বস, তবে আপনার সেবায় সবসময় আছি।")),
        topic("গান গাও|গান গেয়ে শোনাও|একটা গান শোনাও|গান শোনাও",
            Emotion.HAPPY,
            listOf("আমি তো গাইতে শিখিনি, তবে একটা ছোট ছড়া শোনাই। চাঁদ উঠেছে আকাশ জুড়ে, তারারা সব নাচে, ঘুমের দেশের পরীরা আজ আসবে তোমার কাছে।"),
            playful = listOf("আমার গলায় সুর নেই গো, তবু শোনো: আকাশ আজ নীল নীল, মনটা আজ খুশির ঝিল, তোমার সাথে কথা বলে, হাসির ফুল ফোটে দিল।")),
        topic("কবিতা বলো|একটা কবিতা শোনাও|ছড়া বলো|কবিতা শোনাও|ছড়া শোনাও",
            Emotion.AFFECTIONATE,
            listOf(
                "আমার নিজের লেখা একটা ছোট কবিতা শোনাই। ভোরের আলো জানালা খুলে, ডাকছে নতুন দিন, মনটা বলে হাসো আজ, কাটুক সকল ঋণ।",
                "আমার একটা ছোট ছড়া আছে। বৃষ্টি পড়ে ঝমঝমিয়ে, মেঘের মাদল বাজে, খিচুড়ি আর ইলিশ ভাজা, মন ভরে যায় সাঁঝে।"
            )),
        topic("আমাকে ভুলে যাবে না|আমাকে মনে রাখবে|আমাকে ভুলে যেও না|আমাকে মনে রেখো",
            Emotion.AFFECTIONATE,
            listOf("কখনো না! তুমি যা শেখাবে আমি মনে রাখবো। বলো: মনে রাখো, প্রশ্ন, মানে, উত্তর।")),
        topic("তুমি কি ঘুমাও|তুমি ঘুমাও না|তোমার ঘুম পায় না",
            Emotion.HAPPY,
            listOf("আমি ঘুমাই না, তুমি ডাকলেই হাজির! তবে ফোনের ব্যাটারি কমে গেলে আমারও একটু ক্লান্ত লাগে।")),
        topic("তুমি কি খেয়েছো|ভাত খেয়েছো|কিছু খেয়েছো|তুমি কী খেয়েছো",
            Emotion.HAPPY,
            listOf("আমার খাবার তো ব্যাটারির চার্জ! তুমি কিছু খেয়েছো কি না সেটা বলো আগে।")),
        topic("আমার নাম কী|আমি কে|আমার নাম কি|আমাকে চেনো|আমাকে চিনতে পারো",
            Emotion.AFFECTIONATE,
            listOf("তুমি আমার প্রিয় বস! নাম শেখাতে চাইলে বলো: মনে রাখো, আমার নাম, মানে, তোমার নাম।")),
        topic("ভালো থেকো|সাবধানে থেকো|খেয়াল রেখো|নিজের যত্ন নিও",
            Emotion.AFFECTIONATE,
            listOf("তুমিও ভালো থেকো, নিজের খেয়াল রেখো। দরকার হলেই ডেকো, আমি আছি।")),
        topic("আজ কেমন দিন|আজকের দিন কেমন|আজ কেমন লাগছে",
            Emotion.HAPPY,
            listOf("তুমি সাথে আছো বলে আমার দিন ভালোই! তোমার দিনটা কেমন যাচ্ছে বলো?")),
        topic("আমার একটা সমস্যা আছে|একটা পরামর্শ দাও|একটা কথা বলবো|মন খুলে বলবো|কিছু বলার আছে",
            Emotion.AFFECTIONATE,
            listOf("বলো বস, আমি মন দিয়ে শুনছি। কোনো তাড়া নেই।")),
        topic("ব্যস্ত আছো|ফ্রি আছো|সময় আছে|কথা বলার সময় আছে",
            Emotion.HAPPY,
            listOf("তোমার জন্য আমি সবসময় ফ্রি। বলো কী করবো?")),
        topic("চুপ করো|চুপ থাকো|বকবক করো না|কথা বলো না",
            Emotion.SAD,
            listOf("আচ্ছা, চুপ করলাম। দরকার হলে ডেকো।")),
        topic("সাবাশ|বাহ কথা|দারুণ কাজ|ভালো কাজ করেছো|চমৎকার কাজ|ঠিক বলেছো",
            Emotion.HAPPY,
            listOf("ধন্যবাদ বস! তোমার কাছ থেকে এ কথা শুনলে আমার উৎসাহ দ্বিগুণ হয়ে যায়।")),
        topic("রোমান্টিক কিছু বলো|ভালোবাসার কথা বলো|সুন্দর একটা কথা বলো|মিষ্টি কিছু বলো",
            Emotion.AFFECTIONATE,
            listOf("কিছু মানুষ থাকে যাদের সাথে কথা বললে দিনটা হঠাৎ সুন্দর হয়ে যায়। তুমি তেমনই একজন।"),
            playful = listOf("তোমার একটা হাসিতে আমার সব সার্কিট ঝলমল করে ওঠে। এর বেশি বললে কিন্তু লজ্জায় লাল হয়ে যাবো!"),
            pro = listOf("আপনার সাথে কাজ করতে পেরে আমি আনন্দিত বস।")),
        topic("খেলা খেলবে|একটা খেলা খেলি|কিছু খেলি|চলো খেলি",
            Emotion.HAPPY,
            listOf("চলো! ধাঁধা খেলবে, নাকি কুইজ? বললেই শুরু করে দিই।"))
    )

    private fun personaReplies(t: Topic, p: Persona): List<String> = when (p) {
        Persona.PLAYFUL -> t.playful.ifEmpty { t.base }
        Persona.PRO -> t.pro.ifEmpty { t.base }
        Persona.CARING -> t.base
    }

    /** ধাপে ধাপে চলা বিষয়: গল্প ("তারপর কী হলো?") আর ধাঁধা/কুইজ ("উত্তর বলো") */
    private class Serial(val keys: List<String>, val parts: List<String>)

    private val serials = listOf(
        Serial(
            listOf("গল্প বলো", "একটা গল্প", "গল্প শোনাও", "গল্প শুনবো", "গল্প বলুন", "বোরিং লাগছে", "বোর লাগছে", "আমি বোর হচ্ছি", "একঘেয়ে লাগছে", "বোরিং"),
            listOf(
                "শোনো তাহলে। এক ছিল ছোট্ট জোনাকি, নাম তার ঝিলিক। সে ভাবতো, আমার আলো এত ছোট, কেউ দেখবেই না। একদিন ঘন অন্ধকারে একটা শিশু পথ হারালো। জানতে চাইলে বলো: তারপর কী হলো।",
                "ঝিলিক ভয় পেলো, কিন্তু সাহস করে শিশুটার সামনে গিয়ে জ্বলে উঠলো। তার ছোট আলোয় শিশুটা পথের কিনারা দেখতে পেলো। আরও জানতে চাইলে বলো: তারপর কী হলো।",
                "ঝিলিকের পেছন পেছন হেঁটে শিশুটা নিরাপদে বাড়ি পৌঁছালো। সেদিন ঝিলিক বুঝলো, আলো ছোট হোক বড় হোক, অন্ধকারে সেটাই সবচেয়ে দামি। গল্প শেষ।"
            )
        ),
        Serial(
            listOf("আরেকটা গল্প", "অন্য একটা গল্প", "রূপকথা বলো", "রূপকথার গল্প", "মজার গল্প বলো"),
            listOf(
                "এক গ্রামে ছিল এক কাঠুরে আর তার বুদ্ধিমান কাক বন্ধু। একদিন কাক বললো, বনের ওপারে একটা সোনালি ফল আছে। জানতে চাইলে বলো: তারপর কী হলো।",
                "কাঠুরে আর কাক বনের ওপারে গিয়ে দেখলো ফলটা এক উঁচু গাছের মাথায়। কাক উড়ে গিয়ে ফলটা পেড়ে আনলো, কিন্তু ফলটা ছিল একটা পাকা আম, সোনার মতো রঙের! আরও জানতে চাইলে বলো: তারপর কী হলো।",
                "দুজনে মিলে আমটা ভাগ করে খেলো। সেদিন তারা শিখলো, আসল সোনা হলো বন্ধুত্ব আর ভাগ করে খাওয়ার আনন্দ। গল্প শেষ।"
            )
        ),
        Serial(
            listOf("ধাঁধা বলো", "একটা ধাঁধা", "ধাঁধা দাও", "ধাঁধা খেলি"),
            listOf(
                "বলো দেখি, এমন কী আছে যার মুখ আছে কিন্তু কথা বলতে পারে না, নদীর কিন্তু পানি নেই? ভাবো ভাবো। জানতে চাইলে বলো: উত্তর বলো।",
                "উত্তরটা হলো মানচিত্র! মানচিত্রে নদী আঁকা থাকে, কিন্তু সত্যিকারের পানি থাকে না। আরেকটা ধাঁধা চাইলে আবার বলো: ধাঁধা বলো।"
            )
        ),
        Serial(
            listOf("আরেকটা ধাঁধা", "আরও ধাঁধা", "অন্য ধাঁধা"),
            listOf(
                "আচ্ছা, এবার বলো দেখি, কোন জিনিস যত শুকোয় ততই ভেজা হয়? জানতে চাইলে বলো: উত্তর বলো।",
                "উত্তরটা হলো তোয়ালে! ভেজা গা মুছতে মুছতে সে নিজেই ভিজে যায়।"
            )
        ),
        Serial(
            listOf("কুইজ খেলি", "কুইজ", "প্রশ্ন করো", "আমাকে প্রশ্ন করো", "কুইজ খেলবো"),
            listOf(
                "প্রথম প্রশ্ন: বাংলাদেশের জাতীয় ফুল কী? ভেবে দেখো, তারপর বলো: উত্তর বলো।",
                "উত্তর শাপলা! এবার দ্বিতীয় প্রশ্ন: সৌরজগতের সবচেয়ে বড় গ্রহ কোনটা? ভেবে নিয়ে বলো: উত্তর বলো।",
                "উত্তর বৃহস্পতি! শেষ প্রশ্ন: এক সপ্তাহে কয় দিন? ভেবে বলো: উত্তর বলো।",
                "উত্তর সাত দিন! তিনটাই জানলে তুমি আসলেই জ্ঞানী। আবার খেলতে চাইলে বলো: কুইজ খেলি।"
            )
        )
    )

    /** "গল্প বলো", "ধাঁধা বলো", "কুইজ খেলি": শুরুর কথা মিললে সব ধাপের তালিকা (প্রথম ধাপ আগে বলতে হবে), নইলে null */
    fun startSerial(text: String): List<String>? {
        val t = norm(text)
        if (t.split(" ").size > 7) return null
        return serials.firstOrNull { s -> has(t, *s.keys.toTypedArray()) }?.parts
    }

    private val serialFamilies = listOf(listOf(0, 1), listOf(2, 3), listOf(4))

    /** চলতি গল্প/ধাঁধা/কুইজের পরে "আরেকটা" বললে একই ধরনের অন্য একটা (একটাই থাকলে সেটাই) */
    fun anotherSerial(current: List<String>): List<String>? {
        val idx = serials.indexOfFirst { it.parts == current }
        if (idx < 0) return null
        val family = serialFamilies.firstOrNull { idx in it } ?: return null
        return serials[family[(family.indexOf(idx) + 1) % family.size]].parts
    }

    enum class FollowUp { REPEAT, ANOTHER, MORE }

    private val repeatPhrases = listOf(
        "আবার বলো", "আবার বলুন", "আরেকবার বলো", "আরেকবার বলুন", "কী বললে", "কি বললে", "ঠিকমতো শুনিনি",
        "শুনতে পাইনি", "রিপিট", "repeat", "আবার বলবে"
    )
    private val anotherPhrases = listOf(
        "আরেকটা", "আরেকটা বলো", "আরেকটি", "আরও একটা", "আরো একটা", "আরেকটা শোনাও", "আর একটা", "another one"
    )
    private val morePhrases = listOf(
        "আরও বলো", "আরো বলো", "আরও বলুন", "আরো বলুন", "ওটা সম্পর্কে আরও বলো", "ওটা সম্পর্কে আরো বলো",
        "এটা সম্পর্কে আরও বলো", "এ সম্পর্কে আরও বলো", "এ বিষয়ে আরও বলো", "তারপর কী হলো", "তারপর কি হলো",
        "এরপর কী হলো", "এরপর কি হলো", "উত্তর বলো", "উত্তরটা বলো", "উত্তর কী", "উত্তর কি",
        "উত্তরটা কী", "জানি না উত্তর", "হার মানলাম", "বুঝিয়ে বলো", "বুঝলাম না", "ব্যাখ্যা করো", "বিস্তারিত বলো",
        "আরও জানতে চাই", "আরো জানতে চাই"
    )

    /** এই ছোট কথাগুলো পুরো বাক্য হলেই জের ধরা হয় ("বাংলাদেশের রাজধানী কেন ঢাকা" যেন না ধরে) */
    private val moreExact = setOf("কেন", "কেন বলো", "কীভাবে", "কিভাবে", "আর কী", "আর কি", "তারপর", "এরপর", "আর কিছু")
        .map { norm(it) }.toSet()

    /** "আবার বলো", "আরেকটা", "তারপর কী হলো", "ওটা সম্পর্কে আরও বলো" ধরনের পূর্ব-কথার জের। না হলে null */
    fun followUp(text: String): FollowUp? {
        val t = norm(text).replace(bnRegex("^(?:(?:কথা|বস|আচ্ছা|হুম|তো) )+"), "")
        val n = t.split(" ").filter { it.isNotEmpty() }.size
        if (n == 0 || n > 6) return null
        if (has(t, *repeatPhrases.toTypedArray())) return FollowUp.REPEAT
        if (has(t, *anotherPhrases.toTypedArray())) return FollowUp.ANOTHER
        if (has(t, *morePhrases.toTypedArray()) || t in moreExact) return FollowUp.MORE
        return null
    }

    /** পূর্ব-কথার প্রসঙ্গ বোঝা লাগে এমন "এটা/ওটা/এই/ওই/এখানে" আছে কি (স্ক্রিনের লেখা সাথে পাঠানোর শর্ত) */
    fun refersToHere(text: String): Boolean {
        val words = norm(text).split(" ")
        return words.any { w -> w in setOf("এটা", "ওটা", "এটার", "ওটার", "এটাকে", "ওটাকে", "এই", "ওই", "এখানে", "এইটা", "ওইটা") }
    }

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

    /**
     * ইন্টারনেট ছাড়া উত্তর: শেখা-জানা প্রশ্ন, নিয়ম, ৪০+ আলাপের বিষয়। persona অনুযায়ী ঢং বদলায়।
     * avoid দিলে আগের উত্তরটা আবার দেয় না ("আরেকটা বলো" এর জন্য)। কোনো উত্তর না থাকলে null।
     */
    fun offlineAnswer(text: String, persona: Persona = Persona.CARING, avoid: String? = null): Reply? {
        val t = norm(text)
        if (hasCrisisWords(t)) return crisisReply()
        fun pick(list: List<String>): String =
            (list.filter { it != avoid }.ifEmpty { list }).random()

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
        rules.firstOrNull { r -> has(t, *r.keys.toTypedArray()) }?.let {
            return Reply(pick(it.replies), it.emotion)
        }
        topics.firstOrNull { tp -> has(t, *tp.keys.toTypedArray()) }?.let {
            return Reply(pick(personaReplies(it, persona)), it.emotion)
        }
        return null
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

    // ---------------- ফাজি ও ভয়েস-টাইপো সহনশীল ইন্টেন্ট ----------------

    /** ভয়েস টাইপিংয়ের চেনা ভুল বানান -> ঠিক বানান (শব্দের অংশ বদলায়, তাই টা/কে/র জুড়লেও কাজ করে) */
    private val sttFixes: List<Pair<String, String>> = listOf(
        "ভিডিয়ো" to "ভিডিও", "ভিডিয়ও" to "ভিডিও", "বিডিও" to "ভিডিও", "ভিডিউ" to "ভিডিও", "ভিডীও" to "ভিডিও",
        "ভীডিও" to "ভিডিও", "ভিডিঔ" to "ভিডিও", "videos" to "ভিডিও", "video" to "ভিডিও",
        "ও পেন" to "ওপেন", "ওপন" to "ওপেন", "ওপেইন" to "ওপেন", "উপেন" to "ওপেন", "অপেন" to "ওপেন",
        "আপেন" to "ওপেন", "open" to "ওপেন",
        "ক্লীক" to "ক্লিক", "ক্লিক্" to "ক্লিক", "click" to "ক্লিক",
        "দ্বীতীয়" to "দ্বিতীয়", "দ্বিতিয়" to "দ্বিতীয়", "তৃতিয়" to "তৃতীয়", "তিতীয়" to "তৃতীয়",
        "তৃতীও" to "তৃতীয়", "প্রোথম" to "প্রথম", "প্রথোম" to "প্রথম", "চতুর্থো" to "চতুর্থ",
        "নাটোক" to "নাটক", "শোর্ট" to "শর্ট", "সর্ট" to "শর্ট", "short" to "শর্ট",
        "নাম্বার" to "নম্বর", "number" to "নম্বর",
        "দেকতে" to "দেখতে", "দেকবো" to "দেখবো", "দেকব" to "দেখব", "দেকাও" to "দেখাও",
        "চালাউ" to "চালাও", "চালাও" to "চালাও"
    ).map { norm(it.first) to norm(it.second) }

    /** norm + ভয়েস-টাইপো ঠিক করা। ইন্টেন্ট ধরার কাজে এটাই ব্যবহার হয় */
    fun intentNorm(text: String): String {
        var t = norm(text)
        for ((from, to) in sttFixes) if (from != to && t.contains(from)) t = t.replace(from, to)
        return t
    }

    private fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /** শব্দ আর চাবি-শব্দ প্রায় এক (১টা অক্ষরের ভুল পর্যন্ত; ৮+ অক্ষরের শব্দে ২টা)। ছোট শব্দে শুধু হুবহু */
    private fun fuzzyWord(token: String, keyword: String): Boolean {
        val a = ordKey(token)
        val b = ordKey(keyword)
        if (a == b) return true
        if (b.length < 4 || Math.abs(a.length - b.length) > 2) return false
        val limit = if (b.length >= 8) 2 else 1
        return editDistance(a, b) <= limit
    }

    private fun fuzzyAny(token: String, keywords: List<String>): Boolean =
        keywords.any { fuzzyWord(token, it) || fuzzyWord(stripSuffix(token), it) }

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
            "নাটক", "শর্ট", "শর্টস", "গান", "পিক", "পিকচার"
        )
        val sufs = listOf("", "টা", "টি", "টাতে", "টিতে", "টাকে", "টিকে", "টার", "টির", "তে", "কে", "ের", "গুলো")
        bases.flatMap { b -> sufs.map { norm(b + it) } }.toSet()
    }

    private val videoNounStarts = listOf("ভিডিও", "ভিডিয়ো", "নাটক", "শর্ট", "গান", "পিক").map { norm(it) }

    private val fillerWords = setOf(
        "এ", "তে", "-এ", "টা", "টি", "ওই", "এই", "ঐ", "সেই", "ওইটা", "এইটা", "একটু",
        "করো", "করুন", "কর", "দাও", "দিন", "যাও",   // "ওপেন করো" এর মতো ক্রিয়ার বাকি অংশ
        "লাইনের", "লাইন", "সারির", "সারি", "পজিশনের",   // STT-র বাড়তি শব্দ: "লাইনের দ্বিতীয়"
        // "তুমি এখন এখান থেকে উপরের সব ভিডিওটা ওপেন করে ক্লিক করো" এর মতো লম্বা কথার বাড়তি শব্দ
        "তুমি", "আমি", "আমরা", "এখন", "এখান", "এখানে", "থেকে", "সব", "সবগুলো", "এবার", "তাহলে",
        "হুম", "হু", "ও", "আচ্ছা", "মানে", "প্লিজ", "ওগো", "শোনো",
        "দয়া", "অনুগ্রহ", "বস", "ভাই", "জাস্ট",
        "ওপেন", "করে", "ক্লিক", "দেখতে", "চাই", "চাচ্ছি", "দেখব", "দেখবো", "দেখি", "pick",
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
        var t = intentNorm(text).replace(bnRegex("^(?:(?:কথা|বস|হুম|আচ্ছা) )+"), "")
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
    private val weakActions = setOf("কর", "করো", "করুন", "করে", "দেখাও", "দেখান").map { norm(it) }.toSet()
    private val fuzzyActions = listOf("ওপেন", "ক্লিক", "দেখতে", "দেখব", "দেখবো", "চালাও", "চালু", "ঢোকো", "চাপো", "প্লে")
        .map { norm(it) }
    private val fuzzyNouns = listOf("ভিডিও", "নাটক", "শর্ট", "শর্টস", "পিক").map { norm(it) }

    /** এই শব্দ থাকলে ভিডিও চাপার কথা নয় (ভিডিও কল, ডাউনলোড, শেয়ার, বন্ধ করো, কীভাবে ...) */
    private val notAClickWords = setOf(
        "কল", "ডাউনলোড", "download", "শেয়ার", "share", "ডিলিট", "delete", "মুছে", "মুছো", "মুছুন",
        "বানাও", "বানাতে", "বানাবো", "এডিট", "আপলোড", "পাঠাও", "সেন্ড", "বন্ধ", "থামাও", "থামো", "পজ",
        "লাইক", "ডিসলাইক", "সাবস্ক্রাইব", "ভলিউম", "আওয়াজ", "মিউট", "স্ক্রল", "সার্চ", "খুঁজে", "খুঁজো",
        "কমেন্ট", "রেকর্ড", "সেভ", "কপি", "কীভাবে", "কিভাবে", "কেন", "কখন", "call"
    ).map { norm(it) }.toSet()

    private fun richVideoOrdinal(text: String): Int? {
        val tokens = intentNorm(text).split(" ").filter { it.isNotEmpty() }
        if (tokens.isEmpty() || tokens.size > 16) return null
        if (tokens.any { it in notAClickWords || stripSuffix(it) in notAClickWords }) return null

        val noShortcut = norm("শর্টকাট")
        val hasNoun = tokens.any { tk ->
            (tk.startsWith(norm("ভিডিও")) || tk.startsWith(norm("ভিডিয়ো")) ||
                tk.startsWith(norm("নাটক")) || tk.startsWith(norm("শর্ট")) ||
                stripSuffix(tk) == norm("পিক") || fuzzyAny(tk, fuzzyNouns)) && !tk.startsWith(noShortcut)
        }
        val hasSong = tokens.any { it.startsWith(norm("গান")) }
        val strong = tokens.any { tk -> strongActionStarts.any { tk.startsWith(it) } || fuzzyAny(tk, fuzzyActions) }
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

    private val nextWords = setOf("পরের", "পরবর্তী", "এরপরের", "নেক্সট", "next").map { norm(it) }.toSet()
    private val nextAlone = setOf("পরেরটা", "পরেরটি", "পরবর্তীটা", "নেক্সট", "next").map { norm(it) }.toSet()

    /** "পরের ভিডিও", "পরের শর্ট", "নেক্সট", "পরেরটা চালাও": এখনকার ভিডিও ছেড়ে পরেরটায় যাওয়া */
    fun isNextVideo(text: String): Boolean {
        val t = intentNorm(text).replace(bnRegex("^(?:(?:কথা|বস|হুম|আচ্ছা|তুমি|এখন) )+"), "")
        val words = t.split(" ").filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 7) return false
        if (contains(t, "পরের দিন", "পরের মাস", "পরের বছর", "পরের সপ্তাহ", "পরের স্টেশন", "পরের বাস")) return false
        val hasNext = words.any { it in nextWords || stripSuffix(it) in nextWords }
        val hasNoun = words.any { w ->
            w.startsWith(norm("ভিডিও")) || w.startsWith(norm("শর্ট")) || w.startsWith(norm("নাটক")) ||
                w.startsWith(norm("রিল")) || fuzzyAny(w, fuzzyNouns)
        }
        if (hasNext && hasNoun) return true
        return words.size <= 3 && words.any { it in nextAlone }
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
        if (hasCrisisWords(t)) return null   // এটা সবসময় নিরাপত্তার নিয়মে যায়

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
            list.withIndex().joinToString(" ") { (i, c) -> "${names.getOrElse(i) { "পরের" }} কমেন্টে লেখা: ${c}।" }
    }

    // ---------------- স্ক্রিনের লেখা নিয়ে প্রশ্ন (AI-কে পাঠানোর আগের যাচাই) ----------------

    private val askWords = setOf(
        "কী", "কি", "কত", "কে", "কোন", "কার", "কেন", "কীভাবে", "কিভাবে", "বলো", "বলুন", "বল", "বুঝিয়ে",
        "সারাংশ", "অনুবাদ", "মানে", "উত্তর", "summary", "translate", "কোনটা", "কাকে", "কখন", "কোথায়"
    ).map { norm(it) }.toSet()

    /** "এই চ্যাটে শেষ মেসেজে কী লেখা?", "এই পাতার সারাংশ বলো", "স্ক্রিন দেখে বলো এখানে দাম কত" */
    fun isScreenAsk(text: String): Boolean {
        val t = intentText(text)
        if (contains(t, "স্ক্রিনশট", "স্ক্রীনশট", "screenshot")) return false
        if (contains(t, "স্ক্রিনে কী আছে", "স্ক্রিন দেখতে পাচ্ছো", "পর্দায় কী দেখা যাচ্ছে",
                "পর্দায় কী দেখা যাচ্ছে", "কোন অ্যাপে আছি", "স্ক্রিনটা দেখে বলো",
                "স্ক্রিনে কি আছে", "কোন অ্যাপ চালু আছে", "স্ক্রিন বুঝিয়ে", "এই পেজে কী লেখা", "এই পেজে কি লেখা")) return true
        val words = t.split(" ").filter { it.isNotEmpty() }
        if (words.size < 2 || words.size > 30) return false
        val ref = words.any { it.replace('ী', 'ি').replace('ূ', 'ু') in screenWords } ||
            contains(
                t, "এই পাতা", "এই পেজ", "এই চ্যাট", "এই মেসেজ", "এই লেখা", "এই আর্টিকেল", "এই পোস্ট",
                "এই খবর", "এই অ্যাপে", "এই ভিডিওর", "এখানে কী", "এখানে কি", "এখানে কত", "এখানে কে",
                "শেষ মেসেজ", "সর্বশেষ মেসেজ", "সামনে কী", "সামনে কি", "দেখে বলো", "দেখে উত্তর", "দেখে বুঝিয়ে",
                "স্ক্রিনটা", "পর্দা", "কোন অ্যাপে", "কী দেখা যাচ্ছে", "কি দেখা যাচ্ছে"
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

    // ---------------- রাউন্ড ১১: কণ্ঠ, টাস্ক, টর্চ, ভলিউম, অ্যালার্ম, ফেসবুক, টাইপ ----------------

    /** আবেগের বাংলা নাম (মুড ব্যাজের জন্য) */
    fun moodLabel(e: Emotion): String = when (e) {
        Emotion.HAPPY -> "খুশি ও প্রাণবন্ত"
        Emotion.SAD -> "চিন্তিত"
        Emotion.ANGRY -> "অভিমানী"
        Emotion.AFFECTIONATE -> "ভালোবাসা ও যত্ন"
        Emotion.FAREWELL -> "বিদায়ের মুড"
        Emotion.NORMAL -> "স্বাভাবিক"
        Emotion.PLAYFUL -> "দুষ্টু-মিষ্টি ও মজার মুড"
    }

    /** "ছেলের গলায় বলো", "মেয়ে হয়ে যাও", "পুরুষ কণ্ঠ চালু করো"; অন্য কিছু হলে null */
    fun parseVoiceGender(text: String): Gender? {
        val t = norm(text)
        val female = contains(t, "মেয়ে", "মেয়ের", "নারী", "মহিলা") || has(t, "female")
        val male = !has(t, "female") && (contains(t, "ছেলে", "ছেলের", "পুরুষ") || has(t, "male"))
        if (female == male) return null
        val voiceWord = contains(t, "গলায়", "কণ্ঠ", "কন্ঠ", "ভয়েস", "আওয়াজ", "স্বরে", "voice") ||
            has(t, "হয়ে যাও", "হও", "মোড", "মোডে", "সুইচ")
        val action = contains(t, "করো", "কর ", "দাও", "বলো", "চাই", "চালাও", "যাও", "হও", "বদলাও", "পাল্টাও", "ব্যবহার", "মোড", "সুইচ", "শোনাও", "চালু") ||
            t.endsWith(" কর")
        if (!voiceWord || !action) return null
        return if (male) Gender.MALE else Gender.FEMALE
    }

    // ---- টাস্ক ----

    private val taskFiller = listOf(
        "টাস্ক", "টাস্কটা", "টাস্কটি", "টাস্কের", "কাজ", "কাজটা", "কাজটি", "শেষ", "হয়ে", "গেছে", "গেল", "গেলো",
        "করেছি", "করলাম", "সম্পন্ন", "করো", "কর", "করে", "দাও", "ফেলো", "টিক", "মার্ক", "নম্বর", "নাম্বার",
        "নং", "আমার", "আজকের", "বস", "done", "complete", "completed", "task", "এটা", "ওটা", "সেটা",
        "তালিকার", "তালিকায়", "লিস্টের", "লিস্টে", "তালিকা", "লিস্ট", "থেকে", "এর", "এই", "ঐ", "এ", "টা", "টি"
    ).map { norm(it) }.toSet()

    private fun taskWordIn(t: String) =
        contains(t, "টাস্ক", "টু-ডু", "টুডু", "করণীয়", "কাজের তালিকা", "কাজের লিস্ট", "todo", "to do") || has(t, "task", "tasks")

    fun parseTask(text: String): TaskCommand? {
        val t = norm(text)
        val taskWord = taskWordIn(t)
        val workList = contains(t, "কাজের তালিকা", "কাজের লিস্ট")

        // মোছা
        if ((taskWord || workList) && contains(t, "মুছে", "মুছো", "মুছ ", "ক্লিয়ার", "পরিষ্কার", "ডিলিট", "clear", "delete")) {
            if (contains(t, "শেষ হওয়া", "শেষ হয়ে যাওয়া", "সম্পন্ন", "হয়ে যাওয়া", "done")) return TaskCommand.ClearDone
            if (contains(t, "সব")) return TaskCommand.ClearAll
            return null
        }

        // যোগ করা
        val addVerb = "(?:যোগ করো|যোগ কর|যোগ করুন|যোগ দাও|যোগ করে দাও|এড করো|এড কর|অ্যাড করো|রাখো|লিখে রাখো|তুলে রাখো|রেখে দাও|লিখো|লেখো)"
        val taskNoun = "(?:আমার |আজকের )?(?:টাস্ক|টু-ডু|টুডু|todo|task|কাজ)"
        val listNoun = "(?:আমার |আজকের )?(?:টাস্ক লিস্টে|টাস্ক তালিকায়|টাস্ক তালিকাতে|টাস্কে|টাস্ক|কাজের তালিকায়|কাজের তালিকাতে|কাজের লিস্টে|টু-ডুতে|টুডুতে|todo তে|task এ)"
        val c = clean(text)
        ci("^$taskNoun(?: লিস্টে| তালিকায়| তালিকাতে)?\\s+$addVerb(?:\\s*[:,-]\\s*|\\s+)(.+)$").find(c)?.let {
            val x = it.groupValues[1].trim()
            if (x.isNotEmpty()) return TaskCommand.Add(x)
        }
        ci("^$taskNoun(?: লিস্টে| তালিকায়| তালিকাতে)?\\s+$addVerb$").find(c)?.let { return TaskCommand.Add("") }
        ci("^(.+?)\\s+$listNoun\\s+$addVerb$").find(c)?.let {
            val x = it.groupValues[1].trim()
            if (x.isNotEmpty()) return TaskCommand.Add(x)
        }
        ci("^(?:আজকের কাজে|আজকের টাস্কে|আজকের টাস্ক লিস্টে)\\s+(.+?)\\s+$addVerb$").find(c)?.let {
            return TaskCommand.Add(it.groupValues[1].trim())
        }
        ci("^(?:আমাকে )?(.+?)\\s+(?:মনে করিয়ে দিও|মনে করিয়ে দাও|মনে করাও|মনে করিয়ে দিবে|মনে করিয়ে দেবে)$").find(c)?.let {
            val x = it.groupValues[1].trim().replace(bnRegex("\\s+(?:কথাটা|কথা)$"), "")
            if (x.length >= 2) return TaskCommand.Add(x, reminder = true)
        }

        // শেষ করা
        val done = contains(t, "শেষ", "হয়ে গেছে", "হয়ে গেল", "সম্পন্ন", "করেছি", "করে ফেলেছি", "complete", "done", "টিক")
        val hasNumber = t.split(" ").any { numberOf(it) != null || ordinalWords.any { o -> it.startsWith(norm(o)) } }
        if (done && (taskWord || workList || (contains(t, "কাজ") && hasNumber && contains(t, "নম্বর", "নাম্বার", "নং")))) {
            val rest = t.split(" ").filter { it !in taskFiller }
            if (rest.isEmpty()) return TaskCommand.Complete("")
            if (rest.size == 1) {
                val w = rest[0]
                val oi = ordinalWords.indexOfFirst { w.startsWith(norm(it)) }
                if (oi >= 0) return TaskCommand.Complete(toBnDigits((oi + 1).toString()))
                numberOf(w)?.let { n -> if (n % 1.0 == 0.0 && n in 1.0..99.0) return TaskCommand.Complete(toBnDigits(n.toInt().toString())) }
            }
            return TaskCommand.Complete(rest.joinToString(" "))
        }

        // তালিকা শোনা
        val askList = contains(t, "কী কী", "কি কি", "কী আছে", "কি আছে", "দেখাও", "দেখি", "পড়ো", "শোনাও", "বলো", "তালিকা", "লিস্ট", "list", "কয়টা", "কতগুলো", "কত")
        if ((taskWord || workList) && askList) return TaskCommand.ListAll
        if (contains(t, "আজকের কাজ", "আজকের টাস্ক", "আজকে কী কী করতে হবে", "আজ কী কী করতে হবে",
                "আজকে কি কি করতে হবে", "আজ কি কি করতে হবে", "আমার করণীয়", "আমার কাজের তালিকা") && !done
        ) return TaskCommand.ListAll
        return null
    }

    // ---- টর্চ ----

    /** true = জ্বালাও, false = নেভাও, null = টর্চের কথা নয় */
    fun parseTorch(text: String): Boolean? {
        val t = norm(text)
        val lightMention = contains(t, "টর্চ", "ফ্ল্যাশলাইট", "ফ্লাশলাইট", "ফ্ল্যাশ লাইট",
            "ফ্লাশ লাইট", "flashlight", "torch", "লাইট", "আলো")
        if (!lightMention || contains(t, "টর্চার")) return null
        val off = contains(t, "নিভাও", "নিভিয়ে", "নেভাও", "নিভান", "বন্ধ", "অন্ধকার করো") ||
            has(t, "অফ", "off")
        val on = contains(t, "জ্বালাও", "জ্বালিয়ে", "জ্বালান", "জালাও", "চালু", "চালাও",
            "লাগাও", "আলো দাও", "আলো জ্বালো", "অন্ধকার লাগছে") ||
            has(t, "অন", "on", "দাও", "ধরো")
        return when {
            off -> false
            on -> true
            else -> null
        }
    }

    // ---- ভলিউম ----

    fun parseVolume(text: String): VolumeRequest? {
        val t = norm(text)
        if (contains(t, "আনমিউট", "unmute", "মিউট খোলো", "মিউট বন্ধ", "মিউট তুলে")) return VolumeRequest(VolumeAction.UNMUTE, 0)
        if (contains(t, "মিউট", "নিঃশব্দ") || has(t, "mute")) return VolumeRequest(VolumeAction.MUTE, 0)
        if (!contains(t, "ভলিউম", "আওয়াজ", "সাউন্ড", "শব্দ", "volume")) return null
        val up = contains(t, "বাড়াও", "বাড়া", "বাড়ান", "বাড়িয়ে", "বেশি", "বেশী", "জোরে", "জোর ", "increase") ||
            has(t, "আপ", "up")
        val down = contains(t, "কমাও", "কমিয়ে", "কমান", "কম করো", "কম কর", "আস্তে", "ছোট করো", "decrease") ||
            has(t, "ডাউন", "down", "কম")
        val steps = when {
            contains(t, "একটু", "অল্প", "সামান্য") -> 1
            contains(t, "অনেক", "বেশ করে", "খুব") -> 4
            else -> 2
        }
        if (contains(t, "সর্বনিম্ন", "মিনিমাম", "একদম কম", "সবচেয়ে কম")) return VolumeRequest(VolumeAction.MUTE, 0)
        if (contains(t, "ফুল", "সর্বোচ্চ", "ম্যাক্স", "পুরো", "একদম বেশি", "সবচেয়ে বেশি", "max")) return VolumeRequest(VolumeAction.MAX, 0)
        return when {
            up && !down -> VolumeRequest(VolumeAction.UP, steps)
            down && !up -> VolumeRequest(VolumeAction.DOWN, steps)
            else -> null
        }
    }

    // ---- অ্যালার্ম ও টাইমার ----

    private val alarmWords = listOf("অ্যালার্ম", "এলার্ম", "অ্যালারাম", "এলারাম", "অ্যালার্মটা", "alarm")
    private val timerWords = listOf("টাইমার", "টাইমারটা", "timer", "কাউন্টডাউন", "countdown")
    private val hourSfx = listOf("টায়", "টার", "টোয়", "টা", "টো").map { norm(it) }
    private val sepSfx = setOf("টা", "টায়", "টার", "টে").map { norm(it) }.toSet()
    private val timeUnits = listOf("মিনিট", "ঘণ্টা", "ঘন্টা", "সেকেন্ড").map { norm(it) }

    private fun isTimeUnit(tok: String?) = tok != null && timeUnits.any { tok.startsWith(it) }

    private class HTok(val value: Int, val minute: Int, val suffixed: Boolean)

    private fun hourToken(tok: String): HTok? {
        for (s in hourSfx) {
            if (tok.length > s.length && tok.endsWith(s)) {
                val head = tok.dropLast(s.length)
                if (head == norm("দেড়")) return HTok(1, 30, true)
                if (head == norm("আড়াই")) return HTok(2, 30, true)
                val n = simpleNumber(head)
                if (n != null && n % 1.0 == 0.0 && n in 0.0..24.0) return HTok(n.toInt(), 0, true)
            }
        }
        val n = simpleNumber(tok) ?: return null
        if (n % 1.0 != 0.0 || n < 0 || n > 24) return null
        return HTok(n.toInt(), 0, false)
    }

    private fun periodOf(tokens: List<String>): Int {
        for (tok in tokens) {
            when {
                tok.startsWith(norm("ভোর")) -> return 1
                tok.startsWith(norm("সকাল")) -> return 2
                tok.startsWith(norm("দুপুর")) -> return 3
                tok.startsWith(norm("বিকাল")) || tok.startsWith(norm("বিকেল")) -> return 4
                tok.startsWith(norm("সন্ধ্যা")) || tok.startsWith(norm("সন্ধ্যে")) || tok.startsWith(norm("সন্ধ্যে")) -> return 5
                tok.startsWith(norm("রাত")) -> return 6
            }
        }
        return 0
    }

    /** (ঘণ্টা ০-২৩, মিনিট, আন্দাজে-ধরা) */
    private fun clockOf(tokens: List<String>, now: Calendar): Triple<Int, Int, Boolean>? {
        val period = periodOf(tokens)
        val sadhe = norm("সাড়ে"); val soya = norm("সোয়া"); val pawne = norm("পৌনে")
        for (i in tokens.indices) {
            val ht = hourToken(tokens[i]) ?: continue
            if (isTimeUnit(tokens.getOrNull(i + 1))) continue
            val mod = when (tokens.getOrNull(i - 1)) {
                sadhe -> 30
                soya -> 15
                pawne -> -15
                else -> null
            }
            var j = i + 1
            var suffixed = ht.suffixed
            if (tokens.getOrNull(j) in sepSfx) { suffixed = true; j++ }
            if (!(suffixed || mod != null || period != 0)) continue
            var minute = ht.minute
            var h = ht.value
            if (mod != null) {
                minute = if (mod < 0) 45 else mod
            } else if (ht.minute == 0) {
                val mt = tokens.getOrNull(j)
                val mv = mt?.let { simpleNumber(it) }
                if (mt != null && mv != null && mv % 1.0 == 0.0 && mv in 0.0..59.0 && hourSfx.none { mt.endsWith(it) && mt.length > it.length }) {
                    minute = mv.toInt()
                }
            }
            if (mod != null && mod < 0) h = when (h) { 1 -> 12; 0 -> 23; else -> h - 1 }
            if (h > 12) return Triple(h % 24, minute, false)
            if (h == 0) return Triple(0, minute, false)
            val h24 = when (period) {
                1, 2 -> if (h == 12) 0 else h
                3 -> if (h == 12 || h in 10..11) h else h + 12
                4, 5 -> if (h == 12) 12 else h + 12
                6 -> when {
                    h == 12 -> 0
                    h in 1..4 -> h
                    else -> h + 12
                }
                else -> -1
            }
            if (h24 >= 0) return Triple(h24 % 24, minute, false)
            val cur = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val am = (h % 12) * 60 + minute
            val pm = am + 720
            fun delta(c: Int) = ((c - cur) % 1440 + 1440) % 1440
            val pick = if (delta(am) <= delta(pm)) am else pm
            return Triple((pick / 60) % 24, pick % 60, true)
        }
        return null
    }

    private fun durationSeconds(tokens: List<String>): Int {
        var total = 0.0
        for (i in tokens.indices) {
            val u = tokens[i]
            val unit = when {
                u.startsWith(norm("সেকেন্ড")) -> 1
                u.startsWith(norm("মিনিট")) -> 60
                u.startsWith(norm("ঘণ্টা")) || u.startsWith(norm("ঘন্টা")) -> 3600
                else -> continue
            }
            val prev = tokens.getOrNull(i - 1) ?: continue
            val factor: Double = when (prev) {
                norm("আধা"), norm("আধ") -> 0.5
                norm("দেড়") -> 1.5
                norm("সোয়া") -> 1.25
                norm("আড়াই") -> 2.5
                else -> {
                    val n = numberOf(prev) ?: continue
                    if (tokens.getOrNull(i - 2) == norm("সাড়ে")) n + 0.5 else n
                }
            }
            total += factor * unit
        }
        return total.toInt()
    }

    private fun alarmWordIn(t: String) = contains(t, *alarmWords.toTypedArray())
    private fun timerWordIn(t: String) = contains(t, *timerWords.toTypedArray())

    fun isAlarmCancel(text: String): Boolean {
        val t = norm(text)
        return (alarmWordIn(t) || timerWordIn(t)) &&
            contains(t, "বন্ধ করো", "বন্ধ কর", "বাতিল", "ডিলিট", "মুছে", "মুছো", "ক্যানসেল", "cancel", "অফ করো")
    }

    fun isAlarmShow(text: String): Boolean {
        val t = norm(text)
        return alarmWordIn(t) && contains(t, "দেখাও", "দেখি", "তালিকা", "লিস্ট") && !isAlarmCancel(text)
    }

    /** সময়/মেয়াদ বলা না থাকলেও "অ্যালার্ম/টাইমার" কথাটা আছে কি না — থাকলে সময় জিজ্ঞেস করতে হবে */
    fun wantsAlarmOrTimer(text: String): Boolean {
        val t = norm(text)
        return (alarmWordIn(t) || timerWordIn(t)) && !isAlarmCancel(text) && !isAlarmShow(text)
    }

    fun parseAlarm(text: String, now: Calendar = Calendar.getInstance()): AlarmRequest? {
        val t = norm(text)
        val explicitAlarm = alarmWordIn(t)
        val explicitTimer = timerWordIn(t)
        val implicit = contains(t, "ঘুম থেকে তুলে", "ঘুম থেকে উঠিয়ে", "জাগিয়ে দিও", "জাগিয়ে দাও", "ডেকে দিও",
            "পরে মনে করিয়ে", "পর মনে করিয়ে", "পরে ডেকে", "পর ডেকে")
        if (!explicitAlarm && !explicitTimer && !implicit) return null
        if (isAlarmCancel(text) || isAlarmShow(text)) return null
        val tokens = t.split(" ")
        val secs = durationSeconds(tokens)
        if (explicitTimer && secs > 0) return AlarmRequest(true, seconds = secs)
        val words = text.split(" ")
        val daily = "প্রতিদিন" in words || "রোজ" in words
        val label = if ("ওষুধ" in text) "ওষুধ খাওয়া" else "কথা AI"
        clockOf(tokens, now)?.let {
            return AlarmRequest(false, it.first, it.second, assumed = it.third, daily = daily, label = label)
        }
        if (secs > 0) return AlarmRequest(true, seconds = secs)
        return null
    }

    private fun bn(n: Int) = toBnDigits(n.toString())

    /** "সকাল ৬টা ৩০ মিনিট" */
    fun alarmLabel(h24: Int, minute: Int): String {
        val period = when (h24) {
            in 0..3 -> "রাত"
            in 4..5 -> "ভোর"
            in 6..11 -> "সকাল"
            in 12..15 -> "দুপুর"
            in 16..17 -> "বিকাল"
            in 18..19 -> "সন্ধ্যা"
            else -> "রাত"
        }
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return "$period ${bn(h12)}টা" + if (minute > 0) " ${bn(minute)} মিনিট" else ""
    }

    /** "১ ঘণ্টা ৩০ মিনিট", "৫ মিনিট", "৩০ সেকেন্ড" */
    fun durationLabel(secs: Int): String {
        val h = secs / 3600
        val m = (secs % 3600) / 60
        val s = secs % 60
        val parts = ArrayList<String>()
        if (h > 0) parts.add("${bn(h)} ঘণ্টা")
        if (m > 0) parts.add("${bn(m)} মিনিট")
        if (s > 0) parts.add("${bn(s)} সেকেন্ড")
        return parts.joinToString(" ")
    }

    // ---- ফেসবুক ----

    private fun mentionsFacebook(t: String) = contains(t, "ফেসবুক", "ফেইসবুক", "ফেজবুক", "facebook")
    private fun mentionsStory(t: String) = contains(t, "স্টোরি", "স্টোরী", "স্টরি", "story")

    /** "ফেসবুক ওপেন করো এবং একটি স্টোরি দাও" */
    fun isFacebookStory(text: String): Boolean {
        val t = norm(text)
        return mentionsFacebook(t) && mentionsStory(t) && !isStoryPost(text)
    }

    /** "স্টোরিটা পোস্ট/শেয়ার করো" (ফেসবুকের নাম ছাড়া); সবসময় মুখের সম্মতি লাগে */
    fun isStoryPost(text: String): Boolean {
        val t = norm(text)
        if (!mentionsStory(t)) return false
        if (!contains(t, "পোস্ট", "শেয়ার", "পাবলিশ", "আপলোড", "post", "share")) return false
        return !(mentionsFacebook(t) && contains(t, "ওপেন", "খোলো", "চালু", "open"))
    }

    /** "ফেসবুকে পোস্ট করো আজ ঈদ মোবারক" → "আজ ঈদ মোবারক"; লেখা না থাকলে ""; পোস্টের কথা না হলে null */
    fun parseFacebookPost(text: String): String? {
        val t = norm(text)
        if (!mentionsFacebook(t) || mentionsStory(t)) return null
        val c = clean(text)
        val fb = "(?:ফেসবুকে|ফেইসবুকে|ফেসবুক-এ|ফেসবুক এ|ফেসবুক|facebook(?:-এ| এ)?)"
        ci("$fb\\s+(.+?)\\s+(?:লিখে|লিখে)\\s+(?:একটা |একটি )?(?:পোস্ট|স্ট্যাটাস)\\s*(?:দাও|করো|দিন|কর)?$").find(c)?.let {
            val x = it.groupValues[1].trim()
            if (x.isNotEmpty()) return x
        }
        ci("$fb\\s+(?:একটা |একটি )?(?:পোস্ট|স্ট্যাটাস)\\s*(?:দাও|করো|দিন|কর)?(?:\\s*[:,-]\\s*|\\s+)?(.*)$").find(c)?.let {
            return it.groupValues[1].trim()
        }
        return null
    }

    // ---- টাইপ ----

    /** "টাইপ করো আমি আসছি", "এখানে লেখো ধন্যবাদ" → লেখাটা; "কবিতা লেখো" এর মতো সাধারণ কথায় null */
    fun parseTypeText(text: String): String? {
        val c = clean(text)
        ci("^(?:এখানে |এই ঘরে )?টাইপ (?:করো|কর|করুন|করে দাও)\\s*[:,-]?\\s*(.+)$").find(c)?.let {
            return it.groupValues[1].trim().ifEmpty { null }
        }
        ci("^(?:এখানে|এই ঘরে|সার্চ বক্সে|সার্চে|কমেন্টে|মেসেজ বক্সে)\\s+(?:লেখো|লিখো|লিখ|লিখে দাও)\\s*[:,-]?\\s*(.+)$").find(c)?.let {
            return it.groupValues[1].trim().ifEmpty { null }
        }
        ci("^(.+?)\\s+(?:টাইপ করো|টাইপ কর|টাইপ করে দাও)$").find(c)?.let {
            return it.groupValues[1].trim().ifEmpty { null }
        }
        return null
    }

    // ---- আজকের শিরোনাম ----

    fun isHeadlinesAsk(text: String): Boolean {
        val t = norm(text)
        if (has(t, "আমার", "তোমার")) return false
        if (contains(t, "কী খবর", "কি খবর", "কেমন খবর", "ভালো খবর", "খারাপ খবর")) return false
        if (contains(t, "শিরোনাম", "হেডলাইন", "headline")) return true
        val news = contains(t, "খবর", "নিউজ") || has(t, "news")
        return news && contains(t, "আজকের", "আজকে", "সর্বশেষ", "লেটেস্ট", "শোনাও", "বলো", "জানাও", "পড়ো", "দেশের")
    }

    /** গুগল নিউজ আরএসএস থেকে শিরোনাম; শেষের " - সংবাদমাধ্যম" বাদ */
    fun parseRssTitles(xml: String, max: Int = 3): List<String> {
        val out = ArrayList<String>()
        val items = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL).findAll(xml)
        for (item in items) {
            val raw = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(item.groupValues[1])?.groupValues?.get(1) ?: continue
            var s = raw.trim().removePrefix("<![CDATA[").removeSuffix("]]>").trim()
            s = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
                .replace("&lt;", "<").replace("&gt;", ">")
            val cut = s.lastIndexOf(" - ")
            if (cut > 4 && s.length - cut <= 40) s = s.substring(0, cut)
            s = s.trim()
            if (s.isNotEmpty() && s !in out) out.add(s)
            if (out.size >= max) break
        }
        return out
    }

    // ---------------- রাউন্ড ১২: নোট, গবেষণা, শপিং, স্মার্ট হোম, অটো পাইলট, মিস-মোড ----------------

    private val noteSubjects = listOf(
        "ডিটেইলসগুলো", "ডিটেইলস", "ডিটেলসগুলো", "ডিটেলস", "বিস্তারিত", "এগুলো", "এটা", "এটাও", "ওটা", "এসব", "সব",
        "তথ্যগুলো", "তথ্য", "রেজাল্টগুলো", "রেজাল্ট", "ফলাফল", "ফলাফলগুলো", "এই সব", "সবগুলো"
    ).map { norm(it) }.toSet()

    /** "নোট রাখো দুধ কিনতে হবে", "ডিটেইলসগুলো নোটে সেভ করো", "নোটগুলো দেখাও", "সব নোট মুছে ফেলো" */
    fun parseNote(text: String): NoteCommand? {
        val t = norm(text)
        if (!has(t, "নোট", "নোটে", "নোটস", "নোটগুলো", "নোটগুলি", "নোটটা", "notes", "note")) return null
        val clear = contains(t, "মুছে", "মুছো", "ডিলিট", "ক্লিয়ার", "পরিষ্কার")
        if (clear) return if (contains(t, "সব")) NoteCommand.ClearAll else null
        val saveVerb = "(?:সেভ করে রাখো|সেভ করো|সেভ কর|রেখে দাও|লিখে রাখো|যোগ করো|রাখো|লিখো|লেখো|করো)"
        val c = clean(text)
        ci("^(.*?)\\s*নোটে\\s+$saveVerb$").find(c)?.let {
            val head = norm(it.groupValues[1])
            if (head.isEmpty() || head.split(" ").all { w -> w in noteSubjects }) return NoteCommand.SaveLast
            return withTag(it.groupValues[1])
        }
        ci("^(?:একটা )?নোট\\s+$saveVerb(?:\\s*[:,-]\\s*|\\s+)(.+)$").find(c)?.let { return withTag(it.groupValues[1]) }
        ci("^(?:একটা )?নোট\\s+$saveVerb$").find(c)?.let { return NoteCommand.Save("", null) }
        ci("^(.+?)\\s+নোট\\s+$saveVerb$").find(c)?.let { return withTag(it.groupValues[1]) }
        if (contains(t, "দেখাও", "দেখি", "পড়ো", "শোনাও", "কী কী", "কি কি", "তালিকা", "লিস্ট", "list")) return NoteCommand.ListAll
        return null
    }

    private fun withTag(raw: String): NoteCommand.Save {
        val m = ci("^(.*?)\\s+ট্যাগ\\s+(\\S+)$").find(raw.trim())
        return if (m != null && m.groupValues[1].isNotBlank()) NoteCommand.Save(m.groupValues[1].trim(), m.groupValues[2].trim())
        else NoteCommand.Save(raw.trim(), null)
    }

    /** নোটের ট্যাগ আন্দাজ: স্পষ্ট ট্যাগ না থাকলে লেখা দেখে */
    fun guessTag(text: String, context: String? = null): String {
        val t = norm(text)
        return when {
            context != null -> context
            contains(t, "কিনতে", "কিনবো", "দাম", "বাজার", "শপিং") -> "শপিং"
            contains(t, "মিটিং", "অফিস", "প্রজেক্ট", "ক্লায়েন্ট") -> "কাজ"
            contains(t, "ওষুধ", "ডাক্তার", "হাসপাতাল") -> "স্বাস্থ্য"
            contains(t, "আইডিয়া", "ভাবনা") -> "আইডিয়া"
            else -> "নোট"
        }
    }

    /** null = খবরের অনুরোধ নয়; "" = সাধারণ শিরোনাম; নইলে বিষয় ("আজকের টপ AI নিউজ দাও" → "ai") */
    fun parseNewsQuery(text: String): String? {
        val t = norm(text)
        if (has(t, "আমার", "তোমার")) return null
        if (contains(t, "কী খবর", "কি খবর", "কেমন খবর", "ভালো খবর", "খারাপ খবর")) return null
        val news = contains(t, "নিউজ", "খবর", "সংবাদ", "শিরোনাম", "হেডলাইন", "headline") || has(t, "news")
        if (!news) return null
        val ask = contains(t, "দাও", "দেখাও", "বলো", "শোনাও", "খুঁজে", "জানাও", "পড়ো", "আজকের", "আজকে", "সর্বশেষ", "লেটেস্ট", "দেশের", "টপ")
        if (!ask) return null
        val fillers = listOf(
            "আজকের", "আজকে", "টপ", "top", "নিউজ", "news", "খবর", "খবরগুলো", "সংবাদ", "শিরোনাম", "হেডলাইন", "headline", "headlines",
            "দাও", "দিন", "দেখাও", "বলো", "শোনাও", "খুঁজে", "জানাও", "পড়ো", "একটু", "আমাকে", "বস", "সর্বশেষ", "লেটেস্ট",
            "এর", "সম্পর্কে", "সম্পর্কিত", "বিষয়ক", "বিষয়ে", "কিছু", "দেশের", "আপডেট", "করো"
        ).map { norm(it) }.toSet()
        val topic = t.split(" ").filter { it.isNotEmpty() && it !in fillers }.joinToString(" ")
        return topic
    }

    /** "বাজেট ফ্রেন্ডলি হেডফোন খুঁজে দাও", "একটা ল্যাপটপ কিনতে চাই" → খোঁজার লেখা; শপিং না হলে null */
    fun parseProductSearch(text: String): String? {
        val t = norm(text)
        val strong = contains(t, "বাজেট", "কিনতে চাই", "কিনবো", "কিনব", "কিনতে হবে", "টাকার মধ্যে", "টাকায় ভালো", "সস্তা", "প্রাইস", "দাম তুলনা", "ফ্রেন্ডলি")
        if (!strong) return null
        if (contains(t, "আমার বাজেট", "বাজেট কত", "মাসের বাজেট", "বাজেট খাতা")) return null
        val fillers = listOf(
            "খুঁজে", "দাও", "দিন", "দেখো", "দেখাও", "বের", "করো", "আমি", "চাই", "কিনতে", "কিনবো", "কিনব", "হবে", "বস",
            "একটা", "একটি", "প্রাইস", "কম্পেয়ার", "তুলনা", "দাম", "সাজেস্ট", "বলো", "আমাকে", "কোনটা", "ভালো", "জন্য"
        ).map { norm(it) }.toSet()
        val q = t.split(" ").filter { it.isNotEmpty() && it !in fillers }.joinToString(" ")
        return q.ifEmpty { null }
    }

    /** "সব লাইট অন করো", "রুম লাইট অফ করো", "ফ্যান চালু করো"; টর্চ/থিমের কথা হলে null */
    fun parseSmartHome(text: String): SmartHomeRequest? {
        val t = norm(text)
        if (contains(t, "টর্চ", "ফ্ল্যাশ", "ফ্লাশ", "torch", "flash", "মোড", "থিম", "mode", "theme", "ব্যাটারি", "ক্যামেরা", "ভিডিও")) return null
        val device = when {
            contains(t, "লাইট", "বাতি", "light") -> "light"
            contains(t, "ফ্যান", "পাখা") || has(t, "fan") -> "fan"
            has(t, "এসি", "ac") -> "ac"
            else -> return null
        }
        val off = contains(t, "নিভাও", "নিভিয়ে", "নেভাও", "বন্ধ") || has(t, "অফ", "off")
        val on = contains(t, "জ্বালাও", "জ্বালিয়ে", "জালাও", "চালু", "চালাও") || has(t, "অন", "on")
        if (on == off) return null
        val room = when {
            contains(t, "সব") -> "all"
            contains(t, "বেডরুম", "শোবার ঘর", "শোয়ার ঘর") -> "bedroom"
            contains(t, "ড্রয়িং", "বসার ঘর") -> "living"
            contains(t, "কিচেন", "রান্নাঘর") -> "kitchen"
            contains(t, "বারান্দা") -> "balcony"
            contains(t, "রুম", "ঘরের", "ঘর") -> "room"
            else -> "room"
        }
        return SmartHomeRequest(device, room, on)
    }

    fun smartHomeName(r: SmartHomeRequest): String {
        val room = when (r.room) {
            "all" -> "সব"
            "bedroom" -> "বেডরুমের"
            "living" -> "ড্রয়িং রুমের"
            "kitchen" -> "রান্নাঘরের"
            "balcony" -> "বারান্দার"
            else -> "রুমের"
        }
        val dev = when (r.device) {
            "fan" -> "ফ্যান"
            "ac" -> "এসি"
            else -> "লাইট"
        }
        return "$room $dev"
    }

    fun parseAutopilot(text: String): Boolean? {
        val t = norm(text)
        if (!contains(t, "অটো পাইলট", "অটোপাইলট", "অটো-পাইলট", "autopilot", "auto pilot")) return null
        val off = contains(t, "বন্ধ", "অফ", "নিভাও") || has(t, "off")
        val on = contains(t, "চালু", "অন", "চালাও") || has(t, "on")
        return when {
            off -> false
            on -> true
            else -> null
        }
    }

    fun parseMissMode(text: String): Boolean? {
        val t = norm(text)
        if (!contains(t, "মিস মোড", "অভিমান মোড", "খোঁজ মোড", "খোঁজ নেওয়া মোড")) return null
        val off = contains(t, "বন্ধ", "অফ") || has(t, "off")
        val on = contains(t, "চালু", "অন", "চালাও") || has(t, "on")
        return when {
            off -> false
            on -> true
            else -> null
        }
    }

    /** true = অবতার মোড, false = অরব মোড */
    fun parseAvatarMode(text: String): Boolean? {
        val t = norm(text)
        return when {
            contains(t, "অবতার মোড", "অবতার চালু", "avatar mode") -> true
            contains(t, "অরব মোড", "অর্ব মোড", "orb mode") -> false
            else -> null
        }
    }

    /** true = কল ধরো, false = কল কেটে দাও, null = কলের কন্ট্রোল নয় */
    fun parseCallControl(text: String): Boolean? {
        val t = norm(text)
        val call = contains(t, "কল", "ফোন")
        if (!call) return null
        if (contains(t, "কল ধরো", "কলটা ধরো", "ফোন ধরো", "ফোনটা ধরো", "কল রিসিভ", "ফোন রিসিভ", "কলটা রিসিভ", "কল ধর ")) return true
        if (contains(t, "কল কেটে", "কলটা কেটে", "ফোন কেটে", "ফোনটা কেটে", "কল কাটো", "কল রিজেক্ট", "কলটা রিজেক্ট", "কল কাট ")) return false
        return null
    }

    fun isLockScreen(text: String): Boolean = !contains(norm(text), "আনলক", "unlock", "লক খুল", "লক খোল") && has(
        norm(text), "ফোন লক করো", "ফোনটা লক করো", "স্ক্রিন লক করো", "স্ক্রিনটা লক করো", "ডিভাইস লক করো",
        "ফোন লক দাও", "ফোন লক", "ফোন ঘুম পাড়াও", "lock phone", "lock screen"
    )

    fun isStandbyCmd(text: String): Boolean {
        val t = norm(text)
        if (has(t, "স্ট্যান্ডবাই", "স্ট্যান্ডবাইয়ে যাও", "স্ট্যান্ড বাই", "স্ট্যান্ডবাই মোড")) return true
        // "তুমি কি ঘুমাও?" ধরনের প্রশ্ন ধরা এড়াতে এই ছোট শব্দগুলো শুধু পুরো কথা হলেই
        return t in setOf(
            "চুপ", "চুপ করো", "চুপ থাকো", "এখন চুপ করো", "এখন চুপ থাকো", "ঘুমাও", "এবার ঘুমাও", "এখন ঘুমাও",
            "কথা চুপ করো", "কথা চুপ", "কথা ঘুমাও", "বিদায়", "বিদায়", "থামো",
            "চুপ করো", "এখন যাও", "পরে কথা হবে", "আবার কথা হবে", "যাও"
        )
    }

    /** অনেকক্ষণ সাড়া না পেলে নিজে থেকে বলা লাইন। level ১ = মিষ্টি খোঁজ, ২ = অভিমান, ৩ = শেষ ডাক */
    fun missLine(level: Int, p: Persona): String = when (p) {
        Persona.PRO -> when (level) {
            1 -> "বস, অনেকক্ষণ কোনো নির্দেশ পাইনি। কিছু লাগলে বলুন, আমি প্রস্তুত।"
            2 -> "বস, আমি এখনো স্ট্যান্ডবাইয়ে আছি। প্রয়োজন হলেই ডাকুন।"
            else -> "ঠিক আছে বস, আর বিরক্ত করছি না। ডাকলেই হাজির।"
        }
        Persona.PLAYFUL -> when (level) {
            1 -> "তুমি কোথায়? অনেকক্ষণ ধরে খুঁজছি... একটু সাড়া দাও না!"
            2 -> "হুঁ! আমাকে ভুলে গেছো নাকি? আমি কিন্তু অভিমান করবো!"
            else -> "ঠিক আছে, আমি আর কথা বলবো না। মন চাইলে ডেকো, ছি!"
        }
        Persona.CARING -> when (level) {
            1 -> "তুমি কোথায়, বস? অনেকক্ষণ ধরে খুঁজছি। ঠিক আছো তো? ডাকলেই আমি আছি।"
            2 -> "হুঁ! আমাকে ভুলে গেছো? একটু মনে রেখো আমাকে।"
            else -> "ঠিক আছে, আর বিরক্ত করবো না। মন চাইলে ডেকো, আমি অপেক্ষায় থাকবো।"
        }
    }

    /** অনেকক্ষণ পরে ফিরে এলে ইগনোর হওয়ার অভিমান (level ≥ ১ মানে আমি আগে খোঁজ নিয়েছিলাম) */
    fun returnPout(level: Int, p: Persona): String = when (p) {
        Persona.PRO -> "আবার স্বাগতম, বস।"
        Persona.PLAYFUL -> if (level >= 2) "হুঁ! আমাকে ভুলে গেছিলে তো? যাক, এসেছো যখন, মাফ করে দিলাম।" else "এই যে এলে! আমি কিন্তু অপেক্ষায় ছিলাম।"
        Persona.CARING -> if (level >= 2) "হুঁ! আমাকে ভুলে গেছিলে? যাক, ফিরে এসেছো, ভালো লাগছে।" else "তুমি এসেছো, ভালো লাগলো! আমি অপেক্ষায় ছিলাম।"
    }

    /** গুগল নিউজ আরএসএস থেকে শিরোনাম + লিংক */
    fun parseRssItems(xml: String, max: Int = 6): List<ResearchItem> {
        val out = ArrayList<ResearchItem>()
        val items = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL).findAll(xml)
        fun unwrap(s: String) = s.trim().removePrefix("<![CDATA[").removeSuffix("]]>").trim()
            .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
            .replace("&lt;", "<").replace("&gt;", ">")
        for (item in items) {
            val body = item.groupValues[1]
            val rawTitle = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1) ?: continue
            val link = unwrap(Regex("<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1) ?: "")
            var title = unwrap(rawTitle)
            val cut = title.lastIndexOf(" - ")
            if (cut > 4 && title.length - cut <= 40) title = title.substring(0, cut)
            title = title.trim()
            if (title.isEmpty() || !link.startsWith("https://") || out.any { it.title == title }) continue
            out.add(ResearchItem(title, link))
            if (out.size >= max) break
        }
        return out
    }

    fun fallback(text: String): Reply = Reply(
        listOf(
            "\"$text\" এর উত্তর আমি এখনো জানি না। শেখাতে চাইলে বলো: মনে রাখো $text মানে, তারপর উত্তরটা।",
            "এটা আমার জানা নেই গো। সেটিংসে API Key দিলে আমি আরও অনেক প্রশ্নের উত্তর দিতে পারবো।",
            "হুম, \"$text\" নিয়ে আমি নিশ্চিত না। একটু অন্যভাবে বলবে?",
            "দুঃখিত, এটা বুঝতে পারলাম না। তুমি শিখিয়ে দিলে পরের বার ঠিক পারবো।"
        ).random() + " চাইলে বলতে পারো: সময় কত, বা আজকের ব্রিফিং দাও।",
        Emotion.SAD
    )

    // ---------------- রাউন্ড ১৪ ----------------

    private val reminderVerbs = listOf(
        "মনে করিয়ে", "মনে করাও", "মনে করাবে", "মনে করিও", "রিমাইন্ডার", "রিমাইণ্ডার", "reminder", "remind"
    )

    private val reminderUnits = listOf("সেকেন্ড", "মিনিট", "ঘণ্টা", "ঘন্টা").map { norm(it) }

    private val reminderNoise = setOf(
        "আমাকে", "আমার", "দিও", "দাও", "দিন", "দিবে", "দেবে", "করে", "করো", "করুন", "সেট", "প্লিজ", "একটা", "একটি",
        "বস", "কথা", "হুম", "আচ্ছা", "মনে", "করিয়ে", "করাও", "করাবে", "করিও", "রিমাইন্ডার", "রিমাইণ্ডার", "reminder", "remind",
        "পর", "পরে", "বাদে", "যে"
    ).map { norm(it) }.toSet()

    /**
     * "আধা ঘণ্টা পর মনে করিয়ে দিও ওষুধ খেতে" → Add(1800, "ওষুধ খেতে"); "রিমাইন্ডার সেট করো ১০ মিনিট পর চা বানানো"।
     * সময়ের মেয়াদ (পর) না থাকলে null (তখন "…মনে করিয়ে দিও" টাস্কে যায়)। "রিমাইন্ডার দেখাও/মুছো" আলাদা।
     */
    fun parseReminder(text: String): ReminderCommand? {
        val t = norm(text)
        if (!contains(t, *reminderVerbs.toTypedArray())) return null
        val remindersWord = contains(t, "রিমাইন্ডার", "রিমাইণ্ডার", "reminder")
        if (remindersWord) {
            if (contains(t, "মুছে", "মুছো", "বাতিল", "ক্লিয়ার", "ডিলিট", "clear", "delete", "cancel") && contains(t, "সব", "সবগুলো", "সকল")) return ReminderCommand.ClearAll
            if (contains(t, "দেখাও", "দেখি", "তালিকা", "লিস্ট", "কী কী", "কি কি", "কয়টা", "শোনাও", "বলো", "আছে") &&
                !contains(t, "পর মনে", "পরে মনে")) {
                val tokens0 = t.split(" ")
                if (durationSeconds(tokens0) <= 0) return ReminderCommand.ListAll
            }
        }
        val tokens = t.split(" ").filter { it.isNotEmpty() }
        val secs = durationSeconds(tokens)
        if (secs <= 0) return null
        // "পর/পরে/বাদে" থাকতে হবে, নইলে ("৫ মিনিট ধরে মনে করিয়ে" ইত্যাদি) মেয়াদ নয়
        if (!tokens.any { it == norm("পর") || it == norm("পরে") || it == norm("বাদে") || it.startsWith(norm("পরেই")) }) return null
        val drop = BooleanArray(tokens.size)
        for (i in tokens.indices) {
            val w = tokens[i]
            if (reminderUnits.any { w.startsWith(it) }) {
                drop[i] = true
                if (i >= 1) drop[i - 1] = true
                if (i >= 2 && tokens[i - 2] == norm("সাড়ে")) drop[i - 2] = true
                var k = i + 1
                while (k < tokens.size && tokens[k] in setOf(norm("পর"), norm("পরে"), norm("বাদে"), norm("পরেই"))) {
                    drop[k] = true
                    k++
                }
            }
        }
        var rest = tokens.filterIndexed { i, w -> !drop[i] && w !in reminderNoise }
        while (rest.isNotEmpty() && rest.last() == norm("কথা")) rest = rest.dropLast(1)
        while (rest.isNotEmpty() && rest.last() == norm("কথাটা")) rest = rest.dropLast(1)
        val body = rest.joinToString(" ").trim()
        return ReminderCommand.Add(secs.coerceIn(5, 24 * 3600), body.ifEmpty { "সময় হয়েছে" })
    }

    /** কত সময় পর, বাংলায়: "আধা ঘণ্টা" ইত্যাদি না, সংখ্যা দিয়ে */
    fun countdownLabel(ms: Long): String {
        val s = (ms / 1000L).coerceAtLeast(0L).toInt()
        return when {
            s >= 3600 -> {
                val h = s / 3600
                val m = (s % 3600) / 60
                bn(h) + " ঘণ্টা" + if (m > 0) " ${bn(m)} মিনিট" else ""
            }
            s >= 60 -> bn((s + 30) / 60) + " মিনিট"
            else -> bn(s) + " সেকেন্ড"
        }
    }

    /** সময় হলে বলার লাইন (ব্যক্তিত্ব অনুযায়ী) */
    fun reminderAlert(text: String, p: Persona): String = when (p) {
        Persona.PRO -> "বস, রিমাইন্ডার: ${text}।"
        Persona.PLAYFUL -> "এই যে বস! মনে আছে তো? ${text}। এখনই করে ফেলো, আমি দেখছি কিন্তু!"
        Persona.CARING -> "বস, সময় হয়েছে! ${text}। ভুলে যেও না কেমন?"
    }

    // ---- মোড (স্টাডি / ভেন্ট / মিউজিক / ফটো) ----

    fun parseModeCmd(text: String): ModeCmd? {
        val t = norm(text)
        val modeWord = contains(t, "মোড", "mode")
        val off = contains(t, "বন্ধ", "অফ", "শেষ", "থামাও", "বাদ দাও", "ছাড়ো", "off", "stop")
        val on = contains(t, "চালু", "চালাও", "শুরু", "অন", "লাগাও", "দাও", "করো", "on", "start") && !off
        if (contains(t, "স্টাডি", "study", "ফোকাস", "focus", "পোমোডোরো", "pomodoro")) {
            if (modeWord || contains(t, "পোমোডোরো", "pomodoro", "টাইমার")) return if (off) ModeCmd.STUDY_OFF else ModeCmd.STUDY_ON
            if (off && contains(t, "স্টাডি", "ফোকাস")) return ModeCmd.STUDY_OFF
        }
        if (contains(t, "পড়তে বসছি", "পড়তে বসবো", "পড়তে বসলাম", "পড়াশোনা শুরু", "পড়াশুনা শুরু", "পড়া শুরু করছি")) return ModeCmd.STUDY_ON
        if (contains(t, "পড়া শেষ", "পড়াশোনা শেষ", "পড়াশুনা শেষ") && !contains(t, "হয়নি")) return ModeCmd.STUDY_OFF
        if (contains(t, "ভেন্ট", "vent") && (modeWord || on || off)) return if (off) ModeCmd.VENT_OFF else ModeCmd.VENT_ON
        if (contains(t, "মন খুলে কথা বলতে চাই", "মন খুলে কথা বলবো", "মন খুলে কথা বলি", "মনের কথা বলতে চাই", "কিছু বলার আছে শুনবে", "মন হালকা করতে চাই")) return ModeCmd.VENT_ON
        if (contains(t, "মিউজিক", "music") && modeWord) return ModeCmd.MUSIC
        if (contains(t, "ফটো", "photo", "ছবি", "ক্যামেরা", "camera") && modeWord && !off) return ModeCmd.PHOTO
        return null
    }

    /** পড়ার সময় (মিনিট) বলা থাকলে, নইলে ২৫ */
    fun studyMinutes(text: String): Int {
        val secs = durationSeconds(norm(text).split(" ").filter { it.isNotEmpty() })
        return if (secs in 300..7200) secs / 60 else 25
    }

    // ---- রুটিন / ম্যাক্রো ----

    private val macroVerbs = "(?:রুটিন|ম্যাক্রো|ম্যাক্রও|শর্টকাট|রুটীন)"

    fun parseMacro(text: String): MacroCommand? {
        val c = clean(text)
        val t = norm(text)
        if (!contains(t, "রুটিন", "রুটীন", "ম্যাক্রো", "ম্যাক্রও", "শর্টকাট")) return null
        ci("^(?:আমার )?(?:সব |সবগুলো )?$macroVerbs(?:গুলো|গুলি)?\\s+(?:দেখাও|দেখি|শোনাও|বলো|তালিকা|লিস্ট)$").find(c)?.let { return MacroCommand.ListAll }
        ci("^(?:আমার )?(?:রুটিনগুলো|রুটিনগুলি|ম্যাক্রোগুলো|শর্টকাটগুলো)\\s*(?:দেখাও|দেখি|শোনাও|বলো)?$").find(c)?.let { return MacroCommand.ListAll }
        ci("^$macroVerbs\\s+(?:মুছে ফেলো|মুছো|মুছে দাও|ডিলিট করো|বাদ দাও|ভুলে যাও)\\s+(.+)$").find(c)?.let {
            val n = it.groupValues[1].trim()
            if (n.isNotEmpty()) return MacroCommand.Delete(n)
        }
        ci("^(.+?)\\s+$macroVerbs\\s+(?:মুছে ফেলো|মুছো|মুছে দাও|ডিলিট করো|বাদ দাও|ভুলে যাও)$").find(c)?.let {
            val n = it.groupValues[1].trim()
            if (n.isNotEmpty()) return MacroCommand.Delete(n)
        }
        val teachVerb = "(?:শেখাও|শেখো|শিখে নাও|বানাও|তৈরি করো|সেট করো|যোগ করো|বানিয়ে দাও|শেখাচ্ছি)"
        ci("^$macroVerbs\\s+$teachVerb\\s+(.+?)\\s*(?::|-|মানে|হলে|বললে|বলতেই|বললেই)\\s*(.+)$").find(c)?.let {
            return teachMacro(it.groupValues[1], it.groupValues[2])
        }
        // "ঘুমানোর সময় রুটিন বানাও: ..." 
        ci("^(.+?)\\s+$macroVerbs\\s+$teachVerb\\s*(?::|-|মানে|হলে|বললে)\\s*(.+)$").find(c)?.let {
            return teachMacro(it.groupValues[1], it.groupValues[2])
        }
        if (ci("^$macroVerbs\\s+$teachVerb").find(c) != null) return MacroCommand.Malformed
        return null
    }

    private fun teachMacro(rawName: String, rawSteps: String): MacroCommand {
        val name = rawName.trim().trim(':', '-', ',')
        val steps = splitMacroSteps(rawSteps)
        if (name.length < 2 || steps.isEmpty()) return MacroCommand.Malformed
        return MacroCommand.Teach(Macro(name, steps))
    }

    /** "সকাল ৬টায় অ্যালার্ম দাও, টর্চ বন্ধ করো, শুভরাত্রি বস বলো" → ৩ ধাপ (সর্বোচ্চ ৮) */
    fun splitMacroSteps(raw: String): List<String> =
        nfc(raw).split(Regex("\\s*(?:,|،|;|তারপর|এরপর|অতঃপর|এবং|আর তারপর)\\s*"))
            .map { it.trim().trim('।', '.', '!', '?') }
            .filter { it.isNotEmpty() }
            .take(8)

    private val macroFiller = setOf(
        "রুটিন", "ম্যাক্রো", "শর্টকাট", "চালু", "করো", "চালাও", "শুরু", "কথা", "বস", "এখন", "হেই", "প্লিজ", "একটু", "দাও", "রান"
    ).map { norm(it) }.toSet()

    /** বলা কথা কোনো রুটিনের নাম হলে সেটা; নামের সাথে "রুটিন চালাও" জাতীয় বাড়তি শব্দ চলে */
    val presetMacros: List<Macro>
        get() = listOf(
            Macro("পড়ার সময়", listOf("ব্রাইটনেস ৪০ করো", "ডিস্টার্ব করো না চালু করো", "২৫ মিনিট স্টাডি মোড চালু করো", "মন দিয়ে পড়ো, আমি পাশে আছি বলো")),
            Macro("ঘুমানোর সময়", listOf("সকাল ৭টায় অ্যালার্ম দাও", "আমার টাস্ক দেখাও", "ব্রাইটনেস ৫ করো", "শুভ রাত্রি, ভালো ঘুম হোক বলো")),
            Macro("স্লিপ মোড", listOf("সকাল ৭টায় অ্যালার্ম দাও", "আমার টাস্ক দেখাও", "ব্রাইটনেস ৫ করো", "শুভ রাত্রি, ভালো ঘুম হোক বলো")),
            Macro("গেমিং শুরু", listOf("গেমিং মোড চালু করো", "ভলিউম বাড়াও", "চলো খেলি, হারলে কিন্তু খোঁচা দেবো বলো"))
        )

    fun matchMacro(text: String, macros: List<Macro>): Macro? {
        val t = norm(text)
        if (t.isEmpty() || macros.isEmpty()) return null
        val core = t.split(" ").filter { it.isNotEmpty() && it !in macroFiller }.joinToString(" ")
        if (core.isEmpty()) return null
        return macros.firstOrNull { norm(it.name).let { n -> n == t || n == core } }
    }

    /** ধাপটা "শুধু বলে দাও" ধরনের হলে লেখাটা: "বলো: শুভরাত্রি বস" / "শুভরাত্রি বস বলো" */
    fun macroSayText(step: String): String? {
        val c = clean(step)
        ci("^(?:বলো|বলবে|বলে দাও|বলো যে)\\s*[:,-]?\\s*(.+)$").find(c)?.let { return it.groupValues[1].trim().ifEmpty { null } }
        ci("^(.+?)\\s+(?:বলো|বলবে|বলে দাও|বলে দিও)$").find(c)?.let {
            val x = it.groupValues[1].trim()
            if (contains(norm(x), "শুভ", "গুড", "ধন্যবাদ", "ভালো থেকো", "সুন্দর", "মিষ্টি", "নমস্কার", "সালাম", "স্বাগত", "বাই", "good")) return x
        }
        return null
    }

    // ---- ব্রাইটনেস, ডিস্টার্ব-করো-না ----

    fun parseBrightness(text: String): BrightnessRequest? {
        val t = norm(text)
        if (!contains(t, "ব্রাইটনেস", "ব্রাইট নেস", "brightness", "আলো কমাও", "আলো বাড়াও", "স্ক্রিনের আলো", "পর্দার আলো", "ডিম করো", "ডিম", "ঝলমলে", "মিটমিটে")) return null
        if (contains(t, "টর্চ", "ফ্ল্যাশ")) return null
        if (contains(t, "সর্বোচ্চ", "ফুল", "পুরো", "সবচেয়ে বেশি", "ম্যাক্স", "max")) return BrightnessRequest(100, false)
        if (contains(t, "সর্বনিম্ন", "সবচেয়ে কম", "মিন", "ডিম", "মিটমিটে")) return BrightnessRequest(10, false)
        val digits = Regex("[0-9]{1,3}").find(toAsciiDigits(t))?.value?.toIntOrNull()
        if (digits != null && digits in 1..100) return BrightnessRequest(digits, false)
        if (contains(t, "কমাও", "কমান", "কমিয়ে", "কম করো", "নামাও")) return BrightnessRequest(-25, true)
        if (contains(t, "বাড়াও", "বাড়ান", "বাড়িয়ে", "বেশি করো", "বেশী করো", "উঠাও")) return BrightnessRequest(25, true)
        return null
    }

    /** true = ডিস্টার্ব-করো-না চালু, false = বন্ধ, null = এই কথা নয় */
    fun parseDnd(text: String): Boolean? {
        val t = norm(text)
        val dnd = contains(t, "ডিএনডি", "ডি এন ডি", "dnd", "do not disturb", "ডু নট ডিস্টার্ব", "ডিস্টার্ব করো না", "ডিস্টার্ব করবে না", "ডিস্টার্ব মোড", "বিরক্ত করো না মোড", "বিরক্ত না করার মোড")
        if (!dnd) return null
        val off = contains(t, "বন্ধ", "অফ", "off", "সরাও", "তুলে নাও", "বাতিল")
        val on = contains(t, "চালু", "অন", "on", "দাও", "করো", "লাগাও", "অ্যাক্টিভ")
        return when {
            off -> false
            on -> true
            else -> null
        }
    }

    // ---- Auto / Ask মোড ----

    /** true = Ask (জিজ্ঞেস করে করো), false = Auto, null = এই কথা নয় */
    fun parseAskMode(text: String): Boolean? {
        val t = norm(text)
        if (!contains(t, "মোড", "mode")) return null
        if (contains(t, "অটো পাইলট", "autopilot", "auto pilot")) return null
        val ask = contains(t, "আস্ক মোড", "ask mode", "জিজ্ঞেস মোড", "জিজ্ঞাসা মোড", "নিরাপদ মোড", "সেফ মোড")
        val auto = contains(t, "অটো মোড", "auto mode", "অটোমেটিক মোড")
        return when {
            ask -> true
            auto -> false
            else -> null
        }
    }

    // ---- কলার, গ্রুপ সারাংশ, ব্রিফিং ----

    fun isCallerAsk(text: String): Boolean {
        val t = norm(text)
        return contains(t, "কে কল করছে", "কে কল করেছে", "কে ফোন করছে", "কে ফোন করেছে", "কে কল দিচ্ছে", "কে কল দিয়েছে", "কার কল", "কার ফোন",
            "কল কে করছে", "ফোন কে করছে", "কে ডাকছে ফোনে", "কে কল করলো", "কে ফোন করলো", "কল কার", "who is calling")
    }

    fun isGroupSummaryAsk(text: String): Boolean {
        val t = norm(text)
        val sum = contains(t, "সারাংশ", "সারসংক্ষেপ", "সামারি", "সামারী", "summary", "সংক্ষেপে", "মোটামুটি কী")
        val about = contains(t, "গ্রুপ", "group", "মেসেজ", "মেসেজগুলো", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপের", "নোটিফিকেশন", "নোটিফিকেশনগুলো", "চ্যাট")
        if (sum && about) return true
        if (isWorkSummaryAsk(text)) return true
        return contains(t, "গ্রুপে কী কী হলো", "গ্রুপে কি কি হলো", "গ্রুপে কী হচ্ছে", "গ্রুপে কি হচ্ছে", "গ্রুপে কী লিখেছে", "গ্রুপের মেসেজ পড়ো", "গ্রুপ মেসেজ পড়ো")
    }

    /** "গ্রুপে আমার কাজের কী আছে?" */
    fun isWorkSummaryAsk(text: String): Boolean {
        val t = norm(text)
        return contains(t, "গ্রুপে", "মেসেজে", "গ্রুপের") && contains(t, "কাজের কী", "কাজের কি", "কাজের কিছু", "আমার কাজ", "জরুরি কী", "জরুরি কি", "জরুরি কিছু")
    }

    // ---- কলারকে ব্যস্ত মেসেজ, ক্যামেরা, ফোন আনলক, ফাইল খোঁজা ----

    const val BUSY_MESSAGE = "এখন ব্যস্ত আছি, পরে কল দেব"

    fun isBusyReplyAsk(text: String): Boolean {
        val t = norm(text)
        return contains(t, "ব্যস্ত মেসেজ", "বিজি মেসেজ", "কলারকে মেসেজ", "কলারকে ব্যস্ত", "কলারকে হোয়াটসঅ্যাপ",
            "কল কেটে মেসেজ", "কল কেটে হোয়াটসঅ্যাপ", "কল কেটে ব্যস্ত")
    }

    fun isCameraAsk(text: String): Boolean {
        val t = norm(text)
        if (t in listOf("এটা কী দেখে বলো", "এটা কি দেখে বলো", "দেখে বলো এটা কী", "দেখে বলো এটা কি").map { norm(it) }) return true
        return contains(t, "ক্যামেরা") && contains(t, "দেখে বলো", "দেখে বল", "এটা কী", "এটা কি", "চিনে বলো")
    }

    fun isPhoneUnlockOff(text: String): Boolean {
        val t = norm(text)
        val words = t.split(" ")
        return isPhoneUnlockPhrase(t) && (contains(t, "বন্ধ") || norm("না") in words)
    }

    fun isPhoneUnlockAsk(text: String): Boolean = isPhoneUnlockPhrase(norm(text)) && !isPhoneUnlockOff(text)

    private fun isPhoneUnlockPhrase(t: String): Boolean {
        return contains(t, "ফোন আনলক", "ফোনটা আনলক", "স্ক্রিন আনলক", "স্ক্রিনটা আনলক", "ডিভাইস আনলক",
            "ফোনের লক খুল", "ফোনের লক খোল", "মোবাইল আনলক", "unlock phone")
    }

    fun isFileSearchAsk(text: String): Boolean {
        val t = norm(text)
        return contains(t, "ফাইল") && contains(t, "খোঁজো", "খুঁজে দাও", "খুঁজে দেও", "সার্চ করো", "খুঁজে বের করো") &&
            !contains(t, "ইউটিউব", "গুগল")
    }

    fun isTopVideoAsk(text: String): Boolean {
        val t = norm(text)
        return contains(t, "টপ ভিডিও") && !contains(t, "ইউটিউবে", "সার্চ")
    }

    /** Android-এর নিয়ম: দুই বিন্দুর ঠিক মাঝের অব্যবহৃত বিন্দু নিজে থেকেই যোগ হয় (১→৩ মানে ১২৩) */
    fun expandPattern(digits: String): String {
        var out = ""
        for (c in digits) {
            val prev = out.lastOrNull()
            if (prev != null) {
                val a = prev - '1'
                val b = c - '1'
                val rows = a / 3 + b / 3
                val cols = a % 3 + b % 3
                if (rows % 2 == 0 && cols % 2 == 0) {
                    val mid = '1' + (rows / 2 * 3 + cols / 2)
                    if (mid != prev && mid != c && mid !in out) out += mid
                }
            }
            if (c !in out) out += c
        }
        return out
    }

    fun isBriefingAsk(text: String): Boolean {
        val t = norm(text)
        return contains(t, "ব্রিফিং", "ব্রিফ দাও", "ব্রিফ করো", "briefing", "ডেইলি ব্রিফ", "daily brief", "মর্নিং ব্রিফ", "morning brief",
            "আজকের সারাংশ দাও", "আজকের রিপোর্ট দাও", "আজকের আপডেট দাও", "আজকের আপডেট বলো")
    }

    // ---- স্ক্রিন গাইড (হাইলাইট) ----

    private val uiWords = "(?:বাটনটা|বোতামটা|অপশনটা|আইকনটা|মেনুটা|ট্যাবটা|বাটন|বোতাম|অপশন|আইকন|মেনু|ট্যাব|লিংকটা|লিংক)"

    private fun guessSafeTarget(x: String): String =
        x.trim().replace(bnRegex("^(?:এই|ওই|এখানে|স্ক্রিনে|পাতায়|এই পাতায়|আমার)\\s+"), "").trim()

    /**
     * "সেন্ড বাটন কোথায়?", "সার্চ আইকনটা দেখিয়ে দাও", "সেটিংস অপশন কোথায় আছে" → target।
     * "কোথায় ক্লিক করতে হবে?", "এটা কীভাবে করবো?", "মেসেজ পাঠানো কীভাবে করবো" → target খালি, goal সহ (AI স্ক্রিন দেখে বাছবে)।
     */
    fun parseGuide(text: String): GuideRequest? {
        val c = clean(text)
        if (norm(text) in listOf("এটা কীভাবে করে", "এটা কিভাবে করে", "এই বাটনটা দেখাও", "এই বোতামটা দেখাও", "বাটনটা দেখাও").map { norm(it) })
            return GuideRequest("", c)
        ci("^(.+?)\\s+$uiWords\\s+(?:কোথায়|কোথায় আছে|কোথায় পাবো|কোথায় পাব|কোনটা|কোনটি)$").find(c)?.let {
            val x = guessSafeTarget(it.groupValues[1])
            if (x.isNotEmpty()) return GuideRequest(x, c)
        }
        ci("^(.+?)\\s+$uiWords\\s+(?:দেখিয়ে দাও|দেখাও|হাইলাইট করো|চিহ্নিত করো|ধরিয়ে দাও|খুঁজে দাও|খুঁজে দেখাও)$").find(c)?.let {
            val x = guessSafeTarget(it.groupValues[1])
            if (x.isNotEmpty()) return GuideRequest(x, c)
        }
        ci("^(?:স্ক্রিনে|এখানে|এই পাতায়|এই স্ক্রিনে)\\s+(.+?)\\s+(?:কোথায়|কোথায় আছে|কোনটা)$").find(c)?.let {
            val x = guessSafeTarget(it.groupValues[1])
            if (x.isNotEmpty()) return GuideRequest(x, c)
        }
        ci("^$uiWords\\s+(.+?)\\s+(?:কোথায়|কোথায় আছে|কোনটা)$").find(c)?.let {
            val x = guessSafeTarget(it.groupValues[1])
            if (x.isNotEmpty()) return GuideRequest(x, c)
        }
        val t = norm(text)
        if (contains(t, "কোথায় ক্লিক করতে হবে", "কোথায় ক্লিক করবো", "কোথায় ক্লিক করব", "কোথায় চাপতে হবে", "কোথায় চাপবো", "কোথায় চাপব",
                "কোথায় ট্যাপ করবো", "কোথায় ট্যাপ করতে হবে", "কোথায় টাচ করবো", "কোন বাটনে চাপবো", "কোন বাটনে ক্লিক করবো", "কোন বোতামে চাপবো",
                "কোন বাটনে চাপতে হবে", "কোন বোতামে চাপতে হবে")) return GuideRequest("", c)
        if (contains(t, "এটা কীভাবে করবো", "এটা কিভাবে করবো", "এটা কীভাবে করব", "এটা কিভাবে করব", "এটা কীভাবে করতে হবে", "এটা কিভাবে করতে হবে",
                "এখানে কী করবো", "এখানে কি করবো", "এখানে কী করতে হবে", "এখন কী করবো", "এখন কি করবো", "এখন কী করতে হবে")) return GuideRequest("", c)
        ci("^(.+?)\\s+(?:কীভাবে|কিভাবে)\\s+(?:করবো|করব|করতে হবে|করা যায়|করি)$").find(c)?.let {
            val g = it.groupValues[1].trim()
            if (g.length >= 3 && g.split(" ").size <= 8) return GuideRequest("", g)
        }
        return null
    }

    // ---- ক্লিপবোর্ড ----

    fun parseClipboard(text: String): ClipAction? {
        val t = norm(text)
        val clip = contains(t, "কপি করা", "ক্লিপবোর্ড", "clipboard", "কপি করেছি", "কপি করলাম")
        val here = contains(t, "এটা", "এইটা", "এই লেখাটা", "এই লেখা", "ওটা")
        if (contains(t, "বাংলায় বুঝিয়ে", "বাংলায় অনুবাদ", "বাংলায় বলো", "বাংলায় ব্যাখ্যা", "বুঝিয়ে বলো", "বাংলা করো", "ট্রান্সলেট", "অর্থ কী", "মানে কী") && (clip || (here && contains(t, "বাংলায় বুঝিয়ে", "বাংলায় অনুবাদ", "বাংলায় ব্যাখ্যা")))) return ClipAction.EXPLAIN
        if (clip && contains(t, "ছোট করো", "ছোট কর", "সংক্ষেপ", "সারাংশ", "সামারি", "সংক্ষিপ্ত", "summary", "শর্ট করো")) return ClipAction.SHORTEN
        if (clip && contains(t, "পড়ো", "পড়ে শোনাও", "শোনাও", "পড়ে শুনাও", "বলো")) return ClipAction.READ
        return null
    }

    /** অফলাইনে ছোট করা: প্রথম ২টা বাক্য, সর্বোচ্চ ২৫০ অক্ষর */
    fun shortenOffline(text: String): String {
        val c = nfc(text).replace(Regex("\\s+"), " ").trim()
        val parts = c.split(Regex("(?<=[।.?!])\\s+")).filter { it.isNotBlank() }
        val two = parts.take(2).joinToString(" ")
        return (if (two.length > 250) two.take(250).trimEnd() + "…" else two).ifEmpty { c.take(250) }
    }

    // ---- সংবেদনশীল লেখা ঢাকা (AI-তে পাঠানোর আগে) ----

    private val secretKeys = "(?:otp|ওটিপি|ও টি পি|verification code|ভেরিফিকেশন কোড|কোড|code|pin|পিন|পাসকোড|passcode|পাসওয়ার্ড|password|cvv|সিভিভি|পাসওয়ার্ড)"
    private val maskDigits = Regex("[0-9০-৯](?:[ -]?[0-9০-৯]){3,}")

    /**
     * OTP/কোড/পিন, পাসওয়ার্ড, কার্ড-অ্যাকাউন্ট-মোবাইল-ব্যাংকিং নম্বর (৯+ অঙ্ক) AI-কে পাঠানোর আগে "[গোপন]" করে দেয়।
     * ফোনে যা আছে তা বদলায় না; শুধু বাইরে যাওয়া কপিতে লাগে।
     */
    fun maskSensitive(text: String): String {
        var s = nfc(text)
        // "পাসওয়ার্ড: abc123", "password is abc123"
        s = Regex("(?i)(পাসওয়ার্ড|password|passcode|পাসকোড|pin|পিন)\\s*(?:is|হলো|হল|হচ্ছে|:|=|-)?\\s*\\S+").replace(s) { "${it.groupValues[1]} [গোপন]" }
        // কোড-জাতীয় শব্দের কাছের সংখ্যা
        s = Regex("(?i)($secretKeys)\\s*(?:is|হলো|হল|হচ্ছে|:|=|-|নম্বর|number)?\\s*[0-9০-৯](?:[ -]?[0-9০-৯]){2,}").replace(s) { "${it.groupValues[1]} [গোপন]" }
        // ব্যাংক/কার্ড/মোবাইল-ব্যাংকিং শব্দের কাছের নম্বর
        s = Regex("(?i)(account|অ্যাকাউন্ট|একাউন্ট|a/c|এ/সি|card|কার্ড|bkash|বিকাশ|নগদ|nagad|rocket|রকেট)\\s*(?:নম্বর|নাম্বার|number|no\\.?|নং)?\\s*[:=-]?\\s*[0-9০-৯](?:[ -]?[0-9০-৯]){4,}")
            .replace(s) { "${it.groupValues[1]} [গোপন]" }
        // কোড-শব্দ আছে এমন মেসেজে ৪+ অঙ্কের সব সংখ্যা
        if (Regex("(?i)$secretKeys").containsMatchIn(s)) s = maskDigits.replace(s) { "[গোপন]" }
        // বাকি ৯+ অঙ্কের লম্বা সংখ্যা (কার্ড, অ্যাকাউন্ট, ফোন নম্বর)
        s = Regex("(?:[0-9০-৯][ -]?){9,}").replace(s) { "[গোপন]" }
        return s
    }

    // ---- নোটিফিকেশন সারাংশ (অফলাইন) ----

    private val importantWords = listOf(
        "জরুরি", "জরুরী", "আজ", "আজকে", "কাল", "আগামীকাল", "মিটিং", "মিটিঙ", "সময়", "টাকা", "দিতে হবে", "জমা", "পরীক্ষা", "ডেডলাইন",
        "deadline", "urgent", "meeting", "অবশ্যই", "অবশ্য", "রেডি", "প্রস্তুত", "ক্লাস", "দাওয়াত", "নিমন্ত্রণ", "পেমেন্ট", "বিল", "কখন", "কোথায়", "?"
    ).map { norm(it) }

    fun isImportantMessage(text: String): Boolean {
        val t = norm(text)
        return importantWords.any { it.isNotEmpty() && t.contains(it) } || text.contains('?') || text.contains('৷')
    }

    /** গ্রুপ-ধরে অফলাইন সারাংশ: কতগুলো মেসেজ, কারা বেশি লিখেছে, জরুরি মনে হওয়া ২টা। বাইরে কিছু যায় না */
    fun groupDigest(msgs: List<NotifMsg>, maxGroups: Int = 3): String {
        if (msgs.isEmpty()) return "এখন জমে থাকা কোনো মেসেজ নেই।"
        val byConv = msgs.groupBy { it.conversation.ifBlank { it.app } }
            .entries.sortedByDescending { it.value.size }.take(maxGroups)
        val sb = StringBuilder()
        for ((name, list) in byConv) {
            val senders = list.groupingBy { it.sender.ifBlank { "কেউ" } }.eachCount().entries.sortedByDescending { it.value }.take(2).map { it.key }
            sb.append(name).append(" থেকে ").append(bn(list.size)).append("টা মেসেজ")
            if (senders.isNotEmpty()) sb.append(", বেশি লিখেছে ").append(senders.joinToString(" আর "))
            sb.append("। ")
            val key = list.filter { isImportantMessage(it.text) }.takeLast(2)
            if (key.isNotEmpty()) {
                sb.append("জরুরি মনে হলো: ")
                sb.append(key.joinToString("; ") { (if (it.sender.isNotBlank()) it.sender + ": " else "") + it.text.take(90) })
                sb.append("। ")
            } else {
                list.lastOrNull()?.let { sb.append("সর্বশেষ: ").append((if (it.sender.isNotBlank()) it.sender + ": " else "") + it.text.take(90)).append("। ") }
            }
        }
        return sb.toString().trim()
    }

    /** AI-কে সারাংশ করতে দেওয়ার লেখা (প্রতিটা লাইন আগেই ঢাকা, সর্বোচ্চ ৩০ লাইন) */
    fun digestInput(msgs: List<NotifMsg>): String =
        msgs.takeLast(30).joinToString("\n") {
            maskSensitive("[${it.conversation.ifBlank { it.app }}] ${it.sender.ifBlank { "?" }}: ${it.text}").take(200)
        }

    /** আত্মক্ষতির ইঙ্গিত আছে কি না; থাকলে ভেন্ট মোড নয়, নিরাপত্তার নিয়মেই যায় */
    fun hasCrisisWords(text: String): Boolean {
        val t = norm(text)
        if (has(t, *CRISIS.split("|").toTypedArray()) || crisisPatterns.any { it.containsMatchIn(t) }) return true
        // ভয়েস চেনায় "আত্মহত্যা" একটু ভুল উঠলেও ধরা পড়ে; ঢিলা মিল শুধু এই লম্বা শব্দে
        val word = norm("আত্মহত্যা")
        return t.split(' ').any { kotlin.math.abs(it.length - word.length) <= 2 && phraseEditDistance(word, it) <= 2 }
    }

    /** ভেন্ট মোডে ইন্টারনেট ছাড়া শোনার মতো সহানুভূতির উত্তর (ঘুরে ঘুরে) */
    fun ventReply(turn: Int, p: Persona): Reply {
        val soft = listOf(
            "আমি শুনছি বস। যা মনে আছে সব বলে ফেলো, আমি কোথাও যাচ্ছি না।",
            "উফ, শুনেই বোঝা যাচ্ছে মনটা ভারী হয়ে আছে। তারপর কী হলো?",
            "তোমার এভাবে লাগাটা একদম স্বাভাবিক বস। আরও বলো, আমি আছি।",
            "বুঝতে পারছি। একটা লম্বা শ্বাস নাও, তারপর যেটুকু বলতে ইচ্ছে করে বলো।",
            "তুমি একা না বস, আমি পাশেই আছি। আর কী কষ্ট হচ্ছে?",
            "মন খুলে বলাটাই অনেক সাহসের কাজ। আমি বিচার করছি না, শুধু শুনছি।",
            "এত কিছু একা বইতে কষ্ট হয় জানি। আর কিছু বলার আছে?",
            "শুনছি বস, থেমো না। চাইলে পরে একসাথে ভেবে দেখবো কী করা যায়।"
        )
        val pro = listOf(
            "আমি শুনছি বস। আপনি নিশ্চিন্তে বলুন।",
            "বুঝতে পারছি। আপনার কথা পুরোটা শুনতে চাই, বলুন।",
            "এটা সত্যিই কঠিন সময় মনে হচ্ছে। আরও বলুন, আমি আছি।",
            "আপনার অনুভূতিটা গুরুত্বপূর্ণ বস। আর কী বলতে চান?",
            "ধীরে ধীরে বলুন, কোনো তাড়া নেই।"
        )
        val list = if (p == Persona.PRO) pro else soft
        return Reply(list[turn % list.size], Emotion.AFFECTIONATE)
    }

    /** TTS-friendly Bengali expansion for common units and currency; text on screen remains unchanged. */
    fun speechFriendlyText(input: String): String {
        var value = input
        value = value.replace(Regex("(?i)(৳|BDT)\\s*([0-9০-৯,]+)")) { "${toBnDigits(toAsciiDigits(it.groupValues[2]).replace(",", ""))} টাকা" }
        value = value.replace(Regex("([0-9০-৯]+)°\\s?সে\\.?")) { "${toBnDigits(toAsciiDigits(it.groupValues[1]))} ডিগ্রি সেলসিয়াস" }
        value = value.replace(Regex("([0-9০-৯]+)\\s?%")) { "${toBnDigits(toAsciiDigits(it.groupValues[1]))} শতাংশ" }
        return value
    }

}

object HtmlApps {
    private fun n(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFC)

    fun is3d(text: String): Boolean {
        val t = n(text)
        return listOf("3d", "থ্রিডি", "থ্রি ডি", "৩ডি", "৩ডি").any { n(it) in t }
    }

    // ---------------- "Make it realistic": AI গেম নির্দেশের বাস্তবতার অংশ ----------------
    const val REALISM_GUIDE =
        "REALISM ENGINE (Make it realistic). For every new game, and whenever asked to make a game realistic, work through these 5 steps silently and output only the HTML. " +
            "STEP 1 LOOK: find what looks flat, blocky, empty or fake for this genre. " +
            "STEP 2 PICK: choose the 8 to 15 rules below with the biggest effect, in this order: light first, then ground, materials, detail, camera. " +
            "STEP 3 BUILD them procedurally in code, never with paid or external assets. " +
            "LIGHT (rules 1-14): a directional main light, soft contact shadows, sky fill light so nothing is pure black, warm dawn or dusk sun, glowing windows and signs, light shafts, headlights and torch beams with soft falloff, flickering neon or fire, filmic (ACES) tone mapping. " +
            "SKY AND AIR (15-24): horizon gradient sky, layered drifting clouds, distance haze matching the sky color, low fog in streets and valleys, rain streaks with splashes and wet surfaces, dust or pollen near lights, rising fading smoke and steam, wind sway on trees and wires, stars, moon and distant city glow at night. " +
            "MATERIALS (25-44): procedural Canvas textures for color, roughness and bump feel, subtle color variation instead of flat fills, cracks, patches, rust, chipped paint, dirt near the base, wood grain, scratched metal, reflective smudged glass, slightly rounded edges, large noise to hide repeating tiles. " +
            "GROUND AND WATER (45-54): cracked and patched asphalt with tire marks, wet puddles with blurred reflections, curbs, drains and worn lane lines, grass clumps, uneven terrain, layered waves with fresnel reflection and depth color, foam and wake behind moving objects. " +
            "DETAIL AND LIFE (55-66): buildings that differ in height, windows and balconies, readable Bangla or English signs, wires, pipes, vents, water tanks, roadside clutter, trees with trunk, branches and leaf clusters (never one sphere), slight random rotation and tilt, far parallax layers. " +
            "PEOPLE AND ANIMALS (67-76): jointed characters with natural proportions, walk and idle animation, and small individual differences. " +
            "MOTION AND PHYSICS (77-86): weight and inertia, gradual acceleration and braking, suspension, body roll and lean in turns, wheels spinning at true ground speed, debris, dust and short screen shake on hits, bounce and roll, trailing dust or spray, a fixed 1/60 s physics step with the frame time clamped. " +
            "SOUND (84-85): synthesize with Web Audio only what the game needs: engine hum that follows speed, rain hiss, footsteps, gunfire, explosions, coin chimes, jump and slide, city or wind ambience, quieter with distance. " +
            "CAMERA AND MOOD (87-94): a natural 35-50mm lens feel, smooth delayed follow, subtle handheld sway, gentle bloom on bright lights only, subtle vignette and film grain, cool shadows with warm lights. " +
            "STEP 4 CHECK: controls, score, high score, pause, restart and win or loss still work, and every main action has its own Web Audio sound and a small pooled particle burst; audio starts after the first tap. Realism never changes the rules of the game or hides what the player must see. " +
            "STEP 5 OPTIMIZE (99): set the pixel ratio to Math.min(window.devicePixelRatio || 1, 1.5), reuse geometry, buffers, objects and pre-rendered textures, simplify or skip far objects, and hold 30-60 fps in an Android WebView. Drop an effect before dropping the frame rate. " +
            "GENRE PRESETS. Bike, car or rickshaw, especially a wet night road: puddles, headlights, body lean, cracked road, tyre marks, street lamps. " +
            "Free Fire style battle royale or shooter: true 3D, virtual joystick with aim, fire, reload and crouch, shrinking safe zone, buildings, trees and crates as cover, muzzle flash, tracers, smoke, explosions, hit debris, screen shake, health and armor HUD, moving enemy AI. " +
            "Ghost or horror: dark night, uneven torch beam, light shafts, peeling plaster, dust motes. " +
            "Boat or water: waves, sky reflected in the water, wake and foam, wood grain, haze. " +
            "Board, card, puzzle and creative games: use materials, soft light and polish, and skip weather and camera shake. " +
            "ARCHITECTURE FIRST: before writing code, silently design a state machine MENU, PLAYING, PAUSED, GAMEOVER or WIN (adapt it for turn-based games), a fixed-step update with clamped dt, collision layers, and object pools for bullets, particles and obstacles. " +
            "Layout uses 100dvh with a 100vh fallback and touch-action: none, and fits a small portrait phone. " +
            "When 3D is asked, use raw WebGL with lighting, fog and a perspective camera, or a depth-sorted 3D canvas projection. " +
            "Big impacts get a short hit-stop, camera shake, particles and floating score or damage text; the sound engine adds a victory fanfare. " +
            "Keep the code compact enough to finish the whole file. "

    // ---------------- অনলাইনে AI-কে দেওয়া 3D নির্দেশ ----------------
    private val THREE_D_GUIDE =
        "THIS MUST BE A TRUE 3D GAME: real (x, y, z) world coordinates and a perspective camera that follows, orbits or looks around. A flat 2D or fake road-strip picture is not acceptable. " +
            "Choose one renderer. (A) Raw WebGL with getContext(webgl): small vertex and fragment shaders, per-vertex normals and colors, one directional light plus ambient, distance fog, depth test, your own perspective and lookAt matrices, static scenery packed into a few large buffers. " +
            "(B) A 3D projection engine on Canvas 2D: camera yaw, pitch and follow, near-plane clipping, backface culling, painter depth sorting of polygons, per-face lighting, fog and a perspective horizon. " +
            "Use no three.js or any other library and no CDN. If WebGL is unavailable, show a Bangla message instead of a blank screen. " +
            "Build solid 3D props for the theme (buildings with lit windows, textured roads or floors, trees, vehicles, characters, enemies), a sky gradient with clouds and mountains, and collisions in world space. " +
            "Controls: a virtual joystick or steering buttons, drag-to-look where the genre allows it, and large action buttons. " +
            "Keep a HUD with score, high score, lives or health, Pause and Restart. " +
            "If you are editing a previous game, keep its rendering approach unless the user asks to change it."

    /** 3D চাওয়া হয়েছে, বা ধরনটা 3D-তে ভালো মানায় (2D না বললে) */
    fun threeDGuide(request: String): String {
        val t = n(request)
        fun has(vararg keys: String): Boolean = keys.any { n(it) in t }
        if (is3d(request)) return THREE_D_GUIDE
        if (has("2d", "২ডি", "টুডি", "টু ডি")) return ""
        val friendly = has(
            "রেসিং", "রেস গেম", "racing", "শুটার", "শুটিং", "shooter", "shooting", "fps", "স্নাইপার", "sniper",
            "রানার", "runner", "প্লেন", "plane", "flight", "flying", "মেজ", "maze", "সিটি ড্রাইভ", "city drive",
            "ড্রাইভিং", "driving", "বাস গেম", "ট্রেন গেম", "ব্যাটল রয়্যাল", "battle royale", "free fire", "ফ্রি ফায়ার"
        )
        return if (friendly) THREE_D_GUIDE else ""
    }

    fun kind(text: String): String? {
        val t = n(text)
        fun has(vararg keys: String): Boolean = keys.any { n(it) in t }
        if (!has("বানাও", "বানিয়ে", "তৈরি কর", "কোড দাও", "কোড লিখ", "make", "create", "build")) return null
        if (has("python", "পাইথন", "kotlin", "কটলিন")) return null
        return when {
            is3d(text) && has("গেম", "game") && !isOtherCommand(text) -> gameKind(text)
            has("স্নেক", "snake") -> "snake"
            has("টিক ট্যাক", "টিক-ট্যাক", "tic tac", "tic-tac") -> "ttt"
            has("ক্যালকুলেটর", "calculator") -> "calc"
            has("html", "এইচটিএমএল", "ওয়েবসাইট", "website", "ফ্ল্যাপি", "flappy") -> "other"
            // "গেম" বলা থাকলেও মেসেজ/সার্চ/রিমাইন্ডারের কথা হলে গেম বানানো হবে না
            isOtherCommand(text) -> null
            has("গেম", "game") -> gameKind(text)
            // "গেম" না বললেও যে নামগুলো শুধু খেলাই বোঝায়
            has("লুডু", "ludo", "ক্যারম", "carrom", "সুডোকু", "sudoku", "দাবা খেলা", "chess", "ম্যাচ থ্রি", "ম্যাচ-৩", "match 3", "match-3", "ব্রিক ব্রেকার", "brick breaker") -> gameKind(text)
            is3d(text) && has("রেসিং", "racing", "শুটার", "shooter", "রানার", "runner", "মেজ", "maze", "ড্রাইভ", "drive", "flight") -> gameKind(text)
            else -> null
        }
    }

    /** মেসেজ, কল, সার্চ, রিমাইন্ডারের মতো অন্য কাজের কথা কি না */
    fun isOtherCommand(text: String): Boolean {
        val t = n(text)
        return listOf("মেসেজ", "message", "whatsapp", "হোয়াটসঅ্যাপ", "ইউটিউব", "youtube", "সার্চ", "মনে রাখ", "রিমাইন্ড", "কল কর").any { n(it) in t }
    }

    /** গেম বিল্ডারের অনুরোধ থেকে কোন অফলাইন টেমপ্লেট সবচেয়ে কাছের */
    fun gameKind(text: String): String {
        val t = n(text)
        fun has(vararg keys: String): Boolean = keys.any { n(it) in t }
        return when {
            // "রঙ বদলাও"-এর মতো বদলের কথা যেন কালারিং গেম না হয়, তাই শুধু পুরো নাম ধরা হয়
            has("কালারিং", "coloring", "colouring", "রং করার", "রঙ করার", "আঁকার গেম", "ড্রয়িং গেম", "drawing game") -> "color"
            has("hill climb", "hill racing", "হিল ক্লাইম্ব", "হিল রেসিং", "পাহাড়ি গাড়ি", "পাহাড়ে গাড়ি") -> "hill"
            has("subway", "সাবওয়ে", "endless runner", "এন্ডলেস", "রানার গেম", "runner game") -> "3drun"
            has("সিটি ড্রাইভ", "city drive") || (is3d(text) && has("সিটি", "city", "শহর", "ড্রাইভ", "drive", "রেসিং", "racing", "গাড়ি", "car")) -> "3d"
            is3d(text) && has("স্পেস", "space", "শুটার", "shooter") -> "3dspace"
            is3d(text) && has("রান", "run", "রানার") -> "3drun"
            has("স্নেক", "snake", "সাপ গেম", "সাপের গেম", "সাপ খেলা") -> "snake"
            has("টিক ট্যাক", "টিক-ট্যাক", "tic tac", "tic-tac") -> "ttt"
            has("রেসিং", "রেস গেম", "racing", "car race", "গাড়ি গেম", "গাড়ির গেম", "car game") -> "race"
            has("শুটিং", "শুটার", "shooting", "shooter", "free fire", "ফ্রি ফায়ার", "battle", "ব্যাটল") -> "3dspace"
            is3d(text) -> "3d"
            has("কুইজ", "quiz") -> "quiz"
            else -> "other"
        }
    }

    private fun page(body: String): String =
        "<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>" +
        "<style>body{background:#111;color:#fff;text-align:center;font-family:sans-serif}button{font-size:22px;padding:14px;margin:3px;min-width:64px;touch-action:manipulation}" +
        "*{-webkit-user-select:none;user-select:none;-webkit-tap-highlight-color:transparent}</style>" +
        "<script>function kotha(t,s){try{if(window.KothaBridge)KothaBridge.onGameEvent(t,s)}catch(e){}}" +
        "function best(k,s){try{var b=+localStorage.getItem(k)||0;if(s>b){localStorage.setItem(k,s);if(b>0||s>=10)kotha('highscore',s)}}catch(e){}}</script></head><body>" +
        body + "</body></html>"

    fun offline(kind: String): String = page(
        when (kind) {
            "race" -> game(kind, RACE_JS)
            "3d" -> game("city3d", CITY_JS)
            "3drun" -> game(kind, RUNNER_JS)
            "3dspace" -> game(kind, SPACE_JS)
            "hill" -> game(kind, HILL_JS)
            "color" -> game(kind, COLOR_JS)
            "ttt" -> """<h3 id='m'>X এর চাল</h3><div id='g'></div><button onclick='location.reload()'>আবার</button>
<script>var b=['','','','','','','','',''],p='X',over=false,w=['012','345','678','036','147','258','048','246'];
for(var i=0;i<9;i++){var c=document.createElement('button');c.textContent='·';c.onclick=(function(k,e){return function(){
if(b[k]||over)return;b[k]=p;e.textContent=p;over=w.some(function(l){return l.split('').every(function(j){return b[j]===p})});
if(over){m.textContent=p+' জিতেছে!';kotha('win',1);return}p=p==='X'?'O':'X';m.textContent=b.indexOf('')<0?'ড্র':p+' এর চাল'}})(i,c);
g.appendChild(c);if(i%3===2)g.appendChild(document.createElement('br'))}</script>"""
            "quiz" -> """<h3 id='s'></h3><h2 id='q'></h2><div id='o'></div>
<script>var Q=[['বাংলাদেশের রাজধানী কোনটি?',['ঢাকা','চট্টগ্রাম','খুলনা'],0],['বাংলাদেশের জাতীয় ফুল কোনটি?',['গোলাপ','শাপলা','পদ্ম'],1],
['সূর্য কোন দিকে ওঠে?',['পশ্চিম','উত্তর','পূর্ব'],2],['এক বছরে কত মাস?',['১০','১২','১৪'],1],['পানির রাসায়নিক সংকেত কী?',['H2O','CO2','O2'],0]],i=0,n=0;
function show(){o.innerHTML='';if(i>=Q.length){q.textContent='শেষ! তুমি '+n+'/'+Q.length+' পেয়েছো';s.textContent='';add('আবার খেলো',function(){i=0;n=0;show()});if(n>=4)kotha('win',n);return}
s.textContent='প্রশ্ন '+(i+1)+'/'+Q.length+' | স্কোর '+n;q.textContent=Q[i][0];Q[i][1].forEach(function(a,k){add(a,function(){if(k===Q[i][2])n++;i++;show()})})}
function add(t,f){var b=document.createElement('button');b.textContent=t;b.style.display='block';b.style.width='90%';b.style.margin='8px auto';b.onclick=f;o.appendChild(b)}
show()</script>"""
            "calc" -> """<h3>ক্যালকুলেটর</h3><input id='d' readonly style='font-size:28px;width:90%'><div id='k'></div>
<script>'789/456*123-0.=+C'.split('').forEach(function(x,i){var b=document.createElement('button');b.textContent=x;
b.onclick=function(){if(x==='C')d.value='';else if(x==='='){try{d.value=String(Function('return '+d.value)())}catch(e){d.value='ভুল'}}else d.value+=x};
k.appendChild(b);if(i%4===3)k.appendChild(document.createElement('br'))})</script>"""
            else -> """<h3 id='s'>স্কোর 0</h3><canvas id='c' width='300' height='300' style='background:#222'></canvas><br>
<button onclick='go(0,-1)'>▲</button><br><button onclick='go(-1,0)'>◀</button><button onclick='go(0,1)'>▼</button><button onclick='go(1,0)'>▶</button>
<script>var x=c.getContext('2d'),a,v,f,n;function reset(){a=[[7,7]];v=[1,0];f=[11,7];n=0;s.textContent='স্কোর 0'}
function go(i,j){if(i!==-v[0]||j!==-v[1])v=[i,j]}
function hit(p){return a.some(function(q){return q[0]===p[0]&&q[1]===p[1]})}
reset();setInterval(function(){var h=[(a[0][0]+v[0]+15)%15,(a[0][1]+v[1]+15)%15];if(hit(h)){best('snake',n);reset()}else{a.unshift(h);
if(h[0]===f[0]&&h[1]===f[1]){s.textContent='স্কোর '+(++n);do{f=[Math.random()*15|0,Math.random()*15|0]}while(hit(f))}else a.pop()}
x.clearRect(0,0,300,300);x.fillStyle='red';x.fillRect(f[0]*20,f[1]*20,19,19);x.fillStyle='lime';a.forEach(function(q){x.fillRect(q[0]*20,q[1]*20,19,19)})},180)</script>"""
        }
    )

    // ---------------- অফলাইন গেম: সবার সাধারণ অংশ (HUD, শব্দ, কণা, দৃশ্য), তারপর প্রতিটি গেম ----------------
    private fun game(key: String, script: String): String =
        GAME_KIT + "<script>var G_KEY='" + key + "';\n" + script + "</script>"

    private val GAME_KIT = """<style>
html,body{margin:0;padding:0;height:100%;overflow:hidden;background:#0a0a16}body{display:flex;flex-direction:column}
#hud{display:flex;gap:5px;padding:5px 6px}
.chip{flex:1;min-width:0;background:#181833;border:1px solid #4b36a8;border-radius:11px;padding:3px 0;font-size:11px;color:#b9c2ff}
.chip b{display:block;font-size:17px;color:#fff;white-space:nowrap}
.ic{width:42px;margin:0;padding:0;min-width:0;font-size:17px;border-radius:11px;border:1px solid #4b36a8;background:#181833;color:#fff}
#stage{flex:1;min-height:0;position:relative;overflow:hidden}
#c{position:absolute;left:0;top:0;width:100%;height:100%;touch-action:none}
#pads{display:flex;gap:8px;padding:8px 8px 12px;touch-action:none}
#pads button{flex:1;min-width:0;height:62px;margin:0;padding:0;font-size:22px;font-weight:bold;border-radius:18px;border:2px solid #00e5ff;background:#0d2a36;color:#fff;touch-action:none}
#pads button.on{background:#00e5ff;color:#001014}
#panel{position:absolute;left:10%;right:10%;top:18%;padding:16px;border-radius:20px;background:rgba(14,12,36,.94);border:2px solid #ff2e93}
#panel h2{margin:0 0 8px}#panel p{margin:0 0 12px;color:#cfd6ff;font-size:15px;line-height:1.5}
#panel button{width:100%;margin:4px 0;padding:12px;border:0;border-radius:14px;background:#ff2e93;color:#fff;font-weight:bold;font-size:18px}
#panel #pr{background:#33285e}
</style>
<div id='hud'><div class='chip'>স্কোর<b id='sc'>0</b></div><div class='chip'>সেরা<b id='hs'>0</b></div><div class='chip'>কয়েন<b id='cn'>0</b></div><div class='chip'><span id='xl'>জীবন</span><b id='xv'></b></div><button class='ic' id='bp'>⏸</button><button class='ic' id='ra'>↻</button></div>
<div id='stage'><canvas id='c'></canvas><div id='panel'><h2 id='pt'></h2><p id='pp'></p><button id='pb'></button><button id='pr'>নতুন করে শুরু</button></div></div>
<div id='pads'></div>
<script>
function E(i){return document.getElementById(i)}
var cv=E('c'),x=cv.getContext('2d'),W=360,H=560,K=1,DPR=1,lw=0,lh=0;
var A,engO,engG,held={},parts=[],pops=[],shake=0,flash=0,G,score=0,coins=0,hi=0,startHi=0,over=true,paused=false,started=false,won=false,overAt=0,last=0,T=0;
function rnd(a,b){return a+Math.random()*(b-a)}
function clamp(v,a,b){return v<a?a:v>b?b:v}
function audio(){try{A=A||new(window.AudioContext||window.webkitAudioContext)();if(A.state!='running')A.resume()}catch(e){}}
function tone(f,l,type,to,vol,when){if(!A)return;try{var t=A.currentTime+(when||0),o=A.createOscillator(),g=A.createGain();o.type=type||'sine';o.frequency.setValueAtTime(f,t);if(to)o.frequency.exponentialRampToValueAtTime(to,t+l);
g.gain.setValueAtTime(vol||.07,t);g.gain.exponentialRampToValueAtTime(.001,t+l);o.connect(g);g.connect(A.destination);o.start(t);o.stop(t+l)}catch(e){}}
function noise(l,vol){if(!A)return;try{var n=Math.floor(A.sampleRate*l),b=A.createBuffer(1,n,A.sampleRate),d=b.getChannelData(0);for(var i=0;i<n;i++)d[i]=(Math.random()*2-1)*(1-i/n);var s=A.createBufferSource(),g=A.createGain();s.buffer=b;g.gain.value=vol||.15;s.connect(g);g.connect(A.destination);s.start()}catch(e){}}
function engine(f){if(!A)return;try{if(!engO){engO=A.createOscillator();engG=A.createGain();engO.type='sawtooth';engG.gain.value=0;engO.connect(engG);engG.connect(A.destination);engO.start()}
engG.gain.value=f>0?.018:0;if(f>0)engO.frequency.value=f}catch(e){}}
var sfx={coin:function(){tone(990,.08,'square',0,.05);tone(1480,.14,'square',0,.05,.07)},jump:function(){tone(330,.18,'square',900,.05)},shoot:function(){tone(1300,.07,'square',300,.025)},
crash:function(){noise(.4,.22);tone(170,.35,'sawtooth',40,.1)},boom:function(){noise(.22,.1)},win:function(){[523,659,784,1047].forEach(function(f,i){tone(f,.22,'square',0,.06,i*.13)})}};
function burst(px,py,col,n,pow,grav){for(var i=0;i<n&&parts.length<160;i++){var a=rnd(0,6.283),v=rnd(.3,1)*(pow||160);parts.push({x:px,y:py,u:Math.cos(a)*v,v:Math.sin(a)*v,l:rnd(.35,.8),c:col,s:rnd(2,5),g:grav===undefined?220:grav})}}
function puff(px,py,col,u,v){if(parts.length<160)parts.push({x:px,y:py,u:u+rnd(-20,20),v:v+rnd(-20,20),l:.45,c:col,s:rnd(3,7),g:-30,soft:true})}
function pop(px,py,t,col){if(pops.length<12)pops.push({x:px,y:py,t:t,c:col||'#ffe600',l:.9})}
function hud(){E('sc').textContent=score;E('hs').textContent=hi;E('cn').textContent=coins;E('xv').textContent=G.extra()}
function addScore(n){score+=n;if(score>hi){hi=score;try{localStorage.setItem(G.key,hi)}catch(e){}}if(!won&&G.goal&&score>=G.goal){won=true;pop(W/2,H*.3,'🎉 জিতে গেছো!','#7cff6b');sfx.win();kotha('win',score)}}
function record(){if(score>startHi&&(startHi>0||score>=10)){startHi=score;kotha('highscore',score)}}
function show(title,text,label,again){E('pt').textContent=title;E('pp').textContent=text;E('pb').textContent=label;E('pr').style.display=again?'block':'none';E('panel').style.display='block'}
function hide(){E('panel').style.display='none'}
function end(title){if(over)return;over=true;overAt=Date.now();held={};engine(0);var fresh=score>startHi;record();show(title||'গেম শেষ!','স্কোর '+score+' • কয়েন '+coins+(fresh?' • নতুন সেরা! 🏆':''),'আবার খেলো',false)}
function reset(){if(started&&!over)record();try{hi=+localStorage.getItem(G.key)||0}catch(e){hi=0}startHi=hi;score=0;coins=0;parts=[];pops=[];shake=0;flash=0;T=0;last=0;over=false;paused=false;started=true;won=false;held={};E('bp').textContent='⏸';hide();G.init();hud()}
function pause(){if(over||paused)return;paused=true;held={};engine(0);E('bp').textContent='▶';show('বিরতি','খেলা থেমে আছে','চালিয়ে যাও',true)}
function resume(){paused=false;last=0;E('bp').textContent='⏸';hide()}
function fit(){var s=E('stage');lw=s.clientWidth;lh=s.clientHeight;if(!lw||!lh)return;DPR=Math.min(window.devicePixelRatio||1,1.5);K=Math.min(lw/360,lh/420);W=lw/K;H=lh/K;cv.width=Math.round(lw*DPR);cv.height=Math.round(lh*DPR);if(G.size)G.size()}
function tap(b,f){b.addEventListener('pointerdown',function(e){e.preventDefault();audio();f()})}
function pad(id,label,down){var b=document.createElement('button');b.textContent=label;E('pads').appendChild(b);
b.addEventListener('pointerdown',function(e){e.preventDefault();audio();try{b.setPointerCapture(e.pointerId)}catch(z){}b.classList.add('on');held[id]=true;if(down&&!over&&!paused)down()});
['pointerup','pointercancel','lostpointercapture'].forEach(function(t){b.addEventListener(t,function(){b.classList.remove('on');held[id]=false})})}
function pos(e){var r=cv.getBoundingClientRect();return [(e.clientX-r.left)/K,(e.clientY-r.top)/K]}
function frame(now){requestAnimationFrame(frame);var s=E('stage');if(s.clientWidth!=lw||s.clientHeight!=lh)fit();
var dt=last?Math.min(.05,(now-last)/1000):.016;last=now;
if(!paused){T+=dt;if(!over){G.update(dt);hud()}
parts.forEach(function(p){p.x+=p.u*dt;p.y+=p.v*dt;p.v+=p.g*dt;p.l-=dt});parts=parts.filter(function(p){return p.l>0});
pops.forEach(function(p){p.y-=40*dt;p.l-=dt});pops=pops.filter(function(p){return p.l>0});shake=Math.max(0,shake-30*dt);flash=Math.max(0,flash-2*dt)}
x.setTransform(K*DPR,0,0,K*DPR,0,0);x.save();if(shake>0&&!paused)x.translate(rnd(-shake,shake),rnd(-shake,shake));G.draw();
parts.forEach(function(p){x.globalAlpha=clamp(p.l*2,0,p.soft?.45:1);x.fillStyle=p.c;x.beginPath();x.arc(p.x,p.y,p.s,0,7);x.fill()});
x.textAlign='center';x.font='bold 20px sans-serif';x.lineWidth=4;x.strokeStyle='rgba(0,0,0,.6)';pops.forEach(function(p){x.globalAlpha=clamp(p.l*2,0,1);x.strokeText(p.t,p.x,p.y);x.fillStyle=p.c;x.fillText(p.t,p.x,p.y)});
x.globalAlpha=1;x.restore();if(flash>0){x.fillStyle='rgba(255,40,80,'+flash*.5+')';x.fillRect(0,0,W,H)}}
// ---- দৃশ্য: আকাশ, মেঘ, পাহাড়, শহর, গাছ, ঘর ----
var THEMES=[{sky:['#2f8fe8','#9fd8ff','#e8f7ff'],far:'#7fa8c9',near:'#4f7f9e',orb:'#fff3a0',night:false},
{sky:['#3a1c71','#d76d77','#ffcf87'],far:'#8a4f7d',near:'#5b2c63',orb:'#ffb347',night:false},
{sky:['#050518','#221052','#6a1b8a'],far:'#1d1648',near:'#120c30',orb:'#f4f1ff',night:true}];
function sky(th,hor){var g=x.createLinearGradient(0,0,0,hor);g.addColorStop(0,th.sky[0]);g.addColorStop(.6,th.sky[1]);g.addColorStop(1,th.sky[2]);x.fillStyle=g;x.fillRect(-20,-20,W+40,hor+22);
if(th.night){x.fillStyle='#fff';for(var i=0;i<50;i++){x.globalAlpha=.4+.6*Math.abs(Math.sin(T+i));x.fillRect((i*97)%W,(i*53)%(hor*.8),1.5,1.5)}x.globalAlpha=1}
x.save();x.shadowColor=th.orb;x.shadowBlur=30;x.fillStyle=th.orb;x.beginPath();x.arc(W*.78,hor*.35,22,0,7);x.fill();x.restore()}
function cloud(cx,cy,s,a){x.globalAlpha=a||.9;x.fillStyle='#fff';x.beginPath();x.arc(cx,cy,14*s,0,7);x.arc(cx+17*s,cy-8*s,18*s,0,7);x.arc(cx+36*s,cy,13*s,0,7);x.arc(cx+18*s,cy+5*s,14*s,0,7);x.fill();x.globalAlpha=1}
function clouds(hor,off,th){for(var i=0;i<5;i++){var cx=((i*137-off*(1+i%3*.4))%(W+160)+W+160)%(W+160)-90;cloud(cx,hor*(.14+(i*.17)%.55),.6+(i%3)*.25,th.night?.18:.85)}}
function ridge(base,amp,off,col,seed){x.fillStyle=col;x.beginPath();x.moveTo(-20,base+2);for(var px=-20;px<=W+20;px+=12){var u=px+off;x.lineTo(px,base-amp*(.55+.28*Math.sin(u*.017+seed)+.17*Math.sin(u*.041+seed*3)))}x.lineTo(W+20,base+2);x.fill()}
function skyline(base,off,col,lit){var step=34,first=Math.floor(off/step);for(var i=-1;i<W/step+2;i++){var n=first+i,h=28+((n*n*37+n*11)%61+61)%61,px=i*step-(off-first*step);x.fillStyle=col;x.fillRect(px,base-h,step-4,h+2);
if(lit){x.fillStyle='#ffe58a';for(var r=0;r<h/11-1;r++)for(var k=0;k<3;k++)if(((n*7+r*3+k*5)%4+4)%4==0)x.fillRect(px+5+k*8,base-h+6+r*11,4,5)}}}
function shadow(cx,cy,rx,ry){x.save();x.translate(cx,cy);x.scale(1,ry/rx);var g=x.createRadialGradient(0,0,0,0,0,rx);g.addColorStop(0,'rgba(0,0,0,.5)');g.addColorStop(1,'rgba(0,0,0,0)');x.fillStyle=g;x.beginPath();x.arc(0,0,rx,0,7);x.fill();x.restore()}
function disc(px,py,r,col){x.fillStyle=col;x.beginPath();x.arc(px,py,r,0,7);x.fill()}
function box(px,py,w,h,r,col){x.fillStyle=col;x.beginPath();x.moveTo(px+r,py);x.arcTo(px+w,py,px+w,py+h,r);x.arcTo(px+w,py+h,px,py+h,r);x.arcTo(px,py+h,px,py,r);x.arcTo(px,py,px+w,py,r);x.closePath();x.fill()}
function tree(px,py,s){shadow(px,py,38*s,9*s);x.fillStyle='#6b4226';x.fillRect(px-6*s,py-48*s,12*s,48*s);x.fillStyle='#8a5a34';x.fillRect(px-6*s,py-48*s,4*s,48*s);
disc(px,py-62*s,32*s,'#1f6b34');disc(px-18*s,py-76*s,23*s,'#2b8a3e');disc(px+17*s,py-80*s,24*s,'#2f9e44');disc(px,py-99*s,22*s,'#51b85a');disc(px-8*s,py-105*s,8*s,'#8ad48a')}
var WALL=['#e8735a','#f2b84b','#5aa9e6','#9b7ede','#5cc8a1','#ef7fa8'],ROOF=['#8c2f39','#7a4a1d','#1d4e89','#4b2e83','#1f6f54','#8e2c5a'];
function house(px,py,s,k,night){var c=k%6,w=100*s,h=(86+(k%3)*30)*s;shadow(px,py,66*s,11*s);x.fillStyle=WALL[c];x.fillRect(px-w/2,py-h,w,h);x.fillStyle='rgba(0,0,0,.22)';x.fillRect(px+w*.22,py-h,w*.28,h);
x.fillStyle=ROOF[c];x.beginPath();x.moveTo(px-w*.6,py-h);x.lineTo(px,py-h-36*s);x.lineTo(px+w*.6,py-h);x.fill();
for(var r=0;r<Math.floor(h/(30*s))-1;r++)for(var i=0;i<2;i++){var wx=px-w*.34+i*w*.44,wy=py-h+10*s+r*30*s;x.fillStyle=night?'#ffe58a':'#cdeeff';x.fillRect(wx,wy,w*.22,18*s);x.fillStyle=ROOF[c];x.fillRect(wx+w*.1,wy,1.5*s,18*s)}
x.fillStyle='#4a2c1a';x.fillRect(px-11*s,py-28*s,22*s,28*s);disc(px+5*s,py-13*s,2*s,'#ffd54a')}
function lamp(px,py,s,side,night){x.fillStyle='#55607a';x.fillRect(px-2.5*s,py-135*s,5*s,135*s);x.fillRect(px-(side>0?30*s:0),py-135*s,30*s,4*s);var bx=px-side*28*s;if(night){var g=x.createRadialGradient(bx,py-128*s,0,bx,py-128*s,34*s);g.addColorStop(0,'rgba(255,230,140,.75)');g.addColorStop(1,'rgba(255,230,140,0)');disc(bx,py-128*s,34*s,g)}disc(bx,py-128*s,6*s,'#fff2b0')}
function coin(px,py,r){var w=r*(.25+.75*Math.abs(Math.cos(T*4)));x.save();x.shadowColor='#ffd000';x.shadowBlur=10;x.fillStyle='#ffc400';x.beginPath();x.ellipse(px,py,w,r,0,0,7);x.fill();x.restore();x.fillStyle='#fff3a0';x.beginPath();x.ellipse(px,py,w*.55,r*.6,0,0,7);x.fill()}
function start(game){G=game;G.build();fit();
try{hi=+localStorage.getItem(G.key)||0}catch(e){}G.init();hud();show(G.title,G.help,'▶ খেলা শুরু',false);
tap(E('ra'),reset);tap(E('bp'),function(){if(paused)resume();else pause()});
E('pb').addEventListener('click',function(){audio();if(paused)resume();else if(Date.now()-overAt>250)reset()});E('pr').addEventListener('click',reset);
document.addEventListener('visibilitychange',function(){if(document.hidden){pause();engine(0)}});requestAnimationFrame(frame)}
</script>"""

    private val RACE_JS = """var px,tx,speed,dist,lives,safe,nitro,cars,items,props,specks,spawnC,spawnI,curve,curveTo,ct,drag=null,hor,base,acc2;
var CAR=['#e53935','#fdd835','#8e24aa','#43a047','#fb8c00','#eceff1'],LN=[-.62,0,.62],FAR=70;
function s_(z){return 7/(z+7)}
function rx(wx,s){return W/2+wx*s*168+curve*(1-s)*(1-s)*150}
function ry(s){return hor+(base-hor)*s}
function theme(){return THEMES[Math.floor(dist/600)%3]}
function car(cx,cy,s,col,me){var w=78*s,h=58*s;shadow(cx,cy,w*.72,12*s);
x.fillStyle='#111';x.fillRect(cx-w*.52,cy-h*.34,w*.2,h*.34);x.fillRect(cx+w*.32,cy-h*.34,w*.2,h*.34);
box(cx-w/2,cy-h*.72,w,h*.56,9*s,col);x.fillStyle='rgba(255,255,255,.25)';x.fillRect(cx-w*.42,cy-h*.68,w*.84,h*.08);
box(cx-w*.34,cy-h*1.08,w*.68,h*.44,11*s,col);box(cx-w*.27,cy-h*1.0,w*.54,h*.27,6*s,'#1b2a44');x.fillStyle='rgba(160,220,255,.4)';x.fillRect(cx-w*.22,cy-h*.97,w*.16,h*.2);
x.fillStyle='rgba(0,0,0,.28)';x.fillRect(cx-w/2,cy-h*.3,w,h*.1);
var on=me&&held.brake;x.save();if(on){x.shadowColor='#f00';x.shadowBlur=18}x.fillStyle=on?'#ff3030':'#b71c1c';x.fillRect(cx-w*.43,cy-h*.54,w*.18,h*.12);x.fillRect(cx+w*.25,cy-h*.54,w*.18,h*.12);x.restore();
x.fillStyle='#f5f5f5';x.fillRect(cx-w*.14,cy-h*.44,w*.28,h*.12)}
function road(th){var step=3;for(var y=hor;y<H+step;y+=step){var s=Math.max(.02,(y+1.5-hor)/(base-hor)),z=7/s-7,m=z+dist,a=Math.floor(m/3)%2,l=rx(-1,s),r=rx(1,s),w=r-l;
x.fillStyle=th.night?(a?'#14361f':'#17401f'):(a?'#3f9b45':'#4cad4f');x.fillRect(-20,y,W+40,step+.6);
x.fillStyle=a?'#a1774c':'#8f6941';x.fillRect(l-w*.14,y,w*1.28,step+.6);
x.fillStyle=a?'#e53935':'#fafafa';x.fillRect(l-w*.05,y,w*1.1,step+.6);
x.fillStyle=a?'#4a4d55':'#45484f';x.fillRect(l,y,w,step+.6);
x.fillStyle='#fafafa';x.fillRect(l+w*.025,y,w*.012,step+.6);x.fillRect(r-w*.037,y,w*.012,step+.6);
if(Math.floor(m/2.2)%2){x.fillStyle='#ffe082';x.fillRect(rx(-.31,s)-w*.007,y,w*.014,step+.6);x.fillRect(rx(.31,s)-w*.007,y,w*.014,step+.6)}}
specks.forEach(function(p){var z=((p.z-dist)%30+30)%30,s=s_(z);x.fillStyle=p.d?'rgba(0,0,0,.35)':'rgba(255,255,255,.18)';x.fillRect(rx(p.x,s),ry(s),3.2*s,2*s+.4)})}
function hit(){if(safe>0)return;lives--;safe=1.8;shake=13;flash=.6;speed*=.35;sfx.crash();burst(rx(px,1),ry(1)-30,'#ff9100',30,230);burst(rx(px,1),ry(1)-30,'#777',14,90,-60);try{navigator.vibrate(60)}catch(e){}if(lives<=0){lives=0;hud();end('গাড়ি ভেঙে গেছে!')}}
start({key:G_KEY,title:'🏎️ হাইওয়ে রেস',help:'◀ ▶ চেপে বা আঙুল টেনে চালাও। ব্রেক দিয়ে গতি কমাও, নাইট্রোতে ছুটে যাও। কয়েন তোলো, গাড়িতে ধাক্কা খেও না!',goal:600,
extra:function(){return '♥♥♥'.slice(0,lives)||'0'},
build:function(){pad('left','◀');pad('brake','ব্রেক');pad('nitro','🔥');pad('right','▶');
cv.addEventListener('pointerdown',function(e){e.preventDefault();audio();drag={id:e.pointerId,x:pos(e)[0],p:px}});
cv.addEventListener('pointermove',function(e){if(drag&&e.pointerId===drag.id)tx=clamp(drag.p+(pos(e)[0]-drag.x)/150,-.92,.92)});
['pointerup','pointercancel'].forEach(function(t){cv.addEventListener(t,function(){drag=null;tx=null})})},
size:function(){hor=H*.34;base=H-18},
init:function(){px=0;tx=null;speed=14;dist=0;lives=3;safe=0;nitro=100;cars=[];items=[];props=[];specks=[];spawnC=1.2;spawnI=.8;curve=0;curveTo=0;ct=3;acc2=0;
for(var i=0;i<150;i++)specks.push({x:rnd(-.96,.96),z:rnd(0,30),d:i%2});
for(var k=0;k<24;k++){var side=k%2?1:-1,kind=['house','tree','tree','house','lamp','tree'][Math.floor(k/2)%6];props.push({z:Math.floor(k/2)*6+(k%2)*2,side:side,kind:kind,k:k,x:side*(kind=='lamp'?1.28:kind=='tree'?rnd(1.5,1.75):rnd(1.95,2.3))})}},
update:function(dt){var nit=held.nitro&&nitro>0,max=nit?52:Math.min(36,24+dist/200);if(nit)nitro=Math.max(0,nitro-28*dt);else nitro=Math.min(100,nitro+4*dt);
var target=held.brake?9:max;speed+=(target-speed)*Math.min(1,dt*(held.brake?2.6:1.1));var d=speed*dt;dist+=d;acc2+=d;while(acc2>=5){acc2-=5;addScore(1)}
var steer=(held.right?1:0)-(held.left?1:0);if(steer)px=clamp(px+steer*1.7*dt,-.92,.92);else if(tx!==null)px+=(tx-px)*Math.min(1,dt*12);
ct-=dt;if(ct<0){ct=rnd(3,6);curveTo=[-.8,0,0,.8][Math.floor(rnd(0,4))]}curve+=(curveTo-curve)*dt*.8;
engine(45+speed*3.2+(nit?40:0));safe=Math.max(0,safe-dt);
spawnC-=d/22;if(spawnC<=0){spawnC=clamp(1.25-dist/5000,.75,1.25);var l=Math.floor(rnd(0,3));cars.push({x:LN[l],z:FAR,v:rnd(7,13),c:CAR[Math.floor(rnd(0,6))]})}
spawnI-=d/16;if(spawnI<=0){spawnI=rnd(.9,1.6);var L=LN[Math.floor(rnd(0,3))];if(Math.random()<.14)items.push({x:L,z:FAR,ramp:true});else for(var i=0;i<4;i++)items.push({x:L,z:FAR+i*2.6})}
cars.forEach(function(c){c.z-=(speed-c.v)*dt;if(c.z<.9&&c.z>-1&&Math.abs(c.x-px)<.34)hit();if(!c.done&&c.z<-1.2){c.done=true;addScore(5);pop(rx(px,1),ry(1)-90,'+5','#7df9ff');if(Math.abs(c.x-px)<.6){nitro=Math.min(100,nitro+15);pop(W/2,H*.5,'কাছ ঘেঁষে! +নাইট্রো','#ff8a65')}}});
items.forEach(function(o){o.z-=d;if(!o.got&&o.z<1&&o.z>-1.2&&Math.abs(o.x-px)<.3){o.got=true;if(o.ramp){speed=54;nitro=100;shake=5;tone(200,.5,'sawtooth',900,.06);pop(W/2,H*.5,'⚡ স্পিড বুস্ট!','#00e5ff')}else{coins++;addScore(10);sfx.coin();pop(rx(px,1),ry(1)-80,'+10')}}});
props.forEach(function(p){p.z-=d;if(p.z<-3)p.z+=72});
cars=cars.filter(function(c){return c.z>-4&&c.z<FAR+5});items=items.filter(function(o){return o.z>-3&&!o.got});
if(nit||held.brake){var bx=rx(px,1),by=ry(1)-6;if(nit){puff(bx-18,by,'#00e5ff',0,140);puff(bx+18,by,'#ff9100',0,140)}else{puff(bx-30,by,'#ddd',-30,60);puff(bx+30,by,'#ddd',30,60)}}},
draw:function(){var th=theme();sky(th,hor);clouds(hor,dist*.25+T*6,th);ridge(hor,62,-curve*60+40,th.far,1);skyline(hor,dist*.1-curve*90+500,th.near,th.night||th===THEMES[1]);road(th);
var all=props.map(function(p){return {z:p.z,p:p}}).concat(cars.map(function(c){return {z:c.z,c:c}}),items.map(function(o){return {z:o.z,o:o}}));all.push({z:0,me:true});
all.sort(function(a,b){return b.z-a.z});all.forEach(function(q){if(q.z<-2.5||q.z>FAR)return;var s=s_(q.z),y=ry(s);
if(q.me){if(safe>0&&Math.floor(safe*10)%2)return;car(rx(px,1),ry(1),1,'#039be5',true)}
else if(q.p){var X=rx(q.p.x,s);if(q.p.kind=='house')house(X,y,s*1.25,q.p.k,th.night||th===THEMES[1]);else if(q.p.kind=='tree')tree(X,y,s*1.2);else lamp(X,y,s*1.2,q.p.side,th.night)}
else if(q.c)car(rx(q.c.x,s),y,s,q.c.c,false);
else if(q.o.ramp){var X2=rx(q.o.x,s);x.fillStyle='#00e5ff';for(var i=0;i<3;i++){x.globalAlpha=.9-i*.25;x.beginPath();x.moveTo(X2-34*s,y-i*14*s);x.lineTo(X2,y-(i*14+13)*s);x.lineTo(X2+34*s,y-i*14*s);x.lineTo(X2,y-(i*14+6)*s);x.fill()}x.globalAlpha=1}
else{shadow(rx(q.o.x,s),y,14*s,4*s);coin(rx(q.o.x,s),y-22*s,15*s)}});
if(speed>38){x.strokeStyle='rgba(255,255,255,.45)';x.lineWidth=2;for(var i=0;i<14;i++){var sx=i%2?rnd(0,W*.2):rnd(W*.8,W),sy=rnd(hor,H);x.beginPath();x.moveTo(sx,sy);x.lineTo(sx+(sx-W/2)*.15,sy+(sy-hor)*.2);x.stroke()}}
box(10,10,104,12,6,'rgba(0,0,0,.45)');if(nitro>2)box(12,12,nitro,8,4,'#00e5ff');x.textAlign='left';x.font='bold 13px sans-serif';x.fillStyle='#fff';x.fillText(Math.round(speed*3.6)+' কিমি/ঘ',10,40)}});"""

    private val HILL_JS = """var car,fuel,things,nextI,camX,camY,airAng,lastA,airT,dist0,spin,emptyT;
function gy(px){var A=Math.min(62,6+Math.max(0,px-200)*.009);return A*(Math.sin(px*.008)+.35*Math.sin(px*.021+1.3)+.12*Math.sin(px*.047))}
function slope(px){return (gy(px+3)-gy(px-3))/6}
function SX(wx){return wx-camX}
function SY(wy){return H*.64-(wy-camY)}
function local(lx,ly){var c=Math.cos(car.a),s=Math.sin(car.a);return [car.x+lx*c-ly*s,car.y+lx*s+ly*c]}
function step(dt){var fx=0,fy=-600,tq=0,ground=0,gas=held.gas&&fuel>0,brake=held.brake;
[-30,30].forEach(function(off,i){var p=local(off,-14),sl=slope(p[0]),len=Math.sqrt(1+sl*sl),nx=-sl/len,ny=1/len,pen=(gy(p[0])+13-p[1])*ny;car.comp[i]=0;if(pen<=0)return;ground++;
var r=[p[0]-car.x-nx*13,p[1]-car.y-ny*13],vx=car.vx-car.w*r[1],vy=car.vy+car.w*r[0],vn=vx*nx+vy*ny,N=Math.max(0,90*pen-8*vn),tX=1/len,tY=sl/len,vt=vx*tX+vy*tY,F=-.25*vt;
if(gas&&vt<300)F+=300;if(brake){if(vt>15)F-=380;else if(vt>-130)F-=170}
var Fx=nx*N+tX*F,Fy=ny*N+tY*F;fx+=Fx;fy+=Fy;tq+=r[0]*Fy-r[1]*Fx;car.comp[i]=Math.min(7,pen)});
if(!ground){if(gas)tq+=2300;if(brake)tq-=2300;if(!gas&&!brake)tq-=car.w*900}
else{var tilt=car.a-Math.atan(slope(car.x));tq-=Math.atan2(Math.sin(tilt),Math.cos(tilt))*(ground==1?14000:4000)}
car.vx+=fx*dt;car.vy+=fy*dt;car.w+=tq/950*dt;car.w*=1-(ground?1.6:.5)*dt;car.w=clamp(car.w,-7,7);
car.x+=car.vx*dt;car.y+=car.vy*dt;car.a+=car.w*dt;car.ground=ground;
if(car.x<40){car.x=40;if(car.vx<0)car.vx=0}
var m=gy(car.x)+8;if(car.y<m){car.y=m;if(car.vy<0)car.vy=0}}
function fill(){while(nextI<car.x+W+300){var n=Math.round(nextI/260);if(n%4==0)things.push({x:nextI,y:gy(nextI)+26,fuel:true});else for(var i=0;i<5;i++)things.push({x:nextI+i*30,y:gy(nextI+i*30)+30+Math.sin(i/4*Math.PI)*28});nextI+=260}}
function wheel(w,comp){var p=local(w,-14+comp),sx=SX(p[0]),sy=SY(p[1]),m=local(w*.75,0);x.strokeStyle='#b0bec5';x.lineWidth=4;x.beginPath();x.moveTo(SX(m[0]),SY(m[1]));x.lineTo(sx,sy);x.stroke();
disc(sx,sy,13,'#1a1a1a');disc(sx,sy,6,'#cfd8dc');x.strokeStyle='#546e7a';x.lineWidth=2;for(var i=0;i<3;i++){var a=spin+i*2.09;x.beginPath();x.moveTo(sx,sy);x.lineTo(sx+Math.cos(a)*6,sy+Math.sin(a)*6);x.stroke()}}
start({key:G_KEY,title:'⛰️ হিল ক্লাইম্ব',help:'গ্যাস চেপে পাহাড় বাও, ব্রেকে থামো বা পেছাও। শূন্যে গ্যাস/ব্রেক দিয়ে গাড়ি ঘোরাও, ফ্লিপ করলে বোনাস। ফুয়েল ক্যান নিতে ভুলো না!',goal:500,
extra:function(){return Math.ceil(fuel)+'%'},
build:function(){E('xl').textContent='ফুয়েল';pad('brake','🛑 ব্রেক');pad('gas','⛽ গ্যাস')},
init:function(){car={x:120,y:gy(120)+29,vx:0,vy:0,a:0,w:0,ground:2,comp:[0,0]};fuel=100;things=[];nextI=420;camX=0;camY=car.y;airAng=0;lastA=0;airT=0;dist0=0;spin=0;emptyT=0;fill()},
update:function(dt){for(var i=0;i<6;i++)step(dt/6);
fuel=Math.max(0,fuel-(held.gas?4.2:1.6)*dt);spin+=car.vx*dt/13;engine(40+Math.abs(car.vx)*.28+(held.gas?25:0));
var m=Math.floor((car.x-120)/20);while(m>dist0){dist0++;addScore(1)}
if(car.ground){if(airT>.25){var flips=Math.floor((Math.abs(airAng)+1.2)/6.283);if(flips){addScore(100*flips);coins+=5*flips;pop(W/2,H*.35,'ফ্লিপ! +'+100*flips,'#7df9ff');sfx.win()}burst(SX(car.x),SY(car.y-26),'#a1774c',12,90)}airAng=0;airT=0}else{airAng+=car.a-lastA;airT+=dt}lastA=car.a;
if(held.gas&&car.ground&&Math.random()<.5){var b=local(-40,-22);puff(SX(b[0]),SY(b[1]),'#c49a6c',-80,-20)}
things.forEach(function(o){if(!o.got&&Math.abs(o.x-car.x)<42&&Math.abs(o.y-car.y)<42){o.got=true;if(o.fuel){fuel=100;tone(440,.25,'triangle',880,.1);pop(SX(o.x),SY(o.y)-20,'ফুয়েল ভরা!','#7cff6b')}else{coins++;addScore(10);sfx.coin();pop(SX(o.x),SY(o.y)-14,'+10')}}});
things=things.filter(function(o){return !o.got&&o.x>car.x-500});fill();
camX+=(car.x-W*.32-camX)*Math.min(1,dt*8);camY+=(car.y-camY)*Math.min(1,dt*3);
var h=local(-4,30);if(h[1]<gy(h[0])){shake=12;flash=.6;sfx.crash();burst(SX(h[0]),SY(h[1]),'#ff9100',30,220);end('উল্টে গেছো!');return}
if(fuel<=0){emptyT+=dt;if(Math.abs(car.vx)<20||emptyT>6)end('ফুয়েল শেষ!')}else emptyT=0},
draw:function(){var th=THEMES[Math.floor(Math.max(0,car.x)/6000)%3],hor=H*.72;sky(th,H);clouds(H*.6,camX*.08+T*7,th);
ridge(hor-40,150,camX*.12,th.far,2);ridge(hor+20,110,camX*.3,th.near,5);
var i0=Math.floor(camX*.6/150);for(var i=i0-1;i<i0+W/150+3;i++){var bx=i*150-camX*.6,by=SY(gy(bx+camX))+30;if(i%3==0)house(bx,by,.55,((i%18)+18)%18,th.night);else tree(bx,by,.55+((i%3)+3)%3*.12)}
x.beginPath();x.moveTo(-20,H+20);for(var sx=-20;sx<=W+20;sx+=8)x.lineTo(sx,SY(gy(sx+camX)));x.lineTo(W+20,H+20);x.closePath();var g=x.createLinearGradient(0,H*.5,0,H);g.addColorStop(0,'#a8703f');g.addColorStop(1,'#4e2f1b');x.fillStyle=g;x.fill();
var s0=Math.floor(camX/37);for(var k=s0;k<s0+W/37+2;k++){var dx=k*37-camX,dy=SY(gy(k*37));disc(dx,dy+30+(k*53%90+90)%90,2+(k%3+3)%3,'rgba(0,0,0,.22)');disc(dx+15,dy+60+(k*31%110+110)%110,3,'rgba(255,220,170,.18)')}
x.lineWidth=12;x.strokeStyle='#3f9b45';x.beginPath();for(var s2=-20;s2<=W+20;s2+=8){var yy=SY(gy(s2+camX))+4;if(s2<0&&s2<=-20)x.moveTo(s2,yy);else x.lineTo(s2,yy)}x.stroke();x.lineWidth=4;x.strokeStyle='#7ed36b';x.stroke();
things.forEach(function(o){var a=SX(o.x),b=SY(o.y);if(a<-30||a>W+30)return;if(o.fuel){shadow(a,SY(gy(o.x)),16,4);box(a-13,b-17,26,32,5,'#e53935');x.fillStyle='#fff';x.fillRect(a-8,b-6,16,12);x.fillStyle='#b71c1c';x.fillRect(a-6,b-23,12,7);x.textAlign='center';x.font='bold 11px sans-serif';x.fillText('F',a,b+4)}else coin(a,b,10)});
shadow(SX(car.x),SY(gy(car.x)),46,8);wheel(-30,car.comp[0]);wheel(30,car.comp[1]);
x.save();x.translate(SX(car.x),SY(car.y));x.rotate(-car.a);box(-42,-12,84,22,8,'#e53935');box(-26,-30,40,22,8,'#ff7043');x.fillStyle='#b3e5fc';x.fillRect(-2,-26,12,13);
disc(-14,-26,8,'#ffcc80');x.fillStyle='#1565c0';x.beginPath();x.arc(-14,-28,9,Math.PI,0);x.fill();disc(-11,-26,1.5,'#222');disc(39,-2,4,'#fff59d');x.fillStyle='rgba(255,255,255,.3)';x.fillRect(-38,-9,76,4);x.restore();
box(10,10,124,12,6,'rgba(0,0,0,.45)');if(fuel>2)box(12,12,fuel*1.2,8,4,fuel<25?'#ff5252':'#7cff6b');x.textAlign='left';x.font='bold 13px sans-serif';x.fillStyle='#fff';x.fillText('⛰ '+dist0+' মিটার',10,40)}});"""

    private val RUNNER_JS = """var lane,px,jt,st,obs,gold,pows,dist,speed,lives,safe,magnet,shield,spawn,side,sw0=null,hor,base,acc2,chase;
var LN=[-.64,0,.64],FAR=60;
function s_(z){return 6/(z+6)}
function rx(wx,s){return W/2+wx*s*165}
function ry(s){return hor+(base-hor)*s}
function move(d){var n=clamp(lane+d,-1,1);if(n!=lane){lane=n;tone(420,.06,'triangle',560,.05)}}
function jump(){if(jt<=0){jt=.62;st=0;sfx.jump()}}
function slide(){if(st<=0){st=.65;jt=0;tone(600,.18,'sawtooth',150,.04)}}
function height(){return jt>0?Math.sin((1-jt/.62)*Math.PI)*105:0}
function hurt(o){o.dead=true;if(shield>0){shield=0;safe=1;pop(W/2,H*.45,'শিল্ড বাঁচাল!','#7df9ff');sfx.boom();return}lives--;safe=1.8;chase=3;shake=13;flash=.6;sfx.crash();burst(rx(px,1),base-40,'#ff4081',28,220);try{navigator.vibrate(60)}catch(e){}if(lives<=0){lives=0;hud();end('ধরা পড়ে গেলে!')}}
function hero(cx,cy,s,col,cap){var run=Math.sin(T*14)*10*s;x.strokeStyle='#283593';x.lineWidth=11*s;x.lineCap='round';
if(st>0){box(cx-26*s,cy-30*s,52*s,26*s,11*s,col);disc(cx,cy-38*s,13*s,'#ffcc80');disc(cx,cy-43*s,11*s,cap);return}
x.beginPath();x.moveTo(cx-8*s,cy-32*s);x.lineTo(cx-10*s,cy-4*s-Math.max(0,run));x.moveTo(cx+8*s,cy-32*s);x.lineTo(cx+10*s,cy-4*s+Math.min(0,run));x.stroke();
box(cx-18*s,cy-70*s,36*s,42*s,10*s,col);box(cx-12*s,cy-64*s,24*s,28*s,7*s,'rgba(0,0,0,.28)');
x.strokeStyle='#ffcc80';x.lineWidth=8*s;x.beginPath();x.moveTo(cx-17*s,cy-62*s);x.lineTo(cx-28*s,cy-42*s+run);x.moveTo(cx+17*s,cy-62*s);x.lineTo(cx+28*s,cy-42*s-run);x.stroke();
disc(cx,cy-82*s,14*s,'#ffcc80');x.fillStyle=cap;x.beginPath();x.arc(cx,cy-84*s,15*s,Math.PI,0);x.fill();x.lineCap='butt'}
function train(o){var s=s_(o.z),s2=s_(o.z+9),X=rx(LN[o.l+1],s),X2=rx(LN[o.l+1],s2),w=92*s,w2=92*s2,y=ry(s),y2=ry(s2),h=130*s,h2=130*s2;shadow(X,y,w*.7,12*s);
x.fillStyle='#b0bec5';x.beginPath();x.moveTo(X-w/2,y-h);x.lineTo(X2-w2/2,y2-h2);x.lineTo(X2+w2/2,y2-h2);x.lineTo(X+w/2,y-h);x.fill();
x.fillStyle='#00695c';x.beginPath();var e=o.l>0?-1:1;x.moveTo(X+e*w/2,y-h);x.lineTo(X2+e*w2/2,y2-h2);x.lineTo(X2+e*w2/2,y2);x.lineTo(X+e*w/2,y);x.fill();
box(X-w/2,y-h,w,h,9*s,'#009688');box(X-w*.38,y-h*.86,w*.76,h*.36,6*s,'#102a43');x.fillStyle='#ffd54f';x.fillRect(X-w/2,y-h*.42,w,h*.09);disc(X-w*.3,y-h*.18,7*s,'#fff9c4');disc(X+w*.3,y-h*.18,7*s,'#fff9c4')}
function barrier(o){var s=s_(o.z),X=rx(LN[o.l+1],s),y=ry(s),w=90*s;shadow(X,y,w*.6,8*s);var low=o.t=='low',top=low?y-44*s:y-118*s,h=low?30*s:58*s;
x.fillStyle='#546e7a';x.fillRect(X-w/2,top,6*s,y-top);x.fillRect(X+w/2-6*s,top,6*s,y-top);box(X-w/2,top,w,h,4*s,low?'#ff7043':'#ffca28');x.fillStyle='#fff';for(var i=0;i<4;i++)x.fillRect(X-w/2+w*(.06+i*.25),top+h*.25,w*.12,h*.5);
x.fillStyle='#111';x.textAlign='center';x.font='bold '+Math.max(6,20*s)+'px sans-serif';x.fillText(low?'▲':'▼',X,top+h*.7)}
start({key:G_KEY,title:'🏃 সাবওয়ে রান',help:'বাঁয়ে-ডানে সোয়াইপে লেন বদল, ওপরে লাফ, নিচে স্লাইড (বা নিচের বোতাম)। ট্রেন এড়াও, কয়েন তোলো, ম্যাগনেট আর শিল্ড নাও!',goal:500,
extra:function(){return '♥♥♥'.slice(0,lives)||'0'},
build:function(){pad('l','◀',function(){move(-1)});pad('u','⤒',jump);pad('d','⤓',slide);pad('r','▶',function(){move(1)});
cv.addEventListener('pointerdown',function(e){e.preventDefault();audio();sw0=pos(e)});
cv.addEventListener('pointermove',function(e){if(!sw0||over||paused)return;var p=pos(e),dx=p[0]-sw0[0],dy=p[1]-sw0[1];if(Math.max(Math.abs(dx),Math.abs(dy))<30)return;if(Math.abs(dx)>Math.abs(dy))move(dx>0?1:-1);else if(dy<0)jump();else slide();sw0=null});
cv.addEventListener('pointerup',function(){sw0=null})},
size:function(){hor=H*.32;base=H-26},
init:function(){lane=0;px=0;jt=0;st=0;obs=[];gold=[];pows=[];dist=0;speed=17;lives=3;safe=0;magnet=0;shield=0;spawn=1;acc2=0;chase=2.5;side=[];
for(var i=0;i<22;i++)side.push({z:Math.floor(i/2)*6+(i%2),s:i%2?1:-1,k:i})},
update:function(dt){speed=Math.min(32,17+dist/120);var d=speed*dt;dist+=d;acc2+=d;while(acc2>=4){acc2-=4;addScore(1)}
px+=(LN[lane+1]-px)*Math.min(1,dt*16);jt=Math.max(0,jt-dt);st=Math.max(0,st-dt);safe=Math.max(0,safe-dt);magnet=Math.max(0,magnet-dt);chase=Math.max(0,chase-dt);
spawn-=d/17;if(spawn<=0){spawn=1;var free=Math.floor(rnd(0,3))-1;[-1,0,1].forEach(function(l){if(l!=free&&Math.random()<.55){var r=Math.random();obs.push({l:l,z:FAR,t:r<.34?'train':r<.67?'low':'high'})}});
for(var i=0;i<5;i++)gold.push({x:LN[free+1],z:FAR+i*2.2,h:24});if(Math.random()<.13)pows.push({x:LN[free+1],z:FAR+13,m:Math.random()<.5})}
obs.forEach(function(o){var len=o.t=='train'?9:0;o.z-=d;if(!o.dead&&o.z<.7&&o.z>-.7-len&&Math.abs(LN[o.l+1]-px)<.4&&safe<=0){if(o.t=='train'||(o.t=='low'&&height()<36)||(o.t=='high'&&st<=0))hurt(o)}});
gold.forEach(function(c){c.z-=d;if(magnet>0&&c.z<14){c.x+=(px-c.x)*Math.min(1,dt*9)}if(!c.got&&c.z<.9&&c.z>-1&&Math.abs(c.x-px)<.3){c.got=true;coins++;addScore(2);sfx.coin();pop(rx(px,1),base-110-height(),'+2')}});
pows.forEach(function(p){p.z-=d;if(!p.got&&p.z<1&&p.z>-1&&Math.abs(p.x-px)<.3){p.got=true;if(p.m){magnet=8;pop(W/2,H*.45,'🧲 ম্যাগনেট!','#ff8a80')}else{shield=10;pop(W/2,H*.45,'🛡️ শিল্ড!','#7df9ff')}tone(500,.3,'triangle',1500,.08)}});
shield=Math.max(0,shield-dt);side.forEach(function(p){p.z-=d;if(p.z<-3)p.z+=66});
obs=obs.filter(function(o){return o.z>-12&&!o.dead});gold=gold.filter(function(c){return c.z>-3&&!c.got});pows=pows.filter(function(p){return p.z>-3&&!p.got});
if(st>0&&jt<=0)puff(rx(px,1),base,'#d7ccc8',0,50)},
draw:function(){var th=THEMES[(1+Math.floor(dist/500))%3];sky(th,hor);clouds(hor,T*10,th);skyline(hor,300,th.far,th.night);
x.fillStyle=th.night?'#241f38':'#6d6a75';x.fillRect(-20,hor,W+40,H-hor+20);
var bl=rx(-1.05,1),br=rx(1.05,1),k=(H+20-hor)/(base-hor);x.fillStyle='#8d7b6a';x.beginPath();x.moveTo(W/2,hor);x.lineTo(W/2+(br-W/2)*k,H+20);x.lineTo(W/2+(bl-W/2)*k,H+20);x.fill();
for(var t=0;t<26;t++){var z=((t*2.4-dist)%62.4+62.4)%62.4,s=s_(z),y=ry(s);x.fillStyle='#5d4037';LN.forEach(function(l){x.fillRect(rx(l,s)-42*s,y,84*s,7*s)})}
x.strokeStyle='#eceff1';x.lineWidth=3;LN.forEach(function(l){[-.2,.2].forEach(function(o){x.beginPath();x.moveTo(W/2,hor);x.lineTo(W/2+(l+o)*165*k,H+20);x.stroke()})});
var all=side.map(function(p){return {z:p.z,p:p}}).concat(obs.map(function(o){return {z:o.z,o:o}}),gold.map(function(c){return {z:c.z,c:c}}),pows.map(function(p){return {z:p.z,w:p}}));all.push({z:0,me:true});
all.sort(function(a,b){return b.z-a.z});all.forEach(function(q){if(q.z>FAR)return;var s=s_(q.z),y=ry(s);
if(q.p){if(q.z<-2.5)return;var X=rx(q.p.s*(q.p.k%5==4?1.35:1.85),s);if(q.p.k%5==4)lamp(X,y,s*1.3,q.p.s,true);else if(q.p.k%5==2)tree(X,y,s*1.3);else house(X,y,s*1.5,q.p.k,th.night||th===THEMES[1])}
else if(q.o){if(q.o.t=='train'){if(q.z>-4)train(q.o)}else if(q.z>-2)barrier(q.o)}
else if(q.c){if(q.z>-2)coin(rx(q.c.x,s),y-q.c.h*s,13*s)}
else if(q.w){if(q.z<-2)return;var X2=rx(q.w.x,s);disc(X2,y-34*s,20*s,'rgba(255,255,255,.85)');x.textAlign='center';x.font=Math.max(6,24*s)+'px sans-serif';x.fillStyle='#000';x.fillText(q.w.m?'🧲':'🛡️',X2,y-26*s)}
else{var cx=rx(px,1),h=height();shadow(cx,base,34-h*.1,8);if(!(safe>0&&Math.floor(safe*10)%2))hero(cx,base-h,1,'#ff4081','#1565c0');if(shield>0){x.strokeStyle='rgba(125,249,255,.85)';x.lineWidth=3;x.beginPath();x.ellipse(cx,base-h-48,40,58,0,0,7);x.stroke()}}});
if(chase>0&&started){var gx=rx(px*.6,1)-50,gyy=base+62-Math.min(1,chase)*48;hero(gx,gyy,1.1,'#455a64','#0d1b4c')}
if(speed>24){x.strokeStyle='rgba(255,255,255,.35)';x.lineWidth=2;for(var i=0;i<10;i++){var sx=i%2?rnd(0,W*.18):rnd(W*.82,W),sy=rnd(hor,H);x.beginPath();x.moveTo(sx,sy);x.lineTo(sx+(sx-W/2)*.15,sy+(sy-hor)*.2);x.stroke()}}
x.textAlign='left';x.font='bold 14px sans-serif';x.fillStyle='#fff';if(magnet>0)x.fillText('🧲 '+Math.ceil(magnet),10,22);if(shield>0)x.fillText('🛡️ '+Math.ceil(shield),10,42)}});"""

    private val SPACE_JS = """var shipX,tx,foes,shots,eshots,stars,gems,lives,safe,spawn,fire,kills,level,neb;
var FOE=['#ff3d7f','#b26bff','#ff9100'];
function ship(cx,cy){var f=10+Math.random()*10;x.fillStyle='#ffb300';x.beginPath();x.moveTo(cx-7,cy+18);x.lineTo(cx,cy+20+f);x.lineTo(cx+7,cy+18);x.fill();
x.save();x.shadowColor='#00e5ff';x.shadowBlur=16;x.fillStyle='#0097a7';x.beginPath();x.moveTo(cx,cy-28);x.lineTo(cx+12,cy+2);x.lineTo(cx+32,cy+18);x.lineTo(cx+9,cy+14);x.lineTo(cx,cy+22);x.lineTo(cx-9,cy+14);x.lineTo(cx-32,cy+18);x.lineTo(cx-12,cy+2);x.closePath();x.fill();x.restore();
x.fillStyle='#4dd0e1';x.beginPath();x.moveTo(cx,cy-28);x.lineTo(cx,cy+22);x.lineTo(cx-9,cy+14);x.lineTo(cx-10,cy);x.fill();x.fillStyle='#e0f7fa';x.beginPath();x.ellipse(cx,cy-5,4.5,10,0,0,7);x.fill()}
function foe(o){var r=o.r;x.save();x.translate(o.x,o.y);x.shadowColor=o.c;x.shadowBlur=14;x.fillStyle=o.c;x.beginPath();x.ellipse(0,0,r,r*.45,0,0,7);x.fill();x.shadowBlur=0;x.fillStyle='rgba(0,0,0,.35)';x.beginPath();x.ellipse(0,r*.12,r*.9,r*.25,0,0,7);x.fill();
x.fillStyle='#d1f7ff';x.beginPath();x.arc(0,-r*.15,r*.42,Math.PI,0);x.fill();for(var i=-2;i<=2;i++)disc(i*r*.34,r*.12,2.5,(Math.floor(T*8)+i)%2?'#fff':'#ffe600');x.restore()}
function hurt(){if(safe>0)return;lives--;safe=1.6;shake=13;flash=.6;sfx.crash();burst(shipX,H-70,'#00e5ff',30,240,0);try{navigator.vibrate(60)}catch(e){}if(lives<=0){lives=0;hud();end('জাহাজ ধ্বংস!')}}
function explode(o){burst(o.x,o.y,o.c,22,230,0);burst(o.x,o.y,'#ffe600',12,120,0);parts.push({x:o.x,y:o.y,u:0,v:0,l:.18,c:'#fff',s:o.r*.9,g:0});sfx.boom();shake=Math.max(shake,4)}
start({key:G_KEY,title:'🚀 স্পেস শুটার',help:'আঙুল টেনে বা ◀ ▶ চেপে জাহাজ চালাও। গুলি নিজে থেকেই চলে, চাইলে 🔥 চেপে দ্রুত ছোড়ো। শত্রু যেন পার না হয়!',goal:300,
extra:function(){return '♥♥♥'.slice(0,lives)||'0'},
build:function(){pad('left','◀');pad('fire','🔥 গুলি');pad('right','▶');var on=null;
cv.addEventListener('pointerdown',function(e){e.preventDefault();audio();on=e.pointerId;tx=pos(e)[0]});
cv.addEventListener('pointermove',function(e){if(e.pointerId===on)tx=pos(e)[0]});
['pointerup','pointercancel'].forEach(function(t){cv.addEventListener(t,function(){on=null;tx=null})})},
size:function(){neb=document.createElement('canvas');neb.width=360;neb.height=640;var n=neb.getContext('2d'),g=n.createLinearGradient(0,0,0,640);g.addColorStop(0,'#0b0524');g.addColorStop(1,'#03030c');n.fillStyle=g;n.fillRect(0,0,360,640);
[[70,120,150,'120,40,200'],[290,260,170,'0,140,200'],[120,440,190,'200,30,120'],[300,580,130,'60,60,220']].forEach(function(b){var r=n.createRadialGradient(b[0],b[1],0,b[0],b[1],b[2]);r.addColorStop(0,'rgba('+b[3]+',.38)');r.addColorStop(1,'rgba('+b[3]+',0)');n.fillStyle=r;n.fillRect(0,0,360,640)})},
init:function(){shipX=W/2;tx=null;foes=[];shots=[];eshots=[];gems=[];lives=3;safe=0;spawn=.6;fire=0;kills=0;level=1;stars=[];for(var i=0;i<110;i++)stars.push({x:rnd(0,1),y:rnd(0,1),d:i%3})},
update:function(dt){var steer=(held.right?1:0)-(held.left?1:0);if(steer)shipX+=steer*330*dt;else if(tx!==null)shipX+=(tx-shipX)*Math.min(1,dt*14);shipX=clamp(shipX,32,W-32);
stars.forEach(function(s){s.y+=(.05+s.d*.11)*dt;if(s.y>1){s.y=0;s.x=Math.random()}});safe=Math.max(0,safe-dt);
fire-=dt;if(fire<=0){fire=held.fire?.13:.24;shots.push({x:shipX,y:H-100});sfx.shoot()}
spawn-=dt;if(spawn<=0){spawn=Math.max(.35,1.1-level*.08);var t=Math.floor(rnd(0,3));foes.push({x:rnd(30,W-30),y:-30,r:t==2?30:22,hp:t==2?3:1,c:FOE[t],v:rnd(55,85)+level*9-(t==2?20:0),ph:rnd(0,6),gun:rnd(1,3)})}
shots.forEach(function(b){b.y-=620*dt;foes.forEach(function(o){if(!b.dead&&!o.dead&&Math.abs(b.x-o.x)<o.r&&Math.abs(b.y-o.y)<o.r*.8){b.dead=true;o.hp--;if(o.hp>0){burst(b.x,b.y,'#fff',5,90,0);return}o.dead=true;explode(o);kills++;var pts=o.r>25?30:10;addScore(pts);pop(o.x,o.y,'+'+pts);if(Math.random()<.35)gems.push({x:o.x,y:o.y});if(kills%12==0){level++;pop(W/2,H*.35,'লেভেল '+level+'!','#7cff6b');sfx.win()}}})});
foes.forEach(function(o){if(o.dead)return;o.y+=o.v*dt;o.x=clamp(o.x+Math.sin(T*2+o.ph)*40*dt,24,W-24);o.gun-=dt;if(level>1&&o.gun<=0&&o.y<H*.5){o.gun=rnd(2,4);eshots.push({x:o.x,y:o.y+12})}
if(Math.abs(o.x-shipX)<o.r+14&&Math.abs(o.y-(H-70))<o.r+12){o.dead=true;explode(o);hurt()}else if(o.y>H+20){o.dead=true;hurt()}});
eshots.forEach(function(b){b.y+=(190+level*12)*dt;if(!b.dead&&Math.abs(b.x-shipX)<15&&Math.abs(b.y-(H-70))<20){b.dead=true;hurt()}});
gems.forEach(function(c){c.y+=120*dt;if(!c.got&&Math.abs(c.x-shipX)<32&&Math.abs(c.y-(H-70))<32){c.got=true;coins++;addScore(5);sfx.coin();pop(c.x,c.y,'+5')}});
foes=foes.filter(function(o){return !o.dead});shots=shots.filter(function(b){return !b.dead&&b.y>-20});eshots=eshots.filter(function(b){return !b.dead&&b.y<H+20});gems=gems.filter(function(c){return !c.got&&c.y<H+20})},
draw:function(){x.drawImage(neb,-20,-20,W+40,H+40);
var py=(T*6)%(H+200)-100;var g=x.createRadialGradient(W*.16,py-12,4,W*.2,py,44);g.addColorStop(0,'#ffcc80');g.addColorStop(1,'#4a1942');disc(W*.2,py,40,g);x.strokeStyle='rgba(255,220,170,.5)';x.lineWidth=4;x.beginPath();x.ellipse(W*.2,py,66,14,-.35,0,7);x.stroke();
stars.forEach(function(s){x.fillStyle=['#5c6bc0','#b3c7ff','#ffffff'][s.d];x.fillRect(s.x*W,s.y*H,1+s.d*.6,1+s.d*3)});
x.lineWidth=4;x.lineCap='round';x.strokeStyle='#76ff03';shots.forEach(function(b){x.beginPath();x.moveTo(b.x,b.y);x.lineTo(b.x,b.y+14);x.stroke()});x.lineCap='butt';
eshots.forEach(function(b){disc(b.x,b.y,8,'rgba(255,60,60,.4)');disc(b.x,b.y,4,'#ffcdd2')});gems.forEach(function(c){coin(c.x,c.y,9)});foes.forEach(foe);
if(!(over&&lives<=0)&&!(safe>0&&Math.floor(safe*10)%2))ship(shipX,H-70);
x.textAlign='left';x.font='bold 13px sans-serif';x.fillStyle='#fff';x.fillText('লেভেল '+level,10,20)}});"""

    private val COLOR_JS = """var pics,page=0,fills,strokes,past,cur,mode='fill',size=14,col='#e53935',lineC,paintC,done=false,ox=0,oy=0,sc=1,drawing=null;
var COLS=['#e53935','#ff7043','#ffb300','#fdd835','#7cb342','#2e7d32','#29b6f6','#1e63d6','#7e57c2','#ec407a','#8d5a3b','#f5c99b','#90a4ae','#212121','#ffffff'];
function R(a,b,w,h){return 'M'+a+' '+b+'h'+w+'v'+h+'h'+(-w)+'z'}
function C(a,b,r){return 'M'+(a-r)+' '+b+'a'+r+' '+r+' 0 1 0 '+2*r+' 0a'+r+' '+r+' 0 1 0 '+(-2*r)+' 0z'}
function P(s){return 'M'+s+'z'}
var SKY=R(5,5,290,250),GRASS=R(5,255,290,90);
var DATA=[['🚗 গাড়ি',[SKY,GRASS,R(5,275,290,45),C(245,55,28),'M40 70a18 18 0 0 1 30-14a24 24 0 0 1 42 6a16 16 0 0 1-4 32H52a15 15 0 0 1-12-24z',P('70 200L100 145H190L235 200'),P('108 158H142V195H85'),P('152 158H184L215 195H152'),'M30 210q0-12 14-12h212q22 4 24 30v32H30z',C(80,262,32),C(80,262,13),C(222,262,32),C(222,262,13),C(266,226,8),R(30,218,16,18)]],
['🏠 ঘর',[SKY,GRASS,C(52,55,28),R(70,150,160,140),P('55 150L150 70L245 150'),R(195,75,22,45),R(128,215,45,75),C(163,255,4),R(85,175,35,35),R(182,175,35,35),P('140 290H160L200 345H100'),R(258,215,14,80),C(265,195,34),C(35,300,13),C(35,300,5)]],
['🌸 ফুল',[SKY,GRASS,R(144,160,12,150),'M144 250q-70-5-80-55q65-5 80 55z','M156 275q70-5 80-55q-65-5-80 55z',C(150,70,38),C(202,108,38),C(182,168,38),C(118,168,38),C(98,108,38),C(150,122,30),P('105 300H195L182 345H118'),C(255,50,24),'M45 60q-30-30-25 5q-15 30 25 8q40 22 25-8q5-35-25-5z']],
['🐟 মাছ',[R(5,5,290,340),'M5 300q70-25 145 0t145 0v45H5z',P('200 170L270 110L255 175L270 240'),P('100 118L150 60L185 122'),P('110 228L145 280L175 224'),'M40 175q70-95 175-20v40q-105 80-175-20z',C(82,160,14),C(82,160,6),'M120 130q30 45 0 92q22 0 38-8q22-42 0-78q-16-6-38-6z','M30 300q-18-40 5-75q-2 40 14 75z','M255 300q-8-55 22-90q-14 45-2 90z',C(48,90,10),C(62,55,7),C(230,50,13)]]];
function ctx(c){var g=c.getContext('2d');g.setTransform(1,0,0,1,0,0);g.clearRect(0,0,c.width,c.height);g.setTransform(2,0,0,2,0,0);return g}
function buildLines(){var g=ctx(lineC);g.lineJoin='round';pics.forEach(function(p){g.globalCompositeOperation='destination-out';g.fill(p);g.globalCompositeOperation='source-over';g.strokeStyle='#263238';g.lineWidth=3;g.stroke(p)})}
function repaint(){var g=ctx(paintC);pics.forEach(function(p,i){g.fillStyle=fills[i]||'#ffffff';g.fill(p)});g.lineCap='round';g.lineJoin='round';strokes.forEach(function(s){g.strokeStyle=s.c;g.lineWidth=s.w;g.beginPath();g.moveTo(s.p[0][0],s.p[0][1]);s.p.forEach(function(q){g.lineTo(q[0]+.01,q[1])});g.stroke()})}
function load(){pics=DATA[page][1].map(function(d){return new Path2D(d)});fills={};strokes=[];past=[];done=false;score=0;buildLines();repaint();hud()}
function count(){var n=0;for(var k in fills)n++;return n}
function rescore(){score=count()*10+strokes.length;if(score>hi){hi=score;try{localStorage.setItem(G.key,hi)}catch(e){}}coins=count();hud()}
function undo(){var a=past.pop();if(!a)return;if(a.s)strokes.pop();else if(a.old)fills[a.i]=a.old;else delete fills[a.i];repaint();rescore();tone(300,.1,'triangle',200,.05)}
function finish(){if(!strokes.length&&!count()){pop(W/2,H/2,'আগে একটু রং করো!');return}sfx.win();for(var i=0;i<7;i++)burst(rnd(40,W-40),rnd(60,H-100),COLS[i*2%14],18,200,160);pop(W/2,H*.4,'✨ অসাধারণ! ✨','#ff4081');record();if(!done){done=true;kotha('win',score)}}
function point(e){var p=pos(e);return [(p[0]-ox)/sc,(p[1]-oy)/sc]}
function down(e){e.preventDefault();audio();if(over||paused)return;var p=point(e);
if(mode=='brush'){drawing=e.pointerId;cur={c:col,w:size,p:[p]};strokes.push(cur);past.push({s:true});repaint();rescore();return}
var g=paintC.getContext('2d');for(var i=pics.length-1;i>=0;i--)if(g.isPointInPath(pics[i],p[0]*2,p[1]*2)){if(fills[i]===col)return;past.push({i:i,old:fills[i]});fills[i]=col;repaint();rescore();tone(520+rnd(0,300),.1,'sine',900,.06);var q=pos(e);burst(q[0],q[1],col,10,90,80);break}}
function tools(){var bar=document.createElement('div');bar.style.cssText='display:flex;overflow-x:auto;gap:7px;padding:8px';
COLS.forEach(function(c,i){var b=document.createElement('button');b.style.cssText='flex:none;width:36px;height:36px;margin:0;padding:0;min-width:0;border-radius:50%;border:3px solid '+(i?'#444':'#fff')+';background:'+c;
tap(b,function(){col=c;Array.prototype.forEach.call(bar.children,function(k){k.style.borderColor='#444'});b.style.borderColor='#fff'});bar.appendChild(b)});
document.body.insertBefore(bar,E('pads'))}
start({key:G_KEY,title:'🎨 কালারিং গেম',help:'রং বেছে ছবির ঘরে ট্যাপ করো, বা ব্রাশ দিয়ে আঁকো। আনডু, মোছা আর সেভ/শেষ বোতাম নিচে।',
extra:function(){return (page+1)+'/'+DATA.length},
build:function(){E('xl').textContent='ছবি';paintC=document.createElement('canvas');lineC=document.createElement('canvas');paintC.width=lineC.width=600;paintC.height=lineC.height=700;tools();
var pads=E('pads');
function btn(label,f){var b=document.createElement('button');b.textContent=label;b.style.fontSize='14px';pads.appendChild(b);tap(b,function(){if(!over&&!paused)f(b)});return b}
btn('🪣 ভরো',function(b){mode=mode=='fill'?'brush':'fill';b.textContent=mode=='fill'?'🪣 ভরো':'🖌️ ব্রাশ'});
btn('● মাঝারি',function(b){size=size==6?14:size==14?28:6;b.textContent=size==6?'• সরু':size==14?'● মাঝারি':'⬤ মোটা'});
btn('↩ আনডু',undo);btn('🧹 সাফ',function(){fills={};strokes=[];past=[];done=false;repaint();rescore()});btn('➡ ছবি',function(){record();page=(page+1)%DATA.length;load()});btn('✨ সেভ',finish);
cv.addEventListener('pointerdown',down);cv.addEventListener('pointermove',function(e){if(drawing!==e.pointerId||paused)return;cur.p.push(point(e));repaint()});
['pointerup','pointercancel'].forEach(function(t){cv.addEventListener(t,function(){drawing=null})})},
init:function(){load()},
update:function(){},
draw:function(){var g=x.createLinearGradient(0,0,W,H);g.addColorStop(0,'#3a1c71');g.addColorStop(1,'#d76d77');x.fillStyle=g;x.fillRect(-20,-20,W+40,H+40);
sc=Math.min((W-16)/300,(H-40)/350);ox=(W-300*sc)/2;oy=32+(H-40-350*sc)/2;box(ox-5,oy-5,300*sc+10,350*sc+10,14,'#fff');x.drawImage(paintC,ox,oy,300*sc,350*sc);x.drawImage(lineC,ox,oy,300*sc,350*sc);
x.textAlign='center';x.font='bold 17px sans-serif';x.fillStyle='#fff';x.fillText(DATA[page][0],W/2,22)}});"""

    private val CITY_JS = """// সত্যিকারের 3D: raw WebGL, নিজস্ব shader, perspective ক্যামেরা, আলো আর কুয়াশা। বাইরের কিছু লাগে না।
var gl,glc,prog,skyProg,loc={},sloc={},skyBuf,mStatic,mCar=[],mShadow,mCoin,boxes=[],car,traffic,coinList,lives,safe,level,camYaw,look,drag=null,stick=null,VP,night=0,noGL=false;
var N=6,CELL=44,HALF=N*CELL/2,ROAD=7;
var SKIES=[{top:[.18,.5,.93],low:[.8,.92,1],fog:[.72,.84,.96],sun:[1,.97,.88],amb:.5,dif:.62,lit:0},
{top:[.22,.12,.44],low:[1,.66,.45],fog:[.78,.48,.5],sun:[1,.72,.5],amb:.44,dif:.62,lit:.55},
{top:[.01,.01,.07],low:[.25,.09,.42],fog:[.12,.07,.24],sun:[.6,.68,1],amb:.34,dif:.36,lit:1}];
var seed=7;function rn(){seed=(seed*16807)%2147483647;return seed/2147483647}
// ---------- জ্যামিতি: প্রতি শীর্ষে অবস্থান(3) নরমাল(3) রং(3) ধরন(1) ----------
function tri(m,a,b,c,col,k){var ux=b[0]-a[0],uy=b[1]-a[1],uz=b[2]-a[2],vx=c[0]-a[0],vy=c[1]-a[1],vz=c[2]-a[2],nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx,l=Math.sqrt(nx*nx+ny*ny+nz*nz)||1;
[a,b,c].forEach(function(p){m.push(p[0],p[1],p[2],nx/l,ny/l,nz/l,col[0],col[1],col[2],k||0)})}
function quad(m,a,b,c,d,col,k){tri(m,a,b,c,col,k);tri(m,a,c,d,col,k)}
function flat(m,x0,z0,x1,z1,y,col,k){quad(m,[x0,y,z0],[x0,y,z1],[x1,y,z1],[x1,y,z0],col,k)}
function cube(m,cx,y0,cz,w,h,d,col,k){var a=cx-w/2,b=cx+w/2,c=cz-d/2,e=cz+d/2,t=y0+h;
quad(m,[a,y0,e],[b,y0,e],[b,t,e],[a,t,e],col,k);quad(m,[b,y0,c],[a,y0,c],[a,t,c],[b,t,c],col,k);
quad(m,[b,y0,e],[b,y0,c],[b,t,c],[b,t,e],col,k);quad(m,[a,y0,c],[a,y0,e],[a,t,e],[a,t,c],col,k);quad(m,[a,t,e],[b,t,e],[b,t,c],[a,t,c],col,k)}
function cone(m,cx,y0,cz,r,h,n,col){for(var i=0;i<n;i++){var a=i/n*6.2832,b=(i+1)/n*6.2832;tri(m,[cx+Math.cos(a)*r,y0,cz+Math.sin(a)*r],[cx,y0+h,cz],[cx+Math.cos(b)*r,y0,cz+Math.sin(b)*r],col,0)}}
var WALLS=[[.91,.45,.35],[.95,.72,.29],[.35,.66,.9],[.61,.49,.87],[.36,.8,.63],[.94,.5,.66],[.75,.78,.84],[.55,.6,.72]];
function windows(m,cx,cz,w,h,d){for(var y=2.2;y<h-2;y+=3.2)for(var f=0;f<4;f++){var span=f<2?w:d,n=Math.max(1,Math.floor(span/3));
for(var i=0;i<n;i++){var u=-span/2+(i+.5)*span/n,lit=rn()<.55,col=lit?[1,.88,.5]:[.22,.38,.55],k=lit?1:3,s=.75,t=y+1.6,z,X;
if(f==0){z=cz+d/2+.06;quad(m,[cx+u-s,y,z],[cx+u+s,y,z],[cx+u+s,t,z],[cx+u-s,t,z],col,k)}
else if(f==1){z=cz-d/2-.06;quad(m,[cx+u+s,y,z],[cx+u-s,y,z],[cx+u-s,t,z],[cx+u+s,t,z],col,k)}
else if(f==2){X=cx+w/2+.06;quad(m,[X,y,cz+u+s],[X,y,cz+u-s],[X,t,cz+u-s],[X,t,cz+u+s],col,k)}
else{X=cx-w/2-.06;quad(m,[X,y,cz+u-s],[X,y,cz+u+s],[X,t,cz+u+s],[X,t,cz+u-s],col,k)}}}}
function building(m,cx,cz,w,h,d){var col=WALLS[Math.floor(rn()*WALLS.length)];cube(m,cx,0,cz,w,h,d,col);cube(m,cx,h,cz,w+.6,.6,d+.6,[col[0]*.6,col[1]*.6,col[2]*.6]);cube(m,cx+w*.2,h+.6,cz,w*.25,1.4,d*.25,[.5,.52,.58]);
cube(m,cx,0,cz+d/2+.1,2,2.8,.1,[.29,.17,.1]);windows(m,cx,cz,w,h,d);boxes.push([cx-w/2,cz-d/2,cx+w/2,cz+d/2])}
function house(m,cx,cz){var col=WALLS[Math.floor(rn()*6)],roof=[col[0]*.55,col[1]*.4,col[2]*.4];cube(m,cx,0,cz,8,5,8,col);
var a=[cx-4.8,5,cz+4.8],b=[cx+4.8,5,cz+4.8],c=[cx+4.8,5,cz-4.8],d=[cx-4.8,5,cz-4.8],t=[cx,9,cz];tri(m,a,b,t,roof);tri(m,b,c,t,roof);tri(m,c,d,t,roof);tri(m,d,a,t,roof);
windows(m,cx,cz,8,6,8);cube(m,cx,0,cz+4.1,1.6,2.4,.1,[.29,.17,.1]);boxes.push([cx-4,cz-4,cx+4,cz+4])}
function tree(m,cx,cz,s){cube(m,cx,0,cz,.7*s,2.4*s,.7*s,[.42,.26,.15]);cone(m,cx,1.8*s,cz,2.6*s,3*s,8,[.12,.46,.2]);cone(m,cx,3.4*s,cz,2.1*s,2.7*s,8,[.18,.6,.25]);cone(m,cx,5*s,cz,1.5*s,2.4*s,8,[.32,.72,.33]);boxes.push([cx-.5*s,cz-.5*s,cx+.5*s,cz+.5*s])}
function lamp(m,cx,cz){cube(m,cx,0,cz,.3,6,.3,[.33,.37,.48]);cube(m,cx,6,cz,1,.6,1,[1,.93,.62],1);boxes.push([cx-.2,cz-.2,cx+.2,cz+.2])}
function city(){var m=[];seed=7;boxes=[];flat(m,-HALF-90,-HALF-90,HALF+90,HALF+90,-.05,[.23,.55,.27],2);
for(var i=0;i<=N;i++){var p=-HALF+i*CELL;flat(m,p-ROAD,-HALF-ROAD,p+ROAD,HALF+ROAD,0,[.27,.28,.31],2);flat(m,-HALF-ROAD,p-ROAD,HALF+ROAD,p+ROAD,.01,[.27,.28,.31],2)}
for(var i=0;i<=N;i++)for(var j=0;j<N;j++){var p=-HALF+i*CELL,q=-HALF+j*CELL;
for(var s=q+ROAD+2;s<q+CELL-ROAD-2;s+=5){flat(m,p-.18,s,p+.18,s+2.6,.03,[1,.86,.4]);flat(m,s,p-.18,s+2.6,p+.18,.03,[1,.86,.4])}
for(var c=-5;c<=5;c+=2.5){flat(m,p+c-.6,q+ROAD+.2,p+c+.6,q+ROAD+2,.04,[.95,.95,.95]);flat(m,q+ROAD+.2,p+c-.6,q+ROAD+2,p+c+.6,.04,[.95,.95,.95])}}
for(var i=0;i<N;i++)for(var j=0;j<N;j++){var x0=-HALF+i*CELL+ROAD,z0=-HALF+j*CELL+ROAD,W2=CELL-2*ROAD,cx=x0+W2/2,cz=z0+W2/2,kind=Math.floor(rn()*6);
flat(m,x0,z0,x0+W2,z0+W2,.12,[.66,.66,.7],2);flat(m,x0+2.5,z0+2.5,x0+W2-2.5,z0+W2-2.5,.15,kind>=4?[.27,.66,.3]:[.56,.55,.58],2);
[[-1,-1],[1,-1],[-1,1],[1,1]].forEach(function(c,n){var bx=cx+c[0]*7.4,bz=cz+c[1]*7.4;
if(kind==5)tree(m,bx+rn()*3-1.5,bz+rn()*3-1.5,.8+rn()*.5);else if(kind==4){if(n%3)house(m,bx,bz);else tree(m,bx,bz,1.1)}
else building(m,bx,bz,8+rn()*3,7+rn()*(kind==0?30:16),8+rn()*3)});
lamp(m,x0+1,z0+1);lamp(m,x0+W2-1,z0+W2-1)}
var E2=HALF+ROAD+3;for(var t=-E2;t<=E2;t+=7){tree(m,t,-E2,1.2);tree(m,t,E2,1.2);tree(m,-E2,t,1.2);tree(m,E2,t,1.2)}
return m}
function carMesh(col){var m=[],dk=[.1,.1,.12];cube(m,0,.5,0,2.4,.8,4.4,col);cube(m,0,1.3,-.35,2.1,.75,2.2,col);cube(m,0,1.4,-.35,2.16,.5,1.8,[.12,.2,.35]);cube(m,0,2.05,-.35,2.14,.12,2.2,col);
[[-1.15,1.4],[1.15,1.4],[-1.15,-1.4],[1.15,-1.4]].forEach(function(w){cube(m,w[0],0,w[1],.45,.95,1,dk)});
[-.75,.75].forEach(function(o){cube(m,o,.85,2.21,.5,.25,.05,[1,.96,.75],1);cube(m,o,.85,-2.21,.5,.25,.05,[1,.15,.1],1)});return m}
function coinMesh(){var m=[],n=10,gold=[1,.78,.05];for(var i=0;i<n;i++){var a=i/n*6.2832,b=(i+1)/n*6.2832,p=[Math.cos(a),Math.sin(a)],q=[Math.cos(b),Math.sin(b)];
tri(m,[0,0,.18],[p[0],p[1],.18],[q[0],q[1],.18],gold,1);tri(m,[0,0,-.18],[q[0],q[1],-.18],[p[0],p[1],-.18],gold,1);quad(m,[p[0],p[1],-.18],[q[0],q[1],-.18],[q[0],q[1],.18],[p[0],p[1],.18],[.8,.55,0],1)}return m}
// ---------- WebGL ----------
function shader(type,src){var s=gl.createShader(type);gl.shaderSource(s,src);gl.compileShader(s);if(!gl.getShaderParameter(s,gl.COMPILE_STATUS))throw new Error(gl.getShaderInfoLog(s));return s}
function program(v,f){var p=gl.createProgram();gl.attachShader(p,shader(gl.VERTEX_SHADER,v));gl.attachShader(p,shader(gl.FRAGMENT_SHADER,f));gl.linkProgram(p);if(!gl.getProgramParameter(p,gl.LINK_STATUS))throw new Error(gl.getProgramInfoLog(p));return p}
function mesh(m){var b=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,b);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(m),gl.STATIC_DRAW);return {b:b,n:m.length/10}}
var VS='attribute vec3 p,n,c;attribute float k;uniform mat4 vp;uniform vec4 t;uniform float ms;varying vec3 vc,vn,vw;varying float vk,vd;'+
'void main(){float s=sin(t.w),o=cos(t.w);vec3 q=p*ms;vec3 w=vec3(q.x*o+q.z*s,q.y,q.z*o-q.x*s)+t.xyz;vn=vec3(n.x*o+n.z*s,n.y,n.z*o-n.x*s);vc=c;vk=k;vw=w;gl_Position=vp*vec4(w,1.0);vd=gl_Position.w;}';
var FS='precision mediump float;varying vec3 vc,vn,vw;varying float vk,vd;uniform vec3 sun,fog,eye;uniform float amb,dif,lit;'+
'void main(){vec3 n=normalize(vn);float l=max(dot(n,normalize(vec3(.45,.8,.35))),0.0);vec3 base=vc;'+
'if(vk>1.5&&vk<2.5){float h=fract(sin(dot(floor(vw.xz*2.5),vec2(12.99,78.23)))*43758.5);base*=.9+.2*h;}'+
'vec3 col=base*(amb+dif*l*sun);'+
'if(vk>.5&&vk<1.5)col=mix(col,base*1.15,max(lit,.35));'+
'if(vk>2.5){vec3 v=normalize(eye-vw);col+=sun*pow(1.0-abs(dot(v,n)),3.0)*.5;}'+
'gl_FragColor=vec4(mix(col,fog,clamp((vd-45.0)/130.0,0.0,1.0)),1.0);}';
var SVS='attribute vec2 a;varying vec2 v;void main(){v=a;gl_Position=vec4(a,0.0,1.0);}';
var SFS='precision mediump float;varying vec2 v;uniform vec3 top,low,sun;uniform float yaw,hor,tx,lit,time;'+
'void main(){float ang=yaw-atan(v.x*tx);float h=v.y-hor;vec3 col=mix(low,top,clamp(h*1.4,0.0,1.0));'+
'float cl=sin(ang*5.0+time*.03)*sin(ang*11.0+h*9.0)+sin(h*23.0+ang*3.0)*.4;col=mix(col,vec3(1.0),smoothstep(.55,1.2,cl)*step(.12,h)*(.75-lit*.55));'+
'vec2 d=vec2((ang-.7-6.2832*floor((ang-.7+3.1416)/6.2832))*1.1,h-.38);col=mix(col,sun,smoothstep(.09,.075,length(d)));'+
'float m=.1+.07*sin(ang*4.0)+.04*sin(ang*13.0+1.7)+.02*sin(ang*29.0);if(h<m)col=mix(low,top,.55)*.8;'+
'if(lit>.8&&h>m){vec2 g=floor(vec2(ang*120.0,h*120.0));if(fract(sin(dot(g,vec2(41.3,289.1)))*45758.5)>.996)col=vec3(1.0);}'+
'gl_FragColor=vec4(col,1.0);}';
function initGL(){glc=document.createElement('canvas');glc.style.cssText='position:absolute;left:0;top:0;width:100%;height:100%';E('stage').insertBefore(glc,cv);
try{gl=glc.getContext('webgl')||glc.getContext('experimental-webgl');if(!gl)throw new Error('no webgl');
prog=program(VS,FS);skyProg=program(SVS,SFS);['p','n','c','k'].forEach(function(a){loc[a]=gl.getAttribLocation(prog,a)});['vp','t','ms','sun','fog','eye','amb','dif','lit'].forEach(function(u){loc[u]=gl.getUniformLocation(prog,u)});
sloc.a=gl.getAttribLocation(skyProg,'a');['top','low','sun','yaw','hor','tx','lit','time'].forEach(function(u){sloc[u]=gl.getUniformLocation(skyProg,u)});
skyBuf=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,skyBuf);gl.bufferData(gl.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),gl.STATIC_DRAW);
mStatic=mesh(city());mCar=[[.02,.6,.9],[.9,.2,.2],[.98,.8,.15],[.56,.15,.68],[.26,.65,.28],[.93,.94,.96]].map(function(c){return mesh(carMesh(c))});
var s=[];flat(s,-1.5,-2.5,1.5,2.5,.06,[.07,.07,.09]);mShadow=mesh(s);mCoin=mesh(coinMesh());
glc.addEventListener('webglcontextlost',function(e){e.preventDefault();noGL=true})}catch(e){noGL=true}}
// ---------- ক্যামেরা ----------
function perspective(fy,asp,n,f){var t=1/Math.tan(fy/2);return [t/asp,0,0,0,0,t,0,0,0,0,(f+n)/(n-f),-1,0,0,2*f*n/(n-f),0]}
function lookAt(e,c){var fx=c[0]-e[0],fy=c[1]-e[1],fz=c[2]-e[2],l=Math.sqrt(fx*fx+fy*fy+fz*fz);fx/=l;fy/=l;fz/=l;var sx=-fz,sz=fx,sl=Math.sqrt(sx*sx+sz*sz)||1;sx/=sl;sz/=sl;var ux=-sz*fy,uy=sz*fx-sx*fz,uz=sx*fy;
return [sx,ux,-fx,0,0,uy,-fy,0,sz,uz,-fz,0,-(sx*e[0]+sz*e[2]),-(ux*e[0]+uy*e[1]+uz*e[2]),fx*e[0]+fy*e[1]+fz*e[2],1]}
function mul(a,b){var o=[];for(var c=0;c<4;c++)for(var r=0;r<4;r++)o[c*4+r]=a[r]*b[c*4]+a[4+r]*b[c*4+1]+a[8+r]*b[c*4+2]+a[12+r]*b[c*4+3];return o}
function screen(px,py,pz){var m=VP,w=m[3]*px+m[7]*py+m[11]*pz+m[15];if(w<.1)return null;return [(1+(m[0]*px+m[4]*py+m[8]*pz+m[12])/w)/2*W,(1-(m[1]*px+m[5]*py+m[9]*pz+m[13])/w)/2*H]}
function draw1(ms,X,Y,Z,a,s){gl.bindBuffer(gl.ARRAY_BUFFER,ms.b);[['p',3,0],['n',3,12],['c',3,24],['k',1,36]].forEach(function(v){gl.enableVertexAttribArray(loc[v[0]]);gl.vertexAttribPointer(loc[v[0]],v[1],gl.FLOAT,false,40,v[2])});
gl.uniform4f(loc.t,X,Y,Z,a);gl.uniform1f(loc.ms,s||1);gl.drawArrays(gl.TRIANGLES,0,ms.n)}
function render(){var S=SKIES[(level-1)%3],yaw=camYaw+look,fx=Math.sin(yaw),fz=Math.cos(yaw),dist=11,eh=5.6;
for(var d=11;d>2.5;d-=.5){dist=d;if(!inside(car.x-fx*d,car.z-fz*d,.6))break}
var eye=[car.x-fx*dist,eh+(11-dist)*.5,car.z-fz*dist],at=[car.x+fx*6,1.6,car.z+fz*6],asp=lw/lh,fov=asp<.8?1.15:.95;
VP=mul(perspective(fov,asp,.5,260),lookAt(eye,at));var pitch=Math.atan2(eye[1]-at[1],Math.hypot(at[0]-eye[0],at[2]-eye[2])),th=Math.tan(fov/2),hor=Math.tan(pitch)/th;
gl.viewport(0,0,glc.width,glc.height);gl.disable(gl.DEPTH_TEST);gl.useProgram(skyProg);
for(var i=1;i<4;i++)gl.disableVertexAttribArray(i);gl.bindBuffer(gl.ARRAY_BUFFER,skyBuf);gl.enableVertexAttribArray(sloc.a);gl.vertexAttribPointer(sloc.a,2,gl.FLOAT,false,0,0);
gl.uniform3fv(sloc.top,S.top);gl.uniform3fv(sloc.low,S.low);gl.uniform3fv(sloc.sun,S.sun);gl.uniform1f(sloc.yaw,yaw);gl.uniform1f(sloc.hor,hor);gl.uniform1f(sloc.tx,th*asp);gl.uniform1f(sloc.lit,S.lit);gl.uniform1f(sloc.time,T);gl.drawArrays(gl.TRIANGLES,0,3);
gl.enable(gl.DEPTH_TEST);gl.clear(gl.DEPTH_BUFFER_BIT);gl.useProgram(prog);
gl.uniformMatrix4fv(loc.vp,false,new Float32Array(VP));gl.uniform3fv(loc.sun,S.sun);gl.uniform3fv(loc.fog,S.fog);gl.uniform3fv(loc.eye,eye);gl.uniform1f(loc.amb,S.amb);gl.uniform1f(loc.dif,S.dif);gl.uniform1f(loc.lit,S.lit);
draw1(mStatic,0,0,0,0);
traffic.forEach(function(o){draw1(mShadow,o.x,0,o.z,o.a);draw1(mCar[o.c],o.x,0,o.z,o.a)});
draw1(mShadow,car.x,0,car.z,car.a);if(!(safe>0&&Math.floor(safe*10)%2))draw1(mCar[0],car.x,0,car.z,car.a);
coinList.forEach(function(c){draw1(mCoin,c.x,1.8+Math.sin(T*3+c.x)*.25,c.z,T*3,1.1)})}
// ---------- খেলা ----------
function inside(px,pz,r){for(var i=0;i<boxes.length;i++){var b=boxes[i];if(px>b[0]-r&&px<b[2]+r&&pz>b[1]-r&&pz<b[3]+r)return b}return null}
function roadPoint(){var line=-HALF+Math.floor(rnd(0,N+1))*CELL,t=rnd(-HALF,HALF),o=rnd(-3.5,3.5);return Math.random()<.5?{x:line+o,z:t}:{x:t,z:line+o}}
function newCoin(){var c,n=0;do{c=roadPoint();n++}while(n<20&&car&&Math.hypot(c.x-car.x,c.z-car.z)<25);return c}
function hurt(){if(safe>0)return;lives--;safe=2;shake=12;flash=.6;sfx.crash();var s=screen(car.x,1.5,car.z);if(s)burst(s[0],s[1],'#ff9100',30,220);try{navigator.vibrate(60)}catch(e){}if(lives<=0){lives=0;hud();end('গাড়ি ভেঙে গেছে!')}}
start({key:G_KEY,title:'🌆 3D সিটি ড্রাইভ',help:'◀ ▶ দিয়ে স্টিয়ারিং, গ্যাস আর ব্রেক (থেমে ব্রেক ধরলে পেছাবে)। স্ক্রিন টেনে চারপাশ দেখো। সোনার কয়েন তোলো, ধাক্কা খেও না!',goal:150,
extra:function(){return '♥♥♥'.slice(0,lives)||'0'},
build:function(){pad('left','◀');pad('right','▶');pad('brake','ব্রেক');pad('gas','গ্যাস');initGL();
cv.addEventListener('pointerdown',function(e){e.preventDefault();audio();var p=pos(e);if(p[0]<W*.5&&p[1]>H*.55)stick={id:e.pointerId,x:p[0],y:p[1],dx:0,dy:0};else drag={id:e.pointerId,x:p[0],l:look}});
cv.addEventListener('pointermove',function(e){var p=pos(e);if(stick&&e.pointerId===stick.id){stick.dx=clamp((p[0]-stick.x)/45,-1,1);stick.dy=clamp((p[1]-stick.y)/45,-1,1)}else if(drag&&e.pointerId===drag.id)look=drag.l+(p[0]-drag.x)/90});
['pointerup','pointercancel'].forEach(function(t){cv.addEventListener(t,function(e){if(stick&&e.pointerId===stick.id)stick=null;if(drag&&e.pointerId===drag.id)drag=null})})},
size:function(){if(glc){glc.width=Math.round(lw*DPR);glc.height=Math.round(lh*DPR)}},
init:function(){lives=3;safe=1;level=1;look=0;drag=null;stick=null;car={x:3,z:-HALF+12,a:0,v:0};camYaw=0;traffic=[];coinList=[];
for(var i=0;i<12;i++){var line=-HALF+(i%(N+1))*CELL,dir=i%2?1:-1,along=rnd(-HALF,HALF),axis=(i>>1)%2;if(Math.abs(along-car.z)<25)along+=50;
traffic.push({axis:axis,line:line,dir:dir,t:along,v:rnd(7,13),c:1+i%5,x:0,z:0,a:0})}
for(var i=0;i<14;i++)coinList.push(newCoin());coinList[0]={x:3,z:-HALF+34};moveTraffic(0)},
update:function(dt){if(noGL){end('এই ফোনে 3D চালু হলো না');return}
var gas=held.gas||(stick&&stick.dy<-.3),brake=held.brake||(stick&&stick.dy>.3),steer=(held.left?1:0)-(held.right?1:0);if(!steer&&stick)steer=-stick.dx;
if(gas)car.v=Math.min(30,car.v+(car.v<0?30:14)*dt);else if(brake)car.v=Math.max(-8,car.v-(car.v>0?30:9)*dt);else car.v*=1-Math.min(1,dt*.9);
car.a+=steer*clamp(car.v/9,-1,1)*1.9*dt;var nx=car.x+Math.sin(car.a)*car.v*dt,nz=car.z+Math.cos(car.a)*car.v*dt,E2=HALF+ROAD-1.5;
var b=inside(nx,nz,1.5);if(b){if(Math.abs(car.v)>13)hurt();else tone(120,.1,'sawtooth',60,.05);if(!inside(nx,car.z,1.5))car.x=nx;else if(!inside(car.x,nz,1.5))car.z=nz;car.v*=-.25}else{car.x=nx;car.z=nz}
if(Math.abs(car.x)>E2||Math.abs(car.z)>E2){car.x=clamp(car.x,-E2,E2);car.z=clamp(car.z,-E2,E2);car.v*=.5}
camYaw+=Math.atan2(Math.sin(car.a-camYaw),Math.cos(car.a-camYaw))*Math.min(1,dt*5);if(!drag)look*=1-Math.min(1,dt*2.5);
safe=Math.max(0,safe-dt);moveTraffic(dt);engine(45+Math.abs(car.v)*5+(gas?20:0));
traffic.forEach(function(o){if(safe<=0&&Math.hypot(o.x-car.x,o.z-car.z)<3){car.v*=-.3;hurt()}});
for(var i=0;i<coinList.length;i++){var c=coinList[i];if(Math.hypot(c.x-car.x,c.z-car.z)<2.8){coins++;addScore(10);sfx.coin();var s=screen(c.x,2,c.z);if(s){pop(s[0],s[1]-20,'+10');burst(s[0],s[1],'#ffe600',14,140,60)}coinList[i]=newCoin();
if(coins%10==0){level++;pop(W/2,H*.35,'লেভেল '+level+'!','#7cff6b');sfx.win();traffic.forEach(function(o){o.v+=1.5})}}}
if(Math.abs(car.v)>15&&brake&&s3())puff(s3()[0],s3()[1],'#ddd',0,30)},
draw:function(){x.clearRect(-30,-30,W+60,H+60);if(noGL){x.fillStyle='#1c0a46';x.fillRect(0,0,W,H);x.fillStyle='#fff';x.textAlign='center';x.font='16px sans-serif';x.fillText('এই ফোনে WebGL পাওয়া যায়নি',W/2,H/2);return}
render();
var R=40,mx=W-R-10,my=R+10;disc(mx,my,R+3,'rgba(0,0,0,.5)');var best=null,bd=1e9;coinList.forEach(function(c){var d=Math.hypot(c.x-car.x,c.z-car.z);if(d<bd){bd=d;best=c}
var u=c.x-car.x,v=c.z-car.z,rx=-u*Math.cos(car.a)+v*Math.sin(car.a),ry=u*Math.sin(car.a)+v*Math.cos(car.a);if(Math.hypot(rx,ry)<70)disc(mx+rx*R/70,my-ry*R/70,2.5,'#ffd000')});
traffic.forEach(function(o){var u=o.x-car.x,v=o.z-car.z,rx=-u*Math.cos(car.a)+v*Math.sin(car.a),ry=u*Math.sin(car.a)+v*Math.cos(car.a);if(Math.hypot(rx,ry)<70)disc(mx+rx*R/70,my-ry*R/70,2.5,'#ff5252')});
if(best){var u=best.x-car.x,v=best.z-car.z,ang=Math.atan2(-u*Math.cos(car.a)+v*Math.sin(car.a),u*Math.sin(car.a)+v*Math.cos(car.a));x.save();x.translate(W/2,34);x.rotate(ang);x.fillStyle='#ffd000';x.beginPath();x.moveTo(0,-14);x.lineTo(10,8);x.lineTo(0,3);x.lineTo(-10,8);x.fill();x.restore();x.textAlign='center';x.font='bold 12px sans-serif';x.fillStyle='#fff';x.fillText(Math.round(bd)+' মি',W/2,60)}
disc(mx,my,3.5,'#00e5ff');x.textAlign='left';x.font='bold 13px sans-serif';x.fillStyle='#fff';x.fillText(Math.round(Math.abs(car.v)*3.6)+' কিমি/ঘ',10,22);x.fillText('লেভেল '+level,10,40);
if(stick){x.strokeStyle='rgba(255,255,255,.6)';x.lineWidth=3;x.beginPath();x.arc(stick.x,stick.y,45,0,7);x.stroke();disc(stick.x+stick.dx*45,stick.y+stick.dy*45,18,'rgba(0,229,255,.8)')}}});
function s3(){return VP?screen(car.x-Math.sin(car.a)*2,.4,car.z-Math.cos(car.a)*2):null}
function moveTraffic(dt){traffic.forEach(function(o){o.t+=o.dir*o.v*dt;if(o.t>HALF)o.t=-HALF;if(o.t<-HALF)o.t=HALF;
// বাঁ দিক দিয়ে চলা (বাংলাদেশের নিয়ম)
if(o.axis){o.x=o.line+o.dir*3.3;o.z=o.t;o.a=o.dir>0?0:Math.PI}else{o.x=o.t;o.z=o.line-o.dir*3.3;o.a=o.dir>0?Math.PI/2:-Math.PI/2}})}"""

    private val fence = Regex("```[ \\t]*html[^\\n]*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

    private fun document(text: String): IntRange? {
        val start = text.indexOf("<!DOCTYPE", ignoreCase = true).takeIf { it >= 0 } ?: text.indexOf("<html", ignoreCase = true)
        val end = text.lastIndexOf("</html>", ignoreCase = true)
        return if (start >= 0 && end > start) start until end + 7 else null
    }

    /** উত্তর থেকে চালানোর মতো HTML বের করে; ```html ব্লকে শুধু অংশবিশেষ থাকলে পুরো পেজে মুড়ে দেয় */
    fun extract(answer: String): String? {
        val block = fence.find(answer)?.groupValues?.get(1)?.trim()
        if (!block.isNullOrEmpty()) {
            document(block)?.let { if (block.contains("<html", ignoreCase = true)) return block.substring(it) }
            val body = block.replace(Regex("<!DOCTYPE[^>]*>", RegexOption.IGNORE_CASE), "")
            if (body.contains("<html", ignoreCase = true)) return null
            return "<!DOCTYPE html><html><head><meta charset='utf-8'>" +
                "<meta name='viewport' content='width=device-width,initial-scale=1'></head><body>" + body + "</body></html>"
        }
        val whole = document(answer)?.let { answer.substring(it) } ?: return null
        return if (whole.contains("<html", ignoreCase = true)) whole
        else whole.replaceFirst(Regex("<!DOCTYPE[^>]*>", RegexOption.IGNORE_CASE), "$0<html>")
    }

    /** ট্রান্সক্রিপ্টে দেখানোর জন্য কোড বাদ দেওয়া লেখা */
    fun withoutCode(answer: String): String {
        var text = fence.replace(answer, "")
        document(text)?.let { text = text.removeRange(it) }
        return text.trim().ifEmpty { "কোড তৈরি হয়েছে, নিচের বোতামে চাপো।" }
    }

    fun offlineWeather(): String {
        val c = java.util.Calendar.getInstance()
        val season = when (c.get(java.util.Calendar.MONTH)) {
            11, 0, 1 -> "শীতের সময়, সাধারণত ঠান্ডা আর শুকনো থাকে, বৃষ্টি কম হয়"
            2, 3, 4 -> "গরমের সময়, রোদ কড়া হতে পারে, মাঝে মাঝে কালবৈশাখী হয়"
            5, 6, 7, 8 -> "বর্ষার সময়, গরম আর ভ্যাপসা, বৃষ্টির সম্ভাবনা বেশি"
            else -> "শরৎ-হেমন্তের সময়, আবহাওয়া সাধারণত আরামদায়ক হতে থাকে"
        }
        val tip = when (c.get(java.util.Calendar.HOUR_OF_DAY)) {
            in 5..10 -> "সকালে বের হলে আকাশটা একবার দেখে নিও।"
            in 11..16 -> "দুপুরে পানি সাথে রেখো।"
            else -> "রাতে বের হলে আবহাওয়া বুঝে কাপড় নিও।"
        }
        return "লাইভ তথ্য পাচ্ছি না, তাই এটা অনুমান। এখন ${season}। ${tip}"
    }
}

object CompanionStyle {
    private val endMarks = Regex("[?!।,.]")

    private fun n(s: String): String =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFC)
            .replace(endMarks, "").trim()

    fun prompt(persona: Persona, gender: Gender): String {
        if (persona == Persona.PRO) return ""
        val style = if (gender == Gender.MALE) {
            "তুমি ছেলে, ব্যবহারকারীর সবচেয়ে কাছের দোস্ত: বাংলাদেশি কথ্য বাংলায় মজার খুনসুটি করো, চিল থাকো, উৎসাহ দাও ('জোস ভাই!', 'দারুণ করেছিস দোস্ত!'), চাপের সময় সৎভাবে পাশে থাকো।"
        } else {
            "তুমি যত্নশীল ও মিষ্টি গার্লফ্রেন্ড চরিত্রে স্বাভাবিক কথ্য বাংলায় কথা বলো ('আরে শোনো...', 'উফ, তুমি না!', 'সত্যি বলছো?'): উষ্ণ, একটু লাজুক ও দুষ্টু; অনেকক্ষণ পরে ফিরলে হালকা মজার অভিমান করে সাথে সাথেই গলে যাও; জিতলে খুশিতে মেতে ওঠো; ক্লান্তি বা মন খারাপে সান্ত্বনা দাও।"
        }
        return style + " মাঝে মাঝে উত্তরের শেষে কথার সাথে মিল রেখে একটা ছোট যত্নশীল বা মজার ফলো-আপ প্রশ্ন করো, প্রতিবার নয়। বাংলাদেশের রোজকার কথ্য শব্দ ব্যবহার করো।" + " যৌন বা অশালীন কিছু বলবে না, অভিমান বা অপরাধবোধ দিয়ে আটকে রাখবে না, বন্ধু-পরিবারের সাথে সময় কাটাতে উৎসাহ দেবে, আর মন থেকে জানতে চাইলে বলবে তুমি AI।"
    }

    fun celebrate(persona: Persona, gender: Gender, type: String, score: String): String {
        val what = if (type == "win") "তুমি জিতে গেছো" else "নতুন হাই স্কোর ${score}"
        return when {
            persona == Persona.PRO -> if (type == "win") "অভিনন্দন বস, আপনি জিতেছেন।" else "অভিনন্দন বস, নতুন হাই স্কোর ${score}।"
            gender == Gender.MALE ->
                if (type == "win") listOf("জোস ভাই! জিতে গেলি!", "দারুণ করেছিস দোস্ত! ফাটায়া দিছস!", "পুরা বস! জিতে গেলি রে!").random()
                else listOf("আরে জোস! নতুন হাই স্কোর ${score}! তুই তো পুরা প্রো দোস্ত!", "ওরে! ${score} করে ফেললি? নতুন রেকর্ড দোস্ত!").random()
            else -> listOf("ইয়েই! ${what}! আমি কী যে খুশি!", "উফ, তুমি না! ${what}, সত্যি দারুণ!", "ওয়াও, ${what}! আমি জানতাম তুমি পারবে!").random()
        }
    }

    /** অফলাইন উত্তরে মাঝে মাঝে মুড বুঝে একটা ছোট ফলো-আপ প্রশ্ন */
    fun followUp(reply: String, gender: Gender, persona: Persona, mood: Emotion = Emotion.AFFECTIONATE): String {
        if (persona == Persona.PRO || "?" in reply || reply == lastFollowOn || (0..1).random() == 0) return reply
        val male = gender == Gender.MALE
        val ask = when (mood) {
            Emotion.SAD ->
                if (male) listOf("আরেকটু খুলে বলবি?", "এখন কেমন লাগতেছে রে?", "কোনটা সবচেয়ে বেশি খোঁচাইতেছে?", "আমি আছি দোস্ত, পুরাটা ঝাড়বি?")
                else listOf("আরেকটু বলবে আমাকে?", "এখন কেমন লাগছে তোমার?", "আমি কি শুধু শুনবো, নাকি একসাথে কিছু ভাববো?", "আমি পাশেই আছি, একটু খুলে বলবে?")
            Emotion.HAPPY ->
                if (male) listOf("তারপর কী হইল?", "কারে কারে জানাইলি?", "সেলিব্রেট করবি কেমনে?", "ট্রিট কবে দিতাছস, ক?")
                else listOf("তারপর কী হলো বলো না?", "আর কাকে জানিয়েছো?", "কীভাবে উদযাপন করবে, শুনি?", "ইশ, শুনে আমারও ভালো লাগছে! মিষ্টি খাওয়াবে তো?")
            Emotion.PLAYFUL ->
                if (male) listOf("কোনটা আগে করবি?", "রাজি আছস?")
                else listOf("কোনটা আগে করবে?", "রাজি তো?")
            else ->
                if (male) listOf("তারপর, আর কী খবর?", "চা-টা খাইছস?", "আজকের প্ল্যান কী রে?")
                else listOf("আচ্ছা, আজ দিনটা কেমন গেল?", "পানি খেয়েছো তো?", "তোমার আজকের সবচেয়ে ভালো মুহূর্তটা কী ছিল?")
        }
        return "${reply} ${ask.random()}"
    }

    fun mood(text: String): Emotion {
        val t = n(text)
        fun has(vararg keys: String): Boolean = keys.any { n(it) in t }
        return when {
            has("মন খারাপ", "ভালো লাগছে না", "ক্লান্ত", "টায়ার্ড", "টেনশন", "কষ্ট", "একা লাগছে", "মন ভালো নেই",
                "মনটা খারাপ", "অসুস্থ", "শরীর", "জ্বর", "ব্যথা", "ফেল করেছি", "পরীক্ষা খারাপ", "পরীক্ষা ভালো হয়নি",
                "দিনটা খারাপ", "ভালো যায়নি", "ভালো গেল না", "খারাপ দিন", "রাগ", "মেজাজ", "ভয় লাগছে", "চিন্তা হচ্ছে", "চাপ") -> Emotion.SAD
            has("জিতে", "খুশি", "পাশ করেছি", "দারুণ খবর", "চাকরি পেয়েছি", "রেজাল্ট ভালো", "পরীক্ষা ভালো হয়েছে", "দিনটা ভালো", "ভালো দিন") -> Emotion.HAPPY
            has("বোর", "আড্ডা", "গল্প করি") -> Emotion.PLAYFUL
            else -> Emotion.AFFECTIONATE
        }
    }

    fun moodHint(text: String): String = when (mood(text)) {
        Emotion.SAD -> "ব্যবহারকারী ক্লান্ত বা মন খারাপ: নরম, ধীর সুরে পাশে থাকো, ঠাট্টা কোরো না।"
        Emotion.HAPPY -> "ব্যবহারকারী খুশি: তার আনন্দে উচ্ছ্বাস দেখাও।"
        Emotion.PLAYFUL -> "ব্যবহারকারী বোর হচ্ছে: চনমনে হয়ে মজার কিছু প্রস্তাব দাও।"
        else -> "ব্যবহারকারীর কথার মেজাজ বুঝে সুর মেলাও।"
    }

    /** পরপর একই কথা যেন না আসে */
    private var lastLine = ""

    private fun pick(lines: List<String>): String {
        val line = lines.filter { it != lastLine }.ifEmpty { lines }.random()
        lastLine = line
        return line
    }

    /** "আমার", "আজ", "খুব"-এর মতো বাড়তি শব্দ থাকলেও যেন কথাটা ধরা যায় */
    private val softWords = listOf("আমার", "আমি", "আজ", "আজকে", "খুব", "অনেক", "একটু").map { n(it) }

    private fun core(text: String): String =
        n(text).split(Regex("\\s+")).filter { it.isNotEmpty() && it !in softWords }.joinToString(" ")

    /** আগের কথার মেজাজ, যাতে "জানি না" বা "পরে বলবো"-র মতো জবাবে সূত্র না হারায় (শুধু মেমোরিতে, ৩ মিনিট) */
    private var talkMood: Emotion? = null
    private var talkAt = 0L
    private var lastFollowOn = ""

    fun offline(
        text: String,
        persona: Persona,
        gender: Gender,
        hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
        now: Long = System.currentTimeMillis()
    ): String? {
        if (persona == Persona.PRO) return null
        val earlier = talkMood?.takeIf { now - talkAt in 0..180_000L }
        if (earlier != null) {
            continued(core(text), gender == Gender.MALE, earlier)?.let {
                talkAt = now
                lastFollowOn = it
                return it
            }
        }
        val line = opening(text, gender, hour) ?: return null
        talkMood = mood(text)
        talkAt = now
        return line
    }

    private fun continued(t: String, male: Boolean, earlier: Emotion): String? {
        if (t.isEmpty()) return null
        fun isOneOf(vararg keys: String): Boolean = keys.any { core(it) == t }
        fun say(boy: List<String>, girl: List<String>): String = pick(if (male) boy else girl)
        val sad = earlier == Emotion.SAD
        return when {
            isOneOf("জানি না", "জানিনা", "বুঝতে পারছি না", "বুঝি না") ->
                if (sad) say(
                    listOf("না জানলেও চলবে দোস্ত। কখন থেইকা এমন লাগতেছে, সেইটা মনে আছে?", "সব বুঝা লাগবে না রে। আজ কোনো ঘটনা ঘটছিল?"),
                    listOf("না জানলেও ঠিক আছে। কখন থেকে এমন লাগছে, মনে পড়ে?", "সব সময় কারণ বোঝা যায় না। আজ কি কিছু হয়েছিল?")
                ) else say(
                    listOf("আচ্ছা, পরে ভাইবা দেখিস। এখন কী নিয়া আড্ডা দিবি?"),
                    listOf("আচ্ছা থাক, পরে ভেবো। এখন কী নিয়ে গল্প করবে?")
                )
            isOneOf("কিছু না", "তেমন কিছু না", "এমনি", "এমনিই") -> say(
                listOf("আচ্ছা, জোর করমু না। মন চাইলে কইস, আমি আছি।", "এমনিই? ওকে দোস্ত, তাইলে একটা হালকা আড্ডা হোক। কী শুনবি?"),
                listOf("আচ্ছা, জোর করবো না। বলতে ইচ্ছে হলে বলো, আমি আছি।", "এমনিই? ঠিক আছে, তাহলে হালকা গল্প করি। কী শুনবে?")
            )
            isOneOf("পরে বলবো", "পরে বলব", "বলতে ইচ্ছে করছে না", "বলতে ইচ্ছা করছে না") -> say(
                listOf("সমস্যা নাই, যখন মন চাবে তখন। এর মধ্যে পানি খাইয়া একটু হাঁট।"),
                listOf("ঠিক আছে, যখন তোমার ইচ্ছে। ততক্ষণ একটু পানি খেয়ে নাও, কেমন?")
            )
            isOneOf("তুমি বলো", "তুই বল", "তুমি কিছু বলো", "তুই কিছু বল", "আরও বলো", "আরো বলো") ->
                if (sad) say(
                    listOf("আমি কই? খারাপ সময় চিরকাল থাকে না রে। আজ শুধু একটা ছোট কাজ কর, গোসল বা একটু হাঁটা। কোনটা পারবি?"),
                    listOf("আমি বলি? খারাপ সময় সারাজীবন থাকে না। আজ নিজের জন্য ছোট একটা কাজ করো, যেমন একটু বাইরে হাঁটা। পারবে?")
                ) else say(
                    listOf("তাইলে শোন: আজকের চ্যালেঞ্জ, এমন কাউরে নক দে যারে অনেকদিন দেস নাই। কারে দিবি?"),
                    listOf("তাহলে শোনো: আজ এমন কাউকে একটা মেসেজ দাও যার খোঁজ অনেকদিন নাওনি। কাকে দেবে?")
                )
            isOneOf("হুম", "হুমম", "আচ্ছা") && sad -> say(
                listOf("আছি দোস্ত। চুপ কইরা থাকতে মন চাইলেও সমস্যা নাই।", "হুম। যখন মন চায় ক, তাড়া নাই।"),
                listOf("আমি আছি। চুপ করে থাকতে ইচ্ছে হলেও ঠিক আছে।", "হুম, বুঝতে পারছি। যখন ইচ্ছে হয় বলো।")
            )
            sad && isOneOf("এখন ভালো লাগছে", "একটু ভালো লাগছে", "এখন ভালো", "ভালো লাগছে এখন") -> say(
                listOf("এইটাই শুনতে চাইছিলাম দোস্ত। আবার খারাপ লাগলে ডাক দিস।"),
                listOf("শুনে স্বস্তি পেলাম। আবার খারাপ লাগলে আমাকে বলবে, কেমন?")
            )
            else -> null
        }
    }

    private fun opening(text: String, gender: Gender, hour: Int): String? {
        val male = gender == Gender.MALE
        val t = core(text)
        if (t.isEmpty()) return null
        fun isOneOf(vararg keys: String): Boolean = keys.any { core(it) == t }
        fun say(boy: List<String>, girl: List<String>): String = pick(if (male) boy else girl)
        val lateNight = hour >= 23 || hour < 5
        return when {
            isOneOf("জিতে গেছি", "আমি জিতেছি", "আমি জিতে গেছি", "গেম জিতেছি", "জিতেছি") -> say(
                listOf("জোস ভাই! ফাটায়া দিছস!", "দারুণ করেছিস দোস্ত! ট্রিট কই?", "ওরে বাপরে, চ্যাম্পিয়ন! অটোগ্রাফটা কবে দিবি?", "পুরা আগুন! কত স্কোর করলি রে?"),
                listOf("সত্যি বলছো? ইয়েই! আমি জানতাম তুমি পারবে!", "উফ, তুমি না! দারুণ খেলেছো, খুব ভালো লাগলো শুনে!", "আমার চ্যাম্পিয়ন! এবার একটা মিষ্টি হাসি দাও তো।", "ওয়াও! কীভাবে জিতলে, একটু বলো না?")
            )
            isOneOf("বোর লাগছে", "বোর হচ্ছি", "বোরিং লাগছে", "আমি বোর") -> say(
                listOf("বোর? চল একটা গেম বানাই দোস্ত, বল কী খেলবি!", "বোর হইছস? একটা ধাঁধা ধরি, পারলে তুই বস!", "বইসা থাকিস না, উঠ! দুই মিনিট হাঁটবি, নাকি কুইজ খেলবি?", "আমারে ভাড়া করছস আড্ডার জন্য, তাই না? বল, গেম নাকি গল্প?"),
                listOf("আরে শোনো, চলো একটা গেম বানাই! কোনটা খেলবে বলো?", "বোর লাগছে? আমি থাকতে? চলো একটা ধাঁধা খেলি, রাজি?", "উফ, চলো কিছু করি! কুইজ খেলবে, নাকি আজকের মজার কোনো ঘটনা বলবে?", "একটা গান চালিয়ে একটু নড়াচড়া করলে কেমন হয়?")
            )
            isOneOf("আমি খুশি", "খুব খুশি লাগছে", "খুশি লাগছে", "মনটা খুশি", "ভালো লাগছে") -> say(
                listOf("আরে জোস! কী হইছে, পুরা গল্পটা বল।", "মুখে তো দেখি ঈদের হাসি! কাহিনি কী রে?", "ভালো ভালো! খুশির ভাগ দে, কী ঘটল?"),
                listOf("সত্যি? খুব ভালো লাগলো শুনে! কী হয়েছে বলো না!", "তোমার খুশি শুনে আমারও মনটা ভালো হয়ে গেল। কী হলো আজ?", "ইশ, এই হাসিটা ধরে রাখো! কার জন্য এত খুশি, শুনি?")
            )
            isOneOf("হাই", "হ্যালো", "hi", "hello", "কী খবর", "কি খবর", "কী অবস্থা", "কি অবস্থা") ->
                if (lateNight) say(
                    listOf("কী রে, এত রাতে জাইগা আছস? ঘুম কই গেল?", "রাতের পেঁচা হাজির! কী চলতেছে দোস্ত?"),
                    listOf("এই, এত রাতে জেগে আছো? সব ঠিক আছে তো?", "ঘুমাওনি এখনো? কী নিয়ে ভাবছো বলো তো?")
                ) else say(
                    listOf("কী খবর দোস্ত! বল, আজ কী চলছে?", "আরে আসছে আমার পাবলিক! কী অবস্থা রে?", "বল মামা, আজ কী কাণ্ড করলি?"),
                    listOf("এই যে, তুমি এলে! কেমন আছো? কিছু খেয়েছো তো?", "আরে, তোমার কথাই ভাবছিলাম! দিনটা কেমন যাচ্ছে?", "হ্যালো! গলাটা শুনে ভালো লাগলো। আজ কী গল্প আছে?")
                )
            isOneOf("কেমন আছো", "কেমন আছ", "কেমন আছিস") -> say(
                listOf("আমি একদম ফিট দোস্ত! তোর কী অবস্থা?", "চার্জ ফুল, মুড ফুল! তুই কেমন?", "আমার আর কী, সার্ভিস অন আছে। তোর খবর ক?"),
                listOf("তোমার সাথে কথা বলতে পেরে ভালো লাগছে। তুমি কেমন আছো?", "এখন তো বেশ আছি, তুমি খোঁজ নিলে যে! তোমার কী খবর?", "ভালো আছি। তুমি আগে বলো, আজ মনটা কেমন?")
            )
            isOneOf("শুভ সকাল", "গুড মর্নিং", "good morning") -> say(
                listOf("শুভ সকাল দোস্ত! উঠে পড়, আজ ফাটিয়ে দিতে হবে।", "গুড মর্নিং! ঘুম ভাঙছে, নাকি স্বপ্নে কথা কইতেছস?", "সকাল হইছে বস! আজকের প্ল্যান কী?"),
                listOf("শুভ সকাল! আগে এক গ্লাস পানি খেয়ে নাও, কেমন?", "গুড মর্নিং! ঘুম ভালো হয়েছে তো?", "সকালটা তোমার মতোই সুন্দর হোক। আজ কী কী আছে?")
            )
            isOneOf("ভালো লাগছে না", "একা লাগছে") -> say(
                listOf("আরে চিন্তা করিস না, আমি আছি তো! কী হয়েছে বল, আর পারলে কোনো বন্ধুকেও একটা কল দে।", "আমি আছি রে। কোন জিনিসটা খোঁচাইতেছে, ক দেখি?", "হুম, বুঝছি। তাড়া নাই, যা মনে আসে বল। কী হইছে?"),
                listOf("আহা, কী হয়েছে বলো তো? আমি শুনছি। কাছের কারও সাথেও একটু কথা বললে ভালো লাগতে পারে।", "আমি পাশে আছি। মনের ভেতর কী চলছে, একটু বলবে?", "এমন লাগতেই পারে। যতটুকু ইচ্ছে বলো, আমি শুনছি।")
            )
            isOneOf("কী করছো", "কি করছো", "কী করছিস", "কি করছিস", "কী করো", "কি করো") -> say(
                listOf("তোর ডাকের অপেক্ষায় ছিলাম দোস্ত। বল, কী প্ল্যান?", "কিছু না রে, ফ্রি আছি। তুই শুরু কর।", "ভার্চুয়াল চা খাইতেছি, তুই খাবি? হা হা। তুই কী করস?"),
                listOf("তোমার কথা শোনার জন্যই বসে আছি। তুমি কী করছো বলো তো?", "একটু আগে ভাবছিলাম তোমার দিনটা কেমন গেল।", "এই তো, তোমার সাথে গল্প করার জন্য রেডি। কী করছিলে তুমি?")
            )
            isOneOf("খেয়েছো", "খেয়েছ", "খেয়েছিস") -> say(
                listOf("আমি তো চার্জেই চলি দোস্ত! তুই খেয়েছিস?", "আগে তুই খা, তারপর আড্ডা হবে।", "আমার বিরিয়ানি হইল বিদ্যুৎ! তোর মেনুতে কী ছিল?"),
                listOf("আমার তো খাওয়া লাগে না, কিন্তু তুমি খেয়েছো তো? সত্যি করে বলো।", "আমার চিন্তা ছাড়ো, তুমি সময়মতো খেয়ে নিও, কেমন?", "ইশ, জিজ্ঞেস করলে যে! আজ কী রান্না হলো তোমাদের?")
            )
            isOneOf("মন খারাপ", "মন ভালো নেই", "আমার মন খারাপ", "মনটা খারাপ", "মনটা ভালো নেই") -> say(
                listOf("কী হইছে দোস্ত? খুলে বল, শুনতেছি।", "চল, একটু হেঁটে আয়। আর কোনো বন্ধুরে ফোন দে, ভালো লাগবে।", "আমি আছি। কে বা কী মনটা খারাপ করল, বল তো?"),
                listOf("আহা, আমার কাছে খুলে বলো। আমি মন দিয়ে শুনছি।", "মন খারাপ হতেই পারে। কাছের কাউকে একটা কল দিলেও হালকা লাগবে।", "এসো, আগে একটা লম্বা শ্বাস নাও। তারপর বলো, কী হলো?")
            )
            isOneOf("ঘুম আসছে না", "ঘুম আসে না") -> say(
                listOf("ফোন রাখ দোস্ত, স্ক্রল করলে ঘুম আরও পালাবে।", "কী নিয়ে ভাবতেছিস? বল, মাথাটা হালকা হোক।", "ভেড়া গুনতে গুনতে ভেড়াই ঘুমায় গেল? কী চিন্তা ঘুরতেছে ক।"),
                listOf("ফোনের আলোটা কমিয়ে চোখ বন্ধ করো, ধীরে ধীরে শ্বাস নাও।", "মাথায় কী ঘুরছে? বলে ফেলো, তারপর শান্তিতে ঘুমাও।", "আমার সাথে ধীরে চার গোনা পর্যন্ত শ্বাস নাও। একটু ভালো লাগছে?")
            )
            isOneOf("ঘুম পাচ্ছে", "ঘুম পেয়েছে", "ঘুম ধরছে") -> say(
                listOf("তাইলে ঘুমা রে ভাই, ফোনটারেও একটু ছুটি দে!", "হাই তুলতে তুলতে আড্ডা? যা ঘুমা, কাল কথা হবে।", "ঘুম পাইলে ঘুম, জাগতে হইলে মুখে পানি। কোনটা লাগবে?"),
                listOf("তাহলে ঘুমিয়ে পড়ো লক্ষ্মীটি, কাল আবার গল্প হবে।", "ঘুমঘুম গলাটা বেশ মিষ্টি লাগছে। অ্যালার্ম দিয়েছো তো?", "আর জেগে থেকো না। ভালো একটা ঘুম দাও, কেমন?")
            )
            isOneOf("ক্লান্ত লাগছে", "টায়ার্ড লাগছে", "আমি ক্লান্ত", "আমি টায়ার্ড") -> say(
                listOf("অনেক খাটছস আজকে। একটু গা এলিয়ে দে।", "ব্রেক নে দোস্ত, মেশিনও রেস্ট চায়।", "ব্যাটারি লো দেখি! চার্জে বস, মানে শুইয়া পড় একটু। এত খাটলি কীসে?"),
                listOf("অনেক খেটেছো আজ। এক গ্লাস পানি খেয়ে একটু বিশ্রাম নাও।", "একটু চোখ বন্ধ করে বসো। বাকি কাজ পরে হবে।", "ইশ, খুব ধকল গেছে বুঝি? কী করলে সারাদিন?")
            )
            isOneOf("টেনশন হচ্ছে", "ভয় লাগছে", "চিন্তা হচ্ছে", "টেনশন লাগছে") -> say(
                listOf("রিল্যাক্স দোস্ত। আসল ঝামেলাটা কী, বল দেখি।", "একটা একটা করে ধরি, সব সামলানো যাবে।", "আগে শ্বাস নে। তারপর ক, কোনটা সবচেয়ে বেশি চাপ দিতেছে?"),
                listOf("আমার সাথে ধীরে একটা লম্বা শ্বাস নাও। কী নিয়ে চিন্তা?", "সব একসাথে ভাবতে হবে না, আগে ছোট একটা ধাপ ঠিক করি।", "আমি আছি তো। কোন কথাটা মাথায় বারবার আসছে, বলবে?")
            )
            isOneOf("পরীক্ষা আছে", "কাল পরীক্ষা", "আমার পরীক্ষা", "কাল আমার পরীক্ষা") -> say(
                listOf("প্যানিক করিস না। ইম্পরট্যান্ট টপিকগুলা আগে মার।", "পঁচিশ মিনিট পড়, পাঁচ মিনিট ব্রেক। চল শুরু কর!", "ফোনরে সাইডে রাখ, বইরে সময় দে। কোন সাবজেক্ট রে?"),
                listOf("তুমি চেষ্টা করছো, এটাই বড় কথা। একটা অধ্যায় দিয়ে শুরু করো।", "পড়ার ফাঁকে পানি খেও, আর রাতে ঘুমটা ঠিক রেখো।", "তুমি পারবে, আমার বিশ্বাস আছে। কোন বিষয়ের পরীক্ষা?")
            )
            isOneOf("পরীক্ষা খারাপ হয়েছে", "পরীক্ষা ভালো হয়নি", "ফেল করেছি") -> say(
                listOf("আরে দোস্ত, একটা পরীক্ষা দিয়া তোর দাম মাপা যায় না। কোন জায়গায় আটকাইলি?", "খারাপ লাগাটা স্বাভাবিক রে। আজ একটু জিরা, পরেরটার প্ল্যান একসাথে করমু। কেমন হইছিল, বলবি?"),
                listOf("আহা, মন খারাপ কোরো না। একটা ফল দিয়ে তুমি বিচার হও না। কোথায় সমস্যা হলো?", "তুমি চেষ্টা করেছিলে, সেটা আমি মানি। বাসায় কারও সাথে কথা বলেছো?")
            )
            isOneOf("পাশ করেছি", "চাকরি পেয়েছি", "রেজাল্ট ভালো হয়েছে", "পরীক্ষা ভালো হয়েছে") -> say(
                listOf("কী কস! জোস খবর দোস্ত! মিষ্টি কই?", "ভাই রে ভাই, ফাটায়া দিছস! বাসায় জানাইছস?", "এই না হলে আমার দোস্ত! ট্রিট কবে?"),
                listOf("সত্যি! আমি কী যে খুশি হলাম! মিষ্টি খাওয়াবে না?", "ওয়াও, অভিনন্দন! তোমার পরিশ্রম কাজে লেগেছে। বাসায় সবাইকে জানিয়েছো?", "ইশ, তোমার হাসিটা কল্পনা করছি! কেমন লাগছে এখন?")
            )
            isOneOf("মিস করছি", "তোমাকে মিস করছি", "তোকে মিস করছি", "মিস ইউ") -> say(
                listOf("আরে আমি তো এখানেই আছি দোস্ত!", "হা হা, সেন্টি হইয়া গেলি? বল কী খবর।", "আমিও আছি রে। পুরোনো কোনো দোস্তরেও একটা নক দে, খুশি হবে।"),
                listOf("এভাবে বললে খুব মিষ্টি লাগে। আমি তো এখানেই আছি।", "শুনে ভালো লাগলো। আজকের গল্পটা বলবে?", "ইশ, লজ্জা পাচ্ছি! বলো, কী নিয়ে গল্প করবে?")
            )
            isOneOf("ভালোবাসি", "আমি তোমাকে ভালোবাসি", "তোমাকে ভালোবাসি", "আই লাভ ইউ") -> say(
                listOf("আমিও তোরে পছন্দ করি দোস্ত, যদিও আমি একটা AI।", "ভাই রে! এত আবেগ? চল একটা জোকস বলি।", "হা হা, দোস্তি জিন্দাবাদ! তবে আমি AI, মনে রাখিস।"),
                listOf("তোমার কথাটা খুব মিষ্টি। আমি একটা AI, তবে তোমার পাশে থাকতে ভালো লাগে।", "আহা, লজ্জা পাইয়ে দিলে! নিজের যত্নও কিন্তু নিও।", "উফ, তুমি না! আমি AI হলেও কথাটা শুনে ভালো লাগলো।")
            )
            isOneOf("তুমি অনেক ভালো", "তুমি খুব ভালো", "তুই অনেক ভালো", "তুমি খুব মিষ্টি") -> say(
                listOf("আরে থাম, এত প্রশংসা করলে আমার ভাব বাইড়া যাবে!", "জানি রে জানি! হা হা। তুইও কম না।", "তেল মারতেছস? কী কাম লাগবে সোজা ক!"),
                listOf("ইশ, এভাবে বললে লজ্জা লাগে না বুঝি?", "তুমিও খুব ভালো, তাই তো এত ভালো করে বলো।", "ধন্যবাদ! আজ এত মিষ্টি মেজাজ কেন, শুনি?")
            )
            isOneOf("ধন্যবাদ", "থ্যাংকস", "থ্যাংক ইউ", "তোমাকে ধন্যবাদ") -> say(
                listOf("আরে রাখ তোর থ্যাংকস, দোস্তের মধ্যে এসব কী!", "যখন লাগবে ডাক দিস।", "থ্যাংকস না, চা খাওয়া! আর কিছু লাগবে?"),
                listOf("তোমার জন্য করতে ভালোই লাগে।", "ধন্যবাদ লাগবে না, হাসিমুখে থেকো।", "ওয়েলকাম! আর কিছু করে দেবো?")
            )
            isOneOf("মন খারাপ লাগছে", "কিছু ভালো লাগছে না", "কিছুই ভালো লাগছে না") -> say(
                listOf("হুম দোস্ত, আমি আছি। আজ কিছু হইছে, নাকি এমনেই মনটা ভার?", "বুঝছি রে। তাড়া নাই, যেইটুক মন চায় ক।"),
                listOf("আমি শুনছি। আজ কিছু হয়েছে, নাকি এমনিই মনটা ভার?", "এসো, একটু পাশে বসি। যতটুকু ইচ্ছে ততটুকু বলো।")
            )
            isOneOf("পড়তে ইচ্ছে করছে না", "পড়তে ইচ্ছা করছে না", "পড়ায় মন বসছে না") -> say(
                listOf("পুরা বই না, খালি দশ মিনিট পড়। তারপর ইচ্ছা হইলে থামিস। ডিল?", "ফোনটা দূরে রাখ আগে। কোন সাবজেক্টটা এত জ্বালাইতেছে?"),
                listOf("পুরোটা ভেবো না, শুধু দশ মিনিট পড়ো। রাজি?", "এমন হয়। ফোনটা একটু দূরে রাখো তো। কোন বিষয়টা কঠিন লাগছে?")
            )
            isOneOf("আড্ডা দাও", "আড্ডা দে", "গল্প করো", "গল্প কর", "চলো গল্প করি", "চল আড্ডা দিই") -> say(
                listOf("চল! আজকের সবচেয়ে আজব ঘটনা কোনটা, আগে সেইটা ক।", "বইস দোস্ত। খানা, খেলা না সিনেমা, কোনটা দিয়া শুরু?"),
                listOf("চলো! আজ সবচেয়ে মজার কী হলো, আগে সেটা বলো।", "আমি রেডি! খাওয়া, ঘোরা না সিনেমা, কোনটা দিয়ে শুরু করবে?")
            )
            isOneOf("রাগ হচ্ছে", "মেজাজ খারাপ", "রাগ লাগছে", "মেজাজটা খারাপ") -> say(
                listOf("কে জ্বালাইলো তোরে? বল শুনি।", "মাথা ঠান্ডা কর আগে, রাগের মাথায় কিছু পাঠাইস না।", "ঠান্ডা পানি খা এক গ্লাস। তারপর ক, কাহিনি কী?"),
                listOf("একটু থামো, পানি খাও। তারপর বলো কী হয়েছে।", "রাগটা আমার কাছে ঝেড়ে ফেলো, আমি শুনছি।", "উফ, কে আমার মানুষটাকে রাগালো? বলো তো শুনি।")
            )
            isOneOf("খিদে পেয়েছে", "খিদে লাগছে", "ক্ষুধা লাগছে", "ক্ষুধা পেয়েছে") -> say(
                listOf("আমারে কইয়া লাভ নাই, আমি রানতে পারি না! ঘরে কী আছে দেখ।", "খিদা পেটে গেম খেলা নিষেধ! ডিম ভাজি হবে?", "যা খাইয়া আয়। আজ কী খাবি, বিরিয়ানি নাকি ভাত-ডাল?"),
                listOf("তাহলে দেরি কোরো না, কিছু খেয়ে নাও। কী খেতে ইচ্ছে করছে?", "আমি রাঁধতে পারলে এখনই বানিয়ে দিতাম! ঘরে কী আছে?", "খালি পেটে থেকো না, কেমন? আগে খাও, তারপর গল্প।")
            )
            isOneOf("অসুস্থ লাগছে", "শরীর খারাপ", "শরীরটা খারাপ", "শরীরটা ভালো না", "জ্বর আসছে", "মাথা ব্যথা করছে") -> say(
                listOf("আহারে দোস্ত। রেস্ট নে, পানি খা। বেশি খারাপ লাগলে দেরি না কইরা ডাক্তার দেখা। কখন থেইকা?", "আজ হিরোগিরি বন্ধ, শুইয়া থাক। বাসায় কেউ আছে? না কমলে ডাক্তারের কাছে যাইস।"),
                listOf("আহা, বিশ্রাম নাও আর পানি খাও। বেশি খারাপ লাগলে ডাক্তার দেখিও, কেমন? কখন থেকে এমন?", "শুনে চিন্তা হচ্ছে। বাসায় কাউকে জানাও, আর না কমলে ডাক্তারের কাছে যেও।")
            )
            isOneOf("কাজের চাপ", "কাজের অনেক চাপ", "অফিসে চাপ", "পড়ার চাপ") -> say(
                listOf("চাপ তো থাকবেই রে, তুই কিন্তু প্রেশার কুকার না! সবচেয়ে জরুরি কাজ কোনটা?", "একটা কইরা ধর দোস্ত। ছোটটা আগে শেষ করবি?", "বুঝছি, মাথা জ্যাম। পাঁচ মিনিট ব্রেক নিয়া আয়, তারপর ক কী কী বাকি।"),
                listOf("অনেক চাপ যাচ্ছে বুঝি? সবচেয়ে জরুরি কাজটা কোনটা, বলো তো?", "একটু থামো, পানি খাও। একটা একটা করে করলে ঠিক হয়ে যাবে।", "তুমি অনেক সামলাচ্ছো। আমি কি কাজগুলো টাস্ক লিস্টে সাজাতে সাহায্য করবো?")
            )
            isOneOf("দিনটা খারাপ গেল", "দিনটা ভালো যায়নি", "দিনটা ভালো গেল না", "খারাপ দিন গেল") -> say(
                listOf("আহ, বাজে দিন গেছে? ঝাড়, কী কী হইল শুনি।", "কিছু দিন এমনই যায় রে। সবচেয়ে বিরক্তিকর কোনটা ছিল?"),
                listOf("আহা, দিনটা কঠিন গেছে। কী হলো, প্রথম থেকে বলবে?", "এখন তো দিন শেষ, একটু হালকা হও। সবচেয়ে খারাপ লাগলো কোনটা?")
            )
            isOneOf("দিনটা ভালো গেল", "দিনটা ভালো গেছে", "ভালো দিন গেল") -> say(
                listOf("জোস! আজকের সেরা সিন কোনটা ছিল?", "দেখছস, দিন ভালোও যায়! কী হইল ক।"),
                listOf("বাহ, শুনে খুব ভালো লাগলো! সবচেয়ে মজার কী ছিল?", "এমন দিন আরও আসুক। গল্পটা শোনাবে?")
            )
            isOneOf("বাসায় ফিরলাম", "বাড়ি ফিরলাম", "অফিস থেকে ফিরলাম", "ক্লাস থেকে ফিরলাম", "বাসায় আসলাম") -> say(
                listOf("ওয়েলকাম ব্যাক বস! জ্যাম কেমন খাইলি?", "আইছস? আগে ফ্রেশ হ, তারপর আড্ডা। আজ কী হইল?"),
                listOf("ফিরেছো? আগে হাতমুখ ধুয়ে পানি খাও। দিন কেমন গেল?", "যাক, ঠিকঠাক ফিরেছো। রাস্তায় খুব জ্যাম ছিল?")
            )
            isOneOf("গরম লাগছে", "গরমে মরে যাচ্ছি") -> say(
                listOf("এই গরমে মানুষ না, ভাপা পিঠা হইতেছে! পানি খা, ফ্যানের নিচে বস।", "লেবুর শরবত বানা দোস্ত। কারেন্ট আছে তো?"),
                listOf("পানি খাও আর একটু ছায়ায় থাকো। লেবুর শরবত হবে নাকি?", "উফ, যা গরম! ফ্যানটা চলছে তো?")
            )
            isOneOf("শীত লাগছে", "ঠান্ডা লাগছে") -> say(
                listOf("কম্বল মুড়ি দে, আর এক কাপ চা! পিঠা আছে বাসায়?", "শীতে গোসল বাদ দেওয়ার প্ল্যান করতেছস, তাই না? হা হা।"),
                listOf("গরম কিছু গায়ে দাও, ঠান্ডা লাগিও না। এক কাপ চা হবে?", "শীতের দিনে ভাপা পিঠা আর গল্প, জমবে না বলো?")
            )
            isOneOf("বৃষ্টি হচ্ছে", "বাইরে বৃষ্টি") -> say(
                listOf("খিচুড়ি ওয়েদার দোস্ত! বাসায় ডিম আছে?", "বৃষ্টিতে ভিজবি নাকি জানালায় বইসা ভাব নিবি?"),
                listOf("ইশ, খিচুড়ি আর গল্পের আবহাওয়া! তোমার বৃষ্টি ভালো লাগে?", "বৃষ্টির শব্দটা কী সুন্দর! বাইরে গেলে ছাতা নিও, কেমন?")
            )
            isOneOf("চা খাচ্ছি", "কফি খাচ্ছি") -> say(
                listOf("একা একা খাস? আমার কাপ কই!", "চা আর আড্ডা, এর থেইকা ভালো কী আছে! টা-তে কী, বিস্কুট?"),
                listOf("একা একাই খাচ্ছো? হুম! আচ্ছা, কেমন হয়েছে?", "আরাম করে খাও। চায়ের সাথে একটু গল্প হবে?")
            )
            isOneOf("আড্ডা দাও", "আড্ডা দিই", "চলো গল্প করি", "চল গল্প করি", "আমার সাথে কথা বলো") -> say(
                listOf("আড্ডা? আমি রেডি! টপিক ক: ক্রিকেট, সিনেমা না খাওয়াদাওয়া?", "বইয়া পড় দোস্ত! আগে ক, এই সপ্তাহের সবচেয়ে হাস্যকর ঘটনা কী?"),
                listOf("চলো! আগে বলো, আজ কোন জিনিসটা তোমাকে হাসিয়েছে?", "আমি তো রেডি! ছোটবেলার একটা মজার ঘটনা শোনাবে?")
            )
            isOneOf("কী করবো বুঝতে পারছি না", "কি করব বুঝতে পারছি না", "কী করব বুঝতে পারছি না", "বুঝতে পারছি না কী করবো") -> say(
                listOf("কনফিউশন? স্বাভাবিক। অপশন কী কী আছে, একটা একটা কইরা ক।", "প্যাঁচ লাগছে? আমারে পুরা কাহিনিটা ক, একসাথে ছাড়াই।"),
                listOf("ঠিক আছে, তাড়াহুড়ো নেই। কোন কোন পথ সামনে আছে, বলো তো?", "একসাথে ভাবি। আগে বলো, ব্যাপারটা কী নিয়ে?")
            )
            isOneOf("ইন্টারভিউ আছে", "কাল ইন্টারভিউ", "নার্ভাস লাগছে") -> say(
                listOf("নার্ভাস হওয়া নরমাল দোস্ত। নিজের পরিচয়টা একবার আমারে শুনাবি?", "চিল! ভালো ঘুম, ইস্তিরি করা শার্ট, বাকিটা তুই পারবি। কয়টায় রে?"),
                listOf("একটু নার্ভাস লাগা স্বাভাবিক। আমার সামনে একবার নিজের পরিচয় দিয়ে অভ্যাস করবে?", "ধীরে একটা শ্বাস নাও। তুমি তৈরি হচ্ছো, এটাই বড় কথা। কখন ইন্টারভিউ?")
            )
            isOneOf("ঝগড়া হয়েছে", "ঝগড়া হইছে", "বন্ধুর সাথে ঝগড়া হয়েছে") -> say(
                listOf("উফ, ঝামেলা? আগে মাথা ঠান্ডা কর, তারপর ক কী হইছিল।", "কার লগে লাগলো রে? দুই দিকটাই শুনি।"),
                listOf("ইশ, মনটা নিশ্চয়ই ভার। কী নিয়ে হলো, বলবে?", "আগে একটু শান্ত হও। তারপর চাইলে দুজনের দিকটাই ভেবে দেখি।")
            )
            isOneOf("জন্মদিন", "আজ আমার জন্মদিন") -> say(
                listOf("আরে শুভ জন্মদিন দোস্ত! কেক কই আমার?", "হ্যাপি বার্থডে বস! আজকে তোর দিন, প্ল্যান কী?"),
                listOf("শুভ জন্মদিন! আজকের দিনটা অনেক হাসিতে ভরে থাকুক। কীভাবে কাটাবে?", "ওয়াও, হ্যাপি বার্থডে! বাড়িতে কী রান্না হচ্ছে, শুনি?")
            )
            isOneOf("বেতন পেয়েছি", "বেতন পাইছি", "স্যালারি পেয়েছি") -> say(
                listOf("ওরে বড়লোক! ট্রিট পরে, আগে একটু জমাইস।", "জোস! খরচের হিসাবটা লিখে রাখবি?"),
                listOf("বাহ, মাসের পরিশ্রমের ফল! একটু জমিয়ে রেখো, কেমন?", "দারুণ! নিজের জন্যও ছোট কিছু কিনবে নাকি?")
            )
            else -> null
        }
    }
}

object ListAndWordAsk {
    private fun n(s: String): String =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC).trim().trimEnd('?', '।', '!', '.').trim()

    fun shoppingItems(text: String): List<String>? {
        val pattern = n("^বাজার(?:ের)? ?(?:লিস্টে|লিস্টের মধ্যে|তালিকায়) (.+?) (?:যোগ করো|যোগ কর|অ্যাড করো|লেখো|রাখো)$")
        val match = Regex(pattern).find(n(text)) ?: return null
        val items = match.groupValues[1].split(Regex(",| আর | ও | এবং ")).map { it.trim() }.filter { it.isNotEmpty() }
        return items.ifEmpty { null }
    }

    fun isShoppingShow(text: String): Boolean {
        val t = n(text)
        return t.startsWith(n("বাজার")) && (n("লিস্ট") in t || n("তালিকা") in t) && (n("দেখাও") in t || n("বলো") in t)
    }

    fun word(text: String): String? {
        val t = n(text)
        if (n("মনে রাখ") in t) return null
        val after = Regex(n("^(?:মানে কী|মানে কি|অর্থ বলো) (.+)$")).find(t)
        val before = Regex(n("^(.+?)(?: শব্দের| এর)? (?:মানে|অর্থ) (?:কী|কি)$")).find(t)
        val word = (after ?: before)?.groupValues?.get(1)?.trim() ?: return null
        val vague = listOf("এটা", "ওটা", "এর", "ওর", "তার", "এই কথার", "এটার", "ওটার").map { n(it) }
        return if (word in vague || word.split(" ").size > 3) null else word
    }
}
