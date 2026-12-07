package jp.featlis.madoiro.domain.model

data class AppearanceSettings(
    val sceneMode: SceneMode = SceneMode.AUTO,
    val lightIntensity: LightIntensity = LightIntensity.MEDIUM,
    val lightMotion: LightMotion = LightMotion.DRIFT,
    val lightColorMode: LightColorMode = LightColorMode.TIME_SCENE,
    val ambientClockEmphasis: Boolean = true,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.BEPPU_BAY,
    val accentPreference: AccentPreference = AccentPreference.AUTO_WALLPAPER,
    val monochromeIcons: Boolean = false,
    val drawerViewMode: DrawerViewMode = DrawerViewMode.LIST,
    val homeFavoritesViewMode: HomeFavoritesViewMode = HomeFavoritesViewMode.LIST,
    val orientationLock: OrientationLockMode = OrientationLockMode.AUTO,
    val wallpaperBrightness: Float = 0f,
    val wallpaperOverlayOpacity: Float = 0.50f,
)
