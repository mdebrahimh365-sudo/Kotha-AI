package com.example.kothaai

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.provider.ContactsContract
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/** ফোনের অবস্থা, কনট্যাক্ট খোঁজা, আবহাওয়া */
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
}
