package com.solarmonitor.local.data.local

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, AppDatabase::class.java)

    @After
    fun cleanup() {
        context.deleteDatabase(name)
    }

    @Test fun upgradeFromVersionOne() = verifyUpgrade(1)
    @Test fun upgradeFromVersionTwo() = verifyUpgrade(2)
    @Test fun upgradeFromVersionThree() = verifyUpgrade(3)

    private fun verifyUpgrade(from: Int) {
        // Schema export started at v4. Build independent fixtures for the older versions.
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                """CREATE TABLE plants (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL,
                    country TEXT NOT NULL, region TEXT NOT NULL, address TEXT NOT NULL,
                    ratedPowerKw REAL NOT NULL)""",
            )
            val reference = if (from >= 3) " REFERENCES plants(id) ON DELETE CASCADE" else ""
            db.execSQL(
                """CREATE TABLE equipment (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, plantId INTEGER NOT NULL$reference,
                    serial TEXT NOT NULL, model TEXT NOT NULL, alias TEXT NOT NULL)""",
            )
            if (from >= 3) db.execSQL("CREATE INDEX index_equipment_plantId ON equipment(plantId)")
            db.execSQL("INSERT INTO plants VALUES (1, 'Roof', 'IN', 'Goa', 'West', 1.5)")
            db.execSQL("INSERT INTO equipment VALUES (7, 1, '12345678', 'EVT1000', 'Test')")
            if (from >= 2) {
                db.execSQL(
                    """CREATE TABLE power_samples (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, serial TEXT NOT NULL,
                        timeMillis INTEGER NOT NULL, powerW REAL NOT NULL)""",
                )
                db.execSQL("INSERT INTO power_samples VALUES (9, '12345678', 100, 42.5)")
            }
            db.version = from
        }

        helper.runMigrationsAndValidate(name, 4, true, *AppDatabase.migrations.toTypedArray()).use { db ->
            db.query(
                """SELECT p.name, p.ratedPowerKw, e.serial, e.alias FROM plants p
                   JOIN equipment e ON e.plantId = p.id WHERE e.id = 7""",
            ).use {
                assertTrue(it.moveToFirst())
                assertEquals("Roof", it.getString(0))
                assertEquals(1.5, it.getDouble(1), 0.0)
                assertEquals("12345678", it.getString(2))
                assertEquals("Test", it.getString(3))
            }
            db.query("SELECT powerW FROM power_samples").use {
                assertEquals(if (from == 1) 0 else 1, it.count)
                if (from >= 2) {
                    assertTrue(it.moveToFirst())
                    assertEquals(42.5, it.getDouble(0), 0.0)
                }
            }
            db.setForeignKeyConstraintsEnabled(true)
            db.execSQL("DELETE FROM plants WHERE id = 1")
            db.query("SELECT id FROM equipment").use { assertEquals(0, it.count) }
        }
    }
}
