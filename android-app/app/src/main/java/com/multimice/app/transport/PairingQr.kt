package com.multimice.app.transport

import java.net.URI
import java.net.URLDecoder

data class PairingQr(
    val host: String,
    val port: Int,
    val secret: String,
    val laptopName: String,
)

object PairingQrParser {
    private val requiredKeys = setOf("h", "p", "s", "n")

    fun parse(raw: String): PairingQr? {
        return try {
            val uri = URI(raw.trim())
            if (uri.scheme != "multimice" || uri.host != "pair") return null
            val query = uri.rawQuery ?: return null
            val params = queryParams(query)
            if (params.keys != requiredKeys) return null

            val host = params.getValue("h")
            val port = params.getValue("p").toIntOrNull() ?: return null
            val secret = params.getValue("s")
            val name = params.getValue("n")
            if (host.isBlank() || port !in 1..65535 || secret.isBlank()) return null

            PairingQr(host, port, secret, name)
        } catch (_: Exception) {
            null
        }
    }

    private fun queryParams(rawQuery: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split("&")) {
            val index = pair.indexOf('=')
            if (index <= 0) return emptyMap()
            val key = URLDecoder.decode(pair.substring(0, index), "UTF-8")
            val value = URLDecoder.decode(pair.substring(index + 1), "UTF-8")
            if (key in result) return emptyMap()
            result[key] = value
        }
        return result
    }
}