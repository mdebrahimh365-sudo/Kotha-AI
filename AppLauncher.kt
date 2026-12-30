package com.example.kothaai

import android.content.Context
import android.content.Intent
import android.provider.MediaStore

data class AppInfo(val label: String, val packageName: String)

object AppLauncher {

    private val aliases: List<Pair<List<String>, List<String>>> = listOf(
        "ইউটিউব স্টুডিও|youtube studio|yt studio" to "com.google.android.apps.youtube.creator",
        "ইউটিউব|youtube" to "com.google.android.youtube",
        "ফেসবুক|facebook" to "com.facebook.katana|com.facebook.lite",
        "হোয়াটসঅ্যাপ|হোয়াটসএপ|whatsapp" to "com.whatsapp|com.whatsapp.w4b",
        "মেসেঞ্জার|messenger" to "com.facebook.orca|com.facebook.mlite",
        "ইনস্টাগ্রাম|instagram" to "com.instagram.android",
        "টেলিগ্রাম|telegram" to "org.telegram.messenger",
        "ইমো|imo" to "com.imo.android.imoim",
        "টিকটক|tiktok" to "com.zhiliaoapp.musically|com.ss.android.ugc.trill",
        "ক্রোম|chrome" to "com.android.chrome",
        "জিমেইল|gmail" to "com.google.android.gm",
        "ম্যাপ|maps" to "com.google.android.apps.maps",
        "প্লে স্টোর|play store" to "com.android.vending",
        "বিকাশ|bkash" to "com.bKash.customerapp",
        "নগদ|nagad" to "com.konasl.nagad",
        "সেটিংস|settings" to "com.android.settings"
    ).map { (names, packages) ->
        names.split("|").map { BanglaBrain.norm(it) } to packages.split("|")
    }

    fun installed(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(query, 0)
            .map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    /** বাক্যের ভেতর থেকে অ্যাপ খুঁজে বের করে */
    fun find(context: Context, text: String): AppInfo? {
        val t = BanglaBrain.norm(text)
        val apps = installed(context)

        for ((names, packages) in aliases) {
            // "ইমো" বা "imo" অন্য শব্দের ভেতরে থাকতে পারে, তাই শব্দের শুরু থেকে মেলানো হয়
            if (names.none { " $t".contains(" $it") }) continue
            for (pkg in packages) apps.firstOrNull { it.packageName == pkg }?.let { return it }
        }

        if (BanglaBrain.has(t, "ক্যামেরা", "camera")) {
            resolve(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), apps)
                ?.let { return it }
        }
        if (BanglaBrain.has(t, "ডায়ালার", "ফোন অ্যাপ", "dialer")) {
            resolve(context, Intent(Intent.ACTION_DIAL), apps)?.let { return it }
        }

        val exact = apps.filter { BanglaBrain.norm(it.label).length >= 3 }
            .firstOrNull { BanglaBrain.has(t, it.label) }
        if (exact != null) return exact
        // ASR-এর সামান্য ভুল: নামের শব্দের সঙ্গে সীমিত Levenshtein মিল
        return apps.asSequence().filter { BanglaBrain.norm(it.label).length >= 4 }
            .map { it to fuzzyScore(t, BanglaBrain.norm(it.label)) }
            .filter { it.second >= 0.72 }
            .sortedByDescending { it.second }.firstOrNull()?.first
    }

    private fun resolve(context: Context, intent: Intent, apps: List<AppInfo>): AppInfo? {
        val pkg = context.packageManager.resolveActivity(intent, 0)?.activityInfo?.packageName
        return apps.firstOrNull { it.packageName == pkg }
    }

    /** অ্যাক্সেসিবিলিটি সার্ভিস থেকে চালু করলে ব্যাকগ্রাউন্ডেও আটকায় না */
    fun start(context: Context, intent: Intent): Boolean {
        val from = KothaAccessibilityService.instance ?: context
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            from.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun launch(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        val ok = start(context, intent)
        if (ok) recordUsage(context, packageName)
        return ok
    }

    private fun fuzzyScore(query: String, label: String): Double {
        val tokens = query.split(' ').filter { it.length >= 3 }
        if (tokens.isEmpty()) return 0.0
        val labelTokens = label.split(' ').filter { it.length >= 3 }.ifEmpty { listOf(label) }
        return tokens.maxOfOrNull { token -> labelTokens.maxOf { candidate ->
            val distance = editDistance(token, candidate)
            1.0 - distance.toDouble() / maxOf(token.length, candidate.length).coerceAtLeast(1)
        } } ?: 0.0
    }

    private fun editDistance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val next = IntArray(b.length + 1); next[0] = i + 1
            for (j in b.indices) next[j + 1] = minOf(next[j] + 1, row[j + 1] + 1, row[j] + if (a[i] == b[j]) 0 else 1)
            row = next
        }
        return row[b.length]
    }

    fun launchShortcut(context: Context, shortcut: String): Boolean {
        val key = BanglaBrain.norm(shortcut)
        val intent = when (key) {
            "camera", "ক্যামেরা" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            "calculator", "ক্যালকুলেটর" -> installed(context).firstOrNull { it.label.contains("Calculator", true) || it.label.contains("ক্যালকুলেটর") }?.let { context.packageManager.getLaunchIntentForPackage(it.packageName) }
            "settings", "সেটিংস" -> Intent(android.provider.Settings.ACTION_SETTINGS)
            "whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসএপ" -> context.packageManager.getLaunchIntentForPackage("com.whatsapp")
            "youtube", "ইউটিউব" -> context.packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            "clock", "ঘড়ি", "অ্যালার্ম" -> context.packageManager.getLaunchIntentForPackage("com.google.android.deskclock")
            else -> null
        } ?: return false
        val ok = start(context, intent)
        if (ok) intent.resolveActivity(context.packageManager)?.packageName?.let { recordUsage(context, it) }
        return ok
    }

    fun recordUsage(context: Context, packageName: String) {
        val sp = context.getSharedPreferences("kotha_app_usage", Context.MODE_PRIVATE)
        val key = "app_" + packageName
        sp.edit().putInt(key, (sp.getInt(key, 0) + 1).coerceAtMost(100000)).putLong("last_" + packageName, System.currentTimeMillis()).apply()
    }

    fun frequentlyUsed(context: Context, limit: Int = 6): List<AppInfo> {
        val sp = context.getSharedPreferences("kotha_app_usage", Context.MODE_PRIVATE)
        return installed(context).filter { sp.getInt("app_${it.packageName}", 0) > 0 }
            .sortedByDescending { sp.getInt("app_${it.packageName}", 0) }.take(limit)
    }

}
