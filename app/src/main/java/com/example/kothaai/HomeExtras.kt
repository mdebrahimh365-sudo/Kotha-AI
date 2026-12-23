package com.example.kothaai

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QuickRail(goTo: (Int) -> Unit, orb: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    var chat by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        orb()
        Column(Modifier.align(Alignment.CenterStart)) {
            TextButton({ goTo(1) }) { Text("📌") }
            TextButton({ chat = true }) { Text("💬") }
            TextButton({
                val all = Persona.values()
                val next = all[(UiState.persona.ordinal + 1) % all.size]
                prefs.personality = next
                UiState.reply = next.label
            }) { Text("💜") }
            TextButton({ goTo(3) }) { Text("⚙️") }
            TextButton({ context.startActivity(Intent(context, CameraActivity::class.java)) }) { Text("📷") }
        }
    }
    if (chat) AlertDialog(
        onDismissRequest = { chat = false },
        confirmButton = { TextButton({ chat = false }) { Text("বন্ধ") } },
        title = { Text("আলাপ") },
        text = { Text(UiState.chat.joinToString("\n\n") { "তুমি: ${it.first}\nকথা AI: ${it.second}" }.ifEmpty { "এখনো কোনো আলাপ নেই।" }) }
    )
}

@Composable
fun HomeCards() {
    val context = LocalContext.current
    val store = remember { context.getSharedPreferences("tasks", Context.MODE_PRIVATE) }
    var tasks by remember { mutableStateOf(store.getString("list", "")!!.split("\n").filter { it.isNotBlank() }) }
    var news by remember { mutableStateOf("খবর আনা হচ্ছে…") }
    var adding by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    fun save(list: List<String>) {
        tasks = list
        store.edit().putString("list", list.joinToString("\n")).apply()
    }
    LaunchedEffect(Unit) {
        news = withContext(Dispatchers.IO) {
            try {
                val c = java.net.URL("https://feeds.bbci.co.uk/bengali/rss.xml").openConnection()
                c.connectTimeout = 5000
                c.readTimeout = 5000
                val xml = c.getInputStream().bufferedReader().use { it.readText() }
                Regex("<item>.*?<title>(?:<!\\[CDATA\\[)?(.*?)(?:]]>)?</title>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(xml).take(3).joinToString("\n") { "• " + it.groupValues[1] }
                    .ifEmpty { "খবর পাওয়া গেল না।" }
            } catch (e: Exception) {
                "অফলাইন: খবর আনা যায়নি।"
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Text("আজকের খবর (BBC বাংলা)\n$news", Modifier.padding(12.dp))
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("আজকের কাজ")
                tasks.forEachIndexed { i, task ->
                    Text("☐ $task", Modifier.clickable { save(tasks.filterIndexed { j, _ -> j != i }) }.padding(4.dp))
                }
                TextButton({ adding = true }) { Text("+ কাজ যোগ করো") }
            }
        }
    }
    if (adding) AlertDialog(
        onDismissRequest = { adding = false },
        confirmButton = {
            TextButton({
                if (draft.isNotBlank()) save(tasks + draft.trim())
                draft = ""
                adding = false
            }) { Text("যোগ করো") }
        },
        text = { OutlinedTextField(draft, { draft = it }, label = { Text("নতুন কাজ") }) }
    )
}
