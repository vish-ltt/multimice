package com.multimice.app.transport

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Calendar
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal

class LanClient(context: Context, private val onVolume: (Int, Boolean) -> Unit = { _, _ -> }, private val status: (String) -> Unit) {
    private val prefs = context.applicationContext
        .getSharedPreferences("multimice-pairing", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val outputLock = Any()

    // All network writes from the UI happen on this thread, never on the main thread.
    private val sender: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile private var generation = 0
    @Volatile private var socket: SSLSocket? = null
    @Volatile private var beats: ScheduledExecutorService? = null
    @Volatile private var lastStage = "idle"
    private var textId = 0L

    fun connect(host: String, port: Int, code: String) {
        disconnect()
        val session = generation
        Thread {
            try {
                connectBlocking(session, host.trim(), port, code.trim())
                if (session == generation) setStatus("Disconnected: laptop closed the connection")
            } catch (e: SocketTimeoutException) {
                fail(session, "no reply from the laptop")
            } catch (e: Exception) {
                fail(session, "${e.javaClass.simpleName}: ${e.message ?: "connection closed"}")
            }
        }.apply {
            isDaemon = true
            start()
        }
    }

    fun disconnect() {
        generation++
        closeSocket()
        setStatus("Disconnected")
    }

    // Trackpad and mouse
    fun move(dx: Int, dy: Int) = sendAsync(Protocol.move(dx, dy))

    fun tap() {
        sendAsync(Protocol.button(0, true))
        sendAsync(Protocol.button(0, false))
    }

    fun rightClick() {
        sendAsync(Protocol.button(1, true))
        sendAsync(Protocol.button(1, false))
    }

    fun middleClick() {
        sendAsync(Protocol.button(2, true))
        sendAsync(Protocol.button(2, false))
    }

    /** button: 0 = left, 1 = right, 2 = middle. Used for drag, which holds the button. */
    fun pressButton(button: Int, pressed: Boolean) = sendAsync(Protocol.button(button, pressed))

    fun scroll(amount: Int) {
        if (amount != 0) sendAsync(Protocol.scroll(amount))
    }

    fun hscroll(amount: Int) {
        if (amount != 0) sendAsync(Protocol.hscroll(amount))
    }

    // Keyboard
    /** key: 1 Backspace, 2 Tab, 3 Enter, 4 Escape, 5 Left, 6 Up, 7 Right, 8 Down, 9 Delete. */
    fun key(code: Int) = sendAsync(Protocol.key(code))

    fun volume(level: Int, muted: Boolean) = sendAsync(Protocol.volume(level, muted))

    /** Types text on the laptop. Each call gets a new ID, so it is never typed twice. */
    fun typeText(text: String) {
        if (text.isEmpty()) return
        textId += 1
        sendAsync(Protocol.text(textId, text))
    }

    private fun connectBlocking(session: Int, host: String, port: Int, code: String) {
        require(host.isNotBlank()) { "enter the laptop IP address" }
        require(port in 1..65535) { "port must be between 1 and 65535" }
        require(code.isEmpty() || code.matches(Regex("[0-9]{6}")) || code.length >= 8) {
            "pairing code must be 6 digits or a QR secret"
        }

        val pinKey = "server:$host:$port"
        val pinned = prefs.getString(pinKey, null)

        stage(session, "Step 1 of 5: opening connection to $host:$port")
        val trust = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull() ?: throw CertificateException("laptop sent no certificate")
                if (pinned != null && fingerprint(leaf) != pinned) {
                    throw CertificateException("laptop certificate changed since pairing")
                }
            }
        }
        val ssl = SSLContext.getInstance("TLSv1.3")
        ssl.init(null, arrayOf(trust), SecureRandom())
        val client = ssl.socketFactory.createSocket() as SSLSocket
        socket = client
        client.enabledProtocols = arrayOf("TLSv1.3")
        client.connect(InetSocketAddress(host, port), 8000)
        client.soTimeout = 10000

        stage(session, "Step 2 of 5: TLS handshake")
        client.startHandshake()
        val serverCert = client.session.peerCertificates[0] as X509Certificate
        serverCert.checkValidity()
        val serverFingerprint = fingerprint(serverCert)
        if (pinned != null && pinned != serverFingerprint) {
            throw CertificateException("laptop certificate changed")
        }

        val (certBytes, privateKey) = clientIdentity()
        val clientFingerprint = sha256Hex(certBytes)

        stage(session, "Step 3 of 5: sending pairing code")
        writeFrame(
            client,
            Protocol.encode(
                1,
                JSONObject()
                    .put("state", "hello")
                    .put("device_name", Build.MODEL)
                    .put("pairing_code", code)
                    .put("fingerprint", clientFingerprint)
                    .put("client_certificate", Base64.encodeToString(certBytes, Base64.NO_WRAP))
                    .toString()
                    .toByteArray(Charsets.UTF_8),
            ),
        )

        stage(session, "Step 4 of 5: waiting for laptop reply")
        val challenge = Protocol.read(client.inputStream)
        require(challenge.type == 1) {
            "laptop sent frame type ${challenge.type} instead of a challenge"
        }
        val nonce = Base64.decode(
            JSONObject(challenge.payload.toString(Charsets.UTF_8)).getString("nonce"),
            Base64.DEFAULT,
        )

        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(nonce)
        val proof = JSONObject()
            .put("state", "proof")
            .put("fingerprint", clientFingerprint)
            .put("signature", Base64.encodeToString(signer.sign(), Base64.NO_WRAP))

        stage(session, "Step 5 of 5: sending identity proof")
        writeFrame(client, Protocol.encode(1, proof.toString().toByteArray(Charsets.UTF_8)))
        val ack = Protocol.read(client.inputStream)
        require(ack.type == 8) { "laptop answered frame type ${ack.type} instead of ACK" }
        check(prefs.edit().putString(pinKey, serverFingerprint).commit()) {
            "could not save the laptop pin"
        }

        client.soTimeout = 2000
        if (session != generation) return
        lastStage = "Connected"
        setStatus("Connected to $host:$port")
        startHeartbeats(session, client)

        while (session == generation && !client.isClosed) {
            val frame = Protocol.read(client.inputStream)
            if (frame.type == 10) {
                val level = frame.payload[0].toInt() and 255
                val muted = frame.payload[1].toInt() != 0
                mainHandler.post { onVolume(level, muted) }
                continue
            }
            if (frame.type != 2 && frame.type != 8) {
                throw IllegalStateException("unexpected laptop frame ${frame.type}")
            }
        }
    }

    private fun startHeartbeats(session: Int, client: SSLSocket) {
        val timer = Executors.newSingleThreadScheduledExecutor()
        beats = timer
        timer.scheduleAtFixedRate({
            try {
                writeFrame(client, Protocol.encode(2))
            } catch (e: Exception) {
                fail(session, "heartbeat failed: ${e.javaClass.simpleName}")
            }
        }, 500, 500, TimeUnit.MILLISECONDS)
    }

    // Queues the frame so the actual write runs off the main thread.
    private fun sendAsync(frame: ByteArray) {
        val session = generation
        sender.execute {
            val current = socket ?: return@execute
            try {
                writeFrame(current, frame)
            } catch (e: Exception) {
                fail(session, "send failed: ${e.javaClass.simpleName}: ${e.message ?: ""}")
            }
        }
    }

    private fun writeFrame(client: SSLSocket, frame: ByteArray) {
        synchronized(outputLock) {
            client.outputStream.write(frame)
            client.outputStream.flush()
        }
    }

    private fun stage(session: Int, text: String) {
        if (session != generation) return
        lastStage = text
        setStatus(text)
    }

    private fun fail(session: Int, reason: String) {
        if (session != generation) return
        generation++
        closeSocket()
        setStatus("Stopped at: $lastStage. Reason: $reason")
    }

    private fun setStatus(value: String) {
        mainHandler.post { status(value) }
    }

    private fun closeSocket() {
        beats?.shutdownNow()
        beats = null
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
    }

    private fun clientIdentity(): Pair<ByteArray, PrivateKey> {
        val alias = "multimice-client-identity"
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!store.containsAlias(alias)) {
            val start = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time
            val end = Calendar.getInstance().apply { add(Calendar.YEAR, 10) }.time
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setCertificateSubject(X500Principal("CN=multimice phone"))
                .setCertificateSerialNumber(BigInteger.valueOf(System.currentTimeMillis()))
                .setCertificateNotBefore(start)
                .setCertificateNotAfter(end)
                .build()
            KeyPairGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
                .apply {
                    initialize(spec)
                    generateKeyPair()
                }
        }
        val certificate = store.getCertificate(alias) as X509Certificate
        val privateKey = store.getKey(alias, null) as PrivateKey
        return certificate.encoded to privateKey
    }

    private fun fingerprint(cert: X509Certificate): String = sha256Hex(cert.encoded)

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
