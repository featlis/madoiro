package jp.featlis.madoiro.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import jp.featlis.madoiro.domain.model.AccentPreference
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.DrawerViewMode
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.SceneMode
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
) {

    val appearanceSettings: Flow<AppearanceSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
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

        fun create(context: Context): UserSettingsStore {
            return UserSettingsStore(context.applicationContext.madoiroSettingsDataStore)
        }
    }
}
