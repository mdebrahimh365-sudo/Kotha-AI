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

/** কথোপকথনের এক লাইন: you = ব্যবহারকারী, নইলে কথা AI */
data class TranscriptLine(val you: Boolean, val text: String)

/** সার্ভিস আর স্ক্রিন একই অবস্থা দেখায়: থিম, অরবের অবস্থা, শেষ উত্তর, ট্রান্সক্রিপ্ট, কণ্ঠ */
object UiState {
    var dark by mutableStateOf(true)
    var orb by mutableStateOf(OrbState.READY)
    var emotion by mutableStateOf(Emotion.NORMAL)
    var reply by mutableStateOf("হ্যালো বস! বলো, কী করতে পারি?")
    var persona by mutableStateOf(Persona.CARING)
    var bilingual by mutableStateOf(false)

    /** ছেলে/মেয়ে কণ্ঠ (অবতারও এটা দেখে বদলায়) */
    var gender by mutableStateOf(Gender.FEMALE)

    /** ফোনে আসল ছেলে-কণ্ঠ ইনস্টল আছে কি না; null = এখনও জানা যায়নি */
    var maleVoiceReal by mutableStateOf<Boolean?>(null)

    /** শেষ উত্তর কোথা থেকে এসেছে: AI মডেলের নাম, নইলে "OFFLINE" */
    var modelBadge by mutableStateOf("OFFLINE")

    /** সর্বশেষ কথোপকথন (শুধু মেমোরিতে; অ্যাপ বন্ধ হলে মুছে যায়) */
    val transcript = mutableStateListOf<TranscriptLine>()

    var tasks by mutableStateOf<List<TaskItem>>(emptyList())

    var noteCount by mutableStateOf(0)

    /** অটো পাইলট চালু কি না (হেডারে PILOT ব্যাজ) */
    var pilot by mutableStateOf(false)
    /** Privacy mode: false = Ask, true = Auto. */
    var autoMode by mutableStateOf(false)
    var studyMode by mutableStateOf(false)
    var focusRemainingMs by mutableStateOf(0L)
    var ownerVoiceId by mutableStateOf("LOCAL DEVICE VOICE")


    /** true = অবতার মুখ, false = অরব */
    var avatarOn by mutableStateOf(true)

    /** সর্বশেষ DEEP RESEARCH / শপিং ফল */
    var research by mutableStateOf<ResearchPanel?>(null)

    private val main = Handler(Looper.getMainLooper())

    /** যেকোনো থ্রেড থেকে ডাকা যায় */
    fun addLine(you: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        main.post {
            transcript.add(TranscriptLine(you, clean.take(500)))
            while (transcript.size > 30) transcript.removeAt(0)
        }
    }

    fun clearTranscript() = main.post { transcript.clear() }

    fun load(prefs: Prefs) {
        dark = prefs.isDarkMode
        persona = prefs.personality
        bilingual = prefs.bilingual
        gender = prefs.voiceGender
        tasks = prefs.tasks()
        noteCount = prefs.notes().size
        pilot = prefs.autopilot\n        autoMode = prefs.autoMode\n        studyMode = prefs.studyMode\n        focusRemainingMs = (prefs.focusUntil - System.currentTimeMillis()).coerceAtLeast(0L)
        avatarOn = prefs.avatarMode
        if (prefs.apiKey.isBlank()) modelBadge = "OFFLINE"
    }
}
