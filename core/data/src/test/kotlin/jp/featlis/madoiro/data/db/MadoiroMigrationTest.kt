package jp.featlis.madoiro.data.db

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MadoiroMigrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `exported v3 room schema json exists in test assets`() {
        val context = RuntimeEnvironment.getApplication()
        val schemaJson = context.assets
            .open("jp.featlis.madoiro.data.db.MadoiroDatabase/3.json")
            .bufferedReader()
            .use { it.readText() }
        assertTrue(schemaJson.contains("\"version\": 3"))
        assertTrue(schemaJson.contains("\"favorite_apps\""))
        assertTrue(schemaJson.contains("\"weather_cache\""))
    }

    @Test
    fun `migrates v1 through v2 to v3 preserving user data`() = runBlocking {
        val dbFile = tempFolder.newFile("madoiro_v1_to_v3.db")
        val context = RuntimeEnvironment.getApplication()
        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `favorite_apps` (
                                    `packageName` TEXT NOT NULL,
                                    `className` TEXT NOT NULL,
                                    `userSerialNumber` INTEGER NOT NULL,
                                    `orderIndex` INTEGER NOT NULL,
                                    PRIMARY KEY(`packageName`, `className`, `userSerialNumber`)
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `hidden_apps` (
                                    `packageName` TEXT NOT NULL,
                                    `className` TEXT NOT NULL,
                                    `userSerialNumber` INTEGER NOT NULL,
                                    `hiddenAtMs` INTEGER NOT NULL,
                                    PRIMARY KEY(`packageName`, `className`, `userSerialNumber`)
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `app_usage_local` (
                                    `packageName` TEXT NOT NULL,
                                    `className` TEXT NOT NULL,
                                    `userSerialNumber` INTEGER NOT NULL,
                                    `launchCount` INTEGER NOT NULL,
                                    `lastLaunchedAtMs` INTEGER NOT NULL,
                                    PRIMARY KEY(`packageName`, `className`, `userSerialNumber`)
                                )
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )

        v1Helper.writableDatabase.use { v1Db ->
            v1Db.execSQL("INSERT INTO favorite_apps VALUES ('com.example.fav', 'com.example.fav.Main', 0, 0)")
            v1Db.execSQL("INSERT INTO hidden_apps VALUES ('com.example.hid', 'com.example.hid.Main', 0, 1234)")
            v1Db.execSQL("INSERT INTO app_usage_local VALUES ('com.example.fav', 'com.example.fav.Main', 0, 5, 9999)")
        }
        v1Helper.close()

        val upgradedDb = Room.databaseBuilder(
            context,
            MadoiroDatabase::class.java,
            dbFile.absolutePath,
        )
            .addMigrations(MadoiroDatabase.MIGRATION_1_2, MadoiroDatabase.MIGRATION_2_3)
            .fallbackToDestructiveMigrationOnDowngrade()
            .allowMainThreadQueries()
            .build()

        try {
            val dao = upgradedDb.madoiroDao()
            assertEquals(listOf("com.example.fav"), dao.getFavoritesSnapshot().map { it.packageName })
            assertEquals(listOf("com.example.hid"), dao.observeHiddenApps().first().map { it.packageName })
            assertEquals(5, dao.getUsage("com.example.fav", "com.example.fav.Main", 0L)?.launchCount)
            upgradedDb.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='weather_cache'",
            ).use { cursor ->
                assertTrue("weather_cache must exist after v1->v2->v3", cursor.moveToFirst())
            }
            upgradedDb.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='train_schedules'",
            ).use { cursor ->
                assertFalse("train_schedules must be dropped after v1->v2->v3", cursor.moveToFirst())
            }
        } finally {
            upgradedDb.close()
        }
    }

    @Test
    fun `downgrade from v4 recreates v3 schema cleanly without crash`() = runBlocking {
        val dbFile = tempFolder.newFile("madoiro_v4_downgrade.db")
        val context = RuntimeEnvironment.getApplication()
        val v4Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(4) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `favorite_apps` (
                                    `packageName` TEXT NOT NULL,
                                    `className` TEXT NOT NULL,
                                    `userSerialNumber` INTEGER NOT NULL,
                                    `orderIndex` INTEGER NOT NULL,
                                    `extraV4Column` TEXT NOT NULL,
                                    PRIMARY KEY(`packageName`, `className`, `userSerialNumber`)
                                )
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )
        v4Helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO favorite_apps VALUES ('com.example.v4', 'com.example.v4.Main', 0, 0, 'x')")
        }
        v4Helper.close()

        val downgradedDb = Room.databaseBuilder(
            context,
            MadoiroDatabase::class.java,
            dbFile.absolutePath,
        )
            .addMigrations(MadoiroDatabase.MIGRATION_1_2, MadoiroDatabase.MIGRATION_2_3)
            .fallbackToDestructiveMigrationOnDowngrade()
            .allowMainThreadQueries()
            .build()

        try {
            assertTrue(downgradedDb.madoiroDao().getFavoritesSnapshot().isEmpty())
            downgradedDb.openHelper.readableDatabase.query("PRAGMA table_info(`favorite_apps`)").use { cursor ->
                val cols = mutableListOf<String>()
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    cols.add(cursor.getString(nameIndex))
                }
                assertFalse("extraV4Column must be dropped on v4->v3 downgrade", "extraV4Column" in cols)
            }
        } finally {
            downgradedDb.close()
        }
    }
}
