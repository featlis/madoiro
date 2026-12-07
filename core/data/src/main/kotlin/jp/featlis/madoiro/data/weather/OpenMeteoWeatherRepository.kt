package jp.featlis.madoiro.data.weather

import android.content.Context
import jp.featlis.madoiro.data.db.MadoiroDao
import jp.featlis.madoiro.data.db.MadoiroDatabase
import jp.featlis.madoiro.data.db.WeatherCacheEntity
import jp.featlis.madoiro.domain.model.HourlyWeatherItem
import jp.featlis.madoiro.domain.model.WeatherSnapshot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

class OpenMeteoWeatherRepository(
    private val dao: MadoiroDao,
    private val client: OkHttpClient = defaultOkHttpClient(),
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {

    @Serializable
    private data class OpenMeteoCurrentDto(
        val time: String,
        @SerialName("temperature_2m")
        val temperature2m: Double,
        @SerialName("weather_code")
        val weatherCode: Int,
    )

    @Serializable
    private data class OpenMeteoDailyDto(
        @SerialName("temperature_2m_max")
        val temperature2mMax: List<Double> = emptyList(),
        @SerialName("temperature_2m_min")
        val temperature2mMin: List<Double> = emptyList(),
    )

    @Serializable
    private data class OpenMeteoHourlyDto(
        val time: List<String> = emptyList(),
        @SerialName("temperature_2m")
        val temperature2m: List<Double?> = emptyList(),
        @SerialName("precipitation_probability")
        val precipitationProbability: List<Int?> = emptyList(),
        @SerialName("weather_code")
        val weatherCode: List<Int?> = emptyList(),
    )

    @Serializable
    private data class OpenMeteoResponseDto(
        val current: OpenMeteoCurrentDto,
        val daily: OpenMeteoDailyDto,
        val hourly: OpenMeteoHourlyDto,
    )

    @Serializable
    private data class CachedHourlyDto(
        val hourLabel: String,
        val temperatureC: Double,
        val precipitationProbability: Int,
        val weatherCode: Int,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val inFlightMutex = Mutex()
    private val inFlightCalls = HashMap<String, CompletableDeferred<FetchResult?>>()

    fun observeCachedWeather(): Flow<WeatherSnapshot?> {
        return dao.observeWeatherCache().map { entity ->
            entity?.toSnapshot(isFromCacheFallback = false)
        }
    }

    suspend fun getWeather(
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        forceManual: Boolean = false,
    ): WeatherSnapshot? {
        val cached = dao.getWeatherCache()
        val now = clockMs()
        val sameLocation = cached != null &&
            abs(cached.latitude - latitude) < LOCATION_EPSILON_DEG &&
            abs(cached.longitude - longitude) < LOCATION_EPSILON_DEG &&
            cached.locationLabel == locationLabel
        val ageMs = if (cached != null) now - cached.fetchedAtMs else Long.MAX_VALUE

        if (!forceManual && sameLocation && ageMs in 0L until AUTO_REFRESH_TTL_MS) {
            return cached!!.toSnapshot(isFromCacheFallback = false)
        }
        if (forceManual && sameLocation && ageMs in 0L until MANUAL_COOLDOWN_MS) {
            return cached!!.toSnapshot(isFromCacheFallback = false)
        }

        val requestKey = "${(latitude * 100.0).roundToInt()}_${(longitude * 100.0).roundToInt()}_$locationLabel"
        val fetched = fetchCoalesced(
            requestKey = requestKey,
            latitude = latitude,
            longitude = longitude,
            locationLabel = locationLabel,
            nowMs = now,
        )

        if (fetched != null) {
            runCatching { dao.upsertWeatherCache(fetched.entity) }
            return fetched.snapshot
        }

        val fallbackSameLocation = cached != null &&
            abs(cached.latitude - latitude) <= FALLBACK_MAX_DELTA_DEG &&
            abs(cached.longitude - longitude) <= FALLBACK_MAX_DELTA_DEG &&
            cached.locationLabel == locationLabel
        return if (fallbackSameLocation) {
            cached!!.toSnapshot(isFromCacheFallback = true)
        } else {
            null
        }
    }

    private suspend fun fetchCoalesced(
        requestKey: String,
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        nowMs: Long,
    ): FetchResult? {
        var existing: CompletableDeferred<FetchResult?>? = null
        var created: CompletableDeferred<FetchResult?>? = null
        inFlightMutex.withLock {
            existing = inFlightCalls[requestKey]
            if (existing == null) {
                created = CompletableDeferred()
                inFlightCalls[requestKey] = created!!
            }
        }
        existing?.let { return it.await() }

        val owned = created!!
        var result: FetchResult? = null
        try {
            result = runCatching {
                fetchRemote(
                    latitude = latitude,
                    longitude = longitude,
                    locationLabel = locationLabel,
                    nowMs = nowMs,
                )
            }.getOrNull()
            owned.complete(result)
            return result
        } finally {
            if (!owned.isCompleted) {
                owned.complete(result)
            }
            inFlightMutex.withLock {
                if (inFlightCalls[requestKey] === owned) {
                    inFlightCalls.remove(requestKey)
                }
            }
        }
    }

    private suspend fun fetchRemote(
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        nowMs: Long,
    ): FetchResult = withContext(Dispatchers.IO) {
        val url = baseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("latitude", latitude.toString())
            .addQueryParameter("longitude", longitude.toString())
            .addQueryParameter("current", "temperature_2m,weather_code")
            .addQueryParameter("daily", "temperature_2m_max,temperature_2m_min")
            .addQueryParameter("hourly", "temperature_2m,precipitation_probability,weather_code")
            .addQueryParameter("forecast_days", "2")
            .addQueryParameter("timezone", "auto")
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Open-Meteo HTTP ${response.code}")
            }
            val body = response.body?.string() ?: error("Empty Open-Meteo response")
            val dto = json.decodeFromString<OpenMeteoResponseDto>(body)

            val hourlyAll = dto.hourly.time.indices.map { i ->
                val rawTime = dto.hourly.time[i]
                val hourLabel = rawTime.substringAfter('T', rawTime).take(5)
                HourlyWeatherItem(
                    hourLabel = hourLabel,
                    temperatureC = dto.hourly.temperature2m.getOrNull(i) ?: dto.current.temperature2m,
                    precipitationProbability = dto.hourly.precipitationProbability.getOrNull(i) ?: 0,
                    weatherCode = dto.hourly.weatherCode.getOrNull(i) ?: dto.current.weatherCode,
                )
            }
            val currentHourPrefix = dto.current.time.take(13) + ":00"
            val startIndex = dto.hourly.time.indexOfFirst { it >= currentHourPrefix }
                .let { if (it >= 0) it else 0 }
            val selectedHourly = hourlyAll.drop(startIndex).take(6).ifEmpty {
                hourlyAll.takeLast(6)
            }

            val maxTemp = dto.daily.temperature2mMax.firstOrNull() ?: dto.current.temperature2m
            val minTemp = dto.daily.temperature2mMin.firstOrNull() ?: dto.current.temperature2m

            val cachedHourlyDtos = selectedHourly.map {
                CachedHourlyDto(
                    hourLabel = it.hourLabel,
                    temperatureC = it.temperatureC,
                    precipitationProbability = it.precipitationProbability,
                    weatherCode = it.weatherCode,
                )
            }
            val entity = WeatherCacheEntity(
                id = 1,
                locationLabel = locationLabel,
                latitude = latitude,
                longitude = longitude,
                temperatureC = dto.current.temperature2m,
                weatherCode = dto.current.weatherCode,
                tempMaxC = maxTemp,
                tempMinC = minTemp,
                hourlyJson = json.encodeToString(cachedHourlyDtos),
                fetchedAtMs = nowMs,
            )
            val snapshot = WeatherSnapshot(
                locationLabel = locationLabel,
                temperatureC = dto.current.temperature2m,
                weatherCode = dto.current.weatherCode,
                tempMaxC = maxTemp,
                tempMinC = minTemp,
                hourly = selectedHourly,
                fetchedAtMs = nowMs,
                isFromCacheFallback = false,
            )
            FetchResult(entity = entity, snapshot = snapshot)
        }
    }

    private fun WeatherCacheEntity.toSnapshot(isFromCacheFallback: Boolean): WeatherSnapshot {
        val hourlyItems = runCatching {
            json.decodeFromString<List<CachedHourlyDto>>(hourlyJson).map {
                HourlyWeatherItem(
                    hourLabel = it.hourLabel,
                    temperatureC = it.temperatureC,
                    precipitationProbability = it.precipitationProbability,
                    weatherCode = it.weatherCode,
                )
            }
        }.getOrDefault(emptyList())

        return WeatherSnapshot(
            locationLabel = locationLabel,
            temperatureC = temperatureC,
            weatherCode = weatherCode,
            tempMaxC = tempMaxC,
            tempMinC = tempMinC,
            hourly = hourlyItems,
            fetchedAtMs = fetchedAtMs,
            isFromCacheFallback = isFromCacheFallback,
        )
    }

    private data class FetchResult(
        val entity: WeatherCacheEntity,
        val snapshot: WeatherSnapshot,
    )

    companion object {
        const val DEFAULT_BASE_URL = "https://api.open-meteo.com/v1/forecast"
        const val AUTO_REFRESH_TTL_MS = 30 * 60_000L
        const val MANUAL_COOLDOWN_MS = 60_000L
        private const val LOCATION_EPSILON_DEG = 0.05
        private const val FALLBACK_MAX_DELTA_DEG = 0.15

        fun create(context: Context): OpenMeteoWeatherRepository {
            val db = MadoiroDatabase.getInstance(context.applicationContext)
            return OpenMeteoWeatherRepository(dao = db.madoiroDao())
        }

        fun defaultOkHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .build()
        }
    }
}
