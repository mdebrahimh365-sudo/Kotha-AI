package com.example.kothaai

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.concurrent.Executors

/** কথা যা শুনবে তা বুঝে কাজ করে Reply দেয় */
class Commands(context: Context) {

    private val app = context.applicationContext
    private val prefs = Prefs(app)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private var pendingWhatsApp: WhatsAppRequest? = null
    private var lastSearchQuery: String? = null

    private fun service(): KothaAccessibilityService? = KothaAccessibilityService.instance

    private fun needAccessibility() = Reply(
        "এটার জন্য সেটিংস থেকে কথা AI-এর অ্যাক্সেসিবিলিটি চালু করতে হবে।",
        Emotion.SAD
    )

    fun handle(candidates: List<String>, done: (Reply) -> Unit) {
        val text = candidates.firstOrNull { it.isNotBlank() }?.trim() ?: return
        handle(text, done)
    }

    fun handle(rawText: String, done: (Reply) -> Unit) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        // ১. WhatsApp-এ মেসেজ পাঠানোর নিশ্চিতকরণ অপেক্ষা
        pendingWhatsApp?.let { req ->
            pendingWhatsApp = null
            when {
                BanglaBrain.isYes(text) -> sendWhatsApp(req, done)
                BanglaBrain.isNo(text) -> done(Reply("আচ্ছা বস, মেসেজটা পাঠাইনি।", Emotion.NORMAL))
                else -> {
                    // নতুন কোনো প্রশ্ন বা কমান্ড বললে সেটাই চালানো হয়
                    route(text, done)
                }
            }
            return
        }

        route(text, done)
    }

    private fun route(text: String, done: (Reply) -> Unit) {
        val t = BanglaBrain.norm(text)

        // ২. বিদায়
        if (BanglaBrain.isFarewell(text)) {
            return done(BanglaBrain.farewellReply())
        }

        // ৩. শেখানো স্মৃতি সংরক্ষণ ও মোছা
        BanglaBrain.parseForget(text)?.let { target ->
            val removed = prefs.deleteMemory(target)
            return done(
                if (removed) Reply("আচ্ছা, \"$target\" কথাটা ভুলে গেলাম।", Emotion.HAPPY)
                else Reply("\"$target\" নামে তো কিছু শেখানো ছিল না।", Emotion.SAD)
            )
        }

        if (BanglaBrain.isTeachAttempt(text)) {
            val teaching = BanglaBrain.parseTeaching(text)
            return if (teaching != null) {
                prefs.saveMemory(teaching.question, teaching.answer)
                done(
                    Reply(
                        "মনে রাখলাম! তুমি \"${teaching.question}\" বললে আমি \"${teaching.answer}\" বলবো।",
                        Emotion.AFFECTIONATE
                    )
                )
            } else {
                done(
                    Reply(
                        "কী মনে রাখবো ঠিক বুঝিনি। এভাবে বলো: মনে রাখো প্রশ্ন মানে উত্তর।",
                        Emotion.SAD
                    )
                )
            }
        }

        // ৪. আগে থেকে শেখানো স্মৃতি মনে করা (সব কিছুর আগে)
        BanglaBrain.recall(text, prefs.memories())?.let { memory ->
            return done(Reply(memory.answer, Emotion.HAPPY))
        }

        // ৫. WhatsApp মেসেজ অনুরোধ
        BanglaBrain.parseWhatsApp(text)?.let { req ->
            if (req.message.isEmpty()) {
                return done(
                    Reply(
                        "${req.name}-কে কী মেসেজ পাঠাবে সেটাও একসাথে বলো, যেমন: হোয়াটসঅ্যাপে ${req.name}-কে কেমন আছো লিখে পাঠাও।",
                        Emotion.NORMAL
                    )
                )
            }
            pendingWhatsApp = req
            return done(
                Reply(
                    "বস, তুমি কি ${req.name}-এর কাছে '${req.message}' মেসেজটি পাঠাতে চাও?",
                    Emotion.AFFECTIONATE,
                    Next.LISTEN
                )
            )
        }

        // ৬. YouTube সার্চ ও ভিডিও চালানো
        BanglaBrain.parseYouTube(text)?.let { req ->
            return openYouTube(req, done)
        }

        // ৭. ব্যাকগ্রাউন্ড / রিসেন্ট অ্যাপ ক্লিয়ার করা
        if (BanglaBrain.isClearRecents(text)) {
            val s = service() ?: return done(needAccessibility())
            return s.clearRecents(done)
        }

        // ৮. স্ক্রল করা
        if (BanglaBrain.has(t, "নিচে নামো", "নিচে যাও", "স্ক্রল ডাউন", "scroll down")) {
            val s = service() ?: return done(needAccessibility())
            s.scroll(true)
            return done(Reply("নিচে নামলাম।"))
        }
        if (BanglaBrain.has(t, "উপরে ওঠো", "উপরে যাও", "স্ক্রল আপ", "scroll up")) {
            val s = service() ?: return done(needAccessibility())
            s.scroll(false)
            return done(Reply("উপরে উঠলাম।"))
        }

        // ৯. লক শেখানো ও লক খোলা
        if (BanglaBrain.contains(t, "লক দেখাচ্ছি", "লক রেকর্ড", "লক শেখাও")) {
            val s = service() ?: return done(needAccessibility())
            val target = AppLauncher.find(app, text)
            return s.startRecording(target, done)
        }
        if (BanglaBrain.contains(t, "লক খুলে", "লক খোলো", "আনলক", "unlock")) {
            val s = service() ?: return done(needAccessibility())
            val target = AppLauncher.find(app, text)
            return s.unlock(target, done)
        }

        // ১০. স্ক্রিনের লেখা পড়ে শোনানো
        if (BanglaBrain.isReadAloud(text)) {
            return readCurrentScreen(lastSearchQuery ?: text, done)
        }

        // ১১. গুগল সার্চ বা লাইভ তথ্য (খবর, আবহাওয়া, দাম)
        val googleQuery = BanglaBrain.parseGoogleSearch(text) ?: BanglaBrain.liveQuery(text)
        if (googleQuery != null) {
            return searchGoogleAndRead(googleQuery, done)
        }

        // ১২. অ্যাপ খোলা ("ইউটিউব খোলো", "ফেসবুক ওপেন করো")
        if (BanglaBrain.contains(t, "খোলো", "খুলে দাও", "চালু করো", "ওপেন", "open")) {
            val target = AppLauncher.find(app, text)
            if (target != null) {
                return if (AppLauncher.launch(app, target.packageName)) {
                    done(Reply("${target.label} খুলছি।", Emotion.HAPPY, Next.WAIT))
                } else {
                    done(Reply("${target.label} খুলতে পারলাম না।", Emotion.SAD))
                }
            }
        }

        // ১৩. গণিত
        BanglaBrain.math(text)?.let { return done(it) }

        // ১৪. সময়, তারিখ ও বার
        BanglaBrain.dateTime(text)?.let { return done(it) }

        // ১৫. বিল্ট-ইন সাধারণ জ্ঞান ও কথোপকথন
        BanglaBrain.offlineAnswer(text)?.let { return done(it) }

        // ১৬. ঐচ্ছিক AI Key সেট করা থাকলে সেখান থেকে উত্তর আনা
        val key = prefs.apiKey
        if (key.isNotBlank()) {
            val url = prefs.apiUrl
            val model = prefs.apiModel
            worker.execute {
                val reply = AiClient.ask(url, key, model, text, null)
                main.post { done(reply) }
            }
            return
        }

        // ১৭. কিছু না মিললে ফলব্যাক
        done(BanglaBrain.fallback(text))
    }

    // ---------------- YouTube ----------------

    private fun openYouTube(req: YouTubeRequest, done: (Reply) -> Unit) {
        val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra(SearchManager.QUERY, req.query)
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(req.query))
        )
        val opened = AppLauncher.start(app, searchIntent) || AppLauncher.start(app, webIntent)
        if (!opened) {
            return done(Reply("ইউটিউব খুলতে পারলাম না বস।", Emotion.SAD))
        }
        if (req.autoPlay) {
            service()?.playFirstYouTubeVideo()
        }
        done(
            Reply(
                "ঠিক আছে বস, ইউটিউবে তোমার পছন্দের '${req.query}' খুঁজে দিচ্ছি!",
                Emotion.HAPPY,
                Next.WAIT
            )
        )
    }

    // ---------------- WhatsApp ----------------

    private fun sendWhatsApp(req: WhatsAppRequest, done: (Reply) -> Unit) {
        val s = service() ?: return done(needAccessibility())
        s.sendWhatsAppMessage(req.name, req.message, done)
    }

    // ---------------- Google Search & Screen Reader ----------------

    private fun searchGoogleAndRead(query: String, done: (Reply) -> Unit) {
        lastSearchQuery = query
        val url = "https://www.google.com/search?q=" + Uri.encode(query)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        if (!AppLauncher.start(app, intent)) {
            return done(Reply("ব্রাউজার খুলতে পারলাম না।", Emotion.SAD))
        }
        val s = service()
        if (s == null) {
            return done(Reply("গুগলে '$query' খুঁজে দিলাম। পড়ে শোনাতে চাইলে অ্যাক্সেসিবিলিটি চালু করো।"))
        }
        main.postDelayed({
            readCurrentScreen(query, done)
        }, 3200)
    }

    private fun readCurrentScreen(question: String, done: (Reply) -> Unit) {
        val s = service() ?: return done(needAccessibility())
        val rawLines = s.visibleTexts()
        val lines = BanglaBrain.cleanPageLines(rawLines)
        if (lines.isEmpty()) {
            return done(Reply("স্ক্রিনে পড়ার মতো পরিষ্কার লেখা পেলাম না।", Emotion.SAD))
        }
        val key = prefs.apiKey
        if (key.isNotBlank()) {
            val contextText = lines.take(25).joinToString("\n").take(3500)
            val url = prefs.apiUrl
            val model = prefs.apiModel
            worker.execute {
                val reply = AiClient.ask(url, key, model, question, contextText)
                main.post { done(reply) }
            }
        } else {
            val summary = BanglaBrain.pickSummary(lines)
            if (summary.isEmpty()) {
                done(Reply("পাতার লেখাটা ঠিকমতো গুছিয়ে পড়তে পারলাম না।", Emotion.SAD))
            } else {
                done(Reply(summary, Emotion.NORMAL))
            }
        }
    }
}

/** Google Gemini Native API ও OpenAI-compatible API দুটোই সাপোর্ট করে */
private object AiClient {

    private const val RULES =
        "তুমি কথা, একজন মিষ্টি বাঙালি মেয়ে সহকারী। সবসময় বাংলায়, ২ থেকে ৪ বাক্যে, মার্কডাউন ছাড়া উত্তর দাও।\n" +
            "কঠোর নিয়ম:\n" +
            "১. শুধু যা নিশ্চিতভাবে জানো তাই বলো। নিশ্চিত না হলে স্পষ্ট বলো, \"আমি এ বিষয়ে নিশ্চিত না\"।\n" +
            "২. কখনো তথ্য, নাম, সংখ্যা, তারিখ, লিংক বা উৎস বানিয়ে বলবে না।\n" +
            "৩. তুমি ফোনে কোনো কাজ করে ফেলেছো বা করতে পারো, এমন দাবি করবে না।\n" +
            "৪. আজকের খবর, দাম, আবহাওয়া বা লাইভ তথ্য তোমার কাছে নেই। CONTEXT না থাকলে সেটা সরাসরি বলো।\n" +
            "৫. CONTEXT দেওয়া থাকলে শুধু তার ভেতরের তথ্য থেকে উত্তর দাও, নিজে কিছু যোগ করবে না। " +
            "উত্তর CONTEXT-এ না থাকলে বলো \"পাতায় এর উত্তর পেলাম না\"।"

    fun ask(baseUrl: String, key: String, model: String, question: String, context: String?): Reply {
        val cleanKey = key.trim()
        val cleanModel = model.trim().ifEmpty { "gemini-2.5-flash" }
        val cleanUrl = baseUrl.trim()

        var connection: HttpURLConnection? = null
        return try {
            val year = Calendar.getInstance().get(Calendar.YEAR)
            val system = "$RULES\nএখন $year সাল।"
            val user = if (context == null) question
            else "CONTEXT:\n$context\n\nপ্রশ্ন: $question\nCONTEXT থেকে ২-৩ বাক্যে বাংলায় সারাংশ দাও।"

            val isGoogle = cleanUrl.isEmpty() || cleanUrl.contains("googleapis.com")
            val endpoint = if (isGoogle) {
                "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$cleanKey"
            } else {
                if (!cleanUrl.startsWith("https://")) {
                    return Reply("নিরাপত্তার জন্য API ঠিকানা https দিয়ে শুরু হতে হবে।", Emotion.SAD)
                }
                cleanUrl.trimEnd('/') + "/chat/completions"
            }

            val body = if (isGoogle) {
                JSONObject()
                    .put(
                        "systemInstruction",
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))
                    )
                    .put(
                        "contents",
                        JSONArray().put(
                            JSONObject()
                                .put("role", "user")
                                .put("parts", JSONArray().put(JSONObject().put("text", user)))
                        )
                    )
            } else {
                JSONObject()
                    .put("model", cleanModel)
                    .put(
                        "messages",
                        JSONArray()
                            .put(JSONObject().put("role", "system").put("content", system))
                            .put(JSONObject().put("role", "user").put("content", user))
                    )
            }

            val c = URL(endpoint).openConnection() as HttpURLConnection
            connection = c
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 40000
            c.instanceFollowRedirects = false
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (!isGoogle) {
                c.setRequestProperty("Authorization", "Bearer $cleanKey")
            }
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = c.responseCode
            if (code !in 200..299) {
                Reply(
                    when (code) {
                        400, 401, 403 -> "API Key ঠিক নেই মনে হচ্ছে। আবার কপি করে বসাও।"
                        404 -> "মডেলের নাম ($cleanModel) খুঁজে পাওয়া যায়নি।"
                        429 -> "এই মুহূর্তে API-র ফ্রি লিমিট শেষ। একটু পরে আবার বলো।"
                        else -> "AI সার্ভারে সমস্যা হচ্ছে, কোড $code।"
                    },
                    Emotion.SAD
                )
            } else {
                val text = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val rawAnswer = if (isGoogle) {
                    JSONObject(text)
                        .getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts").getJSONObject(0)
                        .getString("text")
                } else {
                    JSONObject(text)
                        .getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").getString("content")
                }
                val answer = rawAnswer.replace(Regex("[*#`_]"), "").trim()
                if (answer.isEmpty()) Reply("AI কোনো উত্তর দিল না।", Emotion.SAD)
                else Reply(answer.take(1200), Emotion.NORMAL)
            }
        } catch (e: Exception) {
            Reply("ইন্টারনেট থেকে উত্তর আনতে পারলাম না।", Emotion.SAD)
        } finally {
            connection?.disconnect()
        }
    }
}
