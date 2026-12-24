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
import android.view.TextureView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale
import kotlin.math.abs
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

    override fun onPause() {
        // ক্যামেরা ব্যবহার না হলে ছেড়ে দেওয়া হয়
        CameraVision.stop()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        UiState.load(Prefs(this))
        refresh++
    }
}

private var companionDone = false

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
    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok ->
        if (ok) CameraVision.start(context, CameraVision.front)
        else toast(context, "ক্যামেরা চালাতে অনুমতি দিতে হবে")
        onChanged()
    }

    val micOk = remember(refresh) { granted(context, Manifest.permission.RECORD_AUDIO) }
    val hasKey = remember(refresh) { prefs.apiKey.isNotBlank() }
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

    fun onStop() {
        voice.stop()
        voice.cancelListening()
        VoiceService.instance?.interrupt()
        UiState.orb = OrbState.READY
    }

    fun onGender(g: Gender) {
        prefs.orbMode = false
        prefs.voiceGender = g
        voice.speak(
            if (g == Gender.MALE) Reply("ঠিক আছে, এখন আমি ছেলের কণ্ঠে বলছি।", Emotion.NORMAL)
            else Reply("আচ্ছা, আমি আবার মিষ্টি মেয়ে-কণ্ঠে ফিরলাম!", Emotion.HAPPY)
        )
        onChanged()
    }

    fun onCamera() {
        when {
            CameraVision.running -> CameraVision.stop()
            granted(context, Manifest.permission.CAMERA) -> CameraVision.start(context, CameraVision.front)
            else -> cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    fun onLens() {
        if (CameraVision.running) CameraVision.switchLens()
        else toast(context, "আগে LIVE CAMERA চালু করো")
    }

    fun onAnalyze(question: String) {
        val frame = CameraVision.frameBase64()
        if (frame == null) {
            toast(context, "প্রিভিউ এখনো তৈরি হয়নি, একটু অপেক্ষা করো")
            return
        }
        commands.analyzeImage(frame, question) { r ->
            voice.speak(r)
            onChanged()
        }
    }

    fun onCompanion() {
        val frame = CameraVision.frameBase64() ?: return
        commands.analyzeImage(frame, "সামনে যা দেখছো তা নিয়ে কিছু বলো", proactive = true) { r ->
            voice.speak(if (r.emotion == Emotion.SAD) r else r.copy(emotion = Emotion.AFFECTIONATE))
            onChanged()
        }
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
                            pal = pal,
                            prefs = prefs,
                            hasKey = hasKey,
                            micOk = micOk,
                            city = city,
                            onOrbTap = { onOrbTap() },
                            onStop = { onStop() },
                            onGender = { onGender(it) },
                            onCamera = { onCamera() },
                            onLens = { onLens() },
                            onAnalyze = { onAnalyze(it) },
                            onSend = { ask(it) },
                            onCompanion = { onCompanion() },
                            goTo = { tab = it },
                            onTheme = {
                                prefs.isDarkMode = !UiState.dark
                                onChanged()
                            },
                            onScreen = {
                                if (!accessOk) {
                                    toast(context, "আগে সেটিংস ট্যাবে অ্যাক্সেসিবিলিটি চালু করো")
                                } else {
                                    toast(context, "৫ সেকেন্ড পরে স্ক্রিন পড়বো। যে অ্যাপ বা ব্রাউজার পড়বে এখনই সেটা খোলো")
                                    // AI Key আর "স্ক্রিনের লেখা AI-কে পাঠাও" সুইচ দুটোই চালু থাকলে সারাংশ, নইলে স্ক্রিনের লেখা পড়ে শোনানো
                                    val analyze = prefs.apiKey.isNotBlank() && prefs.screenToAi
                                    Handler(Looper.getMainLooper()).postDelayed(
                                        {
                                            ask(
                                                if (analyze) "এই পাতায় কী লেখা আছে দেখে বলো"
                                                else "স্ক্রিন পড়ে শোনাও"
                                            )
                                        }, 5000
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
                        else -> {
                        CompanionSettings(pal, prefs, onChanged) { permissions.launch(it) }
                        SettingsTab(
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
}

// ---------------- হোম (NOVA-স্টাইল ড্যাশবোর্ড) ----------------

private fun liveClock(c: Calendar): String {
    val h = c.get(Calendar.HOUR)
    val h12 = if (h == 0) 12 else h
    val s = String.format(Locale.US, "%02d:%02d:%02d", h12, c.get(Calendar.MINUTE), c.get(Calendar.SECOND))
    return BanglaBrain.toBnDigits(s) + if (c.get(Calendar.AM_PM) == Calendar.AM) " AM" else " PM"
}

@Composable
private fun Badge(text: String, color: Color, size: Int = 10) {
    Box(
        Modifier
            .border(1.dp, color, RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, maxLines = 1)
    }
}

@Composable
private fun Pill(text: String, color: Color, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .border(1.5.dp, color, RoundedCornerShape(50))
            .background(color.copy(alpha = if (active) 0.32f else 0.10f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** জ্বলজ্বলে গোল বোতাম (STOP / MIC / SEND) */
@Composable
private fun GlowButton(label: String, glyph: String, color: Color, size: Dp, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLong)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size + 18.dp)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(color.copy(alpha = 0.55f), Color.Transparent),
                            radius = this.size.minDimension * 0.5f
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.24f), CircleShape)
                    .border(2.dp, color, CircleShape)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { click() }, onLongPress = { (long ?: click)() })
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(glyph, fontSize = (size.value * 0.4f).sp)
            }
        }
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

@Composable
private fun RailButton(glyph: String, label: String, pal: Pal, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(pal.cyan.copy(alpha = 0.16f), CircleShape)
                .border(1.dp, pal.cyan.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(glyph, fontSize = 18.sp) }
        Text(label, fontSize = 8.sp, color = pal.sub, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** ছেলে/মেয়ে অবতার: কণ্ঠের সুইচের সাথে সাথে চেহারাও বদলায়; মুখ আবেগ আর কথা বলার সাথে নড়ে */
@Composable
private fun Avatar(state: OrbState, emotion: Emotion, gender: Gender, color: Color, pal: Pal, onTap: () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    var phase by remember { mutableStateOf(0f) }
    var clock by remember { mutableStateOf(0f) }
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
            val dt = (now - last) / 1_000_000_000f
            phase = (phase + dt * speed) % 1f
            clock = (clock + dt) % 600f
            last = now
        }
    }
    val skin = Color(0xFFFFDCC2)
    val ink = Color(0xFF2B2B2B)
    val lip = Color(0xFF9A2E43)
    Canvas(
        Modifier
            .size(190.dp)
            .pointerInput(Unit) { detectTapGestures { tap() } }
    ) {
        val c = center
        val r = size.minDimension * 0.27f
        val female = gender == Gender.FEMALE
        val hair = if (female) Color(0xFF7B2CBF) else Color(0xFF263238)

        drawCircle(
            brush = Brush.radialGradient(
                listOf(color.copy(alpha = 0.35f), Color.Transparent), center = c, radius = r * 3.2f
            ),
            radius = r * 3.2f, center = c
        )
        for (i in 0 until 3) {
            val q = (phase + i / 3f) % 1f
            drawCircle(
                color = color.copy(alpha = (1f - q) * 0.5f),
                radius = r * (1.5f + q * 1.1f),
                center = c,
                style = Stroke(width = 2.dp.toPx())
            )
        }
        // লম্বা চুল (মেয়ে) পিছনে
        if (female) {
            drawOval(hair, Offset(c.x - r * 1.2f, c.y - r * 1.15f), Size(r * 2.4f, r * 3.1f))
        }
        // জামা আর গলা
        drawRoundRect(
            color.copy(alpha = 0.9f), Offset(c.x - r * 1.15f, c.y + r * 1.2f), Size(r * 2.3f, r * 1.1f),
            CornerRadius(r * 0.5f, r * 0.5f)
        )
        drawRoundRect(skin, Offset(c.x - r * 0.28f, c.y + r * 0.8f), Size(r * 0.56f, r * 0.6f), CornerRadius(r * 0.2f, r * 0.2f))
        // মুখ
        drawOval(skin, Offset(c.x - r * 0.92f, c.y - r), Size(r * 1.84f, r * 2.05f))
        // সামনের চুল
        if (female) {
            drawArc(hair, 180f, 180f, true, Offset(c.x - r * 0.98f, c.y - r * 1.08f), Size(r * 1.96f, r * 1.45f))
            drawArc(hair, 90f, 90f, true, Offset(c.x - r * 0.98f, c.y - r * 0.55f), Size(r * 0.55f, r * 1.3f))
            drawArc(hair, 0f, 90f, true, Offset(c.x + r * 0.43f, c.y - r * 0.55f), Size(r * 0.55f, r * 1.3f))
        } else {
            drawArc(hair, 180f, 180f, true, Offset(c.x - r * 0.95f, c.y - r * 1.1f), Size(r * 1.9f, r * 1.05f))
            drawRoundRect(hair, Offset(c.x - r * 0.95f, c.y - r * 0.62f), Size(r * 0.22f, r * 0.45f), CornerRadius(r * 0.1f, r * 0.1f))
            drawRoundRect(hair, Offset(c.x + r * 0.73f, c.y - r * 0.62f), Size(r * 0.22f, r * 0.45f), CornerRadius(r * 0.1f, r * 0.1f))
        }
        // গাল
        val blush = if (female || emotion == Emotion.AFFECTIONATE) 0.38f else 0.14f
        drawCircle(pal.pink.copy(alpha = blush), r * 0.15f, Offset(c.x - r * 0.55f, c.y + r * 0.3f))
        drawCircle(pal.pink.copy(alpha = blush), r * 0.15f, Offset(c.x + r * 0.55f, c.y + r * 0.3f))
        // চোখ (ঝিমুনি)
        val blink = (clock % 4f) < 0.14f
        val eyeH = when {
            blink -> r * 0.04f
            emotion == Emotion.SAD -> r * 0.13f
            else -> r * 0.18f
        }
        val ey = c.y - r * 0.05f
        for (side in listOf(-1f, 1f)) {
            val ex = c.x + side * r * 0.4f
            drawOval(ink, Offset(ex - r * 0.09f, ey - eyeH / 2f), Size(r * 0.18f, eyeH))
            // ভুরু: রাগে ভেতরের মাথা নিচে, মন খারাপে ভেতরের মাথা উপরে
            val slant = when (emotion) {
                Emotion.ANGRY -> r * 0.1f
                Emotion.SAD -> -r * 0.1f
                else -> 0f
            }
            val browY = ey - r * 0.33f
            val leftY = if (side < 0) browY - slant else browY + slant
            val rightY = if (side < 0) browY + slant else browY - slant
            drawLine(
                ink, Offset(ex - r * 0.16f, leftY), Offset(ex + r * 0.16f, rightY),
                strokeWidth = r * 0.05f, cap = StrokeCap.Round
            )
        }
        // মুখ
        val my = c.y + r * 0.48f
        val lineW = r * 0.07f
        when {
            state == OrbState.SPEAKING -> {
                val open = 0.3f + 0.7f * abs(sin(clock * 9f))
                drawOval(lip, Offset(c.x - r * 0.2f, my - r * 0.14f * open), Size(r * 0.4f, r * 0.3f * open))
            }
            emotion == Emotion.HAPPY || emotion == Emotion.AFFECTIONATE ->
                drawArc(lip, 10f, 160f, false, Offset(c.x - r * 0.3f, my - r * 0.22f), Size(r * 0.6f, r * 0.4f),
                    style = Stroke(width = lineW, cap = StrokeCap.Round))
            emotion == Emotion.SAD || emotion == Emotion.ANGRY ->
                drawArc(lip, 200f, 140f, false, Offset(c.x - r * 0.22f, my - r * 0.02f), Size(r * 0.44f, r * 0.3f),
                    style = Stroke(width = lineW, cap = StrokeCap.Round))
            else ->
                drawArc(lip, 20f, 140f, false, Offset(c.x - r * 0.2f, my - r * 0.14f), Size(r * 0.4f, r * 0.26f),
                    style = Stroke(width = lineW, cap = StrokeCap.Round))
        }
        // ভাবছে: মাথার উপরে তিনটে বিন্দু
        if (state == OrbState.THINKING) {
            for (i in 0 until 3) {
                val a = (0.3f + 0.7f * abs(sin(clock * 4f - i * 0.8f)))
                drawCircle(color.copy(alpha = a), r * 0.09f, Offset(c.x + (i - 1) * r * 0.3f, c.y - r * 1.45f))
            }
        }
        // শুনছে: দুই পাশে হেডসেটের মতো বাঁক
        if (state == OrbState.LISTENING) {
            drawArc(color.copy(alpha = 0.8f), 120f, 120f, false, Offset(c.x - r * 1.12f, c.y - r * 0.4f), Size(r * 0.5f, r * 1.0f),
                style = Stroke(width = r * 0.07f, cap = StrokeCap.Round))
            drawArc(color.copy(alpha = 0.8f), 300f, 120f, false, Offset(c.x + r * 0.62f, c.y - r * 0.4f), Size(r * 0.5f, r * 1.0f),
                style = Stroke(width = r * 0.07f, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun GenderPill(gender: Gender, pal: Pal, onPick: (Gender) -> Unit, orb: Boolean = false, onOrb: (() -> Unit)? = null) {
    Row(
        Modifier
            .border(1.5.dp, pal.cyan, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
    ) {
        if (onOrb != null) {
            Box(
                Modifier
                    .background(if (orb) pal.cyan.copy(alpha = 0.35f) else Color.Transparent)
                    .clickable(onClick = onOrb)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) { Text("🔮 Orb", fontSize = 13.sp, color = pal.text) }
        }
        for ((g, text) in listOf(Gender.FEMALE to "👧 মেয়ে", Gender.MALE to "👦 ছেলে")) {
            val on = !orb && gender == g
            Box(
                Modifier
                    .background(if (on) pal.cyan.copy(alpha = 0.35f) else Color.Transparent)
                    .clickable { onPick(g) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(text, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = pal.text)
            }
        }
    }
}

@Composable
private fun MoodBadge(emotion: Emotion, color: Color) {
    val t = rememberInfiniteTransition()
    val pulse by t.animateFloat(
        initialValue = 0.94f, targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse)
    )
    val glow by t.animateFloat(
        initialValue = 0.12f, targetValue = 0.34f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse)
    )
    Column(
        Modifier
            .scale(pulse)
            .border(1.5.dp, color, RoundedCornerShape(18.dp))
            .background(color.copy(alpha = glow), RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emotion.emoji, fontSize = 26.sp)
        Text(
            BanglaBrain.moodLabel(emotion),
            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TranscriptPanel(pal: Pal) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("LIVE TRANSCRIPT", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.sub, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                val offline = UiState.modelBadge == "OFFLINE"
                Badge(UiState.modelBadge, if (offline) Color(0xFFFFA726) else pal.cyan, 10)
            }
            val scroll = rememberScrollState()
            val lines = UiState.transcript
            LaunchedEffect(lines.size, UiState.reply) { scroll.animateScrollTo(scroll.maxValue) }
            Column(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .height(120.dp)
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (lines.isEmpty()) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = pal.pink, fontWeight = FontWeight.Bold)) { append("কথা AI  ") }
                            append(UiState.reply)
                        },
                        fontSize = 14.sp
                    )
                } else {
                    lines.forEach { line ->
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = if (line.you) pal.cyan else pal.pink, fontWeight = FontWeight.Bold)) {
                                    append(if (line.you) "YOU  " else "কথা AI  ")
                                }
                                append(line.text)
                            },
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPanel(pal: Pal, onAnalyze: () -> Unit) {
    DisposableEffect(Unit) { onDispose { CameraVision.detach() } }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .height(240.dp)
                        .aspectRatio(CameraVision.aspect.coerceIn(0.4f, 2.5f))
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx -> TextureView(ctx).also { CameraVision.attach(it) } },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (CameraVision.note.isNotBlank()) Text(CameraVision.note, fontSize = 12.sp, color = pal.sub)
            Button(onClick = onAnalyze, modifier = Modifier.fillMaxWidth()) { Text("🔍 এই দৃশ্য বিশ্লেষণ করো") }
            Text(
                "প্রিভিউ ফোনের ভেতরেই থাকে। বোতাম চাপলে শুধু একটা ছোট ছবি Gemini-কে যায় (AI Key লাগে)। উপরের বক্সে প্রশ্ন লিখে দিলে সেটাই জিজ্ঞেস করা হবে।",
                fontSize = 10.sp, color = pal.sub
            )
        }
    }
}

@Composable
private fun TasksDialog(pal: Pal, prefs: Prefs, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val tasks = UiState.tasks
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("📝 আজকের কাজ") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (tasks.isEmpty()) Text("এখনো কোনো কাজ নেই। নিচে লিখে যোগ করো, অথবা বলো: টাস্ক যোগ করো বাজার করা।", fontSize = 13.sp)
                tasks.forEachIndexed { i, t ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !t.done) { prefs.completeTaskAt(i + 1) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (t.done) "☑" else "☐", fontSize = 20.sp, color = if (t.done) pal.cyan else pal.sub)
                        Text(
                            "  ${t.text}", Modifier.weight(1f), fontSize = 15.sp,
                            textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (t.done) pal.sub else pal.text
                        )
                    }
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("নতুন কাজ") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (prefs.addTask(text)) text = ""
                    }) { Text("যোগ করো") }
                    OutlinedButton(onClick = { prefs.clearTasks(true) }) { Text("শেষগুলো মুছো") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("বন্ধ") } }
    )
}

@Composable
private fun ChatDialog(pal: Pal, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("💬 কথোপকথন") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (UiState.transcript.isEmpty()) Text("এখনো কোনো কথা হয়নি। এই তালিকা শুধু ফোনের মেমোরিতে থাকে, অ্যাপ বন্ধ করলে মুছে যায়।", fontSize = 13.sp)
                UiState.transcript.forEach { line ->
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = if (line.you) pal.cyan else pal.pink, fontWeight = FontWeight.Bold)) {
                                append(if (line.you) "YOU  " else "কথা AI  ")
                            }
                            append(line.text)
                        },
                        fontSize = 14.sp
                    )
                }
            }
        },
        dismissButton = { TextButton(onClick = { UiState.clearTranscript() }) { Text("মুছে ফেলো") } },
        confirmButton = { TextButton(onClick = onClose) { Text("বন্ধ") } }
    )
}

@Composable
private fun SoulDialog(pal: Pal, prefs: Prefs, onPickGender: (Gender) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("💗 SOUL: ব্যক্তিত্ব ও মেজাজ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "এখনকার মুড: ${UiState.emotion.emoji} ${BanglaBrain.moodLabel(UiState.emotion)}",
                    fontWeight = FontWeight.Bold, color = pal.pink
                )
                Persona.values().forEach { p ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { prefs.personality = p },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = UiState.persona == p, onClick = { prefs.personality = p })
                        Text(p.label)
                    }
                }
                Text("কণ্ঠ", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                GenderPill(UiState.gender, pal, onPickGender)
                Text(
                    "ডিফল্ট মেয়ে-কণ্ঠ। ছেলের আসল কণ্ঠ আছে কি না নির্ভর করে গুগল টিটিএস-এ বাংলা ভয়েস ডাউনলোড আছে কি না তার উপর।",
                    fontSize = 11.sp, color = pal.sub
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("ঠিক আছে") } }
    )
}

@Composable
private fun HomeTab(
    pal: Pal,
    prefs: Prefs,
    hasKey: Boolean,
    micOk: Boolean,
    city: String,
    onOrbTap: () -> Unit,
    onStop: () -> Unit,
    onSend: (String) -> Unit,
    goTo: (Int) -> Unit,
    onTheme: () -> Unit,
    onScreen: () -> Unit,
    onLanguage: () -> Unit,
    onAskMic: () -> Unit,
    onGender: (Gender) -> Unit,
    onCamera: () -> Unit,
    onLens: () -> Unit,
    onAnalyze: (String) -> Unit,
    onCompanion: () -> Unit
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    var status by remember { mutableStateOf(PhoneTools.status(context)) }
    var weather by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var headlines by remember { mutableStateOf<List<String>>(emptyList()) }
    var headlinesNote by remember { mutableStateOf("লোড হচ্ছে…") }
    var showChat by remember { mutableStateOf(false) }
    var showSoul by remember { mutableStateOf(false) }
    var showTasks by remember { mutableStateOf(false) }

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
    LaunchedEffect(Unit) {
        while (true) {
            if (!PhoneTools.isOnline(context)) {
                headlines = emptyList()
                headlinesNote = "ইন্টারনেট নেই"
                delay(60_000L)
            } else {
                val list = withContext(Dispatchers.IO) { PhoneTools.fetchHeadlines(3) }
                headlines = list
                headlinesNote = if (list.isEmpty()) "শিরোনাম আনতে পারিনি" else ""
                delay(if (list.isEmpty()) 60_000L else 15 * 60_000L)
            }
        }
    }

    var deviceTemp by remember { mutableStateOf(PhoneTools.deviceTemp(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            deviceTemp = PhoneTools.deviceTemp(context)
        }
    }
    val runComment by rememberUpdatedState(onCompanion)
    // ক্যামেরা প্রতিবার চালু হলে একবারই (ট্যাব বদলালে আবার নয়)
    LaunchedEffect(CameraVision.running) {
        if (!CameraVision.running) companionDone = false
        else if (!companionDone && prefs.cameraComment) {
            delay(3500)
            companionDone = true
            runComment()
        }
    }

    val color = orbColor(UiState.emotion, pal)
    val statusText = when (UiState.orb) {
        OrbState.READY -> "READY"
        OrbState.LISTENING -> "LISTENING"
        OrbState.THINKING -> "THINKING"
        OrbState.SPEAKING -> "SPEAKING"
    }

    // ---- হেডার: ঘড়ি, তারিখ, ব্যাজ, থিম ----
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(BanglaBrain.greetingFor(now.get(Calendar.HOUR_OF_DAY)), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = pal.pink)
            Text(liveClock(now), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = pal.cyan, maxLines = 1)
            Text(BanglaBrain.dateLine(now), fontSize = 12.sp, color = pal.sub, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge(statusText, if (UiState.orb == OrbState.READY) Color(0xFF00E676) else color)
                Badge(if (hasKey) "PRO" else "BASIC", if (hasKey) Color(0xFFFFD740) else pal.sub)
                if (UiState.autoPilot) Badge("PILOT", pal.cyan)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (status.percent < 0) "🔋 --" else "🔋 ${BanglaBrain.toBnDigits(status.percent.toString())}%" + if (status.charging) "⚡" else "",
                    fontSize = 11.sp, color = pal.sub
                )
                TextButton(onClick = onTheme, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                    Text(if (UiState.dark) "☀️ Light" else "🌙 Dark", fontSize = 12.sp)
                }
            }
        }
    }

    // ---- ভিশন ও স্ক্রিন বার ----
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill("📷 LIVE CAMERA", pal.pink, CameraVision.running, Modifier.weight(1.15f), onCamera)
        Pill(if (CameraVision.front) "🔄 FRONT" else "🔄 BACK", pal.cyan, false, Modifier.weight(0.85f), onLens)
        Pill("🖥️ SHARE SCREEN", Color(0xFF7C4DFF), false, Modifier.weight(1.15f), onScreen)
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill(if (UiState.orbMode) "🔮 Orb Mode" else "🧑 Avatar Mode", pal.cyan, true, Modifier.weight(1f)) {
            prefs.orbMode = !UiState.orbMode
        }
        Pill("✈️ AUTO PILOT", pal.pink, UiState.autoPilot, Modifier.weight(1f)) {
            prefs.autoPilot = !UiState.autoPilot
            toast(context, if (UiState.autoPilot) "অটো পাইলট চালু (বাবল আর নোটিফিকেশন অ্যাক্সেস লাগবে)" else "অটো পাইলট বন্ধ")
        }
    }

    if (CameraVision.running || CameraVision.note.isNotBlank()) {
        if (CameraVision.running) CameraPanel(pal) { onAnalyze(input.trim()) }
        else Text(CameraVision.note, fontSize = 12.sp, color = pal.sub)
    }

    // ---- লাইভ ট্রান্সক্রিপ্ট ----
    TranscriptPanel(pal)

    if (UiState.research.isNotEmpty()) ResearchPanel(pal, prefs)

    // ---- অবতার, ছেলে/মেয়ে সুইচ, মুড, বাঁ-পাশের রেল ----
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .background(pal.card.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
                .border(1.dp, pal.cyan.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            RailButton("🧠", "MEMORY", pal) { goTo(1) }
            RailButton("💬", "CHAT", pal) { showChat = true }
            RailButton("💗", "SOUL", pal) { showSoul = true }
            RailButton("⚙️", "SETTINGS", pal) { goTo(3) }
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            GenderPill(
                UiState.gender, pal,
                onPick = onGender,
                orb = UiState.orbMode,
                onOrb = { prefs.orbMode = true }
            )
            if (UiState.orbMode) Orb(UiState.orb, color, onOrbTap)
            else Avatar(UiState.orb, UiState.emotion, UiState.gender, color, pal, onOrbTap)
            Text(UiState.orb.label, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center)
            if (UiState.gender == Gender.MALE && UiState.maleVoiceReal == false) {
                Text("(আলাদা ছেলের কণ্ঠ নেই, গলা ভারী করা)", fontSize = 9.sp, color = pal.sub, textAlign = TextAlign.Center)
            }
        }
        Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MoodBadge(UiState.emotion, color)
            Text(UiState.persona.label, fontSize = 9.sp, color = pal.sub, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
    }

    if (!micOk) {
        Button(onClick = onAskMic, modifier = Modifier.fillMaxWidth()) { Text("🎤 মাইক্রোফোনের অনুমতি দাও") }
    }

    // ---- লেখার ঘর আর নিচের কন্ট্রোল বার ----
    OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        placeholder = { Text("কথাকে কিছু বলুন...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        GlowButton("STOP", "⏹", Color(0xFFFF3B3B), 56.dp, onLong = {
            onStop()
            onSend("টার্মিনেট")
        }, onClick = onStop)
        GlowButton(
            if (UiState.orb == OrbState.LISTENING) "LISTENING" else "SPEAK",
            "🎤", if (UiState.orb == OrbState.LISTENING) Color(0xFF00E676) else pal.pink, 76.dp, onClick = onOrbTap
        )
        GlowButton("SCAN", "🔍", Color(0xFF7C4DFF), 56.dp) {
            if (CameraVision.running) onAnalyze(input.trim()) else onCamera()
        }
        GlowButton("SEND", "➤", pal.cyan, 56.dp) {
            if (input.isNotBlank()) {
                onSend(input)
                input = ""
            }
        }
    }

    Text("STOP চেপে ধরলে ফোন লক হবে", fontSize = 9.sp, color = pal.sub)

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusCard(
            pal, "🌤 WEATHER / TEMP",
            weather.ifEmpty { if (city.isBlank()) "সেটিংসে শহর দাও" else "লোড হচ্ছে…" },
            deviceTemp?.let { "ডিভাইস: ${BanglaBrain.toBnDigits(String.format(Locale.US, "%.0f", it))}° সে." } ?: "ডিভাইস তাপমাত্রা নেই",
            Modifier.weight(1f)
        )
        StatusCard(
            pal, "💗 ACTIVE MOOD",
            "${UiState.emotion.emoji} ${BanglaBrain.moodLabel(UiState.emotion)}",
            UiState.persona.label,
            Modifier.weight(1f)
        )
    }

    // ---- আজকের শিরোনাম আর আজকের কাজ ----
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            Modifier
                .weight(1f)
                .clickable { onSend("আজকের শিরোনাম বলো") },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("📰 TODAY HEADLINES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.cyan)
                if (headlines.isNotEmpty()) {
                    headlines.forEach { Text("• $it", fontSize = 12.sp, maxLines = 3) }
                } else {
                    Text(headlinesNote, fontSize = 12.sp, color = pal.sub)
                    Text("🕒 ${BanglaBrain.clockText(now)}", fontSize = 12.sp)
                    Text(BanglaBrain.dateLine(now), fontSize = 11.sp, color = pal.sub)
                }
                Text("চাপলে পড়ে শোনাবো", fontSize = 9.sp, color = pal.sub)
            }
        }
        Card(
            Modifier
                .weight(1f)
                .clickable { showTasks = true },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📝 TODAY TASKS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.pink, modifier = Modifier.weight(1f))
                    Text("＋", fontSize = 18.sp, color = pal.pink)
                }
                val tasks = UiState.tasks
                if (tasks.isEmpty()) {
                    Text("কোনো কাজ নেই। বলো: টাস্ক যোগ করো…", fontSize = 12.sp, color = pal.sub)
                } else {
                    tasks.take(4).forEach {
                        Text(
                            (if (it.done) "☑ " else "☐ ") + it.text, fontSize = 12.sp, maxLines = 2,
                            textDecoration = if (it.done) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (it.done) pal.sub else pal.text
                        )
                    }
                    if (tasks.size > 4) Text("আরও ${BanglaBrain.toBnDigits((tasks.size - 4).toString())}টা…", fontSize = 10.sp, color = pal.sub)
                }
            }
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
        TextButton(onClick = onLanguage) { Text("🌐 উত্তরের ভাষা: " + if (UiState.bilingual) "Auto (বাংলা/ইংরেজি)" else "বাংলা") }
    }

    if (showChat) ChatDialog(pal) { showChat = false }
    if (showSoul) SoulDialog(pal, prefs, onGender) { showSoul = false }
    if (showTasks) TasksDialog(pal, prefs) { showTasks = false }
}

@Composable
private fun StatusCard(pal: Pal, title: String, main: String, sub: String, modifier: Modifier) {
    Card(
        modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.cyan)
            Text(main, fontSize = 13.sp)
            Text(sub, fontSize = 11.sp, color = pal.sub)
        }
    }
}

@Composable
private fun ResearchPanel(pal: Pal, prefs: Prefs) {
    val context = LocalContext.current
    Section(pal, "🔎 DEEP RESEARCH RESULTS") {
        Text(UiState.researchTitle, fontSize = 13.sp, color = pal.cyan)
        if (UiState.researchSummary.isNotBlank()) Text(UiState.researchSummary, fontSize = 13.sp)
        UiState.research.forEach { item ->
            Text(
                "↗ ${item.title}",
                fontSize = 13.sp,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (item.url.startsWith("https://")) {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                            } catch (e: ActivityNotFoundException) {
                                toast(context, "ব্রাউজার পেলাম না")
                            }
                        }
                    }
                    .padding(vertical = 4.dp)
            )
        }
        Row {
            TextButton(onClick = {
                val body = UiState.researchSummary.ifBlank { UiState.research.take(3).joinToString("; ") { it.title } }
                val ok = prefs.addNote("রিসার্চ", "${UiState.researchTitle}: $body")
                toast(context, if (ok) "নোটে সেভ হলো" else "আগেই সেভ করা আছে")
            }) { Text("📝 নোটে সেভ") }
            TextButton(onClick = { UiState.clearResearch() }) { Text("✕ বন্ধ") }
        }
    }
}

@Composable
private fun CompanionSettings(pal: Pal, prefs: Prefs, onChanged: () -> Unit, request: (Array<String>) -> Unit) {
    var presence by remember { mutableStateOf(prefs.presenceMode) }
    var camera by remember { mutableStateOf(prefs.cameraComment) }
    var home by remember { mutableStateOf(prefs.smartHomeUrl) }
    val context = LocalContext.current
    Section(pal, "✈️ কম্প্যানিয়ন ও অটো পাইলট") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("অটো পাইলট: কল, নোটিফিকেশন, সময়ের কাজ", Modifier.weight(1f), fontSize = 14.sp)
            Switch(checked = UiState.autoPilot, onCheckedChange = { prefs.autoPilot = it; onChanged() })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("অনেকক্ষণ কথা না হলে খোঁজ নাও (বাবল লাগে)", Modifier.weight(1f), fontSize = 14.sp)
            Switch(checked = presence, onCheckedChange = { presence = it; prefs.presenceMode = it })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ক্যামেরা চালু হলে দেখে মন্তব্য করো (ছবি Gemini-তে যায়)", Modifier.weight(1f), fontSize = 14.sp)
            Switch(checked = camera, onCheckedChange = { camera = it; prefs.cameraComment = it })
        }
        TextButton(onClick = { request(arrayOf(Manifest.permission.ANSWER_PHONE_CALLS)) }) { Text("📞 কল ধরা/কাটার অনুমতি দাও") }
        OutlinedTextField(
            home, { home = it },
            label = { Text("স্মার্ট হোম ওয়েবহুক (https)") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Text("{device} = light, room_light, all_lights, fan; {state} = on, off", fontSize = 11.sp, color = pal.sub)
        Button(onClick = { prefs.smartHomeUrl = home; toast(context, "সেভ হয়েছে") }) { Text("ওয়েবহুক সেভ করো") }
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
            Text("স্ক্রিনের লেখা, মেমোরি ও নোট AI-কে দেখাও", Modifier.weight(1f))
            Switch(checked = screenToAi, onCheckedChange = {
                prefs.screenToAi = it
                onChanged()
            })
        }
        Text(
            "চালু করলে প্রতিটা AI প্রশ্নের সাথে যায়: সামনের অ্যাপের স্ক্রিনের লেখা, তোমার শেখানো মেমোরি, আর সাম্প্রতিক নোট ও কাজ। পাসওয়ার্ডের ঘর, কার্ড-নম্বর আর ব্যাংক/পাসওয়ার্ড অ্যাপ বাদ। " +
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
