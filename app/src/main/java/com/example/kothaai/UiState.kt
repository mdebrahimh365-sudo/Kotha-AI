package com.example.kothaai

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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

/** কথোপকথনের এক লাইন: you = ব্যবহারকারী, নইলে কথা AI */
data class TranscriptLine(val you: Boolean, val text: String)

/** DEEP RESEARCH RESULTS প্যানেলের একটা ক্লিক করার মতো লাইন */
data class ResearchItem(val title: String, val url: String)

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

    /** true = অরব, false = ছেলে/মেয়ে অবতার */
    var orbMode by mutableStateOf(false)
    var autoPilot by mutableStateOf(false)

    var researchTitle by mutableStateOf("")
    var researchSummary by mutableStateOf("")
    var research by mutableStateOf<List<ResearchItem>>(emptyList())

    /** উপস্থিতি-খোঁজের জন্য: শেষ কবে কথা হয়েছে, আর কতবার ডেকে সাড়া পাওয়া যায়নি */
    @Volatile var lastInteraction: Long = SystemClock.elapsedRealtime()
    @Volatile var ignoredCheckIns: Int = 0

    fun touch() {
        lastInteraction = SystemClock.elapsedRealtime()
        ignoredCheckIns = 0
    }

    fun showResearch(title: String, items: List<ResearchItem>, summary: String) {
        researchTitle = title
        researchSummary = summary
        research = items
    }

    fun clearResearch() = showResearch("", emptyList(), "")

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
        orbMode = prefs.orbMode
        autoPilot = prefs.autoPilot
        if (prefs.apiKey.isBlank()) modelBadge = "OFFLINE"
    }
}
