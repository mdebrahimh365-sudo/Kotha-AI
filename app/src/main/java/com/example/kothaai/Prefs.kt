package com.example.kothaai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** আজকের কাজের একটা লাইন */
data class TaskItem(val text: String, val done: Boolean)

/** রেকর্ড করা একটা ট্যাপ বা সোয়াইপ */
data class Stroke(val delayMs: Long, val durationMs: Long, val points: List<Pair<Float, Float>>)

data class GestureLock(
    val strokes: List<Stroke>,
    val screenWidth: Int,
    val screenHeight: Int,
    val signature: List<Int>     // লক স্ক্রিন চেনার চিহ্ন (হ্যাশ)
)

data class AppLock(
    val packageName: String,     // যে অ্যাপের লক
    val label: String,
    val lockPackage: String,     // লক স্ক্রিনটা যে প্যাকেজ দেখায়
    val pin: String?,
    val gesture: GestureLock?
)

/** PIN, জেসচার আর API Key ফোনের Keystore দিয়ে এনক্রিপ্ট করা হয় */
private object Secret {
    private const val ALIAS = "kotha_ai_key"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(data, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String? = try {
        val (iv, data) = stored.split(":", limit = 2)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE, key(),
            GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))
        )
        String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }
}

class Prefs(context: Context) {

    private val sp = context.applicationContext
        .getSharedPreferences("kotha_prefs", Context.MODE_PRIVATE)

    // ---------------- শেখানো স্মৃতি ----------------

    fun memories(): List<Teaching> {
        val array = JSONArray(sp.getString("memories", "[]"))
        return (0 until array.length()).map {
            val o = array.getJSONObject(it)
            Teaching(o.getString("q"), o.getString("a"))
        }
    }

    fun saveMemory(question: String, answer: String) {
        val q = BanglaBrain.norm(question)
        val list = memories().filter { BanglaBrain.norm(it.question) != q } +
            Teaching(question.trim(), answer.trim())
        writeMemories(list)
    }

    fun deleteMemory(question: String): Boolean {
        val q = BanglaBrain.norm(question)
        val old = memories()
        val new = old.filter { BanglaBrain.norm(it.question) != q }
        writeMemories(new)
        return new.size < old.size
    }

    private fun writeMemories(list: List<Teaching>) {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().put("q", it.question).put("a", it.answer)) }
        sp.edit().putString("memories", array.toString()).apply()
    }

    // ---------------- AI সেটিংস ----------------

    var apiKey: String
        get() = sp.getString("api_key", null)?.let { Secret.decrypt(it) } ?: ""
        set(value) {
            if (value.isBlank()) sp.edit().remove("api_key").apply()
            else sp.edit().putString("api_key", Secret.encrypt(value.trim())).apply()
        }

    var apiUrl: String
        get() = sp.getString("api_url", null) ?: DEFAULT_URL
        set(value) = sp.edit().putString("api_url", value.trim().ifEmpty { DEFAULT_URL }).apply()

    var apiModel: String
        get() = sp.getString("api_model", null)
            ?.takeIf { it != "gemini-2.5-flash" && it != "gemini-2.5-pro" }   // ১ ডিসেম্বর ২০২৬-এ বন্ধ
            ?: DEFAULT_MODEL
        set(value) = sp.edit().putString("api_model", value.trim().ifEmpty { DEFAULT_MODEL }).apply()

    // ---------------- চেহারা, ব্যক্তিত্ব, বাড়তি সেটিংস ----------------

    var isDarkMode: Boolean
        get() = sp.getBoolean("dark_mode", true)
        set(value) {
            sp.edit().putBoolean("dark_mode", value).apply()
            UiState.dark = value
        }

    var personality: Persona
        get() = Persona.from(sp.getString("persona", null))
        set(value) {
            sp.edit().putString("persona", value.name).apply()
            UiState.persona = value
        }

    /** true হলে AI প্রশ্নের ভাষাতেই উত্তর দেয় (বাংলা বা ইংরেজি) */
    var bilingual: Boolean
        get() = sp.getBoolean("bilingual", false)
        set(value) {
            sp.edit().putBoolean("bilingual", value).apply()
            UiState.bilingual = value
        }

    /**
     * true হলে, স্ক্রিন নিয়ে নির্দিষ্ট প্রশ্ন করলে ("এই চ্যাটে শেষ মেসেজে কী লেখা?") স্ক্রিনের লেখা AI-কে (Gemini) পাঠানো হয়।
     * ডিফল্ট বন্ধ: স্ক্রিনে অন্যের মেসেজ বা ব্যক্তিগত তথ্য থাকতে পারে, তাই নিজে চালু না করলে কিছু বাইরে যায় না।
     */
    var screenToAi: Boolean
        get() = sp.getBoolean("screen_to_ai", false)
        set(value) = sp.edit().putBoolean("screen_to_ai", value).apply()

    /**
     * true হলে ভয়েস চেনা শুরুতেই অফলাইনে (EXTRA_PREFER_OFFLINE) চেষ্টা করে। ফোনে বাংলা অফলাইন ভাষা-প্যাক লাগে।
     * বন্ধ থাকলেও ইন্টারনেট না থাকলে বা নেটওয়ার্ক-ত্রুটি হলে নিজে থেকেই অফলাইনে ফিরে যায়।
     */
    var preferOffline: Boolean
        get() = sp.getBoolean("prefer_offline", false)
        set(value) = sp.edit().putBoolean("prefer_offline", value).apply()

    var readNotifications: Boolean
        get() = sp.getBoolean("read_notifications", false)
        set(value) = sp.edit().putBoolean("read_notifications", value).apply()

    var orbMode: Boolean
        get() = sp.getBoolean("orb_mode", false)
        set(value) {
            sp.edit().putBoolean("orb_mode", value).apply()
            UiState.orbMode = value
        }

    /** চালু করলে নোটিফিকেশন পড়াও চালু হয়; বন্ধ করলে আগের অবস্থায় ফেরে */
    var autoPilot: Boolean
        get() = sp.getBoolean("auto_pilot", false)
        set(value) {
            if (value != autoPilot) {
                if (value) {
                    sp.edit().putBoolean("pilot_prev_read", readNotifications).apply()
                    readNotifications = true
                } else {
                    readNotifications = sp.getBoolean("pilot_prev_read", false)
                }
                sp.edit().putBoolean("auto_pilot", value).apply()
            }
            UiState.autoPilot = value
        }

    /** অনেকক্ষণ কথা না হলে নিজে থেকে খোঁজ নেওয়া (ডিফল্ট বন্ধ) */
    var presenceMode: Boolean
        get() = sp.getBoolean("presence_mode", false)
        set(value) = sp.edit().putBoolean("presence_mode", value).apply()

    /** LIVE CAMERA চালু হলে একবার ছবি দেখে মন্তব্য (AI Key থাকলে ছবিটা Gemini-তে যায়) */
    var cameraComment: Boolean
        get() = sp.getBoolean("camera_comment", true)
        set(value) = sp.edit().putBoolean("camera_comment", value).apply()

    /** স্মার্ট হোম ওয়েবহুক, যেমন https://maker.ifttt.com/trigger/{device}_{state}/with/key/XXXX */
    var smartHomeUrl: String
        get() = sp.getString("smart_home_url", "") ?: ""
        set(value) = sp.edit().putString("smart_home_url", value.trim()).apply()

    var city: String
        get() = sp.getString("city", "") ?: ""
        set(value) = sp.edit().putString("city", value.trim()).apply()

    var voiceName: String?
        get() = sp.getString("voice_name", null)
        set(value) = sp.edit().putString("voice_name", value).apply()

    /** ছেলে নাকি মেয়ে কণ্ঠ। ডিফল্ট মেয়ে। বদলালে ড্যাশবোর্ডের অবতারও সাথে সাথে বদলায় */
    var voiceGender: Gender
        get() = Gender.from(sp.getString("voice_gender", null))
        set(value) {
            sp.edit().putString("voice_gender", value.name).apply()
            UiState.gender = value
        }

    /** ছেলে কণ্ঠের নিজস্ব বাছাই (মেয়ে কণ্ঠের voiceName আলাদা থাকে) */
    var maleVoiceName: String?
        get() = sp.getString("voice_name_male", null)
        set(value) = sp.edit().putString("voice_name_male", value).apply()

    // ---------------- আজকের কাজ (টাস্ক) ----------------

    fun tasks(): List<TaskItem> {
        val array = try { JSONArray(sp.getString("tasks", "[]")) } catch (e: Exception) { JSONArray() }
        return (0 until array.length()).mapNotNull {
            val o = array.optJSONObject(it) ?: return@mapNotNull null
            val text = o.optString("t")
            if (text.isBlank()) null else TaskItem(text, o.optBoolean("d", false))
        }
    }

    private fun writeTasks(list: List<TaskItem>) {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().put("t", it.text).put("d", it.done)) }
        sp.edit().putString("tasks", array.toString()).apply()
        UiState.tasks = list
    }

    /** নতুন কাজ যোগ করে; একই লেখা থাকলে আবার যোগ হয় না। সর্বোচ্চ ৫০টা */
    fun addTask(text: String): Boolean {
        val clean = text.trim().take(120)
        if (clean.isEmpty()) return false
        val now = tasks()
        val key = BanglaBrain.norm(clean)
        if (now.any { BanglaBrain.norm(it.text) == key }) return false
        writeTasks((now + TaskItem(clean, false)).takeLast(50))
        return true
    }

    /** ট্যাগসহ লম্বা নোট; TODAY TASKS-এই থাকে */
    fun addNote(tag: String, text: String): Boolean {
        val clean = text.trim().take(800)
        if (clean.isEmpty()) return false
        val line = "#$tag $clean"
        val now = tasks()
        if (now.any { it.text == line }) return false
        writeTasks((now + TaskItem(line, false)).takeLast(50))
        return true
    }

    /** ১ থেকে শুরু করা ক্রম ধরে সম্পন্ন চিহ্ন; ফেরত আসে কাজটা বা null */
    fun completeTaskAt(index: Int): TaskItem? {
        val now = tasks()
        if (index !in 1..now.size) return null
        val list = now.toMutableList()
        list[index - 1] = list[index - 1].copy(done = true)
        writeTasks(list)
        return list[index - 1]
    }

    /** লেখার অংশ মিলিয়ে সম্পন্ন চিহ্ন (এখনও বাকি আছে এমনগুলোর মধ্যে) */
    fun completeTaskByText(query: String): TaskItem? {
        val q = BanglaBrain.norm(query)
        if (q.isEmpty()) return null
        val now = tasks()
        val i = now.indexOfFirst { !it.done && BanglaBrain.norm(it.text).contains(q) }
        return if (i < 0) null else completeTaskAt(i + 1)
    }

    fun clearTasks(onlyDone: Boolean): Int {
        val now = tasks()
        val keep = if (onlyDone) now.filter { !it.done } else emptyList()
        writeTasks(keep)
        return now.size - keep.size
    }

    // ---------------- অ্যাপ লক ----------------

    private fun lockJson() = JSONObject(sp.getString("locks", "{}") ?: "{}")

    private fun writeLocks(o: JSONObject) = sp.edit().putString("locks", o.toString()).apply()

    fun locks(): List<AppLock> {
        val all = lockJson()
        return all.keys().asSequence().map { pkg ->
            val o = all.getJSONObject(pkg)
            AppLock(
                packageName = pkg,
                label = o.optString("label", pkg),
                lockPackage = o.optString("lockPackage", pkg),
                pin = if (o.has("pin")) Secret.decrypt(o.getString("pin")) else null,
                gesture = if (o.has("gesture")) {
                    Secret.decrypt(o.getString("gesture"))?.let { parseGesture(it) }
                } else null
            )
        }.toList()
    }

    /** নতুন PIN দিলে আগের জেসচার মুছে যায়, উল্টোটাও তাই */
    fun savePin(packageName: String, label: String, pin: String) {
        val all = lockJson()
        all.put(
            packageName,
            JSONObject().put("label", label).put("lockPackage", packageName)
                .put("pin", Secret.encrypt(pin))
        )
        writeLocks(all)
    }

    fun saveGesture(
        packageName: String,
        label: String,
        lockPackage: String,
        gesture: GestureLock
    ) {
        val strokes = JSONArray()
        gesture.strokes.forEach { s ->
            val points = JSONArray()
            s.points.forEach { points.put(it.first.toDouble()).put(it.second.toDouble()) }
            strokes.put(
                JSONObject().put("delay", s.delayMs).put("duration", s.durationMs).put("p", points)
            )
        }
        val json = JSONObject()
            .put("w", gesture.screenWidth)
            .put("h", gesture.screenHeight)
            .put("sig", JSONArray(gesture.signature))
            .put("strokes", strokes)
        val all = lockJson()
        all.put(
            packageName,
            JSONObject().put("label", label).put("lockPackage", lockPackage)
                .put("gesture", Secret.encrypt(json.toString()))
        )
        writeLocks(all)
    }

    fun deleteLock(packageName: String) {
        val all = lockJson()
        all.remove(packageName)
        writeLocks(all)
    }

    private fun parseGesture(text: String): GestureLock {
        val o = JSONObject(text)
        val array = o.getJSONArray("strokes")
        val strokes = (0 until array.length()).map { i ->
            val s = array.getJSONObject(i)
            val p = s.getJSONArray("p")
            Stroke(
                s.getLong("delay"),
                s.getLong("duration"),
                (0 until p.length() step 2).map {
                    p.getDouble(it).toFloat() to p.getDouble(it + 1).toFloat()
                }
            )
        }
        val sig = o.getJSONArray("sig")
        return GestureLock(
            strokes, o.getInt("w"), o.getInt("h"),
            (0 until sig.length()).map { sig.getInt(it) }
        )
    }

    companion object {
        const val DEFAULT_URL = "https://generativelanguage.googleapis.com/v1beta/openai/"
        const val DEFAULT_MODEL = "gemini-3-flash-preview"
    }
}
