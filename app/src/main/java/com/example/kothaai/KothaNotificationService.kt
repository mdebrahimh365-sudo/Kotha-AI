package com.example.kothaai

import android.app.Notification
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * নোটিফিকেশনের মেসেজ জমানোর ছোট খাতা। শুধু মেমোরিতে (অ্যাপ বন্ধ হলে মুছে যায়), সর্বোচ্চ ১২০টা,
 * ওটিপি/কোড/গোপন মেসেজ কখনো ঢোকে না। "গ্রুপ মেসেজের সারাংশ", "আজকের ব্রিফিং" এখান থেকেই বানায়।
 */
object NotifyBuffer {
    private val list = ArrayList<NotifMsg>()
    private const val MAX = 120

    @Synchronized
    fun add(m: NotifMsg) {
        if (list.any { it.conversation == m.conversation && it.text == m.text && it.time == m.time }) return
        list.add(m)
        while (list.size > MAX) list.removeAt(0)
    }

    @Synchronized
    fun all(): List<NotifMsg> = list.toList()

    /** গ্রুপের মেসেজ (groupOnly) অথবা সব, নতুন থেকে পুরোনো নয়, সময়ের ক্রমে */
    @Synchronized
    fun recent(groupOnly: Boolean): List<NotifMsg> = list.filter { !groupOnly || it.group }

    @Synchronized
    fun clear() = list.clear()

    fun unreadBriefing(): String = briefing()

    @Synchronized
    fun count(): Int = list.size

    @Synchronized
    fun briefing(): String {
        val grouped = list.groupBy { it.app to it.conversation }
        if (grouped.isEmpty()) return "নতুন কোনো অপঠিত নোটিফিকেশন নেই।"
        return grouped.entries.sortedByDescending { entry -> entry.value.maxOfOrNull { it.time } ?: 0L }
            .take(8).joinToString("। ") { (key, messages) ->
                val latest = messages.maxByOrNull { it.time }!!
                "${key.first}, ${key.second}: ${messages.size}টি মেসেজ। সর্বশেষ: ${latest.text.take(100)}"
            }
    }
}

/**
 * স্মার্ট নোটিফিকেশন পাঠক: সেটিংসে "নোটিফিকেশন পড়ো" বা অটো পাইলট চালু থাকলে (আর বাবল সার্ভিস চললে) নতুন নোটিফিকেশন পড়ে শোনায়।
 * একই সুইচে মেসেজগুলো শুধু মেমোরির খাতায় জমে, যাতে গ্রুপ-সারাংশ আর ব্রিফিং দেওয়া যায়; কলের নোটিফিকেশন থেকে কলারের নাম ধরা হয়।
 * ওটিপি বা কোড-জাতীয় লেখা, গোপন নোটিফিকেশন আর চলমান/মিডিয়া নোটিফিকেশন পড়ে না, জমাও করে না।
 * কিছুই ডিস্কে সংরক্ষণ বা বাইরে পাঠানো হয় না।
 */
class KothaNotificationService : NotificationListenerService() {

    private var lastSpoken = 0L
    private val recentKeys = LinkedHashMap<String, Long>()
    private val main = Handler(Looper.getMainLooper())

    private val skipCategories = setOf(
        Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_PROGRESS, Notification.CATEGORY_SERVICE,
        Notification.CATEGORY_SYSTEM, Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM,
        Notification.CATEGORY_NAVIGATION, Notification.CATEGORY_STATUS
    )

    private val secretWords = listOf(
        "otp", "ওটিপি", "verification", "ভেরিফিকেশন", "passcode", "পাসকোড", "পাসওয়ার্ড", "password",
        "pin", "পিন", "code", "কোড", "cvv"
    ).map { BanglaBrain.norm(it) }

    private fun isSecret(title: String, text: String): Boolean {
        val lower = BanglaBrain.norm("$title $text")
        val words = lower.split(" ")
        val digits = BanglaBrain.toAsciiDigits(lower)
        // "123-456" বা "12 34 56"-এর মতো ভাগ করে লেখা কোডও ধরা হয়
        val hasCode = Regex("\\d{4,8}").containsMatchIn(digits) || Regex("\\b\\d{2,4}[ -]\\d{2,4}\\b").containsMatchIn(digits)
        if (hasCode && secretWords.any { it in words || lower.contains(it) }) return true
        // কড়া প্রাইভেসি শিল্ড: কোড না থাকলেও পাসওয়ার্ড/ব্যাংকিং মেসেজ বাদ
        if (!Prefs(this).privacyShield) return false
        if (shieldWords.any { w -> words.any { it == w || it.startsWith("${w}টা") || it.startsWith("${w}টি") } }) return true
        if (shieldPhrases.any { lower.contains(it) }) return true
        // টাকার অঙ্ক + লেনদেনের শব্দ (৳৫০০ received, ৫০০ টাকা পেয়েছেন)
        val hasMoney = Regex("(৳|tk|bdt|টাকা)\\s*[0-9]|[0-9][0-9.]*\\s*(৳|tk|bdt|টাকা)").containsMatchIn(digits)
        return hasMoney && moneyWords.any { lower.contains(it) }
    }

    private val shieldWords = listOf(
        "otp", "pin", "cvv", "mpin", "tpin", "পিন", "bank", "card", "debit", "credit", "a/c", "txn", "trxid", "tk"
    ).map { BanglaBrain.norm(it) }

    private val shieldPhrases = listOf(
        "ওটিপি", "password", "পাসওয়ার্ড", "গোপন নম্বর", "গোপন কোড", "passcode", "পাসকোড", "one time", "verification", "ভেরিফিকেশন",
        "ব্যাংক", "ব্যাঙ্ক", "account", "অ্যাকাউন্ট", "একাউন্ট", "balance", "ব্যালেন্স", "transaction", "ট্রানজ্যাকশন", "লেনদেন",
        "bkash", "b-kash", "বিকাশ", "nagad", "নগদ", "rocket", "upay", "উপায় একাউন্ট", "cash in", "cash out", "cashout",
        "রকেট", "dbbl", "ট্রানজেকশন", "security code", "send money", "ক্যাশ আউট", "ক্যাশ ইন", "সেন্ড মানি"
    ).map { BanglaBrain.norm(it) }

    private val moneyWords = listOf(
        "received", "sent", "paid", "payment", "withdraw", "recharge", "পেয়েছেন", "পাঠানো", "জমা", "উত্তোলন", "পরিশোধ", "রিচার্জ"
    ).map { BanglaBrain.norm(it) }

    /** পড়ে শোনানোর স্বাভাবিক বাংলা বাক্য */
    private fun spokenLine(app: String, sender: String, conversation: String, group: Boolean, body: String): String {
        val who = sender.ifBlank { conversation }.ifBlank { "কেউ একজন" }
        val message = body.replace(Regex("https?://\\S+"), "একটা লিংক").take(160)
        return if (group && conversation.isNotBlank() && conversation != who) {
            "${app}-এ ${conversation} গ্রুপে ${who} লিখেছেন: ${message}"
        } else {
            "${app}-এ ${who} লিখেছেন: ${message}"
        }
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        "একটা অ্যাপ"
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // কোনো অ্যাপের অদ্ভুত নোটিফিকেশনে সার্ভিস যেন বন্ধ না হয়
        try {
            handlePosted(sbn)
        } catch (e: Exception) {
        }
    }

    private fun handlePosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val prefs = Prefs(this)
        if (!(prefs.readNotifications || prefs.autopilot)) return
        if (sbn.packageName == packageName) return
        if (BanglaBrain.isSensitiveApp(sbn.packageName)) return
        val n = sbn.notification ?: return
        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()

        // কলের নোটিফিকেশন: শুধু কলারের নাম/নম্বর মনে রাখি (গানের মতো চলমান জিনিস বাদ)
        if (n.category == Notification.CATEGORY_CALL) {
            if (title.isNotEmpty()) {
                UiState.lastCaller = title.take(60)
                UiState.lastCallerAt = System.currentTimeMillis()
            }
            return
        }

        if (sbn.isOngoing) return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (n.category in skipCategories || n.visibility == Notification.VISIBILITY_SECRET) return

        val app = appLabel(sbn.packageName)
        val grabbed = collect(app, extras, title, text)

        if (text.isEmpty()) return
        // বড় লেখা, সাব-টেক্সট বা লাইনের ভেতরে গোপন কিছু থাকলেও পুরো নোটিফিকেশন বাদ
        val hidden = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
        ).plus(extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.toList().orEmpty())
            .joinToString(" ")
        if (isSecret(title, "$text $hidden")) return
        // একই নোটিফিকেশন আবার পোস্ট হলে দ্বিতীয়বার পড়া হয় না
        val key = "${sbn.packageName}|${title}|${text}"
        val seenNow = SystemClock.elapsedRealtime()
        val seenAt = recentKeys[key]
        if (seenAt != null && seenNow - seenAt < 60_000L) return
        recentKeys.remove(key)
        recentKeys[key] = seenNow
        if (recentKeys.size > 50) recentKeys.remove(recentKeys.keys.first())
        // পড়াশোনার মোডে বিরক্ত করি না; মেসেজ জমা থাকে, পরে সারাংশে শোনা যাবে
        if (UiState.studyEnd > System.currentTimeMillis()) return
        if (prefs.replyPopupOn && grabbed >= 0) main.post {
            ReplyPopup.show(applicationContext, app, title.take(60), text.take(160)) {
                VoiceService.instance?.announce(spokenLine(app, "", title.take(60), false, text))
            }
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastSpoken < 6000) return
        lastSpoken = now

        val group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        val latest = if (grabbed > 0) NotifyBuffer.all().lastOrNull { it.app == app } else null
        val line = if (latest != null && latest.sender.isNotBlank()) {
            spokenLine(app, latest.sender, latest.conversation, group, latest.text)
        } else {
            spokenLine(app, "", title.take(60), false, BanglaBrain.maskSensitive(text))
        }
        if (grabbed >= 0) main.post { VoiceService.instance?.announce(line) }
    }

    /** মেসেজ-স্টাইল নোটিফিকেশন থেকে সব মেসেজ, নইলে শিরোনাম+লেখা খাতায় তোলে। ফেরত: জমা হওয়া সংখ্যা */
    private fun collect(app: String, extras: Bundle, title: String, text: String): Int {
        var added = 0
        try {
            val group = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
            val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString().orEmpty().ifBlank { title }
            @Suppress("DEPRECATION")
            val raw = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            val bundles = raw?.filterIsInstance<Bundle>()?.toTypedArray()
            if (bundles != null && bundles.isNotEmpty()) {
                val msgs = Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles)
                for (m in msgs) {
                    val body = m.text?.toString().orEmpty().trim()
                    if (body.isEmpty() || isSecret(convTitle, body)) continue
                    val sender = if (Build.VERSION.SDK_INT >= 28) m.senderPerson?.name?.toString().orEmpty()
                    else {
                        @Suppress("DEPRECATION")
                        m.sender?.toString().orEmpty()
                    }
                    NotifyBuffer.add(NotifMsg(app, convTitle.take(60), sender.take(40), BanglaBrain.maskSensitive(body).take(300), m.timestamp, group))
                    added++
                }
            } else if (text.isNotEmpty() && !isSecret(title, text)) {
                NotifyBuffer.add(NotifMsg(app, title.take(60), title.take(40), BanglaBrain.maskSensitive(text).take(300), System.currentTimeMillis() / 1000 * 1000, group))
                added++
            }
        } catch (e: Exception) {
            return if (text.isNotEmpty()) 0 else -1
        }
        return added
    }
}
