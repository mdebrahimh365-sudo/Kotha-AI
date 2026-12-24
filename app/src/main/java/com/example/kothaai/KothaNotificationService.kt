package com.example.kothaai

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * স্মার্ট নোটিফিকেশন পাঠক: সেটিংসে চালু থাকলে আর বাবল সার্ভিস চললে নতুন নোটিফিকেশন পড়ে শোনায়।
 * ওটিপি বা কোড-জাতীয় লেখা, গোপন নোটিফিকেশন আর চলমান/মিডিয়া নোটিফিকেশন পড়ে না।
 * কিছুই সংরক্ষণ বা বাইরে পাঠানো হয় না।
 */
class KothaNotificationService : NotificationListenerService() {

    private var lastSpoken = 0L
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

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val prefs = Prefs(this)
        if (!(prefs.readNotifications || prefs.autopilot)) return
        if (sbn.packageName == packageName || sbn.isOngoing) return
        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (n.category in skipCategories || n.visibility == Notification.VISIBILITY_SECRET) return

        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        if (text.isEmpty()) return

        val lower = BanglaBrain.norm("$title $text")
        val words = lower.split(" ")
        val hasCode = Regex("\\d{4,8}").containsMatchIn(BanglaBrain.toAsciiDigits(lower))
        if (hasCode && secretWords.any { it in words || lower.contains(it) }) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastSpoken < 6000) return
        lastSpoken = now

        val app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (e: Exception) {
            "একটা অ্যাপ"
        }
        val line = "$app থেকে নতুন নোটিফিকেশন। ${title.take(60)}। ${text.take(160)}"
        main.post { VoiceService.instance?.announce(line) }
    }
}
