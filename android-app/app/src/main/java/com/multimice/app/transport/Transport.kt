package com.multimice.app.transport

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream

/** Ordered full-duplex byte stream used by the shared multimice frame protocol. */
interface Transport : Closeable {
    val input: InputStream
    val output: OutputStream
    val peerId: String
}

/** RFCOMM uses the platform BluetoothSocket streams and does not add another framing layer. */
class RfcommTransport(
    private val socket: android.bluetooth.BluetoothSocket,
) : Transport {
    override val input: InputStream get() = socket.inputStream
    override val output: OutputStream get() = socket.outputStream
    override val peerId: String get() = socket.remoteDevice.address
    override fun close() = socket.close()
}
