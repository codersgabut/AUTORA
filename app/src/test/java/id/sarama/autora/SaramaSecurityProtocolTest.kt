package id.sarama.autora

import id.sarama.autora.data.LocalCryptoHelper
import id.sarama.autora.network.MotorHttpClient
import id.sarama.autora.network.MotorWebSocketClient
import id.sarama.autora.network.WsModuleEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaramaSecurityProtocolTest {

    @Test
    fun `LocalCryptoHelper hashes PIN and Pattern with unique salts and verifies accurately`() {
        val hash1 = LocalCryptoHelper.hashPinIfNeeded("1357")
        val hash2 = LocalCryptoHelper.hashPinIfNeeded("1357")

        assertTrue(LocalCryptoHelper.isHashedSecret(hash1))
        assertTrue(LocalCryptoHelper.isHashedSecret(hash2))
        assertNotEquals("Salted hashes must not be identical", hash1, hash2)
        assertTrue(LocalCryptoHelper.isValidStoredPin(hash1))
        assertTrue(LocalCryptoHelper.verifySecret("1357", hash1))
        assertTrue(LocalCryptoHelper.verifySecret("1357", hash2))
        assertFalse(LocalCryptoHelper.verifySecret("1358", hash1))
        // Idempotent when already hashed
        assertEquals(hash1, LocalCryptoHelper.hashPinIfNeeded(hash1))

        val patHash = LocalCryptoHelper.hashPatternIfNeeded("0-1-2-5-8")
        assertTrue(LocalCryptoHelper.isHashedSecret(patHash))
        assertTrue(LocalCryptoHelper.isValidStoredPattern(patHash))
        assertTrue(LocalCryptoHelper.verifySecret("0-1-2-5-8", patHash))
        assertFalse(LocalCryptoHelper.verifySecret("0-1-2-5-7", patHash))
        assertEquals(patHash, LocalCryptoHelper.hashPatternIfNeeded(patHash))
    }

    @Test
    fun `LocalCryptoHelper preserves legacy plaintext verification and safe at-rest fallback`() {
        assertTrue(LocalCryptoHelper.isValidStoredPin("4321"))
        assertTrue(LocalCryptoHelper.verifySecret("4321", "4321"))
        assertFalse(LocalCryptoHelper.verifySecret("0000", "4321"))

        assertTrue(LocalCryptoHelper.isValidStoredPattern("0-3-6-7"))
        assertTrue(LocalCryptoHelper.verifySecret("0-3-6-7", "0-3-6-7"))
        assertFalse(LocalCryptoHelper.verifySecret("0-3-6-8", "0-3-6-7"))

        // Plaintext serial/template safely round-trips even on pure JVM without AndroidKeyStore
        val encrypted = LocalCryptoHelper.encryptAtRest("SRM7A9C4E12")
        assertEquals("SRM7A9C4E12", LocalCryptoHelper.decryptAtRest(encrypted))
        assertEquals("", LocalCryptoHelper.encryptAtRest(""))
        assertEquals("", LocalCryptoHelper.decryptAtRest(""))
    }

    @Test
    fun `MotorHttpClient computeMd5Hex matches RFC 1321 test vectors`() {
        assertEquals("d41d8cd98f00b204e9800998ecf8427e", MotorHttpClient.computeMd5Hex(ByteArray(0)))
        assertEquals("900150983cd24fb0d6963f7d28e17f72", MotorHttpClient.computeMd5Hex("abc".toByteArray()))
        val sampleBin = byteArrayOf(0xE9.toByte(), 0x01, 0x02, 0x03)
        assertEquals(32, MotorHttpClient.computeMd5Hex(sampleBin).length)
    }

    @Test
    fun `MotorWebSocketClient HMAC-SHA256 challenge auth verifies without sending plaintext serial`() = runBlocking {
        // Known HMAC-SHA256 vector (uppercase key normalization matches firmware)
        val hmacUpper = MotorWebSocketClient.computeHmacSha256Hex("SRM7A9C4E12", "0123456789abcdef0123456789abcdef")
        val hmacLower = MotorWebSocketClient.computeHmacSha256Hex("srm7a9c4e12", "0123456789abcdef0123456789abcdef")
        assertEquals(64, hmacUpper.length)
        assertEquals(hmacUpper, hmacLower)

        val sentFrames = mutableListOf<String>()
        lateinit var capturedListener: WebSocketListener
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
            val connectedDeferred = kotlinx.coroutines.CompletableDeferred<WsModuleEvent.Connected>()
            val collector = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                val ev = wsClient.events.first { it is WsModuleEvent.Connected } as WsModuleEvent.Connected
                connectedDeferred.complete(ev)
            }

            wsClient.connect(ip = "192.168.43.100", wsPort = 81, serialNumber = "SRM7A9C4E12")
            val dummyResponse = Response.Builder()
                .request(fakeSocket.request())
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .code(101)
                .message("Switching Protocols")
                .build()
            capturedListener.onOpen(fakeSocket, dummyResponse)

            // Firmware v5.4 pushes a random challenge nonce immediately upon WS connect
            val nonce = "0123456789abcdef0123456789abcdef"
            capturedListener.onMessage(
                fakeSocket,
                """{"type":"challenge","alg":"hmac-sha256","nonce":"$nonce"}"""
            )

            assertEquals(1, sentFrames.size)
            assertEquals("auth:$hmacUpper", sentFrames.first())
            assertFalse(sentFrames.first().contains("SRM7A9C4E12"))

            // Firmware verifies HMAC and replies with status push
            capturedListener.onMessage(
                fakeSocket,
                """{"type":"status","wsAck":true,"device":"Sarama_SmartKey","code":"00010","alert":false,"kontak":false,"engineOn":false,"modeAman":false,"remot":true,"autoStart":false,"silent":false,"rssi":-55,"rssiThreshold":-65}"""
            )

            val connected = withTimeout(2_000L) { connectedDeferred.await() }
            assertEquals("192.168.43.100", connected.ip)
            collector.cancel()

            // Subsequent commands must NOT include plaintext serial prefix
            val cmdJob = launch {
                wsClient.sendCommandAndAwaitStatus(
                    ip = "192.168.43.100",
                    wsPort = 81,
                    serialNumber = "SRM7A9C4E12",
                    encodedCommand = "s1on",
                    timeoutMs = 1_500L
                )
            }
            // Wait briefly for command frame to be sent
            var waits = 0
            while (sentFrames.size < 2 && waits++ < 50) {
                kotlinx.coroutines.delay(10L)
            }
            assertEquals(2, sentFrames.size)
            assertEquals("s1on|1", sentFrames[1])
            assertFalse(sentFrames[1].contains("SRM7A9C4E12"))

            capturedListener.onMessage(
                fakeSocket,
                """{"type":"status","wsAck":true,"device":"Sarama_SmartKey","code":"10010","ackId":"1"}"""
            )
            cmdJob.join()
            wsClient.disconnect()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun `MotorWebSocketClient signs per-command frames with monotonic seq when cmdSig is advertised`() = runBlocking {
        val sentFrames = mutableListOf<String>()
        lateinit var capturedListener: WebSocketListener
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
            val connectedDeferred = kotlinx.coroutines.CompletableDeferred<WsModuleEvent.Connected>()
            val collector = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                val ev = wsClient.events.first { it is WsModuleEvent.Connected } as WsModuleEvent.Connected
                connectedDeferred.complete(ev)
            }

            val serial = "SRM7A9C4E12"
            val nonce = "0123456789abcdef0123456789abcdef"
            wsClient.connect(ip = "192.168.43.100", wsPort = 81, serialNumber = serial)
            val dummyResponse = Response.Builder()
                .request(fakeSocket.request())
                .protocol(okhttp3.Protocol.HTTP_1_1)
                .code(101)
                .message("Switching Protocols")
                .build()
            capturedListener.onOpen(fakeSocket, dummyResponse)
            capturedListener.onMessage(
                fakeSocket,
                """{"type":"challenge","alg":"hmac-sha256","nonce":"$nonce","cmdSig":true}"""
            )
            capturedListener.onMessage(
                fakeSocket,
                """{"type":"status","wsAck":true,"device":"Sarama_SmartKey","code":"00010","alert":false,"kontak":false,"engineOn":false,"modeAman":false,"remot":true,"autoStart":false,"silent":false,"rssi":-55,"rssiThreshold":-65}"""
            )
            withTimeout(2_000L) { connectedDeferred.await() }
            collector.cancel()

            val expectedSessionKey = id.sarama.autora.network.ProtocolAuthUtils.deriveSessionKey(serial, nonce)
            assertEquals(30, expectedSessionKey.length)
            val expectedFrame1 = id.sarama.autora.network.ProtocolAuthUtils.signSessionCommand(expectedSessionKey, 1L, "s1on|1")
            val expectedFrame2 = id.sarama.autora.network.ProtocolAuthUtils.signSessionCommand(expectedSessionKey, 2L, "s1off|2")

            val cmdJob1 = launch {
                wsClient.sendCommandAndAwaitStatus(
                    ip = "192.168.43.100",
                    wsPort = 81,
                    serialNumber = serial,
                    encodedCommand = "s1on",
                    timeoutMs = 1_500L
                )
            }
            var waits = 0
            while (sentFrames.size < 2 && waits++ < 50) kotlinx.coroutines.delay(10L)
            assertEquals(expectedFrame1, sentFrames[1])
            assertFalse(sentFrames[1].contains(serial))
            capturedListener.onMessage(fakeSocket, """{"type":"status","wsAck":true,"device":"Sarama_SmartKey","code":"10010","ackId":"1"}""")
            cmdJob1.join()

            val cmdJob2 = launch {
                wsClient.sendCommandAndAwaitStatus(
                    ip = "192.168.43.100",
                    wsPort = 81,
                    serialNumber = serial,
                    encodedCommand = "s1off",
                    timeoutMs = 1_500L
                )
            }
            waits = 0
            while (sentFrames.size < 3 && waits++ < 50) kotlinx.coroutines.delay(10L)
            assertEquals(expectedFrame2, sentFrames[2])
            assertFalse(sentFrames[2].contains(serial))
            capturedListener.onMessage(fakeSocket, """{"type":"status","wsAck":true,"device":"Sarama_SmartKey","code":"00010","ackId":"2"}""")
            cmdJob2.join()

            wsClient.disconnect()
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun `navigation shows the same five tabs and switches garage icon by vehicle`() {
        val motor = id.sarama.autora.ui.navigation.destinationsFor(isCarMode = false)
        val car = id.sarama.autora.ui.navigation.destinationsFor(isCarMode = true)
        assertEquals(listOf("Kokpit", "Garasi", "Jaringan", "Setelan", "Panduan"), motor.map { it.label })
        assertEquals(listOf("Kokpit", "Garasi", "Jaringan", "Setelan", "Panduan"), car.map { it.label })
        assertEquals(motor.map { it.route }, car.map { it.route })
        assertTrue(motor[1].selectedIcon != car[1].selectedIcon)
    }

    @Test
    fun `rfAllowNoPhone defaults to false and parses across HTTP and WS telemetry`() {
        assertFalse(id.sarama.autora.data.AppSettings().rfAllowNoPhone)
        assertEquals("fitur/rf_tanpa_hp/on", id.sarama.autora.data.MotorAction.RF_ALLOW_NO_PHONE_ON.encodedCommand)
        assertEquals("fitur/rf_tanpa_hp/off", id.sarama.autora.data.MotorAction.RF_ALLOW_NO_PHONE_OFF.encodedCommand)
        assertFalse(id.sarama.autora.data.MotorAction.RF_ALLOW_NO_PHONE_ON.isCarOnlyAction)
        assertFalse(id.sarama.autora.data.MotorAction.RF_ALLOW_NO_PHONE_ON.isMotorOnlyAction)
        assertFalse(id.sarama.autora.data.MotorAction.RF_ALLOW_NO_PHONE_OFF.isCarOnlyAction)
        assertFalse(id.sarama.autora.data.MotorAction.RF_ALLOW_NO_PHONE_OFF.isMotorOnlyAction)

        val omittedJson = """{"type":"status","vehicleType":"motor","kontak":false,"modeAman":true}"""
        assertFalse(MotorHttpClient.parseModuleResponse(omittedJson)?.rfAllowNoPhone ?: true)

        val enabledMotorJson = """{"type":"status","vehicleType":"motor","kontak":false,"modeAman":true,"rfAllowNoPhone":true}"""
        assertTrue(MotorHttpClient.parseModuleResponse(enabledMotorJson)?.rfAllowNoPhone == true)

        val enabledCarJson = """{"type":"status","vehicleType":"car","terkunci":true,"rf_aktif":true,"rfAllowNoPhone":false}"""
        assertFalse(MotorHttpClient.parseModuleResponse(enabledCarJson)?.rfAllowNoPhone ?: true)

        val wsEnabled = id.sarama.autora.network.ModuleTelemetryParser.parseStatusPush(
            jsonObj = mapOf("type" to "status", "code" to "01010", "rfAllowNoPhone" to true),
            rawPayload = enabledMotorJson,
            ip = "192.168.43.100",
            wsPort = 81
        )
        assertEquals(true, wsEnabled.statusPush.rfAllowNoPhone)

        val wsOmitted = id.sarama.autora.network.ModuleTelemetryParser.parseStatusPush(
            jsonObj = mapOf("type" to "status", "code" to "01010"),
            rawPayload = omittedJson,
            ip = "192.168.43.100",
            wsPort = 81
        )
        assertEquals(null, wsOmitted.statusPush.rfAllowNoPhone)

        val wsSnakeCase = id.sarama.autora.network.ModuleTelemetryParser.parseStatusPush(
            jsonObj = mapOf("type" to "status", "code" to "01010", "rf_tanpa_hp" to true),
            rawPayload = """{"type":"status","kontak":false,"rf_tanpa_hp":true}""",
            ip = "192.168.43.100",
            wsPort = 81
        )
        assertEquals(true, wsSnakeCase.statusPush.rfAllowNoPhone)

        assertEquals(null, MotorHttpClient.parseRfAllowNoPhoneFromRawJson(omittedJson))
        assertEquals(null, MotorHttpClient.parseRfAllowNoPhoneFromRawJson("<html><title>01010</title></html>"))
        assertEquals(true, MotorHttpClient.parseRfAllowNoPhoneFromRawJson(enabledMotorJson))
        assertEquals(false, MotorHttpClient.parseRfAllowNoPhoneFromRawJson(enabledCarJson))
        assertEquals(true, MotorHttpClient.parseRfAllowNoPhoneFromRawJson("""{"type":"status","rf_tanpa_hp":true}"""))
    }

    @Test
    fun `firmwareCapabilities strictly isolates ESP8266 motor, ESP32-C3 motor, and ESP32-C3 car`() {
        val esp8266 = id.sarama.autora.viewmodel.FirmwareCapabilities.forVariant(
            variant = id.sarama.autora.network.FirmwareHardwareVariant.ESP8266_MOTOR,
            isCarMode = false
        )
        assertEquals("Autora Motor", esp8266.badgeLabel)
        assertFalse(esp8266.hasBatteryAdc)
        assertFalse(esp8266.hasTempSensor)
        assertTrue(esp8266.hasLastAlarmReason)
        assertFalse(esp8266.hasRfNoPhone)
        assertFalse(esp8266.hasBle)
        assertFalse(esp8266.hasHandbrakeSensor)

        val motorC3 = id.sarama.autora.viewmodel.FirmwareCapabilities.forVariant(
            variant = id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_MOTOR,
            isCarMode = false
        )
        assertEquals("Autora Pro Motor", motorC3.badgeLabel)
        assertTrue(motorC3.hasBatteryAdc)
        assertTrue(motorC3.hasTempSensor)
        assertTrue(motorC3.hasLastAlarmReason)
        assertTrue(motorC3.hasRfNoPhone)
        assertTrue(motorC3.hasBle)
        assertFalse(motorC3.hasHandbrakeSensor)

        val carC3 = id.sarama.autora.viewmodel.FirmwareCapabilities.forVariant(
            variant = id.sarama.autora.network.FirmwareHardwareVariant.ESP32C3_CAR,
            isCarMode = true
        )
        assertEquals("Autora Pro Mobil", carC3.badgeLabel)
        assertTrue(carC3.hasBatteryAdc)
        assertTrue(carC3.hasTempSensor)
        assertTrue(carC3.hasLastAlarmReason)
        assertTrue(carC3.hasRfNoPhone)
        assertTrue(carC3.hasBle)
        assertTrue(carC3.hasHandbrakeSensor)
    }

    @Test
    fun `ESP8266 motor shows phone requirement only when firmware reports temporary access`() {
        val lama = id.sarama.autora.viewmodel.WifiMotorUiState(isModuleConnected = true)
        assertFalse(lama.firmwareCapabilities.hasRfNoPhone)
        val baru = lama.copy(lending = id.sarama.autora.network.LendingStatus(supportsPasses = true))
        assertTrue(baru.firmwareCapabilities.hasRfNoPhone)
        assertFalse(baru.firmwareCapabilities.hasBle)
    }

    @Test
    fun `DeviceCapabilities resolves explicit targets, fallbacks, and caches per device`() {
        id.sarama.autora.data.DeviceCapabilityCache.clear()

        val explicitCar = id.sarama.autora.data.DeviceCapabilities.resolve(
            explicitTarget = "esp32c3_car",
            firmwareVersion = "3.0.14"
        )
        assertEquals(id.sarama.autora.data.HardwareTarget.ESP32C3_CAR, explicitCar.target)
        assertTrue(explicitCar.hasHandbrakeSensor)

        val fallbackMotorC3 = id.sarama.autora.data.DeviceCapabilities.resolve(
            deviceNameOrSsid = "Bikora_12AB",
            hasLiveBle = true,
            firmwareVersion = "3.0.20"
        )
        assertEquals(id.sarama.autora.data.HardwareTarget.ESP32C3_MOTOR, fallbackMotorC3.target)
        assertTrue(fallbackMotorC3.hasBle)

        val fallbackEsp8266 = id.sarama.autora.data.DeviceCapabilities.resolve(
            board = "Wemos D1 Mini",
            firmwareVersion = "3.0.18"
        )
        assertEquals(id.sarama.autora.data.HardwareTarget.ESP8266_MOTOR, fallbackEsp8266.target)
        assertFalse(fallbackEsp8266.hasBle)

        id.sarama.autora.data.DeviceCapabilityCache.put("SER123", fallbackEsp8266)
        assertEquals(
            id.sarama.autora.data.HardwareTarget.ESP8266_MOTOR,
            id.sarama.autora.data.DeviceCapabilityCache.get("ser123")?.target
        )
        id.sarama.autora.data.DeviceCapabilityCache.clear()
    }

    @Test
    fun `EspHandshakeProtocol parses explicit target and pcb while keeping legacy fallback`() {
        val v4Handshake = """{"signal":"handshake","device":"Sarama_SmartKey_C3","target":"esp32c3_motor","pcb":"V4.0_X1","mcu":"ESP32-C3","vehicleType":"motor","board":"ESP32-C3 SuperMini","firmware":"3.0.20","ble":true,"capabilities":{"ignition":true,"starter":true,"hazard":true,"ble":true,"batteryAdc":true}}"""
        val parsed = id.sarama.autora.network.EspHandshakeParser.detectAndParseJson(v4Handshake)
        assertEquals("esp32c3_motor", parsed?.target)
        assertEquals("V4.0_X1", parsed?.pcb)
        assertEquals(true, parsed?.capabilities?.hazard)

        val legacyHandshake = """{"signal":"handshake","device":"Sarama_SmartKey","vehicleType":"motor","board":"Wemos D1 Mini","firmware":"3.0.18","capabilities":{"ignition":true,"starter":true,"seat":true}}"""
        val legacyParsed = id.sarama.autora.network.EspHandshakeParser.detectAndParseJson(legacyHandshake)
        assertEquals("", legacyParsed?.target)
        assertEquals("", legacyParsed?.pcb)
        val resolvedLegacy = id.sarama.autora.data.DeviceCapabilities.resolve(
            explicitTarget = legacyParsed?.target,
            board = legacyParsed?.board,
            deviceNameOrSsid = legacyParsed?.deviceName,
            detectedVehicleType = "motor"
        )
        assertEquals(id.sarama.autora.data.HardwareTarget.ESP8266_MOTOR, resolvedLegacy.target)
    }
}
