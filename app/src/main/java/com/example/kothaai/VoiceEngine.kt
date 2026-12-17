package com.example.kothaai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

/** বাংলা নারী কণ্ঠে কথা বলা আর বাংলা শোনা। সব ফাংশন main thread থেকে ডাকতে হবে। */
class VoiceEngine(context: Context) : TextToSpeech.OnInitListener {

    private val app = context.applicationContext
    private val prefs = Prefs(app)
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var failed = false
    private var pending: Reply? = null
    private var recognizer: SpeechRecognizer? = null

    // Google TTS না থাকলে Android নিজেই ফোনের ডিফল্ট ইঞ্জিন নেয়
    private val tts = TextToSpeech(app, this, "com.google.android.tts")

    override fun onInit(status: Int) {
        main.post {
            if (status != TextToSpeech.SUCCESS) {
                failed = true
                return@post
            }
            if (tts.setLanguage(Locale("bn", "BD")) < TextToSpeech.LANG_AVAILABLE) {
                tts.setLanguage(Locale("bn", "IN"))
            }
            applyVoice()
            ready = true
            pending?.let { speak(it) }
            pending = null
        }
    }

    /** পুরুষ কণ্ঠ বাদ দিয়ে বাকিগুলো: নারী কণ্ঠ আগে, অফলাইন আগে, bn-BD আগে */
    private fun candidates(): List<Voice> {
        val voices = try {
            tts.voices ?: emptySet()
        } catch (e: Exception) {
            emptySet<Voice>()
        }
        return voices
            .filter { it.locale.language == "bn" || it.locale.language == "ben" }
            .filter { it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true }
            .filterNot { isMale(it.name) }
            .sortedWith(
                compareByDescending<Voice> { isFemale(it.name) }
                    .thenBy { it.isNetworkConnectionRequired }
                    .thenByDescending { it.locale.country.equals("BD", ignoreCase = true) }
                    .thenBy { it.name }
            )
    }

    private fun parts(name: String) = name.lowercase(Locale.ROOT).split('-', '_', '#', '.', ' ')

    private fun isFemale(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT)
        return "female" in n || "f00" in n || parts(n).any { it == "ban" || it == "bnf" }
    }

    private fun isMale(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT).replace("female", "")
        return "male" in n || "m00" in n || parts(n).any { it == "bab" || it == "bnm" }
    }

    private fun applyVoice() {
        val list = candidates()
        val chosen = list.firstOrNull { it.name == prefs.voiceName } ?: list.firstOrNull()
        if (chosen != null) tts.voice = chosen
    }

    /** পরের কণ্ঠটা বেছে নিয়ে সেভ করে, নাম ফেরত দেয় */
    fun nextVoice(): String? {
        if (!ready) return null
        val list = candidates()
        if (list.isEmpty()) return null
        val index = list.indexOfFirst { it.name == tts.voice?.name }
        val next = list[(index + 1) % list.size]
        tts.voice = next
        prefs.voiceName = next.name
        speak(Reply("আমার এই কণ্ঠটা কেমন লাগছে?", Emotion.HAPPY))
        return next.name
    }

    fun speak(reply: Reply) {
        if (failed) return
        if (!ready) {
            pending = reply
            return
        }
        tts.setPitch(reply.emotion.pitch)
        tts.setSpeechRate(reply.emotion.rate)
        tts.speak(reply.text, TextToSpeech.QUEUE_FLUSH, Bundle(), "kotha-${System.nanoTime()}")
    }

    fun listen(onStart: () -> Unit, onResult: (String) -> Unit, onFail: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(app)) {
            onFail("এই ফোনে ভয়েস চেনার সার্ভিস নেই। Google অ্যাপ আপডেট করো।")
            return
        }
        tts.stop()
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(app)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onStart()
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                onFail(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "শুনতে পেলাম না, আবার বলবে?"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ভয়েস চিনতে ইন্টারনেট লাগছে।"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোনের অনুমতি দাও।"
                        else -> "শুনতে সমস্যা হলো (কোড $error)।"
                    }
                )
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (text.isNullOrBlank()) onError(SpeechRecognizer.ERROR_NO_MATCH)
                else onResult(text)
            }
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName)
        )
    }

    fun shutdown() {
        recognizer?.destroy()
        recognizer = null
        tts.stop()
        tts.shutdown()
    }
}
