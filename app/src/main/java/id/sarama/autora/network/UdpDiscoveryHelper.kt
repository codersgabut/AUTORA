package id.sarama.autora.network

import android.content.Context
import android.net.wifi.WifiManager
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException

/**
 * Active local-LAN UDP Broadcast auto-discovery for the motorcycle ESP8266 controller.
 *
 * Broadcasts a lightweight discovery probe (`BIKORA_DISCOVER_V1`) to every active local WiFi
 * and Android Hotspot broadcast address on UDP port 4210. The ESP8266 replies immediately
 * (< 50–180 ms) with non-sensitive discovery metadata (device name, hostname, HTTP/WS ports),
 * allowing instant auto-discovery even when Android 11+ Hotspot randomizes subnets or restricts
 * ARP table and mDNS visibility.
 *
 * Security: The UDP discovery exchange NEVER carries or leaks the module's Device Serial.
 * Every discovered IP is still authenticated via the standard serial-locked HTTP/WebSocket flow.
 */
class UdpDiscoveryHelper(private val context: Context) {

    suspend fun discoverFirstModule(
        snapshot: LocalNetworkSnapshot,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        lastConnectedIp: String = ""
    ): DiscoveredHost? {
        return discoverModules(
            snapshot = snapshot,
            timeoutMs = timeoutMs,
            lastConnectedIp = lastConnectedIp,
            stopOnFirst = true
        ).firstOrNull()
    }

    suspend fun discoverModules(
        snapshot: LocalNetworkSnapshot,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        lastConnectedIp: String = "",
        stopOnFirst: Boolean = false
    ): List<DiscoveredHost> = withContext(Dispatchers.IO) {
        if (!snapshot.hasLocalLan) return@withContext emptyList()

        val interfaceBroadcasts = collectLocalInterfaceBroadcasts(snapshot.ownIps)
        val targets = buildSubnetBroadcastAddresses(
            snapshot = snapshot,
            extraBroadcasts = interfaceBroadcasts
        )
        if (targets.isEmpty()) return@withContext emptyList()

        val multicastLock = acquireMulticastLockBestEffort()
        try {
            val hotspotBindIp = snapshot.hotspotIp?.takeIf {
                snapshot.isHotspotActive && NetworkValidator.isPrivateLanIp(it) && !it.startsWith("127.")
            }
            if (hotspotBindIp != null) {
                val hotspotPrefix = hotspotBindIp.split(".").take(3).joinToString(".")
                val hotspotOsBroadcasts = collectLocalInterfaceBroadcasts(setOf(hotspotBindIp))
                val hotspotTargets = buildList {
                    hotspotOsBroadcasts.forEach { add(it) }
                    if (NetworkValidator.isPrivateLanIp("$hotspotPrefix.1")) {
                        add("$hotspotPrefix.255")
                    }
                    add("255.255.255.255")
                }.distinct()
                val merged = LinkedHashMap<String, DiscoveredHost>()
                coroutineScope {
                    if (stopOnFirst) {
                        val firstFound = kotlinx.coroutines.CompletableDeferred<List<DiscoveredHost>>()
                        val hotspotJob = async {
                            val found = discoverOnSocket(
                                bindLocalIp = hotspotBindIp,
                                targets = hotspotTargets,
                                snapshot = snapshot,
                                timeoutMs = timeoutMs,
                                lastConnectedIp = lastConnectedIp,
                                stopOnFirst = true
                            )
                            if (found.isNotEmpty()) firstFound.complete(found)
                            found
                        }
                        val wildcardJob = async {
                            val found = discoverOnSocket(
                                bindLocalIp = null,
                                targets = targets,
                                snapshot = snapshot,
                                timeoutMs = timeoutMs,
                                lastConnectedIp = lastConnectedIp,
                                stopOnFirst = true
                            )
                            if (found.isNotEmpty()) firstFound.complete(found)
                            found
                        }
                        val completionWatcher = async {
                            val a = runCatching { hotspotJob.await() }.getOrDefault(emptyList())
                            val b = runCatching { wildcardJob.await() }.getOrDefault(emptyList())
                            firstFound.complete(a + b)
                        }
                        val winners = firstFound.await()
                        hotspotJob.cancel()
                        wildcardJob.cancel()
                        completionWatcher.cancel()
                        for (host in winners) {
                            val existing = merged[host.ip]
                            if (existing == null || host.latencyMs < existing.latencyMs) {
                                merged[host.ip] = host
                            }
                        }
                    } else {
                        val hotspotJob = async {
                            discoverOnSocket(
                                bindLocalIp = hotspotBindIp,
                                targets = hotspotTargets,
                                snapshot = snapshot,
                                timeoutMs = timeoutMs,
                                lastConnectedIp = lastConnectedIp,
                                stopOnFirst = false
                            )
                        }
                        val wildcardJob = async {
                            discoverOnSocket(
                                bindLocalIp = null,
                                targets = targets,
                                snapshot = snapshot,
                                timeoutMs = timeoutMs,
                                lastConnectedIp = lastConnectedIp,
                                stopOnFirst = false
                            )
                        }
                        for (host in hotspotJob.await() + wildcardJob.await()) {
                            val existing = merged[host.ip]
                            if (existing == null || host.latencyMs < existing.latencyMs) {
                                merged[host.ip] = host
                            }
                        }
                    }
                }
                merged.values.sortedBy { it.latencyMs }
            } else {
                discoverOnSocket(
                    bindLocalIp = null,
                    targets = targets,
                    snapshot = snapshot,
                    timeoutMs = timeoutMs,
                    lastConnectedIp = lastConnectedIp,
                    stopOnFirst = stopOnFirst
                )
            }
        } finally {
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            }
        }
    }

    private suspend fun discoverOnSocket(
        bindLocalIp: String?,
        targets: List<String>,
        snapshot: LocalNetworkSnapshot,
        timeoutMs: Long,
        lastConnectedIp: String,
        stopOnFirst: Boolean
    ): List<DiscoveredHost> {
        val discovered = LinkedHashMap<String, DiscoveredHost>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                if (!bindLocalIp.isNullOrBlank()) {
                    bind(InetSocketAddress(InetAddress.getByName(bindLocalIp), 0))
                } else {
                    bind(InetSocketAddress(0))
                }
            }

            val probeBytes = DISCOVERY_MAGIC.toByteArray(Charsets.UTF_8)
            val startMs = SystemClock.elapsedRealtime()
            val deadlineMs = startMs + timeoutMs.coerceIn(250L, 2500L)

            sendDiscoveryBurst(socket, probeBytes, targets)
            var burstsSent = 1

            val recvBuffer = ByteArray(512)
            val packet = DatagramPacket(recvBuffer, recvBuffer.size)

            while (currentCoroutineContext().isActive) {
                val now = SystemClock.elapsedRealtime()
                val remaining = deadlineMs - now
                if (remaining <= 0L) break

                val elapsed = now - startMs
                val nextBurstAt = burstsSent * BURST_INTERVAL_MS
                if (burstsSent < MAX_BURSTS && elapsed >= nextBurstAt && (!stopOnFirst || discovered.isEmpty())) {
                    burstsSent++
                    sendDiscoveryBurst(socket, probeBytes, targets)
                }

                val sliceMs = if (burstsSent < MAX_BURSTS && (!stopOnFirst || discovered.isEmpty())) {
                    minOf(remaining, ((burstsSent * BURST_INTERVAL_MS) - (SystemClock.elapsedRealtime() - startMs)).coerceAtLeast(30L))
                } else {
                    minOf(remaining, 140L)
                }

                socket.soTimeout = sliceMs.toInt().coerceIn(25, 300)
                packet.length = recvBuffer.size

                try {
                    socket.receive(packet)
                    val senderIp = packet.address?.hostAddress.orEmpty()
                    val payload = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                    val latencyMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                    val parsed = parseDiscoveryReply(
                        rawPayload = payload,
                        senderIp = senderIp,
                        latencyMs = latencyMs,
                        ownIps = snapshot.ownIps,
                        lastConnectedIp = lastConnectedIp
                    )
                    if (parsed != null && !discovered.containsKey(parsed.ip)) {
                        discovered[parsed.ip] = parsed
                        if (stopOnFirst) break
                    }
                } catch (_: SocketTimeoutException) {
                    // Normal poll slice timeout; continue until deadline or second burst
                }
            }
        } catch (_: Exception) {
            // Best-effort discovery; caller automatically falls back to mDNS / subnet scan
        } finally {
            runCatching { socket?.close() }
        }
        return discovered.values.sortedBy { it.latencyMs }
    }

    private fun sendDiscoveryBurst(
        socket: DatagramSocket,
        probeBytes: ByteArray,
        targets: List<String>
    ) {
        for (targetIp in targets) {
            runCatching {
                val addr = InetAddress.getByName(targetIp)
                val outPacket = DatagramPacket(probeBytes, probeBytes.size, addr, DISCOVERY_PORT)
                socket.send(outPacket)
            }
        }
    }

    private fun collectLocalInterfaceBroadcasts(ownIps: Set<String>): List<String> {
        val result = linkedSetOf<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            for (ni in interfaces.toList()) {
                if (!ni.isUp || ni.isLoopback) continue
                val name = ni.name.lowercase()
                if (isCellularOrTunnelInterface(name)) continue
                for (ifaceAddr in ni.interfaceAddresses) {
                    val localAddr = ifaceAddr.address
                    val broadcastAddr = ifaceAddr.broadcast
                    if (localAddr is Inet4Address && broadcastAddr is Inet4Address) {
                        val localHost = localAddr.hostAddress ?: continue
                        val bcastHost = broadcastAddr.hostAddress ?: continue
                        if ((ownIps.isEmpty() || ownIps.contains(localHost)) &&
                            NetworkValidator.isPrivateLanIp(localHost) &&
                            isValidBroadcastAddress(bcastHost)
                        ) {
                            result.add(bcastHost)
                        }
                    }
                }
            }
        }
        return result.toList()
    }

    private fun acquireMulticastLockBestEffort(): WifiManager.MulticastLock? {
        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wm?.createMulticastLock("BikoraUdpDiscoveryLock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()
    }

    companion object {
        const val DISCOVERY_PORT = 4210
        const val ANNOUNCE_PORT = 4211
        const val DISCOVERY_MAGIC = "BIKORA_DISCOVER_V1"
        const val DEFAULT_TIMEOUT_MS = 600L
        const val BURST_INTERVAL_MS = 120L
        const val MAX_BURSTS = 3

        internal fun parseAnnouncePayload(
            rawPayload: String,
            senderIp: String,
            ownIps: Set<String>,
            lastConnectedIp: String
        ): DiscoveredHost? = parseDiscoveryReply(
            rawPayload = rawPayload,
            senderIp = senderIp,
            latencyMs = 1L,
            ownIps = ownIps,
            lastConnectedIp = lastConnectedIp
        )

        private val CELLULAR_OR_TUNNEL_PREFIXES = listOf(
            "rmnet", "ccmni", "pdp", "seth_lte", "v4-rmnet",
            "tun", "tap", "ppp", "dummy", "sit", "ip6", "clat"
        )

        private fun isCellularOrTunnelInterface(name: String): Boolean {
            return CELLULAR_OR_TUNNEL_PREFIXES.any { prefix -> name.startsWith(prefix) }
        }

        private fun isValidBroadcastAddress(ip: String): Boolean {
            if (ip == "255.255.255.255") return true
            val parts = ip.split(".")
            if (parts.size != 4) return false
            val nums = parts.map { it.toIntOrNull() ?: return false }
            if (nums.any { it !in 0..255 }) return false
            return NetworkValidator.isPrivateLanIp("${nums[0]}.${nums[1]}.${nums[2]}.1")
        }

        /**
         * Builds prioritized UDP broadcast target addresses for the current local WiFi / Hotspot.
         * Subnet-directed broadcast addresses (e.g. `10.123.45.255`, `192.168.43.255`) are placed
         * first so Android SoftAP routes packets reliably even when cellular mobile data is active.
         */
        fun buildSubnetBroadcastAddresses(
            snapshot: LocalNetworkSnapshot,
            extraBroadcasts: Collection<String> = emptyList()
        ): List<String> {
            val targets = linkedSetOf<String>()

            fun addPrefix(prefix: String?) {
                val clean = prefix?.trim()?.trimEnd('.') ?: return
                val octets = clean.split(".")
                if (octets.size != 3) return
                if (octets.any { (it.toIntOrNull() ?: -1) !in 0..255 }) return
                if (!NetworkValidator.isPrivateLanIp("$clean.1")) return
                targets.add("$clean.255")
            }

            addPrefix(snapshot.subnetPrefix)
            snapshot.allLocalSubnets.forEach { addPrefix(it) }
            extraBroadcasts.forEach { candidate ->
                val clean = candidate.trim()
                if (isValidBroadcastAddress(clean) && clean != "255.255.255.255") {
                    targets.add(clean)
                }
            }
            if (snapshot.hasLocalLan || targets.isNotEmpty()) {
                targets.add("255.255.255.255")
            }
            return targets.toList()
        }

        /**
         * Validates and parses a JSON UDP discovery reply sent by the motorcycle ESP8266 firmware.
         * Rejects public IPs, own phone IPs, malformed payloads, and unrelated LAN devices.
         */
        fun parseDiscoveryReply(
            rawPayload: String,
            senderIp: String,
            latencyMs: Long,
            ownIps: Set<String> = emptySet(),
            lastConnectedIp: String = ""
        ): DiscoveredHost? {
            val cleanIp = senderIp.trim()
            if (!NetworkValidator.isPrivateLanIp(cleanIp)) return null
            if (ownIps.contains(cleanIp)) return null

            val trimmed = rawPayload.trim()
            if (!trimmed.startsWith("{")) return null

            val parsed = runCatching { SimpleJsonParser.parse(trimmed) as? Map<*, *> }.getOrNull()
                ?: return null

            val okFlag = parsed["ok"] as? Boolean ?: false
            if (!okFlag) return null

            val deviceName = (parsed["device"] as? String).orEmpty()
            val hostName = (parsed["host"] as? String).orEmpty()
            val combinedIdentity = "$deviceName $hostName".lowercase()
            val isRecognizedModule = combinedIdentity.contains("sarama") ||
                combinedIdentity.contains("bikora") ||
                combinedIdentity.contains("smartkey") ||
                combinedIdentity.contains("autora")
            if (!isRecognizedModule) return null

            val claimedIp = (parsed["ip"] as? String)?.trim().orEmpty()
            if (claimedIp.isNotEmpty() && NetworkValidator.isValidIpv4(claimedIp) && claimedIp != cleanIp) {
                return null
            }

            val rawVehicleType = (parsed["vehicleType"] as? String)?.trim()?.lowercase().orEmpty()
            val resolvedVehicleType = when {
                rawVehicleType == "car" -> "car"
                rawVehicleType == "motor" -> "motor"
                combinedIdentity.contains("carsmartkey") || combinedIdentity.contains("car_") -> "car"
                else -> "motor"
            }

            val rawPort = (parsed["port"] as? Number)?.toInt() ?: 80
            val validPort = if (NetworkValidator.isValidPort(rawPort)) rawPort else 80

            return DiscoveredHost(
                ip = cleanIp,
                port = validPort,
                latencyMs = latencyMs.coerceAtLeast(1L),
                isGateway = cleanIp.endsWith(".1"),
                isLastConnected = cleanIp == lastConnectedIp,
                vehicleType = resolvedVehicleType,
                deviceName = deviceName.ifBlank { hostName }
            )
        }
    }
}
