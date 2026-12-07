package jp.featlis.madoiro.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.FixedCityPresets
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.OrientationLockMode
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.SwipeDownAction
import jp.featlis.madoiro.domain.model.WeatherLocationMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val SETTINGS_STORE_NAME = "madoiro_settings"

private val Context.madoiroSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = SETTINGS_STORE_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class UserSettingsStore(
    private val dataStore: DataStore<Preferences>,
    private val syncMirrorPrefs: SharedPreferences? = null,
) {

    private val safePrefsFlow: Flow<Preferences> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    val appearanceSettings: Flow<AppearanceSettings> = safePrefsFlow
        .map { prefs ->
            val resolved = AppearanceSettings(
                sceneMode = parseEnum(prefs[KEY_SCENE_MODE], SceneMode.AUTO),
                lightIntensity = parseEnum(prefs[KEY_LIGHT_INTENSITY], LightIntensity.MEDIUM),
                lightMotion = parseEnum(prefs[KEY_LIGHT_MOTION], LightMotion.DRIFT),
                backgroundStyle = parseEnum(prefs[KEY_BACKGROUND_STYLE], BackgroundStyle.BEPPU_BAY),
                accentPreference = parseEnum(prefs[KEY_ACCENT_PREFERENCE], AccentPreference.AUTO_WALLPAPER),
                monochromeIcons = prefs[KEY_MONOCHROME_ICONS] ?: false,
                drawerViewMode = parseEnum(prefs[KEY_DRAWER_VIEW_MODE], DrawerViewMode.LIST),
                orientationLock = parseEnum(prefs[KEY_ORIENTATION_LOCK], OrientationLockMode.AUTO),
            )
            if (syncMirrorPrefs != null && !syncMirrorPrefs.getBoolean(MIRROR_KEY_SEEDED, false)) {
                writeAppearanceMirror(resolved)
            }
            resolved
        }

    val contextSettings: Flow<ContextSettings> = safePrefsFlow
        .map { prefs ->
            ContextSettings(
                swipeDownAction = parseEnum(prefs[KEY_SWIPE_DOWN_ACTION], SwipeDownAction.NEXT_STEP_DETAIL),
                weatherLocationMode = parseEnum(prefs[KEY_WEATHER_LOCATION_MODE], WeatherLocationMode.FIXED_CITY),
                fixedCityId = prefs[KEY_FIXED_CITY_ID] ?: FixedCityPresets.DEFAULT_ID,
                customCityName = prefs[KEY_CUSTOM_CITY_NAME],
                customLatitude = prefs[KEY_CUSTOM_LATITUDE],
                customLongitude = prefs[KEY_CUSTOM_LONGITUDE],
            )
        }

    fun readInitialAppearanceSync(): AppearanceSettings {
        val prefs = syncMirrorPrefs ?: return AppearanceSettings()
        return AppearanceSettings(
            sceneMode = parseEnum(prefs.getString(KEY_SCENE_MODE.name, null), SceneMode.AUTO),
            lightIntensity = parseEnum(prefs.getString(KEY_LIGHT_INTENSITY.name, null), LightIntensity.MEDIUM),
            lightMotion = parseEnum(prefs.getString(KEY_LIGHT_MOTION.name, null), LightMotion.DRIFT),
            backgroundStyle = parseEnum(prefs.getString(KEY_BACKGROUND_STYLE.name, null), BackgroundStyle.BEPPU_BAY),
            accentPreference = parseEnum(prefs.getString(KEY_ACCENT_PREFERENCE.name, null), AccentPreference.AUTO_WALLPAPER),
            monochromeIcons = prefs.getBoolean(KEY_MONOCHROME_ICONS.name, false),
            drawerViewMode = parseEnum(prefs.getString(KEY_DRAWER_VIEW_MODE.name, null), DrawerViewMode.LIST),
            orientationLock = parseEnum(prefs.getString(KEY_ORIENTATION_LOCK.name, null), OrientationLockMode.AUTO),
        )
    }

    suspend fun setSceneMode(mode: SceneMode) {
        syncMirrorPrefs?.edit()?.putString(KEY_SCENE_MODE.name, mode.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_SCENE_MODE] = mode.name }
    }

    suspend fun setLightIntensity(intensity: LightIntensity) {
        syncMirrorPrefs?.edit()?.putString(KEY_LIGHT_INTENSITY.name, intensity.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_LIGHT_INTENSITY] = intensity.name }
    }

    suspend fun setLightMotion(motion: LightMotion) {
        syncMirrorPrefs?.edit()?.putString(KEY_LIGHT_MOTION.name, motion.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_LIGHT_MOTION] = motion.name }
    }

    suspend fun setBackgroundStyle(style: BackgroundStyle) {
        syncMirrorPrefs?.edit()?.putString(KEY_BACKGROUND_STYLE.name, style.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_BACKGROUND_STYLE] = style.name }
    }

    suspend fun setAccentPreference(preference: AccentPreference) {
        syncMirrorPrefs?.edit()?.putString(KEY_ACCENT_PREFERENCE.name, preference.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_ACCENT_PREFERENCE] = preference.name }
    }

    suspend fun setMonochromeIcons(enabled: Boolean) {
        syncMirrorPrefs?.edit()?.putBoolean(KEY_MONOCHROME_ICONS.name, enabled)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_MONOCHROME_ICONS] = enabled }
    }

    suspend fun setDrawerViewMode(mode: DrawerViewMode) {
        syncMirrorPrefs?.edit()?.putString(KEY_DRAWER_VIEW_MODE.name, mode.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_DRAWER_VIEW_MODE] = mode.name }
    }

    suspend fun setOrientationLock(mode: OrientationLockMode) {
        syncMirrorPrefs?.edit()?.putString(KEY_ORIENTATION_LOCK.name, mode.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_ORIENTATION_LOCK] = mode.name }
    }

    private fun writeAppearanceMirror(settings: AppearanceSettings) {
        syncMirrorPrefs?.edit()
            ?.putString(KEY_SCENE_MODE.name, settings.sceneMode.name)
            ?.putString(KEY_LIGHT_INTENSITY.name, settings.lightIntensity.name)
            ?.putString(KEY_LIGHT_MOTION.name, settings.lightMotion.name)
            ?.putString(KEY_BACKGROUND_STYLE.name, settings.backgroundStyle.name)
            ?.putString(KEY_ACCENT_PREFERENCE.name, settings.accentPreference.name)
            ?.putBoolean(KEY_MONOCHROME_ICONS.name, settings.monochromeIcons)
            ?.putString(KEY_DRAWER_VIEW_MODE.name, settings.drawerViewMode.name)
            ?.putString(KEY_ORIENTATION_LOCK.name, settings.orientationLock.name)
            ?.putBoolean(MIRROR_KEY_SEEDED, true)
            ?.apply()
    }

    suspend fun setSwipeDownAction(action: SwipeDownAction) {
        dataStore.edit { prefs -> prefs[KEY_SWIPE_DOWN_ACTION] = action.name }
    }

    suspend fun setWeatherLocationMode(mode: WeatherLocationMode) {
        dataStore.edit { prefs -> prefs[KEY_WEATHER_LOCATION_MODE] = mode.name }
    }

    suspend fun setFixedCityId(cityId: String) {
        dataStore.edit { prefs -> prefs[KEY_FIXED_CITY_ID] = cityId }
    }

    suspend fun setCustomCity(name: String, latitude: Double, longitude: Double) {
        dataStore.edit { prefs ->
            prefs[KEY_FIXED_CITY_ID] = ContextSettings.CUSTOM_CITY_ID
            prefs[KEY_CUSTOM_CITY_NAME] = name
            prefs[KEY_CUSTOM_LATITUDE] = latitude
            prefs[KEY_CUSTOM_LONGITUDE] = longitude
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }

    companion object {
        const val SYNC_MIRROR_PREFS_NAME = "madoiro_settings_sync_mirror"
        private const val MIRROR_KEY_SEEDED = "mirror_seeded"

        private val KEY_SCENE_MODE = stringPreferencesKey("scene_mode")
        private val KEY_LIGHT_INTENSITY = stringPreferencesKey("light_intensity")
        private val KEY_LIGHT_MOTION = stringPreferencesKey("light_motion")
        private val KEY_BACKGROUND_STYLE = stringPreferencesKey("background_style")
        private val KEY_ACCENT_PREFERENCE = stringPreferencesKey("accent_preference")
        private val KEY_MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        private val KEY_DRAWER_VIEW_MODE = stringPreferencesKey("drawer_view_mode")
        private val KEY_ORIENTATION_LOCK = stringPreferencesKey("orientation_lock")

        private val KEY_SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        private val KEY_WEATHER_LOCATION_MODE = stringPreferencesKey("weather_location_mode")
        private val KEY_FIXED_CITY_ID = stringPreferencesKey("fixed_city_id")
        private val KEY_CUSTOM_CITY_NAME = stringPreferencesKey("custom_city_name")
        private val KEY_CUSTOM_LATITUDE = doublePreferencesKey("custom_latitude")
        private val KEY_CUSTOM_LONGITUDE = doublePreferencesKey("custom_longitude")

        fun create(context: Context): UserSettingsStore {
            val appCtx = context.applicationContext
            val mirrorPrefs = appCtx.getSharedPreferences(SYNC_MIRROR_PREFS_NAME, Context.MODE_PRIVATE)
            return UserSettingsStore(appCtx.madoiroSettingsDataStore, mirrorPrefs)
        }
    }
}
