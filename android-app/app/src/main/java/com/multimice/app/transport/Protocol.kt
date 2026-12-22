package com.multimice.app.transport

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class Frame(val type: Int, val payload: ByteArray)
object Protocol {
    const val MAX_PAYLOAD = 65536
    private val valid = setOf(1, 2, 3, 4, 5, 6, 8)
    fun encode(type: Int, payload: ByteArray = byteArrayOf()): ByteArray {
        require(type in valid && payload.size <= MAX_PAYLOAD)
        return ByteBuffer.allocate(6 + payload.size).order(ByteOrder.BIG_ENDIAN)
            .put(1).put(type.toByte()).putInt(payload.size).put(payload).array()
    }
    fun decode(bytes: ByteArray): Frame {
        require(bytes.size >= 6)
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        require((b.get().toInt() and 255) == 1)
        val type = b.get().toInt() and 255
        val length = b.int
        require(type in valid && length in 0..MAX_PAYLOAD && bytes.size == 6 + length)
        val payload = ByteArray(length); b.get(payload)
        when (type) { 2 -> require(length == 0); 3 -> require(length == 4); 4 -> require(length == 2 && (payload[0].toInt() and 255) in 0..1 && (payload[1].toInt() and 255) in 0..1); 5 -> require(length == 1); 8 -> require(length == 8); 6 -> { require(length >= 8); payload.copyOfRange(8, length).toString(Charsets.UTF_8) } }
        return Frame(type, payload)
    }
}
