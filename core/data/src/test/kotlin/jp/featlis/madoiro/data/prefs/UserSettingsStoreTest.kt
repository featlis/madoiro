package jp.featlis.madoiro.data.prefs

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.LightColorMode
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
        store.setLightColorMode(LightColorMode.FIXED_SEA)
        store.setAmbientClockEmphasis(false)
        store.setBackgroundStyle(BackgroundStyle.WALLPAPER_PHOTO)
        store.setAccentPreference(AccentPreference.SEA)
        store.setMonochromeIcons(true)
        store.setDrawerViewMode(DrawerViewMode.GRID)
        store.setOrientationLock(OrientationLockMode.LANDSCAPE)
        store.setWallpaperBrightness(-0.80f) // clamped to -0.50f
        store.setWallpaperOverlayOpacity(1.50f) // clamped to 1.0f

        val updated = store.appearanceSettings.first()
        assertEquals(SceneMode.EVENING, updated.sceneMode)
        assertEquals(LightIntensity.STRONG, updated.lightIntensity)
        assertEquals(LightMotion.STATIC, updated.lightMotion)
        assertEquals(LightColorMode.FIXED_SEA, updated.lightColorMode)
        assertEquals(false, updated.ambientClockEmphasis)
        assertEquals(BackgroundStyle.WALLPAPER_PHOTO, updated.backgroundStyle)
        assertEquals(AccentPreference.SEA, updated.accentPreference)
        assertEquals(true, updated.monochromeIcons)
        assertEquals(DrawerViewMode.GRID, updated.drawerViewMode)
        assertEquals(OrientationLockMode.LANDSCAPE, updated.orientationLock)
        assertEquals(-0.50f, updated.wallpaperBrightness, 0.001f)
        assertEquals(1.0f, updated.wallpaperOverlayOpacity, 0.001f)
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
        writer.setLightColorMode(LightColorMode.FIXED_PRISM)
        writer.setAmbientClockEmphasis(false)
        writer.setWallpaperBrightness(0.25f)
        writer.setWallpaperOverlayOpacity(0.50f)

        val reader = UserSettingsStore(dataStore, mirrorPrefs)
        val syncSnapshot = reader.readInitialAppearanceSync()
        assertEquals(BackgroundStyle.WALLPAPER_PHOTO, syncSnapshot.backgroundStyle)
        assertEquals(OrientationLockMode.PORTRAIT, syncSnapshot.orientationLock)
        assertEquals(LightColorMode.FIXED_PRISM, syncSnapshot.lightColorMode)
        assertEquals(false, syncSnapshot.ambientClockEmphasis)
        assertEquals(0.25f, syncSnapshot.wallpaperBrightness, 0.001f)
        assertEquals(0.50f, syncSnapshot.wallpaperOverlayOpacity, 0.001f)
    }

    @Test
    fun `first launch home guide skip and hide app guide suppression persist and mirror synchronously`() = runTest {
        val file = tempFolder.newFile("guide_flags_madoiro_settings.preferences_pb")
        file.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = backgroundScope,
            produceFile = { file },
        )
        val mirrorPrefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("test_guide_flags_mirror", Context.MODE_PRIVATE)
        mirrorPrefs.edit().clear().commit()

        val writer = UserSettingsStore(dataStore, mirrorPrefs)
        assertEquals(false, writer.readHasSkippedDefaultHomeGuideSync())
        assertEquals(false, writer.hasSkippedDefaultHomeGuide.first())
        assertEquals(false, writer.suppressHideAppGuide.first())

        writer.setHasSkippedDefaultHomeGuide(true)
        writer.setSuppressHideAppGuide(true)

        val reader = UserSettingsStore(dataStore, mirrorPrefs)
        assertEquals(true, reader.readHasSkippedDefaultHomeGuideSync())
        assertEquals(true, reader.hasSkippedDefaultHomeGuide.first())
        assertEquals(true, reader.suppressHideAppGuide.first())
    }

    @Test
    fun `corruption clears mirror prefs and resets settings on reload`() = runTest {
        val file = tempFolder.newFile("corrupt_madoiro_settings.preferences_pb")
        file.writeBytes(byteArrayOf(0x01, 0x7f, -1, 0x10, 0x2a))
        val mirrorPrefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("test_corrupt_mirror", Context.MODE_PRIVATE)
        mirrorPrefs.edit()
            .putString("scene_mode", SceneMode.NIGHT.name)
            .putBoolean("mirror_seeded", true)
            .commit()

        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = UserSettingsStore.createCorruptionHandler { mirrorPrefs },
            scope = backgroundScope,
            produceFile = { file },
        )
        val store = UserSettingsStore(dataStore, mirrorPrefs)
        val loaded = store.appearanceSettings.first()
        assertEquals(AppearanceSettings(), loaded)
        assertEquals(SceneMode.AUTO, store.readInitialAppearanceSync().sceneMode)
    }

    @Test
    fun `type mismatch in preferences does not crash and clearAll wipes both stores`() = runTest {
        val file = tempFolder.newFile("mismatch_madoiro_settings.preferences_pb")
        file.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = backgroundScope,
            produceFile = { file },
        )
        // Write a String under keys expecting Float / Boolean
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("wallpaper_brightness")] = "not_a_float"
            prefs[stringPreferencesKey("monochrome_icons")] = "not_a_bool"
            prefs[stringPreferencesKey("scene_mode")] = SceneMode.EVENING.name
        }
        val mirrorPrefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("test_mismatch_mirror", Context.MODE_PRIVATE)
        mirrorPrefs.edit()
            .putString("background_style", BackgroundStyle.WALLPAPER_PHOTO.name)
            .putBoolean("mirror_seeded", true)
            .commit()

        val store = UserSettingsStore(dataStore, mirrorPrefs)
        val settings = store.appearanceSettings.first()
        assertEquals(SceneMode.EVENING, settings.sceneMode)
        assertEquals(0f, settings.wallpaperBrightness, 0.001f)
        assertEquals(false, settings.monochromeIcons)
        // First collect must have overwritten stale mirror with DataStore truth
        assertEquals(BackgroundStyle.BEPPU_BAY, store.readInitialAppearanceSync().backgroundStyle)

        store.clearAll()
        assertEquals(0, mirrorPrefs.all.size)
        assertEquals(AppearanceSettings(), store.appearanceSettings.first())
    }

    @Test
    fun `homeFavoritesViewMode persists across DataStore and sync mirror`() = runTest {
        val file = tempFolder.newFile("fav_mode_madoiro_settings.preferences_pb")
        file.delete()
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = backgroundScope,
            produceFile = { file },
        )
        val mirrorPrefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("test_fav_mode_mirror", Context.MODE_PRIVATE)
        mirrorPrefs.edit().clear().commit()

        val store = UserSettingsStore(dataStore, mirrorPrefs)
        assertEquals(
            jp.featlis.madoiro.domain.model.HomeFavoritesViewMode.LIST,
            store.appearanceSettings.first().homeFavoritesViewMode,
        )

        store.setHomeFavoritesViewMode(jp.featlis.madoiro.domain.model.HomeFavoritesViewMode.ICON_ONLY)
        assertEquals(
            jp.featlis.madoiro.domain.model.HomeFavoritesViewMode.ICON_ONLY,
            store.appearanceSettings.first().homeFavoritesViewMode,
        )
        assertEquals(
            jp.featlis.madoiro.domain.model.HomeFavoritesViewMode.ICON_ONLY,
            store.readInitialAppearanceSync().homeFavoritesViewMode,
        )
    }

    @Test
    fun `setCustomCity rejects invalid input and persists valid coordinates`() = runTest {
        val store = createStore(this)
        org.junit.Assert.assertFalse(store.setCustomCity("   ", 35.0, 139.0))
        org.junit.Assert.assertFalse(store.setCustomCity("OutRange", 91.0, 139.0))
        org.junit.Assert.assertFalse(store.setCustomCity("OutLon", 35.0, -181.0))
        org.junit.Assert.assertFalse(store.setCustomCity("NaN", Double.NaN, 139.0))

        org.junit.Assert.assertTrue(store.setCustomCity("  別府市  ", 33.2795, 131.5008))
        val ctx = store.contextSettings.first()
        assertEquals("別府市", ctx.customCityName)
        assertEquals(33.2795, ctx.customLatitude!!, 0.0001)
        assertEquals(131.5008, ctx.customLongitude!!, 0.0001)
    }
}
