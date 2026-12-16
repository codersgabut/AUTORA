package com.sarama.autora.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WifiMotorDao {
    @Query("SELECT * FROM motors ORDER BY isSelected DESC, createdAt ASC")
    fun observeMotors(): Flow<List<MotorEntity>>

    @Query("SELECT * FROM motors WHERE isSelected = 1 LIMIT 1")
    fun observeSelectedMotor(): Flow<MotorEntity?>

    @Query("SELECT * FROM motors WHERE isSelected = 1 LIMIT 1")
    suspend fun getSelectedMotorOnce(): MotorEntity?

    @Query("SELECT * FROM motors ORDER BY createdAt ASC LIMIT 1")
    suspend fun getFirstMotorOnce(): MotorEntity?

    @Query("SELECT * FROM motors ORDER BY createdAt ASC")
    suspend fun getAllMotorsOnce(): List<MotorEntity>

    @Query("SELECT COUNT(*) FROM motors")
    suspend fun getMotorCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMotor(motor: MotorEntity): Long

    @Update
    suspend fun updateMotor(motor: MotorEntity)

    @Query("DELETE FROM motors WHERE id = :motorId")
    suspend fun deleteMotorById(motorId: Long)

    @Query(
        "DELETE FROM motors WHERE name IN ('Motor 1', 'Motor 2', 'Motor 3') " +
            "AND brandModel IN ('Profil Utama', 'Profil Cadangan', 'Profil Touring') " +
            "AND plateNumber = '' AND serialNumber = '' AND photoPath = '' AND serviceNotes = ''"
    )
    suspend fun deleteLegacySeededPlaceholders(): Int

    @Query("UPDATE motors SET isSelected = 0")
    suspend fun clearSelection()

    @Query("UPDATE motors SET isSelected = 1 WHERE id = :motorId")
    suspend fun markSelected(motorId: Long)

    @Transaction
    suspend fun selectMotor(motorId: Long) {
        clearSelection()
        markSelected(motorId)
    }
}
