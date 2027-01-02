package com.example.kothaai

import android.content.Context
import android.content.SharedPreferences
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

/** অফলাইন খরচের রেকর্ড */
data class ExpenseItem(val amount: Int, val category: String, val note: String, val at: Long)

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

    // Keystore মাঝে মাঝে সাময়িকভাবে ব্যর্থ হয়, তাই একবার আবার চেষ্টা
    fun encrypt(plain: String): String =
        try { encryptOnce(plain) } catch (e: Exception) { encryptOnce(plain) }

    private fun encryptOnce(plain: String): String {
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

class SavedGame(val title: String, val html: String)

/**
 * আপডেটে কোনো কী-এর ধরন বদলে গেলেও অ্যাপ ক্র্যাশ করে না বা ফাইল মোছে না:
 * পুরোনো মানটা যতটা পারা যায় পড়ে, না পারলে শুধু সেই একটার ডিফল্ট দেয়। কিছু লেখে না।
 */
private class SafePrefs(private val base: SharedPreferences) : SharedPreferences by base {
    private fun raw(key: String?): String? = runCatching { base.all[key]?.toString() }.getOrNull()

    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        try { base.getBoolean(key, defValue) } catch (e: ClassCastException) { raw(key)?.toBooleanStrictOrNull() ?: defValue }

    override fun getInt(key: String?, defValue: Int): Int =
        try { base.getInt(key, defValue) } catch (e: ClassCastException) { raw(key)?.toDoubleOrNull()?.toInt() ?: defValue }

    override fun getLong(key: String?, defValue: Long): Long =
        try { base.getLong(key, defValue) } catch (e: ClassCastException) { raw(key)?.toLongOrNull() ?: defValue }

    override fun getFloat(key: String?, defValue: Float): Float =
        try { base.getFloat(key, defValue) } catch (e: ClassCastException) { raw(key)?.toFloatOrNull() ?: defValue }

    override fun getString(key: String?, defValue: String?): String? =
        try { base.getString(key, defValue) } catch (e: ClassCastException) { raw(key) ?: defValue }
}

class ChatLine(val you: Boolean, val text: String, val html: String?, val spoken: Boolean)
class ChatThread(val id: Long, val kind: String, val title: String, val time: Long, val lines: List<ChatLine>)

class Prefs(context: Context) {

    // চ্যাট হিস্ট্রি: প্রতিটা চ্যাট আলাদা JSON ফাইলে, সর্বোচ্চ ৩০টা
    private val chatDir = java.io.File(context.applicationContext.filesDir, "chat_history")

    private fun chatFile(id: Long) = java.io.File(chatDir, "${id}.json")

    private fun chatFiles() = chatDir.listFiles()?.filter { it.name.endsWith(".json") }.orEmpty()

    private fun readChat(file: java.io.File): ChatThread? = try {
        val o = JSONObject(file.readText())
        val a = o.getJSONArray("lines")
        val lines = (0 until a.length()).map {
            val l = a.getJSONObject(it)
            ChatLine(l.getBoolean("you"), l.getString("text"), l.optString("html").ifEmpty { null }, l.optBoolean("spoken"))
        }
        ChatThread(o.getLong("id"), o.getString("kind"), o.getString("title"), o.getLong("time"), lines)
    } catch (e: Exception) {
        null
    }

    private fun writeChat(t: ChatThread) {
        try {
            chatDir.mkdirs()
            val kept = t.lines.takeLast(100)
            val latest = kept.indexOfLast { it.html != null }
            val a = JSONArray()
            kept.forEachIndexed { i, l ->
                val o = JSONObject().put("you", l.you).put("text", l.text).put("spoken", l.spoken)
                if (i == latest) o.put("html", l.html)
                a.put(o)
            }
            val tmp = java.io.File(chatDir, "${t.id}.tmp")
            tmp.writeText(JSONObject().put("id", t.id).put("kind", t.kind).put("title", t.title).put("time", t.time).put("lines", a).toString())
            tmp.renameTo(chatFile(t.id))
        } catch (e: Exception) {
        }
    }

    fun saveChat(id: Long, kind: String, lines: List<ChatLine>) {
        if (lines.none { it.you || it.html != null }) return
        val title = readChat(chatFile(id))?.title
            ?: lines.firstOrNull { it.you }?.text?.replace('\n', ' ')?.take(40)
            ?: "নতুন গেম"
        writeChat(ChatThread(id, kind, title, System.currentTimeMillis(), lines))
        runCatching { chatFiles().sortedByDescending { it.lastModified() }.drop(30).forEach { it.delete() } }
    }

    fun chats(): List<ChatThread> = runCatching { chatFiles().mapNotNull { readChat(it) }.sortedByDescending { it.time } }.getOrDefault(emptyList())

    fun renameChat(id: Long, title: String) {
        val t = readChat(chatFile(id)) ?: return
        if (title.isNotBlank()) writeChat(ChatThread(id, t.kind, title.trim().take(60), t.time, t.lines))
    }

    fun deleteChat(id: Long) {
        runCatching { chatFile(id).delete() }
    }


    private val gameStore: SharedPreferences =
        SafePrefs(context.applicationContext.getSharedPreferences("kotha_games", Context.MODE_PRIVATE))

    fun savedGames(): List<SavedGame> {
        val a = jsonArray(gameStore, "games")
        return (0 until a.length()).mapNotNull {
            val o = a.optJSONObject(it) ?: return@mapNotNull null
            val html = o.optString("h")
            if (html.isBlank()) null else SavedGame(o.optString("t", "আমার গেম"), html)
        }
    }

    /** নষ্ট JSON হলে খালি তালিকা দেয়, তবে পরের সেভে যেন হারিয়ে না যায় তাই আসল লেখাটা আলাদা কী-তে রেখে দেয় */
    private fun jsonArray(store: SharedPreferences, key: String): JSONArray {
        val text = store.getString(key, null) ?: return JSONArray()
        return try { JSONArray(text) } catch (e: Exception) { keepBroken(store, key, text); JSONArray() }
    }

    private fun keepBroken(store: SharedPreferences, key: String, text: String) {
        val copy = "broken_${key}"
        if (!store.contains(copy)) store.edit().putString(copy, text).apply()
    }

    private fun writeGames(list: List<SavedGame>) {
        val a = JSONArray()
        list.forEach { a.put(org.json.JSONObject().put("t", it.title).put("h", it.html)) }
        gameStore.edit().putString("games", a.toString()).apply()
    }

    /** সর্বোচ্চ ২০টা গেম; খুব বড় ফাইল রাখা হয় না */
    fun saveGame(title: String, html: String): Boolean {
        val name = title.trim().take(40).ifEmpty { "আমার গেম" }
        // একই গেম বা একই নাম থাকলে সেটা বদলে যায়
        val old = savedGames().filter { it.html != html && it.title != name }
        if (html.length > 300_000 || old.size >= 20) return false
        writeGames(listOf(SavedGame(name, html)) + old)
        return true
    }

    fun deleteGame(html: String) = writeGames(savedGames().filter { it.html != html })

    fun isGameSaved(html: String): Boolean = savedGames().any { it.html == html }

    fun renameGame(html: String, title: String): Boolean {
        val clean = title.trim().take(40)
        if (clean.isEmpty()) return false
        writeGames(savedGames().map { if (it.html == html) SavedGame(clean, it.html) else it })
        return true
    }

    private val sp: SharedPreferences = SafePrefs(
        context.applicationContext.getSharedPreferences("kotha_prefs", Context.MODE_PRIVATE)
    )

    // ---------------- আপডেট ও সার্ভিসের অবস্থা ----------------

    /**
     * অ্যাপ খোলার সবচেয়ে আগে ডাকা হয়। কোনো সেটিং বদলায় না বা মোছে না; শুধু ভার্সন লিখে রাখে।
     * আগের ভার্সন থেকে আপডেট হয়ে এলে true।
     */
    fun recordLaunch(versionCode: Long): Boolean {
        val last = sp.getLong("last_version_code", 0L)
        // v44 আর তার আগে ভার্সন লেখা হতো না: ফাইলে কিছু থাকলেই সেটা পুরোনো ইনস্টল
        val updated = if (last > 0L) versionCode > last else sp.all.isNotEmpty()
        if (last != versionCode) {
            val edit = sp.edit().putLong("last_version_code", versionCode).putInt("prefs_schema_version", SCHEMA_VERSION)
            if (updated) edit.putBoolean("update_notice", true)
            edit.apply()
        }
        return updated
    }

    /** আপডেটের পরের রিমাইন্ডার এখনো দেখানো বাকি কি না */
    var updateNotice: Boolean
        get() = sp.getBoolean("update_notice", false)
        set(value) = sp.edit().putBoolean("update_notice", value).apply()

    /** ব্যবহারকারী অ্যাক্সেসিবিলিটি চেয়েছিল কি না; ফোন সার্ভিস থামালেও এটা বদলায় না */
    var wantAccessibility: Boolean
        get() = sp.getBoolean("want_access", phoneUnlockEnabled || (sp.getString("locks", "{}") ?: "{}").length > 2)
        set(value) = sp.edit().putBoolean("want_access", value).apply()

    var wantNotificationAccess: Boolean
        get() = sp.getBoolean("want_listener", readNotifications || autopilot)
        set(value) = sp.edit().putBoolean("want_listener", value).apply()

    var wantBubble: Boolean
        get() = sp.getBoolean("want_bubble", false)
        set(value) = sp.edit().putBoolean("want_bubble", value).apply()

    // ---------------- শেখানো স্মৃতি ----------------

    fun memories(): List<Teaching> {
        val array = jsonArray(sp, "memories")
        return (0 until array.length()).mapNotNull {
            val o = array.optJSONObject(it) ?: return@mapNotNull null
            val q = o.optString("q")
            if (q.isBlank()) null else Teaching(q, o.optString("a"))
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
            else runCatching { Secret.encrypt(value.trim()) }.getOrNull()
                ?.let { sp.edit().putString("api_key", it).apply() }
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

    @set:JvmName("setIsDarkMode")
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
        val array = jsonArray(sp, "tasks")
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

    // ---------------- নোট (ট্যাগসহ) ----------------

    var darkTheme: String
        get() = sp.getString("dark_theme", "DARK") ?: "DARK"
        set(value) {
            sp.edit().putString("dark_theme", value).apply()
            UiState.darkTheme = value
        }

    var dailyBudget: Int
        get() = sp.getInt("daily_budget", 500)
        set(value) { sp.edit().putInt("daily_budget", value.coerceAtLeast(0)).apply() }

    private fun studyKey(): String =
        "study_" + java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())

    fun studyMinutesToday(): Int = sp.getInt(studyKey(), 0)

    fun addStudyMinutes(minutes: Int) {
        sp.edit().putInt(studyKey(), studyMinutesToday() + minutes).apply()
    }

    fun deleteNote(note: SavedNote) {
        writeNotes(notes() - note)
    }

    fun notes(): List<SavedNote> {
        val array = jsonArray(sp, "notes")
        return (0 until array.length()).mapNotNull {
            val o = array.optJSONObject(it) ?: return@mapNotNull null
            val text = o.optString("t")
            if (text.isBlank()) null else SavedNote(text, o.optString("g", "নোট"), o.optLong("ts", 0L))
        }
    }

    private fun writeNotes(list: List<SavedNote>) {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().put("t", it.text).put("g", it.tag).put("ts", it.time)) }
        sp.edit().putString("notes", array.toString()).apply()
        UiState.noteCount = list.size
    }

    /** সর্বোচ্চ ১০০টা নোট, প্রতিটা ৬০০ অক্ষর পর্যন্ত। একই লেখা দুবার যায় না */
    fun addNote(text: String, tag: String): Boolean {
        val clean = text.trim().take(600)
        if (clean.isEmpty()) return false
        val now = notes()
        if (now.any { BanglaBrain.norm(it.text) == BanglaBrain.norm(clean) }) return false
        writeNotes((now + SavedNote(clean, tag.trim().ifEmpty { "নোট" }.take(20), System.currentTimeMillis())).takeLast(100))
        return true
    }

    fun clearNotes(): Int {
        val n = notes().size
        writeNotes(emptyList())
        return n
    }

    // ---------------- অটো পাইলট, মিস-মোড, অবতার, স্মার্ট হোম ----------------

    /** চালু থাকলে নোটিফিকেশন পড়ে, কল আসার খবর দেয়, বাকি কাজ মনে করায় */
    var autopilot: Boolean
        get() = sp.getBoolean("autopilot", false)
        set(value) {
            sp.edit().putBoolean("autopilot", value).apply()
            UiState.pilot = value
        }

    /** চালু থাকলে অনেকক্ষণ সাড়া না পেলে নিজে থেকে খোঁজ নেয়, ইগনোর করলে অভিমান করে। ডিফল্ট বন্ধ */
    var missMode: Boolean
        get() = sp.getBoolean("miss_mode", false)
        set(value) = sp.edit().putBoolean("miss_mode", value).apply()

    /** কত মিনিট সাড়া না পেলে খোঁজ নেওয়া শুরু (১৫–১২০) */
    var missMinutes: Int
        get() = sp.getInt("miss_minutes", 45).coerceIn(15, 120)
        set(value) = sp.edit().putInt("miss_minutes", value.coerceIn(15, 120)).apply()

    var lastInteraction: Long
        get() = sp.getLong("last_interaction", 0L)
        set(value) = sp.edit().putLong("last_interaction", value).apply()

    /** এই নীরবতায় কতবার খোঁজ নিয়েছি (০–৩) */
    var missLevel: Int
        get() = sp.getInt("miss_level", 0)
        set(value) = sp.edit().putInt("miss_level", value).apply()

    var lastTaskNag: Long
        get() = sp.getLong("last_task_nag", 0L)
        set(value) = sp.edit().putLong("last_task_nag", value).apply()

    /** true = অবতার মোড (ছেলে/মেয়ে মুখ), false = অরব মোড */
    var avatarMode: Boolean
        get() = sp.getBoolean("avatar_mode", true)
        set(value) {
            sp.edit().putBoolean("avatar_mode", value).apply()
            UiState.avatarOn = value
        }

    /** চালু থাকলে (ডিফল্ট) শেখানো স্মৃতি আর নোট Gemini-কে দেওয়া হয় যাতে উত্তর আপনার মতো হয়; বন্ধ করলে যায় না */
    var memoryToAi: Boolean
        get() = sp.getBoolean("memory_to_ai", true)
        set(value) = sp.edit().putBoolean("memory_to_ai", value).apply()

    /**
     * স্মার্ট হোমের ওয়েবহুক (https)। {device} {room} {state} বসে: যেমন
     * https://maker.ifttt.com/trigger/kotha_{device}_{state}/with/key/YOUR_KEY । খালি থাকলে সিমুলেশন মোড।
     */
    var homeWebhook: String
        get() = sp.getString("home_webhook", "") ?: ""
        set(value) = sp.edit().putString("home_webhook", value.trim()).apply()

    // ---------------- রিমাইন্ডার (সময় ধরে মনে করানো) ----------------

    fun reminders(): List<Reminder> {
        val array = jsonArray(sp, "reminders")
        return (0 until array.length()).mapNotNull {
            val o = array.optJSONObject(it) ?: return@mapNotNull null
            val text = o.optString("t")
            if (text.isBlank()) null else Reminder(o.optInt("id"), text, o.optLong("at"))
        }.sortedBy { it.dueAt }
    }

    private fun writeReminders(list: List<Reminder>) {
        val array = JSONArray()
        list.forEach { array.put(JSONObject().put("id", it.id).put("t", it.text).put("at", it.dueAt)) }
        sp.edit().putString("reminders", array.toString()).apply()
        UiState.reminders = list.sortedBy { it.dueAt }
    }

    /** সর্বোচ্চ ২০টা রিমাইন্ডার; পুরোনো বাদ পড়ে */
    fun addReminder(text: String, dueAt: Long): Reminder {
        val id = (sp.getInt("reminder_seq", 0) % 1_000_000) + 1
        sp.edit().putInt("reminder_seq", id).apply()
        val r = Reminder(id, text.trim().take(160), dueAt)
        writeReminders((reminders() + r).takeLast(20))
        return r
    }

    fun removeReminder(id: Int) {
        val now = reminders()
        if (now.any { it.id == id }) writeReminders(now.filter { it.id != id })
    }

    fun clearReminders(): List<Reminder> {
        val old = reminders()
        writeReminders(emptyList())
        return old
    }

    /** সময় পেরোনো রিমাইন্ডারগুলো সরিয়ে ফেরত দেয় */
    fun takeDueReminders(now: Long): List<Reminder> {
        val all = reminders()
        val due = all.filter { it.dueAt <= now }
        if (due.isNotEmpty()) writeReminders(all.filter { it.dueAt > now })
        return due
    }

    // ---------------- রুটিন / ম্যাক্রো ----------------

    fun macros(): List<Macro> {
        val array = jsonArray(sp, "macros")
        return (0 until array.length()).mapNotNull {
            val o = array.optJSONObject(it) ?: return@mapNotNull null
            val name = o.optString("n")
            val steps = o.optJSONArray("s")?.let { a -> (0 until a.length()).map { i -> a.optString(i) }.filter { x -> x.isNotBlank() } } ?: emptyList()
            if (name.isBlank() || steps.isEmpty()) null else Macro(name, steps)
        }
    }

    private fun writeMacros(list: List<Macro>) {
        val array = JSONArray()
        list.forEach { m ->
            array.put(JSONObject().put("n", m.name).put("s", JSONArray().also { a -> m.steps.forEach { a.put(it) } }))
        }
        sp.edit().putString("macros", array.toString()).apply()
    }

    /** একই নামে থাকলে বদলে দেয়; সর্বোচ্চ ২০টা */
    fun saveMacro(m: Macro) {
        val key = BanglaBrain.norm(m.name)
        val rest = macros().filter { BanglaBrain.norm(it.name) != key }
        writeMacros((rest + Macro(m.name.trim().take(40), m.steps.map { it.take(120) }.take(8))).takeLast(20))
    }

    fun deleteMacro(name: String): Boolean {
        val key = BanglaBrain.norm(name)
        val now = macros()
        val kept = now.filter { BanglaBrain.norm(it.name) != key }
        if (kept.size == now.size) return false
        writeMacros(kept)
        return true
    }

    // ---------------- Auto / Ask, স্টাডি, ভেন্ট, গার্ডিয়ান ----------------

    /** true (ডিফল্ট) = Ask: সংবেদনশীল কাজের আগে ডায়ালগ আর মুখে জিজ্ঞেস; false = Auto: কল/হোয়াটসঅ্যাপ সরাসরি */
    var askMode: Boolean
        get() = sp.getBoolean("ask_mode", true)
        set(value) {
            sp.edit().putBoolean("ask_mode", value).apply()
            UiState.askMode = value
        }

    /** স্টাডি মোডের শেষ সময়; ০ = বন্ধ। সময় পেরোলে নিজে থেকে ০ ধরা হয় */
    var studyEnd: Long
        get() = sp.getLong("study_end", 0L).let { if (it <= System.currentTimeMillis()) 0L else it }
        set(value) {
            sp.edit().putLong("study_end", value).apply()
            UiState.studyEnd = value
        }

    var ventMode: Boolean
        get() = sp.getBoolean("vent_mode", false)
        set(value) {
            sp.edit().putBoolean("vent_mode", value).apply()
            UiState.ventOn = value
        }

    /** ব্যাটারি/গরমের সতর্কতা চালু (ডিফল্ট চালু) */
    var guardian: Boolean
        get() = sp.getBoolean("guardian", true)
        set(value) = sp.edit().putBoolean("guardian", value).apply()

    /** স্টাডি মোডের রিমাইন্ডারের আইডি (০ = নেই) */
    var studyReminderId: Int
        get() = sp.getInt("study_reminder_id", 0)
        set(value) = sp.edit().putInt("study_reminder_id", value).apply()

    /** স্টাডি মোডে ডিস্টার্ব-করো-না আমরা চালিয়েছি কি না (বন্ধের সময় ফেরানোর জন্য) */
    var studyDnd: Boolean
        get() = sp.getBoolean("study_dnd", false)
        set(value) = sp.edit().putBoolean("study_dnd", value).apply()

    /** গ্রুপ/নোটিফিকেশনের মেসেজ (ঢাকা অবস্থায়) AI-কে সারাংশের জন্য পাঠানো। ডিফল্ট বন্ধ */
    var notifToAi: Boolean
        get() = sp.getBoolean("notif_to_ai", false)
        set(value) = sp.edit().putBoolean("notif_to_ai", value).apply()

    var lastGuardWarn: Long
        get() = sp.getLong("last_guard_warn", 0L)
        set(value) = sp.edit().putLong("last_guard_warn", value).apply()

    fun clearTasks(onlyDone: Boolean): Int {
        val now = tasks()
        val keep = if (onlyDone) now.filter { !it.done } else emptyList()
        writeTasks(keep)
        return now.size - keep.size
    }

    // ---------------- অ্যাপ লক ----------------

    private fun lockJson(): JSONObject {
        val text = sp.getString("locks", "{}") ?: "{}"
        return try { JSONObject(text) } catch (e: Exception) { keepBroken(sp, "locks", text); JSONObject() }
    }

    private fun writeLocks(o: JSONObject) = sp.edit().putString("locks", o.toString()).apply()

    fun locks(): List<AppLock> {
        val all = lockJson()
        return all.keys().asSequence().mapNotNull { pkg ->
            val o = all.optJSONObject(pkg) ?: return@mapNotNull null
            AppLock(
                packageName = pkg,
                label = o.optString("label", pkg),
                lockPackage = o.optString("lockPackage", pkg),
                // একটা নষ্ট লক পড়তে না পারলে বাকিগুলো আর অ্যাপ ঠিক থাকে; সেভ করা ডেটা মোছা হয় না
                pin = if (o.has("pin")) runCatching { Secret.decrypt(o.getString("pin")) }.getOrNull() else null,
                gesture = if (o.has("gesture")) {
                    runCatching { Secret.decrypt(o.getString("gesture"))?.let { parseGesture(it) } }.getOrNull()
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


    // ---------------- ফোনের Pattern / PIN আনলক (ডিফল্ট বন্ধ, ব্যাকআপে যায় না) ----------------
    var phoneUnlockEnabled: Boolean
        get() = sp.getBoolean("phone_unlock_on", false)
        set(value) = sp.edit().putBoolean("phone_unlock_on", value).apply()

    /** "PATTERN" অথবা "PIN" */
    val phoneUnlockType: String
        get() = sp.getString("phone_unlock_type", "PATTERN") ?: "PATTERN"

    val hasPhoneSecret: Boolean
        get() = sp.contains("phone_unlock_secret")

    fun phoneSecret(): String? = sp.getString("phone_unlock_secret", null)?.let { Secret.decrypt(it) }

    fun savePhoneSecret(type: String, value: String) {
        sp.edit().putString("phone_unlock_type", type).putString("phone_unlock_secret", Secret.encrypt(value))
            .putInt("phone_unlock_fails", 0).apply()
    }

    fun clearPhoneSecret() {
        sp.edit().remove("phone_unlock_secret").putBoolean("phone_unlock_on", false).apply()
    }

    var phoneUnlockFails: Int
        get() = sp.getInt("phone_unlock_fails", 0)
        set(value) = sp.edit().putInt("phone_unlock_fails", value).apply()

    /** প্যাটার্নের প্রতি ধাপের সময় (মিলিসেকেন্ড) আর অবস্থান (স্ক্রিনের শতাংশ) */
    var patternStepMs: Int
        get() = sp.getInt("pattern_step_ms", 160)
        set(value) = sp.edit().putInt("pattern_step_ms", value.coerceIn(60, 500)).apply()
    var patternCenterY: Int
        get() = sp.getInt("pattern_center_y", 65)
        set(value) = sp.edit().putInt("pattern_center_y", value.coerceIn(35, 85)).apply()
    var patternWidth: Int
        get() = sp.getInt("pattern_width", 75)
        set(value) = sp.edit().putInt("pattern_width", value.coerceIn(45, 95)).apply()

    // ---------------- দৈনন্দিন রুটিন, জরুরি নম্বর ও খরচ ----------------
    var emergencyNumber: String
        get() = sp.getString("emergency_number", "") ?: ""
        set(value) = sp.edit().putString("emergency_number", value.filter { it.isDigit() || it == '+' }.take(20)).apply()

    var morningBriefingHour: Int
        get() = sp.getInt("morning_briefing_hour", 8)
        set(value) = sp.edit().putInt("morning_briefing_hour", value.coerceIn(0, 23)).apply()

    // ---------------- v34: কুইক সুইচ ও ব্রিফিং ----------------
    var autoSpeak: Boolean
        get() = sp.getBoolean("auto_speak", true)
        set(value) = sp.edit().putBoolean("auto_speak", value).apply()
    var continuousListen: Boolean
        get() = sp.getBoolean("continuous_listen", false)
        set(value) = sp.edit().putBoolean("continuous_listen", value).apply()
    var soundFx: Boolean
        get() = sp.getBoolean("sound_fx", false)
        set(value) = sp.edit().putBoolean("sound_fx", value).apply()
    var batterySaver: Boolean
        get() = sp.getBoolean("battery_saver", false)
        set(value) = sp.edit().putBoolean("battery_saver", value).apply()
    var privacyShield: Boolean
        get() = sp.getBoolean("privacy_shield", true)
        set(value) = sp.edit().putBoolean("privacy_shield", value).apply()
    var morningBriefingOn: Boolean
        get() = sp.getBoolean("morning_on", true)
        set(value) = sp.edit().putBoolean("morning_on", value).apply()
    var nightBriefingOn: Boolean
        get() = sp.getBoolean("night_on", true)
        set(value) = sp.edit().putBoolean("night_on", value).apply()
    var replyPopupOn: Boolean
        get() = sp.getBoolean("reply_popup", false)
        set(value) = sp.edit().putBoolean("reply_popup", value).apply()
    var morningBriefingMinute: Int
        get() = sp.getInt("morning_minute", 0)
        set(value) = sp.edit().putInt("morning_minute", value.coerceIn(0, 59)).apply()
    var sleepRoutineMinute: Int
        get() = sp.getInt("sleep_minute", 0)
        set(value) = sp.edit().putInt("sleep_minute", value.coerceIn(0, 59)).apply()

    // ---------------- v34: প্রাইভেট ভল্ট (এনক্রিপ্টেড, ব্যাকআপে যায় না) ----------------
    val hasVaultPin: Boolean
        get() = sp.contains("vault_pin")

    fun setVaultPin(pin: String) = sp.edit().putString("vault_pin", Secret.encrypt(pin)).apply()

    /** ৫ বার ভুল হলে ৩০ সেকেন্ড বন্ধ */
    fun checkVaultPin(pin: String): Boolean {
        if (System.currentTimeMillis() < sp.getLong("vault_wait", 0L)) return false
        val ok = sp.getString("vault_pin", null)?.let { Secret.decrypt(it) } == pin
        val fails = if (ok) 0 else sp.getInt("vault_fails", 0) + 1
        val edit = sp.edit().putInt("vault_fails", fails % 5)
        if (fails >= 5) edit.putLong("vault_wait", System.currentTimeMillis() + 30_000L)
        edit.apply()
        return ok
    }

    fun vaultNotes(): List<String> = try {
        val a = JSONArray(sp.getString("vault_notes", null)?.let { Secret.decrypt(it) } ?: "[]")
        (0 until a.length()).map { a.getString(it) }
    } catch (e: Exception) {
        emptyList()
    }

    fun saveVaultNotes(list: List<String>) =
        sp.edit().putString("vault_notes", Secret.encrypt(JSONArray(list).toString())).apply()

    fun wipeVault() = sp.edit().remove("vault_pin").remove("vault_notes").remove("vault_fails").apply()

    var voiceSpeed: Float
        get() = sp.getFloat("voice_speed", 1.0f)
        set(value) = sp.edit().putFloat("voice_speed", value.coerceIn(0.8f, 1.4f)).apply()

    var voicePitch: Float
        get() = sp.getFloat("voice_pitch", 1.0f)
        set(value) = sp.edit().putFloat("voice_pitch", value.coerceIn(0.8f, 1.2f)).apply()

    var studyRoutineHour: Int
        get() = sp.getInt("study_routine_hour", 17)
        set(value) = sp.edit().putInt("study_routine_hour", value.coerceIn(0, 23)).apply()

    var sleepRoutineHour: Int
        get() = sp.getInt("sleep_routine_hour", 23)
        set(value) = sp.edit().putInt("sleep_routine_hour", value.coerceIn(0, 23)).apply()

    fun routineAlreadyAnnounced(kind: String, dayKey: String): Boolean =
        sp.getString("routine_done_$kind", "") == dayKey

    fun markRoutineAnnounced(kind: String, dayKey: String) {
        sp.edit().putString("routine_done_$kind", dayKey).apply()
    }

    fun expenses(): List<ExpenseItem> {
        val a = jsonArray(sp, "expenses")
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val amount = o.optInt("a", 0)
            if (amount <= 0) null else ExpenseItem(amount, o.optString("c", "অন্যান্য"), o.optString("n", ""), o.optLong("at"))
        }.sortedBy { it.at }
    }

    fun addExpense(amount: Int, category: String, note: String = "", at: Long = System.currentTimeMillis()) {
        if (amount <= 0) return
        val all = (expenses() + ExpenseItem(amount, category.take(30), note.take(100), at)).takeLast(500)
        val a = JSONArray()
        all.forEach { a.put(JSONObject().put("a", it.amount).put("c", it.category).put("n", it.note).put("at", it.at)) }
        sp.edit().putString("expenses", a.toString()).apply()
    }

    fun todayExpenseTotal(now: Long = System.currentTimeMillis()): Int {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val year = cal.get(java.util.Calendar.YEAR)
        val day = cal.get(java.util.Calendar.DAY_OF_YEAR)
        return expenses().filter {
            val c = java.util.Calendar.getInstance().apply { timeInMillis = it.at }
            c.get(java.util.Calendar.YEAR) == year && c.get(java.util.Calendar.DAY_OF_YEAR) == day
        }.sumOf { it.amount }
    }

    fun expenseTotal(): Int = expenses().sumOf { it.amount }

    // ---------------- গেম, XP, মুড ও পানি ট্র্যাকার ----------------
    var gamingMode: Boolean
        get() = sp.getBoolean("gaming_mode", false)
        set(value) { sp.edit().putBoolean("gaming_mode", value).apply(); UiState.gamingMode = value }

    var totalXp: Int
        get() = sp.getInt("total_xp", 0)
        set(value) { sp.edit().putInt("total_xp", value.coerceAtLeast(0)).apply(); UiState.totalXp = totalXp; UiState.playerLevel = playerLevel }

    fun awardXp(points: Int) { totalXp = (totalXp + points.coerceAtLeast(0)).coerceAtMost(1_000_000) }
    var gameWinStreak: Int
        get() = sp.getInt("game_win_streak", 0)
        set(value) = sp.edit().putInt("game_win_streak", value.coerceAtLeast(0)).apply()
    var gameCombo: Int
        get() = sp.getInt("game_combo", 0)
        set(value) = sp.edit().putInt("game_combo", value.coerceIn(0, 99)).apply()
    var ticTacToeDifficulty: String
        get() = sp.getString("ttt_difficulty", "NORMAL") ?: "NORMAL"
        set(value) = sp.edit().putString("ttt_difficulty", value.takeIf { it in listOf("EASY", "NORMAL", "PRO") } ?: "NORMAL").apply()
    var quizDifficulty: String
        get() = sp.getString("quiz_difficulty", "NORMAL") ?: "NORMAL"
        set(value) = sp.edit().putString("quiz_difficulty", value.takeIf { it in listOf("EASY", "NORMAL", "PRO") } ?: "NORMAL").apply()
    fun recordGameWin(baseXp: Int = 20): Int {
        gameWinStreak++
        gameCombo = (gameCombo + 1).coerceAtMost(99)
        val bonus = (gameCombo.coerceAtMost(10) - 1).coerceAtLeast(0) * 2
        awardXp(baseXp + bonus)
        recordPlay()
        return bonus
    }
    fun recordGameLoss() { gameWinStreak = 0; gameCombo = 0 }
    fun recordGameDraw() { gameCombo = 0 }
    val playerLevel: Int get() = (totalXp / 100) + 1
    val currentStreak: Int
        get() = sp.getInt("play_streak", 0)
    fun recordPlay() {
        val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
        val previous = sp.getString("last_play_day", "") ?: ""
        if (previous != today) {
            val yesterday = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date(System.currentTimeMillis() - 86_400_000L))
            sp.edit().putInt("play_streak", if (previous == yesterday) currentStreak + 1 else 1).putString("last_play_day", today).apply()
        }
        UiState.streak = currentStreak
        awardXp(10)
    }
    var rpsWins: Int
        get() = sp.getInt("rps_wins", 0)
        set(value) = sp.edit().putInt("rps_wins", value.coerceAtLeast(0)).apply()
    var rpsLosses: Int
        get() = sp.getInt("rps_losses", 0)
        set(value) = sp.edit().putInt("rps_losses", value.coerceAtLeast(0)).apply()
    var bestGuessAttempts: Int
        get() = sp.getInt("best_guess_attempts", 0)
        set(value) = sp.edit().putInt("best_guess_attempts", value.coerceAtLeast(0)).apply()
    var quizCorrect: Int
        get() = sp.getInt("quiz_correct", 0)
        set(value) = sp.edit().putInt("quiz_correct", value.coerceAtLeast(0)).apply()
    var quizPlayed: Int
        get() = sp.getInt("quiz_played", 0)
        set(value) = sp.edit().putInt("quiz_played", value.coerceAtLeast(0)).apply()
    var ticTacToeWins: Int
        get() = sp.getInt("ttt_wins", 0)
        set(value) = sp.edit().putInt("ttt_wins", value.coerceAtLeast(0)).apply()
    var ticTacToeLosses: Int
        get() = sp.getInt("ttt_losses", 0)
        set(value) = sp.edit().putInt("ttt_losses", value.coerceAtLeast(0)).apply()
    fun recordQuizResult(correct: Boolean) { quizPlayed++; if (correct) { quizCorrect++; awardXp(10) } }
    var moodToday: String
        get() = sp.getString("mood_" + java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date()), "সাধারণ") ?: "সাধারণ"
        set(value) { sp.edit().putString("mood_" + java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date()), value.take(20)).apply() }
    fun moodWeek(): List<String> = (0..6).map { i ->
        val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date(System.currentTimeMillis() - i * 86_400_000L))
        sp.getString("mood_$day", "—") ?: "—"
    }.reversed()
    var cachedUsdBdt: Double
        get() = sp.getFloat("usd_bdt_rate", 122.0f).toDouble()
        set(value) { if (value in 50.0..300.0) sp.edit().putFloat("usd_bdt_rate", value.toFloat()).apply() }

    var waterGlasses: Int
        get() {
            val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
            return sp.getInt("water_$day", 0)
        }
        set(value) {
            val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
            sp.edit().putInt("water_$day", value.coerceIn(0, 100)).apply()
        }

    // ---------------- দৈনিক ব্যবহার স্ট্রিক ----------------
    private fun dayStamp(offset: Int): String {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.DAY_OF_YEAR, offset)
        return java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(cal.time)
    }

    fun usageStreak(): Int {
        val last = sp.getString("use_day", "")
        return if (last == dayStamp(0) || last == dayStamp(-1)) sp.getInt("use_streak", 0) else 0
    }

    fun recordUse() {
        if (sp.getString("use_day", "") != dayStamp(0)) {
            sp.edit().putInt("use_streak", usageStreak() + 1).putString("use_day", dayStamp(0)).apply()
        }
        UiState.useStreak = usageStreak()
    }

    // v21 compatibility aliases and durable personal dashboard preferences.
    var maleVoice: Boolean
        get() = voiceGender == Gender.MALE
        set(value) { voiceGender = if (value) Gender.MALE else Gender.FEMALE }
    var darkMode: Boolean
        get() = isDarkMode
        set(value) { isDarkMode = value }
    var xp: Int
        get() = totalXp
        set(value) { totalXp = value }
    var level: Int
        get() = playerLevel
        set(value) { totalXp = ((value.coerceAtLeast(1) - 1) * 100) }
    var streak: Int
        get() = currentStreak
        set(value) { sp.edit().putInt("play_streak", value.coerceAtLeast(0)).apply() }
    var autoBackup: Boolean
        get() = sp.getBoolean("auto_backup", false)
        set(value) = sp.edit().putBoolean("auto_backup", value).apply()

    var emergencyContact: String
        get() = sp.getString("emergency_contact", "") ?: ""
        set(value) { sp.edit().putString("emergency_contact", value.trim().take(40)).apply() }
    fun moodHistory(): List<String> = moodWeek()
    val todayExpense: Int get() = todayExpenseTotal()

    /** Backup contains user settings and app data, never API keys, PINs or biometric secrets. */
    fun exportBackupJson(): String {
        val safe = JSONObject()
            .put("version", 21)
            .put("maleVoice", maleVoice)
            .put("darkMode", darkMode)
            .put("askMode", askMode)
            .put("gamingMode", gamingMode)
            .put("xp", xp)
            .put("level", level)
            .put("streak", streak)
            .put("emergencyContact", emergencyContact)
            .put("todayExpense", todayExpenseTotal())
            .put("waterGlasses", waterGlasses)
            .put("moodHistory", JSONArray(moodHistory()))
            .put("expenses", JSONArray().also { a -> expenses().forEach { a.put(JSONObject().put("amount", it.amount).put("category", it.category).put("note", it.note).put("at", it.at)) } })
            .put("notes", JSONArray().also { a -> notes().forEach { a.put(JSONObject().put("text", it.text).put("tag", it.tag)) } })
            .put("tasks", JSONArray().also { a -> tasks().forEach { a.put(JSONObject().put("text", it.text).put("done", it.done)) } })
            .put("memories", JSONArray().also { a -> memories().forEach { a.put(JSONObject().put("question", it.question).put("answer", it.answer)) } })
        return safe.toString(2)
    }

    fun autoBackupSnapshot(): String? = if (autoBackup) exportBackupJson() else null

    fun importBackupJson(json: String): Boolean {
        return try {
            val o = JSONObject(json)
            if (o.optInt("version", 0) !in 1..21) return false
            maleVoice = o.optBoolean("maleVoice", maleVoice)
            darkMode = o.optBoolean("darkMode", darkMode)
            askMode = o.optBoolean("askMode", askMode)
            gamingMode = o.optBoolean("gamingMode", gamingMode)
            xp = o.optInt("xp", xp).coerceAtLeast(0)
            streak = o.optInt("streak", streak).coerceAtLeast(0)
            emergencyContact = o.optString("emergencyContact", emergencyContact)
            if (o.has("waterGlasses")) waterGlasses = o.optInt("waterGlasses", waterGlasses)
            o.optJSONArray("moodHistory")?.let { moods ->
                val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                for (i in 0 until minOf(7, moods.length())) {
                    val day = today.format(java.util.Date(System.currentTimeMillis() - i * 86_400_000L))
                    sp.edit().putString("mood_$day", moods.optString(i, "সাধারণ").take(20)).apply()
                }
            }
            o.optJSONArray("expenses")?.let { a ->
                val out = JSONArray()
                for (i in 0 until minOf(a.length(), 500)) {
                    val item = a.optJSONObject(i) ?: continue
                    val amount = item.optInt("amount", 0)
                    if (amount > 0) out.put(JSONObject().put("a", amount).put("c", item.optString("category", "অন্যান্য")).put("n", item.optString("note", "")).put("at", item.optLong("at", 0L)))
                }
                sp.edit().putString("expenses", out.toString()).apply()
            }
            o.optJSONArray("tasks")?.let { a ->
                val list = (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { TaskItem(it.optString("text"), it.optBoolean("done")) } }.filter { it.text.isNotBlank() }.take(50)
                val out = JSONArray(); list.forEach { out.put(JSONObject().put("t", it.text).put("d", it.done)) }
                sp.edit().putString("tasks", out.toString()).apply(); UiState.tasks = list
            }
            o.optJSONArray("memories")?.let { a ->
                val out = JSONArray(); for (i in 0 until minOf(a.length(), 100)) { val m = a.optJSONObject(i) ?: continue; if (m.optString("q").isNotBlank() || m.optString("question").isNotBlank()) out.put(JSONObject().put("q", m.optString("question", m.optString("q")).take(300)).put("a", m.optString("answer", m.optString("a")).take(600))) }
                sp.edit().putString("memories", out.toString()).apply()
            }
            o.optJSONArray("notes")?.let { a ->
                for (i in 0 until a.length()) a.optJSONObject(i)?.let { addNote(it.optString("text"), it.optString("tag")) }
            }
            UiState.load(this); true
        } catch (_: Exception) { false }
    }

    companion object {
        /** সেটিংসের গঠন বদলালে বাড়াতে হবে, আর পুরোনো মান বদলি-কোড দিয়ে আনতে হবে (মোছা নয়) */
        const val SCHEMA_VERSION = 1
        const val DEFAULT_URL = "https://generativelanguage.googleapis.com/v1beta/openai/"
        const val DEFAULT_MODEL = "gemini-3-flash-preview"
    }
}
