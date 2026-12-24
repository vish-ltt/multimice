package com.multimice.app.transport

import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.CodingErrorAction

data class Frame(val type: Int, val payload: ByteArray)

object Protocol {
    const val MAX_PAYLOAD = 65536
    private val valid = setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)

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
        val payload = ByteArray(length)
        b.get(payload)
        when (type) {
            2 -> require(length == 0)
            3 -> require(length == 4)
            4 -> require(length == 2 && (payload[0].toInt() and 255) in 0..2 && (payload[1].toInt() and 255) in 0..1)
            5, 7, 9 -> require(length == 1)
            8 -> require(length == 8)
            10 -> require(length == 2 && (payload[0].toInt() and 255) <= 100 && (payload[1].toInt() and 255) <= 1)
            6 -> {
                require(length >= 8)
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(payload, 8, length - 8))
            }
        }
        return Frame(type, payload)
    }

    fun read(input: InputStream): Frame {
        val stream = DataInputStream(input)
        val header = ByteArray(6)
        stream.readFully(header)
        val size = ByteBuffer.wrap(header, 2, 4).order(ByteOrder.BIG_ENDIAN).int
        require(size in 0..MAX_PAYLOAD)
        val frame = ByteArray(6 + size)
        header.copyInto(frame)
        stream.readFully(frame, 6, size)
        return decode(frame)
    }

    fun move(dx: Int, dy: Int) = encode(
        3,
        ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN)
            .putShort(dx.coerceIn(-32768, 32767).toShort())
            .putShort(dy.coerceIn(-32768, 32767).toShort())
            .array(),
    )

    /** button: 0 = left, 1 = right, 2 = middle. */
    fun button(button: Int, pressed: Boolean) =
        encode(4, byteArrayOf(button.toByte(), (if (pressed) 1 else 0).toByte()))

    fun scroll(amount: Int) = encode(5, byteArrayOf(amount.coerceIn(-127, 127).toByte()))

    fun hscroll(amount: Int) = encode(9, byteArrayOf(amount.coerceIn(-127, 127).toByte()))

    fun volume(level: Int, muted: Boolean) = encode(10, byteArrayOf(level.coerceIn(0, 100).toByte(), (if (muted) 1 else 0).toByte()))

    /** key: 1 Backspace, 2 Tab, 3 Enter, 4 Escape, 5 Left, 6 Up, 7 Right, 8 Down, 9 Delete. */
    fun key(code: Int) = encode(7, byteArrayOf(code.toByte()))

    /** Sends typed text. The id makes a repeated frame harmless on the laptop. */
    fun text(id: Long, text: String): ByteArray {
        val bytes = text.toByteArray(Charsets.UTF_8)
        return encode(
            6,
            ByteBuffer.allocate(8 + bytes.size)
                .order(ByteOrder.BIG_ENDIAN)
                .putLong(id)
                .put(bytes)
                .array(),
        )
    }
}
