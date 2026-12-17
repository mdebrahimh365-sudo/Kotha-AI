package com.example.kothaai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

object AppLauncher {

    private val aliasMap = mapOf(
        "ইউটিউব" to listOf("youtube", "com.google.android.youtube"),
        "youtube" to listOf("youtube", "com.google.android.youtube"),
        "ফেসবুক" to listOf("facebook", "com.facebook.katana"),
        "facebook" to listOf("facebook", "com.facebook.katana"),
        "মেসেঞ্জার" to listOf("messenger", "com.facebook.orca"),
        "messenger" to listOf("messenger", "com.facebook.orca"),
        "হোয়াটসঅ্যাপ" to listOf("whatsapp", "com.whatsapp"),
        "হোয়াটসঅ্যাপ" to listOf("whatsapp", "com.whatsapp"),
        "whatsapp" to listOf("whatsapp", "com.whatsapp"),
        "সেটিংস" to listOf("settings", "com.android.settings"),
        "settings" to listOf("settings", "com.android.settings"),
        "ক্রোম" to listOf("chrome", "com.android.chrome"),
        "chrome" to listOf("chrome", "com.android.chrome"),
        "ক্যামেরা" to listOf("camera"),
        "camera" to listOf("camera"),
        "গ্যালারি" to listOf("gallery", "photos", "com.google.android.apps.photos"),
        "gallery" to listOf("gallery", "photos", "com.google.android.apps.photos"),
        "ফোন" to listOf("phone", "dialer", "contacts"),
        "ডায়ালার" to listOf("phone", "dialer"),
        "মেসেজ" to listOf("messages", "messaging", "sms"),
        "ম্যাপ" to listOf("maps", "com.google.android.apps.maps"),
        "গুগল ম্যাপ" to listOf("maps", "com.google.android.apps.maps"),
        "প্লে স্টোর" to listOf("play store", "com.android.vending"),
        "ক্যালকুলেটর" to listOf("calculator"),
        "ঘড়ি" to listOf("clock", "alarm"),
        "ফাইল" to listOf("files", "file manager")
    )

    data class LaunchResult(
        val success: Boolean,
        val appName: String
    )

    fun openAppByQuery(context: Context, rawQuery: String): LaunchResult {
        val cleaned = rawQuery.trim().lowercase()
        if (cleaned.isEmpty()) return LaunchResult(false, "")

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val candidateTerms = mutableListOf(cleaned)
        aliasMap.forEach { (key, values) ->
            if (cleaned.contains(key)) {
                candidateTerms.addAll(values)
            }
        }

        // Exact package match first
        for (term in candidateTerms) {
            if (term.contains(".")) {
                val launchIntent = pm.getLaunchIntentForPackage(term)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                    val label = try {
                        val appInfo = pm.getApplicationInfo(term, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    } catch (_: Exception) {
                        rawQuery
                    }
                    return LaunchResult(true, label)
                }
            }
        }

        // Label match across installed launcher apps
        for (term in candidateTerms) {
            for (info in resolveInfos) {
                val label = info.loadLabel(pm)?.toString() ?: continue
                val pkg = info.activityInfo?.packageName ?: continue
                if (label.lowercase().contains(term) || pkg.lowercase().contains(term)) {
                    val launchIntent = pm.getLaunchIntentForPackage(pkg)
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        return LaunchResult(true, label)
                    }
                }
            }
        }

        return LaunchResult(false, rawQuery)
    }
}
