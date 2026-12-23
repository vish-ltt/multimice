package com.multimice.app.transport

// Maps the saved laptop name and connection state to the status line the user sees.
fun pairingStatus(laptopName: String?, connecting: Boolean): String = when {
    laptopName != null -> "Connected to $laptopName"
    connecting -> "Looking for your laptop\u2026"
    else -> "Not paired yet"
}