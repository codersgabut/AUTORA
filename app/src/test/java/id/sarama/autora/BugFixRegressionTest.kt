package id.sarama.autora

import id.sarama.autora.data.AppSettings
import id.sarama.autora.data.LocalCryptoHelper
import id.sarama.autora.network.EspHandshakeParser
import id.sarama.autora.network.LocalInterfaceCidr
import id.sarama.autora.network.LocalIpScanner
import id.sarama.autora.network.LocalNetworkSnapshot
import id.sarama.autora.network.LocalSubnetBinder
import id.sarama.autora.network.MotorBleClient
import id.sarama.autora.network.MotorWebSocketClient
import id.sarama.autora.network.UdpDiscoveryHelper
import id.sarama.autora.network.WsModuleEvent
import id.sarama.autora.service.MotorDiscoveryService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BugFixRegressionTest {

    @Test
    fun `detectAndParseJson rejects plain text and router HTML while accepting genuine SmartKey JSON`() {
        assertNull(EspHandshakeParser.detectAndParseJson("OK"))
        assertNull(EspHandshakeParser.detectAndParseJson("pong"))
        assertNull(
            EspHandshakeParser.detectAndParseJson(
                """<html><head><title>TP-Link Router</title></head><body><a href="/login">Login</a><a href="/status">Status</a></body></html>"""
            )
        )
        assertNull(
            EspHandshakeParser.detectAndParseJson("""{"hello":"world","status":"ok"}""")
        )

        val validJson = """{"device":"Sarama_SmartKey","fw":"5.5.1-sarama-ota","wsPort":81,"features":[{"id":"kontak","label":"Kontak","type":"switch"}]}"""
        val parsed = EspHandshakeParser.detectAndParseJson(validJson)
        assertNotNull(parsed)
        assertEquals("5.5.1-sarama-ota", parsed!!.firmwareVersion)
        assertEquals(81, parsed.wsPort)
    }

    @Test
    fun `LocalSubnetBinder defaults invalid prefix length to 24 and LocalIpScanner excludes v4-ccmni and wg`() {
        val invalidZeroPrefix = listOf(
            LocalInterfaceCidr("ap0", "10.1.2.1", 0, isExplicitAp = true)
        )
        val invalidNegPrefix = listOf(
            LocalInterfaceCidr("ap0", "10.1.2.1", -1, isExplicitAp = true)
        )
        // Must match same /24 subnet
        assertEquals("10.1.2.1", LocalSubnetBinder.findMatchingLocalBindIp("10.1.2.55", invalidZeroPrefix, emptySet()))
        assertEquals("10.1.2.1", LocalSubnetBinder.findMatchingLocalBindIp("10.1.2.55", invalidNegPrefix, emptySet()))
        // Must NOT match different /24 in same 10.0.0.0/8 (old bug clamped <=0 to /8!)
        assertNull(LocalSubnetBinder.findMatchingLocalBindIp("10.99.88.77", invalidZeroPrefix, emptySet()))
        assertNull(LocalSubnetBinder.findMatchingLocalBindIp("10.99.88.77", invalidNegPrefix, emptySet()))

        val snapshot = LocalIpScanner.classifyLocalInterfaces(
            interfaceIps = listOf(
                "wlan0" to "192.168.1.20",
                "v4-ccmni0" to "10.55.66.77",
                "v4-pdp0" to "10.88.99.11",
                "wg0" to "10.200.0.2",
                "tailscale0" to "100.64.0.1"
            ),
            hasWifiTransport = true,
            wifiClientIps = setOf("192.168.1.20"),
            cellularOrVpnIps = emptySet(),
            activeWifiLinkIpv4 = "192.168.1.20"
        )
        assertFalse(snapshot.isHotspotActive)
        assertFalse(snapshot.hasLocalLan)
        assertFalse(snapshot.ownIps.contains("10.55.66.77"))
        assertFalse(snapshot.ownIps.contains("10.88.99.11"))
        assertFalse(snapshot.ownIps.contains("10.200.0.2"))
        assertTrue(snapshot.allLocalSubnets.isEmpty())
    }

    @Test
    fun `UdpDiscoveryHelper preserves OS interface broadcast addresses for non-24 hotspot subnets`() {
        val snapshot = LocalNetworkSnapshot(
            isWifiConnected = false,
            isHotspotActive = true,
            deviceIp = "10.152.208.1",
            ownIps = setOf("10.152.208.1"),
            subnetPrefix = "10.152.208",
            suggestedGatewayIp = "10.152.208.1",
            allLocalSubnets = listOf("10.152.208")
        )
        val targets = UdpDiscoveryHelper.buildSubnetBroadcastAddresses(
            snapshot = snapshot,
            extraBroadcasts = listOf("10.152.211.255")
        )
        assertTrue(targets.contains("10.152.211.255"))
        assertTrue(targets.contains("10.152.208.255"))
        assertTrue(targets.contains("255.255.255.255"))
    }

    @Test
    fun `MotorWebSocketClient rejects blank serial without crashing and rejects unauthenticated commands`() = runBlocking {
        lateinit var capturedListener: WebSocketListener
        val sentFrames = mutableListOf<String>()
        val fakeSocket = object : WebSocket {
            override fun request(): Request = Request.Builder().url("http://192.168.43.100:81/").build()
            override fun queueSize(): Long = 0L
            override fun send(text: String): Boolean {
                sentFrames.add(text)
                return true
            }
            override fun send(bytes: ByteString): Boolean = true
            override fun close(code: Int, reason: String?): Boolean = true
            override fun cancel() {}
        }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val wsClient = MotorWebSocketClient(
                scope = testScope,
                socketOpener = { _, listener ->
                    capturedListener = listener
                    fakeSocket
                }
            )
            wsClient.connect(ip = "192.168.43.100", wsPort = 81, serialNumber = "   ")
            val dummyResponse = Response.Builder()
                .request(fakeSocket.request())
                .protocol(Protocol.HTTP_1_1)
                .code(101)
                .message("Switching Protocols")
                .build()
            capturedListener.onOpen(fakeSocket, dummyResponse)

            // Unauthenticated command must immediately return null without sending wire frame
            val unauthRes = wsClient.sendCommandAndAwaitStatus(
                ip = "192.168.43.100",
                wsPort = 81,
                serialNumber = "   ",
                encodedCommand = "s1on",
                timeoutMs = 500L
            )
            assertNull(unauthRes)
            assertTrue(sentFrames.isEmpty())

            // Incoming challenge with blank serial must emit Error rather than throwing IllegalArgumentException
            val errDeferred = kotlinx.coroutines.CompletableDeferred<WsModuleEvent.Error>()
            val collector = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                val ev = wsClient.events.first { it is WsModuleEvent.Error } as WsModuleEvent.Error
                errDeferred.complete(ev)
            }
            capturedListener.onMessage(
                fakeSocket,
                """{"type":"challenge","alg":"hmac-sha256","nonce":"0123456789abcdef0123456789abcdef"}"""
            )
            val errEvent = withTimeout(1_500L) { errDeferred.await() }
            assertTrue(errEvent.message.contains("UNAUTHORIZED", ignoreCase = true))
            collector.cancel()
            wsClient.disconnect()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun `MotorDiscoveryService offline backoff stays fast without 15-60s stalls`() {
        assertEquals(2_000L, MotorDiscoveryService.computeOfflineBackoffMs(0))
        assertEquals(2_000L, MotorDiscoveryService.computeOfflineBackoffMs(1))
        assertEquals(2_000L, MotorDiscoveryService.computeOfflineBackoffMs(2))
        assertEquals(3_000L, MotorDiscoveryService.computeOfflineBackoffMs(3))
        assertEquals(3_000L, MotorDiscoveryService.computeOfflineBackoffMs(10))
        assertEquals(5_000L, MotorDiscoveryService.computeOfflineBackoffMs(11))
        assertEquals(5_000L, MotorDiscoveryService.computeOfflineBackoffMs(12))
        assertEquals(1_500L, MotorDiscoveryService.computeOfflineBackoffMs(0, keylessActive = true))
        assertEquals(1_500L, MotorDiscoveryService.computeOfflineBackoffMs(1, keylessActive = true))
        assertEquals(1_500L, MotorDiscoveryService.computeOfflineBackoffMs(4, keylessActive = true))
        assertEquals(1_500L, MotorDiscoveryService.computeOfflineBackoffMs(12, keylessActive = true))
    }

    @Test
    fun `LocalCryptoHelper decryptAtRestDetailed reports corrupted ciphertext without failing on blank or plaintext`() {
        val blank = LocalCryptoHelper.decryptAtRestDetailed("")
        assertEquals("", blank.value)
        assertFalse(blank.failed)

        val plain = LocalCryptoHelper.decryptAtRestDetailed("SRM-123456")
        assertEquals("SRM-123456", plain.value)
        assertFalse(plain.failed)

        val corrupted = LocalCryptoHelper.decryptAtRestDetailed("aesgcm_v1\$bad\$bad")
        assertEquals("", corrupted.value)
        assertTrue(corrupted.failed)
    }

    @Test
    fun `AppSettings defaults security lockout fields safely`() {
        val defaults = AppSettings()
        assertFalse(defaults.keystoreRecoveryNeeded)
        assertEquals(0, defaults.lockFailedAttempts)
        assertEquals(0L, defaults.lockoutUntilWallMs)
    }

    @Test
    fun `MotorBleClient prefix filter rejects foreign named devices and BleJsonFrameBuffer reassembles fragmented frames`() {
        assertTrue(MotorBleClient.shouldAcceptScanDevice("Sarama_SmartKey_ABCD", "Sarama_SmartKey"))
        assertTrue(MotorBleClient.shouldAcceptScanDevice("Sarama_CarSmartKey_1234", "Sarama_CarSmartKey"))
        assertFalse(MotorBleClient.shouldAcceptScanDevice("JBL_Speaker", "Sarama_SmartKey"))
        assertFalse(MotorBleClient.shouldAcceptScanDevice(null, "Sarama_SmartKey"))
        assertTrue(MotorBleClient.shouldAcceptScanDevice("Unnamed", null))

        val frameBuffer = MotorBleClient.Companion.BleJsonFrameBuffer()
        assertTrue(frameBuffer.appendAndDrain("""{"type":"status","note":"brace } in string",""").isEmpty())
        val frames = frameBuffer.appendAndDrain(""""kontak":true}{"type":"ack"}""")
        assertEquals(2, frames.size)
        assertEquals("""{"type":"status","note":"brace } in string","kontak":true}""", frames[0])
        assertEquals("""{"type":"ack"}""", frames[1])
    }

    @Test
    fun `MotorWebSocketClient legacy auth fallback delay is safe`() {
        assertTrue(MotorWebSocketClient.LEGACY_AUTH_FALLBACK_DELAY_MS >= 500L)
    }

    @Test
    fun `ParkingLocationHelper indoor fallback threshold and approximate locked result are well-defined`() {
        assertEquals(5f, id.sarama.autora.network.ParkingLocationHelper.TARGET_ACCURACY_METERS)
        assertEquals(20f, id.sarama.autora.network.ParkingLocationHelper.FALLBACK_ACCURACY_METERS)
        val approx = id.sarama.autora.network.ParkingCaptureResult.Locked(
            location = id.sarama.autora.network.CapturedLocation(-6.2, 106.8, 14f),
            isApproximate = true
        )
        assertTrue(approx.isApproximate)
        assertEquals(14f, approx.location.accuracyMeters)
    }

    @Test
    fun `MotorHttpClient disables HTTP and SSL redirects to prevent cleartext escape from private LAN`() {
        val shared = id.sarama.autora.network.MotorHttpClient.createDefaultSharedClient()
        assertFalse(shared.followRedirects)
        assertFalse(shared.followSslRedirects)
    }

    @Test
    fun `Car status alarm_rem brake pedal press does not trigger false alarm vibration unless alarm_rem_bunyi is true`() {
        val normalBrakeJson = """
            {"type":"status","wsAck":true,"vehicleType":"car","device":"Sarama_CarSmartKey","firmware":"2.6.18",
            "kontak":true,"ac":true,"mesin":true,"terkunci":true,"sein":false,"mode_aman":false,"silent":false,
            "proximity":false,"auto_lock_rem":true,"rf_aktif":true,"alarm_pintu":false,"alarm_rem":true,
            "alarm_rem_bunyi":false,"handbrake":true,"battV":14.12,"crankMinV":10.45,
            "tempC":38.5,"battLow":false,"battHigh":false,"ble":false,"sta_terhubung":true,"rssi":-58}
        """.trimIndent()
        val normalBits = id.sarama.autora.network.MotorHttpClient.parseModuleResponse(normalBrakeJson)
        assertNotNull(normalBits)
        assertTrue(normalBits!!.alarmBrake)
        assertFalse("Normal brake pedal press must NOT trigger alarm vibration", normalBits.triggerAlertVibration)
        assertTrue(normalBits.handbrakeOn)
        assertTrue(normalBits.engineRunning)
        assertTrue(normalBits.acOn)
        assertTrue(normalBits.doorsLocked)
        assertTrue(normalBits.autoLockRemOn)
        assertEquals("car", normalBits.vehicleType)

        val realAlarmJson = normalBrakeJson.replace("\"alarm_rem_bunyi\":false", "\"alarm_rem_bunyi\":true")
        val alarmBits = id.sarama.autora.network.MotorHttpClient.parseModuleResponse(realAlarmJson)
        assertNotNull(alarmBits)
        assertTrue(alarmBits!!.alarmBrake)
        assertTrue("Real brake intrusion alarm must trigger alert vibration", alarmBits.triggerAlertVibration)
    }

    @Test
    fun `Car UDP discovery reply and Setup AP info JSON parse cleanly with ok true`() {
        val udpJson = """
            {"ok":true,"device":"Sarama_CarSmartKey","host":"SaramaCarSmartKey","port":80,"wsPort":81,
            "setupMode":false,"vehicleType":"car","firmware":"2.6.18","ip":"192.168.43.88","mac":"AA:BB:CC:DD:EE:FF"}
        """.trimIndent()
        val discovered = UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = udpJson,
            senderIp = "192.168.43.88",
            latencyMs = 12L
        )
        assertNotNull(discovered)
        assertEquals("192.168.43.88", discovered!!.ip)
        assertEquals(80, discovered.port)

        val setupJson = """
            {"ok":true,"device":"Sarama_CarSmartKey","vehicleType":"car","firmware":"2.6.18",
            "setupMode":true,"provisioned":false,"serialHint":"CAR****12","requireSerial":true,
            "apSsid":"CarSmartKey_Setup_ABCD","apPassMode":"serial","apIp":"192.168.4.1"}
        """.trimIndent()
        val info = id.sarama.autora.network.MotorHttpClient.parseProvisioningInfo(setupJson)
        assertNotNull(info)
        assertTrue(info!!.setupMode)
        assertEquals("2.6.18", info.firmwareVersion)
        assertEquals("CarSmartKey_Setup_ABCD", info.apSsid)
        assertEquals("serial", info.apPassMode)
    }

    @Test
    fun `Car handshake JSON parses capabilities and protocol flags cleanly`() {
        val hsJson = """
            {"signal":"handshake","device":"Sarama_CarSmartKey","vehicleType":"car",
            "board":"ESP32-C3 SuperMini (Car V4.3 X3)","firmware":"2.6.18","wsAck":true,
            "wsChallengeAuth":true,"ble":true,"requireSerial":true,"provisioned":true,
            "setupMode":false,"wsPort":81,"capabilities":{"ignition":true,"starter":true,
            "alarm":true,"autoStart":true,"sleep":false,"silence":true,
            "remoteFisik":true,"vibrationSensor":true,"findMotor":true,"ota":true,
            "ble":true,"batteryAdc":true},"features":[]}
        """.trimIndent()
        val parsed = EspHandshakeParser.detectAndParseJson(hsJson)
        assertNotNull(parsed)
        assertEquals("2.6.18", parsed!!.firmwareVersion)
        assertTrue(parsed.handshakeDetected)
        assertTrue(parsed.capabilities.ble)
        assertTrue(parsed.capabilities.batteryAdc)
    }
}
