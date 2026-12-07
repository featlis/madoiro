package jp.featlis.madoiro.data.prefs

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.ContextSettings
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.FixedCityPresets
import jp.featlis.madoiro.domain.model.HomeFavoritesViewMode
import jp.featlis.madoiro.domain.model.LightColorMode
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.OrientationLockMode
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.SwipeDownAction
import jp.featlis.madoiro.domain.model.WeatherLocationMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

private const val SETTINGS_STORE_NAME = "madoiro_settings"

@Volatile
private var registeredMirrorPrefs: SharedPreferences? = null

class UserSettingsStore(
    private val dataStore: DataStore<Preferences>,
    private val syncMirrorPrefs: SharedPreferences? = null,
) {
    private val hasSyncedAppearanceMirror = AtomicBoolean(false)
    private val hasSyncedGuideMirror = AtomicBoolean(false)

    private val safePrefsFlow: Flow<Preferences> = dataStore.data
        .catch { error ->
            if (error is IOException || error is CorruptionException) {
                syncMirrorPrefs?.edit()?.clear()?.apply()
                emit(emptyPreferences())
            } else {
                throw error
            }
        }

    val appearanceSettings: Flow<AppearanceSettings> = safePrefsFlow
        .map { prefs ->
            val brightness = (safeGet(prefs, KEY_WALLPAPER_BRIGHTNESS) ?: 0f)
                .let { if (it.isFinite()) it.coerceIn(-0.50f, 0.50f) else 0f }
            val overlayOpacity = (safeGet(prefs, KEY_WALLPAPER_OVERLAY_OPACITY) ?: 0.50f)
                .let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0.50f }
            val resolved = AppearanceSettings(
                sceneMode = parseEnum(safeGet(prefs, KEY_SCENE_MODE), SceneMode.AUTO),
                lightIntensity = parseEnum(safeGet(prefs, KEY_LIGHT_INTENSITY), LightIntensity.MEDIUM),
                lightMotion = parseEnum(safeGet(prefs, KEY_LIGHT_MOTION), LightMotion.DRIFT),
                lightColorMode = parseEnum(safeGet(prefs, KEY_LIGHT_COLOR_MODE), LightColorMode.TIME_SCENE),
                ambientClockEmphasis = safeGet(prefs, KEY_AMBIENT_CLOCK_EMPHASIS) ?: true,
                backgroundStyle = parseEnum(safeGet(prefs, KEY_BACKGROUND_STYLE), BackgroundStyle.BEPPU_BAY),
                accentPreference = parseEnum(safeGet(prefs, KEY_ACCENT_PREFERENCE), AccentPreference.AUTO_WALLPAPER),
                monochromeIcons = safeGet(prefs, KEY_MONOCHROME_ICONS) ?: false,
                drawerViewMode = parseEnum(safeGet(prefs, KEY_DRAWER_VIEW_MODE), DrawerViewMode.LIST),
                homeFavoritesViewMode = parseEnum(safeGet(prefs, KEY_HOME_FAVORITES_VIEW_MODE), HomeFavoritesViewMode.LIST),
                orientationLock = parseEnum(safeGet(prefs, KEY_ORIENTATION_LOCK), OrientationLockMode.AUTO),
                wallpaperBrightness = brightness,
                wallpaperOverlayOpacity = overlayOpacity,
            )
            if (syncMirrorPrefs != null &&
                (hasSyncedAppearanceMirror.compareAndSet(false, true) || !safeMirrorBool(syncMirrorPrefs, MIRROR_KEY_SEEDED, false))
            ) {
                writeAppearanceMirror(resolved)
            }
            resolved
        }

    val contextSettings: Flow<ContextSettings> = safePrefsFlow
        .map { prefs ->
            ContextSettings(
                swipeDownAction = parseEnum(safeGet(prefs, KEY_SWIPE_DOWN_ACTION), SwipeDownAction.NEXT_STEP_DETAIL),
                weatherLocationMode = parseEnum(safeGet(prefs, KEY_WEATHER_LOCATION_MODE), WeatherLocationMode.FIXED_CITY),
                fixedCityId = safeGet(prefs, KEY_FIXED_CITY_ID) ?: FixedCityPresets.DEFAULT_ID,
                customCityName = safeGet(prefs, KEY_CUSTOM_CITY_NAME),
                customLatitude = safeGet(prefs, KEY_CUSTOM_LATITUDE),
                customLongitude = safeGet(prefs, KEY_CUSTOM_LONGITUDE),
            )
        }

    val hasSkippedDefaultHomeGuide: Flow<Boolean> = safePrefsFlow
        .map { prefs ->
            val resolved = safeGet(prefs, KEY_SKIPPED_DEFAULT_HOME_GUIDE) ?: false
            if (syncMirrorPrefs != null &&
                (hasSyncedGuideMirror.compareAndSet(false, true) || !syncMirrorPrefs.contains(KEY_SKIPPED_DEFAULT_HOME_GUIDE.name))
            ) {
                syncMirrorPrefs.edit().putBoolean(KEY_SKIPPED_DEFAULT_HOME_GUIDE.name, resolved).apply()
            }
            resolved
        }

    val suppressHideAppGuide: Flow<Boolean> = safePrefsFlow
        .map { prefs -> safeGet(prefs, KEY_SUPPRESS_HIDE_APP_GUIDE) ?: false }

    fun readInitialAppearanceSync(): AppearanceSettings {
        val prefs = syncMirrorPrefs ?: return AppearanceSettings()
        val brightness = safeMirrorFloat(prefs, KEY_WALLPAPER_BRIGHTNESS.name, 0f)
            .let { if (it.isFinite()) it.coerceIn(-0.50f, 0.50f) else 0f }
        val overlayOpacity = safeMirrorFloat(prefs, KEY_WALLPAPER_OVERLAY_OPACITY.name, 0.50f)
            .let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0.50f }
        return AppearanceSettings(
            sceneMode = parseEnum(safeMirrorString(prefs, KEY_SCENE_MODE.name), SceneMode.AUTO),
            lightIntensity = parseEnum(safeMirrorString(prefs, KEY_LIGHT_INTENSITY.name), LightIntensity.MEDIUM),
            lightMotion = parseEnum(safeMirrorString(prefs, KEY_LIGHT_MOTION.name), LightMotion.DRIFT),
            lightColorMode = parseEnum(safeMirrorString(prefs, KEY_LIGHT_COLOR_MODE.name), LightColorMode.TIME_SCENE),
            ambientClockEmphasis = safeMirrorBool(prefs, KEY_AMBIENT_CLOCK_EMPHASIS.name, true),
            backgroundStyle = parseEnum(safeMirrorString(prefs, KEY_BACKGROUND_STYLE.name), BackgroundStyle.BEPPU_BAY),
            accentPreference = parseEnum(safeMirrorString(prefs, KEY_ACCENT_PREFERENCE.name), AccentPreference.AUTO_WALLPAPER),
            monochromeIcons = safeMirrorBool(prefs, KEY_MONOCHROME_ICONS.name, false),
            drawerViewMode = parseEnum(safeMirrorString(prefs, KEY_DRAWER_VIEW_MODE.name), DrawerViewMode.LIST),
            homeFavoritesViewMode = parseEnum(safeMirrorString(prefs, KEY_HOME_FAVORITES_VIEW_MODE.name), HomeFavoritesViewMode.LIST),
            orientationLock = parseEnum(safeMirrorString(prefs, KEY_ORIENTATION_LOCK.name), OrientationLockMode.AUTO),
            wallpaperBrightness = brightness,
            wallpaperOverlayOpacity = overlayOpacity,
        )
    }

    fun readHasSkippedDefaultHomeGuideSync(): Boolean {
        val prefs = syncMirrorPrefs ?: return false
        return safeMirrorBool(prefs, KEY_SKIPPED_DEFAULT_HOME_GUIDE.name, false)
    }

    @SuppressLint("ApplySharedPref")
    suspend fun clearAll() {
        syncMirrorPrefs?.edit()?.clear()?.commit()
        dataStore.edit { prefs -> prefs.clear() }
        hasSyncedAppearanceMirror.set(false)
        hasSyncedGuideMirror.set(false)
    }

    private inline fun <reified T> safeGet(prefs: Preferences, key: Preferences.Key<T>): T? {
        return runCatching { prefs[key] as? T }.getOrNull()
    }

    private fun safeMirrorString(prefs: SharedPreferences, key: String): String? {
        return runCatching { prefs.getString(key, null) }.getOrNull()
    }

    private fun safeMirrorBool(prefs: SharedPreferences, key: String, default: Boolean): Boolean {
        return runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)
    }

    private fun safeMirrorFloat(prefs: SharedPreferences, key: String, default: Float): Float {
        return runCatching { prefs.getFloat(key, default) }.getOrDefault(default)
    }

    suspend fun setHasSkippedDefaultHomeGuide(skipped: Boolean) {
        syncMirrorPrefs?.edit()?.putBoolean(KEY_SKIPPED_DEFAULT_HOME_GUIDE.name, skipped)?.apply()
        dataStore.edit { prefs -> prefs[KEY_SKIPPED_DEFAULT_HOME_GUIDE] = skipped }
    }

    suspend fun setSuppressHideAppGuide(suppress: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_SUPPRESS_HIDE_APP_GUIDE] = suppress }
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

    suspend fun setHomeFavoritesViewMode(mode: HomeFavoritesViewMode) {
        syncMirrorPrefs?.edit()?.putString(KEY_HOME_FAVORITES_VIEW_MODE.name, mode.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_HOME_FAVORITES_VIEW_MODE] = mode.name }
    }

    suspend fun setOrientationLock(mode: OrientationLockMode) {
        syncMirrorPrefs?.edit()?.putString(KEY_ORIENTATION_LOCK.name, mode.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_ORIENTATION_LOCK] = mode.name }
    }

    suspend fun setLightColorMode(mode: LightColorMode) {
        syncMirrorPrefs?.edit()?.putString(KEY_LIGHT_COLOR_MODE.name, mode.name)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_LIGHT_COLOR_MODE] = mode.name }
    }

    suspend fun setAmbientClockEmphasis(enabled: Boolean) {
        syncMirrorPrefs?.edit()?.putBoolean(KEY_AMBIENT_CLOCK_EMPHASIS.name, enabled)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_AMBIENT_CLOCK_EMPHASIS] = enabled }
    }

    suspend fun setWallpaperBrightness(brightness: Float) {
        val clamped = brightness.coerceIn(-0.50f, 0.50f)
        syncMirrorPrefs?.edit()?.putFloat(KEY_WALLPAPER_BRIGHTNESS.name, clamped)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_WALLPAPER_BRIGHTNESS] = clamped }
    }

    suspend fun setWallpaperOverlayOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        syncMirrorPrefs?.edit()?.putFloat(KEY_WALLPAPER_OVERLAY_OPACITY.name, clamped)?.putBoolean(MIRROR_KEY_SEEDED, true)?.apply()
        dataStore.edit { prefs -> prefs[KEY_WALLPAPER_OVERLAY_OPACITY] = clamped }
    }

    private fun writeAppearanceMirror(settings: AppearanceSettings) {
        syncMirrorPrefs?.edit()
            ?.putString(KEY_SCENE_MODE.name, settings.sceneMode.name)
            ?.putString(KEY_LIGHT_INTENSITY.name, settings.lightIntensity.name)
            ?.putString(KEY_LIGHT_MOTION.name, settings.lightMotion.name)
            ?.putString(KEY_LIGHT_COLOR_MODE.name, settings.lightColorMode.name)
            ?.putBoolean(KEY_AMBIENT_CLOCK_EMPHASIS.name, settings.ambientClockEmphasis)
            ?.putString(KEY_BACKGROUND_STYLE.name, settings.backgroundStyle.name)
            ?.putString(KEY_ACCENT_PREFERENCE.name, settings.accentPreference.name)
            ?.putBoolean(KEY_MONOCHROME_ICONS.name, settings.monochromeIcons)
            ?.putString(KEY_DRAWER_VIEW_MODE.name, settings.drawerViewMode.name)
            ?.putString(KEY_HOME_FAVORITES_VIEW_MODE.name, settings.homeFavoritesViewMode.name)
            ?.putString(KEY_ORIENTATION_LOCK.name, settings.orientationLock.name)
            ?.putFloat(KEY_WALLPAPER_BRIGHTNESS.name, settings.wallpaperBrightness)
            ?.putFloat(KEY_WALLPAPER_OVERLAY_OPACITY.name, settings.wallpaperOverlayOpacity)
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

    suspend fun setCustomCity(name: String, latitude: Double, longitude: Double): Boolean {
        val trimmed = name.trim()
        if (trimmed.isBlank() ||
            !latitude.isFinite() ||
            latitude !in -90.0..90.0 ||
            !longitude.isFinite() ||
            longitude !in -180.0..180.0
        ) {
            return false
        }
        dataStore.edit { prefs ->
            prefs[KEY_FIXED_CITY_ID] = ContextSettings.CUSTOM_CITY_ID
            prefs[KEY_CUSTOM_CITY_NAME] = trimmed
            prefs[KEY_CUSTOM_LATITUDE] = latitude
            prefs[KEY_CUSTOM_LONGITUDE] = longitude
        }
        return true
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
        private val KEY_LIGHT_COLOR_MODE = stringPreferencesKey("light_color_mode")
        private val KEY_AMBIENT_CLOCK_EMPHASIS = booleanPreferencesKey("ambient_clock_emphasis")
        private val KEY_BACKGROUND_STYLE = stringPreferencesKey("background_style")
        private val KEY_ACCENT_PREFERENCE = stringPreferencesKey("accent_preference")
        private val KEY_MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        private val KEY_DRAWER_VIEW_MODE = stringPreferencesKey("drawer_view_mode")
        private val KEY_HOME_FAVORITES_VIEW_MODE = stringPreferencesKey("home_favorites_view_mode")
        private val KEY_ORIENTATION_LOCK = stringPreferencesKey("orientation_lock")
        private val KEY_WALLPAPER_BRIGHTNESS = floatPreferencesKey("wallpaper_brightness")
        private val KEY_WALLPAPER_OVERLAY_OPACITY = floatPreferencesKey("wallpaper_overlay_opacity")

        private val KEY_SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        private val KEY_WEATHER_LOCATION_MODE = stringPreferencesKey("weather_location_mode")
        private val KEY_FIXED_CITY_ID = stringPreferencesKey("fixed_city_id")
        private val KEY_CUSTOM_CITY_NAME = stringPreferencesKey("custom_city_name")
        private val KEY_CUSTOM_LATITUDE = doublePreferencesKey("custom_latitude")
        private val KEY_CUSTOM_LONGITUDE = doublePreferencesKey("custom_longitude")
        private val KEY_SKIPPED_DEFAULT_HOME_GUIDE = booleanPreferencesKey("skipped_default_home_guide")
        private val KEY_SUPPRESS_HIDE_APP_GUIDE = booleanPreferencesKey("suppress_hide_app_guide")

        private val dataStoresByPath = ConcurrentHashMap<String, DataStore<Preferences>>()

        @SuppressLint("ApplySharedPref")
        fun createCorruptionHandler(
            mirrorPrefsProvider: () -> SharedPreferences?,
        ): ReplaceFileCorruptionHandler<Preferences> {
            return ReplaceFileCorruptionHandler {
                mirrorPrefsProvider()?.edit()?.clear()?.commit()
                emptyPreferences()
            }
        }

        fun create(context: Context): UserSettingsStore {
            val appCtx = context.applicationContext
            val mirrorPrefs = appCtx.getSharedPreferences(SYNC_MIRROR_PREFS_NAME, Context.MODE_PRIVATE)
            registeredMirrorPrefs = mirrorPrefs
            val storeFile = File(appCtx.filesDir, "datastore/$SETTINGS_STORE_NAME.preferences_pb")
            val dataStore = dataStoresByPath.getOrPut(storeFile.absolutePath) {
                PreferenceDataStoreFactory.create(
                    corruptionHandler = createCorruptionHandler { mirrorPrefs },
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                    produceFile = { storeFile },
                )
            }
            return UserSettingsStore(dataStore, mirrorPrefs)
        }
    }
}
