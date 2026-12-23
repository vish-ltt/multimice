package com.multimice.app.transport

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper

data class DiscoveredLaptop(val host: String, val port: Int, val fingerprint: String, val name: String)

/** Browses the TLS service continuously; mDNS results are hints, never authentication. */
class LaptopDiscovery(context: Context, private val found: (DiscoveredLaptop) -> Unit) : AutoCloseable {
    private val manager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var closed = false
    private var listener: NsdManager.DiscoveryListener? = null

    fun start() {
        if (closed || listener != null) return
        val current = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.trimEnd('.') != "_multimice._tcp") return
                @Suppress("DEPRECATION")
                manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val fingerprint = info.attributes["fingerprint"]?.toString(Charsets.UTF_8) ?: return
                        @Suppress("DEPRECATION")
                        val address = info.host?.hostAddress ?: return
                        found(DiscoveredLaptop(address, info.port, fingerprint, info.serviceName))
                    }
                })
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) { listener = null; retry() }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { stopSelf(); retry() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) { stopSelf(); retry() }
            private fun stopSelf() { try { manager.stopServiceDiscovery(this) } catch (_: Exception) { listener = null } }
        }
        listener = current
        manager.discoverServices("_multimice._tcp.", NsdManager.PROTOCOL_DNS_SD, current)
    }

    private fun retry() { if (!closed) handler.postDelayed({ start() }, 5000) }
    override fun close() { closed = true; handler.removeCallbacksAndMessages(null); listener?.let { try { manager.stopServiceDiscovery(it) } catch (_: Exception) {} }; listener = null }
}
