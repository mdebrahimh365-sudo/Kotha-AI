package com.example.kothaai

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.TextureView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * পূর্ণ পর্দার লাইভ ক্যামেরা: প্রিভিউ ফোনের ভেতরেই থাকে। SCAN বা প্রশ্ন-বোতাম চাপলেই শুধু একটা ছোট ছবি
 * Gemini-কে যায় (API Key থাকলে); কাউকে চেনা হয় না। পর্দা ছাড়লে ক্যামেরা নিজে বন্ধ হয়।
 */
class CameraActivity : ComponentActivity() {

    private var wantFront = false
    private var askedPermission = false

    private val permissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { ok ->
        if (ok) {
            CameraVision.start(this, wantFront)
        } else {
            CameraVision.reportProblem("ক্যামেরার অনুমতি পাইনি। নিচের বোতাম চেপে সেটিংস থেকে ক্যামেরা অনুমতি দাও।")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        wantFront = intent.getBooleanExtra(EXTRA_FRONT, false)
        val auto = if (savedInstanceState == null) intent.getStringExtra(EXTRA_AUTO) else null
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CameraScreen(autoQuestion = auto, onClose = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            CameraVision.start(this, wantFront)
        } else if (!askedPermission) {
            askedPermission = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            CameraVision.reportProblem("ক্যামেরার অনুমতি পাইনি। নিচের বোতাম চেপে সেটিংস থেকে ক্যামেরা অনুমতি দাও।")
        }
    }

    override fun onPause() {
        wantFront = CameraVision.front
        CameraVision.stop()
        super.onPause()
    }

    companion object {
        private const val EXTRA_FRONT = "front"
        const val EXTRA_AUTO = "auto_question"

        fun open(context: Context) {
            val i = Intent(context, CameraActivity::class.java).putExtra(EXTRA_FRONT, CameraVision.front)
            if (context !is android.app.Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
        }
    }
}

@Composable
private fun CameraScreen(autoQuestion: String?, onClose: () -> Unit) {
    val context = LocalContext.current
    val commands = remember { Commands(context) }
    val voice = remember { VoiceEngine(context) }
    val shown = remember { arrayOfNulls<TextureView>(1) }
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("") }
    var focusTap by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(focusTap) {
        if (focusTap != null) {
            delay(700L)
            focusTap = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            CameraVision.detach(shown[0])
            voice.shutdown()
        }
    }

    fun finish(r: Reply) {
        result = r.text
        busy = false
        voice.speak(r)
    }

    fun grab(): String? {
        val frame = CameraVision.frameBase64()
        if (frame == null) {
            Toast.makeText(context, "প্রিভিউ এখনো তৈরি হয়নি, একটু অপেক্ষা করো", Toast.LENGTH_SHORT).show()
        } else if (CameraVision.isTooDark()) {
            voice.speak(Reply("আলো খুব কম। ফ্ল্যাশ জ্বালালে আরও পরিষ্কার দেখতে পাবো।"))
        }
        return frame
    }

    // সমস্যা হলে মুখেও বলে দেওয়া, যাতে পর্দা না দেখেও বোঝা যায়
    LaunchedEffect(CameraVision.problem) {
        val text = CameraVision.problem
        if (text.isNotBlank()) voice.speak(Reply(text, Emotion.SAD))
    }

    // ভয়েসে "এটা কী দেখে বলো" বললে প্রিভিউ তৈরি হওয়ার পর একবার নিজে থেকে বিশ্লেষণ
    LaunchedEffect(autoQuestion) {
        if (autoQuestion == null) return@LaunchedEffect
        repeat(20) {
            delay(500L)
            if (CameraVision.frameBase64() != null) {
                delay(1200L)
                val frame = CameraVision.frameBase64() ?: return@LaunchedEffect
                busy = true
                commands.analyzeImage(frame, autoQuestion, done = { r -> finish(r) })
                return@LaunchedEffect
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onClose) { Text("✕ বন্ধ") }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    if (CameraVision.front) "🤳 সামনের ক্যামেরা" else "📷 পিছনের ক্যামেরা",
                    color = Color.White, fontSize = 14.sp
                )
            }
            OutlinedButton(onClick = { if (CameraVision.running) CameraVision.switchLens() }) { Text("🔄 বদলাও") }
            OutlinedButton(onClick = { CameraVision.toggleFlash(context) }) { Text(if (CameraVision.flashEnabled) "⚡ বন্ধ" else "⚡ ফ্ল্যাশ") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("GENERAL" to "সাধারণ", "TEXT" to "লেখা/OCR", "OBJECT" to "বস্তু/অংক").forEach { (key, label) ->
                OutlinedButton(onClick = { CameraVision.chooseScanMode(key) }, modifier = Modifier.weight(1f)) { Text(if (CameraVision.scanMode == key) "✓ $label" else label, fontSize = 11.sp) }
            }
        }

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .aspectRatio(CameraVision.aspect.coerceIn(0.4f, 2.5f))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF111111))
                    .pointerInput(Unit) { detectTapGestures { tap ->
                        val tv = shown[0]
                        if (tv != null && CameraVision.running) {
                            focusTap = tap
                            CameraVision.focusAt(tap.x, tap.y, tv.width, tv.height)
                        }
                    } }
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).also {
                            shown[0] = it
                            CameraVision.attach(it)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                focusTap?.let { p ->
                    Box(
                        Modifier
                            .offset {
                                val half = 28.dp.roundToPx()
                                IntOffset(p.x.roundToInt() - half, p.y.roundToInt() - half)
                            }
                            .size(56.dp)
                            .border(2.dp, Color(0xFFFFD54F), CircleShape)
                    )
                }
            }
        }

        if (CameraVision.note.isNotBlank()) Text(CameraVision.note, color = Color(0xFFBBBBBB), fontSize = 12.sp)
        if (CameraVision.problem.isNotBlank()) {
            Button(
                onClick = {
                    if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        CameraVision.start(context, CameraVision.front)
                    } else {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("🔁 আবার চেষ্টা করো") }
        }

        if (result.isNotBlank() || busy) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 130.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1B1B1B))
                    .padding(10.dp)
            ) {
                Text(
                    if (busy) "ভাবছি…" else result,
                    color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        }

        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            placeholder = { Text("ছবি নিয়ে কিছু জিজ্ঞেস করুন (ঐচ্ছিক)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (busy) return@Button
                    val frame = grab() ?: return@Button
                    busy = true
                    voice.stop()
                    commands.scan(frame, { r -> finish(r) }, CameraVision.scanMode)
                },
                modifier = Modifier.weight(1f)
            ) { Text("📷 SCAN") }
            OutlinedButton(
                onClick = {
                    if (busy) return@OutlinedButton
                    val frame = grab() ?: return@OutlinedButton
                    busy = true
                    val prompt = when (CameraVision.scanMode) {
                        "TEXT" -> "পড়ার মোড: ছবির বই/ডকুমেন্টের লেখা বাংলায় হুবহু পড়ে দাও। ${question.trim()}"
                        "OBJECT" -> "বস্তু/সমাধান মোড: ছবির বস্তু বর্ণনা করো; গণিত থাকলে ধাপে ধাপে সমাধান করো। ${question.trim()}"
                        else -> question.trim()
                    }
                    commands.analyzeImage(frame, prompt, done = { r -> finish(r) })
                },
                modifier = Modifier.weight(1f)
            ) { Text("🔍 বিশ্লেষণ") }
        }
        Text(
            "প্রিভিউ ফোনের ভেতরেই থাকে। বোতাম চাপলে বা \"দেখে বলো\" বললে একটা ছোট ছবি Gemini-কে যায় (API Key লাগে)।",
            color = Color(0xFF9E9E9E), fontSize = 10.sp
        )
    }
}
