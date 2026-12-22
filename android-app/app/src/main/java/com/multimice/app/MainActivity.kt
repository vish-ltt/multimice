package com.multimice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.multimice.app.input.TrackpadMapper
import com.multimice.app.transport.LanClient

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ControlUi() }
    }
}

@Composable
private fun ControlUi() {
    val context = LocalContext.current.applicationContext
    var laptopIp by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("47800") }
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Disconnected") }
    var page by remember { mutableStateOf("Pair") }
    val client = remember { LanClient(context) { status = it } }
    DisposableEffect(client) { onDispose { client.disconnect() } }

    MaterialTheme {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("multimice", style = MaterialTheme.typography.headlineMedium)
            Text(status, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { page = "Pair" }) { Text("Pair") }
                Button(onClick = { page = "Trackpad" }) { Text("Trackpad") }
            }
            if (page == "Pair") {
                Text("On the laptop, run multimice.exe start. Enter the address and pairing code it prints.")
                OutlinedTextField(laptopIp, { laptopIp = it }, label = { Text("Laptop IP address") }, singleLine = true)
                OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port") }, singleLine = true)
                OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit pairing code") }, singleLine = true)
                Button(onClick = {
                    val parsedPort = port.toIntOrNull() ?: 47800
                    client.connect(laptopIp, parsedPort, code)
                }) { Text("Pair and connect") }
                Button(onClick = { client.disconnect() }) { Text("Disconnect") }
            } else {
                Text("Drag to move. Tap for a left click. Drag with two fingers to scroll.")
                Box(
                    Modifier.fillMaxWidth().height(380.dp)
                        .pointerInput(client) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                var moved = false
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val active = event.changes.filter { it.pressed }
                                    if (active.isEmpty()) {
                                        if (!moved) client.tap()
                                        break
                                    }
                                    if (active.size >= 2) {
                                        val deltaY = active.map { it.position.y - it.previousPosition.y }.average().toFloat()
                                        val amount = TrackpadMapper.scrollAmount(deltaY)
                                        if (amount != 0) { client.scroll(amount); moved = true }
                                    } else {
                                        val change = active[0]
                                        val (dx, dy) = TrackpadMapper.moveDelta(change.position.x - change.previousPosition.x, change.position.y - change.previousPosition.y)
                                        if (dx != 0 || dy != 0) { client.move(dx, dy); moved = true }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        },
                ) { Text("Trackpad surface", Modifier.padding(16.dp)) }
                Button(onClick = { client.disconnect(); page = "Pair" }) { Text("Disconnect") }
            }
        }
    }
}
