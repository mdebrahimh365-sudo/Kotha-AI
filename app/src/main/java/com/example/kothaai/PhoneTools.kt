package com.example.kothaai

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.concurrent.atomic.AtomicBoolean
import android.provider.ContactsContract
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** ফোনের অবস্থা, কনট্যাক্ট খোঁজা, আবহাওয়া, টর্চ, ভলিউম, শিরোনাম */
object PhoneTools {

    data class Status(val percent: Int, val charging: Boolean, val network: String, val tempC: Float = Float.NaN)

    data class ContactMatch(val name: String, val number: String)

    data class WeatherInfo(val city: String, val temp: Double, val code: Int) {
        fun summary(): String =
            "${BanglaBrain.toBnDigits(String.format(Locale.US, "%.0f", temp))}° সে., " +
                BanglaBrain.weatherName(code)
    }

    fun has(context: Context, permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun status(context: Context): Status {
        val intent = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val percent = if (level < 0 || scale <= 0) -1 else level * 100 / scale
        val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val temp = if (tenths == Int.MIN_VALUE) Float.NaN else tenths / 10f
        return Status(percent, plugged, networkName(context), temp)
    }

    /** USD/BDT live rate; failure হলে caller-এর cached rate ব্যবহার করবে। */
    fun fetchUsdBdt(): Double? {
        return try {
            val connection = (URL("https://open.er-api.com/v6/latest/USD").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 5000; requestMethod = "GET"
            }
            try {
                if (connection.responseCode !in 200..299) null else {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    JSONObject(body).optJSONObject("rates")?.optDouble("BDT")?.takeIf { it in 50.0..300.0 }
                }
            } finally { connection.disconnect() }
        } catch (_: Exception) { null }
    }

    // ---------------- রিমাইন্ডার, ব্রাইটনেস, DND, ক্লিপবোর্ড ----------------

    private fun reminderIntent(context: Context, id: Int, text: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, 7000 + id,
            Intent(context, ReminderReceiver::class.java).putExtra("id", id).putExtra("text", text),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** সময়মতো ReminderReceiver জাগাতে AlarmManager। সঠিক-সময়ের অনুমতি না থাকলে একটু দেরি হতে পারে */
    fun scheduleReminder(context: Context, r: Reminder) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = reminderIntent(context, r.id, r.text)
        try {
            val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.dueAt, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.dueAt, pi)
        } catch (e: SecurityException) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.dueAt, pi)
            } catch (e2: Exception) {
            }
        } catch (e: Exception) {
        }
    }

    fun cancelReminder(context: Context, r: Reminder) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            am.cancel(reminderIntent(context, r.id, r.text))
        } catch (e: Exception) {
        }
    }

    /** ব্রাইটনেস বদলায়। অনুমতি না থাকলে বা ব্যর্থ হলে বাংলায় কারণ; সফল হলে null */
    fun setBrightness(context: Context, req: BrightnessRequest): String? {
        if (!Settings.System.canWrite(context)) {
            return "ব্রাইটনেস বদলাতে \"সিস্টেম সেটিংস বদলানোর অনুমতি\" লাগবে। সেটিংসের পাতা খুলে দিচ্ছি, সেখানে কথা AI-কে অনুমতি দাও।"
        }
        return try {
            val resolver = context.contentResolver
            val now = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            val target = if (req.relative) now + req.percent * 255 / 100 else req.percent * 255 / 100
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, target.coerceIn(8, 255))
            null
        } catch (e: Exception) {
            "ব্রাইটনেস বদলাতে পারলাম না।"
        }
    }

    fun openWriteSettings(context: Context) {
        AppLauncher.start(
            context,
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
        )
    }

    fun dndAllowed(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    /** ডিস্টার্ব-করো-না চালু/বন্ধ (শুধু জরুরি আসবে)। অনুমতি না থাকলে কারণ; সফল হলে null */
    fun setDnd(context: Context, on: Boolean): String? {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return "ডিস্টার্ব-করো-না বদলাতে পারলাম না।"
        if (!nm.isNotificationPolicyAccessGranted) {
            return "ডিস্টার্ব-করো-না বদলাতে \"ডিস্টার্ব করবে না\" অ্যাক্সেস লাগবে। সেটিংসের পাতা খুলে দিচ্ছি, সেখানে কথা AI-কে অনুমতি দাও।"
        }
        return try {
            nm.setInterruptionFilter(
                if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL
            )
            null
        } catch (e: Exception) {
            "ডিস্টার্ব-করো-না বদলাতে পারলাম না।"
        }
    }

    fun openDndSettings(context: Context) {
        AppLauncher.start(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    /**
     * ক্লিপবোর্ডের লেখা। Android ১০+ এ অ্যাপ সামনে না থাকলে সিস্টেম পড়তে দেয় না, তখন null।
     * শুধু ব্যবহারকারী "কপি করা লেখা…" বললেই ডাকা হয়।
     */
    fun readClipboard(context: Context): String? = try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        if (clip == null || clip.itemCount == 0) null
        else clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.take(4000)
    } catch (e: Exception) {
        null
    }

    /** এখন ইন্টারনেট সংযোগ আছে কি না (সংযোগ থাকলেই true; সার্ভার সচল কি না দেখে না) */
    fun isOnline(context: Context): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (e: Exception) {
        true
    }

    private fun networkName(context: Context): String = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        when {
            caps == null -> "অফলাইন"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "মোবাইল ডেটা"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ইথারনেট"
            else -> "অনলাইন"
        }
    } catch (e: Exception) {
        "অজানা"
    }

    /** নামের সাথে মেলে এমন কনট্যাক্ট, সেরা মিল আগে। READ_CONTACTS লাগে; ব্যাকগ্রাউন্ড থ্রেডে ডাকো। */
    fun findContacts(context: Context, name: String): List<ContactMatch> {
        if (!has(context, android.Manifest.permission.READ_CONTACTS)) return emptyList()
        val target = BanglaBrain.norm(name)
        if (target.isEmpty()) return emptyList()
        val found = mutableListOf<Pair<Int, ContactMatch>>()
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null, null, null
            )?.use { c ->
                while (c.moveToNext() && found.size < 400) {
                    val n = c.getString(0) ?: continue
                    val num = c.getString(1) ?: continue
                    val norm = BanglaBrain.norm(n)
                    val rank = when {
                        norm == target -> 0
                        norm.startsWith("$target ") || norm.startsWith(target) -> 1
                        norm.contains(target) -> 2
                        else -> continue
                    }
                    found.add(rank to ContactMatch(n, num))
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        val seen = HashSet<String>()
        return found.sortedBy { it.first }.map { it.second }
            .filter { seen.add(it.number.filter { ch -> ch.isDigit() }.takeLast(10)) }
            .take(5)
    }

    private var cached: Pair<Long, WeatherInfo>? = null

    private fun get(url: String): JSONObject? {
        var c: HttpURLConnection? = null
        return try {
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            if (c.responseCode !in 200..299) null
            else JSONObject(c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } catch (e: Exception) {
            null
        } finally {
            c?.disconnect()
        }
    }

    /** Open-Meteo (Key লাগে না)। শুধু শহরের নাম বাইরে যায়। ব্যাকগ্রাউন্ড থ্রেডে ডাকো। */
    fun fetchWeather(city: String): WeatherInfo? {
        val key = BanglaBrain.norm(city)
        cached?.let { (time, info) ->
            if (System.currentTimeMillis() - time < 20 * 60_000 && BanglaBrain.norm(info.city) == key) return info
        }
        val geo = get(
            "https://geocoding-api.open-meteo.com/v1/search?name=" +
                URLEncoder.encode(city.trim(), "UTF-8") + "&count=1&format=json"
        ) ?: return null
        val place = geo.optJSONArray("results")?.optJSONObject(0) ?: return null
        val lat = place.optDouble("latitude", Double.NaN)
        val lon = place.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return null
        val forecast = get(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code&timezone=auto"
        ) ?: return null
        val current = forecast.optJSONObject("current") ?: return null
        if (!current.has("temperature_2m") || !current.has("weather_code")) return null
        val info = WeatherInfo(city.trim(), current.getDouble("temperature_2m"), current.getInt("weather_code"))
        cached = System.currentTimeMillis() to info
        return info
    }

    // ---------------- টর্চ ----------------

    /** ব্যাক ক্যামেরার ফ্ল্যাশ জ্বালায়/নেভায় (CAMERA অনুমতি লাগে না)। সফল হলে null, নইলে কারণ */
    /** একবারের SOS ফ্ল্যাশ প্যাটার্ন; ব্যবহারকারী চাইলে পরে বন্ধ করতে পারবেন। */
    fun gamingBatteryWarning(context: Context): String? {
        val status = status(context)
        if (status.percent in 0..19 && !status.charging) return "ব্যাটারি ${status.percent}%। গেমিং চালিয়ে গেলে ফোন বন্ধ হয়ে যেতে পারে—চার্জে দাও বা গেমিং মোড বন্ধ করো।"
        return null
    }

    fun batteryTemperatureText(context: Context): String {
        val t = status(context).tempC
        return if (t.isNaN()) "ব্যাটারির তাপমাত্রা পাওয়া যায়নি।" else "ব্যাটারির তাপমাত্রা ${String.format(Locale.US, "%.1f", t)} ডিগ্রি সেলসিয়াস।"
    }

    fun volumeBrightnessHints(context: Context): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val vol = am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return "মিডিয়া ভলিউম ${vol}%। উজ্জ্বলতা বদলাতে কুইক সেটিংসের Brightness স্লাইডার ব্যবহার করো।"
    }

    fun sendSmartHomeWebhook(template: String, device: String, room: String, state: String): Boolean =
        smartHome(template, SmartHomeRequest(device, room, state.equals("on", true) || state.equals("true", true))) == true

    private val sosHandler = Handler(Looper.getMainLooper())

    private var sosContext: Context? = null
    private var torchId: String? = null

    fun stopSosFlash() {
        sosHandler.removeCallbacksAndMessages(null)
        // মাঝপথে থামালে টর্চ যেন জ্বলে না থাকে
        sosContext?.let { setTorch(it, false) }
        sosContext = null
    }

    fun startSosFlash(context: Context) {
        stopSosFlash()
        sosContext = context.applicationContext
        val pattern = listOf(180L, 180L, 180L, 180L, 180L, 180L, 540L, 540L, 540L, 540L, 540L, 540L, 180L, 180L, 180L, 180L, 180L, 180L)
        var on = false
        var index = 0
        val step = object : Runnable {
            override fun run() {
                if (index >= pattern.size) {
                    setTorch(context, false)
                    sosContext = null
                    return
                }
                on = !on
                setTorch(context, on)
                val delay = pattern[index++]
                sosHandler.postDelayed(this, delay)
            }
        }
        sosHandler.post(step)
    }

    fun setTorch(context: Context, on: Boolean): String? = try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = torchId ?: cm.cameraIdList.firstOrNull {
            val ch = cm.getCameraCharacteristics(it)
            ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (id == null) "এই ফোনে ফ্ল্যাশলাইট নেই।"
        else {
            cm.setTorchMode(id, on)
            torchId = id
            null
        }
    } catch (e: Exception) {
        "টর্চ এখন চালানো গেল না, হয়তো ক্যামেরা অন্য কাজে ব্যস্ত।"
    }

    /** ভাইব্রেট মোড; ফোন অনুমতি না দিলে false */
    fun setVibrate(context: Context): Boolean = try {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        true
    } catch (e: Exception) {
        false
    }

    /**
     * Android অ্যাপকে নিজে থেকে Wi-Fi/ব্লুটুথ চালু-বন্ধ করতে দেয় না, তাই সঠিক পাতাটা খুলে দেওয়া হয়।
     * সফল হলে true
     */
    fun openRadioSettings(context: Context, bluetooth: Boolean): Boolean {
        val first = when {
            bluetooth -> Settings.ACTION_BLUETOOTH_SETTINGS
            Build.VERSION.SDK_INT >= 29 -> Settings.Panel.ACTION_WIFI
            else -> Settings.ACTION_WIFI_SETTINGS
        }
        return AppLauncher.start(context, Intent(first)) ||
            AppLauncher.start(context, Intent(if (bluetooth) Settings.ACTION_SETTINGS else Settings.ACTION_WIFI_SETTINGS))
    }

    /** চার্জ আর চার্জিং অবস্থা এক বাক্যে */
    fun batteryText(context: Context): String? {
        val st = status(context)
        if (st.percent < 0) return null
        val state = when {
            st.charging && st.percent >= 100 -> "পুরো চার্জ হয়ে গেছে, চার্জার খুলতে পারো।"
            st.charging -> "এখন চার্জ হচ্ছে।"
            st.percent < 20 -> "চার্জে লাগানো নেই, চার্জ কম, এখনই লাগাও।"
            else -> "চার্জে লাগানো নেই।"
        }
        return "এখন চার্জ আছে ${BanglaBrain.toBnDigits(st.percent.toString())} শতাংশ, ${state}"
    }

    /** সাইলেন্ট বা নরমাল রিংগার; ফোন অনুমতি না দিলে false */
    fun setRinger(context: Context, silent: Boolean): Boolean = try {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.ringerMode = if (silent) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
        true
    } catch (e: Exception) {
        false
    }

    // ---------------- ভলিউম ----------------

    /** মিডিয়া ভলিউম বদলায়; ফেরত আসে পরে যা সত্যিই আছে তার বর্ণনা (যাচাই করা), না পারলে null */
    fun changeVolume(context: Context, req: VolumeRequest): String? = try {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        when (req.action) {
            VolumeAction.UP -> repeat(req.steps) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0) }
            VolumeAction.DOWN -> repeat(req.steps) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0) }
            VolumeAction.MAX -> am.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0)
            VolumeAction.MUTE -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            VolumeAction.UNMUTE -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        }
        val now = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val percent = now * 100 / max
        if (am.isStreamMute(AudioManager.STREAM_MUSIC) || now == 0) "মিডিয়া ভলিউম এখন মিউট।"
        else "মিডিয়া ভলিউম এখন ${BanglaBrain.toBnDigits(percent.toString())} শতাংশ।"
    } catch (e: Exception) {
        null
    }

    // ---------------- আজকের শিরোনাম ----------------

    private var headlinesCache: Pair<Long, List<String>>? = null

    /** গুগল নিউজের বাংলা আরএসএস (Key লাগে না, কিছু পাঠানো হয় না); ১০ মিনিট ক্যাশ। ব্যাকগ্রাউন্ড থ্রেডে ডাকো। */
    fun fetchHeadlines(max: Int = 3, query: String = ""): List<String> {
        headlinesCache?.takeIf { query.isEmpty() }?.let { (time, list) ->
            if (System.currentTimeMillis() - time < 10 * 60_000 && list.size >= max) return list.take(max)
        }
        var c: HttpURLConnection? = null
        return try {
            c = URL(if (query.isEmpty()) "https://news.google.com/rss?hl=bn&gl=BD&ceid=BD:bn" else "https://news.google.com/rss/search?hl=bn&gl=BD&ceid=BD:bn&q=" + java.net.URLEncoder.encode(query, "UTF-8")).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            if (c.responseCode !in 200..299) emptyList()
            else {
                val xml = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val list = BanglaBrain.parseRssTitles(xml, 6)
                if (list.isNotEmpty() && query.isEmpty()) headlinesCache = System.currentTimeMillis() to list
                list.take(max)
            }
        } catch (e: Exception) {
            emptyList()
        } finally {
            c?.disconnect()
        }
    }

    // ---------------- গবেষণা: নিউজ (লিংকসহ) ----------------

    /** গুগল নিউজ আরএসএস (বিষয় দিলে সার্চ); শুধু বিষয়ের শব্দ বাইরে যায়। ব্যাকগ্রাউন্ড থ্রেডে ডাকো। */
    fun fetchNews(query: String, max: Int = 6): List<ResearchItem> {
        var c: HttpURLConnection? = null
        return try {
            val base = "https://news.google.com/rss"
            val url = if (query.isBlank()) "$base?hl=bn&gl=BD&ceid=BD:bn"
            else "$base/search?q=" + URLEncoder.encode(query.trim(), "UTF-8") + "&hl=bn&gl=BD&ceid=BD:bn"
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            if (c.responseCode !in 200..299) emptyList()
            else BanglaBrain.parseRssItems(c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }, max)
        } catch (e: Exception) {
            emptyList()
        } finally {
            c?.disconnect()
        }
    }

    // ---------------- স্মার্ট হোম ওয়েবহুক ----------------

    /**
     * ওয়েবহুক ঠিকানায় {device} {room} {state} বসিয়ে GET পাঠায়। ফেরত: true = সার্ভার ২xx দিয়েছে, false = ব্যর্থ,
     * null = ওয়েবহুক দেওয়া নেই (সিমুলেশন মোড, কিছু পাঠানো হয়নি)। ব্যাকগ্রাউন্ড থ্রেডে ডাকো।
     */
    fun smartHome(template: String, req: SmartHomeRequest): Boolean? {
        if (template.isBlank()) return null
        if (!template.startsWith("https://")) return false
        val url = template
            .replace("{device}", URLEncoder.encode(req.device, "UTF-8"))
            .replace("{room}", URLEncoder.encode(req.room, "UTF-8"))
            .replace("{state}", if (req.on) "on" else "off")
        var c: HttpURLConnection? = null
        return try {
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.instanceFollowRedirects = false
            c.responseCode in 200..299
        } catch (e: Exception) {
            false
        } finally {
            c?.disconnect()
        }
    }

    // ---------------- কল ধরা/কাটা (অটো পাইলট) ----------------

    /** আসা কল ধরে। ANSWER_PHONE_CALLS অনুমতি লাগে। সফল হলে null, নইলে কারণ */
    fun answerCall(context: Context): String? {
        if (!has(context, android.Manifest.permission.ANSWER_PHONE_CALLS)) return "কল ধরতে সেটিংসে ফোন-কলের অনুমতি দিতে হবে।"
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as android.telecom.TelecomManager
            tm.acceptRingingCall()
            null
        } catch (e: Exception) {
            "ফোনটা কল ধরতে দিল না।"
        }
    }

    /** আসা বা চলতি কল কাটে (API 28+, ANSWER_PHONE_CALLS)। সফল হলে null, নইলে কারণ */
    fun endCall(context: Context): String? {
        if (android.os.Build.VERSION.SDK_INT < 28) return "এই ফোনের Android ভার্সনে ভয়েসে কল কাটা যায় না।"
        if (!has(context, android.Manifest.permission.ANSWER_PHONE_CALLS)) return "কল কাটতে সেটিংসে ফোন-কলের অনুমতি দিতে হবে।"
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as android.telecom.TelecomManager
            if (tm.endCall()) null else "কল কাটা গেল না, হয়তো এখন কোনো কল চলছে না।"
        } catch (e: Exception) {
            "ফোনটা কল কাটতে দিল না।"
        }
    }
}

/**
 * রিমাইন্ডারের সময় হলে জাগে: নোটিফিকেশন দেয়, আর কথা AI সার্ভিস চললে সেটা দিয়ে, নইলে একটা অল্পক্ষণের TTS দিয়ে বাংলায় বলে।
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 0)
        val text = intent.getStringExtra("text").orEmpty().ifBlank { "সময় হয়েছে" }
        val prefs = Prefs(context)
        prefs.removeReminder(id)
        if (text.contains("ফোকাস সময় শেষ") || text.contains("ফোকাস সময় শেষ")) {
            prefs.awardXp(15)
            prefs.studyEnd = 0L
            if (prefs.studyDnd) {
                PhoneTools.setDnd(context, false)
                prefs.studyDnd = false
            }
        }
        val line = BanglaBrain.reminderAlert(text, prefs.personality)
        notifyUser(context, id, text)
        val service = VoiceService.instance
        if (service != null && service.announce(line)) return
        speakAlone(context, line, prefs.voiceGender == Gender.MALE)
    }

    private fun notifyUser(context: Context, id: Int, text: String) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel("kotha_reminder", "কথা AI রিমাইন্ডার", NotificationManager.IMPORTANCE_HIGH)
            )
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            val n = Notification.Builder(context, "kotha_reminder")
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("⏰ রিমাইন্ডার")
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            nm.notify(9000 + id, n)
        } catch (e: Exception) {
        }
    }

    /** সার্ভিস না চললে: ফোনের TTS দিয়ে একবার বলে নিজেকে বন্ধ করে (সর্বোচ্চ ১৫ সেকেন্ড) */
    private fun speakAlone(context: Context, line: String, male: Boolean) {
        val pending = goAsync()
        val main = Handler(Looper.getMainLooper())
        val finished = AtomicBoolean(false)
        var tts: TextToSpeech? = null
        fun finish() {
            if (!finished.compareAndSet(false, true)) return
            try {
                tts?.shutdown()
            } catch (e: Exception) {
            }
            pending.finish()
        }
        main.postDelayed({ finish() }, 15_000L)
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                finish()
                return@TextToSpeech
            }
            engine.language = Locale("bn", "BD")
            engine.setPitch(if (male) 0.92f else 1.22f)
            engine.setSpeechRate(0.98f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = finish()
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finish()
            })
            engine.speak(line, TextToSpeech.QUEUE_FLUSH, null, "kotha-reminder")
        }
    }
}
