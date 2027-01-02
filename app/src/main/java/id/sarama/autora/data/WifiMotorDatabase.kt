package id.sarama.autora.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MotorEntity::class],
    version = 9,
    exportSchema = true
)
abstract class WifiMotorDatabase : RoomDatabase() {
    abstract fun wifiMotorDao(): WifiMotorDao

    companion object {
        @Volatile
        private var INSTANCE: WifiMotorDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE motors ADD COLUMN serialNumber TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE motors ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE motors ADD COLUMN hasSeatActuator INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE motors ADD COLUMN hasAlarmModule INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE motors ADD COLUMN hasAutoStartModule INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE motors ADD COLUMN lastOilChangeDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE motors ADD COLUMN lastOilChangeKm INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE motors ADD COLUMN oilIntervalKm INTEGER NOT NULL DEFAULT 2000")
                db.execSQL("ALTER TABLE motors ADD COLUMN serviceNotes TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE motors ADD COLUMN lastHandshakeJson TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS command_logs")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE motors ADD COLUMN isManualTransmission INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS motors_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        brandModel TEXT NOT NULL,
                        plateNumber TEXT NOT NULL,
                        category TEXT NOT NULL,
                        ipAddress TEXT NOT NULL,
                        port INTEGER NOT NULL,
                        serialNumber TEXT NOT NULL,
                        photoPath TEXT NOT NULL,
                        isManualTransmission INTEGER NOT NULL,
                        hasAlarmModule INTEGER NOT NULL,
                        hasAutoStartModule INTEGER NOT NULL,
                        lastOilChangeDate TEXT NOT NULL,
                        lastOilChangeKm INTEGER NOT NULL,
                        oilIntervalKm INTEGER NOT NULL,
                        serviceNotes TEXT NOT NULL,
                        isSelected INTEGER NOT NULL,
                        endpointIgnitionOn TEXT NOT NULL,
                        endpointIgnitionOff TEXT NOT NULL,
                        endpointStarter TEXT NOT NULL,
                        endpointAlarm TEXT NOT NULL,
                        endpointHazard TEXT NOT NULL,
                        lastHandshakeJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO motors_new (
                        id, name, brandModel, plateNumber, category, ipAddress, port,
                        serialNumber, photoPath, isManualTransmission, hasAlarmModule,
                        hasAutoStartModule, lastOilChangeDate, lastOilChangeKm,
                        oilIntervalKm, serviceNotes, isSelected, endpointIgnitionOn,
                        endpointIgnitionOff, endpointStarter, endpointAlarm,
                        endpointHazard, lastHandshakeJson, createdAt
                    )
                    SELECT
                        id, name, brandModel, plateNumber, category, ipAddress, port,
                        serialNumber, photoPath, isManualTransmission, hasAlarmModule,
                        hasAutoStartModule, lastOilChangeDate, lastOilChangeKm,
                        oilIntervalKm, serviceNotes, isSelected, endpointIgnitionOn,
                        endpointIgnitionOff, endpointStarter, endpointAlarm,
                        endpointHazard, lastHandshakeJson, createdAt
                    FROM motors
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE motors")
                db.execSQL("ALTER TABLE motors_new RENAME TO motors")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE motors ADD COLUMN oilIntervalMonths INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE motors ADD COLUMN stnkDueDate TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): WifiMotorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WifiMotorDatabase::class.java,
                    "wifi_motor_db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
