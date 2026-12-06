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

enum class OitaTransferDisplayMode {
    DIRECT_GAP_ONLY,
    ALWAYS_CHRONOLOGICAL,
    DETAIL_SHEET_ONLY,
}

data class FixedCityPreset(
    val id: String,
    val nameJa: String,
    val latitude: Double,
    val longitude: Double,
)

object FixedCityPresets {
    const val DEFAULT_ID = "beppu"

    val BEPPU = FixedCityPreset("beppu", "大分県別府市", 33.2795, 131.5008)
    val OITA = FixedCityPreset("oita", "大分市", 33.2382, 131.6126)
    val FUKUOKA = FixedCityPreset("fukuoka", "福岡市", 33.5902, 130.4017)
    val TOKYO = FixedCityPreset("tokyo", "東京都", 35.6762, 139.6503)
    val OSAKA = FixedCityPreset("osaka", "大阪市", 34.6937, 135.5023)
    val NAGOYA = FixedCityPreset("nagoya", "名古屋市", 35.1815, 136.9066)
    val SAPPORO = FixedCityPreset("sapporo", "札幌市", 43.0618, 141.3545)
    val SENDAI = FixedCityPreset("sendai", "仙台市", 38.2682, 140.8694)
    val HIROSHIMA = FixedCityPreset("hiroshima", "広島市", 34.3853, 132.4553)
    val NAHA = FixedCityPreset("naha", "那覇市", 26.2124, 127.6809)

    val ALL: List<FixedCityPreset> = listOf(
        BEPPU,
        OITA,
        FUKUOKA,
        TOKYO,
        OSAKA,
        NAGOYA,
        SAPPORO,
        SENDAI,
        HIROSHIMA,
        NAHA,
    )

    fun findById(id: String): FixedCityPreset {
        return ALL.firstOrNull { it.id == id } ?: BEPPU
    }
}

data class ContextSettings(
    val swipeDownAction: SwipeDownAction = SwipeDownAction.NEXT_STEP_DETAIL,
    val weatherLocationMode: WeatherLocationMode = WeatherLocationMode.FIXED_CITY,
    val fixedCityId: String = FixedCityPresets.DEFAULT_ID,
    val customCityName: String? = null,
    val customLatitude: Double? = null,
    val customLongitude: Double? = null,
    val trainAutoPriority: Boolean = true,
    val oitaTransferDisplayMode: OitaTransferDisplayMode = OitaTransferDisplayMode.DIRECT_GAP_ONLY,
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
