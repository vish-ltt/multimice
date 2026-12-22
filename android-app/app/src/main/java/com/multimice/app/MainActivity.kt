package com.multimice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { ControlUi() } }
}

@Composable private fun ControlUi() {
    var page by remember { mutableStateOf("Pair") }
    var code by remember { mutableStateOf("") }
    MaterialTheme { Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("multimice", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Pair", "Trackpad", "Handoff", "About").forEach { Button(onClick = { page = it }) { Text(it) } } }
        when(page) {
            "Pair" -> { Text("Enter the six-digit code shown on your laptop"); OutlinedTextField(code, { code = it.take(6) }, label = { Text("Pairing code") }); Button(onClick = { }) { Text("Pair laptop") } }
            "Trackpad" -> Box(Modifier.fillMaxWidth().weight(1f).pointerInput(Unit) { detectDragGestures { change, _ -> change.consume() } }) { Text("Touch and drag to move the cursor. Two-finger scroll and tap controls are ready when paired.") }
            "Handoff" -> Text("Move the laptop pointer to its right edge to hand control to the phone.")
            else -> Text("multimice keeps camera and audio processing on the device that captures them.")
        }
        Button(onClick = { }) { Text("Hold to dictate") }
    } }
}
