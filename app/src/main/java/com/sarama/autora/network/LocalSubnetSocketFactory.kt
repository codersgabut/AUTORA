package com.sarama.autora.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketAddress
import javax.net.SocketFactory

data class LocalInterfaceCidr(
    val interfaceName: String,
    val ip: String,
    val prefixLength: Int,
    val isExplicitAp: Boolean = false
)

/**
 * Resolves the best local LAN source IPv4 address for outgoing TCP sockets targeting a private
 * subnet (e.g. Android Hotspot / SoftAP) when the phone has multiple active networks such as
 * concurrent WiFi + Hotspot ("WiFi Sharing") or Cellular + Hotspot.
 *
 * Binding the client socket to the matching local SoftAP IP encourages Android's networking stack
 * to route packets through the Hotspot interface instead of the default WiFi gateway.
 */
object LocalSubnetBinder {

    private const val CACHE_TTL_MS = 1000L

    @Volatile
    private var cachedCidrs: List<LocalInterfaceCidr> = emptyList()

    @Volatile
    private var cachedAtMs: Long = 0L

    @Volatile
    private var knownWifiClientIps: Set<String> = emptySet()

    @Volatile
    private var knownExcludedIps: Set<String> = emptySet()

    fun updateWifiClientIps(ips: Set<String>) {
        knownWifiClientIps = ips.toSet()
    }

    fun updateExcludedIps(ips: Set<String>) {
        val next = ips.toSet()
        if (next != knownExcludedIps) {
            knownExcludedIps = next
            invalidateCache()
        }
    }

    fun invalidateCache() {
        cachedAtMs = 0L
    }

    fun resolveLocalBindAddressFor(targetIp: String): InetAddress? {
        val clean = targetIp.trim()
        if (clean.startsWith("127.") || !NetworkValidator.isPrivateLanIp(clean)) {
            return null
        }
        val cidrs = getActiveLocalCidrs()
        val matchedIp = findMatchingLocalBindIp(
            targetIp = clean,
            localCidrs = cidrs,
            wifiClientIps = knownWifiClientIps
        ) ?: return null
        return runCatching { InetAddress.getByName(matchedIp) }.getOrNull()
    }

    fun createBoundSocket(targetIp: String): Socket {
        val socket = Socket()
        val localAddr = resolveLocalBindAddressFor(targetIp)
        if (localAddr != null) {
            runCatching { socket.bind(InetSocketAddress(localAddr, 0)) }
        }
        return socket
    }

    private fun getActiveLocalCidrs(): List<LocalInterfaceCidr> {
        val now = System.currentTimeMillis()
        val snapshot = cachedCidrs
        if (cachedAtMs > 0L && (now - cachedAtMs) < CACHE_TTL_MS) {
            return snapshot
        }
        val excluded = knownExcludedIps
        val refreshed = buildList {
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
                for (ni in interfaces.toList()) {
                    if (!ni.isUp || ni.isLoopback) continue
                    val lower = ni.name.lowercase()
                    if (LocalIpScanner.isExcludedCellularOrVirtualInterfaceName(lower)) continue
                    val explicitAp = LocalIpScanner.isExplicitSoftApInterfaceName(lower)
                    for (ifaceAddr in ni.interfaceAddresses) {
                        val addr = ifaceAddr.address
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val host = addr.hostAddress ?: continue
                            if (host.startsWith("127.") || host in excluded || !NetworkValidator.isPrivateLanIp(host)) continue
                            val prefixLen = normalizePrefixLength(ifaceAddr.networkPrefixLength.toInt())
                            add(
                                LocalInterfaceCidr(
                                    interfaceName = lower,
                                    ip = host,
                                    prefixLength = prefixLen,
                                    isExplicitAp = explicitAp
                                )
                            )
                        }
                    }
                }
            }
        }
        cachedCidrs = refreshed
        cachedAtMs = now
        return refreshed
    }

    internal fun normalizePrefixLength(rawPrefix: Int): Int =
        if (rawPrefix in 8..30) rawPrefix else 24

    internal fun findMatchingLocalBindIp(
        targetIp: String,
        localCidrs: List<LocalInterfaceCidr>,
        wifiClientIps: Set<String> = emptySet()
    ): String? {
        val cleanTarget = targetIp.trim()
        if (cleanTarget.startsWith("127.") || !NetworkValidator.isPrivateLanIp(cleanTarget)) {
            return null
        }
        val targetInt = ipv4ToInt(cleanTarget) ?: return null
        val matches = localCidrs.filter { cidr ->
            if (cidr.ip == cleanTarget || cidr.ip.startsWith("127.")) return@filter false
            val effectivePrefix = normalizePrefixLength(cidr.prefixLength)
            val localInt = ipv4ToInt(cidr.ip) ?: return@filter false
            isInSameSubnet(targetInt, localInt, effectivePrefix)
        }
        if (matches.isEmpty()) return null
        return matches.sortedWith(
            compareByDescending<LocalInterfaceCidr> { !wifiClientIps.contains(it.ip) }
                .thenByDescending { it.isExplicitAp }
                .thenByDescending { normalizePrefixLength(it.prefixLength) }
        ).first().ip
    }

    internal fun isInSameSubnet(ipA: Int, ipB: Int, prefixLength: Int): Boolean {
        if (prefixLength !in 1..32) return false
        val mask = if (prefixLength == 32) -1 else (-1 shl (32 - prefixLength))
        return (ipA and mask) == (ipB and mask)
    }

    internal fun ipv4ToInt(ip: String): Int? {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return null
        var result = 0
        for (part in parts) {
            val octet = part.toIntOrNull() ?: return null
            if (octet !in 0..255) return null
            result = (result shl 8) or octet
        }
        return result
    }
}

/**
 * OkHttp-compatible [SocketFactory] that binds private-LAN TCP connections to the matching local
 * interface IPv4 (such as the phone's SoftAP/Hotspot IP during concurrent WiFi + Hotspot mode)
 * right before `connect()`. Falls back seamlessly to standard OS routing if no local subnet
 * matches or if binding fails.
 */
class LocalSubnetSocketFactory : SocketFactory() {

    override fun createSocket(): Socket = SubnetAwareSocket()

    override fun createSocket(host: String, port: Int): Socket {
        val socket = SubnetAwareSocket()
        socket.connect(InetSocketAddress(host, port))
        return socket
    }

    override fun createSocket(
        host: String,
        port: Int,
        localHost: InetAddress,
        localPort: Int
    ): Socket {
        return Socket(host, port, localHost, localPort)
    }

    override fun createSocket(host: InetAddress, port: Int): Socket {
        val socket = SubnetAwareSocket()
        socket.connect(InetSocketAddress(host, port))
        return socket
    }

    override fun createSocket(
        address: InetAddress,
        port: Int,
        localAddress: InetAddress,
        localPort: Int
    ): Socket {
        return Socket(address, port, localAddress, localPort)
    }

    private class SubnetAwareSocket : Socket() {
        override fun connect(endpoint: SocketAddress?, timeout: Int) {
            if (!isBound && endpoint is InetSocketAddress) {
                val remoteAddr = endpoint.address
                val hostIp = if (remoteAddr is Inet4Address && !remoteAddr.isLoopbackAddress) {
                    remoteAddr.hostAddress
                } else {
                    null
                }
                if (hostIp != null) {
                    val localAddr = LocalSubnetBinder.resolveLocalBindAddressFor(hostIp)
                    if (localAddr != null) {
                        runCatching { bind(InetSocketAddress(localAddr, 0)) }
                    }
                }
            }
            super.connect(endpoint, timeout)
        }
    }
}
