package com.multimice.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.multimice.app.input.TrackpadMapper
import com.multimice.app.transport.LanClient
import com.multimice.app.transport.LaptopDiscovery
import com.multimice.app.transport.PairingQrParser
import com.multimice.app.ui.MultimiceColors
import kotlinx.coroutines.delay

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
    var advanced by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var paired by remember { mutableStateOf(pairingPrefs.getBoolean("auto-paired", false)) }
    var laptopName by remember { mutableStateOf(pairingPrefs.getString("laptop-name", "your laptop") ?: "your laptop") }
    var pairingOpen by remember { mutableStateOf(false) }
    var volume by remember { mutableStateOf(50) }
    var muted by remember { mutableStateOf(false) }

    val client = remember { LanClient(context, onVolume = { level, isMuted -> volume = level; muted = isMuted }) { status = it } }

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
            pairingOpen = false
        }
    }

    val connected = status.startsWith("Connected")
    val headline = when {
        connected -> "Connected to $laptopName"
        paired -> "Reconnecting to $laptopName…"
        else -> "Not paired yet"
    }
    val dotColor = when {
        connected -> Color(0xFF2E9E5B)
        paired -> Color(0xFFE0A100)
        else -> Color(0xFFD64545)
    }

    MaterialTheme {
        Box(Modifier.fillMaxSize().background(MultimiceColors.PanelBrown)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MultimiceColors.PanelBrown)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                        .background(MultimiceColors.Slate).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("MULTIMICE", Modifier.weight(1f), color = MultimiceColors.Ink, fontWeight = FontWeight.Black, fontSize = 28.sp)
                    Text("●", color = MultimiceColors.Ink, fontSize = 30.sp)
                }
                StatusLine(headline, dotColor)
                if (!connected && status.isNotBlank()) {
                    Text(status, color = MultimiceColors.White, fontSize = 12.sp)
                }

                // Pairing and connection controls
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlButton(
                        label = "PAIR\nQR",
                        color = MultimiceColors.Slate,
                        textColor = MultimiceColors.Ink,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.size(width = 82.dp, height = 72.dp),
                    ) { pairingOpen = true }
                    ControlButton(
                        label = "DISCONNECT",
                        color = MultimiceColors.White,
                        textColor = MultimiceColors.Ink,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) { confirmDisconnect = true }
                }

                // Quick actions
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlButton(
                        label = "PrtSc",
                        color = MultimiceColors.White,
                        textColor = MultimiceColors.Ink,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) { client.key(10) }
                    Spacer(Modifier.width(10.dp))
                    ControlButton(
                        label = "copy",
                        color = MultimiceColors.White,
                        textColor = MultimiceColors.Ink,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) { client.key(11) }
                    Spacer(Modifier.width(10.dp))
                    ControlButton(
                        label = "paste", color = MultimiceColors.White, textColor = MultimiceColors.Ink,
                        shape = RoundedCornerShape(50), modifier = Modifier.weight(1f).height(52.dp),
                    ) { client.key(12) }
                }

                // Main card
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(MultimiceColors.PageGrey)
                        .padding(14.dp),
                ) {
                    TrackpadContent(client, connected, volume, muted) { level, isMuted ->
                        volume = level
                        muted = isMuted
                        client.volume(level, isMuted)
                    }
                }

                // Bottom row: ENTER, TAB, ESC
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlButton(
                        label = "ENTER",
                        color = MultimiceColors.Slate,
                        textColor = MultimiceColors.Ink,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1.2f).height(72.dp),
                    ) { client.key(3) }
                    ControlButton(
                        label = "TAB",
                        color = MultimiceColors.Slate,
                        textColor = MultimiceColors.Ink,
                        shape = CircleShape,
                        modifier = Modifier.size(72.dp),
                    ) { client.key(2) }
                    ControlButton(
                        label = "ESC",
                        color = MultimiceColors.Slate,
                        textColor = MultimiceColors.Ink,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1.2f).height(72.dp),
                    ) { client.key(4) }
                }
            }
        }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect?") },
            text = { Text("The laptop will stop receiving input from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisconnect = false
                    client.disconnect()
                    pairingOpen = false
                }) { Text("Disconnect") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") }
            },
        )
    }

    if (pairingOpen) {
        AlertDialog(
            onDismissRequest = { pairingOpen = false },
            title = { Text("Pair laptop") },
            text = {
                PairContent(
                    laptopIp, { laptopIp = it }, port, { port = it.filter(Char::isDigit).take(5) },
                    code, { code = it }, advanced, { advanced = !advanced },
                    { client.connect(laptopIp, port.toIntOrNull() ?: 47800, code); pairingOpen = false },
                    { scanner.launch(Intent(context, QrScannerActivity::class.java)); pairingOpen = false },
                )
            },
            confirmButton = { TextButton(onClick = { pairingOpen = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun StatusLine(text: String, dot: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(8.dp))
        Text(text, color = MultimiceColors.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun ControlButton(
    label: String,
    color: Color,
    textColor: Color,
    shape: Shape,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = textColor),
    ) {
        Text(label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, fontSize = 15.sp)
    }
}

@Composable
private fun PairContent(
    laptopIp: String,
    onIpChange: (String) -> Unit,
    port: String,
    onPortChange: (String) -> Unit,
    code: String,
    onCodeChange: (String) -> Unit,
    advanced: Boolean,
    onAdvanced: () -> Unit,
    onConnect: () -> Unit,
    onScan: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Scan the QR code on your laptop. Both devices need the same Wi-Fi.",
            color = MultimiceColors.Ink,
            fontSize = 14.sp,
        )
        ControlButton(
            label = "SCAN QR TO PAIR",
            color = MultimiceColors.Slate,
            textColor = MultimiceColors.Ink,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(56.dp),
            onClick = onScan,
        )
        ControlButton(
            label = if (advanced) "HIDE ADVANCED" else "ADVANCED: ENTER IP",
            color = MultimiceColors.White,
            textColor = MultimiceColors.Ink,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            onClick = onAdvanced,
        )
        if (advanced) {
            OutlinedTextField(
                value = laptopIp,
                onValueChange = onIpChange,
                label = { Text("Laptop IP address") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = port,
                onValueChange = onPortChange,
                label = { Text("Port") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = code,
                onValueChange = onCodeChange,
                label = { Text("Pairing code or QR secret") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            ControlButton(
                label = "PAIR AND CONNECT",
                color = MultimiceColors.Slate,
                textColor = MultimiceColors.Ink,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                onClick = onConnect,
            )
        }
    }
}

@Composable
private fun TrackpadContent(client: LanClient, connected: Boolean, volume: Int, muted: Boolean, onVolume: (Int, Boolean) -> Unit) {
    Column(
        Modifier.fillMaxSize().alpha(if (connected) 1f else 0.4f),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                TrackPadSurface(client)
            }
            VolumeStrip(Modifier.fillMaxHeight(), volume, muted, connected, onVolume)
        }
        TextPill(connected = connected, onInsert = { client.typeText(it) }, onBackspace = { client.key(1) })
    }
}

@Composable
private fun TrackPadSurface(client: LanClient) {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(MultimiceColors.Slate)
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
                        val event = awaitPointerEvent()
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
        contentAlignment = Alignment.Center,
    ) {
        Text("TRACK PAD", color = MultimiceColors.Muted, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun VolumeStrip(modifier: Modifier, level: Int, muted: Boolean, connected: Boolean, onVolume: (Int, Boolean) -> Unit) {
    val volume = level.coerceIn(0, 100) / 100f
    val currentLevel by androidx.compose.runtime.rememberUpdatedState(level)
    val currentMuted by androidx.compose.runtime.rememberUpdatedState(muted)
    val sendVolume by androidx.compose.runtime.rememberUpdatedState(onVolume)
    var dragging by remember { mutableStateOf(false) }
    var showing by remember { mutableStateOf(false) }
    var trackHeight by remember { mutableStateOf(1f) }
    var dragLevel by remember { mutableStateOf(0f) }
    var lastSentAt by remember { mutableStateOf(0L) }

    // Fade the strip out a moment after the finger lifts.
    LaunchedEffect(dragging, showing) {
        if (showing && !dragging) {
            delay(700)
            showing = false
        }
    }

    Box(
        modifier
            .width(56.dp)
            .onSizeChanged { trackHeight = it.height.coerceAtLeast(1).toFloat() }
            .pointerInput(connected) {
                detectTapGestures(onTap = {
                    if (connected) {
                        sendVolume(currentLevel, !currentMuted)
                        showing = true
                    }
                })
            }
            .pointerInput(connected) {
                detectVerticalDragGestures(
                    onDragStart = {
                        dragging = true
                        showing = true
                        dragLevel = currentLevel.toFloat()
                    },
                    onDragEnd = {
                        if (connected) sendVolume(dragLevel.toInt().coerceIn(0, 100), false)
                        dragging = false
                    },
                    onDragCancel = { dragging = false },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        if (connected) {
                            dragLevel = (dragLevel - amount / trackHeight * 100).coerceIn(0f, 100f)
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (now - lastSentAt >= 33) {
                                sendVolume(dragLevel.toInt(), false)
                                lastSentAt = now
                            }
                        }
                    },
                )
            },
    ) {
        AnimatedVisibility(
            visible = showing,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(600)),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .width(44.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MultimiceColors.Slate),
                )
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (dragging) {
                        Text(
                            "${(volume * 100).toInt()}%",
                            color = MultimiceColors.Ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.weight((1f - volume).coerceAtLeast(0.001f)))
                    Box(
                        Modifier
                            .width(56.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MultimiceColors.PanelBrown),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (muted) {
                            Text("MUTE", color = MultimiceColors.White, fontWeight = FontWeight.Bold, fontSize = 9.sp)
                        }
                    }
                    Spacer(Modifier.weight(volume.coerceAtLeast(0.001f)))
                }
            }
        }
    }
}

@Composable
private fun TextPill(connected: Boolean, onInsert: (String) -> Unit, onBackspace: () -> Unit) {
    var draft by remember { mutableStateOf("") }
    LaunchedEffect(connected) { if (!connected) draft = "" }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(MultimiceColors.White)
            .padding(start = 6.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = draft,
            onValueChange = { next ->
                if (connected) {
                    // Replace the changed tail, including IME corrections and deletions.
                    var prefix = 0
                    while (prefix < draft.length && prefix < next.length && draft[prefix] == next[prefix]) prefix++
                    if (prefix > 0 && prefix < draft.length && Character.isHighSurrogate(draft[prefix - 1])) prefix--
                    val removed = draft.codePointCount(prefix, draft.length)
                    repeat(removed) { onBackspace() }
                    if (prefix < next.length) onInsert(next.substring(prefix))
                    draft = next
                }
            },
            enabled = connected,
            placeholder = { Text("TEXT", color = MultimiceColors.Muted) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MultimiceColors.White,
                unfocusedContainerColor = MultimiceColors.White,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
            ),
        )
    }
}

private var lastTapTime = 0L
