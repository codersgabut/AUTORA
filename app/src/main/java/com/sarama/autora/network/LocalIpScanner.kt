package com.sarama.autora.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

@Immutable
data class LocalNetworkSnapshot(
    val isWifiConnected: Boolean,
    val isHotspotActive: Boolean,
    val deviceIp: String?,
    val ownIps: Set<String>,
    val subnetPrefix: String?,
    val suggestedGatewayIp: String?,
    val allLocalSubnets: List<String> = emptyList(),
    val arpCandidateIps: List<String> = emptyList(),
    val hotspotIp: String? = null,
    val wifiClientIp: String? = null
) {
    val isSetupApConnected: Boolean
        get() = wifiClientIp?.startsWith("192.168.4.") == true

    /**
     * Koneksi modul SmartKey hanya melalui Hotspot HP (atau Setup AP modul 192.168.4.x saat provisioning).
     * WiFi router rumah/kantor sengaja diabaikan agar tidak memindai jaringan publik/rumah dan hemat baterai.
     */
    val hasLocalLan: Boolean
        get() = isHotspotActive || isSetupApConnected

    val isConcurrentWifiAndHotspot: Boolean
        get() = isHotspotActive && !wifiClientIp.isNullOrBlank()
}

@Immutable
data class DiscoveredHost(
    val ip: String,
    val port: Int,
    val latencyMs: Long,
    val isGateway: Boolean,
    val isLastConnected: Boolean = false,
    val vehicleType: String = "",
    val deviceName: String = ""
)

@Immutable
data class ArpNeighborEntry(
    val ip: String,
    val mac: String,
    val isEspressif: Boolean,
    val isReachable: Boolean = false
)

@Immutable
data class IpScanProgress(
    val scannedCount: Int,
    val totalCount: Int,
    val discoveredHosts: List<DiscoveredHost>,
    val isFinished: Boolean,
    val subnetLabel: String
)

class LocalIpScanner(private val context: Context) {

    private val trackedNetworks = ConcurrentHashMap.newKeySet<Network>()
    private val callbackRegistered = AtomicBoolean(false)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trackedNetworks.add(network)
            LocalSubnetBinder.invalidateCache()
        }

        override fun onLost(network: Network) {
            trackedNetworks.remove(network)
            LocalSubnetBinder.invalidateCache()
        }
    }

    init {
        val cm = runCatching {
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
        ensureNetworkCallbackRegistered(cm)
    }

    private fun ensureNetworkCallbackRegistered(cm: ConnectivityManager?) {
        if (cm == null || !callbackRegistered.compareAndSet(false, true)) return
        runCatching {
            val request = NetworkRequest.Builder()
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            cm.registerNetworkCallback(request, networkCallback)
        }.onFailure {
            callbackRegistered.set(false)
        }
    }

    fun inspectLocalNetwork(): LocalNetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ensureNetworkCallbackRegistered(cm)
        val activeNetwork = cm?.activeNetwork
        val observedNetworks = LinkedHashSet<Network>(trackedNetworks).apply {
            if (activeNetwork != null) add(activeNetwork)
        }

        val hasWifiTransport = runCatching {
            observedNetworks.any { net ->
                cm?.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }.getOrDefault(false)

        val activeIsWifi = runCatching {
            activeNetwork?.let {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            } == true
        }.getOrDefault(false)

        // Explicitly collect cellular & VPN IPs so 4G+/5G CGNAT addresses (often 10.x.y.z)
        // are NEVER mistaken for a local Hotspot subnet.
        val cellularOrVpnIps = linkedSetOf<String>()
        val wifiClientIps = linkedSetOf<String>()
        runCatching {
            for (net in observedNetworks) {
                val caps = cm?.getNetworkCapabilities(net) ?: continue
                val isCellOrVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                val addrs = cm.getLinkProperties(net)?.linkAddresses.orEmpty()
                for (la in addrs) {
                    val addr = la.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress ?: continue
                        if (isCellOrVpn && !isWifi) {
                            cellularOrVpnIps.add(host)
                        } else if (isWifi && NetworkValidator.isPrivateLanIp(host)) {
                            wifiClientIps.add(host)
                        }
                    }
                }
            }
        }

        // Only consider ConnectivityManager activeNetwork IP when activeNetwork is WiFi (never 4G/5G!)
        val wifiLinkIpv4 = if (activeIsWifi) {
            activeNetwork?.let { cm.getLinkProperties(it) }
                ?.linkAddresses
                ?.map { it.address }
                ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress
                ?.takeIf { NetworkValidator.isPrivateLanIp(it) && !cellularOrVpnIps.contains(it) }
        } else {
            wifiClientIps.firstOrNull()
        }
        if (wifiLinkIpv4 != null) {
            wifiClientIps.add(wifiLinkIpv4)
        }
        LocalSubnetBinder.updateWifiClientIps(wifiClientIps)
        LocalSubnetBinder.updateExcludedIps(cellularOrVpnIps)

        val discoveredInterfaces = buildList {
            try {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                if (interfaces != null) {
                    for (ni in interfaces.toList()) {
                        if (!ni.isUp || ni.isLoopback) continue
                        val name = ni.name
                        for (addr in ni.inetAddresses.toList()) {
                            if (addr is Inet4Address && !addr.isLoopbackAddress) {
                                val host = addr.hostAddress ?: continue
                                add(name to host)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val classified = classifyLocalInterfaces(
            interfaceIps = discoveredInterfaces,
            hasWifiTransport = hasWifiTransport,
            wifiClientIps = wifiClientIps,
            cellularOrVpnIps = cellularOrVpnIps,
            activeWifiLinkIpv4 = wifiLinkIpv4
        )
        val arpClients = readArpClients(
            ownIps = classified.ownIps,
            allowedSubnets = classified.allLocalSubnets.toSet()
        )

        return classified.copy(arpCandidateIps = arpClients)
    }

    /**
     * Best-effort read of /proc/net/arp plus `ip neigh show` fallback to discover connected
     * WiFi/Hotspot clients instantly (<15ms). Espressif (ESP8266/ESP32) MAC prefixes are sorted first.
     */
    fun readArpTableEntries(
        ownIps: Set<String> = emptySet(),
        allowedSubnets: Set<String> = emptySet()
    ): List<ArpNeighborEntry> {
        val merged = LinkedHashMap<String, ArpNeighborEntry>()

        // Source 1: /proc/net/arp (fast on Android <=10 and permissive OEM kernels)
        runCatching {
            val arpFile = File("/proc/net/arp")
            if (arpFile.exists() && arpFile.canRead()) {
                val entries = parseProcNetArpLines(
                    lines = arpFile.readLines(),
                    ownIps = ownIps,
                    allowedSubnets = allowedSubnets
                )
                entries.forEach { merged.putIfAbsent(it.ip, it) }
            }
        }

        // Source 2: `ip neigh show` (always merge so stale/foreign /proc/net/arp rows never hide fresh Hotspot clients)
        runCatching {
            val process = ProcessBuilder("ip", "neigh", "show")
                .redirectErrorStream(true)
                .start()
            val outputLines = process.inputStream.bufferedReader().use { it.readLines() }
            runCatching { process.waitFor(450L, java.util.concurrent.TimeUnit.MILLISECONDS) }
            runCatching { process.destroy() }
            val entries = parseIpNeighLines(
                lines = outputLines,
                ownIps = ownIps,
                allowedSubnets = allowedSubnets
            )
            entries.forEach { entry ->
                val existing = merged[entry.ip]
                if (existing == null || (entry.isReachable && !existing.isReachable)) {
                    merged[entry.ip] = entry
                }
            }
        }

        return merged.values.sortedWith(
            compareByDescending<ArpNeighborEntry> { it.isEspressif }
                .thenByDescending { it.isReachable }
        )
    }

    private fun readArpClients(
        ownIps: Set<String>,
        allowedSubnets: Set<String>
    ): List<String> = readArpTableEntries(ownIps, allowedSubnets).map { it.ip }

    suspend fun probeSingleHost(
        ip: String,
        port: Int = 80,
        timeoutMs: Int = 450,
        isLastConnected: Boolean = false
    ): DiscoveredHost? = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (!NetworkValidator.isPrivateLanIp(cleanIp) || !NetworkValidator.isValidPort(port)) {
            return@withContext null
        }
        probeHost(
            ip = cleanIp,
            port = port,
            timeoutMs = timeoutMs,
            isGateway = cleanIp.endsWith(".1"),
            isLastConnected = isLastConnected
        )
    }

    fun scanSubnet(
        subnetPrefix: String,
        port: Int = 80,
        excludeIps: Set<String> = emptySet(),
        priorityIps: List<String> = emptyList(),
        lastConnectedIp: String = "",
        timeoutMs: Int = 300,
        fullHotspotSweep: Boolean = false
    ): Flow<IpScanProgress> = flow {
        val cleanPrefix = subnetPrefix.trim().trimEnd('.')
        if (!NetworkValidator.isValidPort(port) || !NetworkValidator.isPrivateLanIp("$cleanPrefix.1")) {
            emit(
                IpScanProgress(
                    scannedCount = 0,
                    totalCount = 0,
                    discoveredHosts = emptyList(),
                    isFinished = true,
                    subnetLabel = cleanPrefix
                )
            )
            return@flow
        }

        val fastTargets = buildList {
            addAll(priorityIps)
            if (lastConnectedIp.isNotBlank()) add(lastConnectedIp)
            add("$cleanPrefix.1")
            if (cleanPrefix != "192.168.4") add("192.168.4.1")
        }
            .map { it.trim() }
            .filter { NetworkValidator.isPrivateLanIp(it) && !excludeIps.contains(it) }
            .distinct()

        val sweepTargets = if (fullHotspotSweep) {
            val fastSet = fastTargets.toHashSet()
            (2..254)
                .map { "$cleanPrefix.$it" }
                .filter { !fastSet.contains(it) && !excludeIps.contains(it) && NetworkValidator.isPrivateLanIp(it) }
        } else {
            emptyList()
        }

        val total = (fastTargets.size + sweepTargets.size).coerceAtLeast(1)
        emit(
            IpScanProgress(
                scannedCount = 0,
                totalCount = total,
                discoveredHosts = emptyList(),
                isFinished = false,
                subnetLabel = "$cleanPrefix.*"
            )
        )

        val accumulatedHits = linkedMapOf<String, DiscoveredHost>()
        var scannedSoFar = 0

        if (fastTargets.isNotEmpty()) {
            val fastSemaphore = Semaphore(16)
            val fastTimeout = timeoutMs.coerceIn(180, 500)
            val fastHits = coroutineScope {
                fastTargets.map { ip ->
                    async(Dispatchers.IO) {
                        fastSemaphore.withPermit {
                            probeHost(
                                ip = ip,
                                port = port,
                                timeoutMs = fastTimeout,
                                isGateway = ip.endsWith(".1"),
                                isLastConnected = ip == lastConnectedIp
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            fastHits.forEach { accumulatedHits[it.ip] = it }
            scannedSoFar += fastTargets.size
            val sortedHits = accumulatedHits.values
                .sortedWith(compareByDescending<DiscoveredHost> { it.isLastConnected }.thenBy { it.latencyMs })
            emit(
                IpScanProgress(
                    scannedCount = scannedSoFar,
                    totalCount = total,
                    discoveredHosts = sortedHits,
                    isFinished = sweepTargets.isEmpty(),
                    subnetLabel = "$cleanPrefix.*"
                )
            )
            if (sweepTargets.isEmpty()) return@flow
        }

        // Streaming Hotspot /24 sweep fallback (used when ARP/UDP/mDNS are blocked on Android 11+).
        // 48 concurrent short-timeout TCP connects complete a full /24 in ~1.0–1.2 seconds.
        val sweepSemaphore = Semaphore(SWEEP_CONCURRENCY)
        val sweepTimeout = timeoutMs.coerceIn(150, 220)
        val chunks = sweepTargets.chunked(SWEEP_BATCH_SIZE)
        for ((index, batch) in chunks.withIndex()) {
            val batchHits = coroutineScope {
                batch.map { ip ->
                    async(Dispatchers.IO) {
                        sweepSemaphore.withPermit {
                            probeHost(
                                ip = ip,
                                port = port,
                                timeoutMs = sweepTimeout,
                                isGateway = ip.endsWith(".1"),
                                isLastConnected = ip == lastConnectedIp
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            batchHits.forEach { accumulatedHits[it.ip] = it }
            scannedSoFar += batch.size
            val isLast = index == chunks.lastIndex
            emit(
                IpScanProgress(
                    scannedCount = scannedSoFar,
                    totalCount = total,
                    discoveredHosts = accumulatedHits.values
                        .sortedWith(compareByDescending<DiscoveredHost> { it.isLastConnected }.thenBy { it.latencyMs }),
                    isFinished = isLast,
                    subnetLabel = "$cleanPrefix.*"
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    private fun probeHost(
        ip: String,
        port: Int,
        timeoutMs: Int,
        isGateway: Boolean,
        isLastConnected: Boolean
    ): DiscoveredHost? {
        val start = System.currentTimeMillis()
        return try {
            LocalSubnetBinder.createBoundSocket(ip).use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                DiscoveredHost(
                    ip = ip,
                    port = port,
                    latencyMs = latency,
                    isGateway = isGateway,
                    isLastConnected = isLastConnected
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val SWEEP_CONCURRENCY = 48
        private const val SWEEP_BATCH_SIZE = 48

        // Common Espressif (ESP8266 / Wemos D1 Mini / ESP32 / ESP32-C3 / ESP32-S3) MAC OUI prefixes
        private val ESPRESSIF_MAC_PREFIXES = listOf(
            "84:cc:a8:", "84:f3:eb:", "24:6f:28:", "24:0a:c4:",
            "a4:cf:12:", "dc:4f:22:", "ec:fa:bc:", "bc:dd:c2:",
            "5c:cf:7f:", "c8:c9:a3:", "48:3f:da:", "e8:db:84:",
            "40:f5:20:", "cc:50:e3:", "68:c6:3a:", "2c:f4:32:",
            "3c:71:bf:", "b4:e6:2d:", "f4:cf:a2:", "18:fe:34:",
            "a0:20:a6:", "60:01:94:", "50:02:91:", "98:f4:ab:",
            "e0:98:06:", "d8:f1:5b:", "ac:d0:74:", "c4:4f:33:",
            // ESP32-C3 / ESP32-S3 & newer Espressif batches
            "34:85:18:", "7c:df:a1:", "10:97:bd:", "64:e8:33:",
            "ec:da:3b:", "fc:e8:c0:", "48:27:e2:", "70:04:1d:",
            "f0:9e:9e:", "1c:69:20:", "54:32:04:", "9c:9e:6e:",
            "dc:da:0c:", "a0:dd:6c:", "08:3a:8d:", "08:d1:f9:",
            "30:c6:f7:", "40:22:d8:", "78:21:84:", "94:b9:7e:",
            "b0:a7:32:", "c0:49:ef:", "cc:db:a7:", "d4:d4:da:",
            "e0:5a:1b:", "e8:6b:ea:", "f4:12:fa:", "10:06:1c:",
            "24:dc:c3:", "34:b7:da:", "3c:84:27:", "44:17:93:",
            "58:bf:25:", "60:55:f9:", "68:b6:b3:", "7c:87:ce:",
            "80:64:6f:", "84:fc:e6:", "90:38:0c:", "98:cd:ac:",
            "a4:e5:7c:", "b8:d6:1a:", "bc:ff:4d:", "c8:f0:9e:",
            "d8:bc:38:", "ec:62:60:", "fc:f5:c4:"
        )

        private val MAC_ADDRESS_REGEX = Regex("^([0-9a-f]{2}:){5}[0-9a-f]{2}$")
        private val WHITESPACE_REGEX = Regex("\\s+")

        fun isEspressifMac(mac: String): Boolean {
            val clean = mac.trim().lowercase()
            return ESPRESSIF_MAC_PREFIXES.any { clean.startsWith(it) }
        }

        internal fun isExcludedCellularOrVirtualInterfaceName(lowerName: String): Boolean {
            return lowerName == "lo" ||
                lowerName.startsWith("rmnet") ||
                lowerName.startsWith("v4-rmnet") ||
                lowerName.startsWith("ccmni") ||
                lowerName.startsWith("v4-ccmni") ||
                lowerName.startsWith("pdp") ||
                lowerName.startsWith("v4-pdp") ||
                lowerName.startsWith("tun") ||
                lowerName.startsWith("tap") ||
                lowerName.startsWith("wg") ||
                lowerName.startsWith("ipsec") ||
                lowerName.startsWith("tailscale") ||
                lowerName.startsWith("ppp") ||
                lowerName.startsWith("dummy") ||
                lowerName.startsWith("clat") ||
                lowerName.startsWith("ims") ||
                lowerName.startsWith("epdg") ||
                lowerName.startsWith("wwan") ||
                lowerName.startsWith("radio") ||
                lowerName.startsWith("seth_lte") ||
                lowerName.startsWith("qmi")
        }

        internal fun isExplicitSoftApInterfaceName(lowerName: String): Boolean {
            return lowerName.startsWith("ap") ||
                lowerName.contains("_ap") ||
                lowerName.startsWith("softap") ||
                lowerName.startsWith("swlan") ||
                lowerName.startsWith("ap_br") ||
                lowerName.startsWith("br") ||
                lowerName.contains("bridge") ||
                lowerName.contains("tether") ||
                lowerName.startsWith("rndis") ||
                lowerName.startsWith("uap") ||
                lowerName.startsWith("sap") ||
                lowerName == "wlan1" ||
                lowerName == "wlan2" ||
                lowerName == "wl1" ||
                lowerName == "wl2"
        }

        /**
         * Classifies local IPv4 interfaces into Hotspot/SoftAP vs WiFi client subnets.
         *
         * Properly handles Android devices supporting concurrent WiFi + Hotspot ("WiFi Sharing",
         * e.g. Vivo/MediaTek/Qualcomm STA+AP): any non-cellular private LAN interface whose IP
         * does not belong to [wifiClientIps] is classified as Hotspot/SoftAP and prioritized first,
         * even when [hasWifiTransport] is true.
         */
        internal fun classifyLocalInterfaces(
            interfaceIps: List<Pair<String, String>>,
            hasWifiTransport: Boolean,
            wifiClientIps: Set<String> = emptySet(),
            cellularOrVpnIps: Set<String> = emptySet(),
            activeWifiLinkIpv4: String? = null
        ): LocalNetworkSnapshot {
            val effectiveWifiClientIps = linkedSetOf<String>().apply {
                addAll(wifiClientIps)
                if (!activeWifiLinkIpv4.isNullOrBlank() &&
                    NetworkValidator.isPrivateLanIp(activeWifiLinkIpv4) &&
                    !activeWifiLinkIpv4.startsWith("127.") &&
                    !cellularOrVpnIps.contains(activeWifiLinkIpv4)
                ) {
                    add(activeWifiLinkIpv4)
                }
            }

            var explicitApIp: String? = null
            var inferredHotspotIp: String? = null
            val allLocalIps = linkedSetOf<String>()
            val orderedSubnets = linkedSetOf<String>()
            val fallbackSubnets = linkedSetOf<String>()

            for ((rawName, rawHost) in interfaceIps) {
                val lower = rawName.trim().lowercase()
                val host = rawHost.trim()
                if (isExcludedCellularOrVirtualInterfaceName(lower)) continue
                if (cellularOrVpnIps.contains(host)) continue
                if (host.startsWith("127.") || !NetworkValidator.isPrivateLanIp(host)) continue

                allLocalIps.add(host)
                val ipPrefix = extractPrefix(host)
                val isKnownWifiClientIp = effectiveWifiClientIps.contains(host)
                val isExplicitApInterface = isExplicitSoftApInterfaceName(lower) && !isKnownWifiClientIp

                // On many Android 11+ phones (Vivo/Oppo/Realme/Xiaomi/Samsung), when WiFi client
                // is OFF and Hotspot is ON, wlan0 itself is the SoftAP interface with a random
                // 10.x.y.z or 192.168.x.z IP.
                val isWlanSoftAp = !hasWifiTransport &&
                    (lower.startsWith("wlan") || lower.startsWith("wl") || lower.startsWith("wifi"))

                val looksLikeClassicAp = host.startsWith("192.168.43.") ||
                    host.startsWith("192.168.137.") ||
                    host.startsWith("192.168.49.") ||
                    (host.endsWith(".1") && !isKnownWifiClientIp)

                // On phones with concurrent WiFi + Hotspot ("WiFi Sharing"), once we know the
                // WiFi client IP(s) from ConnectivityManager, any OTHER active private LAN IPv4
                // (not cellular/VPN) belongs to the local Hotspot / tethering bridge.
                val isConcurrentNonWifiLan = hasWifiTransport &&
                    effectiveWifiClientIps.isNotEmpty() &&
                    !isKnownWifiClientIp

                when {
                    isExplicitApInterface -> {
                        if (explicitApIp == null) explicitApIp = host
                        ipPrefix?.let { orderedSubnets.add(it) }
                    }
                    isWlanSoftAp || looksLikeClassicAp || isConcurrentNonWifiLan -> {
                        if (inferredHotspotIp == null) inferredHotspotIp = host
                        ipPrefix?.let { orderedSubnets.add(it) }
                    }
                    !hasWifiTransport -> {
                        // Any other non-cellular private LAN interface while WiFi is off
                        // is very likely the phone's tethering/hotspot interface.
                        if (inferredHotspotIp == null) inferredHotspotIp = host
                        ipPrefix?.let { fallbackSubnets.add(it) }
                    }
                    else -> {
                        ipPrefix?.let { fallbackSubnets.add(it) }
                    }
                }
            }

            val resolvedWifiClientIp = activeWifiLinkIpv4?.takeIf {
                NetworkValidator.isPrivateLanIp(it) && !it.startsWith("127.") && !cellularOrVpnIps.contains(it)
            } ?: effectiveWifiClientIps.firstOrNull()

            val isSetupAp = resolvedWifiClientIp?.startsWith("192.168.4.") == true
            if (resolvedWifiClientIp != null && isSetupAp) {
                allLocalIps.add(resolvedWifiClientIp)
                extractPrefix(resolvedWifiClientIp)?.let { orderedSubnets.add(it) }
            }

            val hotspotIp = explicitApIp ?: inferredHotspotIp
            // Koneksi modul hanya melalui Hotspot HP (atau Setup AP modul 192.168.4.x).
            // Subnet WiFi router rumah/kantor tidak dimasukkan ke allLocalSubnets agar tidak pernah dipindai.
            val combinedSubnets = orderedSubnets.toList()
            val preferredIp = hotspotIp ?: if (isSetupAp) resolvedWifiClientIp else null
            val prefix = preferredIp?.let { extractPrefix(it) } ?: combinedSubnets.firstOrNull()
            val gateway = prefix?.let { "$it.1" }
            val hasHotspotOrSetupAp = hotspotIp != null || isSetupAp

            return LocalNetworkSnapshot(
                isWifiConnected = hasHotspotOrSetupAp,
                isHotspotActive = hotspotIp != null,
                deviceIp = preferredIp,
                ownIps = allLocalIps,
                subnetPrefix = prefix,
                suggestedGatewayIp = gateway,
                allLocalSubnets = combinedSubnets,
                arpCandidateIps = emptyList(),
                hotspotIp = hotspotIp,
                wifiClientIp = resolvedWifiClientIp
            )
        }

        private fun extractPrefix(ip: String): String? {
            val parts = ip.split(".")
            return if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}" else null
        }

        /**
         * Parses `/proc/net/arp` table rows, returning active private LAN entries with Espressif MACs first.
         */
        fun parseProcNetArpLines(
            lines: List<String>,
            ownIps: Set<String> = emptySet(),
            allowedSubnets: Set<String> = emptySet()
        ): List<ArpNeighborEntry> {
            val results = LinkedHashMap<String, ArpNeighborEntry>()
            lines.forEach { rawLine ->
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("IP", ignoreCase = true)) return@forEach
                val cols = trimmed.split(WHITESPACE_REGEX)
                if (cols.size < 4) return@forEach
                val ip = cols[0].trim()
                val flags = cols[2].trim()
                val mac = cols[3].trim().lowercase()
                if (flags == "0x0" || mac == "00:00:00:00:00:00" || !MAC_ADDRESS_REGEX.matches(mac)) return@forEach
                if (!NetworkValidator.isPrivateLanIp(ip) || ownIps.contains(ip)) return@forEach
                val ipPrefix = extractPrefix(ip)
                if (allowedSubnets.isNotEmpty() && ipPrefix !in allowedSubnets) return@forEach
                results.putIfAbsent(ip, ArpNeighborEntry(ip = ip, mac = mac, isEspressif = isEspressifMac(mac)))
            }
            return results.values.sortedByDescending { it.isEspressif }
        }

        /**
         * Parses `ip neigh show` rows (e.g. `10.152.208.27 dev wlan0 lladdr 84:cc:a8:a1:d1:b1 REACHABLE`),
         * skipping FAILED/INCOMPLETE entries and prioritizing Espressif MAC addresses.
         */
        fun parseIpNeighLines(
            lines: List<String>,
            ownIps: Set<String> = emptySet(),
            allowedSubnets: Set<String> = emptySet()
        ): List<ArpNeighborEntry> {
            val results = LinkedHashMap<String, ArpNeighborEntry>()
            lines.forEach { rawLine ->
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty()) return@forEach
                val tokens = trimmed.split(WHITESPACE_REGEX)
                if (tokens.size < 4) return@forEach
                val ip = tokens[0].trim()
                if (!NetworkValidator.isPrivateLanIp(ip) || ownIps.contains(ip)) return@forEach
                val upperLine = trimmed.uppercase()
                if (upperLine.contains("FAILED") || upperLine.contains("INCOMPLETE")) return@forEach
                val lladdrIdx = tokens.indexOfFirst { it.equals("lladdr", ignoreCase = true) }
                if (lladdrIdx == -1 || lladdrIdx + 1 >= tokens.size) return@forEach
                val mac = tokens[lladdrIdx + 1].trim().lowercase()
                if (mac == "00:00:00:00:00:00" || !MAC_ADDRESS_REGEX.matches(mac)) return@forEach
                val ipPrefix = extractPrefix(ip)
                if (allowedSubnets.isNotEmpty() && ipPrefix !in allowedSubnets) return@forEach
                val isReachable = upperLine.contains("REACHABLE") ||
                    upperLine.contains("DELAY") ||
                    upperLine.contains("PROBE")
                val entry = ArpNeighborEntry(
                    ip = ip,
                    mac = mac,
                    isEspressif = isEspressifMac(mac),
                    isReachable = isReachable
                )
                val existing = results[ip]
                if (existing == null || (isReachable && !existing.isReachable)) {
                    results[ip] = entry
                }
            }
            return results.values.sortedWith(
                compareByDescending<ArpNeighborEntry> { it.isEspressif }
                    .thenByDescending { it.isReachable }
            )
        }
    }
}
