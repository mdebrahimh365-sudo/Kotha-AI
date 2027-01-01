package com.example.kothaai

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class OrbState(val label: String) {
    READY("MIC ON • READY"),
    LISTENING("LISTENING..."),
    THINKING("THINKING..."),
    SPEAKING("কথা AI SPEAKING...")
}

/** গবেষণা/শপিং প্যানেল: সারাংশ আর ক্লিক-করা-যায় এমন লিংকের সারি */
data class ResearchPanel(val title: String, val summary: String, val items: List<ResearchItem>)

/** Ask মোডে সংবেদনশীল কাজের আগে Allow/Deny ডায়ালগ */
data class ConfirmRequest(val title: String, val detail: String)

/** কথোপকথনের এক লাইন: you = ব্যবহারকারী, নইলে কথা AI। html = উত্তরে থাকা পুরো গেম/পেজ (থাকলে) */
data class TranscriptLine(val you: Boolean, val text: String, val html: String? = null)

/** সার্ভিস আর স্ক্রিন একই অবস্থা দেখায়: থিম, অরবের অবস্থা, শেষ উত্তর, ট্রান্সক্রিপ্ট, কণ্ঠ */
object UiState {
    var dark by mutableStateOf(true)
    var muted by mutableStateOf(false)
    var softUntil = 0L
    var showNews by mutableStateOf(false)
    var darkTheme by mutableStateOf("DARK")
    var orb by mutableStateOf(OrbState.READY)
    var emotion by mutableStateOf(Emotion.NORMAL)
    var reply by mutableStateOf("হ্যালো বস! বলো, কী করতে পারি?")
    var persona by mutableStateOf(Persona.CARING)
    var bilingual by mutableStateOf(false)

    /** ছেলে/মেয়ে কণ্ঠ (অবতারও এটা দেখে বদলায়) */
    var gender by mutableStateOf(Gender.FEMALE)
    var maleVoice: Boolean
        get() = gender == Gender.MALE
        set(value) { gender = if (value) Gender.MALE else Gender.FEMALE }
    var darkMode: Boolean
        get() = dark
        set(value) { dark = value }
    var xp: Int
        get() = totalXp
        set(value) { totalXp = value.coerceAtLeast(0); playerLevel = totalXp / 100 + 1 }
    var level: Int
        get() = playerLevel
        set(value) { playerLevel = value.coerceAtLeast(1) }

    /** ফোনে আসল ছেলে-কণ্ঠ ইনস্টল আছে কি না; null = এখনও জানা যায়নি */
    var maleVoiceReal by mutableStateOf<Boolean?>(null)

    /** শেষ উত্তর কোথা থেকে এসেছে: AI মডেলের নাম, নইলে "OFFLINE" */
    var modelBadge by mutableStateOf("OFFLINE")

    /** সর্বশেষ কথোপকথন (শুধু মেমোরিতে; অ্যাপ বন্ধ হলে মুছে যায়) */
    val transcript = mutableStateListOf<TranscriptLine>()

    var tasks by mutableStateOf<List<TaskItem>>(emptyList())

    var openStudio by mutableStateOf(false)
    var batterySaver by mutableStateOf(false)

    var noteCount by mutableStateOf(0)

    var gamingMode by mutableStateOf(false)
    var totalXp by mutableStateOf(0)
    var playerLevel by mutableStateOf(1)
    var streak by mutableStateOf(0)
    var useStreak by mutableStateOf(0)
    var timerEnd by mutableStateOf(0L)
    var stopwatchStart by mutableStateOf(0L)
    var activeTool by mutableStateOf("")
    var isListening by mutableStateOf(false)
    var isSpeaking by mutableStateOf(false)
    val chat = mutableStateListOf<TranscriptLine>()

    /** অটো পাইলট চালু কি না (হেডারে PILOT ব্যাজ) */
    var pilot by mutableStateOf(false)

    /** true = অবতার মুখ, false = অরব */
    var avatarOn by mutableStateOf(true)

    /** সর্বশেষ DEEP RESEARCH / শপিং ফল */
    var research by mutableStateOf<ResearchPanel?>(null)

    /** Allow/Deny ডায়ালগের অনুরোধ; null = কিছু জিজ্ঞেস করা হচ্ছে না */
    var confirm by mutableStateOf<ConfirmRequest?>(null)

    var reminders by mutableStateOf<List<Reminder>>(emptyList())

    /** স্টাডি মোডের শেষ সময় (মিলিসেকেন্ড); ০ = বন্ধ */
    var studyEnd by mutableStateOf(0L)

    /** ভেন্ট মোড: কথা শুধু সহানুভূতি নিয়ে শোনে */
    var ventOn by mutableStateOf(false)

    /** true = Ask মোড (সংবেদনশীল কাজের আগে জিজ্ঞেস), false = Auto */
    var askMode by mutableStateOf(true)

    /** শেষ কলারের নাম/নম্বর (নোটিফিকেশন থেকে; শুধু মেমোরিতে) */
    var lastCaller by mutableStateOf("")
    var lastCallerAt by mutableStateOf(0L)

    private val main = Handler(Looper.getMainLooper())

    /** যেকোনো থ্রেড থেকে ডাকা যায় */
    fun addLine(you: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        // HTML আলাদা রাখা হয় পুরোটা, নইলে ৫০০ অক্ষরে কেটে গেলে Play বোতাম আসে না
        val html = if (you) null else HtmlApps.extract(clean)
        val shown = if (html == null) clean else HtmlApps.withoutCode(clean)
        main.post {
            val line = TranscriptLine(you, shown.take(500), html)
            transcript.add(line)
            chat.add(line)
            while (chat.size > 30) chat.removeAt(0)
            while (transcript.size > 30) transcript.removeAt(0)
        }
    }

    fun clearTranscript() = main.post { transcript.clear(); chat.clear() }

    /** একটা সেটিং পড়তে সমস্যা হলে শুধু সেটাই আগের মানে থাকে, বাকিগুলো ঠিকমতো আসে; কিছু লেখা বা মোছা হয় না */
    private inline fun safe(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
        }
    }

    fun load(prefs: Prefs) {
        safe { dark = prefs.isDarkMode }
        safe { darkTheme = prefs.darkTheme }
        safe { persona = prefs.personality }
        safe { bilingual = prefs.bilingual }
        safe { gender = prefs.voiceGender }
        safe { tasks = prefs.tasks() }
        safe { batterySaver = prefs.batterySaver }
        safe { noteCount = prefs.notes().size }
        safe { gamingMode = prefs.gamingMode }
        safe { totalXp = prefs.totalXp }
        safe { playerLevel = prefs.playerLevel }
        safe { streak = prefs.currentStreak }
        safe { pilot = prefs.autopilot }
        safe { useStreak = prefs.usageStreak() }
        safe { avatarOn = prefs.avatarMode }
        safe { reminders = prefs.reminders() }
        safe { askMode = prefs.askMode }
        safe { ventOn = prefs.ventMode }
        safe { studyEnd = prefs.studyEnd }
        safe { if (prefs.apiKey.isBlank()) modelBadge = "OFFLINE" }
    }
}
