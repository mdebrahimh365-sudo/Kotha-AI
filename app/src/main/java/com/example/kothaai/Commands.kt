package com.example.kothaai

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/** শোনা কথা থেকে কী করতে হবে তা ঠিক করে। done সবসময় main thread-এ আসে। */
class Commands(context: Context) {

    private val app = context.applicationContext
    private val prefs = Prefs(app)
    private val main = Handler(Looper.getMainLooper())

    fun handle(input: String, done: (Reply) -> Unit) {
        val t = BanglaBrain.norm(input)
        if (t.isEmpty()) return done(Reply("কিছু বলো, আমি শুনছি।"))

        // ১. ভুলে যাওয়া
        BanglaBrain.parseForget(t)?.let { question ->
            val removed = prefs.deleteMemory(question)
            return done(
                if (removed) Reply("আচ্ছা, \"$question\" ভুলে গেলাম।", Emotion.SAD)
                else Reply("\"$question\" নামে কিছু আমার মনে নেই।")
            )
        }

        // ২. নতুন কিছু শেখা
        val teaching = BanglaBrain.parseTeaching(t)
        if (teaching != null) {
            prefs.saveMemory(teaching.question, teaching.answer)
            return done(
                Reply(
                    "মনে রাখলাম! তুমি \"${teaching.question}\" বললে আমি \"${teaching.answer}\"।",
                    Emotion.AFFECTIONATE
                )
            )
        }
        if (BanglaBrain.isTeachAttempt(t)) {
            return done(Reply("এভাবে বলো: মনে রাখো, প্রশ্ন, মানে, উত্তর।"))
        }

        // ৩. শেখানো কথা (উত্তরটা কোনো কাজ হলে সেটা করে)
        BanglaBrain.recall(t, prefs.memories())?.let {
            if (!tryAction(BanglaBrain.norm(it.answer), done)) {
                done(Reply(it.answer, Emotion.HAPPY))
            }
            return
        }

        // ৪. ফোনের কাজ
        if (tryAction(t, done)) return

        // ৫. অংক, সময়, জানা প্রশ্ন
        BanglaBrain.math(t)?.let { return done(it) }
        BanglaBrain.dateTime(t)?.let { return done(it) }
        BanglaBrain.offlineAnswer(t)?.let { return done(it) }

        // ৬. AI (Key থাকলে)
        val key = prefs.apiKey
        if (key.isEmpty()) return done(BanglaBrain.fallback(input))
        val url = prefs.apiUrl
        val model = prefs.apiModel
        Thread {
            val reply = AiClient.ask(url, key, model, input)
            main.post { done(reply) }
        }.start()
    }

    private fun tryAction(t: String, done: (Reply) -> Unit): Boolean {
        val service = KothaAccessibilityService.instance
        val needService = Reply("আগে সেটিংস থেকে Kotha AI অ্যাক্সেসিবিলিটি চালু করো।", Emotion.SAD)

        // লক রেকর্ড
        if (BanglaBrain.has(t, "লক দেখাচ্ছি", "লক রেকর্ড করো", "লক রেকর্ড করুন", "লক রেকর্ড",
                "লক শেখাও", "লক শেখাবো", "লক শিখে নাও")) {
            if (service == null) done(needService)
            else service.startRecording(AppLauncher.find(app, t), done)
            return true
        }

        // লক খোলা
        if (BanglaBrain.contains(t, "আনলক", "unlock") ||
            BanglaBrain.has(t, "লক খুলে দাও", "লক খুলো", "লক খোলো", "লক খুলে দেও", "লকটা খুলে দাও",
                "লক টা খুলে দাও")
        ) {
            if (service == null) done(needService)
            else service.unlock(AppLauncher.find(app, t), done)
            return true
        }

        // অ্যাপ খোলা
        if (BanglaBrain.has(t, "খোলো", "খুলো", "খুলে দাও", "খুলে দেও", "ওপেন", "ওপেন করো",
                "ওপেন করুন", "চালু করো", "চালাও", "open")) {
            val target = AppLauncher.find(app, t)
            if (target != null) {
                done(
                    if (AppLauncher.launch(app, target.packageName)) {
                        Reply("${target.label} খুলছি।", Emotion.HAPPY)
                    } else Reply("${target.label} খুলতে পারলাম না।", Emotion.SAD)
                )
                return true
            }
            if (t.split(" ").size <= 3) {
                done(Reply("ওই নামের অ্যাপ খুঁজে পেলাম না।", Emotion.SAD))
                return true
            }
        }

        val global = when {
            BanglaBrain.has(t, "হোমে যাও", "হোম স্ক্রিনে যাও", "হোম এ যাও", "go home") ->
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
            BanglaBrain.has(t, "পিছনে যাও", "পেছনে যাও", "ব্যাক করো", "go back") ->
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
            BanglaBrain.has(t, "রিসেন্ট অ্যাপ", "সাম্প্রতিক অ্যাপ", "recent apps") ->
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_RECENTS
            else -> null
        }
        if (global != null) {
            if (service == null) done(needService)
            else {
                service.performGlobalAction(global)
                done(Reply("আচ্ছা।"))
            }
            return true
        }

        val down = BanglaBrain.has(t, "নিচে যাও", "নিচে স্ক্রল করো", "স্ক্রল ডাউন", "scroll down")
        if (down || BanglaBrain.has(t, "উপরে যাও", "উপরে স্ক্রল করো", "স্ক্রল আপ", "scroll up")) {
            if (service == null) done(needService)
            else {
                service.scroll(down)
                done(Reply("আচ্ছা।"))
            }
            return true
        }

        if (BanglaBrain.has(t, "ব্যাটারি কত", "চার্জ কত", "ব্যাটারি কত আছে", "চার্জ কত আছে", "battery")) {
            val manager = app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            done(Reply("এখন চার্জ আছে ${BanglaBrain.toBnDigits(level.toString())} শতাংশ।"))
            return true
        }

        if (BanglaBrain.has(t, "বন্ধ হও", "তুমি বন্ধ হও", "সার্ভিস বন্ধ করো", "বাবল বন্ধ করো")) {
            done(Reply("আচ্ছা, আমি যাচ্ছি। আবার ডেকো।", Emotion.FAREWELL))
            main.postDelayed({ app.stopService(Intent(app, VoiceService::class.java)) }, 3500)
            return true
        }
        return false
    }
}

/** OpenAI-compatible API (Gemini-ও এই ফরম্যাট নেয়)। শুধু প্রশ্নটাই পাঠানো হয়। */
private object AiClient {

    fun ask(baseUrl: String, key: String, model: String, question: String): Reply {
        if (!baseUrl.startsWith("https://")) {
            return Reply("নিরাপত্তার জন্য API ঠিকানা https দিয়ে শুরু হতে হবে।", Emotion.SAD)
        }
        var connection: HttpURLConnection? = null
        return try {
            val year = Calendar.getInstance().get(Calendar.YEAR)
            val system = "তুমি কথা, একজন মিষ্টি বাঙালি মেয়ে সহকারী। সবসময় বাংলায়, " +
                "২ থেকে ৪ বাক্যে, মার্কডাউন ছাড়া উত্তর দাও। নিশ্চিত না হলে সেটা বলো। এখন $year সাল।"
            val body = JSONObject()
                .put("model", model)
                .put(
                    "messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content", system))
                        .put(JSONObject().put("role", "user").put("content", question))
                )
            val endpoint = baseUrl.trimEnd('/') + "/chat/completions"
            val c = URL(endpoint).openConnection() as HttpURLConnection
            connection = c
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 40000
            c.instanceFollowRedirects = false
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Authorization", "Bearer $key")
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = c.responseCode
            if (code !in 200..299) {
                Reply(
                    when (code) {
                        400, 401, 403 -> "API Key বা সেটিংস ঠিক নেই মনে হচ্ছে।"
                        404 -> "API ঠিকানা বা মডেলের নাম ভুল আছে।"
                        429 -> "এই মুহূর্তে API-র লিমিট শেষ। একটু পরে আবার বলো।"
                        else -> "AI সার্ভারে সমস্যা হচ্ছে, কোড $code।"
                    },
                    Emotion.SAD
                )
            } else {
                val text = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val answer = JSONObject(text)
                    .getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").getString("content")
                    .replace(Regex("[*#`_]"), "")
                    .trim()
                Reply(answer.take(1200), Emotion.NORMAL)
            }
        } catch (e: Exception) {
            Reply("ইন্টারনেট থেকে উত্তর আনতে পারলাম না।", Emotion.SAD)
        } finally {
            connection?.disconnect()
        }
    }
}
