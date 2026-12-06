package jp.featlis.madoiro.data.prefs

import android.content.Context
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
import jp.featlis.madoiro.domain.model.OitaTransferDisplayMode
import jp.featlis.madoiro.domain.model.SceneMode
import jp.featlis.madoiro.domain.model.SwipeDownAction
import jp.featlis.madoiro.domain.model.TrainDayType
import jp.featlis.madoiro.domain.model.TrainMetadata
import jp.featlis.madoiro.domain.model.WeatherLocationMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val SETTINGS_STORE_NAME = "madoiro_settings"

private val Context.madoiroSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = SETTINGS_STORE_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

data class TempDayTypeOverride(
    val isoDate: String,
    val dayType: TrainDayType,
)

class UserSettingsStore(
    private val dataStore: DataStore<Preferences>,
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
            AppearanceSettings(
                sceneMode = parseEnum(prefs[KEY_SCENE_MODE], SceneMode.AUTO),
                lightIntensity = parseEnum(prefs[KEY_LIGHT_INTENSITY], LightIntensity.MEDIUM),
                lightMotion = parseEnum(prefs[KEY_LIGHT_MOTION], LightMotion.DRIFT),
                backgroundStyle = parseEnum(prefs[KEY_BACKGROUND_STYLE], BackgroundStyle.BEPPU_BAY),
                accentPreference = parseEnum(prefs[KEY_ACCENT_PREFERENCE], AccentPreference.AUTO_WALLPAPER),
                monochromeIcons = prefs[KEY_MONOCHROME_ICONS] ?: false,
                drawerViewMode = parseEnum(prefs[KEY_DRAWER_VIEW_MODE], DrawerViewMode.LIST),
            )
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
                trainAutoPriority = prefs[KEY_TRAIN_AUTO_PRIORITY] ?: true,
                oitaTransferDisplayMode = parseEnum(
                    prefs[KEY_OITA_TRANSFER_DISPLAY_MODE],
                    OitaTransferDisplayMode.DIRECT_GAP_ONLY,
                ),
            )
        }

    val trainMetadata: Flow<TrainMetadata?> = safePrefsFlow
        .map { prefs -> prefs.toTrainMetadata() }

    val tempDayTypeOverride: Flow<TempDayTypeOverride?> = safePrefsFlow
        .map { prefs ->
            val date = prefs[KEY_TEMP_OVERRIDE_DATE]
            val rawType = prefs[KEY_TEMP_OVERRIDE_DAY_TYPE]
            if (date.isNullOrBlank() || rawType.isNullOrBlank()) {
                null
            } else {
                enumValues<TrainDayType>().firstOrNull { it.name == rawType }?.let { dayType ->
                    TempDayTypeOverride(isoDate = date, dayType = dayType)
                }
            }
        }

    suspend fun setSceneMode(mode: SceneMode) {
        dataStore.edit { prefs -> prefs[KEY_SCENE_MODE] = mode.name }
    }

    suspend fun setLightIntensity(intensity: LightIntensity) {
        dataStore.edit { prefs -> prefs[KEY_LIGHT_INTENSITY] = intensity.name }
    }

    suspend fun setLightMotion(motion: LightMotion) {
        dataStore.edit { prefs -> prefs[KEY_LIGHT_MOTION] = motion.name }
    }

    suspend fun setBackgroundStyle(style: BackgroundStyle) {
        dataStore.edit { prefs -> prefs[KEY_BACKGROUND_STYLE] = style.name }
    }

    suspend fun setAccentPreference(preference: AccentPreference) {
        dataStore.edit { prefs -> prefs[KEY_ACCENT_PREFERENCE] = preference.name }
    }

    suspend fun setMonochromeIcons(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_MONOCHROME_ICONS] = enabled }
    }

    suspend fun setDrawerViewMode(mode: DrawerViewMode) {
        dataStore.edit { prefs -> prefs[KEY_DRAWER_VIEW_MODE] = mode.name }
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

    suspend fun setTrainAutoPriority(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_TRAIN_AUTO_PRIORITY] = enabled }
    }

    suspend fun setOitaTransferDisplayMode(mode: OitaTransferDisplayMode) {
        dataStore.edit { prefs -> prefs[KEY_OITA_TRANSFER_DISPLAY_MODE] = mode.name }
    }

    suspend fun setTrainMetadata(metadata: TrainMetadata) {
        dataStore.edit { prefs ->
            prefs[KEY_TRAIN_META_ROUTE] = metadata.route
            prefs[KEY_TRAIN_META_SOURCE] = metadata.source
            prefs[KEY_TRAIN_META_FETCHED_AT] = metadata.fetchedAt
            prefs[KEY_TRAIN_META_NOTES] = metadata.notes
        }
    }

    suspend fun getTrainMetadataSnapshot(): TrainMetadata? {
        return safePrefsFlow.first().toTrainMetadata()
    }

    suspend fun setTempDayTypeOverride(isoDate: String, dayType: TrainDayType) {
        dataStore.edit { prefs ->
            prefs[KEY_TEMP_OVERRIDE_DATE] = isoDate
            prefs[KEY_TEMP_OVERRIDE_DAY_TYPE] = dayType.name
        }
    }

    suspend fun clearTempDayTypeOverride() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_TEMP_OVERRIDE_DATE)
            prefs.remove(KEY_TEMP_OVERRIDE_DAY_TYPE)
        }
    }

    private fun Preferences.toTrainMetadata(): TrainMetadata? {
        val route = this[KEY_TRAIN_META_ROUTE] ?: return null
        val source = this[KEY_TRAIN_META_SOURCE] ?: return null
        val fetchedAt = this[KEY_TRAIN_META_FETCHED_AT] ?: return null
        val notes = this[KEY_TRAIN_META_NOTES] ?: ""
        return TrainMetadata(
            route = route,
            source = source,
            fetchedAt = fetchedAt,
            notes = notes,
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }

    companion object {
        private val KEY_SCENE_MODE = stringPreferencesKey("scene_mode")
        private val KEY_LIGHT_INTENSITY = stringPreferencesKey("light_intensity")
        private val KEY_LIGHT_MOTION = stringPreferencesKey("light_motion")
        private val KEY_BACKGROUND_STYLE = stringPreferencesKey("background_style")
        private val KEY_ACCENT_PREFERENCE = stringPreferencesKey("accent_preference")
        private val KEY_MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        private val KEY_DRAWER_VIEW_MODE = stringPreferencesKey("drawer_view_mode")

        private val KEY_SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        private val KEY_WEATHER_LOCATION_MODE = stringPreferencesKey("weather_location_mode")
        private val KEY_FIXED_CITY_ID = stringPreferencesKey("fixed_city_id")
        private val KEY_CUSTOM_CITY_NAME = stringPreferencesKey("custom_city_name")
        private val KEY_CUSTOM_LATITUDE = doublePreferencesKey("custom_latitude")
        private val KEY_CUSTOM_LONGITUDE = doublePreferencesKey("custom_longitude")
        private val KEY_TRAIN_AUTO_PRIORITY = booleanPreferencesKey("train_auto_priority")
        private val KEY_OITA_TRANSFER_DISPLAY_MODE = stringPreferencesKey("oita_transfer_display_mode")

        private val KEY_TRAIN_META_ROUTE = stringPreferencesKey("train_meta_route")
        private val KEY_TRAIN_META_SOURCE = stringPreferencesKey("train_meta_source")
        private val KEY_TRAIN_META_FETCHED_AT = stringPreferencesKey("train_meta_fetched_at")
        private val KEY_TRAIN_META_NOTES = stringPreferencesKey("train_meta_notes")

        private val KEY_TEMP_OVERRIDE_DATE = stringPreferencesKey("temp_override_date")
        private val KEY_TEMP_OVERRIDE_DAY_TYPE = stringPreferencesKey("temp_override_day_type")

        fun create(context: Context): UserSettingsStore {
            return UserSettingsStore(context.applicationContext.madoiroSettingsDataStore)
        }
    }
}
