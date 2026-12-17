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
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class VoiceEngine(
    private val context: Context,
    private val onTranscriptReceived: (String) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onStatusUpdate: (String) -> Unit,
    private val onSpeechCompleted: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isListening = false
    private var continuousMode = false
    private var pendingPostSpeechId: String? = null

    init {
        initTextToSpeech()
        initSpeechRecognizer()
    }

    private fun initTextToSpeech() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val bnLocale = Locale("bn", "BD")
                val res = tts?.setLanguage(bnLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale("bn", "IN"))
                }
                isTtsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            if (utteranceId != null && utteranceId == pendingPostSpeechId) {
                                pendingPostSpeechId = null
                                onSpeechCompleted(utteranceId)
                            }
                            if (continuousMode && !isListening) {
                                mainHandler.postDelayed({ startListening() }, 450)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            if (utteranceId != null && utteranceId == pendingPostSpeechId) {
                                pendingPostSpeechId = null
                                onSpeechCompleted(utteranceId)
                            }
                        }
                    }
                })
            } else {
                onStatusUpdate("TTS ইঞ্জিন চালু করা যায়নি")
            }
        }
    }

    private fun initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStatusUpdate("এই ডিভাইসে Speech Recognition পাওয়া যায়নি")
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    onListeningStateChanged(true)
                    onStatusUpdate("বাংলায় বলুন, আমি শুনছি...")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    onListeningStateChanged(false)
                }

                override fun onError(error: Int) {
                    isListening = false
                    onListeningStateChanged(false)
                    onStatusUpdate("আবার বলুন বা বাবলে ট্যাপ করুন")
                    if (continuousMode) {
                        mainHandler.postDelayed({ startListening() }, 900)
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    onListeningStateChanged(false)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        onTranscriptReceived(best)
                    } else if (continuousMode) {
                        mainHandler.postDelayed({ startListening() }, 600)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    fun setContinuousMode(enabled: Boolean) {
        continuousMode = enabled
        if (enabled && !isListening) {
            startListening()
        } else if (!enabled && isListening) {
            stopListening()
        }
    }

    fun startListening() {
        mainHandler.post {
            if (isListening) return@post
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (_: Exception) {
                isListening = false
                onListeningStateChanged(false)
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
            isListening = false
            onListeningStateChanged(false)
        }
    }

    fun speak(text: String, tone: EmotionTone = EmotionTone.NORMAL, utteranceId: String = "msg_${System.currentTimeMillis()}") {
        if (!Prefs.isTtsEnabled(context) || !isTtsReady) {
            onSpeechCompleted(utteranceId)
            return
        }

        val (pitch, rate) = when (tone) {
            EmotionTone.SAD -> Pair(0.85f, 0.86f)
            EmotionTone.ANGRY -> Pair(1.15f, 1.05f)
            EmotionTone.AFFECTIONATE -> Pair(1.08f, 0.92f)
            EmotionTone.HAPPY -> Pair(1.18f, 1.08f)
            EmotionTone.FAREWELL -> Pair(0.92f, 0.90f)
            EmotionTone.NORMAL -> Pair(1.02f, 0.98f)
        }

        pendingPostSpeechId = utteranceId
        tts?.setPitch(pitch)
        tts?.setSpeechRate(rate)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun shutdown() {
        continuousMode = false
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }
}
