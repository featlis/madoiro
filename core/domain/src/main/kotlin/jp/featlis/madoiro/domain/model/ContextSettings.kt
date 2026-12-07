package jp.featlis.madoiro.domain.model

enum class SwipeDownAction {
    NEXT_STEP_DETAIL,
    SEARCH,
    DISABLED,
}

enum class WeatherLocationMode {
    FIXED_CITY,
    CURRENT_LOCATION,
}

data class FixedCityPreset(
    val id: String,
    val nameJa: String,
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(nameJa.isNotBlank()) { "City name must not be blank" }
        require(latitude.isFinite() && latitude in -90.0..90.0) { "latitude must be in -90..90" }
        require(longitude.isFinite() && longitude in -180.0..180.0) { "longitude must be in -180..180" }
    }
}

object FixedCityPresets {
    const val DEFAULT_ID = "tokyo"

    val TOKYO = FixedCityPreset("tokyo", "東京都", 35.6762, 139.6503)
    val OSAKA = FixedCityPreset("osaka", "大阪市", 34.6937, 135.5023)
    val NAGOYA = FixedCityPreset("nagoya", "名古屋市", 35.1815, 136.9066)
    val FUKUOKA = FixedCityPreset("fukuoka", "福岡市", 33.5902, 130.4017)
    val SAPPORO = FixedCityPreset("sapporo", "札幌市", 43.0618, 141.3545)
    val SENDAI = FixedCityPreset("sendai", "仙台市", 38.2682, 140.8694)
    val HIROSHIMA = FixedCityPreset("hiroshima", "広島市", 34.3853, 132.4553)
    val NAHA = FixedCityPreset("naha", "那覇市", 26.2124, 127.6809)
    val OITA = FixedCityPreset("oita", "大分市", 33.2382, 131.6126)
    val BEPPU = FixedCityPreset("beppu", "大分県別府市", 33.2795, 131.5008)

    val ALL: List<FixedCityPreset> = listOf(
        TOKYO,
        OSAKA,
        NAGOYA,
        FUKUOKA,
        SAPPORO,
        SENDAI,
        HIROSHIMA,
        NAHA,
        OITA,
        BEPPU,
    )

    fun findById(id: String): FixedCityPreset {
        return ALL.firstOrNull { it.id == id } ?: TOKYO
    }
}

data class ContextSettings(
    val swipeDownAction: SwipeDownAction = SwipeDownAction.NEXT_STEP_DETAIL,
    val weatherLocationMode: WeatherLocationMode = WeatherLocationMode.FIXED_CITY,
    val fixedCityId: String = FixedCityPresets.DEFAULT_ID,
    val customCityName: String? = null,
    val customLatitude: Double? = null,
    val customLongitude: Double? = null,
) {
    fun resolveFixedCity(): FixedCityPreset {
        if (customCityName != null && customLatitude != null && customLongitude != null && fixedCityId == CUSTOM_CITY_ID) {
            return FixedCityPreset(
                id = CUSTOM_CITY_ID,
                nameJa = customCityName,
                latitude = customLatitude,
                longitude = customLongitude,
            )
        }
        return FixedCityPresets.findById(fixedCityId)
    }

    companion object {
        const val CUSTOM_CITY_ID = "custom"
    }
}
