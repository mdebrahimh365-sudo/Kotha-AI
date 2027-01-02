package com.example.kothaai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore

data class AppInfo(val label: String, val packageName: String)

object AppLauncher {

    /** label = না পেলে যে নামে জানানো হবে; names = বাংলা/ইংরেজি ডাকনাম; packages = সম্ভাব্য প্যাকেজ (আগেরটা আগে) */
    private class Known(val label: String, names: String, packages: String) {
        val names: List<String> = names.split("|").map { BanglaBrain.norm(it) }
        val packages: List<String> = packages.split("|")
    }

    private val known: List<Known> by lazy {
        listOf(
            Known("ইউটিউব স্টুডিও", "ইউটিউব স্টুডিও|youtube studio|yt studio", "com.google.android.apps.youtube.creator"),
            Known("ইউটিউব মিউজিক", "ইউটিউব মিউজিক|youtube music|yt music", "com.google.android.apps.youtube.music"),
            Known("ইউটিউব", "ইউটিউব|ইউটুব|ইউ টিউব|youtube|you tube", "com.google.android.youtube"),
            Known("ফেসবুক", "ফেসবুক|ফেইসবুক|ফেছবুক|facebook|face book", "com.facebook.katana|com.facebook.lite"),
            Known("হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ|হোয়াটসএপ|হোয়াটস অ্যাপ|ওয়াটসঅ্যাপ|whatsapp|whats app|watsapp", "com.whatsapp|com.whatsapp.w4b"),
            Known("মেসেঞ্জার", "মেসেঞ্জার|ম্যাসেঞ্জার|messenger", "com.facebook.orca|com.facebook.mlite"),
            Known("ইনস্টাগ্রাম", "ইনস্টাগ্রাম|ইন্সটাগ্রাম|ইনস্টা|instagram", "com.instagram.android|com.instagram.lite"),
            Known("টেলিগ্রাম", "টেলিগ্রাম|telegram", "org.telegram.messenger|org.telegram.messenger.web|org.thunderdog.challegram"),
            Known("ইমো", "ইমো|imo", "com.imo.android.imoim"),
            Known("টিকটক", "টিকটক|টিক টক|tiktok|tik tok", "com.zhiliaoapp.musically|com.ss.android.ugc.trill|com.zhiliaoapp.musically.go"),
            Known("ক্রোম", "ক্রোম|chrome", "com.android.chrome"),
            Known("জিমেইল", "জিমেইল|জিমেল|gmail", "com.google.android.gm"),
            Known("ম্যাপ", "ম্যাপ|ম্যাপস|maps|google map", "com.google.android.apps.maps|com.google.android.apps.mapslite"),
            Known("প্লে স্টোর", "প্লে স্টোর|প্লেস্টোর|play store|playstore", "com.android.vending"),
            Known("বিকাশ", "বিকাশ|বিকাস|bkash|b kash", "com.bKash.customerapp"),
            Known("নগদ", "নগদ অ্যাপ|নগদ|nagad", "com.konasl.nagad"),
            Known("ক্যালকুলেটর", "ক্যালকুলেটর|কেলকুলেটর|calculator",
                "com.google.android.calculator|com.sec.android.app.popupcalculator|com.miui.calculator|com.android.calculator2|com.coloros.calculator|com.transsion.calculator"),
            Known("গ্যালারি", "গ্যালারি|গ্যালারী|gallery",
                "com.sec.android.gallery3d|com.miui.gallery|com.coloros.gallery3d|com.transsion.gallery|com.android.gallery3d|com.google.android.apps.photos"),
            Known("ঘড়ি", "ঘড়ি|ক্লক|clock",
                "com.google.android.deskclock|com.sec.android.app.clockpackage|com.android.deskclock|com.coloros.alarmclock|com.transsion.deskclock"),
            Known("ফাইলস", "ফাইলস|ফাইল ম্যানেজার|files|file manager",
                "com.google.android.apps.nbu.files|com.sec.android.app.myfiles|com.mi.android.globalFileexplorer|com.coloros.filemanager|com.google.android.documentsui|com.android.documentsui"),
            Known("স্ন্যাপচ্যাট", "স্ন্যাপচ্যাট|snapchat", "com.snapchat.android"),
            Known("ক্যাপকাট", "ক্যাপকাট|capcut", "com.lemon.lvoverseas"),
            Known("জুম", "জুম অ্যাপ|zoom app", "us.zoom.videomeetings"),
            Known("গুগল ড্রাইভ", "গুগল ড্রাইভ|google drive", "com.google.android.apps.docs"),
            Known("গুগল ফটোস", "গুগল ফটোস|google photos", "com.google.android.apps.photos"),
            Known("দারাজ", "দারাজ|daraz", "com.daraz.android"),
            Known("পাঠাও", "পাঠাও অ্যাপ|pathao", "com.pathao.user"),
            Known("রকেট", "রকেট অ্যাপ|rocket app", "com.dbbl.mbs.apps.main"),
            Known("মাই জিপি", "মাই জিপি|mygp|my gp", "com.portonics.mygp"),
            Known("ফ্রি ফায়ার অ্যাপ", "ফ্রি ফায়ার অ্যাপ|free fire app", "com.dts.freefireth|com.dts.freefiremax"),
            Known("সেটিংস", "সেটিংস|সেটিং|settings", "com.android.settings")
        )
    }

    /** অ্যাপের তালিকা পড়া ধীর, তাই অল্পক্ষণ মনে রাখা হয় */
    private var cache: List<AppInfo> = emptyList()
    private var cacheAt = 0L
    private const val CACHE_MS = 60_000L
    private var sequence = 0

    /** নতুন অ্যাপ ইনস্টল বা মুছলে ফোন নিজেই জানায়, তখনই তালিকা নতুন করে পড়া হয় */
    private fun appsChanged(pm: PackageManager): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        return runCatching {
            pm.getChangedPackages(sequence)?.also { sequence = it.sequenceNumber } != null
        }.getOrDefault(false)
    }

    @Synchronized
    fun installed(context: Context): List<AppInfo> {
        val now = SystemClock.elapsedRealtime()
        val pm = context.packageManager
        val changed = appsChanged(pm)
        if (!changed && cache.isNotEmpty() && now - cacheAt < CACHE_MS) return cache
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = runCatching { pm.queryIntentActivities(query, 0) }.getOrNull() ?: return cache
        cache = found
            .map { AppInfo(runCatching { it.loadLabel(pm).toString() }.getOrDefault(it.activityInfo.packageName), it.activityInfo.packageName) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
        cacheAt = now
        return cache
    }

    /** বাক্যে পরিচিত কোনো অ্যাপের নাম থাকলে তার বাংলা নাম (ইনস্টল থাকুক বা না থাকুক) */
    fun knownName(text: String): String? {
        val t = BanglaBrain.norm(text)
        return known.firstOrNull { k -> k.names.any { " $t".contains(" $it") } }?.label
    }

    /** লেখাটা শুধু একটা পরিচিত অ্যাপের নাম কি না */
    fun isAppName(text: String): Boolean {
        val t = BanglaBrain.norm(text)
        return known.any { t in it.names }
    }

    fun notInstalledText(name: String) = "${name} অ্যাপটা এই ফোনে ইনস্টল করা নেই। প্লে স্টোর থেকে নামিয়ে নিয়ে আবার বলো।"

    private fun firstInstalled(entry: Known, apps: List<AppInfo>): AppInfo? {
        for (pkg in entry.packages) apps.firstOrNull { it.packageName == pkg }?.let { return it }
        // অচেনা ব্র্যান্ডের ফোনে: অ্যাপের নাম হুবহু মিললে সেটাই
        return apps.firstOrNull { BanglaBrain.norm(it.label) in entry.names }
    }

    /** বাক্যের ভেতর থেকে অ্যাপ খুঁজে বের করে */
    fun find(context: Context, text: String): AppInfo? {
        val t = BanglaBrain.norm(text)
        val apps = installed(context)

        // "ইমো" বা "imo" অন্য শব্দের ভেতরে থাকতে পারে, তাই শব্দের শুরু থেকে মেলানো হয়
        val named = known.filter { k -> k.names.any { " $t".contains(" $it") } }
        for (entry in named) firstInstalled(entry, apps)?.let { return it }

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
        // পরিচিত নাম বলা হয়েছে কিন্তু ইনস্টল নেই: আন্দাজে অন্য অ্যাপ খুলি না
        if (named.isNotEmpty()) return null
        // ASR-এর সামান্য ভুল: আগে পরিচিত ডাকনাম, তারপর ইনস্টল থাকা অ্যাপের নাম
        fuzzyKnown(t)?.let { entry -> firstInstalled(entry, apps)?.let { return it } }
        return apps.asSequence().filter { BanglaBrain.norm(it.label).length >= 4 }
            .map { it to fuzzyScore(t, BanglaBrain.norm(it.label)) }
            .filter { it.second >= 0.72 }
            .sortedByDescending { it.second }.firstOrNull()?.first
    }

    /** শুধু লম্বা নামে (৬+ অক্ষর), প্রথম অক্ষর মিলিয়ে, যাতে "বিকাল"-কে "বিকাশ" না ধরে */
    private fun fuzzyKnown(t: String): Known? {
        val tokens = t.split(' ').filter { it.isNotEmpty() }
        val candidates = tokens + tokens.zipWithNext { a, b -> "$a $b" }
        return known.firstOrNull { k ->
            k.names.any { name ->
                name.length >= 6 && candidates.any { word ->
                    word.length >= 5 && word.first() == name.first() &&
                        editDistance(word, name) <= if (name.length >= 9) 2 else 1
                }
            }
        }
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
        val intent = runCatching { context.packageManager.getLaunchIntentForPackage(packageName) }.getOrNull()
        if (intent == null) {
            cacheAt = 0L
            return false
        }
        val ok = start(context, intent)
        if (ok) recordUsage(context, packageName) else cacheAt = 0L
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
        runCatching {
            val sp = context.getSharedPreferences("kotha_app_usage", Context.MODE_PRIVATE)
            val key = "app_" + packageName
            val count = runCatching { sp.getInt(key, 0) }.getOrDefault(0)
            sp.edit().putInt(key, (count + 1).coerceAtMost(100000)).putLong("last_" + packageName, System.currentTimeMillis()).apply()
        }
    }

    /** শুধু ব্যবহৃত অ্যাপগুলোর নাম পড়ে, সব অ্যাপ স্ক্যান করে না */
    fun frequentlyUsed(context: Context, limit: Int = 6): List<AppInfo> = runCatching {
        val pm = context.packageManager
        context.getSharedPreferences("kotha_app_usage", Context.MODE_PRIVATE).all.entries
            .filter { it.key.startsWith("app_") }
            .sortedByDescending { (it.value as? Int) ?: 0 }
            .asSequence()
            .mapNotNull { entry ->
                val pkg = entry.key.removePrefix("app_")
                runCatching { AppInfo(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(), pkg) }.getOrNull()
            }
            .take(limit).toList()
    }.getOrDefault(emptyList())
}
