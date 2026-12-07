package jp.featlis.madoiro.data.db

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import jp.featlis.madoiro.domain.model.AppKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MadoiroDaoTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: MadoiroDatabase
    private lateinit var repository: AppStateRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            MadoiroDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = AppStateRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun appKey(index: Int, serial: Long = 0L): AppKey = AppKey(
        packageName = "com.example.app$index",
        className = "com.example.app$index.MainActivity",
        userSerialNumber = serial,
    )

    @Test
    fun `favorites enforce dynamic max limit reorder and remove`() = runBlocking {
        for (i in 1..8) {
            val res = repository.addFavorite(appKey(i), maxFavorites = 8)
            assertEquals(AddFavoriteResult.ADDED, res)
        }
        assertEquals(AddFavoriteResult.ALREADY_FAVORITE, repository.addFavorite(appKey(1), maxFavorites = 8))
        assertEquals(AddFavoriteResult.LIMIT_REACHED, repository.addFavorite(appKey(9), maxFavorites = 8))

        // Dynamic capacity increase (> 8) allows up to the configured limit
        for (i in 9..12) {
            assertEquals(AddFavoriteResult.ADDED, repository.addFavorite(appKey(i), maxFavorites = 12))
        }
        assertEquals(AddFavoriteResult.LIMIT_REACHED, repository.addFavorite(appKey(13), maxFavorites = 12))

        val initial = repository.favorites.first()
        assertEquals(12, initial.size)
        assertEquals("com.example.app1", initial.first().packageName)

        // Reorder preserves out-of-view favorites instead of truncating to maxFavorites
        val reorderedKeys = listOf(appKey(2), appKey(1)) + (3..8).map { appKey(it) }
        repository.reorderFavorites(reorderedKeys, maxFavorites = 8)
        val afterReorder = repository.favorites.first()
        assertEquals(12, afterReorder.size)
        assertEquals("com.example.app2", afterReorder[0].packageName)
        assertEquals(0, afterReorder[0].orderIndex)
        assertEquals("com.example.app1", afterReorder[1].packageName)
        assertEquals(1, afterReorder[1].orderIndex)
        assertEquals("com.example.app9", afterReorder[8].packageName)
        assertEquals(8, afterReorder[8].orderIndex)
        assertEquals("com.example.app12", afterReorder[11].packageName)
        assertEquals(11, afterReorder[11].orderIndex)

        // Remove items down to 7 and verify remaining compacted + new add allowed
        for (i in 9..12) {
            repository.removeFavorite(appKey(i))
        }
        repository.removeFavorite(appKey(2))
        val afterRemove = repository.favorites.first()
        assertEquals(7, afterRemove.size)
        assertEquals(0, afterRemove.first().orderIndex)
        assertEquals(AddFavoriteResult.ADDED, repository.addFavorite(appKey(9), maxFavorites = 8))
    }

    @Test
    fun `reorderFavorites preserves omitted keys at tail regardless of maxFavorites`() = runBlocking {
        for (i in 1..10) {
            repository.addFavorite(appKey(i), maxFavorites = 12)
        }
        repository.reorderFavorites(listOf(appKey(5), appKey(3)), maxFavorites = 4)
        val result = repository.favorites.first().map { it.packageName }
        assertEquals(10, result.size)
        assertEquals("com.example.app5", result[0])
        assertEquals("com.example.app3", result[1])
        assertTrue(result.containsAll((1..10).map { "com.example.app$it" }))
    }

    @Test
    fun `pruneUninstalled ignores empty keys and scopes deletion to targetUserSerial`() = runBlocking {
        val p1 = appKey(1, serial = 0L)
        val p2 = appKey(2, serial = 0L)
        val w1 = appKey(1, serial = 10L)
        val w2 = appKey(2, serial = 10L)
        val pHidden = appKey(3, serial = 0L)
        val wHidden = appKey(3, serial = 10L)

        repository.addFavorite(p1)
        repository.addFavorite(p2)
        repository.addFavorite(w1)
        repository.addFavorite(w2)
        repository.hideApp(pHidden, nowMs = 100L)
        repository.hideApp(wHidden, nowMs = 100L)
        repository.recordLaunch(p1, nowMs = 200L)
        repository.recordLaunch(p2, nowMs = 300L)
        repository.recordLaunch(w2, nowMs = 400L)

        // Empty installed set must be a no-op
        repository.pruneUninstalled(emptySet(), targetUserSerial = 0L)
        assertEquals(4, repository.favorites.first().size)

        // Prune with only p1 installed under personal profile (serial 0L)
        repository.pruneUninstalled(setOf(p1), targetUserSerial = 0L)
        val remainingFavs = repository.favorites.first().map { it.toAppKey() }
        assertEquals(listOf(p1, w1, w2), remainingFavs)
        assertEquals(listOf(0, 1, 2), repository.favorites.first().map { it.orderIndex })

        val remainingHidden = repository.hiddenApps.first().map { it.toAppKey() }
        assertEquals(listOf(wHidden), remainingHidden)

        val remainingUsage = repository.usage.first().map { it.toAppKey() }.toSet()
        assertEquals(setOf(p1, w2), remainingUsage)
    }

    @Test
    fun `hide removes from favorites and undo restores previous order`() = runBlocking {
        repository.addFavorite(appKey(1))
        repository.addFavorite(appKey(2))
        repository.addFavorite(appKey(3))

        val hideResult = repository.hideApp(appKey(2), nowMs = 1000L)
        assertTrue(hideResult.wasFavorite)
        assertEquals(1, hideResult.previousOrderIndex)

        val favsAfterHide = repository.favorites.first()
        assertEquals(listOf("com.example.app1", "com.example.app3"), favsAfterHide.map { it.packageName })
        assertEquals(listOf("com.example.app2"), repository.hiddenApps.first().map { it.packageName })

        // Undo restores hidden status and favorite slot
        val restored = repository.unhideApp(appKey(2), restoreFavoriteOrderIndex = hideResult.previousOrderIndex)
        assertTrue(restored)
        assertFalse(repository.unhideApp(appKey(2)))
        val favsAfterUndo = repository.favorites.first()
        assertEquals(
            listOf("com.example.app1", "com.example.app2", "com.example.app3"),
            favsAfterUndo.map { it.packageName },
        )
        assertTrue(repository.hiddenApps.first().isEmpty())
    }

    @Test
    fun `userSerialNumber isolates personal and work profile entries`() = runBlocking {
        val personal = appKey(1, serial = 0L)
        val work = appKey(1, serial = 10L)

        assertEquals(AddFavoriteResult.ADDED, repository.addFavorite(personal))
        assertEquals(AddFavoriteResult.ADDED, repository.addFavorite(work))

        repository.hideApp(work, nowMs = 500L)
        val favs = repository.favorites.first()
        assertEquals(1, favs.size)
        assertEquals(0L, favs.first().userSerialNumber)

        val hidden = repository.hiddenApps.first()
        assertEquals(1, hidden.size)
        assertEquals(10L, hidden.first().userSerialNumber)

        val personalRemaining = favs.any { it.toAppKey() == personal }
        val workRemaining = favs.any { it.toAppKey() == work }
        assertTrue(personalRemaining)
        assertFalse(workRemaining)
    }

    @Test
    fun `recordLaunch increments launchCount and updates timestamp`() = runBlocking {
        val key = appKey(1)
        repository.recordLaunch(key, nowMs = 100L)
        repository.recordLaunch(key, nowMs = 250L)

        val rows = repository.usage.first()
        assertEquals(1, rows.size)
        assertEquals(2, rows.first().launchCount)
        assertEquals(250L, rows.first().lastLaunchedAtMs)
    }

    @Test
    fun `migration 2 to 3 drops train_schedules while preserving all remaining tables`() = runBlocking {
        val dbFile = tempFolder.newFile("madoiro_v2_upgrade.db")
        val context = RuntimeEnvironment.getApplication()
        val v2Helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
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

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )

        v2Helper.writableDatabase.use { v2Db ->
            v2Db.execSQL("INSERT INTO favorite_apps VALUES ('com.example.fav', 'com.example.fav.Main', 0, 0)")
            v2Db.execSQL("INSERT INTO hidden_apps VALUES ('com.example.hid', 'com.example.hid.Main', 0, 1234)")
            v2Db.execSQL("INSERT INTO app_usage_local VALUES ('com.example.fav', 'com.example.fav.Main', 0, 7, 9999)")
            v2Db.execSQL(
                "INSERT INTO train_schedules (direction, dayType, departureMinutes, arrivalMinutes, destination, trainType, requiresTransferAtOita, transferNote, origin, presetKey, isUserModified, isDeleted) " +
                    "VALUES ('BEPPU_TO_TAKAJO', 'WEEKDAY', 453, 476, '臼杵', '普通', 0, NULL, 'PRESET', 'preset_key', 0, 0)",
            )
            v2Db.execSQL(
                "INSERT INTO weather_cache VALUES (1, '東京都', 35.6762, 139.6503, 18.5, 1, 21.0, 11.0, '[]', 5000)",
            )
        }
        v2Helper.close()

        val upgradedDb = Room.databaseBuilder(
            context,
            MadoiroDatabase::class.java,
            dbFile.absolutePath,
        )
            .addMigrations(MadoiroDatabase.MIGRATION_1_2, MadoiroDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = upgradedDb.madoiroDao()
            val favs = dao.getFavoritesSnapshot()
            assertEquals(1, favs.size)
            assertEquals("com.example.fav", favs.first().packageName)

            val hidden = dao.observeHiddenApps().first()
            assertEquals(1, hidden.size)
            assertEquals("com.example.hid", hidden.first().packageName)

            val usage = dao.getUsage("com.example.fav", "com.example.fav.Main", 0L)
            assertEquals(7, usage?.launchCount)

            val weather = dao.getWeatherCache()
            assertEquals("東京都", weather?.locationLabel)

            upgradedDb.openHelper.readableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='train_schedules'",
            ).use { cursor ->
                assertFalse("train_schedules table must be dropped in v3", cursor.moveToFirst())
            }
        } finally {
            upgradedDb.close()
        }
    }
}
