package com.example.kothaai

import android.annotation.SuppressLint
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
import android.telecom.TelecomManager
import android.provider.ContactsContract
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** ফোনের অবস্থা, কনট্যাক্ট খোঁজা, আবহাওয়া, টর্চ, ভলিউম, শিরোনাম */
object PhoneTools {

    data class Status(val percent: Int, val charging: Boolean, val network: String)

    data class ContactMatch(val name: String, val number: String)

    data class WeatherInfo(val city: String, val temp: Double, val code: Int) {
        fun summary(): String =
            "${BanglaBrain.toBnDigits(String.format(Locale.US, "%.0f", temp))}° সে., " +
                BanglaBrain.weatherName(code)
    }

    fun has(context: Context, permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun status(context: Context): Status {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val percent = if (level < 0 || scale <= 0) -1 else level * 100 / scale
        return Status(percent, plugged, networkName(context))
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
    fun setTorch(context: Context, on: Boolean): String? = try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            val ch = cm.getCameraCharacteristics(it)
            ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (id == null) "এই ফোনে ফ্ল্যাশলাইট নেই।"
        else {
            cm.setTorchMode(id, on)
            null
        }
    } catch (e: Exception) {
        "টর্চ এখন চালানো গেল না, হয়তো ক্যামেরা অন্য কাজে ব্যস্ত।"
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
    fun fetchHeadlines(max: Int = 3): List<String> {
        headlinesCache?.let { (time, list) ->
            if (System.currentTimeMillis() - time < 10 * 60_000 && list.size >= max) return list.take(max)
        }
        var c: HttpURLConnection? = null
        return try {
            c = URL("https://news.google.com/rss?hl=bn&gl=BD&ceid=BD:bn").openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            if (c.responseCode !in 200..299) emptyList()
            else {
                val xml = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val list = BanglaBrain.parseRssTitles(xml, 6)
                if (list.isNotEmpty()) headlinesCache = System.currentTimeMillis() to list
                list.take(max)
            }
        } catch (e: Exception) {
            emptyList()
        } finally {
            c?.disconnect()
        }
    }

    // ---------------- ডিভাইস তাপমাত্রা ----------------

    /** ব্যাটারির তাপমাত্রা (°C); ঘরের বা বাইরের তাপমাত্রা নয় */
    fun deviceTemp(context: Context): Float? {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        return if (t <= 0) null else t / 10f
    }

    // ---------------- ফোন কল ----------------

    fun isRinging(context: Context): Boolean =
        (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).mode == AudioManager.MODE_RINGTONE

    /** অনুরোধ পাঠানো গেলে true (ANSWER_PHONE_CALLS অনুমতি লাগে) */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun answerCall(context: Context): Boolean = try {
        if (!has(context, android.Manifest.permission.ANSWER_PHONE_CALLS)) false
        else {
            (context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall()
            true
        }
    } catch (e: Exception) {
        false
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun endCall(context: Context): Boolean = try {
        Build.VERSION.SDK_INT >= 28 &&
            has(context, android.Manifest.permission.ANSWER_PHONE_CALLS) &&
            (context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).endCall()
    } catch (e: Exception) {
        false
    }

    // ---------------- স্মার্ট হোম ----------------

    /** ওয়েবহুকে GET অনুরোধ; HTTP কোড ফেরত, পৌঁছানো না গেলে null। ব্যাকগ্রাউন্ড থ্রেডে ডাকো। */
    fun smartHome(template: String, device: String, on: Boolean): Int? {
        if (!template.startsWith("https://")) return null
        var c: HttpURLConnection? = null
        return try {
            val url = template.replace("{device}", device).replace("{state}", if (on) "on" else "off")
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.responseCode
        } catch (e: Exception) {
            null
        } finally {
            c?.disconnect()
        }
    }

    // ---------------- রিসার্চ ও শপিং ----------------

    private fun xmlText(s: String): String = s
        .replace("<![CDATA[", "").replace("]]>", "")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&")
        .trim()

    /** কোনো বিষয়ে গুগল নিউজ আরএসএস (গত ৭ দিন)। শুধু বিষয়টা বাইরে যায়। ব্যাকগ্রাউন্ড থ্রেডে ডাকো। */
    fun searchNews(topic: String, max: Int = 6): List<ResearchItem> {
        var c: HttpURLConnection? = null
        return try {
            val q = URLEncoder.encode("$topic when:7d", "UTF-8")
            c = URL("https://news.google.com/rss/search?q=$q&hl=bn&gl=BD&ceid=BD:bn")
                .openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            if (c.responseCode !in 200..299) return emptyList()
            val xml = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL).findAll(xml).mapNotNull { m ->
                val body = m.groupValues[1]
                val title = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1)
                val link = Regex("<link>(.*?)</link>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1)
                if (title == null || link == null) null else ResearchItem(xmlText(title), xmlText(link))
            }.take(max).toList()
        } catch (e: Exception) {
            emptyList()
        } finally {
            c?.disconnect()
        }
    }

    fun shopLinks(query: String): List<ResearchItem> {
        val q = URLEncoder.encode(query, "UTF-8")
        return listOf(
            ResearchItem("Daraz-এ দাম দেখো", "https://www.daraz.com.bd/catalog/?q=$q"),
            ResearchItem("Star Tech-এ দেখো", "https://www.startech.com.bd/product/search?search=$q"),
            ResearchItem("Google Shopping-এ তুলনা করো", "https://www.google.com/search?tbm=shop&gl=bd&q=$q")
        )
    }
}
