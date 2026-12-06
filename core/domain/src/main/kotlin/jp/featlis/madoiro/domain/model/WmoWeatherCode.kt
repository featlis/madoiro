package jp.featlis.madoiro.domain.model

enum class WeatherIconKind {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    RAIN,
    SNOW,
    STORM,
}

data class WmoWeatherDescription(
    val code: Int,
    val labelJa: String,
    val iconKind: WeatherIconKind,
)

object WmoWeatherCode {
    fun describe(code: Int): WmoWeatherDescription {
        return when (code) {
            0 -> WmoWeatherDescription(code, "快晴", WeatherIconKind.CLEAR)
            1, 2 -> WmoWeatherDescription(code, "晴", WeatherIconKind.PARTLY_CLOUDY)
            3 -> WmoWeatherDescription(code, "曇", WeatherIconKind.CLOUDY)
            45, 48 -> WmoWeatherDescription(code, "霧", WeatherIconKind.CLOUDY)
            in 51..57 -> WmoWeatherDescription(code, "霧雨", WeatherIconKind.RAIN)
            in 61..67, in 80..82 -> WmoWeatherDescription(code, "雨", WeatherIconKind.RAIN)
            in 71..77, 85, 86 -> WmoWeatherDescription(code, "雪", WeatherIconKind.SNOW)
            in 95..99 -> WmoWeatherDescription(code, "雷雨", WeatherIconKind.STORM)
            else -> WmoWeatherDescription(code, "曇", WeatherIconKind.CLOUDY)
        }
    }
}
