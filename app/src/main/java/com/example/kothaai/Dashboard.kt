package com.example.kothaai

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dashboard(onStop: () -> Unit, onListen: () -> Unit, onScreen: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val mood = when (UiState.emotion.name) {
        "HAPPY" -> "খুশি ও প্রাণবন্ত"
        "SAD" -> "চিন্তিত"
        "NORMAL" -> "স্বাভাবিক"
        else -> UiState.emotion.name
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(UiState.male, { prefs.maleVoice = true }, { Text("👦 ছেলে") })
            FilterChip(!UiState.male, { prefs.maleVoice = false }, { Text("👧 মেয়ে") })
        }
        AssistChip({}, { Text(UiState.emotion.emoji + " " + mood) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onScreen) { Text("স্ক্রিন পড়ো") }
            OutlinedButton(onStop) { Text("■ থামো") }
            Button(onListen) { Text("🎤 বলো") }
        }
    }
}
