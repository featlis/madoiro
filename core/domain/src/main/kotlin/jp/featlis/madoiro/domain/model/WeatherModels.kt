package jp.featlis.madoiro.domain.model

data class HourlyWeatherItem(
    val hourLabel: String,
    val temperatureC: Double,
    val precipitationProbability: Int,
    val weatherCode: Int,
) {
    init {
        require(temperatureC.isFinite()) { "temperatureC must be finite" }
        require(precipitationProbability in 0..100) { "precipitationProbability must be in 0..100" }
    }
}

data class WeatherSnapshot(
    val locationLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val hourly: List<HourlyWeatherItem>,
    val fetchedAtMs: Long,
    val isFromCacheFallback: Boolean = false,
) {
    init {
        require(temperatureC.isFinite() && tempMaxC.isFinite() && tempMinC.isFinite()) {
            "Weather temperatures must be finite"
        }
        require(fetchedAtMs >= 0L) { "fetchedAtMs must be non-negative" }
    }
}
