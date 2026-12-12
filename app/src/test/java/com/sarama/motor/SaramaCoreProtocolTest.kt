package com.sarama.motor

import com.sarama.motor.data.LiveMotorButtonSnapshot
import com.sarama.motor.data.MotorAction
import com.sarama.motor.data.computeUpdatedLiveSnapshot
import com.sarama.motor.network.DynamicControlType
import com.sarama.motor.network.EspHandshakeParser
import com.sarama.motor.network.MotorCommandResult
import com.sarama.motor.network.MotorHttpClient
import com.sarama.motor.network.NetworkValidator
import com.sarama.motor.network.SimpleJsonParser
import com.sarama.motor.voice.OfflineMotorVoiceContext
import com.sarama.motor.voice.SmartOfflineVoiceEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaramaCoreProtocolTest {

    private fun sampleVoiceContext(
        ignitionOn: Boolean = false,
        lockModeAman: Boolean = false,
        engineStartedInCycle: Boolean = false
    ) = OfflineMotorVoiceContext(
        motorName = "Motor 1",
        isModuleConnected = true,
        ignitionOn = ignitionOn,
        lockModeAman = lockModeAman,
        autoStartEnabled = false,
        silenceMode = false,
        remoteFisikOn = true,
        customStartPhrase = "",
        customStopPhrase = "",
        customStartReply = "",
        customStopReply = "",
        engineStartedInCycle = engineStartedInCycle
    )

    @Test
    fun `MotorHttpClient parses 5-bit status response accurately`() {
        val html = "<html><head><title>10011</title></head><body><p>Kontak ON, Remote ON, Auto ON</p></body></html>"
        val status = MotorHttpClient.parseModuleResponse(html)

        assertNotNull(status)
        assertEquals("10011", status!!.rawTitle)
        assertTrue(status.ignitionOn)
        assertFalse(status.lockModeAman)
        assertTrue(status.remoteOn)
        assertTrue(status.autoStartOn)
        assertFalse(status.triggerAlertVibration)
        assertTrue(status.hasExtendedRemote)
    }

    @Test
    fun `MotorHttpClient parses tamper alert code 2 and 3-bit legacy status`() {
        val tamperHtml = "<html><head><title>2</title></head><body><p>Getaran terdeteksi!</p></body></html>"
        val tamperStatus = MotorHttpClient.parseModuleResponse(tamperHtml)
        assertNotNull(tamperStatus)
        assertTrue(tamperStatus!!.triggerAlertVibration)
        assertFalse(tamperStatus.ignitionOn)

        val legacyHtml = "<title>011</title><p>Mode Aman</p>"
        val legacyStatus = MotorHttpClient.parseModuleResponse(legacyHtml)
        assertNotNull(legacyStatus)
        assertFalse(legacyStatus!!.ignitionOn)
        assertTrue(legacyStatus.lockModeAman)
        assertFalse(legacyStatus.hasExtendedRemote)
    }

    @Test
    fun `EspHandshakeParser parses Sarama JSON handshake and filters duplicate built-in switches`() {
        val rawJson = """
            {
              "sarama_handshake": 1,
              "device": "Sarama SmartKey Pro",
              "board": "Wemos D1 Mini ESP8266",
              "fw": "3.2",
              "wsPort": 81,
              "capabilities": {
                "ignition": true,
                "starter": true,
                "seat": true,
                "autoStart": true,
                "sleep": true,
                "silence": true,
                "physicalRemote": true
              },
              "features": [
                {"id": "kontak", "label": "Kontak", "type": "switch", "cmd": "/s1on", "offCmd": "/s1off", "state": true},
                {"id": "hazard_led", "label": "Lampu Hazard", "type": "switch", "cmd": "/hazard_on", "offCmd": "/hazard_off", "state": false},
                {"id": "pwm_drl", "label": "Kecerahan DRL", "type": "slider", "cmd": "/drl", "param": "level", "min": 0, "max": 100, "step": 5, "value": 80, "unit": "%"},
                {"id": "volt_aki", "label": "Tegangan Aki", "type": "gauge", "min": 10.0, "max": 15.0, "step": 0.1, "value": 12.6, "unit": "V", "warn": 11.5}
              ]
            }
        """.trimIndent()

        val config = EspHandshakeParser.detectAndParse(rawJson)
        assertNotNull(config)
        assertEquals("Sarama SmartKey Pro", config!!.deviceName)
        assertEquals(81, config.wsPort)
        assertTrue(config.supportsIgnition)
        assertTrue(config.supportsDirectStart)
        assertTrue(config.supportsSeat)

        // Built-in "kontak" switch is filtered from extraCustomSwitches while custom "hazard_led" stays
        assertEquals(2, config.switches.size)
        assertEquals(1, config.extraCustomSwitches.size)
        assertEquals("hazard_led", config.extraCustomSwitches.first().id)
        assertEquals("hazard_on", config.extraCustomSwitches.first().resolveCommand(true))
        assertEquals("hazard_off", config.extraCustomSwitches.first().resolveCommand(false))

        assertEquals(1, config.sliders.size)
        assertEquals("80 %", config.sliders.first().formatValueDisplay())

        assertEquals(1, config.gauges.size)
        val gauge = config.gauges.first()
        assertEquals(DynamicControlType.GAUGE, gauge.type)
        assertEquals("12.6 V", gauge.formatValueDisplay())
        assertFalse(gauge.isWarningActive)
    }

    @Test
    fun `EspHandshakeParser extracts routes from pasted Arduino sketch code`() {
        val sketchCode = """
            void setup() {
              server.on("/s1on", handleIgnitionOn);
              server.on("/s1off", handleIgnitionOff);
              server.on("/s3on", handleStarter);
              server.on("/jok", handleSeat);
              server.on("/underglow_on", handleUnderglowOn);
            }
        """.trimIndent()

        val parsed = EspHandshakeParser.detectAndParse(sketchCode)
        assertNotNull(parsed)
        assertTrue(parsed!!.supportsIgnition)
        assertTrue(parsed.supportsStarter)
        assertTrue(parsed.supportsSeat)
        assertTrue(parsed.extraCustomSwitches.any { it.id.contains("underglow") })
    }

    @Test
    fun `SimpleJsonParser handles nested objects arrays booleans numbers and escapes`() {
        val parsed = SimpleJsonParser.parse("""{"ok":true,"count":3,"items":["a","b\nc"],"meta":{"rssi":-62.5}}""") as Map<*, *>
        assertEquals(true, parsed["ok"])
        assertEquals(3L, parsed["count"])
        val items = parsed["items"] as List<*>
        assertEquals("b\nc", items[1])
        val meta = parsed["meta"] as Map<*, *>
        assertEquals(-62.5, (meta["rssi"] as Number).toDouble(), 0.001)
    }

    @Test
    fun `SmartOfflineVoiceEngine interprets casual Indonesian commands negations and multi-step sequences`() {
        val ctx = sampleVoiceContext()

        val startDecision = SmartOfflineVoiceEngine.interpret("tolong nyalakan mesin motor sekarang", ctx)
        assertTrue(startDecision.understood)
        assertTrue(startDecision.actions.contains(MotorAction.DIRECT_START))

        val negated = SmartOfflineVoiceEngine.interpret("jangan matikan motor dulu", ctx)
        assertTrue(negated.understood)
        assertTrue(negated.actions.isEmpty())

        val multiStep = SmartOfflineVoiceEngine.interpret("mode normal lalu panaskan motor 7 menit", ctx)
        assertTrue(multiStep.understood)
        assertEquals(7, multiStep.warmUpMinutes)

        val question = SmartOfflineVoiceEngine.interpret("apakah kontak motor lagi nyala?", ctx.copy(ignitionOn = true))
        assertTrue(question.understood)
        assertTrue(question.actions.contains(MotorAction.STATUS))
        assertTrue(question.reply.contains("hidup", ignoreCase = true) || question.reply.contains("nyala", ignoreCase = true))

        assertEquals(true, SmartOfflineVoiceEngine.parseVoiceConfirmationResponse("iya lanjutkan"))
        assertEquals(false, SmartOfflineVoiceEngine.parseVoiceConfirmationResponse("tidak batal"))
    }

    @Test
    fun `NetworkValidator validates RFC1918 LAN IPs ports and masks serial numbers`() {
        assertTrue(NetworkValidator.isValidIpv4("192.168.43.100"))
        assertTrue(NetworkValidator.isPrivateLanIp("192.168.43.100"))
        assertTrue(NetworkValidator.isPrivateLanIp("10.0.0.15"))
        assertTrue(NetworkValidator.isPrivateLanIp("172.20.10.2"))
        assertFalse(NetworkValidator.isPrivateLanIp("8.8.8.8"))
        assertFalse(NetworkValidator.isValidIpv4("999.168.1.1"))

        assertTrue(NetworkValidator.isValidPort(80))
        assertTrue(NetworkValidator.isValidPort(8080))
        assertFalse(NetworkValidator.isValidPort(0))
        assertFalse(NetworkValidator.isValidPort(70000))

        assertEquals("SR***1", NetworkValidator.maskSerialNumber("SRM202601"))
    }

    @Test
    fun `computeUpdatedLiveSnapshot updates ignition lock and engineStartedInCycle coherently`() {
        val initial = LiveMotorButtonSnapshot()
        val parsedOn = MotorHttpClient.parseModuleResponse("<title>10110</title><p>OK</p>")
        val success = MotorCommandResult.Success(
            statusCode = 200,
            body = "OK",
            parsedStatus = parsedOn,
            latencyMs = 18L,
            url = "http://192.168.43.100:80/s1on",
            rawBody = "<title>10110</title><p>OK</p>",
            parsedHandshake = null
        )
        val afterStart = computeUpdatedLiveSnapshot(initial, MotorAction.DIRECT_START, success)
        assertTrue(afterStart.ignitionOn)
        assertFalse(afterStart.lockModeAman)
        assertTrue(afterStart.engineStartedInCycle)

        val parsedLock = MotorHttpClient.parseModuleResponse("<title>01010</title><p>Aman</p>")
        val offSuccess = success.copy(parsedStatus = parsedLock)
        val afterLock = computeUpdatedLiveSnapshot(afterStart, MotorAction.MODE_AMAN, offSuccess)
        assertFalse(afterLock.ignitionOn)
        assertTrue(afterLock.lockModeAman)
        assertFalse(afterLock.engineStartedInCycle)
    }

    @Test
    fun `HapticHelper uses short light vibration tick in app while beep is focused on module`() {
        assertEquals(65L, com.sarama.motor.network.HapticHelper.LIGHT_TICK_DURATION_MS)
        assertEquals(110L, com.sarama.motor.network.HapticHelper.FIRM_TICK_DURATION_MS)
        assertTrue(com.sarama.motor.network.HapticHelper.LIGHT_TICK_DURATION_MS < com.sarama.motor.network.HapticHelper.FIRM_TICK_DURATION_MS)
    }

    @Test
    fun `All MotorAction button transitions update LiveMotorButtonSnapshot on 1st execution without rollback`() {
        var snap = LiveMotorButtonSnapshot()

        fun dummySuccess(titleBits: String) = MotorCommandResult.Success(
            statusCode = 200,
            body = "OK",
            parsedStatus = MotorHttpClient.parseModuleResponse("<title>$titleBits</title><p>OK</p>"),
            latencyMs = 12L,
            url = "http://192.168.43.100:80/test",
            rawBody = "<title>$titleBits</title><p>OK</p>",
            parsedHandshake = null
        )

        // 1. Kontak ON (1st tap)
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.IGNITION_ON, dummySuccess("10110"))
        assertTrue(snap.ignitionOn)
        assertFalse(snap.lockModeAman)
        assertFalse(snap.engineStartedInCycle)

        // 2. Starter Press + Release (1st tap)
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.STARTER_PRESS, dummySuccess("10110"))
        assertTrue(snap.ignitionOn)
        assertTrue(snap.engineStartedInCycle)
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.STARTER_RELEASE, dummySuccess("10110"))
        assertTrue(snap.ignitionOn)
        assertTrue(snap.engineStartedInCycle)

        // 3. Kontak OFF
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.IGNITION_OFF, dummySuccess("00110"))
        assertFalse(snap.ignitionOn)
        assertFalse(snap.engineStartedInCycle)

        // 4. Mode Aman (1st tap) -> Mode Normal (1st tap)
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.MODE_AMAN, dummySuccess("01010"))
        assertTrue(snap.lockModeAman)
        assertFalse(snap.ignitionOn)

        snap = computeUpdatedLiveSnapshot(snap, MotorAction.MODE_NORMAL, dummySuccess("00110"))
        assertFalse(snap.lockModeAman)

        // 5. Direct Start (Langsung Hidup)
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.DIRECT_START, dummySuccess("10110"))
        assertTrue(snap.ignitionOn)
        assertFalse(snap.lockModeAman)
        assertTrue(snap.engineStartedInCycle)

        // 6. Remote Fisik OFF -> ON
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.REMOTE_OFF, dummySuccess("10100"))
        assertFalse(snap.remoteFisikOn)
        snap = computeUpdatedLiveSnapshot(snap, MotorAction.REMOTE_ON, dummySuccess("10110"))
        assertTrue(snap.remoteFisikOn)
    }

    @Test
    fun `Physical remote Button 1 LOCK and Button 2 UNLOCK status codes stay in sync`() {
        // Button 1 (LOCK / Mode Aman): kontak=0, modeAman=1, remote=1, autoStart=0 -> "01010"
        val lockBits = MotorHttpClient.parseModuleResponse("01010")
        assertNotNull(lockBits)
        assertFalse(lockBits!!.ignitionOn)
        assertTrue(lockBits.lockModeAman)
        assertTrue(lockBits.remoteOn)
        assertFalse(lockBits.triggerAlertVibration)

        // Button 2 (UNLOCK / Mode Normal): kontak=0, modeAman=0, remote=1, autoStart=0 -> "00010"
        val unlockBits = MotorHttpClient.parseModuleResponse("00010")
        assertNotNull(unlockBits)
        assertFalse(unlockBits!!.ignitionOn)
        assertFalse(unlockBits.lockModeAman)
        assertTrue(unlockBits.remoteOn)
        assertFalse(unlockBits.triggerAlertVibration)
    }

    @Test
    fun `IGNITION_ON and DIRECT_START unlock Mode Aman consistently in snapshot`() {
        val locked = LiveMotorButtonSnapshot(
            ignitionOn = false,
            lockModeAman = true,
            remoteFisikOn = true,
            engineStartedInCycle = false,
            updatedAtMs = 1_000L
        )
        val fallbackSuccess = MotorCommandResult.Success(
            statusCode = 200,
            body = "OK",
            parsedStatus = null,
            latencyMs = 15L,
            url = "http://192.168.43.100:80/s1on",
            rawBody = "OK"
        )

        val afterIgnition = computeUpdatedLiveSnapshot(locked, MotorAction.IGNITION_ON, fallbackSuccess)
        assertTrue(afterIgnition.ignitionOn)
        assertFalse(afterIgnition.lockModeAman)

        val afterDirectStart = computeUpdatedLiveSnapshot(locked, MotorAction.DIRECT_START, fallbackSuccess)
        assertTrue(afterDirectStart.ignitionOn)
        assertFalse(afterDirectStart.lockModeAman)
        assertTrue(afterDirectStart.engineStartedInCycle)
    }

    @Test
    fun `MotorWebSocketClient computeReconnectDelayMs bounds backoff safely`() {
        assertEquals(0L, com.sarama.motor.network.MotorWebSocketClient.computeReconnectDelayMs(0))
        assertEquals(1_000L, com.sarama.motor.network.MotorWebSocketClient.computeReconnectDelayMs(1, jitterRatio = 0.0))
        assertEquals(4_000L, com.sarama.motor.network.MotorWebSocketClient.computeReconnectDelayMs(3, jitterRatio = 0.0))
        assertEquals(30_000L, com.sarama.motor.network.MotorWebSocketClient.computeReconnectDelayMs(10, jitterRatio = 0.0))
    }

    @Test
    fun `computeUpdatedLiveSnapshot handles tamper alarm code 2 and rejected DIRECT_START safely`() {
        val initial = LiveMotorButtonSnapshot(
            ignitionOn = false,
            lockModeAman = true,
            remoteFisikOn = true,
            engineStartedInCycle = false
        )
        val alarmStatus = MotorHttpClient.parseModuleResponse("<title>2</title><p>Tamper</p>")
        val alarmSuccess = MotorCommandResult.Success(
            statusCode = 200,
            body = "2",
            parsedStatus = alarmStatus,
            latencyMs = 14L,
            url = "http://192.168.43.100:80/s1on",
            rawBody = "<title>2</title><p>Tamper</p>"
        )
        val afterAlarm = computeUpdatedLiveSnapshot(initial, MotorAction.IGNITION_ON, alarmSuccess)
        assertFalse(afterAlarm.ignitionOn)
        assertTrue(afterAlarm.lockModeAman)
        assertFalse(afterAlarm.engineStartedInCycle)

        val rejectedStatus = MotorHttpClient.parseModuleResponse("<title>01010</title><p>Terkunci</p>")
        val rejectedStart = MotorCommandResult.Success(
            statusCode = 200,
            body = "01010",
            parsedStatus = rejectedStatus,
            latencyMs = 15L,
            url = "http://192.168.43.100:80/langsung%20hidup",
            rawBody = "<title>01010</title><p>Terkunci</p>"
        )
        val afterRejected = computeUpdatedLiveSnapshot(initial, MotorAction.DIRECT_START, rejectedStart)
        assertFalse(afterRejected.ignitionOn)
        assertTrue(afterRejected.lockModeAman)
        assertFalse(afterRejected.engineStartedInCycle)
    }

    @Test
    fun `Auto Start RSSI calibration bounds and meter estimates stay consistent`() {
        val defaultDbm = com.sarama.motor.viewmodel.WifiMotorViewModel.DEFAULT_RSSI_THRESHOLD_DBM
        assertEquals(-65, defaultDbm)
        val defaultMeters = com.sarama.motor.viewmodel.WifiMotorViewModel.estimateMetersFromRssi(defaultDbm)
        assertTrue(defaultMeters in 2.5f..4.0f)
        assertEquals("~3,3 m", com.sarama.motor.viewmodel.WifiMotorViewModel.formatMeterEstimate(defaultMeters))
        assertTrue(com.sarama.motor.viewmodel.WifiMotorViewModel.describeRssiThreshold(defaultDbm).contains("~3,3 m"))

        // Stepping beyond min/max clamps safely so Auto-OFF stays above WiFi disconnect floor
        assertEquals(
            com.sarama.motor.viewmodel.WifiMotorViewModel.MIN_RSSI_THRESHOLD_DBM,
            com.sarama.motor.viewmodel.WifiMotorViewModel.stepRssiThreshold(-77, isIncrease = true)
        )
        assertEquals(
            com.sarama.motor.viewmodel.WifiMotorViewModel.MAX_RSSI_THRESHOLD_DBM,
            com.sarama.motor.viewmodel.WifiMotorViewModel.stepRssiThreshold(-47, isIncrease = false)
        )
    }

    @Test
    fun `MotorHttpClient parses Setup AP info JSON and provisioning action results safely`() {
        val infoJson = """
            {
              "ok": true,
              "device": "Sarama_SmartKey",
              "firmware": "5.3.0-sarama-ota",
              "setupMode": true,
              "provisioned": false,
              "serialHint": "SR***2",
              "deviceSerial": "SRM7A9C4E12",
              "requireSerial": true,
              "apSsid": "Sarama_Setup_9A1B",
              "apPassMode": "default",
              "apIp": "192.168.4.1"
            }
        """.trimIndent()
        val parsedInfo = MotorHttpClient.parseProvisioningInfo(infoJson)
        assertNotNull(parsedInfo)
        assertEquals("Sarama_SmartKey", parsedInfo!!.deviceName)
        assertTrue(parsedInfo.setupMode)
        assertFalse(parsedInfo.provisioned)
        assertEquals("SR***2", parsedInfo.serialHint)
        assertEquals("SRM7A9C4E12", parsedInfo.deviceSerial)
        assertEquals("Sarama_Setup_9A1B", parsedInfo.apSsid)
        assertEquals("default", parsedInfo.apPassMode)

        val successRes = MotorHttpClient.parseProvisionActionResult(
            """{"ok":true,"message":"Hotspot 'MyPhone' tersimpan!","mode":"STA"}""",
            200
        )
        assertTrue(successRes is com.sarama.motor.network.ProvisionResult.Success)
        assertEquals("STA", (successRes as com.sarama.motor.network.ProvisionResult.Success).targetMode)

        val wrongSerial = MotorHttpClient.parseProvisionActionResult("Akses ditolak", 404)
        assertTrue(wrongSerial is com.sarama.motor.network.ProvisionResult.Failure)
        assertEquals(404, (wrongSerial as com.sarama.motor.network.ProvisionResult.Failure).statusCode)

        val conflictLocked = MotorHttpClient.parseProvisionActionResult(
            """{"ok":false,"message":"Matikan Mode Aman terlebih dahulu."}""",
            409
        )
        assertTrue(conflictLocked is com.sarama.motor.network.ProvisionResult.Failure)
        assertTrue((conflictLocked as com.sarama.motor.network.ProvisionResult.Failure).message.contains("Mode Aman"))
    }

    @Test
    fun `MotorHttpClient enforces private LAN IPv4 and valid ESP8266 OTA header before network IO`() = runBlocking {
        val client = MotorHttpClient()

        val publicSetupInfo = client.fetchProvisioningInfo(ip = "8.8.8.8", port = 80)
        assertTrue(publicSetupInfo.isFailure)

        val publicProvision = client.provisionModuleWifi(
            ip = "1.1.1.1",
            port = 80,
            serialNumber = "SRM7A9C4E12",
            ssid = "HotspotSaya",
            password = "password123"
        )
        assertTrue(publicProvision is com.sarama.motor.network.ProvisionResult.Failure)

        val publicReset = client.resetModuleWifiToSetupAp(
            ip = "203.0.113.10",
            port = 80,
            serialNumber = "SRM7A9C4E12"
        )
        assertTrue(publicReset is com.sarama.motor.network.ProvisionResult.Failure)

        val invalidOta = client.uploadOtaFirmware(
            ip = "192.168.43.100",
            port = 80,
            serialNumber = "SRM7A9C4E12",
            firmwareBytes = "NOT_AN_ESP_BIN".toByteArray(),
            fileName = "fake.bin"
        )
        assertTrue(invalidOta is com.sarama.motor.network.OtaUploadResult.Failure)
        assertTrue((invalidOta as com.sarama.motor.network.OtaUploadResult.Failure).message.contains("tidak valid"))
    }

    @Test
    fun `SimpleJsonParser correctly parses smartClicks and smartProcessing from ESP status push`() {
        val payload = """
            {"type":"status","wsAck":true,"device":"Sarama SmartKey","code":"01010","alert":false,"kontak":false,"engineOn":false,"modeAman":true,"remot":true,"autoStart":false,"silent":false,"rssi":-58,"rssiThreshold":-75,"autoEvent":"none","autoEventSeq":0,"smartClicks":2,"smartProcessing":true,"ackId":"req_101"}
        """.trimIndent()
        val obj = SimpleJsonParser.parse(payload) as? Map<*, *>
        assertNotNull(obj)
        assertEquals("status", obj!!["type"])
        assertEquals("01010", obj["code"])
        assertEquals(2, (obj["smartClicks"] as? Number)?.toInt())
        assertEquals(true, obj["smartProcessing"] as? Boolean)
    }

    @Test
    fun `resolveConnectionToastTransition emits alerts on connect and disconnect while ignoring cold offline and motor switch`() {
        var nonce = 0L
        val next = { ++nonce }

        // Cold launch offline -> no toast
        val coldOffline = com.sarama.motor.viewmodel.resolveConnectionToastTransition(
            wasConnected = false,
            isNowConnected = false,
            isInitialEmission = true,
            suppressDisconnect = false,
            motorName = "NMAX 155",
            ipAddress = "192.168.43.100",
            nextNonce = next
        )
        assertEquals(null, coldOffline)

        // Connects -> suppressed (status indicator only, no connected popup toast)
        val connectedToast = com.sarama.motor.viewmodel.resolveConnectionToastTransition(
            wasConnected = false,
            isNowConnected = true,
            isInitialEmission = false,
            suppressDisconnect = false,
            motorName = "NMAX 155",
            ipAddress = "192.168.43.100",
            nextNonce = next
        )
        assertEquals(null, connectedToast)

        // Disconnects unexpectedly -> disconnected toast
        val disconnectedToast = com.sarama.motor.viewmodel.resolveConnectionToastTransition(
            wasConnected = true,
            isNowConnected = false,
            isInitialEmission = false,
            suppressDisconnect = false,
            motorName = "NMAX 155",
            ipAddress = "192.168.43.100",
            nextNonce = next
        )
        assertNotNull(disconnectedToast)
        assertFalse(disconnectedToast!!.isConnected)
        assertEquals(1L, disconnectedToast.nonce)

        // Intentional motor profile switch -> disconnect toast suppressed
        val suppressedDisconnect = com.sarama.motor.viewmodel.resolveConnectionToastTransition(
            wasConnected = true,
            isNowConnected = false,
            isInitialEmission = false,
            suppressDisconnect = true,
            motorName = "NMAX 155",
            ipAddress = "192.168.43.100",
            nextNonce = next
        )
        assertEquals(null, suppressedDisconnect)
    }

    @Test
    fun `UdpDiscoveryHelper parses valid ESP8266 discovery reply and rejects unsafe or foreign packets`() {
        val validReply = """{"ok":true,"device":"Sarama_SmartKey","host":"SaramaSmartKey","port":80,"wsPort":81,"setupMode":false}"""

        val host = com.sarama.motor.network.UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = validReply,
            senderIp = "10.145.22.84",
            latencyMs = 28L,
            ownIps = setOf("10.145.22.1"),
            lastConnectedIp = "10.145.22.84"
        )
        assertNotNull(host)
        assertEquals("10.145.22.84", host!!.ip)
        assertEquals(80, host.port)
        assertEquals(28L, host.latencyMs)
        assertTrue(host.isLastConnected)

        // Reject public IP
        val publicHost = com.sarama.motor.network.UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = validReply,
            senderIp = "8.8.8.8",
            latencyMs = 15L
        )
        assertEquals(null, publicHost)

        // Reject phone's own IP
        val ownHost = com.sarama.motor.network.UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = validReply,
            senderIp = "10.145.22.1",
            latencyMs = 10L,
            ownIps = setOf("10.145.22.1")
        )
        assertEquals(null, ownHost)

        // Reject unrelated LAN device
        val foreignHost = com.sarama.motor.network.UdpDiscoveryHelper.parseDiscoveryReply(
            rawPayload = """{"ok":true,"device":"Printer_XYZ","host":"printer","port":80}""",
            senderIp = "192.168.43.55",
            latencyMs = 20L
        )
        assertEquals(null, foreignHost)

        // Reject ok=false and malformed payload
        assertEquals(
            null,
            com.sarama.motor.network.UdpDiscoveryHelper.parseDiscoveryReply(
                rawPayload = """{"ok":false,"device":"Sarama_SmartKey","port":80}""",
                senderIp = "192.168.43.55",
                latencyMs = 20L
            )
        )
        assertEquals(
            null,
            com.sarama.motor.network.UdpDiscoveryHelper.parseDiscoveryReply(
                rawPayload = "NOT_JSON_PACKET",
                senderIp = "192.168.43.55",
                latencyMs = 20L
            )
        )
    }

    @Test
    fun `UdpDiscoveryHelper builds prioritized local subnet broadcast targets without leaking public ranges`() {
        val hotspotSnapshot = com.sarama.motor.network.LocalNetworkSnapshot(
            isWifiConnected = false,
            isHotspotActive = true,
            deviceIp = "10.145.22.1",
            ownIps = setOf("10.145.22.1"),
            subnetPrefix = "10.145.22",
            suggestedGatewayIp = "10.145.22.1",
            allLocalSubnets = listOf("10.145.22", "192.168.43", "8.8.8"),
            arpCandidateIps = emptyList()
        )
        val targets = com.sarama.motor.network.UdpDiscoveryHelper.buildSubnetBroadcastAddresses(
            snapshot = hotspotSnapshot,
            extraBroadcasts = listOf("192.168.43.255", "172.16.0.255", "1.1.1.255")
        )
        assertEquals(
            listOf("10.145.22.255", "192.168.43.255", "172.16.0.255", "255.255.255.255"),
            targets
        )

        val offlineSnapshot = com.sarama.motor.network.LocalNetworkSnapshot(
            isWifiConnected = false,
            isHotspotActive = false,
            deviceIp = null,
            ownIps = emptySet(),
            subnetPrefix = null,
            suggestedGatewayIp = null,
            allLocalSubnets = emptyList(),
            arpCandidateIps = emptyList()
        )
        assertTrue(
            com.sarama.motor.network.UdpDiscoveryHelper.buildSubnetBroadcastAddresses(offlineSnapshot).isEmpty()
        )
    }
}



