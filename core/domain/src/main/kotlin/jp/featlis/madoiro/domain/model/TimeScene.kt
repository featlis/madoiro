package jp.featlis.madoiro.domain.model

enum class TimeScene(
    val startMinuteOfDay: Int,
    val isLight: Boolean,
) {
    DAWN(startMinuteOfDay = 300, isLight = false),
    MORNING(startMinuteOfDay = 390, isLight = true),
    DAY(startMinuteOfDay = 600, isLight = true),
    EVENING(startMinuteOfDay = 960, isLight = false),
    NIGHT(startMinuteOfDay = 1110, isLight = false),
}

enum class SceneMode {
    AUTO,
    DAWN,
    MORNING,
    DAY,
    EVENING,
    NIGHT,
}
