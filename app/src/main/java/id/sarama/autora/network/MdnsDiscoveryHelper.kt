package id.sarama.autora.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

class MdnsDiscoveryHelper(private val context: Context) {

    /**
     * Continuously observes local WiFi / Hotspot mDNS advertisements for Sarama / ESP8266 modules
     * across both `_sarama._tcp.` and `_http._tcp.`, holding a WifiManager.MulticastLock while active.
     */
    fun observeModules(): Flow<DiscoveredHost> = callbackFlow {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        if (nsdManager == null) {
            close()
            return@callbackFlow
        }

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wifiManager?.createMulticastLock("sarama_mdns_bg_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        val resolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
        val isResolving = AtomicBoolean(false)
        val isClosed = AtomicBoolean(false)
        val activeListeners = java.util.Collections.synchronizedList(mutableListOf<NsdManager.DiscoveryListener>())

        fun drainResolveQueue() {
            if (isClosed.get()) return
            if (!isResolving.compareAndSet(false, true)) return
            val next = resolveQueue.poll()
            if (next == null) {
                isResolving.set(false)
                return
            }

            @Suppress("DEPRECATION")
            val resolveListener = object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    isResolving.set(false)
                    drainResolveQueue()
                }

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val ipv4 = resolveIpv4Address(info)
                    val port = info.port.takeIf { NetworkValidator.isValidPort(it) } ?: 80
                    if (!isClosed.get() && ipv4 != null && NetworkValidator.isPrivateLanIp(ipv4)) {
                        trySend(
                            DiscoveredHost(
                                ip = ipv4,
                                port = port,
                                latencyMs = 1L,
                                isGateway = ipv4.endsWith(".1"),
                                isLastConnected = false
                            )
                        )
                    }
                    isResolving.set(false)
                    drainResolveQueue()
                }
            }

            runCatching {
                @Suppress("DEPRECATION")
                nsdManager.resolveService(next, resolveListener)
            }.onFailure {
                isResolving.set(false)
                drainResolveQueue()
            }
        }

        fun registerType(serviceTypeToQuery: String, requireKeywordMatch: Boolean) {
            val started = AtomicBoolean(false)
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    if (isClosed.get()) {
                        runCatching { nsdManager.stopServiceDiscovery(this) }
                        return
                    }
                    started.set(true)
                    if (isClosed.get() && started.compareAndSet(true, false)) {
                        runCatching { nsdManager.stopServiceDiscovery(this) }
                    }
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (isClosed.get()) return
                    if (matchesMotorService(serviceInfo, serviceTypeToQuery, requireKeywordMatch)) {
                        resolveQueue.offer(serviceInfo)
                        drainResolveQueue()
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
                override fun onDiscoveryStopped(serviceType: String) {
                    started.set(false)
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    started.set(false)
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    started.set(false)
                }
            }
            activeListeners.add(listener)
            runCatching {
                nsdManager.discoverServices(serviceTypeToQuery, NsdManager.PROTOCOL_DNS_SD, listener)
            }
        }

        registerType(SERVICE_TYPE, requireKeywordMatch = false)
        registerType(HTTP_SERVICE_TYPE, requireKeywordMatch = true)

        awaitClose {
            isClosed.set(true)
            resolveQueue.clear()
            synchronized(activeListeners) {
                activeListeners.forEach { listener ->
                    runCatching { nsdManager.stopServiceDiscovery(listener) }
                }
                activeListeners.clear()
            }
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun matchesMotorService(
        serviceInfo: NsdServiceInfo,
        serviceTypeToQuery: String,
        requireKeywordMatch: Boolean
    ): Boolean {
        val lowerName = serviceInfo.serviceName.lowercase()
        val keywordMatch = lowerName.contains("bikora") ||
            lowerName.contains("sarama") ||
            lowerName.contains("autora") ||
            lowerName.contains("smartkey") ||
            lowerName.contains("motor") ||
            lowerName.contains("car") ||
            lowerName.contains("wifiremote") ||
            lowerName.contains("esp")
        return if (requireKeywordMatch) {
            keywordMatch
        } else {
            keywordMatch ||
                serviceInfo.serviceType.contains("sarama", ignoreCase = true) ||
                serviceInfo.serviceType == serviceTypeToQuery
        }
    }

    suspend fun discoverFirstModule(timeoutMs: Long = 750L): DiscoveredHost? =
        withContext(Dispatchers.IO) {
            val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
                ?: return@withContext null

            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val multicastLock = runCatching {
                wifiManager?.createMulticastLock("sarama_mdns_oneshot_lock")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()

            try {
                val startMs = System.currentTimeMillis()
                val effectiveTimeout = timeoutMs.coerceAtLeast(250L)
                val resolvedHost = withTimeoutOrNull(effectiveTimeout) {
                    coroutineScope {
                        val firstHit = CompletableDeferred<DiscoveredHost?>()
                        val saramaJob = async {
                            val hit = discoverAndResolveFirst(nsdManager, SERVICE_TYPE, requireKeywordMatch = false)
                            if (hit != null) firstHit.complete(hit)
                            hit
                        }
                        val httpJob = async {
                            val hit = discoverAndResolveFirst(nsdManager, HTTP_SERVICE_TYPE, requireKeywordMatch = true)
                            if (hit != null) firstHit.complete(hit)
                            hit
                        }
                        val watcher = async {
                            val a = runCatching { saramaJob.await() }.getOrNull()
                            val b = runCatching { httpJob.await() }.getOrNull()
                            firstHit.complete(a ?: b)
                        }
                        val winner = firstHit.await()
                        saramaJob.cancel()
                        httpJob.cancel()
                        watcher.cancel()
                        winner
                    }
                } ?: return@withContext null

                val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                resolvedHost.copy(latencyMs = latency)
            } finally {
                runCatching {
                    if (multicastLock?.isHeld == true) {
                        multicastLock.release()
                    }
                }
            }
        }

    @Suppress("DEPRECATION")
    private suspend fun discoverAndResolveFirst(
        nsdManager: NsdManager,
        serviceTypeToQuery: String,
        requireKeywordMatch: Boolean
    ): DiscoveredHost? =
        suspendCancellableCoroutine { cont ->
            val finished = AtomicBoolean(false)
            val resolving = AtomicBoolean(false)
            val discoveryActive = AtomicBoolean(false)
            var discoveryListener: NsdManager.DiscoveryListener? = null

            fun finish(host: DiscoveredHost?) {
                if (finished.compareAndSet(false, true)) {
                    if (discoveryActive.compareAndSet(true, false)) {
                        discoveryListener?.let { runCatching { nsdManager.stopServiceDiscovery(it) } }
                    }
                    if (cont.isActive) {
                        cont.resume(host)
                    }
                }
            }

            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    if (finished.get()) {
                        // Timed out or cancelled before callback arrived — immediately stop to prevent OS listener leak
                        runCatching { nsdManager.stopServiceDiscovery(this) }
                        return
                    }
                    discoveryActive.set(true)
                    if (finished.get() && discoveryActive.compareAndSet(true, false)) {
                        runCatching { nsdManager.stopServiceDiscovery(this) }
                    }
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (finished.get()) return
                    val lowerName = serviceInfo.serviceName.lowercase()
                    val keywordMatch = lowerName.contains("bikora") ||
                        lowerName.contains("sarama") ||
                        lowerName.contains("autora") ||
                        lowerName.contains("smartkey") ||
                        lowerName.contains("motor") ||
                        lowerName.contains("car") ||
                        lowerName.contains("wifiremote") ||
                        lowerName.contains("esp")
                    val nameMatch = if (requireKeywordMatch) {
                        keywordMatch
                    } else {
                        keywordMatch ||
                            serviceInfo.serviceType.contains("sarama", ignoreCase = true) ||
                            serviceInfo.serviceType == serviceTypeToQuery
                    }
                    if (!nameMatch) return
                    if (!resolving.compareAndSet(false, true)) return

                    val resolveListener = object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                            resolving.set(false)
                        }

                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val ipv4 = resolveIpv4Address(info)
                            val port = info.port.takeIf { NetworkValidator.isValidPort(it) } ?: 80
                            if (ipv4 != null && NetworkValidator.isPrivateLanIp(ipv4)) {
                                finish(
                                    DiscoveredHost(
                                        ip = ipv4,
                                        port = port,
                                        latencyMs = 1L,
                                        isGateway = ipv4.endsWith(".1"),
                                        isLastConnected = false
                                    )
                                )
                            } else {
                                resolving.set(false)
                            }
                        }
                    }

                    runCatching {
                        nsdManager.resolveService(serviceInfo, resolveListener)
                    }.onFailure {
                        resolving.set(false)
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

                override fun onDiscoveryStopped(serviceType: String) {
                    discoveryActive.set(false)
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    discoveryActive.set(false)
                    finish(null)
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    discoveryActive.set(false)
                }
            }

            discoveryListener = listener
            cont.invokeOnCancellation {
                if (finished.compareAndSet(false, true) && discoveryActive.compareAndSet(true, false)) {
                    runCatching { nsdManager.stopServiceDiscovery(listener) }
                }
            }

            runCatching {
                nsdManager.discoverServices(serviceTypeToQuery, NsdManager.PROTOCOL_DNS_SD, listener)
            }.onFailure {
                finish(null)
            }
        }

    @Suppress("DEPRECATION")
    private fun resolveIpv4Address(info: NsdServiceInfo): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            info.hostAddresses
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
                ?.let { return it }
        }
        val legacyHost = info.host
        if (legacyHost is Inet4Address && !legacyHost.isLoopbackAddress) {
            return legacyHost.hostAddress
        }
        return legacyHost?.hostAddress?.takeIf { NetworkValidator.isValidIpv4(it) }
    }

    companion object {
        const val SERVICE_TYPE = "_sarama._tcp."
        const val HTTP_SERVICE_TYPE = "_http._tcp."
    }
}
