package jp.featlis.madoiro.data.prefs

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.OrientationLockMode
import jp.featlis.madoiro.domain.model.SceneMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UserSettingsStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStore(scope: TestScope): UserSettingsStore {
        val file = tempFolder.newFile("test_madoiro_settings.preferences_pb")
        file.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope.backgroundScope,
            produceFile = { file },
        )
        return UserSettingsStore(dataStore)
    }

    @Test
    fun `default settings match design 3 defaults`() = runTest {
        val store = createStore(this)
        val initial = store.appearanceSettings.first()
        assertEquals(AppearanceSettings(), initial)
    }

    @Test
    fun `updates persist all appearance settings fields including orientation lock`() = runTest {
        val file = tempFolder.newFile("roundtrip_madoiro_settings.preferences_pb")
        file.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = backgroundScope,
            produceFile = { file },
        )
        val store = UserSettingsStore(dataStore)

        store.setSceneMode(SceneMode.EVENING)
        store.setLightIntensity(LightIntensity.STRONG)
        store.setLightMotion(LightMotion.STATIC)
        store.setBackgroundStyle(BackgroundStyle.WALLPAPER_PHOTO)
        store.setAccentPreference(AccentPreference.SEA)
        store.setMonochromeIcons(true)
        store.setDrawerViewMode(DrawerViewMode.GRID)
        store.setOrientationLock(OrientationLockMode.LANDSCAPE)

        val updated = store.appearanceSettings.first()
        assertEquals(SceneMode.EVENING, updated.sceneMode)
        assertEquals(LightIntensity.STRONG, updated.lightIntensity)
        assertEquals(LightMotion.STATIC, updated.lightMotion)
        assertEquals(BackgroundStyle.WALLPAPER_PHOTO, updated.backgroundStyle)
        assertEquals(AccentPreference.SEA, updated.accentPreference)
        assertEquals(true, updated.monochromeIcons)
        assertEquals(DrawerViewMode.GRID, updated.drawerViewMode)
        assertEquals(OrientationLockMode.LANDSCAPE, updated.orientationLock)
    }

    @Test
    fun `sync mirror returns saved wallpaper style and orientation lock immediately before DataStore emits`() = runTest {
        val file = tempFolder.newFile("mirror_madoiro_settings.preferences_pb")
        file.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = backgroundScope,
            produceFile = { file },
        )
        val mirrorPrefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("test_mirror_prefs", Context.MODE_PRIVATE)
        mirrorPrefs.edit().clear().commit()

        val writer = UserSettingsStore(dataStore, mirrorPrefs)
        writer.setBackgroundStyle(BackgroundStyle.WALLPAPER_PHOTO)
        writer.setOrientationLock(OrientationLockMode.PORTRAIT)

        val reader = UserSettingsStore(dataStore, mirrorPrefs)
        val syncSnapshot = reader.readInitialAppearanceSync()
        assertEquals(BackgroundStyle.WALLPAPER_PHOTO, syncSnapshot.backgroundStyle)
        assertEquals(OrientationLockMode.PORTRAIT, syncSnapshot.orientationLock)
    }
}
