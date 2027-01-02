package id.sarama.autora

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import id.sarama.autora.data.WifiMotorDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager

/** Migrasi dijalankan pada SQLite sungguhan, lalu hasilnya dibandingkan dengan skema yang diharapkan Room. */
class DatabaseMigrationTest {

    private data class Column(val name: String, val type: String, val notNull: Boolean, val primaryKey: Boolean)

    private val v7Columns = listOf(
        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL", "name TEXT NOT NULL", "brandModel TEXT NOT NULL",
        "plateNumber TEXT NOT NULL", "category TEXT NOT NULL", "ipAddress TEXT NOT NULL", "port INTEGER NOT NULL",
        "serialNumber TEXT NOT NULL", "photoPath TEXT NOT NULL", "hasSeatActuator INTEGER NOT NULL",
        "isManualTransmission INTEGER NOT NULL", "hasAlarmModule INTEGER NOT NULL", "hasAutoStartModule INTEGER NOT NULL",
        "lastOilChangeDate TEXT NOT NULL", "lastOilChangeKm INTEGER NOT NULL", "oilIntervalKm INTEGER NOT NULL",
        "serviceNotes TEXT NOT NULL", "isSelected INTEGER NOT NULL", "endpointIgnitionOn TEXT NOT NULL",
        "endpointIgnitionOff TEXT NOT NULL", "endpointStarter TEXT NOT NULL", "endpointAlarm TEXT NOT NULL",
        "endpointSeat TEXT NOT NULL", "endpointHazard TEXT NOT NULL", "lastHandshakeJson TEXT NOT NULL",
        "createdAt INTEGER NOT NULL"
    )

    /** Kolom yang baru ditambahkan oleh migrasi 1 sampai 7. */
    private val addedAfterV1 = setOf(
        "serialNumber", "photoPath", "hasSeatActuator", "hasAlarmModule", "hasAutoStartModule", "lastOilChangeDate",
        "lastOilChangeKm", "oilIntervalKm", "serviceNotes", "lastHandshakeJson", "isManualTransmission"
    )

    private fun <T> database(block: (Connection) -> T): T =
        DriverManager.getConnection("jdbc:sqlite::memory:").use(block)

    private fun Connection.exec(sql: String) {
        createStatement().use { it.execute(sql) }
    }

    private fun Connection.migrate(vararg migrations: Migration) {
        val db = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            check(method.name == "execSQL" && args.size == 1) { "Belum didukung uji ini: ${method.name}" }
            exec(args[0] as String)
            null
        } as SupportSQLiteDatabase
        migrations.forEach { it.migrate(db) }
    }

    private fun Connection.columns(table: String): Set<Column> = createStatement().use { statement ->
        val rows = statement.executeQuery("PRAGMA table_info($table)")
        buildSet {
            while (rows.next()) {
                add(Column(rows.getString("name"), rows.getString("type"), rows.getInt("notnull") == 1, rows.getInt("pk") > 0))
            }
        }
    }

    private fun Connection.row(sql: String): List<String?> = createStatement().use { statement ->
        val rows = statement.executeQuery(sql)
        check(rows.next()) { "Tidak ada baris: $sql" }
        (1..rows.metaData.columnCount).map { rows.getString(it) }
    }

    private fun roomColumns(version: Int = 9): Set<Column> {
        val schema = File("schemas/id.sarama.autora.data.WifiMotorDatabase/$version.json").readText()
        val createSql = Regex("\"createSql\": \"(CREATE TABLE[^\"]+)\"").find(schema)!!.groupValues[1]
        return database { db ->
            db.exec(createSql.replace("\${TABLE_NAME}", "motors"))
            db.columns("motors")
        }
    }

    @Test
    fun `migration 7 to 8 keeps every vehicle and matches the Room schema`() = database { db ->
        db.exec("CREATE TABLE motors (${v7Columns.joinToString()})")
        db.exec(
            "INSERT INTO motors VALUES (3,'NMAX','Yamaha','B 1 AA','Matic','192.168.4.1',80,'AUTORA12','/foto.jpg',1,1,0,1," +
                "'2026-01-02',12000,2500,'Ganti busi',1,'/a','/b','/c','/d','/jok','/e','{}',99)"
        )
        db.exec(
            "INSERT INTO motors VALUES (7,'Brio','Honda','B 2 BB','Mobil','192.168.4.2',81,'','',0,0,1,0," +
                "'',0,2000,'',0,'/a','/b','/c','/d','/jok','/e','',100)"
        )

        db.migrate(WifiMotorDatabase.MIGRATION_7_8)

        assertEquals(roomColumns(8), db.columns("motors"))
        assertEquals(listOf("2"), db.row("SELECT COUNT(*) FROM motors"))
        assertEquals(
            listOf(
                "3", "NMAX", "Yamaha", "B 1 AA", "Matic", "192.168.4.1", "80", "AUTORA12", "/foto.jpg", "1", "0", "1",
                "2026-01-02", "12000", "2500", "Ganti busi", "1", "/a", "/b", "/c", "/d", "/e", "{}", "99"
            ),
            db.row(
                "SELECT id, name, brandModel, plateNumber, category, ipAddress, port, serialNumber, photoPath, " +
                    "isManualTransmission, hasAlarmModule, hasAutoStartModule, lastOilChangeDate, lastOilChangeKm, " +
                    "oilIntervalKm, serviceNotes, isSelected, endpointIgnitionOn, endpointIgnitionOff, endpointStarter, " +
                    "endpointAlarm, endpointHazard, lastHandshakeJson, createdAt FROM motors WHERE id = 3"
            )
        )
        // Kendaraan baru setelah migrasi tidak boleh memakai id yang sudah ada
        assertEquals(listOf("7"), db.row("SELECT seq FROM sqlite_sequence WHERE name = 'motors'"))
    }

    @Test
    fun `migration 8 to 9 keeps every vehicle and adds oilIntervalMonths and stnkDueDate`() = database { db ->
        val v8Schema = File("schemas/id.sarama.autora.data.WifiMotorDatabase/8.json").readText()
        val createV8 = Regex("\"createSql\": \"(CREATE TABLE[^\"]+)\"").find(v8Schema)!!.groupValues[1]
            .replace("\${TABLE_NAME}", "motors")
        db.exec(createV8)
        db.exec(
            "INSERT INTO motors (id, name, brandModel, plateNumber, category, ipAddress, port, serialNumber, " +
                "photoPath, isManualTransmission, hasAlarmModule, hasAutoStartModule, lastOilChangeDate, " +
                "lastOilChangeKm, oilIntervalKm, serviceNotes, isSelected, endpointIgnitionOn, endpointIgnitionOff, " +
                "endpointStarter, endpointAlarm, endpointHazard, lastHandshakeJson, createdAt) VALUES " +
                "(3,'NMAX','Yamaha','B 1 AA','Matic','192.168.4.1',80,'AUTORA12','/foto.jpg',0,1,1,'2026-05-01'," +
                "12000,2500,'Servis rutin',1,'/a','/b','/c','/d','/e','{}',99)"
        )

        db.migrate(WifiMotorDatabase.MIGRATION_8_9)

        assertEquals(roomColumns(9), db.columns("motors"))
        assertEquals(
            listOf("3", "NMAX", "2026-05-01", "2", "", "Servis rutin"),
            db.row("SELECT id, name, lastOilChangeDate, oilIntervalMonths, stnkDueDate, serviceNotes FROM motors WHERE id = 3")
        )
    }

    @Test
    fun `migrating from version 1 ends with the Room schema`() = database { db ->
        val v1 = v7Columns.filterNot { it.substringBefore(' ') in addedAfterV1 }
        db.exec("CREATE TABLE motors (${v1.joinToString()})")
        db.exec("CREATE TABLE command_logs (id INTEGER PRIMARY KEY)")
        db.exec(
            "INSERT INTO motors VALUES (1,'Vario','Honda','B 3 CC','Matic','192.168.4.1',80,1,'/a','/b','/c','/d','/jok','/e',5)"
        )

        db.migrate(
            WifiMotorDatabase.MIGRATION_1_2,
            WifiMotorDatabase.MIGRATION_2_3,
            WifiMotorDatabase.MIGRATION_3_4,
            WifiMotorDatabase.MIGRATION_4_5,
            WifiMotorDatabase.MIGRATION_5_6,
            WifiMotorDatabase.MIGRATION_6_7,
            WifiMotorDatabase.MIGRATION_7_8,
            WifiMotorDatabase.MIGRATION_8_9
        )

        assertEquals(roomColumns(9), db.columns("motors"))
        assertEquals(
            listOf("Vario", "2000", "2", "", "1"),
            db.row("SELECT name, oilIntervalKm, oilIntervalMonths, stnkDueDate, isSelected FROM motors")
        )
        assertFalse(db.columns("motors").any { it.name == "hasSeatActuator" })
    }
}
