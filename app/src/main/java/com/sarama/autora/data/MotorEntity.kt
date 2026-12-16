package com.sarama.autora.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "motors")
data class MotorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val brandModel: String,
    val plateNumber: String,
    val category: String,
    val ipAddress: String = "192.168.4.1",
    val port: Int = 80,
    val serialNumber: String = "",
    val photoPath: String = "",
    val hasSeatActuator: Boolean = false,
    val isManualTransmission: Boolean = false,
    val hasAlarmModule: Boolean = false,
    val hasAutoStartModule: Boolean = true,
    val lastOilChangeDate: String = "",
    val lastOilChangeKm: Int = 0,
    val oilIntervalKm: Int = 2000,
    val serviceNotes: String = "",
    val isSelected: Boolean = false,
    val endpointIgnitionOn: String = "/kontak_on",
    val endpointIgnitionOff: String = "/kontak_off",
    val endpointStarter: String = "/starter",
    val endpointAlarm: String = "/alarm",
    val endpointSeat: String = "/jok",
    val endpointHazard: String = "/hazard",
    val lastHandshakeJson: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val nextOilChangeKm: Int
        get() = if (lastOilChangeKm > 0) lastOilChangeKm + oilIntervalKm.coerceAtLeast(500) else 0

    val hasServiceRecord: Boolean
        get() = lastOilChangeDate.isNotBlank() || lastOilChangeKm > 0 || serviceNotes.isNotBlank()
}
