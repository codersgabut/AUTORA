package id.sarama.autora

import id.sarama.autora.data.PhoneIdentityKey
import id.sarama.autora.data.PhoneKeyManager
import id.sarama.autora.network.ModuleTelemetryParser
import id.sarama.autora.network.ProtocolAuthUtils
import id.sarama.autora.network.SimpleJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneKeyManagerTest {

    private fun hexToBytes(hex: String): ByteArray =
        ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }

    private fun bytesToHexUpper(bytes: ByteArray): String =
        bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) }

    @Test
    fun bindCommand_masksAndVerifiesMatchingFirmwareMath() {
        val serial = "BIKORA1234ABCD"
        val nonce = "0123456789abcdef0123456789abcdef"
        val identity = PhoneIdentityKey(
            phoneId = "A1B2C3D4",
            phoneKeyHex = "0102030405060708090A0B0C0D0E0F",
            enrolled = false,
            slot = 0
        )

        val cmd = PhoneKeyManager.buildBindCommand(
            slotMode = 1,
            key = identity,
            serial = serial,
            nonce = nonce
        )
        assertTrue(cmd.startsWith("bind:"))
        val arg = cmd.removePrefix("bind:")
        // Exact length expected by phone_keys.h: "1:<8>:<30>:<64>" = 106 chars
        assertEquals(106, arg.length)
        assertEquals('1', arg[0])
        assertEquals(':', arg[1])
        assertEquals(':', arg[10])
        assertEquals(':', arg[41])

        val idPart = arg.substring(2, 10)
        val maskedHex = arg.substring(11, 41)
        val proofHex = arg.substring(42, 106)

        // Verify proof matches firmware computation
        val expectedProof = ProtocolAuthUtils.computeHmacSha256HexUpperKey(
            serial,
            "bind:$nonce:1:$idPart:$maskedHex"
        )
        assertEquals(expectedProof, proofHex)

        // Unmask matches original 15-byte key
        val maskHex = ProtocolAuthUtils.computeHmacSha256HexUpperKey(serial, "bind:$nonce")
        val maskBytes = hexToBytes(maskHex)
        val maskedBytes = hexToBytes(maskedHex)
        val unmasked = ByteArray(15) { i -> (maskedBytes[i].toInt() xor maskBytes[i].toInt()).toByte() }
        assertEquals(identity.phoneKeyHex, bytesToHexUpper(unmasked))
    }

    @Test
    fun auth2AndHttpSignatures_rejectClonedPhoneWithSameSerial() {
        val serial = "CAR9988AABBCCDD"
        val nonce = "fedcba9876543210fedcba9876543210"
        val phone1 = PhoneIdentityKey("11223344", "AABBCCDDEEFF001122334455667788", enrolled = true, slot = 1)
        val clonedPhone2 = PhoneIdentityKey("11223344", "111122223333444455556666777788", enrolled = true, slot = 1)

        val ws1 = PhoneKeyManager.computeAuth2Command(phone1, serial, nonce)
        val ws2 = PhoneKeyManager.computeAuth2Command(clonedPhone2, serial, nonce)
        assertEquals(79, ws1.length) // "auth2:" (6) + 8 + 1 + 64
        assertNotEquals(ws1, ws2)

        val http1 = PhoneKeyManager.computeHttpAuth2Signature(phone1, serial, nonce, "kontak/on")
        val http2 = PhoneKeyManager.computeHttpAuth2Signature(clonedPhone2, serial, nonce, "kontak/on")
        assertEquals(64, http1.length)
        assertNotEquals(http1, http2)
    }

    @Test
    fun recordRoundTrip_encodesAndDecodesCleanly() {
        val orig = PhoneIdentityKey("DEADBEEF", "102030405060708090A0B0C0D0E0F0", enrolled = true, slot = 2)
        val encoded = PhoneKeyManager.encodeRecord(orig)
        val decoded = PhoneKeyManager.decodeRecord(encoded)
        assertEquals(orig, decoded)
        assertNull(PhoneKeyManager.decodeRecord("corrupt|data"))
    }

    @Test
    fun telemetryParser_parsesPhoneAccessAndDefaultsNullForOldFirmware() {
        val newJson = """{"type":"status","code":"01010","phoneLock":true,"phoneMask":3,"phonePairMode":2,"phonePairRemSec":45}"""
        val newObj = SimpleJsonParser.parse(newJson) as Map<*, *>
        val parsedNew = ModuleTelemetryParser.parseStatusPush(newObj, newJson, "192.168.43.10", 81)
        val pa = parsedNew.statusPush.phoneAccess
        assertNotNull(pa)
        pa!!
        assertTrue(pa.supportsPhoneLock)
        assertTrue(pa.phoneLock)
        assertTrue(pa.hasPrimary)
        assertTrue(pa.hasBackup)
        assertEquals(2, pa.pairedCount)
        assertEquals(2, pa.phonePairMode)
        assertEquals(45, pa.phonePairRemSec)

        val oldJson = """{"type":"status","code":"01010"}"""
        val oldObj = SimpleJsonParser.parse(oldJson) as Map<*, *>
        val parsedOld = ModuleTelemetryParser.parseStatusPush(oldObj, oldJson, "192.168.43.10", 81)
        assertNull(parsedOld.statusPush.phoneAccess)
        assertFalse(parsedOld.statusPush.phoneAccess?.supportsPhoneLock == true)
    }

    @Test
    fun selectChallengeReply_handlesAllModesAndRecoversDroppedPhoneBound() {
        val serial = "BIKORA9988AABB"
        val nonce = "0123456789abcdef0123456789abcdef"
        val enrolledPrimary = PhoneIdentityKey("A1B2C3D4", "0102030405060708090A0B0C0D0E0F", enrolled = true, slot = 1)
        val droppedBoundKey = PhoneIdentityKey("A1B2C3D4", "0102030405060708090A0B0C0D0E0F", enrolled = false, slot = 0)
        val freshNewPhone = PhoneIdentityKey("55667788", "F0E0D0C0B0A0908070605040302010", enrolled = false, slot = 0)

        // 1. Firmware lama tanpa field phoneLock -> auth:<hmac>
        val legacy = PhoneKeyManager.selectChallengeReply(
            hasPhoneLockField = false,
            phoneLock = false,
            phonePairMode = 0,
            serial = serial,
            nonce = nonce,
            existingKey = enrolledPrimary,
            getOrCreateKey = { freshNewPhone }
        )
        assertTrue(legacy.startsWith("auth:"))

        // 2. Modul belum terkunci -> bind:1
        val firstBind = PhoneKeyManager.selectChallengeReply(
            hasPhoneLockField = true,
            phoneLock = false,
            phonePairMode = 0,
            serial = serial,
            nonce = nonce,
            existingKey = null,
            getOrCreateKey = { freshNewPhone }
        )
        assertTrue(firstBind.startsWith("bind:1:"))

        // 3. Ponsel Utama terdaftar saat jendela ganti HP terbuka -> tetap auth2 (tidak menimpa diri)
        val primaryDuringWindow = PhoneKeyManager.selectChallengeReply(
            hasPhoneLockField = true,
            phoneLock = true,
            phonePairMode = 1,
            serial = serial,
            nonce = nonce,
            existingKey = enrolledPrimary,
            getOrCreateKey = { freshNewPhone }
        )
        assertTrue(primaryDuringWindow.startsWith("auth2:A1B2C3D4:"))

        // 4. Paket phone_bound hilang (enrolled=false, pairMode=0) -> tetap coba auth2
        val autoHeal = PhoneKeyManager.selectChallengeReply(
            hasPhoneLockField = true,
            phoneLock = true,
            phonePairMode = 0,
            serial = serial,
            nonce = nonce,
            existingKey = droppedBoundKey,
            getOrCreateKey = { freshNewPhone }
        )
        assertTrue(autoHeal.startsWith("auth2:A1B2C3D4:"))

        // 5. Ponsel baru saat jendela ganti utama (1) dan tambah cadangan (2)
        val bindReplace = PhoneKeyManager.selectChallengeReply(
            hasPhoneLockField = true,
            phoneLock = true,
            phonePairMode = 1,
            serial = serial,
            nonce = nonce,
            existingKey = null,
            getOrCreateKey = { freshNewPhone }
        )
        assertTrue(bindReplace.startsWith("bind:1:55667788:"))

        val bindBackup = PhoneKeyManager.selectChallengeReply(
            hasPhoneLockField = true,
            phoneLock = true,
            phonePairMode = 2,
            serial = serial,
            nonce = nonce,
            existingKey = null,
            getOrCreateKey = { freshNewPhone }
        )
        assertTrue(bindBackup.startsWith("bind:2:55667788:"))

        // 6. Ponsel tak dikenal saat jendela tutup -> auth: (akan ditolak PHONE_LOCKED oleh firmware)
        val unknownClosed = PhoneKeyManager.selectChallengeReply(
            hasPhoneLockField = true,
            phoneLock = true,
            phonePairMode = 0,
            serial = serial,
            nonce = nonce,
            existingKey = null,
            getOrCreateKey = { freshNewPhone }
        )
        assertTrue(unknownClosed.startsWith("auth:"))
    }

    @Test
    fun httpSignedHeaders_otaIncludesPhoneIdAndAuth2WhenLocked() {
        val serial = "BIKORA1234ABCD"
        val nonce = "0123456789abcdef0123456789abcdef"
        val otaPath = "ota/d41d8cd98f00b204e9800998ecf8427e"
        val phone = PhoneIdentityKey("CAFEBABE", "0102030405060708090A0B0C0D0E0F", enrolled = true, slot = 1)

        val (lockedNonce, lockedSig, lockedPhoneId) = id.sarama.autora.network.MotorHttpClient.buildSignedHttpHeaders(
            cleanSerial = serial,
            nonce = nonce,
            cmdPath = otaPath,
            phoneLock = true,
            boundKey = phone
        )
        assertEquals(nonce, lockedNonce)
        assertEquals("CAFEBABE", lockedPhoneId)
        assertEquals(
            PhoneKeyManager.computeHttpAuth2Signature(phone, serial, nonce, otaPath),
            lockedSig
        )

        val (unlockedNonce, unlockedSig, unlockedPhoneId) = id.sarama.autora.network.MotorHttpClient.buildSignedHttpHeaders(
            cleanSerial = serial,
            nonce = nonce,
            cmdPath = otaPath,
            phoneLock = false,
            boundKey = phone
        )
        assertEquals(nonce, unlockedNonce)
        assertNull(unlockedPhoneId)
        assertEquals(
            id.sarama.autora.network.MotorHttpClient.computeHttpHmacHex(serial, nonce, otaPath),
            unlockedSig
        )
        assertNotEquals(lockedSig, unlockedSig)
    }

    @Test
    fun selectChallengeReplyDetailed_returnsExpectedSigningKeyAndCommandSignature() {
        val serial = "BIKORA1234ABCD"
        val nonce = "0123456789ABCDEF0123456789ABCDEF"
        val boundKey = PhoneIdentityKey("A1B2C3D4", "0102030405060708090A0B0C0D0E0F", enrolled = true, slot = 1)
        val freshKey = PhoneIdentityKey("55667788", "F0E0D0C0B0A0908070605040302010", enrolled = false, slot = 0)

        val bindSel = PhoneKeyManager.selectChallengeReplyDetailed(
            hasPhoneLockField = true,
            phoneLock = false,
            phonePairMode = 0,
            serial = serial,
            nonce = nonce,
            existingKey = null,
            getOrCreateKey = { freshKey }
        )
        assertTrue(bindSel.replyCommand.startsWith("bind:1:55667788:"))
        assertEquals(freshKey.phoneKeyHex, bindSel.signingKey)
        assertFalse(bindSel.usedAuth2)

        val auth2Sel = PhoneKeyManager.selectChallengeReplyDetailed(
            hasPhoneLockField = true,
            phoneLock = true,
            phonePairMode = 0,
            serial = serial,
            nonce = nonce,
            existingKey = boundKey,
            getOrCreateKey = { freshKey }
        )
        assertTrue(auth2Sel.replyCommand.startsWith("auth2:A1B2C3D4:"))
        assertEquals(boundKey.phoneKeyHex, auth2Sel.signingKey)
        assertTrue(auth2Sel.usedAuth2)

        val legacySel = PhoneKeyManager.selectChallengeReplyDetailed(
            hasPhoneLockField = false,
            phoneLock = false,
            phonePairMode = 0,
            serial = serial,
            nonce = nonce,
            existingKey = boundKey,
            getOrCreateKey = { freshKey }
        )
        assertTrue(legacySel.replyCommand.startsWith("auth:"))
        assertEquals(serial, legacySel.signingKey)
        assertFalse(legacySel.usedAuth2)

        val skLower = id.sarama.autora.network.ProtocolAuthUtils.deriveSessionKey(boundKey.phoneKeyHex, nonce.lowercase())
        val skUpper = id.sarama.autora.network.ProtocolAuthUtils.deriveSessionKey(boundKey.phoneKeyHex, nonce.uppercase())
        assertEquals(30, skLower.length)
        assertEquals(skLower, skUpper)
        assertEquals(skLower.uppercase(), skLower)
        val signed = id.sarama.autora.network.ProtocolAuthUtils.signSessionCommand(skLower, 1L, "kontak/on|b1")
        assertTrue(signed.startsWith("sig:1:"))
        assertTrue(signed.endsWith(":kontak/on|b1"))
        val parts = signed.split(":", limit = 4)
        assertEquals(4, parts.size)
        assertEquals(32, parts[2].length)
    }
}
