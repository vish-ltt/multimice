package com.multimice.app.transport

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.math.BigInteger
import java.net.InetSocketAddress
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Calendar
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import javax.net.ssl.SSLSocket
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

class LanClient(context: Context, private val status: (String) -> Unit) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("multimice-pairing", Context.MODE_PRIVATE)
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var socket: SSLSocket? = null
    @Volatile private var outputLock = Any()
    @Volatile private var beats: ScheduledExecutorService? = null

    private fun setStatus(value: String) { mainHandler.post { status(value) } }

    fun connect(host: String, port: Int, code: String) {
        executor.execute {
            setStatus("Connecting…")
            try {
                connectBlocking(host.trim(), port, code.trim())
            } catch (e: Exception) {
                closeSocket()
                setStatus("Disconnected: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun connectBlocking(host: String, port: Int, code: String) {
        require(host.isNotBlank() && port in 1..65535 && code.matches(Regex("[0-9]{6}"))) { "Enter laptop IP, port, and six-digit code" }
        val pinKey = "server:$host:$port"
        val pinned = prefs.getString(pinKey, null)
        val trust = object : X509TrustManager {
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                if (chain.isNullOrEmpty()) throw CertificateException("Laptop supplied no certificate")
                if (pinned != null && certificateFingerprint(chain[0]) != pinned) throw CertificateException("Laptop certificate pin changed")
            }
        }
        val ssl = SSLContext.getInstance("TLSv1.3")
        ssl.init(null, arrayOf(trust), SecureRandom())
        val client = ssl.socketFactory.createSocket() as SSLSocket
        client.enabledProtocols = arrayOf("TLSv1.3")
        client.connect(InetSocketAddress(host, port), 8000)
        socket = client
        client.soTimeout = 10000
        client.startHandshake()
        val serverCertificate = client.session.peerCertificates[0] as X509Certificate
        serverCertificate.checkValidity()
        val serverFingerprint = certificateFingerprint(serverCertificate)
        if (pinned != null && pinned != serverFingerprint) throw CertificateException("Laptop certificate pin changed")
        val identity = clientIdentity()
        val certBytes = identity.first
        val privateKey = identity.second
        val clientFingerprint = sha256(certBytes)
        val cert64 = Base64.encodeToString(certBytes, Base64.NO_WRAP)
        send(Protocol.encode(1, JSONObject().put("state", "hello").put("device_name", android.os.Build.MODEL)
            .put("pairing_code", code).put("fingerprint", clientFingerprint).put("client_certificate", cert64).toString().toByteArray()))
        val challenge = Protocol.read(client.inputStream)
        require(challenge.type == 1) { "Laptop did not begin the pairing handshake" }
        val nonce = Base64.decode(JSONObject(challenge.payload.toString(Charsets.UTF_8)).getString("nonce"), Base64.DEFAULT)
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(nonce)
        val proof = JSONObject().put("state", "proof").put("fingerprint", clientFingerprint)
            .put("signature", Base64.encodeToString(signer.sign(), Base64.NO_WRAP))
        send(Protocol.encode(1, proof.toString().toByteArray()))
        val ack = Protocol.read(client.inputStream)
        require(ack.type == 8) { "Laptop rejected the pairing proof" }
        check(prefs.edit().putString(pinKey, serverFingerprint).commit()) { "Could not save the laptop certificate pin" }
        client.soTimeout = 2000
        setStatus("Connected to $host:$port")
        beats = Executors.newSingleThreadScheduledExecutor().also { timer ->
            timer.scheduleAtFixedRate({ try { send(Protocol.encode(2)) } catch (_: Exception) { closeSocket() } }, 500, 500, TimeUnit.MILLISECONDS)
        }
        while (!client.isClosed) {
            try {
                val frame = Protocol.read(client.inputStream)
                if (frame.type == 2) continue
                if (frame.type == 8) continue
                throw IllegalArgumentException("Unexpected laptop frame ${frame.type}")
            } catch (e: java.net.SocketTimeoutException) {
                throw java.net.SocketTimeoutException("Laptop heartbeat expired")
            }
        }
    }

    fun move(dx: Int, dy: Int) = send(Protocol.move(dx, dy))
    fun tap() { send(Protocol.button(0, true)); send(Protocol.button(0, false)) }
    fun scroll(amount: Int) { if (amount != 0) send(Protocol.scroll(amount)) }
    fun disconnect() { closeSocket(); setStatus("Disconnected") }

    private fun send(frame: ByteArray) {
        val current = socket ?: return
        try {
            synchronized(outputLock) { current.outputStream.write(frame); current.outputStream.flush() }
        } catch (e: Exception) {
            closeSocket()
            setStatus("Disconnected: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun closeSocket() {
        beats?.shutdownNow(); beats = null
        try { socket?.close() } catch (_: Exception) { }
        socket = null
    }

    private fun clientIdentity(): Pair<ByteArray, PrivateKey> {
        val alias = "multimice-client-identity"
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!store.containsAlias(alias)) {
            val start = Calendar.getInstance().time
            val end = Calendar.getInstance().apply { add(Calendar.YEAR, 10) }.time
            val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(java.security.spec.ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setCertificateSubject(javax.security.auth.x500.X500Principal("CN=multimice phone"))
                .setCertificateSerialNumber(BigInteger.valueOf(System.currentTimeMillis()))
                .setCertificateNotBefore(start).setCertificateNotAfter(end).build()
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply { initialize(spec); generateKeyPair() }
        }
        val certificate = store.getCertificate(alias) as X509Certificate
        val privateKey = store.getKey(alias, null) as PrivateKey
        return certificate.encoded to privateKey
    }

    private fun certificateFingerprint(cert: X509Certificate) = sha256(cert.encoded)
    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
