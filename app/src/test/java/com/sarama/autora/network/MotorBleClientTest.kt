package com.sarama.autora.network

import org.junit.Assert.assertEquals
import org.junit.Test

class MotorBleClientTest {

    @Test
    fun decodeBleCommand_replacesPercent20WithSpaces() {
        assertEquals("langsung hidup", MotorBleClient.decodeBleCommand("langsung%20hidup"))
        assertEquals("mesin hidup", MotorBleClient.decodeBleCommand("mesin%20hidup"))
        assertEquals("mode aman", MotorBleClient.decodeBleCommand("mode%20aman"))
        assertEquals("mode normal", MotorBleClient.decodeBleCommand("mode%20normal"))
        assertEquals("s1on", MotorBleClient.decodeBleCommand("s1on"))
        assertEquals("jok", MotorBleClient.decodeBleCommand(" jok "))
    }

    @Test
    fun computeHmacSha256HexUpperKey_normalizesSerialToUppercaseAndProduces64HexChars() {
        val lower = MotorBleClient.computeHmacSha256HexUpperKey("bikora1234", "0123456789abcdef")
        val upper = MotorBleClient.computeHmacSha256HexUpperKey("BIKORA1234", "0123456789abcdef")
        assertEquals(64, upper.length)
        assertEquals(upper, lower)
    }
}
