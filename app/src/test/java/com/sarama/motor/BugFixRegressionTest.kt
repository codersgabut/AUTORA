package com.sarama.motor

import com.sarama.motor.data.AppSettings
import com.sarama.motor.data.LocalCryptoHelper
import com.sarama.motor.data.MotorAction
import com.sarama.motor.network.EspHandshakeParser
import com.sarama.motor.network.LocalInterfaceCidr
import com.sarama.motor.network.LocalIpScanner
import com.sarama.motor.network.LocalNetworkSnapshot
import com.sarama.motor.network.LocalSubnetBinder
import com.sarama.motor.network.MotorBleClient
import com.sarama.motor.network.MotorWebSocketClient
import com.sarama.motor.network.UdpDiscoveryHelper
import com.sarama.motor.network.WsModuleEvent
import com.sarama.motor.service.MotorDiscoveryService
import com.sarama.motor.voice.OfflineMotorVoiceContext
import com.sarama.motor.voice.SmartOfflineVoiceEngine
import com.sarama.motor.voice.VoiceAppAction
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

    private fun baseVoiceContext(
        autoStartEnabled: Boolean = false,
        silenceMode: Boolean = false,
        gloveModeActive: Boolean = false,
        hapticEnabled: Boolean = true,
        alarmNotificationEnabled: Boolean = true,
        vibrationSensorEnabled: Boolean = true
    ) = OfflineMotorVoiceContext(
        motorName = "Vario 160",
        isModuleConnected = true,
        ignitionOn = false,
        lockModeAman = false,
        autoStartEnabled = autoStartEnabled,
        silenceMode = silenceMode,
        remoteFisikOn = true,
        customStartPhrase = "hidupkan motor",
        customStopPhrase = "matikan motor",
        customStartReply = "Motor dihidupkan",
        customStopReply = "Motor dimatikan",
        gloveModeActive = gloveModeActive,
        hapticEnabled = hapticEnabled,
        alarmNotificationEnabled = alarmNotificationEnabled,
        vibrationSensorEnabled = vibrationSensorEnabled,
        isHotspotReady = true,
        isWebSocketConnected = true,
        isSerialConfigured = true
    )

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
    fun `SmartOfflineVoiceEngine handles nonaktifkan and matikan auto start without inverting to ON`() {
        val silenceOff = SmartOfflineVoiceEngine.interpret(
            "nonaktifkan mode senyap",
            baseVoiceContext(silenceMode = true)
        )
        assertTrue(silenceOff.understood)
        assertEquals(listOf(MotorAction.SOUND), silenceOff.actions)

        val gloveOff = SmartOfflineVoiceEngine.interpret(
            "nonaktifkan mode stang",
            baseVoiceContext(gloveModeActive = true)
        )
        assertTrue(gloveOff.understood)
        assertEquals(listOf(VoiceAppAction.GLOVE_MODE_OFF), gloveOff.appActions)

        // Bug #8: "matikan auto start" / "auto start off" when autoStartEnabled=false must NOT invert to AUTO_START_ON!
        val autoStartAlreadyOff1 = SmartOfflineVoiceEngine.interpret(
            "matikan auto start",
            baseVoiceContext(autoStartEnabled = false)
        )
        assertTrue(autoStartAlreadyOff1.understood)
        assertTrue(autoStartAlreadyOff1.actions.isEmpty())
        assertTrue(autoStartAlreadyOff1.reply.contains("sudah mati", ignoreCase = true))

        val autoStartAlreadyOff2 = SmartOfflineVoiceEngine.interpret(
            "auto start off",
            baseVoiceContext(autoStartEnabled = false)
        )
        assertTrue(autoStartAlreadyOff2.understood)
        assertTrue(autoStartAlreadyOff2.actions.isEmpty())
        assertTrue(autoStartAlreadyOff2.reply.contains("sudah mati", ignoreCase = true))

        val autoStartOffActive = SmartOfflineVoiceEngine.interpret(
            "matikan auto start",
            baseVoiceContext(autoStartEnabled = true)
        )
        assertTrue(autoStartOffActive.understood)
        assertEquals(listOf(MotorAction.AUTO_START_OFF), autoStartOffActive.actions)

        val autoStartOff3 = SmartOfflineVoiceEngine.interpret(
            "nonaktifkan auto start",
            baseVoiceContext(autoStartEnabled = true)
        )
        assertTrue(autoStartOff3.understood)
        assertEquals(listOf(MotorAction.AUTO_START_OFF), autoStartOff3.actions)

        val autoStartOn = SmartOfflineVoiceEngine.interpret(
            "aktifkan auto start",
            baseVoiceContext(autoStartEnabled = false)
        )
        assertTrue(autoStartOn.understood)
        assertEquals(listOf(MotorAction.AUTO_START_ON), autoStartOn.actions)
    }

    @Test
    fun `SmartOfflineVoiceEngine distinguishes sensor getar, alarm getar, and getar tombol`() {
        val vibOff = SmartOfflineVoiceEngine.interpret(
            "matikan sensor getar",
            baseVoiceContext(vibrationSensorEnabled = true)
        )
        assertTrue(vibOff.understood)
        assertEquals(listOf(MotorAction.VIBRATION_SENSOR_OFF), vibOff.actions)
        assertTrue(vibOff.appActions.isEmpty())

        val vibOffFormal = SmartOfflineVoiceEngine.interpret(
            "nonaktifkan sensor getar",
            baseVoiceContext(vibrationSensorEnabled = true)
        )
        assertTrue(vibOffFormal.understood)
        assertEquals(listOf(MotorAction.VIBRATION_SENSOR_OFF), vibOffFormal.actions)

        val vibOn = SmartOfflineVoiceEngine.interpret(
            "aktifkan sensor getar",
            baseVoiceContext(vibrationSensorEnabled = false)
        )
        assertTrue(vibOn.understood)
        assertEquals(listOf(MotorAction.VIBRATION_SENSOR_ON), vibOn.actions)

        val alarmGetarOff = SmartOfflineVoiceEngine.interpret(
            "matikan alarm getar",
            baseVoiceContext(alarmNotificationEnabled = true)
        )
        assertTrue(alarmGetarOff.understood)
        assertEquals(listOf(VoiceAppAction.ALARM_NOTIF_OFF), alarmGetarOff.appActions)

        val hapticOff = SmartOfflineVoiceEngine.interpret(
            "matikan getar tombol",
            baseVoiceContext(hapticEnabled = true)
        )
        assertTrue(hapticOff.understood)
        assertEquals(listOf(VoiceAppAction.HAPTIC_OFF), hapticOff.appActions)

        val classicVibOff = SmartOfflineVoiceEngine.interpretClassic(
            spokenRaw = "matikan sensor getar",
            customStartPhrase = "hidupkan motor",
            customStopPhrase = "matikan motor",
            customStartReply = "ok",
            customStopReply = "ok"
        )
        assertNotNull(classicVibOff)
        assertEquals(MotorAction.VIBRATION_SENSOR_OFF, classicVibOff!!.first)

        val classicVibOn = SmartOfflineVoiceEngine.interpretClassic(
            spokenRaw = "aktifkan sensor getar",
            customStartPhrase = "hidupkan motor",
            customStopPhrase = "matikan motor",
            customStartReply = "ok",
            customStopReply = "ok"
        )
        assertNotNull(classicVibOn)
        assertEquals(MotorAction.VIBRATION_SENSOR_ON, classicVibOn!!.first)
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
    fun `MotorDiscoveryService offline backoff escalates smoothly from 6s to 60s`() {
        assertEquals(6_000L, MotorDiscoveryService.computeOfflineBackoffMs(0))
        assertEquals(6_000L, MotorDiscoveryService.computeOfflineBackoffMs(1))
        assertEquals(15_000L, MotorDiscoveryService.computeOfflineBackoffMs(2))
        assertEquals(30_000L, MotorDiscoveryService.computeOfflineBackoffMs(3))
        assertEquals(60_000L, MotorDiscoveryService.computeOfflineBackoffMs(4))
        assertEquals(60_000L, MotorDiscoveryService.computeOfflineBackoffMs(12))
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
    fun `SmartOfflineVoiceEngine Car mode interpretClassic and dynamic switch word boundaries behave safely`() {
        val carStart = SmartOfflineVoiceEngine.interpretClassic(
            spokenRaw = "hidupkan mobil",
            customStartPhrase = "hidupkan motor",
            customStopPhrase = "matikan motor",
            customStartReply = "",
            customStopReply = "",
            isCarMode = true
        )
        assertEquals(MotorAction.CAR_ENGINE_START, carStart?.first)

        val carLock = SmartOfflineVoiceEngine.interpretClassic(
            spokenRaw = "kunci pintu",
            customStartPhrase = "",
            customStopPhrase = "",
            customStartReply = "",
            customStopReply = "",
            isCarMode = true
        )
        assertEquals(MotorAction.CAR_LOCK, carLock?.first)

        val carRejectedSeat = SmartOfflineVoiceEngine.interpretClassic(
            spokenRaw = "buka jok",
            customStartPhrase = "",
            customStopPhrase = "",
            customStartReply = "",
            customStopReply = "",
            isCarMode = true
        )
        assertNull(carRejectedSeat)

        val ledSwitch = com.sarama.motor.network.DynamicFeatureItem(
            id = "led",
            label = "Lampu LED",
            type = com.sarama.motor.network.DynamicControlType.SWITCH,
            commandPath = "led/on",
            offCommandPath = "led/off"
        )
        val falseMatchCtx = baseVoiceContext().copy(customDynamicSwitches = listOf(ledSwitch))
        val nonMatch = SmartOfflineVoiceEngine.interpret("bed cover", falseMatchCtx)
        assertTrue(nonMatch.dynamicSwitchCommands.isEmpty())

        val realMatch = SmartOfflineVoiceEngine.interpret("nyalakan lampu led", falseMatchCtx)
        assertEquals(1, realMatch.dynamicSwitchCommands.size)
        assertTrue(realMatch.dynamicSwitchCommands.first().targetState)
    }

    @Test
    fun `VoiceStatusReporter alarm report covers both vibration sensor and physical key and WS fallback delay is safe`() {
        val alarmReport = SmartOfflineVoiceEngine.buildSmartLiveStatusReport(
            baseVoiceContext().copy(alarmVibrationAlert = "ALARM"),
            "cek status"
        )
        assertTrue(alarmReport.contains("sensor getar", ignoreCase = true))
        assertTrue(alarmReport.contains("kunci kontak fisik", ignoreCase = true))
        assertTrue(MotorWebSocketClient.LEGACY_AUTH_FALLBACK_DELAY_MS >= 500L)
    }

    @Test
    fun `SmartOfflineVoiceEngine Rule N ignores generic words like tutup keluar stop pakai mulai and accepts explicit power verbs`() {
        val ctxRunning = baseVoiceContext().copy(ignitionOn = true, engineStartedInCycle = true)
        val ctxStopped = baseVoiceContext().copy(ignitionOn = false, engineStartedInCycle = false)

        // Ambient/UI words must NEVER kill or start the motorcycle!
        for (unsafePhrase in listOf("tutup", "keluar", "stop", "berhenti", "lepas", "cabut")) {
            val res = SmartOfflineVoiceEngine.interpret(unsafePhrase, ctxRunning)
            assertFalse("Phrase '$unsafePhrase' must not kill engine", res.actions.contains(MotorAction.IGNITION_OFF))
        }
        for (unsafeStart in listOf("mulai", "pakai", "pasang", "pakai helm", "pasang jaket")) {
            val res = SmartOfflineVoiceEngine.interpret(unsafeStart, ctxStopped)
            assertFalse("Phrase '$unsafeStart' must not crank starter", res.actions.contains(MotorAction.DIRECT_START))
        }

        // Explicit short power verbs must still work cleanly
        val turnOff = SmartOfflineVoiceEngine.interpret("matikan", ctxRunning)
        assertTrue(turnOff.understood)
        assertEquals(listOf(MotorAction.IGNITION_OFF), turnOff.actions)

        val turnOn = SmartOfflineVoiceEngine.interpret("hidupkan", ctxStopped)
        assertTrue(turnOn.understood)
        assertEquals(listOf(MotorAction.DIRECT_START), turnOn.actions)
    }

    @Test
    fun `ParkingLocationHelper indoor fallback threshold and approximate locked result are well-defined`() {
        assertEquals(10f, com.sarama.motor.network.ParkingLocationHelper.TARGET_ACCURACY_METERS)
        assertEquals(40f, com.sarama.motor.network.ParkingLocationHelper.FALLBACK_ACCURACY_METERS)
        val approx = com.sarama.motor.network.ParkingCaptureResult.Locked(
            location = com.sarama.motor.network.CapturedLocation(-6.2, 106.8, 24f),
            isApproximate = true
        )
        assertTrue(approx.isApproximate)
        assertEquals(24f, approx.location.accuracyMeters)
    }

    @Test
    fun `MotorHttpClient disables HTTP and SSL redirects to prevent cleartext escape from private LAN`() {
        val shared = com.sarama.motor.network.MotorHttpClient.createDefaultSharedClient()
        assertFalse(shared.followRedirects)
        assertFalse(shared.followSslRedirects)
    }

    @Test
    fun `Car status alarm_rem brake pedal press does not trigger false alarm vibration unless alarm_rem_bunyi is true`() {
        val normalBrakeJson = """
            {"type":"status","wsAck":true,"vehicleType":"car","device":"Sarama_CarSmartKey","firmware":"2.6.18",
            "kontak":true,"ac":true,"mesin":true,"terkunci":true,"sein":false,"mode_aman":false,"silent":false,
            "proximity":false,"auto_lock_rem":true,"rf_aktif":true,"alarm_pintu":false,"alarm_rem":true,
            "alarm_rem_bunyi":false,"handbrake":true,"aux1On":true,"aux2On":false,"battV":14.12,"crankMinV":10.45,
            "tempC":38.5,"battLow":false,"battHigh":false,"ble":false,"sta_terhubung":true,"rssi":-58}
        """.trimIndent()
        val normalBits = com.sarama.motor.network.MotorHttpClient.parseModuleResponse(normalBrakeJson)
        assertNotNull(normalBits)
        assertTrue(normalBits!!.alarmBrake)
        assertFalse("Normal brake pedal press must NOT trigger alarm vibration", normalBits.triggerAlertVibration)
        assertTrue(normalBits.aux1On)
        assertFalse(normalBits.aux2On)
        assertTrue(normalBits.handbrakeOn)
        assertTrue(normalBits.engineRunning)
        assertTrue(normalBits.acOn)
        assertTrue(normalBits.doorsLocked)
        assertTrue(normalBits.autoLockRemOn)
        assertEquals("car", normalBits.vehicleType)

        val realAlarmJson = normalBrakeJson.replace("\"alarm_rem_bunyi\":false", "\"alarm_rem_bunyi\":true")
        val alarmBits = com.sarama.motor.network.MotorHttpClient.parseModuleResponse(realAlarmJson)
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
        val info = com.sarama.motor.network.MotorHttpClient.parseProvisioningInfo(setupJson)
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
            "seat":false,"alarm":true,"autoStart":true,"sleep":false,"silence":true,
            "remoteFisik":true,"vibrationSensor":true,"findMotor":true,"ota":true,
            "ble":true,"batteryAdc":true},"features":[]}
        """.trimIndent()
        val parsed = EspHandshakeParser.detectAndParseJson(hsJson)
        assertNotNull(parsed)
        assertEquals("2.6.18", parsed!!.firmwareVersion)
        assertTrue(parsed.handshakeDetected)
        assertTrue(parsed.capabilities.ble)
        assertTrue(parsed.capabilities.batteryAdc)
        assertFalse(parsed.capabilities.seat)
    }
}
