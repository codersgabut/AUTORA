package com.sarama.autora

import com.sarama.autora.network.LocalInterfaceCidr
import com.sarama.autora.network.LocalIpScanner
import com.sarama.autora.network.LocalSubnetBinder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConcurrentWifiHotspotTest {

    @Test
    fun classifyLocalInterfaces_concurrentWifiAndExplicitHotspot_prioritizesHotspot() {
        val snapshot = LocalIpScanner.classifyLocalInterfaces(
            interfaceIps = listOf(
                "wlan0" to "192.168.1.15",
                "ap0" to "192.168.43.1",
                "ccmni0" to "10.66.77.88"
            ),
            hasWifiTransport = true,
            wifiClientIps = setOf("192.168.1.15"),
            cellularOrVpnIps = setOf("10.66.77.88"),
            activeWifiLinkIpv4 = "192.168.1.15"
        )

        assertTrue(snapshot.isHotspotActive)
        assertTrue(snapshot.isConcurrentWifiAndHotspot)
        assertTrue(snapshot.hasLocalLan)
        assertEquals("192.168.43.1", snapshot.hotspotIp)
        assertEquals("192.168.1.15", snapshot.wifiClientIp)
        assertEquals("192.168.43.1", snapshot.deviceIp)
        assertEquals("192.168.43", snapshot.subnetPrefix)
        assertEquals(listOf("192.168.43"), snapshot.allLocalSubnets)
    }

    @Test
    fun classifyLocalInterfaces_concurrentWifiAndRandomizedAndroid13SoftAp_detectsUnknownInterfaceName() {
        // Vivo/MediaTek Android 13 concurrent SoftAP with randomized 10.x.y.z IP on non-standard interface
        val snapshot = LocalIpScanner.classifyLocalInterfaces(
            interfaceIps = listOf(
                "wlan0" to "192.168.1.24",
                "mtk_con0" to "10.152.208.133",
                "ccmni1" to "10.200.55.12"
            ),
            hasWifiTransport = true,
            wifiClientIps = setOf("192.168.1.24"),
            cellularOrVpnIps = setOf("10.200.55.12"),
            activeWifiLinkIpv4 = "192.168.1.24"
        )

        assertTrue(snapshot.isHotspotActive)
        assertTrue(snapshot.isConcurrentWifiAndHotspot)
        assertTrue(snapshot.hasLocalLan)
        assertEquals("10.152.208.133", snapshot.hotspotIp)
        assertEquals("192.168.1.24", snapshot.wifiClientIp)
        assertEquals("10.152.208", snapshot.subnetPrefix)
        assertEquals(listOf("10.152.208"), snapshot.allLocalSubnets)
        assertFalse(snapshot.ownIps.contains("10.200.55.12"))
    }

    @Test
    fun classifyLocalInterfaces_wifiOnlyNoHotspot_doesNotFalsePositiveHotspot() {
        val snapshot = LocalIpScanner.classifyLocalInterfaces(
            interfaceIps = listOf(
                "wlan0" to "192.168.1.15",
                "ccmni0" to "10.44.55.66"
            ),
            hasWifiTransport = true,
            wifiClientIps = setOf("192.168.1.15"),
            cellularOrVpnIps = setOf("10.44.55.66"),
            activeWifiLinkIpv4 = "192.168.1.15"
        )

        assertFalse(snapshot.isHotspotActive)
        assertFalse(snapshot.isConcurrentWifiAndHotspot)
        assertFalse(snapshot.hasLocalLan)
        assertNull(snapshot.hotspotIp)
        assertEquals("192.168.1.15", snapshot.wifiClientIp)
        assertNull(snapshot.deviceIp)
        assertNull(snapshot.subnetPrefix)
        assertTrue(snapshot.allLocalSubnets.isEmpty())
    }

    @Test
    fun classifyLocalInterfaces_hotspotOnlyWithCellularCgnat_detectsWlan0SoftAp() {
        val snapshot = LocalIpScanner.classifyLocalInterfaces(
            interfaceIps = listOf(
                "wlan0" to "10.152.208.1",
                "ccmni0" to "10.77.88.99"
            ),
            hasWifiTransport = false,
            wifiClientIps = emptySet(),
            cellularOrVpnIps = setOf("10.77.88.99"),
            activeWifiLinkIpv4 = null
        )

        assertTrue(snapshot.isHotspotActive)
        assertFalse(snapshot.isConcurrentWifiAndHotspot)
        assertEquals("10.152.208.1", snapshot.hotspotIp)
        assertNull(snapshot.wifiClientIp)
        assertEquals("10.152.208", snapshot.subnetPrefix)
    }

    @Test
    fun findMatchingLocalBindIp_selectsMatchingHotspotInterfaceDuringConcurrentWifi() {
        val cidrs = listOf(
            LocalInterfaceCidr("wlan0", "192.168.1.15", 24, isExplicitAp = false),
            LocalInterfaceCidr("ap0", "192.168.43.1", 24, isExplicitAp = true)
        )
        val wifiIps = setOf("192.168.1.15")

        assertEquals(
            "192.168.43.1",
            LocalSubnetBinder.findMatchingLocalBindIp("192.168.43.88", cidrs, wifiIps)
        )
        assertEquals(
            "192.168.1.15",
            LocalSubnetBinder.findMatchingLocalBindIp("192.168.1.50", cidrs, wifiIps)
        )
        assertNull(LocalSubnetBinder.findMatchingLocalBindIp("127.0.0.1", cidrs, wifiIps))
        assertNull(LocalSubnetBinder.findMatchingLocalBindIp("8.8.8.8", cidrs, wifiIps))
        assertNull(LocalSubnetBinder.findMatchingLocalBindIp("192.168.43.1", cidrs, wifiIps))
    }

    @Test
    fun findMatchingLocalBindIp_supportsNon24PrefixAndPrefersNonWifiOnOverlap() {
        val cidrs = listOf(
            LocalInterfaceCidr("wlan0", "10.152.0.20", 16, isExplicitAp = false),
            LocalInterfaceCidr("swlan0", "10.152.208.1", 24, isExplicitAp = true)
        )
        val wifiIps = setOf("10.152.0.20")

        assertEquals(
            "10.152.208.1",
            LocalSubnetBinder.findMatchingLocalBindIp("10.152.208.45", cidrs, wifiIps)
        )
        assertEquals(
            "10.152.0.20",
            LocalSubnetBinder.findMatchingLocalBindIp("10.152.10.9", cidrs, wifiIps)
        )
    }

    @Test
    fun classifyLocalInterfaces_excludesTapVpnAndCaptiveSubstringFalsePositive() {
        val snapshot = LocalIpScanner.classifyLocalInterfaces(
            interfaceIps = listOf(
                "wlan0" to "192.168.1.15",
                "tap0" to "10.8.0.2",
                "captive0" to "10.9.0.2"
            ),
            hasWifiTransport = true,
            wifiClientIps = setOf("192.168.1.15"),
            cellularOrVpnIps = emptySet(),
            activeWifiLinkIpv4 = "192.168.1.15"
        )
        assertFalse(snapshot.ownIps.contains("10.8.0.2"))
        // Only tap0 is excluded as virtual/VPN; captive0 must not crash or trigger explicit AP priority
        assertTrue(
            LocalSubnetBinder.findMatchingLocalBindIp(
                targetIp = "10.9.0.5",
                localCidrs = listOf(LocalInterfaceCidr("captive0", "10.9.0.2", 24, isExplicitAp = false)),
                wifiClientIps = emptySet()
            ) == "10.9.0.2"
        )
    }

    @Test
    fun parseIpNeighLines_prioritizesEsp32C3AndReachableEntries() {
        val lines = listOf(
            "10.152.208.15 dev ap0 lladdr aa:bb:cc:dd:ee:ff STALE",
            "10.152.208.22 dev ap0 lladdr 34:85:18:11:22:33 STALE",
            "10.152.208.35 dev ap0 lladdr 64:e8:33:44:55:66 REACHABLE",
            "10.152.208.40 dev ap0 lladdr 11:22:33:44:55:66 REACHABLE",
            "10.152.208.99 dev ap0 FAILED"
        )
        val parsed = LocalIpScanner.parseIpNeighLines(
            lines = lines,
            ownIps = setOf("10.152.208.1"),
            allowedSubnets = setOf("10.152.208")
        )
        assertEquals(4, parsed.size)
        // ESP32-C3 REACHABLE must rank #1, followed by ESP32-C3 STALE, then generic REACHABLE
        assertEquals("10.152.208.35", parsed[0].ip)
        assertTrue(parsed[0].isEspressif && parsed[0].isReachable)
        assertEquals("10.152.208.22", parsed[1].ip)
        assertTrue(parsed[1].isEspressif && !parsed[1].isReachable)
        assertEquals("10.152.208.40", parsed[2].ip)
        assertFalse(parsed[2].isEspressif)
        assertTrue(parsed[2].isReachable)
    }

    @Test
    fun parseDiscoveryReply_extractsVehicleTypeAndRejectsSpoofedIpMismatch() {
        val carReply = com.sarama.autora.network.UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = """{"ok":true,"device":"Sarama_CarSmartKey_C3","host":"SaramaCarSmartKey","port":80,"vehicleType":"car","ip":"10.152.208.77"}""",
            senderIp = "10.152.208.77",
            latencyMs = 42L,
            ownIps = setOf("10.152.208.1")
        )
        assertEquals("car", carReply?.vehicleType)
        assertEquals("Sarama_CarSmartKey_C3", carReply?.deviceName)

        val motorReply = com.sarama.autora.network.UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = """{"ok":true,"device":"Autora_SmartKey_C3","host":"SaramaSmartKeyC3","port":80}""",
            senderIp = "10.152.208.88",
            latencyMs = 35L,
            ownIps = setOf("10.152.208.1")
        )
        assertEquals("motor", motorReply?.vehicleType)

        val spoofedReply = com.sarama.autora.network.UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = """{"ok":true,"device":"Sarama_CarSmartKey_C3","host":"SaramaCarSmartKey","port":80,"vehicleType":"car","ip":"10.152.208.99"}""",
            senderIp = "10.152.208.77",
            latencyMs = 42L,
            ownIps = setOf("10.152.208.1")
        )
        assertNull(spoofedReply)
    }
}
