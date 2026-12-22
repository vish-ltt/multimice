package com.multimice.app.transport

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import com.multimice.app.input.TrackpadMapper

class ProtocolTest {
    @Test fun moveRoundTrip() { val bytes = Protocol.encode(3, byteArrayOf(0, 1, 255.toByte(), 254.toByte())); assertEquals(3, Protocol.decode(bytes).type) }
    @Test(expected = IllegalArgumentException::class) fun rejectsVersion() { Protocol.decode(byteArrayOf(2, 2, 0, 0, 0, 0)) }
    @Test(expected = IllegalArgumentException::class) fun rejectsTruncated() { Protocol.decode(byteArrayOf(1, 3, 0, 0, 0, 4, 1)) }
    @Test(expected = IllegalArgumentException::class) fun rejectsOversize() { Protocol.decode(byteArrayOf(1, 3, 0, 1, 0, 1)) }
    @Test fun decodesSharedMoveFixture() {
        val fixtures = File(System.getProperty("multimice.fixtures"), "move.bin")
        assertTrue("shared protocol fixture is missing", fixtures.isFile)
        val frame = Protocol.decode(fixtures.readBytes())
        assertEquals(3, frame.type)
        assertArrayEquals(byteArrayOf(0, 1, 255.toByte(), 254.toByte()), frame.payload)
    }
    @Test fun decodesSharedTextFixture() {
        val fixtures = File(System.getProperty("multimice.fixtures"), "text.bin")
        assertTrue("shared protocol fixture is missing", fixtures.isFile)
        val frame = Protocol.decode(fixtures.readBytes())
        assertEquals(6, frame.type)
        assertEquals("ok", frame.payload.copyOfRange(8, frame.payload.size).toString(Charsets.UTF_8))
    }
    @Test fun rejectsSharedInvalidFixtures() {
        val directory = File(System.getProperty("multimice.fixtures"))
        listOf("truncated", "unknown-version", "oversized").forEach { name ->
            val frame = File(directory, "$name.bin")
            assertTrue("shared fixture $name is missing", frame.isFile)
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { Protocol.decode(frame.readBytes()) }
        }
    }
    @Test fun mapsTrackpadMotionAndScroll() {
        assertEquals(4 to -3, TrackpadMapper.moveDelta(3.6f, -2.7f))
        assertEquals(-2, TrackpadMapper.scrollAmount(48f))
    }
}
