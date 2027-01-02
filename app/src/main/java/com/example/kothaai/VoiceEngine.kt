package com.example.kothaai

import android.media.AudioManager
import android.media.ToneGenerator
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
import android.speech.tts.Voice
import java.util.Locale

/** বাংলা কণ্ঠে (ডিফল্ট মিষ্টি নারী কণ্ঠ; চাইলে ছেলে কণ্ঠ) কথা বলা আর বাংলা শোনা। সব ফাংশন main thread থেকে ডাকতে হবে। */
class VoiceEngine(context: Context) : TextToSpeech.OnInitListener {

    // কথা বলার সময় গান একটু নিচু হয়, বলা শেষে আগের মতো
    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focus: android.media.AudioFocusRequest? = null

    private fun duck() {
        if (android.os.Build.VERSION.SDK_INT < 26 || focus != null) return
        runCatching {
            val request = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).build()
            if (audio?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) focus = request
        }
    }

    private fun unduck() {
        if (android.os.Build.VERSION.SDK_INT < 26) return
        focus?.let { runCatching { audio?.abandonAudioFocusRequest(it) } }
        focus = null
    }

    companion object {
        /** ফোনে ভয়েস চেনার সার্ভিসই নেই */
        const val ERR_UNAVAILABLE = -1

        /** ইন্টারনেট নেই (বা চলছে না) আর ফোনে বাংলা অফলাইন ভয়েস প্যাকও নেই */
        const val ERR_OFFLINE_PACK = -2

        /** SpeechRecognizer.ERROR_SERVER_DISCONNECTED (API 31+), ERROR_LANGUAGE_NOT_SUPPORTED / UNAVAILABLE */
        private const val ERROR_SERVER_DISCONNECTED = 11
        private const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        private const val ERROR_LANGUAGE_UNAVAILABLE = 13

        const val OFFLINE_PACK_GUIDE =
            "এখন ইন্টারনেট নেই, আর ফোনে বাংলা অফলাইন ভয়েস প্যাকও পেলাম না। " +
                "সেটিংস, গুগল, ভয়েস, অফলাইন স্পিচ রিকগনিশন থেকে বাংলা ডাউনলোড করো। " +
                "ততক্ষণ অ্যাপের ঘরে টাইপ করেও কমান্ড দিতে পারো।"

        private val MALE_MARKERS = listOf("standard-b", "standard-d", "wavenet-b", "wavenet-d")
        private val FEMALE_MARKERS = listOf("standard-a", "standard-c", "wavenet-a", "wavenet-c")
    }

    private class Waiting(val callback: () -> Unit, val watchdog: Runnable)

    private val app = context.applicationContext
    private val prefs = Prefs(app)
    private val main = Handler(Looper.getMainLooper())
    private val waiting = HashMap<String, Waiting>()
    private var ready = false
    private var failed = false
    private var released = false
    private var pending: Pair<Reply, (() -> Unit)?>? = null
    private var pendingForce = false
    private var recognizer: SpeechRecognizer? = null
    private var currentId: String? = null

    /** শেষবার যে কণ্ঠের জন্য TTS-এর ভয়েস বসানো হয়েছে */
    private var appliedGender: Gender? = null

    /** বসানো কণ্ঠটা আসল পুরুষ কণ্ঠ কি না (নইলে নারী কণ্ঠ নিচু পিচে) */
    private var maleReal = false

    /** শেষবার বসানোর সময় সেভ থাকা কণ্ঠের নাম (অন্য স্ক্রিনে বদলালে আবার বসাতে হয়) */
    private var appliedPick: String? = null

    /** ছেলে-কণ্ঠ চালুর পর একবার সৎভাবে জানানো হয়েছে কি না */
    private var maleNoticeGiven = false

    /** ফোনে বাংলা TTS ভাষা আসলেই আছে কি না (চালু হওয়ার পর সঠিক) */
    var bengaliReady = false
        private set

    private val tts: TextToSpeech = TextToSpeech(app, this, googleEngineOrNull())

    private fun googleEngineOrNull(): String? = try {
        app.packageManager.getPackageInfo("com.google.android.tts", 0)
        "com.google.android.tts"
    } catch (e: Exception) {
        null   // ফোনের ডিফল্ট ইঞ্জিন
    }

    override fun onInit(status: Int) {
        main.post {
            if (status != TextToSpeech.SUCCESS) {
                failed = true
                pending?.second?.let { main.post(it) }
                pending = null
                return@post
            }
            var result = tts.setLanguage(Locale("bn", "BD"))
            if (result < TextToSpeech.LANG_AVAILABLE) result = tts.setLanguage(Locale("bn", "IN"))
            bengaliReady = result >= TextToSpeech.LANG_AVAILABLE
            applyVoice()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = finished(utteranceId, true)

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finished(utteranceId, true)

                override fun onError(utteranceId: String?, errorCode: Int) =
                    finished(utteranceId, true)

                override fun onStop(utteranceId: String?, interrupted: Boolean) =
                    finished(utteranceId, !interrupted)
            })
            ready = true
            pending?.let { speak(it.first, force = pendingForce, onDone = it.second) }
            pending = null
        }
    }

    // ---------------- কণ্ঠ বাছাই ----------------

    private fun parts(name: String) = name.lowercase(Locale.ROOT).split('-', '_', '#', '.', ' ')

    private fun isFemale(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT).replace('_', '-')
        return "female" in n || "f00" in n || FEMALE_MARKERS.any { it in n } ||
            parts(n).any { it == "ban" || it == "bnf" }
    }

    private fun isMale(name: String): Boolean {
        val n = name.lowercase(Locale.ROOT).replace('_', '-').replace("female", "")
        return "male" in n || "m00" in n || MALE_MARKERS.any { it in n } ||
            parts(n).any { it == "bab" || it == "bnm" }
    }

    /** একই কণ্ঠের -local আর -network রূপকে একটাই ধরা হয় */
    private fun voiceKey(name: String) =
        name.lowercase(Locale.ROOT).replace('_', '-').removeSuffix("-local").removeSuffix("-network")

    /**
     * ইনস্টল থাকা সব বাংলা কণ্ঠ (bn-BD ও bn-IN), প্রতিটা একবার, নামের ক্রমে।
     * অফলাইন কণ্ঠ থাকলে শুধু-অনলাইন কণ্ঠ বাদ। আসল কণ্ঠ থাকলে সাধারণ "-language" নামটা বাদ।
     */
    private fun bengaliVoices(): List<Voice> {
        val installed = try {
            (tts.voices ?: emptySet()).filter {
                (it.locale.language == "bn" || it.locale.language == "ben") &&
                    it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
            }
        } catch (e: Exception) {
            emptyList<Voice>()
        }
        val distinct = installed.groupBy { voiceKey(it.name) }.values
            .map { same -> same.sortedBy { it.isNetworkConnectionRequired }.first() }
        val local = distinct.filter { !it.isNetworkConnectionRequired }
        val usable = if (local.isNotEmpty()) local else distinct
        val named = usable.filter { !voiceKey(it.name).endsWith("-language") }
        return (if (named.isNotEmpty()) named else usable).sortedBy { voiceKey(it.name) }
    }

    /** ছেলে-কণ্ঠের ডিফল্ট: স্পষ্ট male নাম → পরিচিত প্যাটার্ন → দ্বিতীয় বাংলা কণ্ঠ (Voice II) */
    private fun defaultMale(all: List<Voice>): Voice? {
        all.firstOrNull { isMale(it.name) }?.let { return it }
        val hints = listOf("bng-m", "bng-l", "bn-in-x-bng", "bn-in-x-bnd")
        val hintParts = setOf("man", "iie", "iic", "iib", "d", "e")
        all.firstOrNull { v ->
            val n = voiceKey(v.name)
            !isFemale(v.name) && (hints.any { it in n } || parts(n).any { it in hintParts })
        }?.let { return it }
        if (all.size < 2) return null
        val india = all.filter { it.locale.country.equals("IN", ignoreCase = true) }
        val group = if (india.size >= 2) india else all
        // bn-bd-x-ban-ও বিকল্প ছেলে-কণ্ঠ হিসেবে "পরের কণ্ঠ" দিয়ে বাছা যায়
        return group[1]
    }

    /** MALE: সব বাংলা কণ্ঠ (পছন্দমতো ঘোরানো যায়); FEMALE: ডিফল্ট ছেলে-কণ্ঠ বাদে, নারী কণ্ঠ আগে */
    private fun candidates(gender: Gender = Gender.FEMALE): List<Voice> {
        val all = bengaliVoices()
        if (gender == Gender.MALE) return if (all.size >= 2) all else all.filter { isMale(it.name) }
        val male = if (all.size >= 2) defaultMale(all)?.name else null
        return all.filter { it.name != male && !isMale(it.name) }
            .sortedWith(
                compareByDescending<Voice> { isFemale(it.name) }
                    .thenByDescending { it.locale.country.equals("BD", ignoreCase = true) }
                    .thenBy { it.name }
            )
    }

    private fun applyVoice() {
        val gender = prefs.voiceGender
        if (gender == Gender.MALE) {
            val males = candidates(Gender.MALE)
            val chosen = males.firstOrNull { it.name == prefs.maleVoiceName } ?: defaultMale(bengaliVoices())
            maleReal = chosen != null
            UiState.maleVoiceReal = maleReal
            // একটাই বাংলা কণ্ঠ থাকলে সেটাই থাকে, শুধু পিচ নিচে নামানো হয় (speak-এ)
            val voice = chosen ?: candidates(Gender.FEMALE).firstOrNull()
            if (voice != null) tts.voice = voice
            appliedPick = prefs.maleVoiceName
        } else {
            maleReal = false
            val list = candidates(Gender.FEMALE)
            val chosen = list.firstOrNull { it.name == prefs.voiceName } ?: list.firstOrNull()
            if (chosen != null) tts.voice = chosen
            appliedPick = prefs.voiceName
        }
        appliedGender = gender
    }

    /** পরের কণ্ঠ বেছে সেভ করে, নাম ফেরত দেয় */
    fun nextVoice(): String? {
        if (!ready) return null
        val male = prefs.voiceGender == Gender.MALE && candidates(Gender.MALE).isNotEmpty()
        val list = if (male) candidates(Gender.MALE) else candidates(Gender.FEMALE)
        if (list.isEmpty()) return null
        val index = list.indexOfFirst { it.name == tts.voice?.name }
        val next = list[(index + 1) % list.size]
        if (male) prefs.maleVoiceName = next.name else prefs.voiceName = next.name
        applyVoice()
        speak(Reply("আমার এই কণ্ঠটা কেমন লাগছে?", Emotion.HAPPY))
        return next.name
    }

    // ---------------- বলা ----------------

    private fun finished(id: String?, run: Boolean) {
        main.post {
            if (id != null && id == currentId) {
                UiState.isSpeaking = false
                unduck()
                if (UiState.orb == OrbState.SPEAKING) UiState.orb = OrbState.READY
            }
            val w = waiting.remove(id ?: return@post) ?: return@post
            main.removeCallbacks(w.watchdog)
            if (run) w.callback()
        }
    }

    private fun dropWaiting() {
        waiting.values.forEach { main.removeCallbacks(it.watchdog) }
        waiting.clear()
    }

    private val spokenNumbers = listOf(
        "শূন্য", "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়",
        "দশ", "এগারো", "বারো", "তেরো", "চৌদ্দ", "পনেরো", "ষোলো", "সতেরো", "আঠারো", "উনিশ",
        "বিশ", "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আটাশ", "ঊনত্রিশ",
        "ত্রিশ", "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "ঊনচল্লিশ",
        "চল্লিশ", "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "ঊনপঞ্চাশ",
        "পঞ্চাশ", "একান্ন", "বায়ান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "ঊনষাট",
        "ষাট", "একষট্টি", "বাষট্টি", "তেষট্টি", "চৌষট্টি", "পঁয়ষট্টি", "ছেষট্টি", "সাতষট্টি", "আটষট্টি", "ঊনসত্তর",
        "সত্তর", "একাত্তর", "বাহাত্তর", "তিয়াত্তর", "চুয়াত্তর", "পঁচাত্তর", "ছিয়াত্তর", "সাতাত্তর", "আটাত্তর", "ঊনআশি",
        "আশি", "একাশি", "বিরাশি", "তিরাশি", "চুরাশি", "পঁচাশি", "ছিয়াশি", "সাতাশি", "আটাশি", "ঊননব্বই",
        "নব্বই", "একানব্বই", "বিরানব্বই", "তিরানব্বই", "চুরানব্বই", "পঁচানব্বই", "ছিয়ানব্বই", "সাতানব্বই", "আটানব্বই", "নিরানব্বই"
    )

    private fun naturalSpeech(input: String): String {
        var text = input
        val time = Regex("(?i)([0-9০-৯]{1,2}):([0-9০-৯]{2})\\s*(AM|PM)")
        text = time.replace(text) { m ->
            val h = BanglaBrain.toAsciiDigits(m.groupValues[1]).toIntOrNull() ?: 0
            val minute = BanglaBrain.toAsciiDigits(m.groupValues[2]).toIntOrNull() ?: 0
            val isAm = m.groupValues[3].equals("AM", true)
            val period = when {
                isAm && h == 12 -> "রাত"
                isAm -> "সকাল"
                h == 12 -> "দুপুর"
                h in 1..4 -> "দুপুর"
                h in 5..6 -> "বিকেল"
                else -> "রাত"
            }
            val hourText = spokenNumbers.getOrElse((h % 12).let { if (it == 0) 12 else it }) { m.groupValues[1] }
            val minuteText = if (minute == 0) "" else " " + spokenNumbers.getOrElse(minute) { BanglaBrain.toBnDigits(minute.toString()) }
            "$period ${hourText}টা$minuteText"
        }
        val temp = Regex("([0-9০-৯]{1,3})\\s*°\\s*C", RegexOption.IGNORE_CASE)
        text = temp.replace(text) { m ->
            val n = BanglaBrain.toAsciiDigits(m.groupValues[1]).toIntOrNull()
            val spoken = if (n != null && n in spokenNumbers.indices) spokenNumbers[n] else m.groupValues[1]
            "$spoken ডিগ্রি সেলসিয়াস"
        }
        return text
    }

    /** onDone শুধু বলা শেষ হলে চলে; থামানো বা বদলে দেওয়া হলে চলে না */
    fun speak(full: Reply, force: Boolean = false, onDone: (() -> Unit)? = null) {
        val reply = if (full.text.contains("<html", ignoreCase = true)) full.copy(text = "কোড তৈরি হয়েছে, প্লে বোতাম চাপো।") else full
        UiState.emotion = reply.emotion
        UiState.reply = reply.text
        if (failed || UiState.muted || (!force && !prefs.autoSpeak)) {
            UiState.orb = OrbState.READY
            UiState.isSpeaking = false
            unduck()
            onDone?.let { main.post(it) }
            return
        }
        if (!ready) {
            pending = reply to onDone
            pendingForce = force
            return
        }
        dropWaiting()
        val id = "kotha-${System.nanoTime()}"
        currentId = id
        UiState.orb = OrbState.SPEAKING
        UiState.isSpeaking = true
        duck()
        UiState.isListening = false
        if (onDone != null) {
            // TTS কখনো সাড়া না দিলে লুপ যেন আটকে না যায়
            val watchdog = Runnable { finished(id, true) }
            waiting[id] = Waiting(onDone, watchdog)
            main.postDelayed(watchdog, 6000L + reply.text.length * 150L)
        }
        // ড্যাশবোর্ডের ছেলে/মেয়ে সুইচ বদলালে সাথে সাথে ভয়েস বদলে নেওয়া
        val gender = prefs.voiceGender
        val pick = if (gender == Gender.MALE) prefs.maleVoiceName else prefs.voiceName
        if (gender != appliedGender || pick != appliedPick) {
            applyVoice()
            if (gender == Gender.FEMALE) maleNoticeGiven = false
        }
        val persona = prefs.personality
        var spoken = naturalSpeech(BanglaBrain.speechFriendlyText(reply.text.take(3500)))
        val male = gender == Gender.MALE
        var basePitch: Float
        var baseRate: Float
        if (male) {
            // আবেগের ওঠানামা ছোট রেখে ছেলের গলার পিচ; আসল পুরুষ কণ্ঠ না থাকলে আরও নিচে
            val swing = (reply.emotion.pitch - 1.24f) * 0.8f + persona.pitchShift
            basePitch = 0.93f + swing
            baseRate = reply.emotion.rate + persona.rateShift - 0.02f
            if (!maleReal && !maleNoticeGiven) {
                maleNoticeGiven = true
                spoken = "এই ফোনে আলাদা ছেলের কণ্ঠ পাইনি, তাই গলা ভারী করে বলছি। আসল ছেলের কণ্ঠ পেতে " +
                    "গুগল টিটিএস-এ বাংলা ভয়েস ডাউনলোড করো। " + spoken
            }
        } else {
            basePitch = reply.emotion.pitch + persona.pitchShift
            baseRate = reply.emotion.rate + persona.rateShift
        }
        // বাক্য ধরে সুর বদল: প্রশ্নে সুর একটু ওঠে, বিস্ময়ে জোর, শেষ বাক্যে সুর নামে, ছোট বাক্য একটু ধীরে। রোবটের মতো একটানা নয়
        val chunks = sentences(spoken)
        val queue = ArrayList<Utterance>()
        var lastPitch = -1f
        chunks.forEachIndexed { i, chunk ->
            val (dp, dr) = prosody(chunk, i, chunks.size)
            // কণ্ঠ স্বাভাবিক রাখতে: মেয়ে ১.১২–১.৩০, ছেলে ০.৮৬–১.০; গতি ০.৯২–১.০৮
            var p = if (male) {
                (basePitch + dp).coerceIn(0.86f, 1.0f)
            } else {
                (basePitch + dp).coerceIn(1.12f, 1.30f)
            }
            // পাশাপাশি দুই বাক্যের মাঝে পিচ হঠাৎ লাফায় না: প্রতিবার সর্বোচ্চ ০.০৩ বদল
            if (lastPitch > 0f) p = (lastPitch + (p - lastPitch).coerceIn(-0.03f, 0.03f))
            lastPitch = p
            val boundedPitch = if (prefs.voiceGender != Gender.MALE) {
                p.coerceIn(1.18f, 1.28f)
            } else if (maleReal) {
                1.0f
            } else {
                p.coerceIn(0.72f, 0.80f)
            }
            val soft = System.currentTimeMillis() < UiState.softUntil
            val pitch = ((if (soft) boundedPitch * 0.95f else boundedPitch) * prefs.voicePitch).coerceIn(0.5f, 2.0f)
            val gamingLift = if (prefs.gamingMode && reply.emotion == Emotion.PLAYFUL) 0.025f else 0f
            val genderRate = if (prefs.voiceGender == Gender.MALE) -0.03f else 0f
            val rate = ((if (soft) 0.88f else (baseRate + dr + gamingLift + genderRate).coerceIn(0.92f, 1.08f)) * prefs.voiceSpeed)
                .coerceIn(0.5f, 2.0f)
            val cid = if (i == chunks.lastIndex) id else "$id-$i"
            queue.add(Utterance(chunk, pitch, rate, cid))
        }
        enqueue(queue, id, 0, 0)
    }

    private class Utterance(val text: String, val pitch: Float, val rate: Float, val id: String)

    /** TTS একটু ব্যস্ত থাকলে একই জায়গা থেকে দু'বার আবার চেষ্টা; নতুন কথা বা STOP এলে পুরোনোটা বাদ */
    private fun enqueue(queue: List<Utterance>, id: String, from: Int, attempt: Int) {
        if (released || id != currentId) return
        for (i in from until queue.size) {
            val u = queue[i]
            val result = try {
                tts.setPitch(u.pitch)
                tts.setSpeechRate(u.rate)
                tts.speak(u.text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, Bundle(), u.id)
            } catch (e: Exception) {
                TextToSpeech.ERROR
            }
            if (result != TextToSpeech.SUCCESS) {
                if (attempt < 2) main.postDelayed({ enqueue(queue, id, i, attempt + 1) }, 250L * (attempt + 1))
                else finished(id, true)
                return
            }
        }
    }

    /** লম্বা উত্তর বাক্যে ভাগ (সর্বোচ্চ ১২ ভাগ); খুব ছোট টুকরো আগেরটার সাথে জোড়া */
    private fun sentences(text: String): List<String> {
        val raw = text.split(Regex("(?<=[।?!])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (raw.isEmpty()) return listOf(text)
        val out = ArrayList<String>()
        for (part in raw) {
            if (out.isNotEmpty() && (part.length < 12 || out.size >= 12)) out[out.lastIndex] = out.last() + " " + part
            else out.add(part)
        }
        return out
    }

    /** (পিচের বদল, গতির বদল) বাক্যের ধরন আর অবস্থান দেখে */
    private fun prosody(chunk: String, index: Int, count: Int): Pair<Float, Float> {
        var dp = 0f
        var dr = 0f
        when {
            chunk.endsWith("?") -> { dp += 0.025f; dr += 0.005f }
            chunk.endsWith("!") -> { dp += 0.03f; dr += 0.02f }
        }
        if (chunk.startsWith("আরে") || chunk.startsWith("উফ")) dp += 0.01f
        if (count > 1 && index == count - 1) dp -= 0.015f
        if (chunk.length < 20) dr -= 0.02f
        if (chunk.contains("...") || chunk.contains("…")) dr -= 0.02f
        if (chunk.contains("হাহা") || chunk.contains("ইয়েই")) dr += 0.02f
        if (chunk.length > 90) dr += 0.01f
        return dp to dr
    }

    fun stop() {
        currentId = null
        pending = null
        dropWaiting()
        UiState.isSpeaking = false
        unduck()
        if (ready) runCatching { tts.stop() }
        if (UiState.orb == OrbState.SPEAKING) UiState.orb = OrbState.READY
    }

    // ---------------- শোনা ----------------

    fun cancelListening() {
        UiState.isListening = false
        if (UiState.orb == OrbState.LISTENING) UiState.orb = OrbState.READY
        val r = recognizer ?: return
        recognizer = null
        try {
            r.cancel()
            r.destroy()
        } catch (e: Exception) {
        }
    }

    /**
     * বাংলা শোনা। অনলাইন আর অফলাইন দুটোই চলে:
     *  - ইন্টারনেট না থাকলে, বা সেটিংসে "অফলাইন" চালু থাকলে শুরুতেই EXTRA_PREFER_OFFLINE দিয়ে চেষ্টা।
     *  - অনলাইনে নেটওয়ার্ক/সার্ভার ত্রুটি হলে নিজে থেকে একবার অফলাইনে ফেরা (আর উল্টোটা, ভাষা-প্যাক না থাকলে)।
     *  - দুই পথেই না হলে ERR_OFFLINE_PACK দিয়ে ভাষা-প্যাক ডাউনলোডের পথ বলে দেওয়া।
     */
    fun listen(
        onStart: () -> Unit,
        onResult: (List<String>) -> Unit,
        onFail: (message: String, code: Int) -> Unit,
        showState: Boolean = true
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(app)) {
            onFail("এই ফোনে ভয়েস চেনার সার্ভিস নেই। Google অ্যাপ আপডেট করো।", ERR_UNAVAILABLE)
            return
        }
        val offlineFirst = prefs.preferOffline || !PhoneTools.isOnline(app)
        startRecognizer(onStart, onResult, onFail, showState, offlineFirst, swapped = false)
    }

    private fun startRecognizer(
        onStart: () -> Unit,
        onResult: (List<String>) -> Unit,
        onFail: (message: String, code: Int) -> Unit,
        showState: Boolean,
        offline: Boolean,
        swapped: Boolean
    ) {
        cancelListening()
        val r = try {
            SpeechRecognizer.createSpeechRecognizer(app)
        } catch (e: Exception) {
            onFail("মাইক্রোফোন এখন অন্য কাজে ব্যস্ত।", SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
            return
        }
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (recognizer === r) {
                    if (showState) UiState.orb = OrbState.LISTENING
                    UiState.isListening = true
                    if (showState && prefs.soundFx) beep()
                    onStart()
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                if (recognizer !== r) return
                cancelListening()
                val networkError = error == SpeechRecognizer.ERROR_NETWORK ||
                    error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_SERVER ||
                    error == ERROR_SERVER_DISCONNECTED
                val languageError = error == ERROR_LANGUAGE_NOT_SUPPORTED || error == ERROR_LANGUAGE_UNAVAILABLE
                // অনলাইনে নেটওয়ার্ক ত্রুটি, বা অফলাইনে ভাষা-প্যাক নেই: অন্য পথে একবার চেষ্টা
                if (!swapped && ((networkError && !offline) || (languageError && offline && PhoneTools.isOnline(app)))) {
                    main.post { startRecognizer(onStart, onResult, onFail, showState, !offline, swapped = true) }
                    return
                }
                if (languageError || (networkError && !PhoneTools.isOnline(app))) {
                    onFail(OFFLINE_PACK_GUIDE, ERR_OFFLINE_PACK)
                    return
                }
                onFail(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "শুনতে পেলাম না, আবার বলবে?"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                        SpeechRecognizer.ERROR_SERVER,
                        ERROR_SERVER_DISCONNECTED -> "ভয়েস চিনতে ইন্টারনেট লাগছে।"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোনের অনুমতি দাও।"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "মাইক্রোফোন এখন অন্য কাজে ব্যস্ত।"
                        else -> "শুনতে সমস্যা হলো (কোড $error)।"
                    },
                    error
                )
            }

            override fun onResults(results: Bundle?) {
                if (recognizer !== r) return
                val list = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.filter { it.isNotBlank() }
                cancelListening()
                if (list.isNullOrEmpty()) {
                    onFail("শুনতে পেলাম না, আবার বলবে?", SpeechRecognizer.ERROR_NO_MATCH)
                } else {
                    onResult(list)
                }
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName)
        if (offline) intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            cancelListening()
            onFail("মাইক্রোফোন চালু করা গেল না।", SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        }
    }

    private fun beep() {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 40)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
            main.postDelayed({ tone.release() }, 250)
        } catch (e: RuntimeException) {
        }
    }

    fun shutdown() {
        released = true
        currentId = null
        pending = null
        cancelListening()
        dropWaiting()
        runCatching { tts.stop() }
        runCatching { tts.shutdown() }
        unduck()
    }
}
