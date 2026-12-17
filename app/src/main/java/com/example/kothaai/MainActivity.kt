package com.example.kothaai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF2DD4BF),
                    secondary = Color(0xFF38BDF8),
                    background = Color(0xFF071115),
                    surface = Color(0xFF0F2027)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    KothaAiMainScreen()
                }
            }
        }
    }
}

@Composable
fun KothaAiMainScreen() {
    val context = LocalContext.current

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasOverlayPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        )
    }
    var isAccessibilityActive by remember {
        mutableStateOf(KothaAccessibilityService.isServiceEnabled())
    }
    var isServiceActive by remember {
        mutableStateOf(VoiceService.isRunning)
    }
    var ttsEnabled by remember {
        mutableStateOf(Prefs.isTtsEnabled(context))
    }
    var chatList by remember {
        mutableStateOf(Prefs.getChatHistory(context))
    }
    var commandText by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasMicPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        while (true) {
            hasMicPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            hasOverlayPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                Settings.canDrawOverlays(context)
            isAccessibilityActive = KothaAccessibilityService.isServiceEnabled()
            isServiceActive = VoiceService.isRunning
            chatList = Prefs.getChatHistory(context)
            delay(1200)
        }
    }

    fun startVoiceService(action: String = VoiceService.ACTION_START, extraText: String? = null) {
        val intent = Intent(context, VoiceService::class.java).apply {
            this.action = action
            if (extraText != null) {
                putExtra(VoiceService.EXTRA_TEXT, extraText)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        isServiceActive = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // হেডার কার্ড
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF10242B))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF2DD4BF), Color(0xFF0284C7))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ক",
                                color = Color(0xFF041318),
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "কথা AI (Kotha AI)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = "১০০% লোকাল স্টোরেজ • কোনো ডেটা বাইরে যায় না",
                                fontSize = 11.sp,
                                color = Color(0xFF5EEAD4)
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = {
                            ttsEnabled = !ttsEnabled
                            Prefs.setTtsEnabled(context, ttsEnabled)
                        }) {
                            Icon(
                                imageVector = if (ttsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = "TTS Toggle",
                                tint = if (ttsEnabled) Color(0xFF2DD4BF) else Color.Gray
                            )
                        }
                        IconButton(onClick = {
                            Prefs.clearChatHistory(context)
                            chatList = emptyList()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Clear History",
                                tint = Color(0xFFF87171)
                            )
                        }
                    }
                }
            }
        }

        // পারমিশন চেকলিস্ট কার্ড
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2027))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "প্রয়োজনীয় অনুমতিসমূহ",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color.White
                )

                PermissionRow(
                    title = "১. মাইক্রোফোন অনুমতি",
                    granted = hasMicPermission,
                    buttonText = "অনুমতি দিন",
                    onClick = {
                        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        micPermissionLauncher.launch(perms.toTypedArray())
                    }
                )

                PermissionRow(
                    title = "২. ভাসমান বাবল (Overlay)",
                    granted = hasOverlayPermission,
                    buttonText = "চালু করুন",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    }
                )

                PermissionRow(
                    title = "৩. Accessibility (হোম/ব্যাক/স্ক্রল)",
                    granted = isAccessibilityActive,
                    buttonText = "সেটিংস খুলুন",
                    onClick = {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        context.startActivity(intent)
                    }
                )
            }
        }

        // সার্ভিস স্টার্ট / স্টপ এবং ভয়েস ট্রিগার বাটন
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (!hasMicPermission) {
                        micPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    } else if (isServiceActive) {
                        val stopIntent = Intent(context, VoiceService::class.java).apply {
                            action = VoiceService.ACTION_STOP
                        }
                        context.startService(stopIntent)
                        isServiceActive = false
                    } else {
                        startVoiceService(VoiceService.ACTION_START)
                    }
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isServiceActive) Color(0xFFEF4444) else Color(0xFF2DD4BF),
                    contentColor = if (isServiceActive) Color.White else Color(0xFF041318)
                )
            ) {
                Icon(
                    imageVector = if (isServiceActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isServiceActive) "ভাসমান বাবল বন্ধ করুন" else "ভাসমান বাবল চালু করুন",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            FilledTonalButton(
                onClick = {
                    if (!hasMicPermission) {
                        micPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    } else {
                        startVoiceService(VoiceService.ACTION_LISTEN_ONCE)
                    }
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Mic, contentDescription = "Listen")
                Spacer(modifier = Modifier.width(4.dp))
                Text("বলুন", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        // সরাসরি বাংলা কমান্ড ইনপুট বক্স
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("বাংলায় লিখুন (যেমন: ইউটিউব ওপেন করো)", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            IconButton(
                onClick = {
                    val trimmed = commandText.trim()
                    if (trimmed.isNotEmpty()) {
                        commandText = ""
                        startVoiceService(VoiceService.ACTION_PROCESS_TEXT, trimmed)
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF2DD4BF))
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "Send",
                    tint = Color(0xFF041318)
                )
            }
        }

        // কথোপকথনের ইতিহাস
        Text(
            text = "কথোপকথন ও আবেগের ইতিহাস (${chatList.size})",
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = Color(0xFF94A3B8)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A171D))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (chatList.isEmpty()) {
                item {
                    Text(
                        text = "এখনো কোনো কথা হয়নি। ভাসমান বাবল চালু করে বাংলায় কথা বলুন!",
                        color = Color(0xFF64748B),
                        fontSize = 13.sp
                    )
                }
            } else {
                items(chatList) { entry ->
                    val isUser = entry.sender == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isUser) Color(0xFF134E4A) else Color(0xFF1E293B)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isUser) Color(0xFF2DD4BF).copy(alpha = 0.35f)
                                    else Color(0xFF334155),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(10.dp)
                        ) {
                            if (!isUser) {
                                Text(
                                    text = "কথা AI • ${entry.emotion}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF5EEAD4)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                            Text(
                                text = entry.text,
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    buttonText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            color = if (granted) Color(0xFF6EE7B7) else Color(0xFFE2E8F0),
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Text(
                text = "চালু আছে ✓",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF34D399)
            )
        } else {
            OutlinedButton(
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(text = buttonText, fontSize = 11.sp)
            }
        }
    }
}
