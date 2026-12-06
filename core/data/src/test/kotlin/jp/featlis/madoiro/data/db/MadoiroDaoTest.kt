package jp.featlis.madoiro.data.db

import androidx.room.Room
import jp.featlis.madoiro.domain.model.AppKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MadoiroDaoTest {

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
    fun `favorites enforce max 8 limit reorder and remove`() = runBlocking {
        for (i in 1..8) {
            val res = repository.addFavorite(appKey(i))
            assertEquals(AddFavoriteResult.ADDED, res)
        }
        assertEquals(AddFavoriteResult.ALREADY_FAVORITE, repository.addFavorite(appKey(1)))
        assertEquals(AddFavoriteResult.LIMIT_REACHED, repository.addFavorite(appKey(9)))

        val initial = repository.favorites.first()
        assertEquals(8, initial.size)
        assertEquals("com.example.app1", initial.first().packageName)

        // Reorder reverses first two
        val reorderedKeys = listOf(appKey(2), appKey(1)) + (3..8).map { appKey(it) }
        repository.reorderFavorites(reorderedKeys)
        val afterReorder = repository.favorites.first()
        assertEquals("com.example.app2", afterReorder[0].packageName)
        assertEquals(0, afterReorder[0].orderIndex)
        assertEquals("com.example.app1", afterReorder[1].packageName)
        assertEquals(1, afterReorder[1].orderIndex)

        // Remove 1 item and verify remaining compacted + new add allowed
        repository.removeFavorite(appKey(2))
        val afterRemove = repository.favorites.first()
        assertEquals(7, afterRemove.size)
        assertEquals(0, afterRemove.first().orderIndex)
        assertEquals(AddFavoriteResult.ADDED, repository.addFavorite(appKey(9)))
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
        repository.unhideApp(appKey(2), restoreFavoriteOrderIndex = hideResult.previousOrderIndex)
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
}
