package jp.featlis.madoiro.domain.model

data class HourlyWeatherItem(
    val hourLabel: String,
    val temperatureC: Double,
    val precipitationProbability: Int,
    val weatherCode: Int,
)

data class WeatherSnapshot(
    val locationLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val hourly: List<HourlyWeatherItem>,
    val fetchedAtMs: Long,
    val isFromCacheFallback: Boolean = false,
)
