package jp.featlis.madoiro.data.apps

import android.content.pm.ApplicationInfo
import android.os.Process
import jp.featlis.madoiro.data.db.AppUsageLocalEntity
import jp.featlis.madoiro.data.db.FavoriteAppEntity
import jp.featlis.madoiro.data.db.HiddenAppEntity
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.domain.model.AppKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LauncherAppsRepositoryTest {

    @Test
    fun `ensureStarted is idempotent and completes async refresh`() = runTest {
        val repo = LauncherAppsRepository(
            context = RuntimeEnvironment.getApplication(),
            refreshDispatcher = Dispatchers.Unconfined,
        )
        repo.ensureStarted()
        val firstRegistered = repo.isCallbackRegistered
        repo.ensureStarted()
        assertEquals(firstRegistered, repo.isCallbackRegistered)

        val job = repo.refreshAsync()
        job.join()
        assertTrue(repo.apps.value.none { it.appKey.packageName == RuntimeEnvironment.getApplication().packageName })
        repo.stop()
        assertFalse(repo.isCallbackRegistered)
    }

    @Test
    fun `mergeAppState applies favorites hidden and usage counts accurately`() {
        val k1 = AppKey("com.example.one", "com.example.one.Main", 0L)
        val k2 = AppKey("com.example.two", "com.example.two.Main", 0L)
        val raw = listOf(
            AppEntry(appKey = k1, label = "One", indexBucket = "O"),
            AppEntry(appKey = k2, label = "Two", indexBucket = "T"),
        )
        val merged = LauncherAppsRepository.mergeAppState(
            rawApps = raw,
            favorites = listOf(FavoriteAppEntity(k2.packageName, k2.className, k2.userSerialNumber, 0)),
            hiddenApps = listOf(HiddenAppEntity(k1.packageName, k1.className, k1.userSerialNumber, 123L)),
            usage = listOf(AppUsageLocalEntity(k2.packageName, k2.className, k2.userSerialNumber, 5, 999L)),
        )

        assertTrue(merged[0].isHidden)
        assertFalse(merged[0].isFavorite)
        assertTrue(merged[1].isFavorite)
        assertEquals(0, merged[1].favoriteOrder)
        assertEquals(5, merged[1].launchCount)
        assertEquals(999L, merged[1].lastLaunchedAtMs)
    }

    @Test
    fun `isSystemAppFlags recognizes both FLAG_SYSTEM and FLAG_UPDATED_SYSTEM_APP`() {
        assertTrue(LauncherAppsRepository.isSystemAppFlags(ApplicationInfo.FLAG_SYSTEM))
        assertTrue(
            LauncherAppsRepository.isSystemAppFlags(
                ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP,
            ),
        )
        assertTrue(LauncherAppsRepository.isSystemAppFlags(ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))
        assertFalse(LauncherAppsRepository.isSystemAppFlags(0))
    }

    @Test
    fun `suspended and unsuspended callbacks notify invalidation`() {
        val invalidated = mutableListOf<String>()
        val repo = LauncherAppsRepository(
            context = RuntimeEnvironment.getApplication(),
            refreshDispatcher = Dispatchers.Unconfined,
            callbackDebounceMs = 0L,
            onPackageInvalidated = { invalidated += it },
        )
        val user = Process.myUserHandle()
        repo.launcherCallback.onPackagesSuspended(arrayOf("com.suspended.app"), user)
        repo.launcherCallback.onPackagesUnsuspended(arrayOf("com.unsuspended.app"), user)
        repo.stop()

        assertEquals(listOf("com.suspended.app", "com.unsuspended.app"), invalidated)
    }
}
