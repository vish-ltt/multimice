package com.multimice.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.multimice.app.transport.LaptopDiscovery
import com.multimice.app.transport.PairingQrParser

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ControlUi() }
    }
}

@Composable
private fun ControlUi() {
    val context = LocalContext.current.applicationContext
    val pairingPrefs = remember { context.getSharedPreferences("multimice-pairing", Context.MODE_PRIVATE) }

    var laptopIp by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("47800") }
    var code by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Disconnected") }
    var page by remember { mutableStateOf("Pair") }
    var advanced by remember { mutableStateOf(false) }
    var paired by remember { mutableStateOf(pairingPrefs.getBoolean("auto-paired", false)) }
    var laptopName by remember { mutableStateOf(pairingPrefs.getString("laptop-name", "your laptop") ?: "your laptop") }

    val client = remember { LanClient(context) { status = it } }

    val discovery = remember(client) {
        LaptopDiscovery(context) { endpoint ->
            if (paired && endpoint.name == laptopName && !status.startsWith("Connected")) {
                client.connect(endpoint.host, endpoint.port, "")
            }
        }
    }

    DisposableEffect(discovery) { onDispose { discovery.close() } }
    DisposableEffect(client) { onDispose { client.disconnect() } }

    LaunchedEffect(Unit) {
        if (paired) {
            val savedHost = pairingPrefs.getString("laptop-host", null)
            val savedPort = pairingPrefs.getInt("laptop-port", 47800)
            if (!savedHost.isNullOrBlank()) client.connect(savedHost, savedPort, "")
            discovery.start()
        }
    }

    LaunchedEffect(status) {
        if (!status.startsWith("Connected") && paired) discovery.start()
    }

    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val raw = result.data?.getStringExtra("pairing_uri")
        val pairing = raw?.let(PairingQrParser::parse)
        if (pairing == null) {
            status = "Could not read a multimice pairing QR. Try scanning again."
        } else {
            laptopIp = pairing.host
            port = pairing.port.toString()
            code = pairing.secret
            laptopName = pairing.laptopName
            paired = true
            pairingPrefs.edit()
                .putBoolean("auto-paired", true)
                .putString("laptop-host", pairing.host)
                .putInt("laptop-port", pairing.port)
                .putString("laptop-name", pairing.laptopName)
                .apply()
            client.connect(pairing.host, pairing.port, pairing.secret)
        }
    }

    MaterialTheme {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("multimice", style = MaterialTheme.typography.headlineMedium)

            val headline = when {
                status.startsWith("Connected") -> "Connected to $laptopName"
                paired -> "Looking for your laptop…"
                else -> "Not paired yet"
            }
            Text(headline, style = MaterialTheme.typography.bodyLarge)
            if (!status.startsWith("Connected")) {
                Text(status, style = MaterialTheme.typography.bodySmall)
            }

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
                    onConnect = { client.connect(laptopIp, port.toIntOrNull() ?: 47800, code) },
                    advanced = advanced,
                    onAdvanced = { advanced = !advanced },
                    onScan = { scanner.launch(Intent(context, QrScannerActivity::class.java)) },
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
    advanced: Boolean,
    onAdvanced: () -> Unit,
    onScan: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Text("Scan the QR code shown by multimice on your laptop. Both devices need the same Wi-Fi.")
    Button(onClick = onScan) { Text("Scan QR to pair") }
    Button(onClick = onAdvanced) {
        Text(if (advanced) "Hide advanced options" else "Advanced: enter IP")
    }
    if (advanced) {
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
            label = { Text("Pairing code or QR secret") },
            singleLine = true,
        )
        Button(onClick = onConnect) { Text("Pair and connect") }
    }
    Button(onClick = onDisconnect) { Text("Disconnect") }
}

@Composable
private fun TrackpadScreen(client: LanClient, onDisconnect: () -> Unit) {
    var typed by remember { mutableStateOf("") }

    Text("Drag to move. Tap = left click. Two-finger tap = right click. Three-finger tap = middle click. Double-tap then drag = drag.")

    Box(
        Modifier
            .fillMaxWidth()
            .height(340.dp)
            .pointerInput(client) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    TrackpadMapper.reset()
                    var fingers = 1
                    var moved = false
                    var dragging = false
                    val startedAt = System.currentTimeMillis()
                    if (System.currentTimeMillis() - lastTapTime < 300) {
                        dragging = true
                        client.pressButton(0, true)
                    }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val active = event.changes.filter { it.pressed }
                        fingers = maxOf(fingers, active.size)

                        if (active.isEmpty()) {
                            val quick = System.currentTimeMillis() - startedAt < 250
                            if (dragging) {
                                client.pressButton(0, false)
                            } else if (!moved && quick) {
                                when (fingers) {
                                    1 -> client.tap()
                                    2 -> client.rightClick()
                                    3 -> client.middleClick()
                                }
                                lastTapTime = System.currentTimeMillis()
                            }
                            break
                        }

                        if (active.size >= 2) {
                            val deltaY = active.map { it.position.y - it.previousPosition.y }.average().toFloat()
                            val deltaX = active.map { it.position.x - it.previousPosition.x }.average().toFloat()
                            val amount = TrackpadMapper.scrollAmount(deltaY)
                            if (amount != 0) {
                                client.scroll(amount)
                                moved = true
                            }
                            val hAmount = TrackpadMapper.scrollAmount(deltaX)
                            if (hAmount != 0) {
                                client.hscroll(hAmount)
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

    OutlinedTextField(
        value = typed,
        onValueChange = { newValue ->
            if (newValue.length > typed.length) {
                client.typeText(newValue.substring(typed.length))
            } else if (newValue.length < typed.length) {
                repeat(typed.length - newValue.length) { client.key(1) }
            }
            typed = newValue
        },
        label = { Text("Type here (sent to laptop)") },
        modifier = Modifier.fillMaxWidth(),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { client.key(3) }) { Text("Enter") }
        Button(onClick = { client.key(2) }) { Text("Tab") }
        Button(onClick = { client.key(4) }) { Text("Esc") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { client.key(5) }) { Text("←") }
        Button(onClick = { client.key(6) }) { Text("↑") }
        Button(onClick = { client.key(8) }) { Text("↓") }
        Button(onClick = { client.key(7) }) { Text("→") }
    }

    Button(onClick = onDisconnect) { Text("Disconnect") }
}

private var lastTapTime = 0L