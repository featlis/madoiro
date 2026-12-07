package jp.featlis.madoiro.domain.model

data class AppearanceSettings(
    val sceneMode: SceneMode = SceneMode.AUTO,
    val lightIntensity: LightIntensity = LightIntensity.MEDIUM,
    val lightMotion: LightMotion = LightMotion.DRIFT,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.BEPPU_BAY,
    val accentPreference: AccentPreference = AccentPreference.AUTO_WALLPAPER,
    val monochromeIcons: Boolean = false,
    val drawerViewMode: DrawerViewMode = DrawerViewMode.LIST,
    val orientationLock: OrientationLockMode = OrientationLockMode.AUTO,
)
