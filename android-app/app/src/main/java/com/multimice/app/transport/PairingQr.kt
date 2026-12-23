package com.multimice.app.transport

import android.net.Uri

data class PairingQr(val host: String, val port: Int, val secret: String, val laptopName: String)

object PairingQrParser {
    fun parse(raw: String): PairingQr? = try {
        val uri = Uri.parse(raw)
        if (uri.scheme != "multimice" || uri.host != "pair" || uri.path.isNotEmpty()) return null
        val names = uri.queryParameterNames
        if (names != setOf("h", "p", "s", "n")) return null
        val host = uri.getQueryParameter("h")?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.getQueryParameter("p")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        val secret = uri.getQueryParameter("s")?.takeIf { it.isNotBlank() } ?: return null
        val name = uri.getQueryParameter("n")?.takeIf { it.isNotBlank() } ?: return null
        PairingQr(host, port, secret, name)
    } catch (_: Exception) { null }
}

fun pairingStatus(connectedName: String?, paired: Boolean): String = when {
    connectedName != null -> "Connected to $connectedName"
    paired -> "Looking for your laptop…"
    else -> "Not paired yet"
}
