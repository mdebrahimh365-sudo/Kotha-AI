package com.example.kothaai

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : ComponentActivity() {

    private var refresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiState.load(Prefs(this))
        setContent {
            val pal = Pal(UiState.dark)
            MaterialTheme(colorScheme = scheme(pal)) {
                KothaApp(pal, refresh) { refresh++ }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        UiState.load(Prefs(this))
        refresh++
    }
}

// ---------------- রং ও থিম ----------------

private class Pal(val dark: Boolean) {
    val bgTop = if (dark) Color(0xFF0A0A0F) else Color(0xFFFFD6EC)
    val bgBottom = if (dark) Color(0xFF161224) else Color(0xFFE5DBFF)
    val card = if (dark) Color(0xFF1B1B24) else Color.White
    val text = if (dark) Color.White else Color(0xFF1E1E2A)
    val sub = text.copy(alpha = 0.7f)
    val pink = Color(0xFFFF2E93)
    val cyan = if (dark) Color(0xFF00E5FF) else Color(0xFF00A8C0)
}

private fun scheme(p: Pal) = if (p.dark) {
    darkColorScheme(
        primary = p.pink, onPrimary = Color.White, secondary = p.cyan,
        background = p.bgTop, onBackground = p.text, surface = p.card, onSurface = p.text,
        surfaceVariant = p.card, onSurfaceVariant = p.sub, outline = p.sub
    )
} else {
    lightColorScheme(
        primary = Color(0xFFC2185B), onPrimary = Color.White, secondary = p.cyan,
        background = p.bgTop, onBackground = p.text, surface = p.card, onSurface = p.text,
        surfaceVariant = Color(0xFFF3EAF8), onSurfaceVariant = p.sub, outline = p.sub
    )
}

private fun orbColor(e: Emotion, p: Pal): Color = when (e) {
    Emotion.NORMAL -> p.cyan
    Emotion.HAPPY -> Color(0xFFFFD740)
    Emotion.SAD -> Color(0xFF5C7CFF)
    Emotion.ANGRY -> Color(0xFFFF3B3B)
    Emotion.AFFECTIONATE -> p.pink
    Emotion.FAREWELL -> Color(0xFFB388FF)
}

// ---------------- সহায়ক ----------------

private fun accessibilityOn(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val mine = ComponentName(context, KothaAccessibilityService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == mine }
}

private fun notificationListenerOn(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver, "enabled_notification_listeners"
    ) ?: return false
    return flat.split(':').any {
        ComponentName.unflattenFromString(it)?.packageName == context.packageName
    }
}

private fun granted(context: Context, permission: String) =
    context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

private fun toast(context: Context, text: String) =
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@Composable
private fun Section(pal: Pal, title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            content()
        }
    }
}

// ---------------- অরব ----------------

@Composable
private fun Orb(state: OrbState, color: Color, onTap: () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(state) {
        val speed = when (state) {
            OrbState.LISTENING -> 1.1f
            OrbState.SPEAKING -> 0.8f
            OrbState.THINKING -> 1.6f
            OrbState.READY -> 0.35f
        }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            phase = (phase + (now - last) / 1_000_000_000f * speed) % 1f
            last = now
        }
    }
    Canvas(
        Modifier
            .size(260.dp)
            .pointerInput(Unit) { detectTapGestures { tap() } }
    ) {
        val p = phase
        val c = center
        val base = size.minDimension * 0.26f
        val pulse = 1f + 0.05f * sin(p * 2f * PI.toFloat())
        drawCircle(
            brush = Brush.radialGradient(
                listOf(color.copy(alpha = 0.35f), Color.Transparent), center = c, radius = base * 2.3f
            ),
            radius = base * 2.3f, center = c
        )
        for (i in 0 until 3) {
            val q = (p + i / 3f) % 1f
            drawCircle(
                color = color.copy(alpha = (1f - q) * 0.55f),
                radius = base * (1.15f + q),
                center = c,
                style = Stroke(width = 3.dp.toPx())
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.9f), color, color.copy(alpha = 0.55f)),
                center = c - Offset(base * 0.25f, base * 0.25f),
                radius = base * pulse * 1.3f
            ),
            radius = base * pulse, center = c
        )
    }
}

// ---------------- মূল স্ক্রিন ----------------

@Composable
private fun KothaApp(pal: Pal, refresh: Int, onChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val commands = remember { Commands(context) }
    val voice = remember { VoiceEngine(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown() } }

    var tab by rememberSaveable { mutableStateOf(0) }

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onChanged() }

    // অনুমতি বা ডেটা বদলালে refresh বাড়ে, তখন সব নতুন করে পড়া হয়
    val micOk = remember(refresh) { granted(context, Manifest.permission.RECORD_AUDIO) }
    val overlayOk = remember(refresh) { Settings.canDrawOverlays(context) }
    val accessOk = remember(refresh) { accessibilityOn(context) }
    val contactsOk = remember(refresh) { granted(context, Manifest.permission.READ_CONTACTS) }
    val callOk = remember(refresh) { granted(context, Manifest.permission.CALL_PHONE) }
    val listenerOk = remember(refresh) { notificationListenerOn(context) }
    val memories = remember(refresh) { prefs.memories() }
    val locks = remember(refresh) { prefs.locks() }
    val city = remember(refresh) { prefs.city }
    val readNotifications = remember(refresh) { prefs.readNotifications }
    val screenToAi = remember(refresh) { prefs.screenToAi }
    val preferOffline = remember(refresh) { prefs.preferOffline }

    fun ask(text: String) = commands.handle(text) { r ->
        voice.speak(r)
        onChanged()
    }

    fun onOrbTap() {
        val service = VoiceService.instance
        if (service != null) {
            service.toggleListening()
            return
        }
        if (UiState.orb == OrbState.LISTENING) {
            voice.cancelListening()
            return
        }
        if (!micOk) {
            permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            return
        }
        // বাবলের লুপ না থাকলে এই স্ক্রিনই শোনে
        voice.stop()
        voice.listen(
            onStart = {},
            onResult = { ask(it.first()) },
            onFail = { message, _ ->
                UiState.emotion = Emotion.SAD
                UiState.reply = message
            }
        )
    }

    val tabs = listOf("🏠" to "হোম", "📌" to "স্মৃতি", "🔐" to "অ্যাপ লক", "⚙️" to "সেটিংস")

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(pal.bgTop, pal.bgBottom)))
            .safeDrawingPadding()
    ) {
        Surface(color = Color.Transparent, contentColor = pal.text, modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = pal.text,
                bottomBar = {
                    NavigationBar(containerColor = pal.card, contentColor = pal.text) {
                        tabs.forEachIndexed { i, (emoji, label) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Text(emoji, fontSize = 20.sp) },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedTextColor = pal.pink,
                                    unselectedTextColor = pal.sub,
                                    indicatorColor = pal.pink.copy(alpha = 0.22f)
                                )
                            )
                        }
                    }
                }
            ) { inner ->
                Column(
                    Modifier
                        .padding(inner)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (tab) {
                        0 -> HomeTab(
                            onStop = { voice.stop(); voice.cancelListening() },
                            pal = pal,
                            micOk = micOk,
                            city = city,
                            onOrbTap = { onOrbTap() },
                            onSend = { ask(it) },
                            goTo = { tab = it },
                            onTheme = {
                                prefs.isDarkMode = !UiState.dark
                                onChanged()
                            },
                            onScreen = {
                                if (!accessOk) {
                                    toast(context, "আগে সেটিংস ট্যাবে অ্যাক্সেসিবিলিটি চালু করো")
                                } else {
                                    toast(context, "৪ সেকেন্ড পরে স্ক্রিন পড়বো। যে অ্যাপ বা ব্রাউজার পড়বে এখনই সেটা খোলো")
                                    Handler(Looper.getMainLooper()).postDelayed(
                                        { ask("স্ক্রিন পড়ে শোনাও") }, 4000
                                    )
                                }
                            },
                            onLanguage = {
                                prefs.bilingual = !prefs.bilingual
                                onChanged()
                            },
                            onAskMic = { permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) }
                        )
                        1 -> MemoriesTab(pal, prefs, memories, onChanged)
                        2 -> LockTab(pal, prefs, locks, onChanged)
                        else -> SettingsTab(
                            pal = pal, prefs = prefs, voice = voice,
                            micOk = micOk, overlayOk = overlayOk, accessOk = accessOk,
                            contactsOk = contactsOk, callOk = callOk, listenerOk = listenerOk,
                            readNotifications = readNotifications, screenToAi = screenToAi, preferOffline = preferOffline, city = city,
                            requestPermissions = { permissions.launch(it) },
                            onChanged = onChanged
                        )
                    }
                }
            }
        }
    }
}

// ---------------- হোম ----------------

@Composable
private fun HomeTab(
    pal: Pal,
    micOk: Boolean,
    city: String,
    onOrbTap: () -> Unit,
    onSend: (String) -> Unit,
    goTo: (Int) -> Unit,
    onTheme: () -> Unit,
    onScreen: () -> Unit,
    onLanguage: () -> Unit,
    onAskMic: () -> Unit,
    onStop: () -> Unit
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    var status by remember { mutableStateOf(PhoneTools.status(context)) }
    var weather by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            now = Calendar.getInstance()
            delay(1000)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            status = PhoneTools.status(context)
            delay(15_000)
        }
    }
    LaunchedEffect(city) {
        if (city.isBlank()) {
            weather = ""
            return@LaunchedEffect
        }
        while (true) {
            val w = withContext(Dispatchers.IO) { PhoneTools.fetchWeather(city) }
            weather = w?.let { "${it.city}: ${it.summary()}" } ?: "$city: তথ্য আনতে পারিনি"
            delay(30 * 60_000L)
        }
    }

    val color = orbColor(UiState.emotion, pal)

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                BanglaBrain.greetingFor(now.get(Calendar.HOUR_OF_DAY)),
                fontSize = 22.sp, fontWeight = FontWeight.Bold
            )
            Text(
                BanglaBrain.clockText(now),
                fontSize = 30.sp, fontWeight = FontWeight.Bold, color = pal.cyan
            )
            Text(BanglaBrain.dateLine(now), fontSize = 13.sp, color = pal.sub)
        }
        TextButton(onClick = { goTo(3) }) { Text("⚙️", fontSize = 24.sp) }
        TextButton(onClick = onTheme) { Text(if (UiState.dark) "☀️" else "🌙", fontSize = 24.sp) }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Dashboard(onStop, onOrbTap, onScreen)
        QuickRail(goTo) { Orb(UiState.orb, color, onOrbTap) }
        HomeCards()
        Text(
            UiState.orb.label,
            color = color, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.sp
        )
        Box(
            Modifier
                .padding(top = 8.dp)
                .background(color.copy(alpha = 0.18f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text("${UiState.emotion.emoji}  ${UiState.persona.label}", fontSize = 13.sp)
        }
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
    ) {
        Text(UiState.reply, Modifier.padding(16.dp), textAlign = TextAlign.Center, fontSize = 16.sp)
    }

    if (!micOk) {
        Button(onClick = onAskMic, modifier = Modifier.fillMaxWidth()) { Text("🎤 মাইক্রোফোনের অনুমতি দাও") }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("লিখেও বলতে পারো") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Button(onClick = {
            if (input.isNotBlank()) onSend(input)
            input = ""
        }, modifier = Modifier.padding(top = 8.dp)) { Text("পাঠাও") }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        val pill = ButtonDefaults.buttonColors(
            containerColor = pal.pink.copy(alpha = 0.2f), contentColor = pal.text
        )
        Button(onClick = onScreen, colors = pill, modifier = Modifier.weight(1f)) {
            Text("🖥️ স্ক্রিন", fontSize = 12.sp)
        }
        Button(onClick = { goTo(1) }, colors = pill, modifier = Modifier.weight(1f)) {
            Text("🧠 স্মৃতি", fontSize = 12.sp)
        }
        Button(onClick = onLanguage, colors = pill, modifier = Modifier.weight(1f)) {
            Text("🌐 " + if (UiState.bilingual) "Auto" else "বাংলা", fontSize = 12.sp)
        }
    }

    Section(pal, "📟 ডিভাইস ও আবহাওয়া") {
        Text(
            if (status.percent < 0) "🔋 চার্জের তথ্য নেই"
            else "🔋 ${BanglaBrain.toBnDigits(status.percent.toString())}%  " +
                if (status.charging) "⚡ চার্জ হচ্ছে" else "চার্জে নেই"
        )
        Text("📶 ${status.network}")
        Text(
            when {
                city.isBlank() -> "🌤 সেটিংসে শহরের নাম দিলে আবহাওয়া দেখাবো"
                weather.isEmpty() -> "🌤 $city: লোড হচ্ছে…"
                else -> "🌤 $weather"
            }
        )
    }
}

// ---------------- স্মৃতি ----------------

@Composable
private fun MemoriesTab(pal: Pal, prefs: Prefs, memories: List<Teaching>, onChanged: () -> Unit) {
    Section(pal, "📌 শেখানো স্মৃতি (Saved Memories)") {
        var question by remember { mutableStateOf("") }
        var answer by remember { mutableStateOf("") }
        Text("বলেও শেখাতে পারো: \"মনে রাখো [প্রশ্ন] মানে [উত্তর]\"", fontSize = 13.sp, color = pal.sub)
        OutlinedTextField(
            question, { question = it },
            label = { Text("আমি যা বলবো") }, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            answer, { answer = it },
            label = { Text("কথা যা বলবে বা করবে") }, modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            if (question.isNotBlank() && answer.isNotBlank()) {
                prefs.saveMemory(question, answer)
                question = ""
                answer = ""
                onChanged()
            }
        }) { Text("মনে রাখো") }
        if (memories.isEmpty()) Text("এখনো কিছু শেখাওনি।", color = pal.sub)
        memories.forEach { m ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${m.question} → ${m.answer}", Modifier.weight(1f))
                TextButton(onClick = {
                    prefs.deleteMemory(m.question)
                    onChanged()
                }) { Text("মুছো") }
            }
        }
    }
}

// ---------------- অ্যাপ লক ----------------

@Composable
private fun LockTab(pal: Pal, prefs: Prefs, locks: List<AppLock>, onChanged: () -> Unit) {
    val context = LocalContext.current
    Section(pal, "🔐 লক শেখাও (Teach App Lock)") {
        var selected by remember { mutableStateOf<AppInfo?>(null) }
        var menu by remember { mutableStateOf(false) }
        var pin by remember { mutableStateOf("") }
        val apps = remember { AppLauncher.installed(context) }

        Text(
            "যে কেউ \"লক খুলে দাও\" বললেই লক খুলবে। তাই ব্যাংক বা টাকার অ্যাপের PIN এখানে রেখো না।",
            fontSize = 13.sp, color = pal.sub
        )
        Box {
            OutlinedButton(onClick = { menu = true }) {
                Text(selected?.label ?: "অ্যাপ বেছে নাও ▾")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                apps.forEach { a ->
                    DropdownMenuItem(
                        text = { Text(a.label) },
                        onClick = {
                            selected = a
                            menu = false
                        }
                    )
                }
            }
        }
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it },
            label = { Text("PIN / পাসওয়ার্ড") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            val a = selected
            if (a == null || pin.isEmpty()) {
                toast(context, "অ্যাপ আর PIN দুটোই দাও")
            } else {
                prefs.savePin(a.packageName, a.label, pin)
                pin = ""
                onChanged()
                toast(context, "${a.label} এর PIN সেভ হয়েছে")
            }
        }) { Text("PIN সেভ করো") }
        OutlinedButton(onClick = {
            val a = selected
            val service = KothaAccessibilityService.instance
            if (a == null || service == null) {
                toast(context, "অ্যাপ বেছে নাও আর অ্যাক্সেসিবিলিটি চালু করো")
            } else {
                toast(context, "লক স্ক্রিন আসার পর রেকর্ডার খুলবে")
                val appContext = context.applicationContext
                service.startRecording(a, { toast(appContext, it.text) })
            }
        }) { Text("লক রেকর্ড করুন (প্যাটার্ন / ট্যাপ)") }

        if (locks.isEmpty()) Text("কোনো লক সেভ নেই।", color = pal.sub)
        locks.forEach { l ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${l.label} — ${if (l.pin != null) "PIN" else "জেসচার"}", Modifier.weight(1f))
                TextButton(onClick = {
                    prefs.deleteLock(l.packageName)
                    onChanged()
                }) { Text("মুছো") }
            }
        }
    }
}

// ---------------- সেটিংস ----------------

@Composable
private fun SettingsTab(
    pal: Pal,
    prefs: Prefs,
    voice: VoiceEngine,
    micOk: Boolean,
    overlayOk: Boolean,
    accessOk: Boolean,
    contactsOk: Boolean,
    callOk: Boolean,
    listenerOk: Boolean,
    readNotifications: Boolean,
    screenToAi: Boolean,
    preferOffline: Boolean,
    city: String,
    requestPermissions: (Array<String>) -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current

    Section(pal, "🎨 থিম ও ভাষা") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ডার্ক মোড", Modifier.weight(1f))
            Switch(checked = UiState.dark, onCheckedChange = {
                prefs.isDarkMode = it
                onChanged()
            })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("দ্বিভাষিক (Auto): প্রশ্ন যে ভাষায়, AI উত্তর সেই ভাষায়", Modifier.weight(1f), fontSize = 14.sp)
            Switch(checked = UiState.bilingual, onCheckedChange = {
                prefs.bilingual = it
                onChanged()
            })
        }
        Text(
            "বলেও বদলানো যায়: \"ডার্ক মোড চালু করো\", \"লাইট মোড দাও\"। ইংরেজি উত্তর বাংলা কণ্ঠে ভালো শোনায় না।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "💖 ব্যক্তিত্ব (AI Personality)") {
        Persona.values().forEach { p ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        prefs.personality = p
                        onChanged()
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = UiState.persona == p, onClick = {
                    prefs.personality = p
                    onChanged()
                })
                Text(p.label)
            }
        }
        Text(
            "ব্যক্তিত্ব শুধু বলার ঢং আর আবেগ বদলায়। তথ্য বানানো নিয়ম সব ব্যক্তিত্বেই এক।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "🎀 কণ্ঠ") {
        Text(
            "বাবল চালু থাকলে \"হেই কথা\" বলে ডাকো। কথা শেষ করতে বলো \"বিদায়\" বা \"থামো\"। " +
                "ফোনে বাংলা মেয়েলি কণ্ঠ না থাকলে নিচের বোতামে Google-এর বাংলা ভয়েস নামাও।",
            fontSize = 13.sp, color = pal.sub
        )
        OutlinedButton(onClick = {
            try {
                context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
            } catch (e: ActivityNotFoundException) {
                try {
                    context.startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                } catch (e2: ActivityNotFoundException) {
                    toast(context, "ভয়েস ডাউনলোডের স্ক্রিন এই ফোনে পেলাম না। Google TTS অ্যাপ আপডেট করো।")
                }
            }
        }) { Text("🎙 বাংলা ভয়েস ইনস্টল করো") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val name = voice.nextVoice()
                toast(context, name ?: "বাংলা কণ্ঠ পেলাম না। উপরের বোতামে বাংলা ভয়েস ইনস্টল করো।")
            }) { Text("পরের কণ্ঠ") }
            OutlinedButton(onClick = {
                if (!voice.bengaliReady) {
                    toast(context, "ফোনে বাংলা TTS নেই বা এখনো চালু হয়নি। ভয়েস ইনস্টল করো।")
                }
                voice.speak(Reply("আমি কথা। তোমার সাথে কথা বলতে খুব ভালো লাগে।", Emotion.AFFECTIONATE))
            }) { Text("শুনে দেখো") }
        }
        Text("পুরুষ কণ্ঠ শোনালে \"পরের কণ্ঠ\" চাপো।", fontSize = 12.sp, color = pal.sub)
    }

    Section(pal, "✅ অনুমতি ও বাবল") {
        OutlinedButton(onClick = {
            val list = mutableListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
            requestPermissions(list.toTypedArray())
        }) { Text((if (micOk) "✔ " else "") + "মাইক্রোফোন অনুমতি") }
        OutlinedButton(onClick = {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }) { Text((if (overlayOk) "✔ " else "") + "বাবলের অনুমতি") }
        OutlinedButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }) { Text((if (accessOk) "✔ " else "") + "অ্যাক্সেসিবিলিটি চালু করো") }
        OutlinedButton(onClick = {
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS))
        }) { Text((if (contactsOk) "✔ " else "") + "কনট্যাক্ট (নাম দিয়ে কল)") }
        OutlinedButton(onClick = {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE))
        }) { Text((if (callOk) "✔ " else "") + "সরাসরি কলের অনুমতি") }
        Text(
            "কলের অনুমতি না দিলে নম্বর ডায়ালারে বসে যাবে, কল বোতাম তুমি চাপবে।",
            fontSize = 12.sp, color = pal.sub
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (micOk && overlayOk) {
                    context.startForegroundService(Intent(context, VoiceService::class.java))
                } else {
                    toast(context, "আগে মাইক্রোফোন আর বাবলের অনুমতি দাও")
                }
            }) { Text("বাবল চালু") }
            OutlinedButton(onClick = {
                context.stopService(Intent(context, VoiceService::class.java))
            }) { Text("বন্ধ") }
        }
    }

    Section(pal, "🎙 ভয়েস চেনা: অনলাইন ও অফলাইন") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ইন্টারনেট ছাড়া ভয়েস চেনা (অফলাইন)", Modifier.weight(1f))
            Switch(checked = preferOffline, onCheckedChange = {
                prefs.preferOffline = it
                onChanged()
            })
        }
        OutlinedButton(onClick = {
            try {
                context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                toast(context, "ভয়েস সেটিংসের স্ক্রিন এই ফোনে পেলাম না। গুগল অ্যাপের সেটিংসে অফলাইন স্পিচ দেখো।")
            }
        }) { Text("বাংলা অফলাইন ভয়েস প্যাক ডাউনলোড") }
        Text(
            "ইন্টারনেট না থাকলে কথা নিজে থেকেই অফলাইনে চেনার চেষ্টা হয়। এর জন্য ফোনে বাংলা অফলাইন ভাষা-প্যাক লাগে: " +
                "বোতাম চেপে গুগল ভয়েসের সেটিংসে গিয়ে অফলাইন স্পিচ রিকগনিশন থেকে বাংলা ডাউনলোড করো। " +
                "বাকি সব ফোন-নিয়ন্ত্রণ আর আলাপ ইন্টারনেট ছাড়াই চলে।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "👁 AI-কে প্রসঙ্গ দেখানো") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("স্ক্রিনের লেখা ও শেখানো মেমোরি AI-কে দেখাও", Modifier.weight(1f))
            Switch(checked = screenToAi, onCheckedChange = {
                prefs.screenToAi = it
                onChanged()
            })
        }
        Text(
            "চালু করলে Gemini-কে সাহায্য করতে দুটো জিনিস যায়: (১) \"এই চ্যাটে শেষ মেসেজে কী লেখা?\" ধরনের প্রশ্নে বা \"এটা/ওটা/এখানে\" " +
                "বললে স্ক্রিনের লেখা আর অ্যাপের নাম, (২) তোমার শেখানো মেমোরি। পাসওয়ার্ডের ঘর, কার্ড-নম্বর আর ব্যাংক/পাসওয়ার্ড অ্যাপ বাদ। " +
                "স্ক্রিনে অন্যের মেসেজ থাকতে পারে, তাই দরকার না হলে বন্ধ রাখো। বন্ধ থাকলেও আগের ৬টা আলাপ আর এখনকার অ্যাপের নাম যায়; " +
                "\"স্ক্রিনে কী আছে\" বললে কিছু বাইরে যায় না।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "🔔 স্মার্ট নোটিফিকেশন পাঠক") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("নতুন নোটিফিকেশন পড়ে শোনাও", Modifier.weight(1f))
            Switch(checked = readNotifications, onCheckedChange = {
                prefs.readNotifications = it
                onChanged()
            })
        }
        OutlinedButton(onClick = {
            try {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                toast(context, "নোটিফিকেশন অ্যাক্সেসের স্ক্রিন এই ফোনে পেলাম না।")
            }
        }) { Text((if (listenerOk) "✔ " else "") + "নোটিফিকেশন অ্যাক্সেস দাও") }
        Text(
            "বাবল চালু থাকলে আর কথোপকথন না চললে শুধু তখনই পড়ে। ওটিপি, কোড, গোপন আর চলমান নোটিফিকেশন বাদ। " +
                "অন্যের সামনে হলে বন্ধ রেখো, কারণ উচ্চস্বরে পড়া হয়। এটা শুধু পড়ে, নিজে উত্তর পাঠায় না।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "🌤 আবহাওয়ার শহর") {
        var cityInput by remember(city) { mutableStateOf(city) }
        OutlinedTextField(
            value = cityInput,
            onValueChange = { cityInput = it },
            label = { Text("শহর (ইংরেজিতে ভালো, যেমন Dhaka)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            prefs.city = cityInput
            onChanged()
            toast(context, "সেভ হয়েছে")
        }) { Text("সেভ করো") }
        Text(
            "শুধু শহরের নাম Open-Meteo.com-এ যায়। তথ্য CC BY 4.0 লাইসেন্সে। ফাঁকা রাখলে কিছুই যায় না।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "🧠 Gemini API Key (ঐচ্ছিক)") {
        var key by remember { mutableStateOf(prefs.apiKey) }
        var url by remember { mutableStateOf(prefs.apiUrl) }
        var model by remember { mutableStateOf(prefs.apiModel) }
        Text(
            "Key দিলে অজানা প্রশ্ন আর ব্রাউজার পাতার সারাংশ ইন্টারনেটে ওই সার্ভারে যাবে। " +
                "Key না দিলে কোনো প্রশ্ন API-তে যায় না।",
            fontSize = 13.sp, color = pal.sub
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("API Key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            url, { url = it },
            label = { Text("Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            model, { model = it },
            label = { Text("Model") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            prefs.apiKey = key
            prefs.apiUrl = url
            prefs.apiModel = model
            toast(context, "সেভ হয়েছে")
        }) { Text("সেভ করো") }
    }
}
