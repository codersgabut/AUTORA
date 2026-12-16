package com.sarama.autora

import com.sarama.autora.data.LocalCryptoHelper
import com.sarama.autora.network.MotorHttpClient
import com.sarama.autora.network.MotorWebSocketClient
import com.sarama.autora.network.WsModuleEvent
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
    fun `MenuLayoutStyle supports Classic plus 3 new layouts and maps 4-tab vs 5-tab destinations`() {
        assertEquals(4, com.sarama.autora.data.MenuLayoutStyle.entries.size)
        assertEquals(com.sarama.autora.data.MenuLayoutStyle.CLASSIC, com.sarama.autora.data.MenuLayoutStyle.fromStored(null))
        assertEquals(com.sarama.autora.data.MenuLayoutStyle.CLASSIC, com.sarama.autora.data.MenuLayoutStyle.fromStored("UNKNOWN"))
        assertEquals(com.sarama.autora.data.MenuLayoutStyle.MODERN_COMPACT, com.sarama.autora.data.MenuLayoutStyle.fromStored("MODERN_COMPACT"))
        assertEquals(com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD, com.sarama.autora.data.MenuLayoutStyle.fromStored("SPORT_HUD"))
        assertEquals(com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN, com.sarama.autora.data.MenuLayoutStyle.fromStored("MINIMAL_ZEN"))

        assertEquals(5, com.sarama.autora.ui.navigation.destinationsForMenuLayout(com.sarama.autora.data.MenuLayoutStyle.CLASSIC).size)
        assertEquals(4, com.sarama.autora.ui.navigation.destinationsForMenuLayout(com.sarama.autora.data.MenuLayoutStyle.MODERN_COMPACT).size)
        assertEquals(4, com.sarama.autora.ui.navigation.destinationsForMenuLayout(com.sarama.autora.data.MenuLayoutStyle.SPORT_HUD).size)
        assertEquals(4, com.sarama.autora.ui.navigation.destinationsForMenuLayout(com.sarama.autora.data.MenuLayoutStyle.MINIMAL_ZEN).size)
    }
}
