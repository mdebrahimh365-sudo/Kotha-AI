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
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {

    private var refresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(primary = Color(0xFFC2185B))
            ) {
                KothaScreen(refresh) { refresh++ }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh++
    }
}

private fun accessibilityOn(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val mine = ComponentName(context, KothaAccessibilityService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == mine }
}

private fun granted(context: Context, permission: String) =
    context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

private fun toast(context: Context, text: String) =
    Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            content()
        }
    }
}

@Composable
private fun KothaScreen(refresh: Int, onChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val commands = remember { Commands(context) }
    val voice = remember { VoiceEngine(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown() } }

    var reply by remember { mutableStateOf(Reply("হ্যালো! আমি কথা। বলো, কী করতে পারি?", Emotion.HAPPY)) }
    var input by remember { mutableStateOf("") }

    fun show(r: Reply) {
        reply = r
        voice.speak(r)
        onChanged()
    }

    fun ask(text: String) = commands.handle(text) { show(it) }

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { onChanged() }

    // অনুমতি বা ডেটা বদলালে refresh বাড়ে, তখন সব নতুন করে পড়া হয়
    val micOk = remember(refresh) { granted(context, Manifest.permission.RECORD_AUDIO) }
    val overlayOk = remember(refresh) { Settings.canDrawOverlays(context) }
    val accessOk = remember(refresh) { accessibilityOn(context) }
    val memories = remember(refresh) { prefs.memories() }
    val locks = remember(refresh) { prefs.locks() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFFFD6EC), Color(0xFFE5DBFF))))
            .safeDrawingPadding()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(reply.emotion.emoji, fontSize = 72.sp)
                Text("কথা AI", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(reply.text, textAlign = TextAlign.Center)
            }

            Section("💬 কথা বলো") {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("লিখেও জিজ্ঞেস করতে পারো") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        if (input.isNotBlank()) ask(input)
                        input = ""
                    }) { Text("পাঠাও") }
                    OutlinedButton(onClick = {
                        if (!micOk) {
                            permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        } else {
                            // বাবলের লুপ কিছুক্ষণ থামে, নইলে দুটো একসাথে মাইক চাইবে
                            VoiceService.instance?.pauseFor(20000)
                            voice.stop()
                            voice.listen(
                                onStart = { reply = Reply("শুনছি…") },
                                onResult = { ask(it.first()) },
                                onFail = { message, _ -> reply = Reply(message, Emotion.SAD) }
                            )
                        }
                    }) { Text("🎤 বলো") }
                }
            }

            Section("✅ অনুমতি ও বাবল") {
                OutlinedButton(onClick = {
                    val list = mutableListOf(Manifest.permission.RECORD_AUDIO)
                    if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
                    permissions.launch(list.toTypedArray())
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

            Section("🎀 কণ্ঠ") {
                Text(
                    "বাবল চালু থাকলে \"হেই কথা\" বলে ডাকো। কথা শেষ করতে বলো \"বিদায়\" বা \"থামো\"। " +
                        "ফোনে বাংলা মেয়েলি কণ্ঠ না থাকলে নিচের বোতামে Google-এর বাংলা ভয়েস নামাও।",
                    fontSize = 13.sp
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
                Text("পুরুষ কণ্ঠ শোনালে পরের কণ্ঠ বেছে নাও।")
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
            }

            Section("📌 শেখানো স্মৃতি (Saved Memories)") {
                var question by remember { mutableStateOf("") }
                var answer by remember { mutableStateOf("") }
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
                if (memories.isEmpty()) Text("এখনো কিছু শেখাওনি।")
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

            Section("🔐 লক শেখাও (Teach App Lock)") {
                var selected by remember { mutableStateOf<AppInfo?>(null) }
                var menu by remember { mutableStateOf(false) }
                var pin by remember { mutableStateOf("") }
                val apps = remember { AppLauncher.installed(context) }

                Text(
                    "যে কেউ \"লক খুলে দাও\" বললেই লক খুলবে। তাই ব্যাংক বা টাকার অ্যাপের PIN এখানে রেখো না।",
                    fontSize = 13.sp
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

                if (locks.isEmpty()) Text("কোনো লক সেভ নেই।")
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

            Section("🧠 AI Key (ঐচ্ছিক)") {
                var key by remember { mutableStateOf(prefs.apiKey) }
                var url by remember { mutableStateOf(prefs.apiUrl) }
                var model by remember { mutableStateOf(prefs.apiModel) }
                Text(
                    "Key দিলে অজানা প্রশ্নগুলো ইন্টারনেটে ওই সার্ভারে যাবে। Key না দিলে কোনো প্রশ্ন API-তে যায় না।",
                    fontSize = 13.sp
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
    }
}
