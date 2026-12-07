package jp.featlis.madoiro.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteAppEntity::class,
        HiddenAppEntity::class,
        AppUsageLocalEntity::class,
        WeatherCacheEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class MadoiroDatabase : RoomDatabase() {

    abstract fun madoiroDao(): MadoiroDao

    companion object {
        const val DATABASE_NAME = "madoiro.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `train_schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `dayType` TEXT NOT NULL,
                        `departureMinutes` INTEGER NOT NULL,
                        `arrivalMinutes` INTEGER,
                        `destination` TEXT NOT NULL,
                        `trainType` TEXT NOT NULL,
                        `requiresTransferAtOita` INTEGER NOT NULL,
                        `transferNote` TEXT,
                        `origin` TEXT NOT NULL,
                        `presetKey` TEXT,
                        `isUserModified` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_train_schedules_direction_dayType_departureMinutes` " +
                        "ON `train_schedules` (`direction`, `dayType`, `departureMinutes`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_train_schedules_presetKey` " +
                        "ON `train_schedules` (`presetKey`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weather_cache` (
                        `id` INTEGER NOT NULL,
                        `locationLabel` TEXT NOT NULL,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `temperatureC` REAL NOT NULL,
                        `weatherCode` INTEGER NOT NULL,
                        `tempMaxC` REAL NOT NULL,
                        `tempMinC` REAL NOT NULL,
                        `hourlyJson` TEXT NOT NULL,
                        `fetchedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `train_schedules`")
            }
        }

        @Volatile
        private var instance: MadoiroDatabase? = null

        fun getInstance(context: Context): MadoiroDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MadoiroDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { instance = it }
            }
        }

        fun closeAndClearInstance() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }

        @androidx.annotation.VisibleForTesting
        fun resetForTests() {
            closeAndClearInstance()
        }
    }
}
