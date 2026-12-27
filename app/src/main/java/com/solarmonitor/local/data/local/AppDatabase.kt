package com.solarmonitor.local.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Plant::class, Equipment::class, PowerSample::class],
    version = 4,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun plantDao(): PlantDao
    abstract fun equipmentDao(): EquipmentDao
    abstract fun powerSampleDao(): PowerSampleDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `power_samples` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`serial` TEXT NOT NULL, " +
                        "`timeMillis` INTEGER NOT NULL, " +
                        "`powerW` REAL NOT NULL)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `equipment_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`plantId` INTEGER NOT NULL, " +
                        "`serial` TEXT NOT NULL, " +
                        "`model` TEXT NOT NULL, " +
                        "`alias` TEXT NOT NULL, " +
                        "FOREIGN KEY(`plantId`) REFERENCES `plants`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "INSERT INTO `equipment_new` (`id`, `plantId`, `serial`, `model`, `alias`) " +
                        "SELECT `id`, `plantId`, `serial`, `model`, `alias` FROM `equipment`"
                )
                db.execSQL("DROP TABLE `equipment`")
                db.execSQL("ALTER TABLE `equipment_new` RENAME TO `equipment`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_equipment_plantId` ON `equipment` (`plantId`)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Name must match Room's generated index name for
                // PowerSample(serial, timeMillis) or validation fails.
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_power_samples_serial_timeMillis` " +
                        "ON `power_samples` (`serial`, `timeMillis`)",
                )
            }
        }

        internal val migrations = listOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "solarmonitor.db",
                )
                    .addMigrations(*migrations.toTypedArray())
                    .build().also { instance = it }
            }
    }
}
