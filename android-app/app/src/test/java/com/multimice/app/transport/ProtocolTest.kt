package com.multimice.app.transport

import org.junit.Assert.*
import org.junit.Test

class ProtocolTest {
    @Test fun moveRoundTrip() { val bytes = Protocol.encode(3, byteArrayOf(0, 1, 255.toByte(), 254.toByte())); assertEquals(3, Protocol.decode(bytes).type) }
    @Test(expected = IllegalArgumentException::class) fun rejectsVersion() { Protocol.decode(byteArrayOf(2, 2, 0, 0, 0, 0)) }
    @Test(expected = IllegalArgumentException::class) fun rejectsTruncated() { Protocol.decode(byteArrayOf(1, 3, 0, 0, 0, 4, 1)) }
    @Test(expected = IllegalArgumentException::class) fun rejectsOversize() { Protocol.decode(byteArrayOf(1, 3, 0, 1, 0, 1)) }
}
