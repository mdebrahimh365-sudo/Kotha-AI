package com.example.kothaai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class OrbState(val label: String) {
    READY("MIC ON • READY"),
    LISTENING("LISTENING..."),
    THINKING("THINKING..."),
    SPEAKING("কথা AI SPEAKING...")
}

/** সার্ভিস আর স্ক্রিন একই অবস্থা দেখায়: থিম, অরবের অবস্থা, শেষ উত্তর */
object UiState {
    var dark by mutableStateOf(true)
    var orb by mutableStateOf(OrbState.READY)
    var emotion by mutableStateOf(Emotion.NORMAL)
    var reply by mutableStateOf("হ্যালো বস! বলো, কী করতে পারি?")
    var persona by mutableStateOf(Persona.CARING)
    var chat by mutableStateOf(listOf<Pair<String, String>>())
    var male by mutableStateOf(false)
    var bilingual by mutableStateOf(false)

    fun load(prefs: Prefs) {
        male = prefs.maleVoice
        dark = prefs.isDarkMode
        persona = prefs.personality
        bilingual = prefs.bilingual
    }
}
