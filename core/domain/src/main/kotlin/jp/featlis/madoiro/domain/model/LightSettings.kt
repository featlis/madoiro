package jp.featlis.madoiro.domain.model

enum class LightIntensity(val scale: Float) {
    WEAK(0.45f),
    MEDIUM(1.0f),
    STRONG(1.85f),
}

enum class LightColorMode {
    TIME_SCENE,
    FIXED_PRISM,
    FIXED_MORNING,
    FIXED_SEA,
    FIXED_EVENING,
    FIXED_NIGHT,
}

enum class LightMotion {
    DRIFT,
    STATIC,
    OFF,
}

enum class OrientationLockMode {
    AUTO,
    PORTRAIT,
    LANDSCAPE,
}

enum class BackgroundStyle {
    BEPPU_BAY,
    WALLPAPER_PHOTO,
}

enum class AccentPreference {
    AUTO_WALLPAPER,
    MORNING,
    SEA,
    EVENING,
}

enum class AccentPair(
    val lightAccentArgb: Int,
    val darkAccentArgb: Int,
    val lightOnAccentArgb: Int,
    val darkOnAccentArgb: Int,
) {
    MORNING(
        lightAccentArgb = 0xFF9A5A28.toInt(),
        darkAccentArgb = 0xFFE9B872.toInt(),
        lightOnAccentArgb = 0xFFFFFFFF.toInt(),
        darkOnAccentArgb = 0xFF14201B.toInt(),
    ),
    SEA(
        lightAccentArgb = 0xFF256857.toInt(),
        darkAccentArgb = 0xFF6FD1B8.toInt(),
        lightOnAccentArgb = 0xFFFFFFFF.toInt(),
        darkOnAccentArgb = 0xFF14201B.toInt(),
    ),
    EVENING(
        lightAccentArgb = 0xFF9C4257.toInt(),
        darkAccentArgb = 0xFFF099AA.toInt(),
        lightOnAccentArgb = 0xFFFFFFFF.toInt(),
        darkOnAccentArgb = 0xFF14201B.toInt(),
    ),
}
