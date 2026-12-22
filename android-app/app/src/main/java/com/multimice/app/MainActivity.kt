package com.multimice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.spacedBy
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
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
    DisposableEffect(client) {
        onDispose { client.disconnect() }
    }

    MaterialTheme {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("multimice", style = MaterialTheme.typography.headlineMedium)
            Text(status, style = MaterialTheme.typography.bodyMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { page = "Pair" }) { Text("Pair") }
                Button(onClick = { page = "Trackpad" }) { Text("Trackpad") }
            }

            if (page == "Pair") {
                PairScreen(
                    laptopIp = laptopIp,
                    onIpChange = { laptopIp = it },
                    port = port,
                    onPortChange = { port = it.filter(Char::isDigit).take(5) },
                    code = code,
                    onCodeChange = { code = it.filter(Char::isDigit).take(6) },
                    onConnect = {
                        val parsedPort = port.toIntOrNull() ?: 47800
                        client.connect(laptopIp, parsedPort, code)
                    },
                    onDisconnect = { client.disconnect() },
                )
            } else {
                TrackpadScreen(
                    client = client,
                    onDisconnect = {
                        client.disconnect()
                        page = "Pair"
                    },
                )
            }
        }
    }
}

@Composable
private fun PairScreen(
    laptopIp: String,
    onIpChange: (String) -> Unit,
    port: String,
    onPortChange: (String) -> Unit,
    code: String,
    onCodeChange: (String) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Text("On the laptop, run multimice.exe start. Enter the address and pairing code it prints.")
    OutlinedTextField(
        value = laptopIp,
        onValueChange = onIpChange,
        label = { Text("Laptop IP address") },
        singleLine = true,
    )
    OutlinedTextField(
        value = port,
        onValueChange = onPortChange,
        label = { Text("Port") },
        singleLine = true,
    )
    OutlinedTextField(
        value = code,
        onValueChange = onCodeChange,
        label = { Text("6-digit pairing code") },
        singleLine = true,
    )
    Button(onClick = onConnect) { Text("Pair and connect") }
    Button(onClick = onDisconnect) { Text("Disconnect") }
}

@Composable
private fun TrackpadScreen(client: LanClient, onDisconnect: () -> Unit) {
    Text("Drag to move. Tap for a left click. Drag with two fingers to scroll.")
    Box(
        Modifier
            .fillMaxWidth()
            .height(380.dp)
            .pointerInput(client) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val active = event.changes.filter { it.pressed }

                        if (active.isEmpty()) {
                            // Finger lifted without moving counts as a tap.
                            if (!moved) client.tap()
                            break
                        }

                        if (active.size >= 2) {
                            val deltaY = active
                                .map { it.position.y - it.previousPosition.y }
                                .average()
                                .toFloat()
                            val amount = TrackpadMapper.scrollAmount(deltaY)
                            if (amount != 0) {
                                client.scroll(amount)
                                moved = true
                            }
                        } else {
                            val change = active[0]
                            val (dx, dy) = TrackpadMapper.moveDelta(
                                change.position.x - change.previousPosition.x,
                                change.position.y - change.previousPosition.y,
                            )
                            if (dx != 0 || dy != 0) {
                                client.move(dx, dy)
                                moved = true
                            }
                        }

                        event.changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        Text("Trackpad surface", Modifier.padding(16.dp))
    }
    Button(onClick = onDisconnect) { Text("Disconnect") }
}