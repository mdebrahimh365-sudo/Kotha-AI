package com.example.kothaai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.LocalContentColor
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
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow

class MainActivity : ComponentActivity() {

    private var refresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        // আপডেট ধরার কাজটা অন্য কিছু লেখার আগে; এটা কোনো সেটিং বদলায় না
        runCatching { prefs.recordLaunch(PackageInfoCompat.getLongVersionCode(packageManager.getPackageInfo(packageName, 0))) }
        UiState.load(prefs)
        if (savedInstanceState == null) takeShared(intent)
        setContent {
            val pal = Pal(UiState.dark, UiState.gamingMode, UiState.darkTheme)
            MaterialTheme(colorScheme = scheme(pal)) {
                KothaApp(pal, refresh) { refresh++ }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeShared(intent)
    }

    private fun takeShared(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            readerText = intent.getStringExtra(Intent.EXTRA_TEXT)
        }
    }

    override fun onPause() {
        // ক্যামেরা ব্যবহার না হলে ছেড়ে দেওয়া হয়
        CameraVision.stop()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        val prefs = Prefs(this)
        rememberServices(prefs)
        UiState.load(prefs)
        refresh++
    }
}

// ---------------- রং ও থিম ----------------

private class Pal(val dark: Boolean, val gaming: Boolean = false, theme: String = "DARK") {
    private val colors: List<Long> = when {
        gaming -> listOf(0xFF050A18, 0xFF10103A, 0xFF101A2D, 0xFFFF2E93, 0xFF00A8C0)
        !dark -> listOf(0xFFFFD6EC, 0xFFE5DBFF, 0xFFFFFFFF, 0xFFFF2E93, 0xFF00A8C0)
        theme == "GOLD" -> listOf(0xFF120E05, 0xFF241A08, 0xFF2A2010, 0xFFB8860B, 0xFFFFD766)
        theme == "EMERALD" -> listOf(0xFF03130D, 0xFF072A1C, 0xFF0D2A1F, 0xFF00995F, 0xFF4DFFC3)
        theme == "AMETHYST" -> listOf(0xFF120A1F, 0xFF25123D, 0xFF271840, 0xFF9B4DFF, 0xFFD3A6FF)
        else -> listOf(0xFF0A0A0F, 0xFF161224, 0xFF1B1B24, 0xFFFF2E93, 0xFF00E5FF)
    }
    val bgTop = Color(colors[0])
    val bgBottom = Color(colors[1])
    val card = Color(colors[2])
    val text = if (dark || gaming) Color.White else Color(0xFF1E1E2A)
    val sub = text.copy(alpha = 0.82f)
    val pink = Color(colors[3])
    val cyan = Color(colors[4])
}

private fun scheme(p: Pal) = if (p.dark || p.gaming) {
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
    Emotion.PLAYFUL -> Color(0xFFFF6EC7)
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

/** যা চালু দেখা যাচ্ছে তা মনে রাখে, যাতে আপডেটের পর ফোন থামালে বোঝা যায়। ব্যবহারকারীর কোনো সুইচ বদলায় না */
private fun Context.rememberServices(prefs: Prefs) {
    if (accessibilityOn(this)) prefs.wantAccessibility = true
    if (notificationListenerOn(this)) prefs.wantNotificationAccess = true
    if (VoiceService.instance != null) prefs.wantBubble = true
    else if (!prefs.updateNotice) prefs.wantBubble = false
}

/** আপডেটের পর ফোন কোনো সার্ভিস থামিয়ে দিলে এক চাপে আবার চালু করার ব্যানার */
@Composable
private fun ServiceBanner(pal: Pal, prefs: Prefs, refresh: Int, accessOk: Boolean, listenerOk: Boolean, micOk: Boolean, overlayOk: Boolean, onChanged: () -> Unit) {
    val context = LocalContext.current
    var bubbleStarted by remember { mutableStateOf(false) }
    var hidden by remember { mutableIntStateOf(0) }
    val updated = remember(refresh, hidden) { prefs.updateNotice }
    val needAccess = remember(refresh, hidden, accessOk) { !accessOk && prefs.wantAccessibility }
    val needListener = remember(refresh, hidden, listenerOk) { !listenerOk && prefs.wantNotificationAccess }
    val needBubble = remember(refresh, hidden, bubbleStarted) {
        updated && !bubbleStarted && VoiceService.instance == null && prefs.wantBubble
    }
    if (!needAccess && !needListener && !needBubble) {
        if (updated) LaunchedEffect(Unit) { prefs.updateNotice = false }
        return
    }

    fun openSettings(action: String) {
        try {
            context.startActivity(Intent(action))
        } catch (e: Exception) {
            toast(context, "এই স্ক্রিনটা খোলা গেল না। ফোনের সেটিংস থেকে চালু করো।")
        }
    }

    Section(pal, if (updated) "⚠ আপডেটের পর সার্ভিসটি আবার চালু করুন" else "⚠ একটি সার্ভিস বন্ধ আছে") {
        Text("তোমার সেটিংস আগের মতোই আছে, শুধু ফোন নিচের সার্ভিস থামিয়ে রেখেছে।", fontSize = 13.sp, color = pal.sub)
        if (needAccess) {
            Button(onClick = { openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) }, modifier = Modifier.fillMaxWidth()) {
                Text("অ্যাক্সেসিবিলিটি চালু করো")
            }
        }
        if (needListener) {
            Button(onClick = { openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }, modifier = Modifier.fillMaxWidth()) {
                Text("নোটিফিকেশন অ্যাক্সেস চালু করো")
            }
        }
        if (needBubble) {
            Button(onClick = {
                if (micOk && overlayOk) {
                    context.startForegroundService(Intent(context, VoiceService::class.java))
                    bubbleStarted = true
                } else {
                    toast(context, "আগে সেটিংস ট্যাবে মাইক্রোফোন আর বাবলের অনুমতি দাও")
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("বাবল চালু করো") }
        }
        if (needAccess || needListener) {
            Text(
                "সুইচ ঝাপসা বা আটকানো দেখালে: অ্যাপ ইনফো → ⋮ → \"Allow restricted settings\" চাপো।",
                fontSize = 12.sp, color = pal.sub
            )
            OutlinedButton(onClick = {
                try {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                } catch (e: Exception) {
                    toast(context, "অ্যাপ ইনফো খোলা গেল না।")
                }
            }) { Text("অ্যাপ ইনফো খোলো") }
        }
        TextButton(onClick = {
            if (needAccess) prefs.wantAccessibility = false
            if (needListener) prefs.wantNotificationAccess = false
            if (needBubble) prefs.wantBubble = false
            prefs.updateNotice = false
            hidden++
            onChanged()
        }) { Text("এগুলো আর লাগবে না") }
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
private fun Orb(state: OrbState, color: Color, onTap: () -> Unit, boxSize: Dp = 260.dp) {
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
            .size(boxSize)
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
    var studioOpen by rememberSaveable { mutableStateOf(false) }
    var builderOpen by rememberSaveable { mutableStateOf(false) }
    val studioChat = remember { ChatSession("AI").also { it.store = prefs } }
    val gameChat = remember { ChatSession("GAME").also { it.store = prefs } }
    studioChat.openOther = { if (!gameChat.busy) { gameChat.open(it); studioOpen = false; builderOpen = true } }
    gameChat.openOther = { if (!studioChat.busy) { studioChat.open(it); builderOpen = false; studioOpen = true } }
    val chatScope = rememberCoroutineScope()
    LaunchedEffect(UiState.openStudio) {
        if (UiState.openStudio) {
            tab = 0
            builderOpen = false
            studioOpen = true
            UiState.openStudio = false
        }
    }

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onChanged() }

    // SCAN: ক্যামেরা বন্ধ থাকলে চালিয়ে একটা ছবি নিয়ে আবার বন্ধ করে দেওয়া হয়
    var pendingScan by remember { mutableStateOf(false) }
    var scanRequest by remember { mutableIntStateOf(0) }
    var stopAfterScan by remember { mutableStateOf(false) }

    // অনুমতি বা ডেটা বদলালে refresh বাড়ে, তখন সব নতুন করে পড়া হয়
    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok ->
        if (ok) {
            CameraVision.start(context, CameraVision.front)
            if (pendingScan) {
                stopAfterScan = true
                scanRequest += 1
            }
        } else {
            toast(context, "ক্যামেরা চালাতে অনুমতি দিতে হবে")
        }
        pendingScan = false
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
    val writeOk = remember(refresh) { Settings.System.canWrite(context) }
    val dndOk = remember(refresh) { PhoneTools.dndAllowed(context) }

    // অ্যাপ খুললে বাকি রিমাইন্ডারগুলো আবার অ্যালার্মে বসানো হয় (ফোন রিস্টার্ট বা অ্যাপ বন্ধের পরেও কাজ করবে)
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            prefs.reminders().forEach { PhoneTools.scheduleReminder(context, it) }
        }
    }

    fun ask(text: String) = commands.handle(text) { r ->
        voice.speak(r)
        onChanged()
        if (BanglaBrain.has(text, "গেম", "game")) HtmlApps.extract(r.text)?.let { studioSeed = it }
    }
    LaunchedEffect(gameEvent) {
        val (type, score) = gameEvent ?: return@LaunchedEffect
        gameEvent = null
        prefs.recordUse()
        prefs.awardXp(if (type == "win") 10 else 5)
        if (type == "win") prefs.gameWinStreak = prefs.gameWinStreak + 1
        val line = CompanionStyle.celebrate(prefs.personality, prefs.voiceGender, type, BanglaBrain.toBnDigits(score.toString()))
        toast(context, line)
        voice.speak(Reply(line, Emotion.HAPPY))
        onChanged()
    }
    LaunchedEffect(studioSeed) {
        val seed = studioSeed ?: return@LaunchedEffect
        if (gameChat.lastHtml != seed) {
            gameChat.lastHtml = seed
            gameChat.say(false, "গেম তৈরি! খেলে দেখো, আর কী বদলাতে চাও বলো।", html = seed)
        }
        studioOpen = false
        builderOpen = true
        studioSeed = null
    }

    UpdateChecker()
    readerText?.let { initial ->
        ReaderDialog(initial, onClose = { readerText = null }) { words ->
            readerText = null
            ask(words)
        }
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
                UiState.reply = "${message} যেমন বলো: সময় কত।"
            }
        )
    }

    fun onStop() {
        voice.stop()
        voice.cancelListening()
        Commands.stopAll()
        VoiceService.instance?.interrupt()
        UiState.orb = OrbState.READY
    }

    fun onGender(g: Gender) {
        prefs.voiceGender = g
        voice.speak(
            if (g == Gender.MALE) Reply("ঠিক আছে, এখন আমি ছেলের কণ্ঠে বলছি।", Emotion.NORMAL)
            else Reply("আচ্ছা, আমি আবার মিষ্টি মেয়ে-কণ্ঠে ফিরলাম!", Emotion.HAPPY)
        )
        onChanged()
    }

    /** Orb / মেয়ে / ছেলে: চেহারা আর কণ্ঠ একসাথে বদলায় (0 = অরব, 1 = মেয়ে, 2 = ছেলে) */
    fun onLook(choice: Int) {
        when (choice) {
            0 -> {
                prefs.avatarMode = false
                prefs.voiceGender = Gender.FEMALE
                voice.speak(Reply("অরব মোডে এলাম। আমি এখানেই আছি।", Emotion.NORMAL))
            }
            1 -> {
                prefs.avatarMode = true
                prefs.voiceGender = Gender.FEMALE
                voice.speak(Reply("আচ্ছা, আমি আবার মিষ্টি মেয়ে-কণ্ঠে ফিরলাম!", Emotion.HAPPY))
            }
            else -> {
                prefs.avatarMode = true
                prefs.voiceGender = Gender.MALE
                voice.speak(Reply("ঠিক আছে, এখন আমি ছেলের কণ্ঠে বলছি।", Emotion.NORMAL))
            }
        }
        onChanged()
    }

    fun onAvatarMode(on: Boolean) {
        prefs.avatarMode = on
        onChanged()
    }

    /** STOP বোতাম দীর্ঘক্ষণ চাপলে: বলা/শোনা/ক্যামেরা/বাবল সব বন্ধ */
    fun onTerminate() {
        voice.stop()
        voice.cancelListening()
        Commands.stopAll()
        VoiceService.instance?.interrupt()
        context.stopService(Intent(context, VoiceService::class.java))
        prefs.wantBubble = false
        CameraVision.stop()
        UiState.orb = OrbState.READY
        toast(context, "টার্মিনেট: সব বন্ধ করলাম। আবার চালাতে সেটিংসে \"বাবল চালু\" চাপো")
        onChanged()
    }

    fun onScan() {
        when {
            CameraVision.running -> {
                stopAfterScan = false
                scanRequest += 1
            }
            granted(context, Manifest.permission.CAMERA) -> {
                CameraVision.start(context, CameraVision.front)
                stopAfterScan = true
                scanRequest += 1
            }
            else -> {
                pendingScan = true
                cameraPermission.launch(Manifest.permission.CAMERA)
            }
        }
    }

    // প্রিভিউ তৈরি হতে একটু সময় লাগে, তাই আধ সেকেন্ড পরপর ছবি নেওয়ার চেষ্টা (সর্বোচ্চ ৭ সেকেন্ড)
    LaunchedEffect(scanRequest) {
        if (scanRequest == 0) return@LaunchedEffect
        var frame: String? = null
        var tries = 0
        while (frame == null && tries < 14) {
            frame = CameraVision.frameBase64()
            if (frame == null) {
                delay(500)
                tries += 1
            }
        }
        if (stopAfterScan) CameraVision.stop()
        stopAfterScan = false
        if (frame == null) {
            toast(context, "ক্যামেরার ছবি পেলাম না। LIVE CAMERA চালিয়ে আবার SCAN চাপো")
        } else {
            commands.scan(frame, done = { r: Reply ->
                voice.speak(r)
                onChanged()
            })
        }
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
        commands.analyzeImage(frame, question, done = { r ->
            voice.speak(r)
            onChanged()
        })
    }

    val tabs = listOf("🏠" to "হোম", "🎮" to "গেম", "📌" to "স্মৃতি", "🔐" to "অ্যাপ লক", "⚙️" to "সেটিংস")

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
                    ServiceBanner(pal, prefs, refresh, accessOk, listenerOk, micOk, overlayOk, onChanged)
                    if (tab == 0) {
                        LiveChips(pal)
                        QuickChips(prefs)
                        OutlinedButton(onClick = { studioOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("🎨 AI স্টুডিও") }
                        TranscriptBox(pal, onMute = { voice.stop() })
                        if (UiState.showNews) NewsDialog(onSpeak = { voice.speak(Reply(it)) })
                    }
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
                            onLook = { onLook(it) },
                            onAvatarMode = { onAvatarMode(it) },
                            onTerminate = { onTerminate() },
                            onScan = { onScan() },
                            onCamera = { onCamera() },
                            onLens = { onLens() },
                            onAnalyze = { onAnalyze(it) },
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
                        1 -> GamingTab(pal, prefs, onSend = { ask(it) }, onChanged = onChanged, onBuildGame = { builderOpen = true })
                        2 -> MemoriesTab(pal, prefs, memories, onChanged)
                        3 -> {
                            LockTab(pal, prefs, locks, onChanged)
                            VaultSection(pal, prefs)
                        }
                        else -> SettingsTab(
                            pal = pal, prefs = prefs, voice = voice,
                            micOk = micOk, overlayOk = overlayOk, accessOk = accessOk,
                            contactsOk = contactsOk, callOk = callOk, listenerOk = listenerOk,
                            readNotifications = readNotifications, screenToAi = screenToAi, preferOffline = preferOffline, city = city,
                            phoneOk = granted(context, Manifest.permission.READ_PHONE_STATE) && granted(context, Manifest.permission.ANSWER_PHONE_CALLS),
                            writeOk = writeOk, dndOk = dndOk,
                            requestPermissions = { permissions.launch(it) },
                            onChanged = onChanged
                        )
                    }
                    if (tab == 0) {
                        CommandHelp(onTry = { ask(it) })
                        HabitCard(prefs, refresh)
                    }
                }
            }
        }
        if (studioOpen) {
            AiStudioChat(pal, studioChat, chatScope, commands, onSpeak = { voice.speak(Reply(it)) }, onClose = { studioOpen = false })
        }
        if (builderOpen) {
            GameBuilderChat(pal, gameChat, commands, onSpeak = { voice.speak(Reply(it)) }, onClose = { builderOpen = false })
        }
        // সংবেদনশীল কাজের আগে Allow / Deny (মুখে "হ্যাঁ"/"না" বললেও একই কাজ হয়)
        val confirmReq = UiState.confirm
        if (confirmReq != null) {
            LaunchedEffect(confirmReq) {
                delay(115_000L)
                if (UiState.confirm === confirmReq) UiState.confirm = null
            }
            ConfirmDialog(
                pal = pal,
                req = confirmReq,
                onAllow = {
                    UiState.confirm = null
                    ask("হ্যাঁ")
                },
                onDeny = {
                    UiState.confirm = null
                    ask("না")
                }
            )
        }
    }
}

/** Allow / Deny ডায়ালগ */
@Composable
private fun ConfirmDialog(pal: Pal, req: ConfirmRequest, onAllow: () -> Unit, onDeny: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDeny,
        containerColor = pal.card,
        titleContentColor = pal.text,
        textContentColor = pal.text,
        title = { Text("🛡 ${req.title}", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(req.detail, fontSize = 15.sp)
                Text("কথাও বলতে পারো: \"হ্যাঁ\" বা \"না\"", fontSize = 11.sp, color = pal.sub)
            }
        },
        confirmButton = {
            Button(
                onClick = onAllow,
                colors = ButtonDefaults.buttonColors(containerColor = pal.pink, contentColor = Color.White)
            ) { Text("✔ হ্যাঁ / YES") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDeny) { Text("✖ না / NO") }
        }
    )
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
    val ink = readableInk(color)
    Box(
        Modifier
            .border(1.dp, color, RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = ink, fontSize = size.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, maxLines = 1)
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
        Text(text, color = readableInk(color), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
    }
}

/** স্পষ্ট বর্ডার আর হালকা রঙা জমিনের স্ট্যাট কার্ড */
@Composable
private fun StatTile(
    pal: Pal,
    accent: Color,
    modifier: Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val night = pal.dark || pal.gaming
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(accent.copy(alpha = if (night) 0.13f else 0.06f).compositeOver(pal.card), shape)
            .border(1.5.dp, accent.copy(alpha = if (night) 0.85f else 0.6f), shape)
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )
}

/** নিচের সারির বোতাম: উপরে আইকন, নিচে লেখা, সবগুলো সমান মাপের */
@Composable
private fun QuickAction(icon: String, label: String, accent: Color, active: Boolean, pal: Pal, modifier: Modifier, onClick: () -> Unit) {
    val night = pal.dark || pal.gaming
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .heightIn(min = 68.dp)
            .clip(shape)
            .background(accent.copy(alpha = if (active) 0.36f else 0.12f).compositeOver(pal.card), shape)
            .border(if (active) 2.dp else 1.dp, accent.copy(alpha = if (active) 1f else 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
    ) {
        Text(icon, fontSize = 22.sp, maxLines = 1)
        Text(
            label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (night) Color.White else accent,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
    }
}

/** হালকা থিমে হলুদ/সবুজ/সায়ান লেখা পড়া যায় না, তাই গাঢ় করা হয়; অন্ধকার থিমে আসল রং */
@Composable
private fun readableInk(color: Color): Color {
    val lightTheme = LocalContentColor.current.luminance() < 0.5f
    return if (lightTheme) Color.Black.copy(alpha = 0.45f).compositeOver(color) else color
}

/** জ্বলজ্বলে গোল বোতাম (STOP / MIC / SEND) */
@Composable
private fun GlowButton(label: String, glyph: String, color: Color, size: Dp, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    // স্ক্রিন নতুন করে আঁকলেও চলমান লং-প্রেস যেন বাতিল না হয়
    val tapNow by rememberUpdatedState(onClick)
    val holdNow by rememberUpdatedState(onLongClick)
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
                    .then(
                        if (onLongClick == null) Modifier.clickable(onClick = onClick)
                        else Modifier.pointerInput(Unit) {
                            detectTapGestures(onTap = { tapNow() }, onLongPress = { holdNow?.invoke() })
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(glyph, fontSize = (size.value * 0.4f).sp)
            }
        }
        Text(label, color = readableInk(color), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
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
        Text(label, fontSize = 9.sp, color = pal.sub, fontWeight = FontWeight.Bold, maxLines = 1)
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
    val female = gender == Gender.FEMALE
    Canvas(
        Modifier
            .size(190.dp)
            .pointerInput(Unit) { detectTapGestures { tap() } }
    ) {
        val u = size.minDimension / 200f
        val ox = center.x - 100f * u
        val top = center.y - 100f * u
        val oy = top + sin(clock * 1.8f) * 1.3f * u // শ্বাস নেওয়ার দুলুনি
        fun pt(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)
        fun shape(vararg v: Float) = androidx.compose.ui.graphics.Path().apply {
            moveTo(ox + v[0] * u, oy + v[1] * u)
            var i = 2
            while (i + 5 < v.size) {
                cubicTo(ox + v[i] * u, oy + v[i + 1] * u, ox + v[i + 2] * u, oy + v[i + 3] * u, ox + v[i + 4] * u, oy + v[i + 5] * u)
                i += 6
            }
            close()
        }
        fun vert(a: Color, b: Color, y0: Float, y1: Float) = Brush.verticalGradient(listOf(a, b), startY = oy + y0 * u, endY = oy + y1 * u)
        fun glow(c: Color, x: Float, y: Float, r: Float) =
            drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), center = pt(x, y), radius = r * u), r * u, pt(x, y))
        fun arc(c: Color, x: Float, y: Float, w: Float, h: Float, start: Float, sweep: Float, line: Float) =
            drawArc(c, start, sweep, false, pt(x, y), Size(w * u, h * u), style = Stroke(width = line * u, cap = StrokeCap.Round))

        val active = state == OrbState.LISTENING || state == OrbState.SPEAKING
        val hairTop = if (female) Color(0xFFB15CFF) else Color(0xFF3D5A80)
        val hairLow = if (female) Color(0xFF3A1570) else Color(0xFF10182B)
        val iris = if (female) Color(0xFFD63AF9) else Color(0xFF00B8F5)
        val ink = Color(0xFF231A35)
        val lip = Color(0xFFC2446A)

        // পেছনের আভা আর সাউন্ড-ওয়েভ রিং
        glow(color.copy(alpha = 0.55f), 100f, 96f, 98f)
        for (i in 0 until 3) {
            val q = (phase + i / 3f) % 1f
            drawCircle(color.copy(alpha = (1f - q) * if (active) 0.8f else 0.25f), (70f + q * 28f) * u, pt(100f, 100f), style = Stroke(width = 1.6f * u))
        }
        if (active) {
            for (i in 0 until 36) {
                val a = i * 0.174533f
                val len = 3f + 8f * abs(sin(clock * 7f + i * 1.7f))
                val dx = kotlin.math.cos(a)
                val dy = sin(a)
                drawLine(color.copy(alpha = 0.7f), pt(100f + dx * 86f, 100f + dy * 86f), pt(100f + dx * (86f + len), 100f + dy * (86f + len)), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
            }
        }
        // পেছনের চুল
        if (female) {
            drawPath(shape(100f, 26f, 52f, 26f, 48f, 70f, 50f, 112f, 52f, 138f, 38f, 156f, 48f, 170f, 66f, 180f, 82f, 162f, 100f, 160f,
                118f, 162f, 134f, 180f, 152f, 170f, 162f, 156f, 148f, 138f, 150f, 112f, 152f, 70f, 148f, 26f, 100f, 26f), vert(hairTop, hairLow, 30f, 175f))
        }
        // কাঁধ, গলা, কলার
        val cloth = if (female) Color(0xFF5B2A86) else Color(0xFF17304F)
        drawPath(shape(34f, 192f, 38f, 166f, 56f, 154f, 84f, 148f, 94f, 146f, 106f, 146f, 116f, 148f, 144f, 154f, 162f, 166f, 166f, 192f,
            130f, 198f, 70f, 198f, 34f, 192f), vert(cloth, Color(0xFF0D1023), 148f, 198f))
        drawPath(shape(88f, 122f, 90f, 138f, 88f, 148f, 82f, 152f, 92f, 166f, 108f, 166f, 118f, 152f, 112f, 148f, 110f, 138f, 112f, 122f),
            vert(Color(0xFFE9A98F), Color(0xFFFFD9C4), 122f, 162f))
        for (side in listOf(-1f, 1f)) {
            drawLine(color, pt(100f + side * 19f, 151f), pt(100f, if (female) 172f else 178f), strokeWidth = 3f * u, cap = StrokeCap.Round)
        }
        glow(color, 100f, if (female) 174f else 180f, 7f)
        drawCircle(Color.White, 2f * u, pt(100f, if (female) 174f else 180f))
        // কান আর মুখের গড়ন
        for (x in listOf(57f, 131f)) drawOval(Color(0xFFF6BFA4), pt(x, 86f), Size(12f * u, 20f * u))
        drawPath(shape(62f, 80f, 62f, 50f, 80f, 40f, 100f, 40f, 120f, 40f, 138f, 50f, 138f, 80f,
            138f, 108f, 118f, 138f, 100f, 138f, 82f, 138f, 62f, 108f, 62f, 80f),
            Brush.radialGradient(listOf(Color(0xFFFFEBDD), Color(0xFFFFD3BB), Color(0xFFEFAF95)), center = pt(92f, 80f), radius = 66f * u))

        // চোখ, ভুরু
        val shy = emotion == Emotion.AFFECTIONATE
        val excited = emotion == Emotion.PLAYFUL
        val tired = emotion == Emotion.SAD
        val blink = (clock % 4.2f) < 0.13f
        val closedSmile = emotion == Emotion.FAREWELL
        val h = (if (female) 15f else 12f) * (if (tired) 0.65f else if (excited) 1.15f else 1f)
        for (side in listOf(-1f, 1f)) {
            val x = 100f + side * 18f
            if (blink || closedSmile) {
                arc(ink, x - 9f, 91f, 18f, 8f, if (closedSmile) 200f else 20f, 140f, 2.4f)
            } else {
                glow(iris.copy(alpha = 0.3f), x, 94f, 15f)
                drawOval(Color.White, pt(x - 9f, 94f - h / 2f), Size(18f * u, h * u))
                val ir = minOf(6.4f, h / 2f)
                val iy = if (shy) 95f else 94f
                drawCircle(Brush.verticalGradient(listOf(ink, iris), startY = oy + (iy - ir) * u, endY = oy + (iy + ir) * u), ir * u, pt(x, iy))
                drawCircle(ink, ir * 0.42f * u, pt(x, iy))
                drawCircle(Color.White, ir * 0.34f * u, pt(x + 2.2f, iy - ir * 0.4f))
                drawCircle(Color.White.copy(alpha = 0.8f), ir * (if (excited) 0.28f else 0.17f) * u, pt(x - 2.4f, iy + ir * 0.4f))
                arc(ink, x - 9.5f, 94f - h / 2f - 0.5f, 19f, h, 195f, 150f, if (female) 2.6f else 2f)
            }
            val tilt = when (emotion) {
                Emotion.ANGRY -> 4f
                Emotion.SAD -> -3.5f
                else -> 0f
            }
            val by = if (excited) 77f else 80f
            drawLine(hairLow, pt(x - side * 8f, by + tilt), pt(x + side * 9f, by - tilt), strokeWidth = (if (female) 2.2f else 3.4f) * u, cap = StrokeCap.Round)
        }
        // নাক, গাল
        arc(Color(0xFFD9907A), 97f, 102f, 6f, 6f, 30f, 120f, 1.6f)
        val blush = if (shy) 0.75f else if (female) 0.45f else 0.2f
        glow(pal.pink.copy(alpha = blush), 74f, 109f, 12f)
        glow(pal.pink.copy(alpha = blush), 126f, 109f, 12f)
        // ঠোঁট
        when {
            state == OrbState.SPEAKING -> {
                val open = 2f + 7f * abs(sin(clock * 11f)) + 3f * abs(sin(clock * 6.3f))
                drawOval(Color(0xFF6E1F3A), pt(92f, 120f - open / 2f), Size(16f * u, open * u))
                drawOval(lip, pt(92f, 120f - open / 2f), Size(16f * u, open * u), style = Stroke(width = 1.8f * u))
            }
            emotion == Emotion.HAPPY || excited -> {
                drawArc(Color(0xFF8E2A4B), 0f, 180f, true, pt(88f, 109f), Size(24f * u, 20f * u))
                drawLine(Color.White, pt(91f, 120f), pt(109f, 120f), strokeWidth = 2f * u, cap = StrokeCap.Round)
            }
            emotion == Emotion.SAD || emotion == Emotion.ANGRY -> arc(lip, 91f, 119f, 18f, 10f, 205f, 130f, 2.4f)
            shy -> arc(lip, 94f, 112f, 12f, 10f, 30f, 120f, 2.4f)
            else -> arc(lip, 89f, 107f, 22f, 16f, 35f, 110f, 2.4f)
        }
        // সামনের চুল আর হাইলাইট
        val fringe = if (female) {
            shape(58f, 100f, 50f, 50f, 70f, 30f, 100f, 30f, 132f, 30f, 150f, 52f, 142f, 100f,
                136f, 82f, 134f, 74f, 130f, 68f, 112f, 72f, 100f, 62f, 96f, 52f, 88f, 70f, 76f, 76f, 66f, 76f, 62f, 84f, 58f, 100f)
        } else {
            shape(61f, 88f, 54f, 52f, 68f, 30f, 96f, 30f, 108f, 20f, 128f, 24f, 130f, 34f, 144f, 42f, 144f, 62f, 139f, 88f,
                136f, 72f, 132f, 66f, 126f, 60f, 110f, 70f, 86f, 70f, 70f, 64f, 66f, 70f, 64f, 76f, 61f, 88f)
        }
        drawPath(fringe, vert(hairTop, hairLow, 26f, 96f))
        arc(Color.White.copy(alpha = 0.35f), 72f, 37f, 56f, 30f, 205f, 80f, 2.6f)
        // শুনছে: কানে জ্বলজ্বলে ইয়ারপিস
        if (state == OrbState.LISTENING) {
            for (x in listOf(60f, 140f)) {
                glow(color, x, 97f, 13f)
                drawCircle(Color.White, 3f * u, pt(x, 97f))
            }
        }
        // ভাবছে: মাথার উপরে তিনটে বিন্দু
        if (state == OrbState.THINKING) {
            for (i in 0 until 3) {
                drawCircle(color.copy(alpha = 0.3f + 0.7f * abs(sin(clock * 4f - i * 0.8f))), 4f * u, pt(86f + i * 14f, 14f))
            }
        }
    }
}

@Composable
private fun GenderPill(gender: Gender, pal: Pal, onPick: (Gender) -> Unit) {
    Row(
        Modifier
            .border(1.5.dp, pal.cyan, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
    ) {
        for ((g, text) in listOf(Gender.MALE to "👦 ছেলে", Gender.FEMALE to "👧 মেয়ে")) {
            val on = gender == g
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

/** Orb / মেয়ে / ছেলে: তিন ভাগের সুইচ */
@Composable
private fun LookPill(avatarOn: Boolean, gender: Gender, pal: Pal, onPick: (Int) -> Unit) {
    val selected = if (!avatarOn) 0 else if (gender == Gender.MALE) 2 else 1
    Row(
        Modifier
            .fillMaxWidth()
            .border(1.5.dp, pal.cyan, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
    ) {
        listOf("Orb", "মেয়ে", "ছেলে").forEachIndexed { i, text ->
            val on = selected == i
            Box(
                Modifier
                    .weight(1f)
                    .background(if (on) pal.cyan.copy(alpha = 0.35f) else Color.Transparent)
                    .clickable { onPick(i) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = pal.text, maxLines = 1)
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
    val context = LocalContext.current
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
            val latestGame = lines.lastOrNull { it.html != null }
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(color = if (line.you) pal.cyan else pal.pink, fontWeight = FontWeight.Bold)) {
                                        append(if (line.you) "YOU  " else "কথা AI  ")
                                    }
                                    append(line.text)
                                },
                                fontSize = 14.sp
                            )
                            if (line !== latestGame) line.html?.let { PlayGameButton(it); StudioButton(it) }
                            if (!line.you && line.text.isNotBlank()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Kotha AI", line.html ?: line.text))
                                        Toast.makeText(context, "উত্তর কপি হয়েছে", Toast.LENGTH_SHORT).show()
                                    }) { Text("📋 কপি", fontSize = 10.sp) }
                                    TextButton(onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, line.html ?: line.text) }
                                        context.startActivity(Intent.createChooser(share, "উত্তর শেয়ার করো"))
                                    }) { Text("↗ শেয়ার", fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
            }
            if (latestGame != null && latestGame !== UiState.chat.lastOrNull { !it.you }) {
                latestGame.html?.let { PlayGameButton(it); StudioButton(it) }
            }
        }
    }
}

@Composable
private fun CameraPanel(pal: Pal, onAnalyze: () -> Unit) {
    val context = LocalContext.current
    val shown = remember { arrayOfNulls<TextureView>(1) }
    DisposableEffect(Unit) { onDispose { CameraVision.detach(shown[0]) } }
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
                        factory = { ctx -> TextureView(ctx).also { shown[0] = it; CameraVision.attach(it) } },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (CameraVision.note.isNotBlank()) Text(CameraVision.note, fontSize = 12.sp, color = pal.sub)
            Button(onClick = onAnalyze, modifier = Modifier.fillMaxWidth()) { Text("🔍 এই দৃশ্য বিশ্লেষণ করো") }
            OutlinedButton(onClick = { CameraActivity.open(context) }, modifier = Modifier.fillMaxWidth()) { Text("⛶ পূর্ণ পর্দার ক্যামেরা") }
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
    val context = LocalContext.current
    val reminders = UiState.reminders
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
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
                if (reminders.isNotEmpty()) {
                    Text("⏰ রিমাইন্ডার", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.cyan)
                    reminders.forEach { r ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                BanglaBrain.countdownLabel(r.dueAt - nowMs) + " পরে: " + r.text,
                                Modifier.weight(1f), fontSize = 14.sp
                            )
                            TextButton(onClick = {
                                PhoneTools.cancelReminder(context, r)
                                prefs.removeReminder(r.id)
                            }) { Text("মুছো") }
                        }
                    }
                } else {
                    Text("⏰ রিমাইন্ডার বসাতে বলো: \"আধা ঘণ্টা পর মনে করিয়ে দিও চা খেতে\"", fontSize = 11.sp, color = pal.sub)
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

/** DEEP RESEARCH RESULTS: নিউজ/শপিং ফল, প্রতিটা সারি চাপলে ব্রাউজারে খোলে */
@Composable
private fun ResearchCard(pal: Pal, panel: ResearchPanel, onClose: () -> Unit) {
    val context = LocalContext.current
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔎 DEEP RESEARCH RESULTS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.cyan, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("✕ বন্ধ", fontSize = 12.sp) }
            }
            Text(panel.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = pal.pink)
            if (panel.summary.isNotBlank()) Text(panel.summary, fontSize = 13.sp)
            panel.items.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (e: Exception) {
                                toast(context, "লিংক খোলার অ্যাপ পেলাম না")
                            }
                        }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔗 ", fontSize = 13.sp)
                    Text(item.title, Modifier.weight(1f), fontSize = 13.sp, color = pal.cyan, maxLines = 3)
                }
            }
            Text("লিংকে চাপলে ব্রাউজারে খুলবে। শপিংয়ের দাম AI-র আন্দাজ, লাইভ দাম নয়।", fontSize = 10.sp, color = pal.sub)
        }
    }
}

@Composable
private fun NotesDialog(pal: Pal, prefs: Prefs, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    val notes = remember(tick, UiState.noteCount) { prefs.notes().reversed() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val fmt = remember { java.text.SimpleDateFormat("dd/MM hh:mm a", Locale.US) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("🗒 নোট") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (notes.isEmpty()) Text("এখনো কোনো নোট নেই। বলো: নোট রাখো দুধ কিনতে হবে। অথবা \"ডিটেইলসগুলো নোটে সেভ করো\"।", fontSize = 13.sp)
                notes.forEach { n ->
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Badge(n.tag, pal.pink, 9)
                            Text(
                                "  " + BanglaBrain.toBnDigits(fmt.format(java.util.Date(n.time))),
                                fontSize = 10.sp, color = pal.sub
                            )
                        }
                        Text(n.text, fontSize = 14.sp)
                        TextButton(onClick = { prefs.deleteNote(n); tick += 1 }) { Text("মুছুন") }
                    }
                }
                if (notes.isNotEmpty()) {
                    TextButton(onClick = {
                        val all = notes.joinToString("\n\n") { "${fmt.format(java.util.Date(it.time))}\n${it.text}" }
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                            .setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_TEXT, all)
                        context.startActivity(android.content.Intent.createChooser(send, "নোট Export"))
                    }) { Text("📤 সব নোট Export") }
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    label = { Text("নতুন নোট") }, modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (prefs.addNote(text, BanglaBrain.guessTag(text))) {
                            text = ""
                            tick += 1
                        }
                    }) { Text("যোগ করো") }
                    OutlinedButton(onClick = {
                        prefs.clearNotes()
                        tick += 1
                    }) { Text("সব মুছো") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("বন্ধ") } }
    )
}

@Composable
private fun ChatDialog(pal: Pal, onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("💬 কথোপকথন") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (UiState.transcript.isEmpty()) Text("এখনো কোনো কথা হয়নি। এই তালিকা শুধু ফোনের মেমোরিতে থাকে, অ্যাপ বন্ধ করলে মুছে যায়।", fontSize = 13.sp)
                UiState.transcript.forEach { line ->
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = if (line.you) pal.cyan else pal.pink, fontWeight = FontWeight.Bold)) {
                                    append(if (line.you) "YOU  " else "কথা AI  ")
                                }
                                append(line.text)
                            },
                            fontSize = 14.sp
                        )
                        line.html?.let { PlayGameButton(it) }
                        if (!line.you && line.text.isNotBlank()) {
                            Row {
                                TextButton(onClick = {
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Kotha AI", line.html ?: line.text))
                                    Toast.makeText(context, "উত্তর কপি হয়েছে", Toast.LENGTH_SHORT).show()
                                }) { Text("📋 কপি", fontSize = 10.sp) }
                                TextButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, line.html ?: line.text) }
                                    context.startActivity(Intent.createChooser(share, "উত্তর শেয়ার করো"))
                                }) { Text("↗ শেয়ার", fontSize = 10.sp) }
                            }
                        }
                    }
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
    onLook: (Int) -> Unit,
    onAvatarMode: (Boolean) -> Unit,
    onTerminate: () -> Unit,
    onScan: () -> Unit,
    onCamera: () -> Unit,
    onLens: () -> Unit,
    onAnalyze: (String) -> Unit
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
    var showNotes by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            now = Calendar.getInstance()
            delay(1000)
        }
    }
    LaunchedEffect(Unit) {
        var lastLowWarning = 0L
        while (true) {
            status = PhoneTools.status(context)
            if (UiState.gamingMode && status.percent in 0..19 && System.currentTimeMillis() - lastLowWarning > 10 * 60_000L) {
                lastLowWarning = System.currentTimeMillis()
                toast(context, "বস, চার্জ কমে যাচ্ছে! চার্জার লাগাও!")
            }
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
            Text(liveClock(now), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = pal.cyan, maxLines = 1)
            Text(BanglaBrain.greetingFor(now.get(Calendar.HOUR_OF_DAY)), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.pink, maxLines = 1)
            Text(BanglaBrain.dateLine(now), fontSize = 12.sp, color = pal.sub, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge(statusText, if (UiState.orb == OrbState.READY) Color(0xFF00E676) else color, 9)
                Badge(if (hasKey) "PRO" else "BASIC", if (hasKey) Color(0xFFFFD740) else pal.sub, 9)
                if (UiState.pilot) Badge("PILOT", Color(0xFF7C4DFF), 9)
                Badge(if (UiState.askMode) "ASK" else "AUTO", if (UiState.askMode) Color(0xFF00E676) else Color(0xFFFFB300), 9)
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
        Pill("🧑 AVATAR MODE", pal.cyan, UiState.avatarOn, Modifier.weight(1f)) { onAvatarMode(true) }
        Pill("🔮 ORB MODE", pal.pink, !UiState.avatarOn, Modifier.weight(1f)) { onAvatarMode(false) }
    }

    if (CameraVision.running || CameraVision.note.isNotBlank()) {
        if (CameraVision.running) CameraPanel(pal) { onAnalyze(input.trim()) }
        else Text(CameraVision.note, fontSize = 12.sp, color = pal.sub)
    }

    // ---- লাইভ ট্রান্সক্রিপ্ট ----
    TranscriptPanel(pal)

    // ---- গভীর গবেষণার ফল (নিউজ / শপিং) ----
    UiState.research?.let { ResearchCard(pal, it) { UiState.research = null } }

    // ---- অবতার, ছেলে/মেয়ে সুইচ, মুড, বাঁ-পাশের রেল ----
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .background(pal.card.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
                .border(1.dp, pal.cyan.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            RailButton("🧠", "MEMORY", pal) { goTo(2) }
            RailButton("💬", "CHAT", pal) { showChat = true }
            RailButton("💗", "SOUL", pal) { showSoul = true }
            RailButton("⚙️", "SETTINGS", pal) { goTo(4) }
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            LookPill(UiState.avatarOn, UiState.gender, pal, onLook)
            if (UiState.batterySaver) {
                Box(
                    Modifier.size(150.dp).background(color.copy(alpha = 0.25f), CircleShape).clickable { onOrbTap() },
                    contentAlignment = Alignment.Center
                ) { Text(UiState.emotion.emoji, fontSize = 56.sp) }
            } else if (UiState.avatarOn) {
                Avatar(UiState.orb, UiState.emotion, UiState.gender, color, pal, onOrbTap)
            } else {
                Orb(UiState.orb, color, onOrbTap, 190.dp)
            }
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .background(color.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(UiState.orb.label, color = color, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
            }
            if (UiState.gender == Gender.MALE && UiState.maleVoiceReal == false) {
                Text("(আলাদা ছেলের কণ্ঠ নেই, গলা ভারী করা)", fontSize = 9.sp, color = pal.sub, textAlign = TextAlign.Center)
            }
        }
        Column(Modifier.width(86.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MoodBadge(UiState.emotion, color)
            Text(UiState.persona.label, fontSize = 9.sp, color = pal.sub, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
    }

    // ---- মোড বোতাম: Music / Study / Vent / Photo ----
    val studyLeft = UiState.studyEnd - now.timeInMillis
    val studyActive = UiState.studyEnd > 0L && studyLeft > 0L
    val night = pal.dark || pal.gaming
    val violet = if (night) Color(0xFFB39DFF) else Color(0xFF5E35B1)
    val amber = if (night) Color(0xFFFFC23D) else Color(0xFF9A5B00)
    val teal = if (night) pal.cyan else Color(0xFF00697A)
    val rose = if (night) pal.pink else Color(0xFFC2185B)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val tile = Modifier.weight(1f).fillMaxHeight()
        QuickAction("🎮", "GAME", violet, UiState.gamingMode, pal, tile) {
            onSend(if (UiState.gamingMode) "গেমিং মোড বন্ধ করো" else "গেমিং মোড চালু করো")
        }
        QuickAction("🎵", "MUSIC", rose, false, pal, tile) { onSend("মিউজিক মোড চালু করো") }
        QuickAction("📚", if (studyActive) BanglaBrain.countdownLabel(studyLeft) else "STUDY", teal, studyActive, pal, tile) {
            onSend(if (studyActive) "স্টাডি মোড বন্ধ করো" else "স্টাডি মোড চালু করো")
        }
        QuickAction("💬", "VENT", violet, UiState.ventOn, pal, tile) {
            onSend(if (UiState.ventOn) "ভেন্ট মোড বন্ধ করো" else "ভেন্ট মোড চালু করো")
        }
        QuickAction("📸", "PHOTO", amber, false, pal, tile) { CameraActivity.open(context) }
    }
    if (studyActive) {
        Text(
            "📚 পড়ার সময় চলছে: বেশি বিরক্ত করবো না, উত্তর ছোট হবে। শেষ হলে বলবো।",
            fontSize = 11.sp, color = pal.sub, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
        )
    }
    if (UiState.ventOn) {
        Text(
            "💬 ভেন্ট মোড: আমি শুধু শুনছি, উপদেশ দেবো না। মন হালকা হলে \"ভেন্ট মোড বন্ধ করো\" বলো।",
            fontSize = 11.sp, color = pal.sub, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
        )
    }

    StatTile(pal, rose, Modifier.fillMaxWidth(), onClick = { onSend("আজকে কত খরচ হলো?") }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("💸 TODAY'S EXPENSE", color = rose, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${BanglaBrain.toBnDigits(prefs.todayExpenseTotal().toString())} টাকা", color = pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }

    StatTile(pal, teal, Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "🏆 LEVEL ${prefs.playerLevel} • ${if (prefs.playerLevel >= 20) "MASTER" else if (prefs.playerLevel >= 5) "PRO" else "NOVICE"}",
                color = teal, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
            )
            Text("${BanglaBrain.toBnDigits(prefs.totalXp.toString())} XP", color = pal.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }

    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(pal, amber, Modifier.weight(1f).fillMaxHeight()) {
            Text("🔥 STREAK", color = amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${BanglaBrain.toBnDigits(prefs.currentStreak.toString())} দিন", color = pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        StatTile(pal, teal, Modifier.weight(1f).fillMaxHeight()) {
            Text("💧 WATER", color = teal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${BanglaBrain.toBnDigits(prefs.waterGlasses.toString())} গ্লাস", color = pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }

    StatTile(pal, violet, Modifier.fillMaxWidth()) {
        Text("🙂 মুড: ${prefs.moodToday}", color = pal.text, fontWeight = FontWeight.Bold)
        Text("সাপ্তাহিক মুড: ${prefs.moodWeek().joinToString("  ·  ")}", fontSize = 11.sp, color = pal.sub)
    }

    if (!micOk) {
        Button(onClick = onAskMic, modifier = Modifier.fillMaxWidth()) { Text("🎤 মাইক্রোফোনের অনুমতি দাও") }
    }

    // ---- Frequently used apps: usage is counted locally on this device ----
    val frequentApps = remember(UiState.chat.size) { AppLauncher.frequentlyUsed(context, 6) }
    if (frequentApps.isNotEmpty()) {
        Section(pal, "📱 FREQUENT APPS") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                frequentApps.take(6).forEach { app ->
                    OutlinedButton(
                        onClick = { AppLauncher.launch(context, app.packageName) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 5.dp)
                    ) { Text(app.label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }

    // ---- লেখার ঘর আর নিচের কন্ট্রোল বার ----
    OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        placeholder = { Text("কথাকে কিছু বলুন...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Text("STOP: ছোট চাপে থামে, বেশিক্ষণ চেপে ধরলে TERMINATE (সব বন্ধ)", fontSize = 11.sp, color = pal.sub, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        GlowButton("STOP", "⏹", Color(0xFFFF3B3B), 46.dp, onTerminate, onStop)
        GlowButton(
            if (UiState.orb == OrbState.LISTENING) "LISTEN" else "SPEAK",
            "🎤", if (UiState.orb == OrbState.LISTENING) Color(0xFF00E676) else pal.pink, 64.dp, null, onOrbTap
        )
        GlowButton("SCAN", "📷", Color(0xFFFFB300), 46.dp, null, onScan)
        GlowButton("SEND", "➤", pal.cyan, 46.dp, null) {
            if (input.isNotBlank()) {
                onSend(input)
                input = ""
            }
        }
    }

    // ---- উইজেট গ্রিড: আবহাওয়া/তাপমাত্রা, মুড, শিরোনাম, কাজ ও নোট ----
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("🌤 WEATHER / TEMP", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFB300))
                Text(
                    when {
                        city.isBlank() -> "সেটিংসে শহরের নাম দিলে আবহাওয়া দেখাবো"
                        weather.isEmpty() -> "$city: লোড হচ্ছে…"
                        else -> weather
                    },
                    fontSize = 12.sp, maxLines = 3
                )
                Text(
                    if (status.tempC.isNaN()) "📱 ডিভাইস: তাপমাত্রা অজানা"
                    else "📱 ডিভাইস: ${BanglaBrain.toBnDigits(String.format(Locale.US, "%.0f", status.tempC))}° সে.",
                    fontSize = 12.sp, color = pal.sub
                )
            }
        }
        Card(
            Modifier.weight(1f).fillMaxHeight().clickable { showSoul = true },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = pal.card, contentColor = pal.text)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("💗 ACTIVE MOOD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
                Text("${UiState.emotion.emoji} ${BanglaBrain.moodLabel(UiState.emotion)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
                Text(UiState.persona.label, fontSize = 11.sp, color = pal.sub)
                Text(if (UiState.gender == Gender.MALE) "কণ্ঠ: ছেলে" else "কণ্ঠ: মেয়ে", fontSize = 11.sp, color = pal.sub)
            }
        }
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable { UiState.showNews = true },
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
                Text("চাপলে নিউজ প্যানেল খুলবে", fontSize = 9.sp, color = pal.sub)
            }
        }
        Card(
            Modifier
                .weight(1f)
                .fillMaxHeight()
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
                    tasks.take(3).forEach {
                        Text(
                            (if (it.done) "☑ " else "☐ ") + it.text, fontSize = 12.sp, maxLines = 2,
                            textDecoration = if (it.done) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (it.done) pal.sub else pal.text
                        )
                    }
                    if (tasks.size > 3) Text("আরও ${BanglaBrain.toBnDigits((tasks.size - 3).toString())}টা…", fontSize = 10.sp, color = pal.sub)
                }
                UiState.reminders.firstOrNull()?.let { r ->
                    val left = r.dueAt - now.timeInMillis
                    Text(
                        "⏰ " + (if (left > 0L) "${BanglaBrain.countdownLabel(left)} পরে: " else "এখন: ") + r.text.take(40),
                        fontSize = 12.sp, color = pal.cyan, maxLines = 2
                    )
                }
                Text(
                    "🗒 নোট (${BanglaBrain.toBnDigits(UiState.noteCount.toString())}) →",
                    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.cyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showNotes = true }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }

    Section(pal, "📟 ডিভাইস") {
        Text(
            if (status.percent < 0) "🔋 চার্জের তথ্য নেই"
            else "🔋 ${BanglaBrain.toBnDigits(status.percent.toString())}%  " +
                if (status.charging) "⚡ চার্জ হচ্ছে" else "চার্জে নেই"
        )
        Text("📶 ${status.network}")
        TextButton(onClick = onLanguage) { Text("🌐 উত্তরের ভাষা: " + if (UiState.bilingual) "Auto (বাংলা/ইংরেজি)" else "বাংলা") }
    }

    if (showChat) ChatDialog(pal) { showChat = false }
    if (showSoul) SoulDialog(pal, prefs, onGender) { showSoul = false }
    if (showTasks) TasksDialog(pal, prefs) { showTasks = false }
    if (showNotes) NotesDialog(pal, prefs) { showNotes = false }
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
        var query by remember { mutableStateOf("") }
        OutlinedTextField(
            query, { query = it },
            label = { Text("স্মৃতি খুঁজুন") },
            modifier = Modifier.fillMaxWidth()
        )
        memories.filter { it.question.contains(query, true) || it.answer.contains(query, true) }.forEach { m ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${m.question} → ${m.answer}", Modifier.weight(1f))
                TextButton(onClick = {
                    prefs.deleteMemory(m.question)
                    onChanged()
                }) { Text("মুছো") }
            }
        }
    }
    Section(pal, "🔁 রুটিন (ভয়েস শর্টকাট)") {
        var routines by remember(memories) { mutableStateOf(prefs.macros()) }
        Text(
            "বলে শেখাও: \"ঘুমানোর সময় রুটিন বানাও: ব্রাইটনেস ২০ করো, ডিস্টার্ব করো না চালু করো, শুভ রাত্রি বলো\"। " +
                "পরে শুধু \"ঘুমানোর সময়\" বললেই সব চলবে। ইন্টারনেট লাগে না।",
            fontSize = 12.sp, color = pal.sub
        )
        if (routines.isEmpty()) Text("এখনো কোনো রুটিন নেই।", color = pal.sub)
        routines.forEach { m ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔁 ${m.name}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        prefs.deleteMacro(m.name)
                        routines = prefs.macros()
                    }) { Text("মুছো") }
                }
                m.steps.forEachIndexed { i, step ->
                    Text("${BanglaBrain.toBnDigits((i + 1).toString())}. $step", fontSize = 12.sp, color = pal.sub)
                }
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

// ---------------- ফোনের Pattern / PIN আনলক ----------------

@Composable
private fun PhoneUnlockSection(pal: Pal, prefs: Prefs) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(prefs.phoneUnlockEnabled) }
    var saved by remember { mutableStateOf(prefs.hasPhoneSecret) }
    var type by remember { mutableStateOf(prefs.phoneUnlockType) }
    var secret by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(prefs.patternStepMs) }
    var centerY by remember { mutableIntStateOf(prefs.patternCenterY) }
    var width by remember { mutableIntStateOf(prefs.patternWidth) }

    Section(pal, "🔓 Pattern / PIN আনলক") {
        Text(
            "সাবধান: চালু থাকলে যে কেউ \"ফোন আনলক করো\" বলে ফোন খুলতে পারবে (Ask মোডেও শুধু \"হ্যাঁ\" বললেই)।",
            fontSize = 12.sp, color = pal.sub
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (enabled) "চালু" else "বন্ধ", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Switch(checked = enabled, onCheckedChange = {
                if (it && !saved) {
                    toast(context, "আগে প্যাটার্ন বা PIN সেভ করো")
                } else {
                    prefs.phoneUnlockEnabled = it
                    if (it) prefs.phoneUnlockFails = 0
                    enabled = it
                }
            })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("PATTERN" to "প্যাটার্ন", "PIN" to "PIN").forEach { (key, label) ->
                OutlinedButton(onClick = { type = key; secret = "" }) { Text(if (type == key) "✓ $label" else label) }
            }
        }
        OutlinedTextField(
            value = secret,
            onValueChange = { v -> secret = v.filter { it in '0'..'9' }.take(12) },
            label = { Text(if (type == "PIN") "PIN (ইংরেজি অঙ্ক)" else "বিন্দুর ক্রম, যেমন 14789") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (type == "PATTERN") {
            Text("বিন্দুর নম্বর: ওপরের সারি 1 2 3, মাঝে 4 5 6, নিচে 7 8 9", fontSize = 11.sp, color = pal.sub)
        }
        Button(onClick = {
            val ok = secret.length >= 4 && (type == "PIN" || (secret.all { it != '0' } && secret.toSet().size == secret.length))
            if (!ok) {
                toast(context, "কমপক্ষে ৪ অঙ্ক দাও; প্যাটার্নে ১–৯, একই বিন্দু দুবার নয়")
            } else {
                prefs.savePhoneSecret(type, secret)
                secret = ""
                saved = true
                toast(context, "এনক্রিপ্ট করে সেভ হয়েছে")
            }
        }) { Text(if (saved) "আপডেট করো" else "সেভ করো") }
        if (saved) {
            TextButton(onClick = {
                prefs.clearPhoneSecret()
                saved = false
                enabled = false
            }) { Text("সেভ করা লক মুছো") }
        }
        if (type == "PATTERN") {
            Stepper(pal, "প্রতি ধাপ (ms)", step, 20) { prefs.patternStepMs = it; step = prefs.patternStepMs }
            Stepper(pal, "ওপর থেকে অবস্থান (%)", centerY, 2) { prefs.patternCenterY = it; centerY = prefs.patternCenterY }
            Stepper(pal, "প্যাটার্নের চওড়া (%)", width, 3) { prefs.patternWidth = it; width = prefs.patternWidth }
        }
        OutlinedButton(onClick = {
            val service = KothaAccessibilityService.instance
            if (type == "PIN" && prefs.phoneUnlockType == "PIN" && secret.isNotEmpty()) {
                toast(context, if (prefs.phoneSecret() == secret) "✅ PIN মিলেছে" else "❌ PIN মেলেনি")
            } else if (service == null) {
                toast(context, "আগে অ্যাক্সেসিবিলিটি চালু করো")
            } else {
                val appContext = context.applicationContext
                service.testPhonePattern { toast(appContext, it) }
            }
        }) { Text("🧪 Test Unlock") }
    }
}

@Composable
private fun Stepper(pal: Pal, label: String, value: Int, delta: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("$label: ${BanglaBrain.toBnDigits(value.toString())}", Modifier.weight(1f), fontSize = 12.sp, color = pal.sub)
        TextButton(onClick = { onChange(value - delta) }) { Text("−") }
        TextButton(onClick = { onChange(value + delta) }) { Text("+") }
    }
}

// ---------------- সেটিংস ----------------

@Composable
private fun GamingTab(pal: Pal, prefs: Prefs, onSend: (String) -> Unit, onChanged: () -> Unit, onBuildGame: () -> Unit) {
    var board by remember { mutableStateOf(List(9) { "" }) }
    var boardMessage by remember { mutableStateOf("তুমি X, কথা AI O। ঘর বেছে নাও!") }
    var difficulty by rememberSaveable { mutableStateOf(prefs.ticTacToeDifficulty) }
    val winLines = listOf(listOf(0,1,2), listOf(3,4,5), listOf(6,7,8), listOf(0,3,6), listOf(1,4,7), listOf(2,5,8), listOf(0,4,8), listOf(2,4,6))
    fun winner(b: List<String>): String? {
        for (line in winLines) {
            val mark = b[line[0]]
            if (mark.isNotEmpty() && line.all { i -> b[i] == mark }) return mark
        }
        return null
    }
    fun aiMove(b: List<String>): Int? {
        fun winningMove(mark: String): Int? = b.indices.firstOrNull { i ->
            if (b[i].isNotEmpty()) false else {
                val trial = b.toMutableList(); trial[i] = mark
                winner(trial) == mark
            }
        }
        if (difficulty == "EASY") return b.indices.filter { b[it].isEmpty() }.randomOrNull()
        if (difficulty == "PRO") {
            fun score(state: List<String>, aiTurn: Boolean, depth: Int): Int {
                return when (winner(state)) {
                    "O" -> 10 - depth
                    "X" -> depth - 10
                    else -> if (state.all { it.isNotEmpty() }) 0 else {
                        val scores = state.indices.filter { state[it].isEmpty() }.map { cell ->
                            val next = state.toMutableList()
                            next[cell] = if (aiTurn) "O" else "X"
                            score(next, !aiTurn, depth + 1)
                        }
                        if (aiTurn) scores.maxOrNull() ?: 0 else scores.minOrNull() ?: 0
                    }
                }
            }
            return b.indices.filter { b[it].isEmpty() }.maxByOrNull { cell ->
                val next = b.toMutableList(); next[cell] = "O"
                score(next, false, 0)
            }
        }
        return winningMove("O") ?: winningMove("X") ?: listOf(4, 0, 2, 6, 8, 1, 3, 5, 7).filter { b[it].isEmpty() }.randomOrNull()
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Section(pal, "🛠️ AI GAME BUILDER") {
            Text("যে গেম চাও লিখে বা বলে দাও, বানিয়ে দেবো।", color = pal.sub)
            Button(onClick = onBuildGame, modifier = Modifier.fillMaxWidth()) { Text("🎮 গেম বানান (AI Game Builder)") }
        }
        Section(pal, "🎮 NEON GAMING MODE") {
            Text(if (UiState.gamingMode) "গেমিং মোড চালু — ব্যাকগ্রাউন্ড উত্তর সংক্ষিপ্ত থাকবে" else "গেমিং মোড বন্ধ", color = pal.sub)
            Button(onClick = { onSend(if (UiState.gamingMode) "গেমিং মোড বন্ধ করো" else "গেমিং মোড চালু করো") }, modifier = Modifier.fillMaxWidth()) { Text(if (UiState.gamingMode) "গেমিং মোড বন্ধ" else "গেমিং মোড চালু") }
            Text("Level ${prefs.playerLevel}  •  ${prefs.totalXp} XP  •  Daily ${prefs.currentStreak}  •  Win streak ${prefs.gameWinStreak}  •  Combo ${prefs.gameCombo}", color = pal.cyan, fontWeight = FontWeight.Bold)
            Text("RPS ${prefs.rpsWins}W/${prefs.rpsLosses}L • Quiz ${prefs.quizCorrect}/${prefs.quizPlayed} • Tic-Tac-Toe ${prefs.ticTacToeWins}W/${prefs.ticTacToeLosses}L • Best Guess ${if (prefs.bestGuessAttempts == 0) "—" else prefs.bestGuessAttempts}", color = pal.sub, fontSize = 11.sp)
        }
        Section(pal, "🕹️ QUICK MINI-GAMES") {
            Button(onClick = { onSend("নাম্বার গেম খেলবো") }, modifier = Modifier.fillMaxWidth()) { Text("🔢 সংখ্যা অনুমান খেলি") }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("পাথর", "কাগজ", "কাঁচি").forEach { choice ->
                    OutlinedButton(onClick = { onSend("পাথর কাগজ কাঁচি $choice") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp)) { Text(choice) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Quiz", color = pal.sub, fontSize = 11.sp)
                listOf("EASY", "NORMAL", "PRO").forEach { level ->
                    TextButton(onClick = { prefs.quizDifficulty = level; onChanged() }) { Text(if (prefs.quizDifficulty == level) "[$level]" else level, fontSize = 10.sp) }
                }
            }
            Button(onClick = { onSend("কুইজ খেলবো") }, modifier = Modifier.fillMaxWidth()) { Text("🧠 বাংলা কুইজ শুরু") }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onSend("হিন্ট দাও") }, modifier = Modifier.weight(1f)) { Text("💡 কুইজ হিন্ট") }
                OutlinedButton(onClick = { onSend("হিন্ট দাও") }, modifier = Modifier.weight(1f)) { Text("🔢 নাম্বার হিন্ট") }
            }
            Button(onClick = { onSend("শব্দ খেলা শুরু করো") }, modifier = Modifier.fillMaxWidth()) { Text("🔤 শব্দ খেলা") }
            Button(onClick = { onSend("অ্যাডভেঞ্চার গল্প খেলবো") }, modifier = Modifier.fillMaxWidth()) { Text("🗺️ অ্যাডভেঞ্চার গল্প") }
        }
        Section(pal, "⭕ TIC-TAC-TOE • তুমি X") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Difficulty", color = pal.sub, modifier = Modifier.weight(1f))
                listOf("EASY", "NORMAL", "PRO").forEach { level ->
                    TextButton(onClick = { difficulty = level; prefs.ticTacToeDifficulty = level; onChanged() }) { Text(if (difficulty == level) "[$level]" else level, fontSize = 10.sp) }
                }
            }
            Text(boardMessage, color = pal.sub)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                (0..2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        (0..2).forEach { col ->
                            val i = row * 3 + col
                            Surface(Modifier.weight(1f).aspectRatio(1f).clickable {
                                if (board[i].isNotEmpty() || winner(board) != null) return@clickable
                                var next = board.toMutableList(); next[i] = "X"
                                if (winner(next) == null) aiMove(next)?.let { next[it] = "O" }
                                board = next
                                val w = winner(next)
                                val event = when (w) { "X" -> "জয়"; "O" -> "পরাজয়"; else -> if (next.all { it.isNotEmpty() }) "ড্র" else "চাল" }
                                boardMessage = when (w) { "X" -> "তুমি জিতেছো! দারুণ!"; "O" -> "কথা AI জিতেছে—আবার খেলো!"; else -> if (next.all { it.isNotEmpty() }) "ড্র হয়েছে!" else "চাল দাও বস!" }
                                if (w == "X") { prefs.ticTacToeWins++; onChanged() }
                                else if (w == "O") { prefs.ticTacToeLosses++; onChanged() }
                                onSend("গেম ইভেন্ট: $event")
                            }, shape = RoundedCornerShape(12.dp), color = pal.card, tonalElevation = 2.dp) {
                                Box(contentAlignment = Alignment.Center) { Text(board[i].ifEmpty { "·" }, fontSize = 30.sp, color = if (board[i] == "X") pal.cyan else pal.pink, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
            OutlinedButton(onClick = { board = List(9) { "" }; boardMessage = "নতুন রাউন্ড! তুমি X, কথা AI O।"; onSend("গেম ইভেন্ট: চাল") }, modifier = Modifier.fillMaxWidth()) { Text("আবার খেলি") }
        }
        Section(pal, "💧 WELLNESS & MOOD") {
            Text("আজকের পানি: ${prefs.waterGlasses} গ্লাস • মুড: ${prefs.moodToday}", color = pal.sub)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onSend("এক গ্লাস পানি খেলাম") }, modifier = Modifier.weight(1f)) { Text("+ পানি") }
                OutlinedButton(onClick = { onSend("আজ খুশি") }, modifier = Modifier.weight(1f)) { Text("😊 খুশি") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("সাধারণ", "চিন্তিত", "ক্লান্ত").forEach { mood ->
                    OutlinedButton(onClick = { onSend("মুড $mood") }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp)) { Text(mood, fontSize = 11.sp) }
                }
            }
        }
    }
}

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
    phoneOk: Boolean,
    writeOk: Boolean,
    dndOk: Boolean,
    requestPermissions: (Array<String>) -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current

    QuickSwitchSection(pal, prefs, onChanged)
    BriefingSection(pal, prefs, voice)
    BackupSection(pal, prefs, onChanged)
    MacroSection(pal, prefs, onChanged)
    Section(pal, "⬆ অ্যাপ আপডেট") {
        Button(onClick = { manualCheck++ }) { Text("আপডেট চেক করো") }
    }
    PhoneUnlockSection(pal, prefs)

    Section(pal, "🛡 অনুমতি-মোড: Ask / Auto") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (UiState.askMode) "ASK: সংবেদনশীল কাজের আগে জিজ্ঞেস করবো" else "AUTO: কল ও হোয়াটসঅ্যাপ সরাসরি করবো",
                Modifier.weight(1f), fontWeight = FontWeight.Bold
            )
            Switch(checked = UiState.askMode, onCheckedChange = {
                prefs.askMode = it
                onChanged()
            })
        }
        Text(
            "Ask মোডে (ডিফল্ট) হোয়াটসঅ্যাপ পাঠানো, কল করা, স্ক্রিন লক, ডেটা মোছা আর ফেসবুক পোস্টের আগে স্ক্রিনে হ্যাঁ/না আসে আর মুখেও জিজ্ঞেস করি। লক খোলা আর সব অ্যাপ বন্ধের আগেও। " +
                "Auto মোডেও ফেসবুক পোস্ট/স্টোরি আর ডেটা মোছার আগে নিশ্চিত করে নিই। " +
                "ওটিপি, পাসওয়ার্ড, কার্ড ও অ্যাকাউন্ট নম্বর AI-কে পাঠানোর আগে ঢেকে ফেলি।",
            fontSize = 12.sp, color = pal.sub
        )
        var guardOn by remember { mutableStateOf(prefs.guardian) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ব্যাটারি ও গরম পাহারা (১৫%-এর নিচে বা ফোন গরম হলে জানাবো)", Modifier.weight(1f), fontSize = 14.sp)
            Switch(checked = guardOn, onCheckedChange = {
                guardOn = it
                prefs.guardian = it
                onChanged()
            })
        }
        var notifAi by remember { mutableStateOf(prefs.notifToAi) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("গ্রুপ মেসেজের সারাংশ AI দিয়ে বানাও", Modifier.weight(1f), fontSize = 14.sp)
            Switch(checked = notifAi, onCheckedChange = {
                notifAi = it
                prefs.notifToAi = it
                onChanged()
            })
        }
        Text(
            "বন্ধ থাকলে (ডিফল্ট) গ্রুপের মেসেজ ফোনের বাইরে যায় না, সারাংশ ফোনেই হয়। চালু করলে মেসেজ থেকে ওটিপি/নম্বর ঢেকে Gemini-কে যায়। " +
                "নোটিফিকেশনের মেসেজ শুধু অ্যাপ চলা পর্যন্ত মেমোরিতে থাকে, সেভ হয় না।",
            fontSize = 12.sp, color = pal.sub
        )
        OutlinedButton(onClick = { PhoneTools.openWriteSettings(context) }) {
            Text((if (writeOk) "✔ " else "") + "ব্রাইটনেস বদলানোর অনুমতি")
        }
        OutlinedButton(onClick = { PhoneTools.openDndSettings(context) }) {
            Text((if (dndOk) "✔ " else "") + "ডিস্টার্ব-করো-না অ্যাক্সেস (স্টাডি/রুটিন)")
        }
        Text("এই দুই অনুমতি ছাড়া ব্রাইটনেস আর DND-র রুটিন-ধাপ কাজ করবে না; কথা সেটা বলে দেবে।", fontSize = 12.sp, color = pal.sub)
    }

    Section(pal, "🎨 থিম ও ভাষা") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("থিম বাছুন", Modifier.weight(1f))
        }
        listOf(
            "DARK" to "ডার্ক", "LIGHT" to "লাইট", "GOLD" to "গোল্ড",
            "EMERALD" to "এমারেল্ড", "AMETHYST" to "অ্যামেথিস্ট"
        ).forEach { (key, name) ->
            val selected = if (UiState.dark) UiState.darkTheme == key else key == "LIGHT"
            TextButton(onClick = {
                prefs.isDarkMode = key != "LIGHT"
                if (key != "LIGHT") prefs.darkTheme = key
                onChanged()
            }) { Text(if (selected) "✅ ${name}" else name) }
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
        VoiceSlider("কথার গতি", prefs.voiceSpeed, 0.8f..1.4f) { prefs.voiceSpeed = it }
        VoiceSlider("কণ্ঠের পিচ", prefs.voicePitch, 0.8f..1.2f) { prefs.voicePitch = it }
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
                    prefs.wantBubble = true
                } else {
                    toast(context, "আগে মাইক্রোফোন আর বাবলের অনুমতি দাও")
                }
            }) { Text("বাবল চালু") }
            OutlinedButton(onClick = {
                context.stopService(Intent(context, VoiceService::class.java))
                prefs.wantBubble = false
            }) { Text("বন্ধ") }
        }
    }

    Section(pal, "🆘 জরুরি যোগাযোগ") {
        var emergency by remember { mutableStateOf(prefs.emergencyNumber) }
        OutlinedTextField(
            value = emergency,
            onValueChange = { emergency = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20) },
            label = { Text("জরুরি যোগাযোগের ফোন নম্বর") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            prefs.emergencyNumber = emergency
            toast(context, if (emergency.length >= 7) "জরুরি নম্বর সেভ হয়েছে" else "একটি সঠিক নম্বর দাও")
            onChanged()
        }) { Text("জরুরি নম্বর সেভ করো") }
        Text("‘ইমার্জেন্সি’ বললে SOS আলো জ্বলবে এবং এই নম্বরে কলের আগে নিশ্চিত করা হবে। জরুরি সেবা ৯৯৯-এ কলের বিকল্পও আছে।", fontSize = 12.sp, color = pal.sub)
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
            Text("স্ক্রিনের লেখা AI-কে দেখাও", Modifier.weight(1f))
            Switch(checked = screenToAi, onCheckedChange = {
                prefs.screenToAi = it
                onChanged()
            })
        }
        Text(
            "চালু করলে \"এই চ্যাটে শেষ মেসেজে কী লেখা?\" ধরনের প্রশ্নে বা \"এটা/ওটা/এখানে\" বললে স্ক্রিনের লেখা আর অ্যাপের নাম Gemini-কে যায়। " +
                "পাসওয়ার্ডের ঘর, কার্ড-নম্বর আর ব্যাংক/পাসওয়ার্ড অ্যাপ বাদ। স্ক্রিনে অন্যের মেসেজ থাকতে পারে, তাই দরকার না হলে বন্ধ রাখো। " +
                "বন্ধ থাকলেও আগের ৬টা আলাপ আর এখনকার অ্যাপের নাম যায়; \"স্ক্রিনে কী আছে\" বললে কিছু বাইরে যায় না।",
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
                "অন্যের সামনে হলে বন্ধ রেখো, কারণ উচ্চস্বরে পড়া হয়। এটা শুধু পড়ে, নিজে উত্তর পাঠায় না। " +
                "গ্রুপ সারাংশ আর কলারের নাম বলার জন্য মেসেজ ও কলারের নাম মেমোরিতে জমা রাখে (সর্বোচ্চ ১২০টা, সেভ হয় না); ব্যাংক ও পাসওয়ার্ড অ্যাপ বাদ।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "🧠 স্মৃতি ও নোট AI-কে দেওয়া") {
        var memOn by remember { mutableStateOf(prefs.memoryToAi) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("শেখানো স্মৃতি আর নোট Gemini-কে দাও", Modifier.weight(1f))
            Switch(checked = memOn, onCheckedChange = {
                memOn = it
                prefs.memoryToAi = it
                onChanged()
            })
        }
        Text(
            "চালু থাকলে (ডিফল্ট) AI উত্তর দেওয়ার সময় তোমার শেখানো স্মৃতি আর নোট দেখে, তাই উত্তর তোমার মতো হয়। শুধু Key দেওয়া থাকলে আর অনলাইনে থাকলে যায়। " +
                "বন্ধ করলে স্মৃতি ও নোট ফোনের বাইরে যায় না।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "🛫 অটো পাইলট ও উপস্থিতি") {
        var missOn by remember { mutableStateOf(prefs.missMode) }
        var minutes by remember { mutableIntStateOf(prefs.missMinutes) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("অটো পাইলট (নোটিফিকেশন, কল, বাকি কাজ)", Modifier.weight(1f))
            Switch(checked = UiState.pilot, onCheckedChange = {
                prefs.autopilot = it
                onChanged()
            })
        }
        Text(
            "চালু থাকলে নোটিফিকেশন নিজে থেকে পড়ে, ফোনে কল এলে জানায় (বাবল চালু থাকা লাগবে), আর বাকি কাজের কথা মনে করায়। " +
                "\"কল ধরো\" বা \"কল কেটে দাও\" বললে কল ধরে বা কাটে। কলারের নাম নোটিফিকেশন থেকে পেলে বলি (নোটিফিকেশন অ্যাক্সেস লাগে), নইলে শুধু কল আসছে বলি। রাত ১১টা থেকে সকাল ৭টা চুপ থাকে।",
            fontSize = 12.sp, color = pal.sub
        )
        OutlinedButton(onClick = {
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.ANSWER_PHONE_CALLS))
        }) { Text((if (phoneOk) "✔ " else "") + "ফোন/কলের অনুমতি (অটো পাইলট)") }
        OutlinedButton(onClick = {
            try {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                toast(context, "নোটিফিকেশন অ্যাক্সেসের স্ক্রিন এই ফোনে পেলাম না।")
            }
        }) { Text((if (listenerOk) "✔ " else "") + "নোটিফিকেশন অ্যাক্সেস দাও") }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("মিসিং/অভিমান মোড", Modifier.weight(1f))
            Switch(checked = missOn, onCheckedChange = {
                missOn = it
                prefs.missMode = it
                if (it) prefs.lastInteraction = System.currentTimeMillis()
                onChanged()
            })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("অপেক্ষা: ${BanglaBrain.toBnDigits(minutes.toString())} মিনিট", Modifier.weight(1f))
            OutlinedButton(onClick = {
                minutes = (minutes - 15).coerceAtLeast(15)
                prefs.missMinutes = minutes
            }) { Text("−") }
            OutlinedButton(onClick = {
                minutes = (minutes + 15).coerceAtMost(120)
                prefs.missMinutes = minutes
            }) { Text("＋") }
        }
        Text(
            "চালু থাকলে এত মিনিট কথা না হলে \"তুমি কোথায়?\" বলে খোঁজ নেয়, ইগনোর করলে অভিমান করে, ফিরলে খোঁটা দেয়। " +
                "এটা শুধু শেষ কথার সময় ধরে; ক্যামেরা দিয়ে মুখ চেনা হয় না। বাবল চালু থাকলে কাজ করে। ডিফল্ট বন্ধ।",
            fontSize = 12.sp, color = pal.sub
        )
    }

    Section(pal, "🏠 স্মার্ট হোম (ওয়েবহুক)") {
        var hook by remember { mutableStateOf(prefs.homeWebhook) }
        OutlinedTextField(
            value = hook,
            onValueChange = { hook = it },
            label = { Text("ওয়েবহুক URL (https)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            if (hook.isNotBlank() && !hook.trim().startsWith("https://")) {
                toast(context, "শুধু https:// লিংক চলবে")
            } else {
                prefs.homeWebhook = hook
                onChanged()
                toast(context, "সেভ হয়েছে")
            }
        }) { Text("সেভ করো") }
        Text(
            "\"সব লাইট অন করো\" বললে এই লিংকে GET অনুরোধ যায়। লিংকে {device} {room} {state} বসানো যায় (state = on/off)। " +
                "যেমন IFTTT: https://maker.ifttt.com/trigger/kotha_{device}_{state}/with/key/তোমার_KEY । " +
                "ফাঁকা থাকলে সিমুলেশন মোড: কিছু আসলে চালু হয় না, শুধু বলে দেয়।",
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

@Composable
private fun CommandHelp(onTry: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("❓ কী কী বলা যায়") }
    if (!open) return
    val groups = listOf(
        "সময় ও তারিখ" to listOf("এখন কয়টা বাজে", "আজ কত তারিখ"),
        "ক্লিপবোর্ড" to listOf("ক্লিপবোর্ড পড়ো", "এটা বাংলায় বলো"),
        "নোট ও ব্রিফিং" to listOf("নোট দেখাও", "আজকের ব্রিফিং দাও"),
        "মজা" to listOf("একটা জোকস বলো")
    )
    AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton(onClick = { open = false }) { Text("বন্ধ") } },
        title = { Text("ভয়েস কমান্ড") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                groups.forEach { (title, commands) ->
                    Text(title)
                    commands.forEach { command ->
                        TextButton(onClick = { open = false; onTry(command) }) { Text("▶ ${command}") }
                    }
                }
                Text("নিজে বলে দেখুন: \"নোট লিখো ...\", \"১০ মিনিট পর মনে করিয়ে দিও\"")
            }
        }
    )
}

@Composable
private fun HabitCard(prefs: Prefs, refresh: Int) {
    var budgetText by remember { mutableStateOf(prefs.dailyBudget.toString()) }
    val water = remember(refresh) { prefs.waterGlasses }
    val spent = remember(refresh) { prefs.todayExpense }
    val study = remember(refresh) { prefs.studyMinutesToday() }
    val budget = budgetText.toIntOrNull() ?: 0
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("🎯 আজকের লক্ষ্য")
        GoalBar("পানি: ${water}/৮ গ্লাস", water / 8f)
        GoalBar("পড়ার সেশন: ${study}/৬০ মিনিট", study / 60f)
        GoalBar("খরচ: ${spent}/${budget} টাকা", if (budget > 0) spent / budget.toFloat() else 0f)
        if (budget > 0 && spent > budget) Text("⚠️ আজকের বাজেট পার হয়ে গেছে!")
        OutlinedTextField(
            value = budgetText,
            onValueChange = {
                budgetText = it.filter { c -> c.isDigit() }.take(7)
                prefs.dailyBudget = budgetText.toIntOrNull() ?: 0
            },
            label = { Text("দৈনিক বাজেট (টাকা)") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun GoalBar(label: String, fraction: Float) {
    Text(label)
    androidx.compose.material3.LinearProgressIndicator(
        progress = fraction.coerceIn(0f, 1f),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun LiveChips(pal: Pal) {
    val end = UiState.timerEnd
    val start = UiState.stopwatchStart
    var now by remember { mutableStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(end, start) {
        // টাইমার শেষ হয়ে গেলে আর ঘড়ি চালিয়ে পর্দা নতুন করে আঁকা হয় না
        now = android.os.SystemClock.elapsedRealtime()
        while (start > 0L || (end > 0L && now < end + 1000L)) {
            now = android.os.SystemClock.elapsedRealtime()
            delay(500)
        }
    }
    fun clock(seconds: Long): String = BanglaBrain.toBnDigits(
        String.format(java.util.Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (UiState.useStreak > 0) {
            TextButton(onClick = {}) { Text("🔥 ${BanglaBrain.toBnDigits(UiState.useStreak.toString())} দিন", color = pal.text) }
        }
        if (end > 0L) {
            val left = ((end - now + 999L) / 1000L).coerceAtLeast(0L)
            TextButton(onClick = { UiState.timerEnd = 0L }) {
                Text(if (left > 0L) "⏳ ${clock(left)} ✕" else "⏰ টাইমার শেষ ✕", color = pal.cyan)
            }
        }
        if (start > 0L) {
            TextButton(onClick = { UiState.stopwatchStart = 0L }) {
                Text("⏱ ${clock(((now - start) / 1000L).coerceAtLeast(0L))} ✕", color = pal.pink)
            }
        }
    }
}

@Composable
private fun TranscriptBox(pal: Pal, onMute: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val you = UiState.chat.lastOrNull { it.you }?.text ?: "…"
    val last = UiState.chat.lastOrNull { !it.you }
    val kotha = last?.text ?: "…"
    Column(
        Modifier.fillMaxWidth()
            .background(pal.card, RoundedCornerShape(18.dp))
            .border(1.dp, pal.cyan.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("TRANSCRIPT", color = pal.cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text("তুমি: ${you}", color = pal.text, fontSize = 13.sp, maxLines = 3)
        Text("কথা AI: ${kotha}", color = pal.text, fontSize = 14.sp, maxLines = 6)
        last?.html?.let { PlayGameButton(it); StudioButton(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = {
                val board = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                board.setPrimaryClip(android.content.ClipData.newPlainText("kotha", last?.html ?: kotha))
            }) { Text("কপি") }
            TextButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, last?.html ?: kotha)
                context.startActivity(android.content.Intent.createChooser(send, "শেয়ার"))
            }) { Text("শেয়ার") }
            TextButton(onClick = {
                UiState.muted = !UiState.muted
                if (UiState.muted) onMute()
            }) { Text(if (UiState.muted) "🔇 মিউট" else "🔊 সাউন্ড") }
        }
    }
}

@Composable
private fun NewsDialog(onSpeak: (String) -> Unit) {
    var news by remember { mutableStateOf<List<String>>(emptyList()) }
    var note by remember { mutableStateOf("খবর আনছি…") }
    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { PhoneTools.fetchHeadlines(6, "কৃত্রিম বুদ্ধিমত্তা OR প্রযুক্তি") }
        if (list.isEmpty()) {
            news = listOf(
                "AI-এর দেওয়া গুরুত্বপূর্ণ তথ্য অন্য উৎস থেকে মিলিয়ে নিন।",
                "অচেনা লিংকে ক্লিক করার আগে যাচাই করুন।",
                "OTP বা পাসওয়ার্ড কাউকে বলবেন না।"
            )
            note = "অফলাইন টিপস (এগুলো তাজা খবর নয়)"
        } else {
            news = list
            note = "গুগল নিউজ থেকে AI ও প্রযুক্তি"
        }
    }
    AlertDialog(
        onDismissRequest = { UiState.showNews = false },
        confirmButton = { TextButton(onClick = { onSpeak("${note}। ${news.joinToString("। ")}") }) { Text("🔊 পড়ে শোনাও") } },
        dismissButton = { TextButton(onClick = { UiState.showNews = false }) { Text("বন্ধ") } },
        title = { Text("📰 তথ্য প্যানেল") },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(note, fontSize = 11.sp)
                news.forEach { Text("• ${it}") }
            }
        }
    )
}

private fun loadPhoto(context: android.content.Context, uri: android.net.Uri): android.graphics.Bitmap? {
    return try {
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.graphics.ImageDecoder.decodeBitmap(
                android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
            ) { decoder, info, _ ->
                decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                // লম্বা দিক ১৮০০px: আগের চেয়ে ঝকঝকে, আবার মেমোরিও নিরাপদ
                val big = maxOf(info.size.width, info.size.height)
                if (big > 1800) {
                    decoder.setTargetSize(maxOf(1, info.size.width * 1800 / big), maxOf(1, info.size.height * 1800 / big))
                }
            }
        } else {
            val options = android.graphics.BitmapFactory.Options()
            options.inSampleSize = 2
            context.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, options)
            }
        }
    } catch (e: Exception) {
        null
    }
}

private fun editPhoto(source: android.graphics.Bitmap, prompt: String): android.graphics.Bitmap? {
    fun n(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFC)
    val p = n(captionPattern.replace(prompt, ""))
    fun has(vararg keys: String): Boolean = keys.any { n(it) in p }
    var changed = false
    var base = source
    if (has("ক্রপ", "crop")) {
        val side = minOf(base.width, base.height)
        base = android.graphics.Bitmap.createBitmap(base, (base.width - side) / 2, (base.height - side) / 2, side, side)
        changed = true
    }
    if (has("রোটেট", "ঘোরাও", "ঘুরাও", "rotate")) {
        val turn = android.graphics.Matrix()
        turn.postRotate(90f)
        base = android.graphics.Bitmap.createBitmap(base, 0, 0, base.width, base.height, turn, true)
        changed = true
    }
    if (has("ঝাপসা", "ব্লার", "blur")) {
        val small = android.graphics.Bitmap.createScaledBitmap(base, maxOf(1, base.width / 12), maxOf(1, base.height / 12), true)
        base = android.graphics.Bitmap.createScaledBitmap(small, base.width, base.height, true)
        changed = true
    }
    val matrix = android.graphics.ColorMatrix()
    fun apply(values: FloatArray) {
        matrix.postConcat(android.graphics.ColorMatrix(values))
        changed = true
    }
    fun tone(r: Float, g: Float, b: Float, shift: Float) {
        apply(floatArrayOf(r, 0f, 0f, 0f, shift, 0f, g, 0f, 0f, shift, 0f, 0f, b, 0f, shift, 0f, 0f, 0f, 1f, 0f))
    }
    fun saturation(amount: Float) {
        val s = android.graphics.ColorMatrix()
        s.setSaturation(amount)
        matrix.postConcat(s)
        changed = true
    }
    if (has("সাদা-কালো", "সাদা কালো", "grayscale", "black and white")) saturation(0f)
    if (has("রঙিন", "saturation", "স্যাচুরেশন")) saturation(1.5f)
    if (has("সিনেমাটিক", "cinematic")) {
        saturation(0.85f)
        tone(1.15f, 1.03f, 1.05f, -18f)
    }
    if (has("নিয়ন", "neon")) {
        saturation(2f)
        tone(1.18f, 0.95f, 1.35f, -12f)
    }
    if (has("ভিন্টেজ", "ভিনটেজ", "সেপিয়া", "vintage", "sepia")) {
        saturation(0f)
        tone(1.1f, 0.95f, 0.75f, 10f)
    }
    if (has("উজ্জ্বল", "bright")) tone(1f, 1f, 1f, 35f)
    if (has("অন্ধকার", "dark")) tone(1f, 1f, 1f, -35f)
    if (has("কনট্রাস্ট", "contrast")) tone(1.35f, 1.35f, 1.35f, -45f)
    if (has("উষ্ণ", "warm")) tone(1.15f, 1.03f, 0.88f, 0f)
    if (has("কুল", "শীতল", "cool")) tone(0.9f, 1f, 1.15f, 0f)
    if (has("উল্টো রং", "invert")) tone(-1f, -1f, -1f, 255f)

    val out = android.graphics.Bitmap.createBitmap(base.width, base.height, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
    canvas.drawBitmap(base, 0f, 0f, paint)
    if (has("সিনেমাটিক", "cinematic")) {
        val bar = android.graphics.Paint().apply { color = android.graphics.Color.BLACK }
        val h = out.height * 0.08f
        canvas.drawRect(0f, 0f, out.width.toFloat(), h, bar)
        canvas.drawRect(0f, out.height - h, out.width.toFloat(), out.height.toFloat(), bar)
    }
    val found = captionPattern.find(prompt)
    if (found != null) {
        val words = found.groupValues[1].trim()
        val mark = found.value.startsWith("ওয়াটারমার্ক") || found.value.startsWith("watermark", ignoreCase = true)
        val ink = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        ink.color = android.graphics.Color.WHITE
        ink.textSize = out.width / (if (mark) 28f else 16f)
        ink.textAlign = if (mark) android.graphics.Paint.Align.RIGHT else android.graphics.Paint.Align.CENTER
        ink.setShadowLayer(8f, 2f, 2f, android.graphics.Color.BLACK)
        // লম্বা লেখা ছবির বাইরে যেন না যায়
        val wide = ink.measureText(words)
        if (wide > out.width * 0.92f) ink.textSize *= out.width * 0.92f / wide
        if (mark) ink.alpha = 170
        canvas.drawText(words, if (mark) out.width * 0.96f else out.width / 2f, out.height - out.width / 16f, ink)
        changed = true
    }
    return if (changed) out else null
}

private fun savePhoto(context: android.content.Context, bitmap: android.graphics.Bitmap): android.net.Uri? {
    if (android.os.Build.VERSION.SDK_INT < 29) return null
    val resolver = context.contentResolver
    var target: android.net.Uri? = null
    return try {
        val values = android.content.ContentValues()
        values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "kotha_${System.currentTimeMillis()}.jpg")
        values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/KothaAI")
        target = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        val output = target?.let { resolver.openOutputStream(it) } ?: throw java.io.IOException("open failed")
        output.use { check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)) }
        target
    } catch (e: Exception) {
        target?.let { resolver.delete(it, null, null) }
        null
    }
}

/** কপি/শেয়ারের অস্থায়ী ফাইল; FileProvider-এর আগের updates/ পথের ভেতরেই থাকে */
private fun mediaCache(context: Context): java.io.File =
    java.io.File(context.cacheDir, "updates/media").apply { mkdirs() }

private fun providerUri(context: Context, file: java.io.File): Uri =
    androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.updates", file)

/** পুরোনো অস্থায়ী ফাইল মুছে শুধু শেষ কয়েকটা রাখে */
private fun trimMediaCache(dir: java.io.File, prefix: String, keep: Int) {
    dir.listFiles()
        ?.filter { it.name.startsWith(prefix) }
        ?.sortedByDescending { it.lastModified() }
        ?.drop(keep)
        ?.forEach { it.delete() }
}

/** গ্যালারিতে না রেখেই কপি/শেয়ার করার জন্য ছবি */
private fun cachePhoto(context: Context, bitmap: android.graphics.Bitmap): Uri? =
    try {
        val dir = mediaCache(context)
        val file = java.io.File(dir, "photo_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)) }
        trimMediaCache(dir, "photo_", 6)
        providerUri(context, file)
    } catch (e: Exception) {
        null
    }

private fun cacheVideo(context: Context, source: Uri): Uri? =
    try {
        val dir = mediaCache(context)
        val type = context.contentResolver.getType(source)
        val extension = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: "mp4"
        val file = java.io.File(dir, "video_${System.currentTimeMillis()}.${extension}")
        val input = context.contentResolver.openInputStream(source) ?: throw java.io.IOException("open failed")
        input.use { from -> file.outputStream().use { to -> from.copyTo(to) } }
        trimMediaCache(dir, "video_", 1)
        providerUri(context, file)
    } catch (e: Exception) {
        null
    }

private fun copyMedia(context: Context, uri: Uri, done: String) {
    try {
        val board = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        board.setPrimaryClip(android.content.ClipData.newUri(context.contentResolver, "Kotha AI", uri))
        toast(context, done)
    } catch (e: Exception) {
        toast(context, "কপি করা গেল না")
    }
}

private fun shareMedia(context: android.content.Context, uri: android.net.Uri, type: String): Boolean =
    try {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType(type)
            .putExtra(android.content.Intent.EXTRA_STREAM, uri)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newUri(context.contentResolver, "Kotha AI", uri)
        context.startActivity(android.content.Intent.createChooser(send, "শেয়ার"))
        true
    } catch (e: Exception) {
        false
    }

/** আগে/পরে ছবির ঝকঝকে প্রিভিউ কার্ড */
@Composable
private fun PhotoCard(picture: android.graphics.Bitmap, tag: String, maxHeight: Dp) {
    val shape = RoundedCornerShape(18.dp)
    val image = remember(picture) { picture.asImageBitmap() }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black)
            .border(1.5.dp, Color.White.copy(alpha = 0.22f), shape)
    ) {
        Image(
            bitmap = image,
            contentDescription = tag,
            modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High
        )
        MediaTag(tag, Modifier.align(Alignment.TopStart))
        MediaTag("${picture.width}×${picture.height}", Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun MediaTag(text: String, modifier: Modifier) {
    Text(
        text,
        modifier
            .padding(8.dp)
            .background(Color(0xB3000000), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold
    )
}

@Composable
private fun MediaButton(label: String, accent: Color, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(accent.copy(alpha = if (enabled) 0.24f else 0.08f), shape)
            .border(1.dp, accent.copy(alpha = if (enabled) 0.85f else 0.3f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White.copy(alpha = if (enabled) 1f else 0.5f), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** এক চাপে কপি, সেভ, শেয়ার */
@Composable
private fun MediaActions(busy: Boolean, onCopy: () -> Unit, onSave: () -> Unit, onShare: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MediaButton("📋 কপি", Color(0xFF00E5FF), !busy, Modifier.weight(1f), onCopy)
        MediaButton("💾 সেভ", Color(0xFF00E676), !busy, Modifier.weight(1f), onSave)
        MediaButton("📤 শেয়ার", Color(0xFFFF2E93), !busy, Modifier.weight(1f), onShare)
    }
}

// ---------------- HTML গেম: জ্বলজ্বলে প্লে বোতাম আর ফুল-স্ক্রিন WebView ----------------

@Composable
private fun PlayGameButton(html: String) {
    var open by remember(html) { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition()
    val glow by pulse.animateFloat(
        initialValue = 0.2f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse)
    )
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(3.dp, Color(0xFF00E5FF).copy(alpha = glow), shape)
            .padding(5.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF7C4DFF), Color(0xFFFF2E93))))
            .clickable { open = true }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("🎮 গেমটি খেলুন (Play Game)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
    if (open) GameDialog(html) { open = false }
}

@Composable
private fun GameDialog(html: String, onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            TextButton(onClick = onClose) { Text("✖ বন্ধ করুন", color = Color.White, fontSize = 16.sp) }
            AndroidView(
                factory = { context ->
                    android.webkit.WebView(context).apply {
                        layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.blockNetworkLoads = true
                        // খেলার সময় পাতা টানাটানি, লম্বা চাপে মেনু আর স্ক্রিন বন্ধ হওয়া আটকানো
                        setBackgroundColor(android.graphics.Color.BLACK)
                        overScrollMode = android.view.View.OVER_SCROLL_NEVER
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        isHapticFeedbackEnabled = false
                        keepScreenOn = true
                        setOnLongClickListener { true }
                        // গেম থেকে অন্য পাতায় যাওয়া বন্ধ
                        webViewClient = object : android.webkit.WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: android.webkit.WebView,
                                request: android.webkit.WebResourceRequest
                            ): Boolean = true
                        }
                        // গেমের alert()/confirm() দেখানোর জন্য
                        webChromeClient = android.webkit.WebChromeClient()
                        addJavascriptInterface(KothaGameBridge(), "KothaBridge")
                        // নিজস্ব ঠিকানা না দিলে localStorage (হাই-স্কোর) গেম ভেঙে দেয়
                        loadDataWithBaseURL("https://game.kotha.invalid/", html, "text/html", "UTF-8", null)
                    }
                },
                onRelease = { it.destroy() },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

// ---------------- Gemini-ধাঁচের চ্যাট (স্টুডিও আর গেম বিল্ডার) ----------------

private val ChatBg = Color(0xFF0E0F13)
private val ChatSurface = Color(0xFF1E1F26)

/** ভিডিওর প্রিভিউ ইফেক্ট (ভিডিও ফাইল বদলায় না) */
private data class VideoLook(val tint: Long = 0L, val gray: Boolean = false, val caption: String = "")

private data class ChatMsg(
    val id: Long,
    val you: Boolean,
    val text: String,
    val before: android.graphics.Bitmap? = null,
    val photo: android.graphics.Bitmap? = null,
    val video: Uri? = null,
    val look: VideoLook = VideoLook(),
    val html: String? = null,
    val spoken: Boolean = false // AI-এর লম্বা উত্তর: শোনাও/কপি বোতাম
)

/** এক চ্যাটের অবস্থা; স্ক্রিন বন্ধ করে আবার খুললেও থাকে */
private class ChatSession(val kind: String) {
    var store: Prefs? = null
    var openOther: (ChatThread) -> Unit = {}
    var threadId = newId()
        private set
    val messages = mutableStateListOf<ChatMsg>()
    var draft by mutableStateOf("")
    var mode by mutableStateOf("")
    var busy by mutableStateOf(false)
    var pendingPhoto by mutableStateOf<android.graphics.Bitmap?>(null)
    var pendingVideo by mutableStateOf<Uri?>(null)
    var original by mutableStateOf<android.graphics.Bitmap?>(null)
    var current by mutableStateOf<android.graphics.Bitmap?>(null)
    var video by mutableStateOf<Uri?>(null)
    var look by mutableStateOf(VideoLook())
    var activeVideo by mutableStateOf(0L)
    var lastHtml: String? = null
    private var lastId = 0L

    fun say(
        you: Boolean,
        text: String,
        before: android.graphics.Bitmap? = null,
        photo: android.graphics.Bitmap? = null,
        video: Uri? = null,
        look: VideoLook = VideoLook(),
        html: String? = null,
        spoken: Boolean = false
    ) {
        lastId += 1
        messages.add(ChatMsg(lastId, you, text, before, photo, video, look, html, spoken))
        if (video != null && !you) activeVideo = lastId
        store?.saveChat(threadId, kind, messages.map { ChatLine(it.you, it.text, it.html, it.spoken) })
        // মেমোরি বাঁচাতে শুধু শেষ ৮টা ছবিওয়ালা মেসেজে ছবি থাকে
        val withPhoto = messages.indices.filter { messages[it].photo != null }
        withPhoto.dropLast(8).forEach { i ->
            messages[i] = messages[i].copy(before = null, photo = null, text = "পুরোনো ছবি সরানো হয়েছে")
        }
    }

    // AI আর গেম চ্যাটের আইডি যেন কখনো এক না হয়
    private fun newId() = System.currentTimeMillis() * 10 + (if (kind == "GAME") 1 else 0)

    fun open(t: ChatThread) {
        clear()
        threadId = t.id
        t.lines.forEach {
            lastId += 1
            messages.add(ChatMsg(lastId, it.you, it.text, html = it.html, spoken = it.spoken))
        }
        lastHtml = t.lines.lastOrNull { it.html != null }?.html
    }

    fun clear() {
        threadId = newId()
        messages.clear()
        draft = ""
        mode = ""
        pendingPhoto = null
        pendingVideo = null
        original = null
        current = null
        video = null
        look = VideoLook()
        lastHtml = null
    }
}

@Composable
private fun RoundIcon(glyph: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(if (enabled) color else color.copy(alpha = 0.35f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, fontSize = 18.sp, color = Color.White)
    }
}

@Composable
private fun HistoryDialog(store: Prefs, onPick: (ChatThread) -> Unit, onDeleted: (Long) -> Unit, onClose: () -> Unit) {
    var chats by remember { mutableStateOf(store.chats()) }
    var renaming by remember { mutableStateOf<ChatThread?>(null) }
    var doomed by remember { mutableStateOf(0L) }
    var name by remember { mutableStateOf("") }
    val dates = remember { java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale("bn", "BD")) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("🕒 চ্যাট হিস্ট্রি") },
        text = {
            if (chats.isEmpty()) Text("এখনো কোনো চ্যাট সেভ হয়নি।")
            else LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chats, key = { it.id }) { t ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable { onPick(t) }
                            .padding(12.dp)
                    ) {
                        Text(t.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
                        Text("${if (t.kind == "GAME") "🎮 গেম" else "🎨 AI"} · ${dates.format(java.util.Date(t.time))}", fontSize = 12.sp, color = Color(0xFFC4C4D4))
                        Row {
                            TextButton(onClick = { name = t.title; renaming = t }) { Text("✏️ রিনেম") }
                            TextButton(onClick = {
                                if (doomed != t.id) doomed = t.id
                                else {
                                    store.deleteChat(t.id)
                                    onDeleted(t.id)
                                    chats = store.chats()
                                }
                            }) { Text(if (doomed == t.id) "নিশ্চিত মুছবো?" else "🗑 ডিলিট", color = Color(0xFFFF8A80)) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("বন্ধ") } }
    )

    renaming?.let { t ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("নতুন নাম") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    store.renameChat(t.id, name)
                    chats = store.chats()
                    renaming = null
                }) { Text("সেভ") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("বাদ") } }
        )
    }
}

@Composable
private fun ChatChip(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Text(
        label,
        Modifier
            .clip(shape)
            .background(ChatSurface)
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        fontSize = 13.sp,
        color = Color.White
    )
}

@Composable
private fun GeminiChat(
    pal: Pal,
    title: String,
    session: ChatSession,
    greeting: String,
    hint: String,
    busyText: String,
    starters: List<Pair<String, () -> Unit>>,
    icon: String = "✨",
    onClose: () -> Unit,
    onSend: () -> Unit,
    attach: @Composable () -> Unit,
    aboveInput: @Composable () -> Unit,
    message: @Composable (ChatMsg) -> Unit
) {
    val context = LocalContext.current
    BackHandler { onClose() }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val words = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
        words?.firstOrNull()?.let { session.draft = it }
    }
    val list = rememberLazyListState()
    var history by remember { mutableStateOf(false) }
    LaunchedEffect(session.messages.size, session.busy) {
        val count = session.messages.size + if (session.busy) 1 else 0
        if (count > 0) list.animateScrollToItem(count - 1)
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = pal.pink, onPrimary = Color.White, secondary = pal.cyan,
            background = ChatBg, onBackground = Color.White, surface = ChatSurface, onSurface = Color.White
        )
    ) {
        val store = session.store
        if (history && store != null) {
            HistoryDialog(
                store,
                onPick = {
                    history = false
                    if (it.kind == session.kind) session.open(it) else session.openOther(it)
                },
                onDeleted = { if (it == session.threadId) session.clear() },
                onClose = { history = false }
            )
        }
        // pointerInput: পেছনের ড্যাশবোর্ডে যেন চাপ না পড়ে
        Surface(
            color = ChatBg,
            contentColor = Color.White,
            modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text("✖ বন্ধ", color = Color.White) }
                    Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
                    TextButton(onClick = { history = true }, enabled = !session.busy) { Text("🕒", fontSize = 18.sp) }
                    TextButton(onClick = { session.clear() }, enabled = !session.busy) { Text("＋ নতুন", color = pal.cyan) }
                }
                if (session.messages.isEmpty() && !session.busy) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                    ) {
                        Box(
                            Modifier.size(76.dp).background(pal.cyan.copy(alpha = 0.18f), RoundedCornerShape(50)),
                            contentAlignment = Alignment.Center
                        ) { Text(icon, fontSize = 34.sp) }
                        Text(greeting, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        starters.forEach { (label, action) -> ChatChip(label, action) }
                    }
                } else {
                    LazyColumn(
                        state = list,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(session.messages, key = { it.id }, contentType = { it.you }) { item -> message(item) }
                        if (session.busy) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(20.dp), color = pal.cyan, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(busyText, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
                aboveInput()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                        .background(ChatSurface, RoundedCornerShape(30.dp))
                        .padding(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    attach()
                    BasicTextField(
                        value = session.draft,
                        onValueChange = { session.draft = it },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 11.dp),
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(pal.cyan),
                        maxLines = 4,
                        decorationBox = { field ->
                            Box {
                                if (session.draft.isEmpty()) Text(hint, color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp)
                                field()
                            }
                        }
                    )
                    RoundIcon("🎤", ChatBg) {
                        try {
                            speech.launch(
                                Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                            )
                        } catch (e: ActivityNotFoundException) {
                            toast(context, "এই ফোনে ভয়েস টাইপিং পাওয়া গেল না")
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    RoundIcon("➤", pal.pink, enabled = !session.busy, onClick = onSend)
                }
            }
        }
    }
}

/** কার কথা অনুযায়ী বাবল: ব্যবহারকারী ডানে, কথা AI বাঁয়ে */
@Composable
private fun ChatBubble(msg: ChatMsg, content: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.you) Arrangement.End else Arrangement.Start) {
        Column(
            if (msg.you) Modifier.fillMaxWidth(0.82f).background(ChatSurface, RoundedCornerShape(20.dp)).padding(12.dp)
            else Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

// ---------------- AI স্টুডিও চ্যাট ----------------

/** মুখে বলা "লেখা ঈদ মোবারক" বা "ঈদ মোবারক লেখো"-কে "লেখা: ঈদ মোবারক" বানায় */
private fun studioCommand(words: String): String {
    val text = words.trim()
    if (hasCaption(text) || BanglaBrain.has(text, "লেখা পড়", "আইডিয়া", "ক্যাপশন")) return text
    Regex("^(?:লেখা|লেখো|লিখো)\\s+(.+)$").find(text)?.let { return "লেখা: ${it.groupValues[1]}" }
    Regex("^(.+?)\\s+(?:লেখো|লিখো|লিখে দাও)$").find(text)?.let { return "লেখা: ${it.groupValues[1]}" }
    return text
}

private val captionPattern = Regex("(?:লেখা|ক্যাপশন|caption|text|ওয়াটারমার্ক|watermark)\\s*:\\s*(.+)", RegexOption.IGNORE_CASE)

private fun hasCaption(text: String): Boolean = captionPattern.containsMatchIn(text)

private fun isUndo(text: String): Boolean =
    !hasCaption(text) && text.length < 30 && BanglaBrain.has(text, "আসল", "রিসেট", "reset", "আগের মতো")

/** ক্রপের অনুপাত থাকলে আগে কেটে তারপর বাকি এডিট; কিছুই না বুঝলে null */
private fun applyPhoto(source: android.graphics.Bitmap, command: String): android.graphics.Bitmap? {
    val ratio = when {
        "9:16" in command -> 9 to 16
        "16:9" in command -> 16 to 9
        "1:1" in command -> 1 to 1
        else -> null
    }
    val base = if (ratio == null) source else cropRatio(source, ratio.first, ratio.second)
    return editPhoto(base, command) ?: if (ratio == null) null else base
}

/** নতুন ভিডিও ইফেক্ট; কিছু না বুঝলে null */
private fun videoLook(old: VideoLook, command: String): VideoLook? {
    var look = old
    var changed = false
    val caption = captionPattern.find(command)?.groupValues?.get(1)?.trim()
    val words = captionPattern.replace(command, "")
    val tint = when {
        BanglaBrain.has(words, "ভিন্টেজ", "ভিনটেজ", "সেপিয়া", "vintage", "sepia") -> 0x55A0702AL
        BanglaBrain.has(words, "সিনেমাটিক", "cinematic") -> 0x33004D66L
        BanglaBrain.has(words, "নিয়ন", "neon") -> 0x40D500F9L
        BanglaBrain.has(words, "উষ্ণ", "warm") -> 0x40FF8A00L
        BanglaBrain.has(words, "কুল", "শীতল", "cool") -> 0x40007BFFL
        BanglaBrain.has(words, "অন্ধকার", "dark") -> 0x66000000L
        BanglaBrain.has(words, "উজ্জ্বল", "bright") -> 0x30FFFFFFL
        else -> null
    }
    if (tint != null) {
        look = look.copy(tint = tint)
        changed = true
    }
    if (BanglaBrain.has(words, "সাদা-কালো", "সাদা কালো", "grayscale", "black and white")) {
        look = look.copy(gray = true)
        changed = true
    }
    if (caption != null) {
        look = look.copy(caption = caption)
        changed = true
    }
    return if (changed) look else null
}

private fun saveVideo(context: Context, source: Uri): Uri? {
    if (Build.VERSION.SDK_INT < 29) return null
    val resolver = context.contentResolver
    var target: Uri? = null
    return try {
        val values = android.content.ContentValues()
        values.put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, "kotha_${System.currentTimeMillis()}")
        values.put(android.provider.MediaStore.Video.Media.MIME_TYPE, resolver.getType(source) ?: "video/mp4")
        values.put(android.provider.MediaStore.Video.Media.RELATIVE_PATH, "Movies/KothaAI")
        target = resolver.insert(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        val output = target?.let { resolver.openOutputStream(it) }
        val input = resolver.openInputStream(source)
        if (input == null || output == null) throw java.io.IOException("open failed")
        input.use { from -> output.use { to -> from.copyTo(to) } }
        target
    } catch (e: Exception) {
        target?.let { resolver.delete(it, null, null) }
        null
    }
}

private fun videoThumbnail(context: Context, uri: Uri): android.graphics.Bitmap? {
    val retriever = android.media.MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.getFrameAtTime(1_000_000L)?.let { frame ->
            if (frame.width <= 960) frame
            else android.graphics.Bitmap.createScaledBitmap(frame, 960, maxOf(1, frame.height * 960 / frame.width), true)
        }
    } catch (e: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (e: Exception) {
            // কিছু ফোনে release() exception দেয়
        }
    }
}

@Composable
private fun VideoPreview(uri: Uri, look: VideoLook, active: Boolean, onActivate: () -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val frame = Modifier.fillMaxWidth().clip(shape).background(Color.Black).border(1.5.dp, Color.White.copy(alpha = 0.22f), shape)
    if (!active) {
        val thumb by produceState<ImageBitmap?>(null, uri) {
            value = withContext(Dispatchers.IO) { videoThumbnail(context, uri)?.asImageBitmap() }
        }
        Box(frame.height(180.dp).clickable { onActivate() }, contentAlignment = Alignment.Center) {
            thumb?.let {
                Image(it, "ভিডিওর প্রিভিউ", Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.High)
            }
            MediaTag("▶ ভিডিও দেখুন", Modifier.align(Alignment.Center))
        }
        return
    }
    Box(frame.height(280.dp)) {
        androidx.compose.runtime.key(uri, look.gray) {
            if (look.gray) GrayVideo(uri) else
                AndroidView(
                    factory = { ctx ->
                        android.widget.VideoView(ctx).apply {
                            val controls = android.widget.MediaController(ctx)
                            controls.setAnchorView(this)
                            setMediaController(controls)
                            setVideoURI(uri)
                            start()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
        }
        Box(Modifier.fillMaxSize().background(Color(look.tint)))
        if (look.caption.isNotEmpty()) {
            Text(
                look.caption,
                Modifier.align(Alignment.TopCenter).background(Color(0x99000000)).padding(8.dp),
                color = Color.White, fontWeight = FontWeight.Bold
            )
        }
    }
}

private val studioModes = listOf(
    "✍️ লেখালেখি" to "লেখালেখি: ",
    "💻 কোডিং" to "কোডিং: ",
    "📚 টিউটর" to "পড়াশোনা: ",
    "📝 সারাংশ" to "সারাংশ: ",
    "💡 প্ল্যান" to "প্ল্যান: ",
    "ছবির ক্যাপশন" to "একটা সুন্দর ছবির ক্যাপশন লেখো: ",
    "ইউটিউব স্ক্রিপ্ট" to "একটা ইউটিউব স্ক্রিপ্ট লেখো, বিষয়: ",
    "স্টাডি প্ল্যান" to "আমার জন্য একটা স্টাডি প্ল্যান বানাও, বিষয়: ",
    "ইমেইল" to "একটা ভদ্র ইমেইল লিখে দাও, বিষয়: ",
    "গল্প লেখো" to "একটা ছোট গল্প লেখো, বিষয়: "
)

@Composable
private fun AiStudioChat(pal: Pal, session: ChatSession, scope: CoroutineScope, commands: Commands, onSpeak: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var attachMenu by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            session.mode = ""
            if (context.contentResolver.getType(uri)?.startsWith("video") == true) {
                session.pendingPhoto = null
                session.pendingVideo = uri
            } else {
                session.busy = true
                scope.launch {
                    val bitmap = withContext(Dispatchers.IO) { runCatching { loadPhoto(context, uri) }.getOrNull() }
                    session.busy = false
                    if (bitmap == null) {
                        session.say(false, "ছবিটি খোলা গেল না। আরেকটা দিন।")
                    } else {
                        session.pendingVideo = null
                        session.pendingPhoto = bitmap
                    }
                }
            }
        }
    }

    fun askPhoto(bitmap: android.graphics.Bitmap, question: String, offline: String) {
        session.busy = true
        scope.launch {
            val answer = withContext(Dispatchers.IO) {
                val prefs = Prefs(context.applicationContext)
                if (prefs.apiKey.isEmpty() || !PhoneTools.isOnline(context.applicationContext)) {
                    offline
                } else {
                    val bytes = java.io.ByteArrayOutputStream()
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bytes)
                    val image = android.util.Base64.encodeToString(bytes.toByteArray(), android.util.Base64.NO_WRAP)
                    AiClient.ask(
                        prefs.apiUrl, prefs.apiKey, prefs.apiModel, question, null, prefs.personality, false,
                        task = "বাংলায় সরাসরি উত্তর দাও।", image = image, raw = true
                    ).text
                }
            }
            session.busy = false
            session.say(false, answer, spoken = true)
        }
    }

    fun photoReply(words: String, source: android.graphics.Bitmap) {
        val command = studioCommand(words)
        when {
            command.isEmpty() ->
                session.say(false, "ছবি পেয়েছি। কী করব বলুন, বা নিচের স্টাইল থেকে বেছে নিন।")
            isUndo(command) -> {
                val first = session.original ?: source
                session.current = first
                session.say(false, "আসল ছবিতে ফিরে গেলাম।", photo = first)
            }
            !hasCaption(command) && BanglaBrain.has(command, "লেখা পড়", "লেখাগুলো পড়", "ocr") ->
                askPhoto(
                    source,
                    "ছবিতে যে লেখা আছে শুধু সেটুকু হুবহু তুলে দাও। লেখা না থাকলে তা বলো।",
                    "লেখা পড়তে ইন্টারনেট আর সেটিংসে API key লাগবে।"
                )
            !hasCaption(command) && BanglaBrain.has(command, "আইডিয়া", "ক্যাপশন", "আরও সাজাও", "হ্যাশট্যাগ") ->
                askPhoto(
                    source,
                    "এই ছবির জন্য ৩টি এডিট আইডিয়া, ৩টি সোশ্যাল ক্যাপশন আর কিছু হ্যাশট্যাগ দাও।",
                    "অফলাইন টিপস: উজ্জ্বল আর কনট্রাস্ট একটু বাড়িয়ে দেখুন। ক্যাপশন: সুন্দর একটি মুহূর্ত। #স্মৃতি #বাংলাদেশ"
                )
            else -> {
                session.busy = true
                scope.launch {
                    val result = withContext(Dispatchers.Default) { runCatching { applyPhoto(source, command) }.getOrNull() }
                    session.busy = false
                    if (result == null) {
                        session.say(false, "নির্দেশটি বুঝিনি। বলতে পারেন: সাদা-কালো, ভিন্টেজ, উজ্জ্বল, কনট্রাস্ট, উষ্ণ, কুল, ঝাপসা, ঘোরাও, ক্রপ, অথবা লেখা: ঈদ মোবারক")
                    } else {
                        session.current = result
                        session.say(false, "হয়ে গেছে।", before = source, photo = result)
                    }
                }
            }
        }
    }

    fun videoReply(words: String, uri: Uri) {
        val command = studioCommand(words)
        val note = "ভিডিওতে ইফেক্ট শুধু প্রিভিউ: সেভ বা শেয়ার করলে আসল ভিডিওটাই যাবে।"
        val next = if (command.isEmpty() || isUndo(command)) VideoLook() else videoLook(session.look, command)
        if (next == null) {
            session.say(false, "ভিডিওতে প্রিভিউ করা যায়: সাদা-কালো, ভিন্টেজ, উষ্ণ, কুল, অন্ধকার, উজ্জ্বল আর লেখা: আমার ভিডিও")
        } else {
            session.look = next
            session.say(false, note, video = uri, look = next)
        }
    }

    fun textReply(full: String) {
        val history = session.messages.zipWithNext()
            .filter { it.first.you && !it.second.you }
            .takeLast(3)
            .map { it.first.text to it.second.text.take(1500) }
        session.say(true, full)
        session.busy = true
        if ((session.mode.isEmpty() || session.mode == "কোডিং: ") && HtmlApps.kind(full) != null) {
            commands.buildGame(full, null) { answer, html ->
                session.busy = false
                session.say(false, answer, html = html)
            }
        } else {
            commands.studioAsk(full, history) { answer ->
                session.busy = false
                session.say(false, answer, spoken = true)
            }
        }
    }

    fun send(text: String) {
        if (session.busy) return
        val words = text.trim()
        val newPhoto = session.pendingPhoto
        val newVideo = session.pendingVideo
        val noMedia = newPhoto == null && newVideo == null && session.current == null && session.video == null
        if (words.isNotEmpty() && words != BanglaBrain.CAPTION_CHIP && (session.mode.isNotEmpty() || noMedia)) {
            textReply(session.mode + words)
            return
        }
        if (words.isEmpty() && newPhoto == null && newVideo == null) return
        if (newPhoto != null) {
            session.original = newPhoto
            session.current = newPhoto
            session.video = null
            session.pendingPhoto = null
        }
        if (newVideo != null) {
            session.video = newVideo
            session.look = VideoLook()
            session.original = null
            session.current = null
            session.pendingVideo = null
        }
        session.say(true, words, photo = newPhoto, video = newVideo)
        val clip = session.video
        val picture = session.current
        when {
            clip != null -> videoReply(words, clip)
            picture != null && words == BanglaBrain.CAPTION_CHIP ->
                askPhoto(picture, BanglaBrain.CAPTION_PROMPT, BanglaBrain.CAPTION_OFFLINE)
            picture != null -> photoReply(words, picture)
            else -> session.say(false, "আগে + চেপে একটা ছবি বা ভিডিও দিন।")
        }
    }

    var overlay by remember { mutableStateOf<String?>(null) }
    overlay?.let { kind ->
        var words by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { overlay = null },
            title = { Text(if (kind == "লেখা") "ছবিতে বাংলা লেখা" else "ওয়াটারমার্ক") },
            text = { androidx.compose.material3.OutlinedTextField(words, { words = it }) },
            confirmButton = {
                TextButton(enabled = words.isNotBlank(), onClick = {
                    overlay = null
                    send("${kind}: ${words}")
                }) { Text("বসাও") }
            },
            dismissButton = { TextButton(onClick = { overlay = null }) { Text("বাতিল") } }
        )
    }

    GeminiChat(
        pal = pal,
        title = "🎨 AI স্টুডিও",
        session = session,
        greeting = "হাই! আজকে কী তৈরি করব?",
        hint = if (session.mode.isEmpty()) "কিছু লিখুন, বা ছবি/ভিডিও দিন..." else "${session.mode}বিষয়টি লিখুন...",
        busyText = "কাজ করছি…",
        starters = emptyList(),
        onClose = onClose,
        onSend = {
            if (!session.busy) {
                val text = session.draft
                session.draft = ""
                send(text)
            }
        },
        attach = {
            Box {
                RoundIcon("+", ChatBg) { attachMenu = true }
                DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }) {
                    DropdownMenuItem(text = { Text("🖼 ছবি") }, onClick = { attachMenu = false; picker.launch("image/*") })
                    DropdownMenuItem(text = { Text("🎬 ভিডিও") }, onClick = { attachMenu = false; picker.launch("video/*") })
                }
            }
        },
        aboveInput = {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatChip("🖼 ছবি এডিট") { session.mode = ""; picker.launch("image/*") }
                ChatChip("🎬 ভিডিও এডিট") { session.mode = ""; picker.launch("video/*") }
                ChatChip("✨ স্টাইল বদলাও") {
                    session.mode = ""
                    if (session.current == null && session.pendingPhoto == null) {
                        session.say(false, "একটা ছবি দিন, তারপর নিচের স্টাইল থেকে বেছে নিন।")
                        picker.launch("image/*")
                    } else {
                        session.say(false, "নিচের স্টাইল থেকে বেছে নিন।")
                    }
                }
                studioModes.forEach { (label, prefix) ->
                    ChatChip(if (session.mode == prefix) "✓ ${label}" else label) {
                        val typed = session.draft.trim()
                        if (label == "ছবির ক্যাপশন" && (session.current != null || session.pendingPhoto != null)) {
                            session.mode = ""
                            send(BanglaBrain.CAPTION_CHIP)
                        } else if (session.mode == prefix) {
                            session.mode = ""
                        } else if (!session.busy) {
                            session.mode = prefix
                            if (typed.isNotEmpty()) {
                                session.draft = ""
                                send(typed)
                            }
                        }
                        Unit
                    }
                }
            }
            val waitingPhoto = session.pendingPhoto
            if (waitingPhoto != null || session.pendingVideo != null) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (waitingPhoto != null) {
                        androidx.compose.foundation.Image(waitingPhoto.asImageBitmap(), "যোগ করা ছবি", Modifier.size(56.dp))
                    } else {
                        Text("🎬 ভিডিও যোগ হয়েছে", fontSize = 13.sp)
                    }
                    TextButton(onClick = {
                        session.pendingPhoto = null
                        session.pendingVideo = null
                    }) { Text("✕ সরাও") }
                }
            }
            val isVideo = session.pendingVideo != null || (waitingPhoto == null && session.video != null)
            val isPhoto = waitingPhoto != null || (session.pendingVideo == null && session.current != null)
            val tools = when {
                isVideo -> listOf("সিনেমাটিক", "নিয়ন", "সাদা-কালো", "ভিন্টেজ", "উষ্ণ", "কুল", "অন্ধকার", "উজ্জ্বল", "আসল ভিডিও")
                isPhoto -> listOf(
                    BanglaBrain.CAPTION_CHIP, "সিনেমাটিক", "নিয়ন", "✍ বাংলা টেক্সট", "© ওয়াটারমার্ক", "ভিন্টেজ", "সাদা-কালো", "উজ্জ্বল", "কনট্রাস্ট", "উষ্ণ", "কুল",
                    "1:1 প্রোফাইল", "9:16 রিলস", "16:9 ইউটিউব", "AI আইডিয়া", "লেখা পড়ো", "আসল ছবি"
                )
                else -> emptyList()
            }
            if (tools.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tools.forEach { tool ->
                        ChatChip(tool) {
                            when (tool) {
                                "✍ বাংলা টেক্সট" -> overlay = "লেখা"
                                "© ওয়াটারমার্ক" -> overlay = "ওয়াটারমার্ক"
                                else -> send(tool)
                            }
                            Unit
                        }
                    }
                }
            }
        }
    ) { msg ->
        ChatBubble(msg) {
            if (msg.text.isNotEmpty()) Text(msg.text, fontSize = 15.sp)
            var busy by remember { mutableStateOf(false) }
            fun once(work: suspend () -> Unit) {
                if (busy) return
                busy = true
                scope.launch {
                    try {
                        work()
                    } finally {
                        busy = false
                    }
                }
            }
            msg.before?.let { PhotoCard(it, "আগে", 220.dp) }
            msg.photo?.let { picture ->
                PhotoCard(picture, if (msg.before != null) "পরে" else "ছবি", 320.dp)
                if (!msg.you) {
                    MediaActions(
                        busy,
                        onCopy = {
                            once {
                                val uri = withContext(Dispatchers.IO) { cachePhoto(context, picture) }
                                if (uri == null) toast(context, "কপি করা গেল না") else copyMedia(context, uri, "ছবি কপি হয়েছে")
                            }
                        },
                        onSave = {
                            once {
                                val saved = withContext(Dispatchers.IO) { savePhoto(context, picture) }
                                toast(context, if (saved == null) "সেভ করা গেল না (Android 10+ লাগবে)" else "গ্যালারিতে সেভ হয়েছে")
                            }
                        },
                        onShare = {
                            once {
                                val uri = withContext(Dispatchers.IO) { cachePhoto(context, picture) }
                                if (uri == null || !shareMedia(context, uri, "image/jpeg")) toast(context, "শেয়ার করা গেল না")
                            }
                        }
                    )
                }
            }
            msg.video?.let { uri ->
                VideoPreview(uri, msg.look, session.activeVideo == msg.id) { session.activeVideo = msg.id }
                if (!msg.you) {
                    MediaActions(
                        busy,
                        onCopy = {
                            once {
                                val copy = withContext(Dispatchers.IO) { cacheVideo(context, uri) }
                                if (copy == null) toast(context, "কপি করা গেল না") else copyMedia(context, copy, "আসল ভিডিও কপি হয়েছে")
                            }
                        },
                        onSave = {
                            once {
                                val saved = withContext(Dispatchers.IO) { saveVideo(context, uri) }
                                toast(context, if (saved == null) "সেভ করা গেল না (Android 10+ লাগবে)" else "আসল ভিডিও সেভ হয়েছে")
                            }
                        },
                        onShare = {
                            once {
                                if (!shareMedia(context, uri, "video/*")) {
                                    val copy = withContext(Dispatchers.IO) { cacheVideo(context, uri) }
                                    if (copy == null || !shareMedia(context, copy, "video/*")) toast(context, "শেয়ার করা গেল না")
                                }
                            }
                        }
                    )
                }
            }
            msg.html?.let { code ->
                PlayGameButton(code)
                StudioButton(code)
            }
            if (msg.spoken) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChatChip("🔊 শোনাও") { onSpeak(msg.text) }
                    ChatChip("📋 কপি") { copyText(context, msg.text) }
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    val board = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    board.setPrimaryClip(android.content.ClipData.newPlainText("Kotha AI", text))
    toast(context, "কপি হয়েছে")
}

// ---------------- সেভ করা গেম ----------------

@Composable
private fun SavedGamesDialog(prefs: Prefs, onEdit: (SavedGame) -> Unit, onClose: () -> Unit) {
    var games by remember { mutableStateOf(prefs.savedGames()) }
    var renaming by remember { mutableStateOf<SavedGame?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("📂 সেভ করা গেম (${BanglaBrain.toBnDigits(games.size.toString())}/২০)") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (games.isEmpty()) Text("এখনো কোনো গেম সেভ করা নেই। গেম বানিয়ে \"💾 সেভ গেম\" চাপো।")
                games.forEach { game ->
                    if (renaming?.html == game.html) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it.take(40) },
                            label = { Text("নতুন নাম") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row {
                            TextButton(onClick = {
                                if (prefs.renameGame(game.html, newName)) {
                                    games = prefs.savedGames()
                                    renaming = null
                                }
                            }) { Text("ঠিক আছে") }
                            TextButton(onClick = { renaming = null }) { Text("বাতিল") }
                        }
                    } else {
                        Text(game.title, fontWeight = FontWeight.Bold)
                    }
                    PlayGameButton(game.html)
                    Row {
                        TextButton(onClick = { onEdit(game) }) { Text("✏ বদলাও") }
                        TextButton(onClick = { renaming = game; newName = game.title }) { Text("নাম") }
                        TextButton(onClick = {
                            if (deleting == game.html) {
                                prefs.deleteGame(game.html)
                                games = prefs.savedGames()
                                deleting = null
                            } else {
                                deleting = game.html
                            }
                        }) { Text(if (deleting == game.html) "সত্যিই মুছব?" else "মুছো") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("বন্ধ") } }
    )
}

@Composable
private fun SaveGameDialog(prefs: Prefs, html: String, suggestion: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val saved = remember { prefs.savedGames() }
    var name by remember {
        val mine = saved.firstOrNull { it.html == html }?.title
        var free = suggestion
        var n = 2
        while (saved.any { it.title == free }) free = "${suggestion} ${n++}"
        mutableStateOf(mine ?: free)
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("💾 গেম সেভ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("গেমের নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (saved.any { it.title == name.trim() && it.html != html }) {
                    Text("এই নামে একটা গেম আছে। সেভ করলে সেটা বদলে যাবে।", fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                toast(context, if (prefs.saveGame(name, html)) "গেম সেভ হয়েছে" else "সেভ হলো না: তালিকা ভরা বা গেম খুব বড়")
                onClose()
            }) { Text("সেভ করো") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("বাতিল") } }
    )
}

// ---------------- AI গেম বিল্ডার চ্যাট ----------------

@Composable
private fun GameBuilderChat(pal: Pal, session: ChatSession, commands: Commands, onSpeak: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var showSaved by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf<String?>(null) }
    if (showSaved) {
        SavedGamesDialog(
            prefs = prefs,
            onEdit = { game ->
                session.lastHtml = game.html
                session.say(false, "সেভ করা গেম: ${game.title}। কী বদলাতে চাও বলো।", html = game.html)
                showSaved = false
            },
            onClose = { showSaved = false }
        )
    }
    saving?.let { code ->
        val first = session.messages.firstOrNull { it.you }?.text?.take(34) ?: "আমার গেম"
        SaveGameDialog(prefs, code, first) { saving = null }
    }

    fun send(text: String) {
        val words = text.trim()
        if (session.busy || words.isEmpty()) return
        session.say(true, words)
        session.busy = true
        val current = session.lastHtml
        if (current != null && commands.isGameQuestion(words)) {
            commands.gameTalk(words, current) { answer ->
                session.busy = false
                session.say(false, answer)
                onSpeak(answer)
            }
            return
        }
        commands.buildGame(words, current) { answer, html ->
            session.busy = false
            if (html != null) session.lastHtml = html
            session.say(false, answer, html = html)
            onSpeak(answer)
        }
    }

    // যে গেমের পাশের বোতাম চাপা হলো, সেই গেমটাই আপগ্রেড হয়
    fun upgrade(code: String, request: String) {
        if (session.busy) return
        session.lastHtml = code
        send(request)
    }

    GeminiChat(
        pal = pal,
        title = "🎮 গেম স্টুডিও",
        icon = "🎮",
        session = session,
        greeting = "যেকোনো গেমের নাম বলো, বানিয়ে দেবো!",
        hint = "ক্রিকেট, লুডু, 3D জম্বি... যা খুশি বলুন",
        busyText = "গেম বানাচ্ছি… সাড়ে তিন মিনিট পর্যন্ত লাগতে পারে",
        starters = listOf(
            "গাড়ি গেম (রাস্তা ও ঘরবাড়ি)" to "গাড়ি রেসিং গেম বানাও: রাস্তা, ঘরবাড়ি, গাছ, ট্রাফিক, কয়েন আর নাইট্রোসহ",
            "Subway Runner" to "Subway Runner গেম বানাও: ৩ লেন, লাফ, স্লাইড, ট্রেন, কয়েন, ম্যাগনেট আর শিল্ডসহ",
            "Hill Climb" to "Hill Climb গেম বানাও: পাহাড়ি রাস্তা, গ্যাস-ব্রেক, ফুয়েল আর ফ্লিপ বোনাসসহ",
            "Shooting (Battle)" to "Shooting Battle গেম বানাও: জয়স্টিক, ফায়ার, রিলোড, সেফ জোন, শত্রু আর লুটসহ",
            "কালারিং গেম" to "কালারিং গেম বানাও: গাড়ি, ঘর, ফুল আর প্রাণীর ছবি, রং প্যালেট, ব্রাশ, ফিল আর আনডুসহ",
            "Free Fire স্টাইল 3D" to "Free Fire স্টাইল 3D ব্যাটল গেম বানাও: জয়স্টিক, এইম, ফায়ার, রিলোড, ক্রাউচ, সেফ জোন, ঘর, গাছ, ক্রেট আর চলন্ত শত্রুসহ",
            "রাতের ভেজা রাস্তা (বাইক/গাড়ি)" to "রাতের ভেজা রাস্তায় 3D বাইক ও গাড়ি চালানোর গেম বানাও: পানি জমা রাস্তা, হেডলাইট, স্ট্রিট ল্যাম্প, বডি লিন আর টায়ারের দাগসহ",
            "রিকশা গেম (3D)" to "3D রিকশা গেম বানাও: প্যাডেল, ব্রেক, যাত্রী, ভাড়া, বাংলা সাইনবোর্ড আর ঢাকার গলিসহ",
            "ভূতের গেম (টর্চ)" to "ভূতের গেম বানাও: অন্ধকার রাত, টর্চের আলো, পলেস্তারা খসা পুরনো বাড়ি, ধুলো আর ভয়ের শব্দসহ",
            "নৌকার গেম (ঢেউ)" to "নৌকার গেম বানাও: নদীর ঢেউ, পানিতে আকাশের প্রতিফলন, ফেনা, কাঠের নৌকা আর কুয়াশাসহ",
            "3D City Drive" to "3D সিটি ড্রাইভ গেম বানাও: সত্যিকারের 3D শহর, বিল্ডিং, গাছ, ট্রাফিক আর কয়েনসহ",
            "ক্রিকেট" to "ক্রিকেট গেম বানাও: ব্যাটিং, বোলার, রান, ওভার, উইকেট আর স্টেডিয়ামসহ",
            "লুডু" to "লুডু গেম বানাও: ছক্কা, চার রঙের গুটি আর কম্পিউটার প্রতিপক্ষসহ",
            "3D জম্বি সারভাইভাল" to "3D জম্বি সারভাইভাল গেম বানাও: জয়স্টিক, শুট বোতাম, ঢেউয়ে ঢেউয়ে জম্বি আর হেলথ বারসহ"
        ).map { (label, prompt) -> label to { send(prompt) } } +
            listOf("সাপ গেম", "3D কিউব রান", "3D স্পেস শুটার", "কুইজ গেম").map { name -> name to { send(if ("গেম" in name) "${name} বানাও" else "${name} গেম বানাও") } } +
            listOf<Pair<String, () -> Unit>>("📂 সেভ করা গেম" to { showSaved = true }),
        onClose = onClose,
        onSend = {
            if (!session.busy) {
                val text = session.draft
                session.draft = ""
                send(text)
            }
        },
        attach = {},
        aboveInput = {
            if (session.messages.any { it.html != null }) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChatChip("📂 সেভ করা গেম") { showSaved = true }
                    ChatChip("🔄 আপডেট করো") { send("গেমটা আরও সুন্দর আর মজাদার করে আপডেট করো") }
                    listOf("আরও দ্রুত করো", "রঙ বদলাও", "লেভেল যোগ করো", "কীভাবে খেলব?")
                        .forEach { tip -> ChatChip(tip) { send(tip) } }
                }
            }
        }
    ) { msg ->
        ChatBubble(msg) {
            Text(msg.text, fontSize = 15.sp)
            msg.html?.let { code ->
                PlayGameButton(code)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChatChip("✨ রিয়েলিস্টিক করো") {
                        upgrade(code, "Make it realistic: Pick the best 8–12 realism prompts (lighting, wet ground, particles, sound FX, camera) and upgrade this exact game without breaking controls or score.")
                    }
                    ChatChip("⚡ ফাস্ট করো (FPS)") {
                        upgrade(code, "The game is slow. Apply prompt 99: cap pixel ratio at 1.5, reuse meshes/buffers, simplify far objects, and keep it smooth on Android WebView.")
                    }
                    ChatChip("🔊 সাউন্ড ও পার্টিকেল") {
                        upgrade(code, "Upgrade Web Audio API sound effects and particle effects (dust, sparks, smoke, muzzle flash, screen shake) in this game.")
                    }
                    ChatChip("🔥 লেভেল ও বস যোগ করো") {
                        upgrade(code, "Add several levels with rising difficulty, collectible power-ups, and a boss or smarter opponent AI that fits this game, without breaking existing controls, score or restart.")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChatChip("📋 কোড কপি") { copyText(context, code) }
                    ChatChip("💾 সেভ গেম") { saving = code }
                    ChatChip("📤 শেয়ার করো") {
                        val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, code) }
                        context.startActivity(Intent.createChooser(share, "গেম শেয়ার করো"))
                    }
                }
            }
        }
    }
}

private fun cropRatio(source: android.graphics.Bitmap, w: Int, h: Int): android.graphics.Bitmap {
    var width = source.width
    var height = width * h / w
    if (height > source.height) {
        height = source.height
        width = height * w / h
    }
    return android.graphics.Bitmap.createBitmap(
        source, (source.width - width) / 2, (source.height - height) / 2, maxOf(1, width), maxOf(1, height)
    )
}

@Composable
private fun QuickChips(prefs: Prefs) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var battery by remember { mutableStateOf(0) }
    var water by remember { mutableStateOf(0) }
    var spent by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            val manager = context.getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager
            battery = manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
            water = prefs.waterGlasses
            spent = prefs.todayExpense
            kotlinx.coroutines.delay(10_000L)
        }
    }
    val mode = if (UiState.gender == Gender.MALE) "দোস্ত" else "গার্লফ্রেন্ড"
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("🔋 ${battery}%", "💧 ${water} গ্লাস", "💸 ${spent} টাকা", "🎙 ${mode}", "📖 পড়ে শোনাও").forEach { chip ->
            Text(
                chip,
                Modifier.clickable(enabled = chip.startsWith("📖")) { readerText = "" }
                    .background(Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                fontSize = 12.sp
            )
        }
    }
}

// ---------------- v34: কুইক সুইচ, ব্রিফিং, ভল্ট ----------------

@Composable
private fun ToggleRow(label: String, initial: Boolean, onSet: (Boolean) -> Unit) {
    var on by remember { mutableStateOf(initial) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked = on, onCheckedChange = {
            on = it
            onSet(it)
        })
    }
}

@Composable
private fun QuickSwitchSection(pal: Pal, prefs: Prefs, onChanged: () -> Unit) {
    val context = LocalContext.current
    Section(pal, "⚡ কুইক সুইচ") {
        ToggleRow("অটো ভয়েস উত্তর", prefs.autoSpeak) { prefs.autoSpeak = it }
        ToggleRow("একটানা শোনা (বাবল চালু থাকলে)", prefs.continuousListen) { prefs.continuousListen = it }
        ToggleRow("সাউন্ড FX", prefs.soundFx) { prefs.soundFx = it }
        ToggleRow("ব্যাটারি সেভার / লাইট মোড", prefs.batterySaver) {
            prefs.batterySaver = it
            UiState.batterySaver = it
            onChanged()
        }
        ToggleRow("কড়া প্রাইভেসি শিল্ড (নোটিফিকেশন)", prefs.privacyShield) {
            prefs.privacyShield = it
            if (it) NotifyBuffer.clear()
        }
        ToggleRow("নোটিফিকেশন প্রিভিউ পপআপ", prefs.replyPopupOn) { prefs.replyPopupOn = it }
        Text("পপআপ আসতে নোটিফিকেশন পড়া (বা অটো পাইলট) চালু থাকতে হবে।", fontSize = 12.sp, color = pal.sub)
        OutlinedButton(onClick = {
            val shown = ReplyPopup.show(context.applicationContext, "WhatsApp", "রিয়া", "কী করছো? ফ্রি হলে কল দিও।") {
                toast(context, "শোনাও বোতাম কাজ করছে")
            }
            if (!shown) toast(context, "আগে অন্য অ্যাপের ওপর দেখানোর অনুমতি দাও")
        }) { Text("টেস্ট পপআপ দেখুন") }
    }
}

@Composable
private fun BriefingSection(pal: Pal, prefs: Prefs, voice: VoiceEngine) {
    val context = LocalContext.current
    val commands = remember { Commands(context) }
    var morning by remember { mutableStateOf(prefs.morningBriefingHour to prefs.morningBriefingMinute) }
    var night by remember { mutableStateOf(prefs.sleepRoutineHour to prefs.sleepRoutineMinute) }
    fun label(t: Pair<Int, Int>) = BanglaBrain.toBnDigits(String.format(java.util.Locale.US, "%02d:%02d", t.first, t.second))
    fun pick(t: Pair<Int, Int>, onPick: (Int, Int) -> Unit) =
        android.app.TimePickerDialog(context, { _, h, m -> onPick(h, m) }, t.first, t.second, false).show()

    Section(pal, "🌅 সকাল ও রাতের ব্রিফিং") {
        ToggleRow("সকালের ব্রিফিং", prefs.morningBriefingOn) { prefs.morningBriefingOn = it }
        OutlinedButton(onClick = {
            pick(morning) { h, m ->
                prefs.morningBriefingHour = h
                prefs.morningBriefingMinute = m
                morning = h to m
            }
        }) { Text("সকালের সময়: ${label(morning)}") }
        ToggleRow("রাতের ব্রিফিং", prefs.nightBriefingOn) { prefs.nightBriefingOn = it }
        OutlinedButton(onClick = {
            pick(night) { h, m ->
                prefs.sleepRoutineHour = h
                prefs.sleepRoutineMinute = m
                night = h to m
            }
        }) { Text("রাতের সময়: ${label(night)}") }
        Button(onClick = {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            voice.speak(Reply(commands.briefingText(hour >= 18 || hour < 4), Emotion.HAPPY), force = true)
        }) { Text("এখন ব্রিফিং শোনাও") }
        Text("নিজে থেকে ব্রিফিং শুনতে বাবল চালু থাকতে হবে।", fontSize = 12.sp, color = pal.sub)
    }
}

@Composable
private fun VaultSection(pal: Pal, prefs: Prefs) {
    val context = LocalContext.current
    var hasPin by remember { mutableStateOf(prefs.hasVaultPin) }
    var open by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(emptyList<String>()) }

    // অ্যাপ থেকে বের হলেই ভল্ট আবার লক
    DisposableEffect(Unit) {
        val lifecycle = (context as? ComponentActivity)?.lifecycle
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                open = false
                notes = emptyList()
                draft = ""
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    Section(pal, "🗝 প্রাইভেট নোট ভল্ট") {
        if (!open) {
            OutlinedTextField(
                value = pin,
                onValueChange = { v -> pin = v.filter { it in '0'..'9' }.take(12) },
                label = { Text(if (hasPin) "ভল্ট PIN" else "নতুন ভল্ট PIN (কমপক্ষে ৪ অঙ্ক)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = {
                if (pin.length < 4) {
                    toast(context, "কমপক্ষে ৪ অঙ্ক দাও")
                } else {
                    if (!hasPin) {
                        prefs.setVaultPin(pin)
                        hasPin = true
                    }
                    if (prefs.checkVaultPin(pin)) {
                        notes = prefs.vaultNotes()
                        open = true
                    } else {
                        toast(context, "PIN ভুল, অথবা ৩০ সেকেন্ড অপেক্ষা করো")
                    }
                    pin = ""
                }
            }) { Text(if (hasPin) "খোলো" else "PIN সেট করো") }
            if (hasPin) {
                var sure by remember { mutableStateOf(false) }
                TextButton(onClick = {
                    if (sure) {
                        prefs.wipeVault()
                        hasPin = false
                    }
                    sure = !sure
                }) { Text(if (sure) "নিশ্চিত? সব নোট মুছে যাবে" else "PIN ভুলে গেছি (ভল্ট মুছো)") }
            }
        } else {
            OutlinedTextField(draft, { draft = it.take(1000) }, label = { Text("গোপন নোট") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                if (draft.isNotBlank()) {
                    notes = notes + draft.trim()
                    prefs.saveVaultNotes(notes)
                    draft = ""
                }
            }) { Text("সেভ করো") }
            notes.forEachIndexed { index, note ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(note, Modifier.weight(1f))
                    TextButton(onClick = {
                        notes = notes.filterIndexed { i, _ -> i != index }
                        prefs.saveVaultNotes(notes)
                    }) { Text("মুছো") }
                }
            }
            OutlinedButton(onClick = {
                open = false
                notes = emptyList()
                draft = ""
            }) { Text("লক করো") }
        }
    }
}

// ---------------- v35: কণ্ঠ স্লাইডার, ব্যাকআপ, সাদা-কালো ভিডিও ----------------

@Composable
private fun VoiceSlider(label: String, initial: Float, range: ClosedFloatingPointRange<Float>, onSet: (Float) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    Text("${label}: ${String.format(java.util.Locale.US, "%.2f", value)}x", fontSize = 12.sp)
    androidx.compose.material3.Slider(
        value = value,
        onValueChange = { value = it },
        onValueChangeFinished = { onSet(value) },
        valueRange = range
    )
}

@Composable
private fun BackupSection(pal: Pal, prefs: Prefs, onChanged: () -> Unit) {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var sure by remember { mutableStateOf(false) }
    Section(pal, "💾 ব্যাকআপ ও রিস্টোর") {
        Text("কপি করা ব্যাকআপটা কোথাও পেস্ট করে রাখো। ভল্টের নোট, PIN আর API Key এতে থাকে না।", fontSize = 12.sp, color = pal.sub)
        Button(onClick = {
            clipboard.setText(androidx.compose.ui.text.AnnotatedString(prefs.exportBackupJson()))
            toast(context, "ব্যাকআপ কপি হয়েছে")
        }) { Text("ব্যাকআপ কপি করো") }
        OutlinedButton(onClick = {
            if (!sure) {
                sure = true
            } else {
                sure = false
                val ok = prefs.importBackupJson(clipboard.getText()?.text.orEmpty())
                if (ok) onChanged()
                toast(context, if (ok) "রিস্টোর হয়েছে" else "ক্লিপবোর্ডে সঠিক ব্যাকআপ নেই")
            }
        }) { Text(if (sure) "নিশ্চিত? ক্লিপবোর্ড থেকে রিস্টোর" else "রিস্টোর করো") }
    }
}

@Composable
private fun GrayVideo(uri: android.net.Uri) {
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
            var player: android.media.MediaPlayer? = null
            android.view.TextureView(ctx).apply {
                val matrix = android.graphics.ColorMatrix().apply { setSaturation(0f) }
                setLayerPaint(android.graphics.Paint().apply { colorFilter = android.graphics.ColorMatrixColorFilter(matrix) })
                surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, width: Int, height: Int) {
                        try {
                            player = android.media.MediaPlayer().apply {
                                setDataSource(ctx, uri)
                                setSurface(android.view.Surface(st))
                                isLooping = true
                                setOnPreparedListener { it.start() }
                                prepareAsync()
                            }
                        } catch (e: Exception) {
                            toast(ctx, "ভিডিওটা চালানো গেল না")
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, width: Int, height: Int) {}

                    override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
                        player?.release()
                        player = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}
                }
                setOnClickListener {
                    player?.let { if (it.isPlaying) it.pause() else it.start() }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

// ---------------- v37: পড়ে শোনানো, রুটিন, আপডেট ----------------

private var readerText by mutableStateOf<String?>(null)
private var manualCheck by mutableIntStateOf(0)

@Composable
private fun ReaderDialog(initial: String, onClose: () -> Unit, onRun: (String) -> Unit) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("📖 পড়ে শোনাও") },
        text = {
            androidx.compose.material3.OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth().heightIn(max = 260.dp),
                placeholder = { Text("বাংলা বা ইংরেজি লেখা পেস্ট করো") }
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onRun("পড়ে শোনাও: ${text}") }) { Text("পড়ে শোনাও") }
        },
        dismissButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onRun("সারসংক্ষেপ করো: ${text}") }) { Text("সারসংক্ষেপ করো") }
        }
    )
}

@Composable
private fun MacroSection(pal: Pal, prefs: Prefs, onChanged: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    val saved = remember(version) { prefs.macros() }
    Section(pal, "⚡ কাস্টম ভয়েস শর্টকাট") {
        androidx.compose.material3.OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("ট্রিগার কথা, যেমন: পড়ার মোড") })
        androidx.compose.material3.OutlinedTextField(
            steps, { steps = it }, Modifier.fillMaxWidth(),
            label = { Text("কাজ (প্রতি লাইনে একটি)") },
            placeholder = { Text("২৫ মিনিট স্টাডি মোড চালু করো\nআমার টাস্ক দেখাও\nতুমি পারবে বলো") }
        )
        Button(enabled = name.isNotBlank() && steps.isNotBlank(), onClick = {
            prefs.saveMacro(Macro(name.trim(), steps.lines().map { it.trim() }.filter { it.isNotEmpty() }))
            name = ""
            steps = ""
            version++
            onChanged()
        }) { Text("সেভ করো") }
        saved.forEach { macro ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${macro.name}: ${macro.steps.joinToString(", ")}", Modifier.weight(1f), color = pal.text, fontSize = 13.sp)
                TextButton(onClick = { prefs.deleteMacro(macro.name); version++ }) { Text("মুছো") }
            }
        }
    }
}

// ---------------- v44: ইন-অ্যাপ আপডেট ----------------

internal class Release(val version: String, val notes: String, val apks: List<String>, val page: String, val direct: String? = null)

internal class HttpStatusException(val code: Int) : java.io.IOException("HTTP ${code}")

/** ব্যবহারকারীকে সরাসরি দেখানোর মতো বাংলা সমস্যার বিবরণ */
internal class UpdateProblem(message: String) : java.io.IOException(message)

internal class DownloadCancelled : java.io.IOException("cancelled")

internal class DownloadHandle {
    @Volatile
    var cancelled = false
}

internal fun newer(remote: String, local: String): Boolean {
    val a = remote.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    val b = local.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

private const val REPO = "https://github.com/mdebrahimh365-sudo/Kotha-AI"
private const val REPO_API = "https://api.github.com/repos/mdebrahimh365-sudo/Kotha-AI/releases/latest"

private fun isRedirect(code: Int): Boolean = code == 301 || code == 302 || code == 303 || code == 307 || code == 308

private fun connect(url: java.net.URL, headers: Map<String, String>): java.net.HttpURLConnection {
    val c = url.openConnection() as java.net.HttpURLConnection
    c.instanceFollowRedirects = false
    c.connectTimeout = 15_000
    c.readTimeout = 20_000
    c.setRequestProperty("User-Agent", "KothaAI")
    headers.forEach { (name, value) -> c.setRequestProperty(name, value) }
    return c
}

/** 301/302/303/307/308 নিজে অনুসরণ করে শেষ সংযোগটা ফেরত দেয়; https থেকে http-তে যায় না */
internal fun openFollowing(start: String, headers: Map<String, String> = emptyMap()): java.net.HttpURLConnection {
    var url = java.net.URL(start)
    repeat(8) {
        val c = connect(url, headers)
        val code = c.responseCode
        if (!isRedirect(code)) return c
        val next = c.getHeaderField("Location")
        c.disconnect()
        if (next.isNullOrBlank()) throw HttpStatusException(code)
        val target = java.net.URL(url, next)
        if (url.protocol == "https" && target.protocol != "https") throw java.io.IOException("insecure redirect")
        url = target
    }
    throw java.io.IOException("too many redirects")
}

private fun tagIn(text: String): String =
    Regex("/releases/tag/([A-Za-z0-9._-]+)").find(text)?.groupValues?.get(1).orEmpty()

/** API ব্যর্থ হলে (যেমন রেট লিমিট) সাধারণ রিলিজ পেজের রিডাইরেক্ট বা পাতা থেকে ট্যাগ নেয় */
internal fun releaseFromPage(repo: String = REPO): Release {
    var url = java.net.URL("${repo}/releases/latest")
    var code = 0
    for (hop in 0 until 5) {
        val c = connect(url, emptyMap())
        try {
            code = c.responseCode
            val location = c.getHeaderField("Location").orEmpty()
            var tag = tagIn(location)
            if (tag.isEmpty() && code == 200) tag = tagIn(c.inputStream.bufferedReader().use { it.readText() })
            if (tag.isNotEmpty()) {
                val apks = listOf("KothaAI-${tag}.apk", "app-release.apk").map { "${repo}/releases/download/${tag}/${it}" }
                return Release(tag, "", apks, "${repo}/releases/tag/${tag}")
            }
            if (!isRedirect(code) || location.isEmpty()) break
            url = java.net.URL(url, location)
        } finally {
            c.disconnect()
        }
    }
    throw HttpStatusException(code)
}

private fun releaseFromApi(api: String, repo: String): Release {
    val c = openFollowing(api, mapOf("Accept" to "application/vnd.github+json"))
    try {
        if (c.responseCode != 200) throw HttpStatusException(c.responseCode)
        val json = org.json.JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        val tag = json.getString("tag_name")
        val assets = json.getJSONArray("assets")
        val apks = (0 until assets.length()).map { assets.getJSONObject(it) }
            .filter { it.getString("name").endsWith(".apk", ignoreCase = true) }
            .sortedBy {
                val name = it.getString("name")
                when {
                    name.equals("KothaAI-${tag}.apk", ignoreCase = true) -> 0
                    name.equals("app-release.apk", ignoreCase = true) -> 1
                    !name.contains("debug", ignoreCase = true) -> 2
                    else -> 3
                }
            }
            .map { it.getString("browser_download_url") }
        val notes = if (json.isNull("body")) "" else json.optString("body")
        return Release(tag, notes, apks, "${repo}/releases/tag/${tag}", apks.firstOrNull())
    } finally {
        c.disconnect()
    }
}

/** আগে API, তারপর পাবলিক রিলিজ পেজ; দুটোই না পারলে exception */
internal fun latestRelease(api: String = REPO_API, repo: String = REPO): Release =
    try {
        releaseFromApi(api, repo)
    } catch (e: Exception) {
        releaseFromPage(repo)
    }

/** এর চেয়ে ছোট হলে সেটা পুরো APK হতে পারে না */
private const val MIN_APK_BYTES = 1_048_576L
private const val MAX_ATTEMPTS = 5
private val downloadLock = Any()

internal fun updateErrorText(e: Throwable, downloading: Boolean): String = when {
    e is UpdateProblem -> e.message.orEmpty()
    e is java.net.UnknownHostException || e is java.net.ConnectException || e is java.net.NoRouteToHostException ->
        "ইন্টারনেট সংযোগ পাওয়া যাচ্ছে না। Wi-Fi বা মোবাইল ডাটা চালু করে আবার চেষ্টা করো।"
    e is HttpStatusException && (e.code == 403 || e.code == 429) ->
        "GitHub এখন অনুরোধ আটকাচ্ছে (HTTP ${e.code}, রেট লিমিট)। কিছুক্ষণ পরে চেষ্টা করো, বা ব্রাউজার দিয়ে ডাউনলোড করো।"
    e is HttpStatusException && e.code == 404 ->
        "ডাউনলোড ফাইলটা এখনো পাওয়া যাচ্ছে না (HTTP 404)। কয়েক মিনিট পরে আবার চেষ্টা করো।"
    e is HttpStatusException && e.code == 200 -> "GitHub-এ কোনো রিলিজ খুঁজে পাওয়া যায়নি। কিছুক্ষণ পরে আবার দেখো।"
    e is HttpStatusException -> "সার্ভার থেকে ঠিকমতো সাড়া আসেনি (HTTP ${e.code})। আবার চেষ্টা করো।"
    e is javax.net.ssl.SSLHandshakeException ->
        "নিরাপদ সংযোগ হলো না। ফোনের তারিখ-সময় ঠিক আছে কি না দেখো, বা অন্য নেটওয়ার্কে চেষ্টা করো।"
    downloading -> "নেট বারবার কেটে যাচ্ছে বা খুব ধীর। \"আবার চেষ্টা করো\" চাপলে যেখানে থেমেছিল সেখান থেকে নামবে।"
    e is java.net.SocketTimeoutException -> "ইন্টারনেট খুব ধীর, সময় শেষ হয়ে গেছে। আবার চেষ্টা করো।"
    else -> "ইন্টারনেট বা GitHub-এ সমস্যা হচ্ছে। নেট দেখে আবার চেষ্টা করো।"
}

private fun partName(url: String): String = "kotha-${Integer.toHexString(url.hashCode())}.part"

/** আগের নামানো .apk আর পুরোনো অর্ধেক ফাইল মুছে দেয়; keep-এর অর্ধেক ফাইল থাকে (সেখান থেকে আবার শুরু হবে) */
internal fun clearOldApks(dir: java.io.File, keep: List<String> = emptyList()) {
    dir.listFiles()
        ?.filter { f -> f.isFile && keep.none { f.name.startsWith(it) } }
        ?.filter { it.name.endsWith(".apk") || it.name.endsWith(".part") || it.name.endsWith(".tag") }
        ?.forEach { it.delete() }
}

/**
 * url থেকে part-এ নামায়; আগের অংশ থাকলে Range দিয়ে বাকিটা আনে।
 * ফাইলটা ওই ঠিকানায় না থাকলে HTTP কোড ফেরত দেয়, পুরো নামলে null।
 */
private fun fetchInto(url: String, part: java.io.File, tag: java.io.File, handle: DownloadHandle, onProgress: (Long, Long) -> Unit): Int? {
    // সার্ভারের ফাইল বদলে গেলে পুরোনো অর্ধেকের সাথে জোড়া লাগানো যাবে না, তাই চিহ্ন (ETag) ছাড়া resume নেই
    val validator = if (tag.isFile) tag.readText() else ""
    if (validator.isEmpty()) part.delete()
    var done = part.length()
    val headers = mutableMapOf("Accept-Encoding" to "identity")
    if (done > 0L) {
        headers["Range"] = "bytes=${done}-"
        headers["If-Range"] = validator
    }
    val c = openFollowing(url, headers)
    try {
        val code = c.responseCode
        var total = -1L
        when {
            code == 206 -> {
                val range = Regex("bytes (\\d+)-\\d+/(\\d+)").find(c.getHeaderField("Content-Range").orEmpty())
                if (range == null || range.groupValues[1].toLong() != done) {
                    part.delete()
                    tag.delete()
                    throw java.io.IOException("bad range")
                }
                total = range.groupValues[2].toLong()
            }
            code == 200 -> {
                done = 0L
                total = c.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                val etag = c.getHeaderField("ETag")?.takeUnless { it.startsWith("W/") }
                tag.writeText(etag ?: c.getHeaderField("Last-Modified").orEmpty())
            }
            code == 416 -> {
                part.delete()
                tag.delete()
                throw java.io.IOException("range not satisfiable")
            }
            code == 408 || code in 500..599 -> throw java.io.IOException("server ${code}")
            else -> return code
        }
        if (total > 0L && part.parentFile.let { it != null && it.usableSpace in 1 until (total - done) + 5_000_000L }) {
            throw UpdateProblem("ফোনে জায়গা কম। কিছু ফাইল মুছে আবার চেষ্টা করো।")
        }
        var shown = -1L
        onProgress(done, total)
        c.inputStream.use { input ->
            java.io.FileOutputStream(part, code == 206).use { out ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    if (handle.cancelled) throw DownloadCancelled()
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    done += n
                    // প্রতি ~১০০KB-তে একবার জানালেই যথেষ্ট
                    if (done / 100_000L != shown || done == total) {
                        shown = done / 100_000L
                        onProgress(done, total)
                    }
                }
            }
        }
        if (total > 0L && done != total) throw java.io.EOFException("incomplete")
        return null
    } finally {
        c.disconnect()
    }
}

private fun finishApk(dir: java.io.File, part: java.io.File, tag: java.io.File): java.io.File {
    val head = ByteArray(2)
    part.inputStream().use { it.read(head) }
    if (head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte()) {
        part.delete()
        tag.delete()
        throw UpdateProblem("যা নামলো সেটা APK ফাইল না। Wi-Fi-তে লগইন পেজ আছে কি না দেখো, বা ব্রাউজার দিয়ে ডাউনলোড করো।")
    }
    // অর্ধেক নামা বা ভাঙা ফাইল ইনস্টলারে যাওয়ার আগেই ধরা পড়বে
    val whole = try {
        java.util.zip.ZipFile(part).use { it.getEntry("AndroidManifest.xml") != null && it.getEntry("classes.dex") != null }
    } catch (e: java.io.IOException) {
        false
    }
    if (!whole) {
        part.delete()
        tag.delete()
        throw UpdateProblem("ডাউনলোড করা APK ফাইলটা ভাঙা। আবার ডাউনলোড করো।")
    }
    val apk = java.io.File(dir, "kotha-update.apk")
    apk.delete()
    if (!part.renameTo(apk)) throw UpdateProblem("ফাইলটা সেভ করা গেল না। আবার চেষ্টা করো।")
    tag.delete()
    return apk
}

/** urls-এর প্রথম যেটা পাওয়া যায় সেটা নামায়; নেট কাটলে নিজে থেকে আবার চেষ্টা করে। onProgress(নামানো বাইট, মোট বাইট বা -1) */
internal fun downloadApk(
    dir: java.io.File,
    urls: List<String>,
    handle: DownloadHandle,
    onRetry: (Int) -> Unit = {},
    onProgress: (Long, Long) -> Unit
): java.io.File = synchronized(downloadLock) {
    if (!dir.isDirectory && !dir.mkdirs()) throw UpdateProblem("ফোনে ডাউনলোড ফোল্ডার বানানো গেল না।")
    clearOldApks(dir, urls.map { partName(it) })
    var missing: HttpStatusException? = null
    for (url in urls) {
        val part = java.io.File(dir, partName(url))
        val tag = java.io.File(dir, "${part.name}.tag")
        var failures = 0
        var furthest = part.length()
        while (true) {
            if (handle.cancelled) throw DownloadCancelled()
            try {
                val refused = fetchInto(url, part, tag, handle, onProgress)
                if (refused != null) {
                    missing = HttpStatusException(refused)
                    break
                }
                if (handle.cancelled) throw DownloadCancelled()
                return@synchronized finishApk(dir, part, tag)
            } catch (e: DownloadCancelled) {
                throw e
            } catch (e: UpdateProblem) {
                throw e
            } catch (e: HttpStatusException) {
                throw e
            } catch (e: java.io.IOException) {
                // আগের চেয়ে বেশি নামলে চেষ্টার গোনা আবার শুরু
                if (part.length() > furthest) {
                    furthest = part.length()
                    failures = 0
                }
                failures++
                if (failures >= MAX_ATTEMPTS) throw e
                onRetry(failures + 1)
                repeat(failures * 10) {
                    if (handle.cancelled) throw DownloadCancelled()
                    Thread.sleep(150)
                }
            }
        }
    }
    throw missing ?: UpdateProblem("এই রিলিজে এখনো কোনো APK ফাইল নেই। কিছুক্ষণ পরে আবার দেখো।")
}

private fun canInstall(context: Context): Boolean =
    android.os.Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

private fun openInstallPermission(context: Context) {
    try {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        )
    } catch (e: Exception) {
        toast(context, "সেটিংস → অ্যাপ → কথা AI → \"অচেনা অ্যাপ ইনস্টল\" চালু করো")
    }
}

/** ইনস্টলার খুললে null, নইলে ব্যবহারকারীকে দেখানোর কথা */
private fun installApk(context: Context, file: java.io.File): String? =
    try {
        if (!file.isFile || file.length() <= MIN_APK_BYTES) {
            file.delete()
            "ফাইলটা অসম্পূর্ণ (১ MB-এর কম)। আবার ডাউনলোড করো।"
        } else if (!canInstall(context)) {
            "ফোন \"অচেনা অ্যাপ ইনস্টল\" আটকে রেখেছে। অনুমতি চালু করে ফিরে এসে \"ইনস্টল করো\" চাপো।"
        } else {
            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            null
        }
    } catch (e: Exception) {
        "ফোন ইনস্টল আটকে দিয়েছে। নিচের \"ব্রাউজার দিয়ে ডাউনলোড করো\" চাপো।"
    }

private fun openInBrowser(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        copyText(context, url)
        toast(context, "ব্রাউজার খোলা গেল না, লিংকটা কপি করে দিলাম")
    }
}

private sealed class Download {
    object Idle : Download()
    class Running(val done: Long, val total: Long, val speed: Long = 0L, val attempt: Int = 1) : Download()
    class Ready(val file: java.io.File) : Download()
    class Failed(val message: String) : Download()
}

private fun megabytes(bytes: Long): String = String.format(Locale.US, "%.1f", bytes / 1_048_576.0)

private fun speedText(bytesPerSecond: Long): String = when {
    bytesPerSecond <= 0L -> ""
    bytesPerSecond >= 1_048_576L -> "  •  ${megabytes(bytesPerSecond)} MB/s"
    else -> "  •  ${bytesPerSecond / 1024} KB/s"
}

@Composable
private fun BrowserButton(url: String) {
    val context = LocalContext.current
    OutlinedButton(onClick = { openInBrowser(context, url) }, modifier = Modifier.fillMaxWidth()) {
        Text("ব্রাউজার দিয়ে ডাউনলোড করো", color = Color(0xFF00E5FF), fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun UpdateChecker() {
    val context = LocalContext.current
    val main = remember { Handler(Looper.getMainLooper()) }
    var release by remember { mutableStateOf<Release?>(null) }
    var checkProblem by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf<Download>(Download.Idle) }
    var note by remember { mutableStateOf<String?>(null) }
    var handle by remember { mutableStateOf<DownloadHandle?>(null) }
    var handled by rememberSaveable { mutableStateOf(-1) }

    DisposableEffect(Unit) { onDispose { handle?.cancelled = true } }

    LaunchedEffect(manualCheck) {
        if (handled == manualCheck) return@LaunchedEffect
        handled = manualCheck
        if (handle != null) return@LaunchedEffect
        if (manualCheck > 0) toast(context, "আপডেট খোঁজা হচ্ছে…")
        val result = withContext(Dispatchers.IO) { runCatching { latestRelease() } }
        val local = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
        val error = result.exceptionOrNull()
        val found = result.getOrNull()?.takeIf { newer(it.version, local) }
        when {
            found != null -> {
                checkProblem = null
                note = null
                state = Download.Idle
                release = found
            }
            // নিজে চেক করলে ডায়ালগ, অ্যাপ খোলার সময়ের চেক হলে শুধু ছোট বার্তা
            error != null && manualCheck > 0 -> checkProblem = updateErrorText(error, false)
            error != null -> toast(context, "আপডেট চেক করা গেল না: ${updateErrorText(error, false)}")
            manualCheck > 0 -> toast(context, "তুমি সর্বশেষ ভার্সনেই আছো")
        }
    }

    checkProblem?.let { message ->
        AlertDialog(
            onDismissRequest = { checkProblem = null },
            containerColor = Color(0xFF15151F),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("আপডেট চেক করা গেল না") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(message)
                    BrowserButton("${REPO}/releases/latest")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    checkProblem = null
                    manualCheck++
                }) { Text("আবার চেষ্টা করো") }
            },
            dismissButton = { TextButton(onClick = { checkProblem = null }) { Text("বন্ধ") } }
        )
    }

    val update = release ?: return

    fun startDownload() {
        val app = context.applicationContext
        note = null
        if (!PhoneTools.isOnline(app)) {
            state = Download.Failed("ইন্টারনেট নেই। Wi-Fi বা মোবাইল ডাটা চালু করে আবার চেষ্টা করো।")
            return
        }
        val job = DownloadHandle()
        handle = job
        state = Download.Running(0L, -1L)
        Thread {
            var markAt = 0L
            var markBytes = 0L
            var speed = 0L
            var attempt = 1
            val result = runCatching {
                val dir = java.io.File(app.cacheDir, "updates")
                fun valid(file: java.io.File) = app.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
                    ?.takeIf { it.packageName == app.packageName && file.length() > MIN_APK_BYTES }
                // অনুমতি দিতে গিয়ে ফিরে এলে আগে নামানো ফাইলটাই ব্যবহার হয়
                val earlier = java.io.File(dir, "kotha-update.apk")
                if (earlier.isFile && valid(earlier)?.versionName == update.version.removePrefix("v")) {
                    earlier
                } else {
                    val file = downloadApk(dir, update.apks, job, onRetry = { n ->
                        attempt = n
                        markAt = 0L
                        main.post {
                            val now = state as? Download.Running
                            if (!job.cancelled && now != null) state = Download.Running(now.done, now.total, 0L, n)
                        }
                    }) { done, total ->
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (markAt == 0L) {
                            markAt = now
                            markBytes = done
                        } else if (now - markAt >= 700L) {
                            speed = (done - markBytes) * 1000L / (now - markAt)
                            markAt = now
                            markBytes = done
                        }
                        val current = speed
                        val tries = attempt
                        main.post { if (!job.cancelled) state = Download.Running(done, total, current, tries) }
                    }
                    if (valid(file) == null) {
                        file.delete()
                        throw UpdateProblem("নামানো ফাইলটা ঠিক নেই (অসম্পূর্ণ বা অন্য অ্যাপ)। আবার চেষ্টা করো।")
                    }
                    file
                }
            }
            main.post {
                if (job.cancelled) return@post
                handle = null
                val file = result.getOrNull()
                if (file != null) {
                    state = Download.Ready(file)
                    note = installApk(context, file)
                } else {
                    val error = result.exceptionOrNull() ?: java.io.IOException()
                    state = Download.Failed(updateErrorText(error, true))
                    val offline = error is java.net.UnknownHostException || !PhoneTools.isOnline(app)
                    // সব চেষ্টা শেষে নিজে থেকেই ব্রাউজারে দেয়; ফোনের জায়গা বা ফাইলের সমস্যায় না
                    if (!offline && error !is UpdateProblem) {
                        note = "অ্যাপের ভেতরে নামানো গেল না, তাই ব্রাউজারে ডাউনলোড খুলে দিলাম।"
                        openInBrowser(context, update.direct ?: update.page)
                    }
                }
            }
        }.start()
    }

    val current = state
    val running = current as? Download.Running
    val percent = if (running != null && running.total > 0L) (running.done * 100 / running.total).toInt().coerceIn(0, 100) else 0
    val label = when (current) {
        is Download.Idle -> "ডাউনলোড ও আপডেট করুন"
        is Download.Running -> when {
            current.total > 0L -> "${percent}%  •  ${megabytes(current.done)}/${megabytes(current.total)} MB${speedText(current.speed)}"
            current.done > 0L -> "${megabytes(current.done)} MB নেমেছে${speedText(current.speed)}"
            else -> "0%  •  সংযোগ হচ্ছে…"
        }
        is Download.Ready -> "ইনস্টল করো"
        is Download.Failed -> "আবার চেষ্টা করো"
    }
    val fill = if (running != null) percent / 100f else 1f

    AlertDialog(
        onDismissRequest = { if (handle == null) release = null },
        containerColor = Color(0xFF15151F),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("নতুন ভার্সন এসেছে: ${update.version}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (update.notes.isNotBlank()) {
                    Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) { Text(update.notes) }
                }
                if (running != null && running.attempt > 1 && running.speed == 0L) {
                    Text("নেট কেটেছিল, আবার চেষ্টা হচ্ছে (${BanglaBrain.toBnDigits(running.attempt.toString())}/৫)…", color = Color(0xFFFFD740))
                }
                if (current is Download.Failed) Text(current.message, color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold)
                note?.let { Text(it, color = Color(0xFFFFD740)) }
                if (current is Download.Ready && !canInstall(context)) {
                    Button(onClick = { openInstallPermission(context) }, modifier = Modifier.fillMaxWidth()) {
                        Text("অনুমতির স্ক্রিন খোলো")
                    }
                }
                BrowserButton(update.direct ?: update.page)
            }
        },
        confirmButton = {
            Box(
                Modifier.fillMaxWidth().height(50.dp)
                    .shadow(14.dp, RoundedCornerShape(25.dp), spotColor = Color(0xFF00E5FF))
                    .clip(RoundedCornerShape(25.dp))
                    .background(Color(0xFF3A1030))
                    .clickable(enabled = running == null) {
                        if (current is Download.Ready && current.file.exists()) {
                            note = installApk(context, current.file)
                        } else {
                            startDownload()
                        }
                    }
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color(0xFFD81B75)))
                Text(label, Modifier.align(Alignment.Center), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
            }
        },
        dismissButton = {
            if (running != null) {
                TextButton(onClick = {
                    handle?.cancelled = true
                    handle = null
                    state = Download.Idle
                }) { Text("বাতিল") }
            } else {
                TextButton(onClick = { release = null }) { Text("এখন না") }
            }
        }
    )
}

private var studioSeed by mutableStateOf<String?>(null)

@Composable
private fun StudioButton(html: String) {
    TextButton(onClick = { studioSeed = html }) { Text("🎮 গেম স্টুডিওতে খুলুন") }
}

private var gameEvent by mutableStateOf<Pair<String, Int>?>(null)

/** গেমের JavaScript থেকে শুধু জেতা/হাই-স্কোরের খবর আসে */
class KothaGameBridge {
    private var lastWin = -60_000L
    private var lastHigh = -60_000L
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    @android.webkit.JavascriptInterface
    fun onGameEvent(type: String?, score: Double) {
        if (type != "win" && type != "highscore") return
        val now = android.os.SystemClock.elapsedRealtime()
        // জেতার খবর হাই-স্কোরের কারণে হারায় না; আবার জেতার কথার ওপর হাই-স্কোরের কথাও ওঠে না
        if (type == "win") {
            if (now - lastWin < 8000) return
            lastWin = now
        } else {
            if (now - lastHigh < 8000 || now - lastWin < 4000) return
            lastHigh = now
        }
        val points = if (score.isNaN()) 0 else score.coerceIn(0.0, 1_000_000.0).toInt()
        main.post { gameEvent = type to points }
    }

    @android.webkit.JavascriptInterface
    fun onGameEvent(type: String?) {
        onGameEvent(type, 0.0)
    }
}
