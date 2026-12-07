package jp.featlis.madoiro.data.weather

import androidx.room.Room
import jp.featlis.madoiro.data.db.MadoiroDatabase
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenMeteoWeatherRepositoryTest {

    private lateinit var database: MadoiroDatabase
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            MadoiroDatabase::class.java,
        ).allowMainThreadQueries().build()
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        database.close()
    }

    private fun sampleOpenMeteoJson(): String = """
        {
          "current": {
            "time": "2026-12-06T08:00",
            "temperature_2m": 14.3,
            "weather_code": 1
          },
          "daily": {
            "temperature_2m_max": [17.2],
            "temperature_2m_min": [6.8]
          },
          "hourly": {
            "time": [
              "2026-12-06T07:00",
              "2026-12-06T08:00",
              "2026-12-06T09:00",
              "2026-12-06T10:00",
              "2026-12-06T11:00",
              "2026-12-06T12:00",
              "2026-12-06T13:00"
            ],
            "temperature_2m": [11.0, 14.3, 15.0, 16.0, 16.8, 17.2, 17.0],
            "precipitation_probability": [0, 10, 10, 20, 15, 5, 0],
            "weather_code": [0, 1, 1, 2, 3, 2, 1]
          }
        }
    """.trimIndent()

    @Test
    fun `parses open-meteo response, caches to Room, enforces TTL and cooldown, and falls back on 500`() = runBlocking {
        var fakeNowMs = 1_000_000_000L
        val repo = OpenMeteoWeatherRepository(
            dao = database.madoiroDao(),
            baseUrl = server.url("/v1/forecast").toString(),
            clockMs = { fakeNowMs },
        )

        // First-ever offline failure with no cache returns null quietly
        server.enqueue(MockResponse().setResponseCode(500))
        val initialOffline = repo.getWeather(33.2795, 131.5008, "大分県別府市", forceManual = false)
        assertNull(initialOffline)
        assertEquals(1, server.requestCount)

        // Success fetch persists to Room
        server.enqueue(MockResponse().setResponseCode(200).setBody(sampleOpenMeteoJson()))
        val fresh = repo.getWeather(33.2795, 131.5008, "大分県別府市", forceManual = false)
        assertNotNull(fresh)
        assertFalse(fresh!!.isFromCacheFallback)
        assertEquals(14.3, fresh.temperatureC, 0.01)
        assertEquals(1, fresh.weatherCode)
        assertEquals(17.2, fresh.tempMaxC, 0.01)
        assertEquals(6.8, fresh.tempMinC, 0.01)
        assertEquals(6, fresh.hourly.size)
        assertEquals("08:00", fresh.hourly.first().hourLabel)
        assertEquals(2, server.requestCount)
        server.takeRequest()
        val fetchedRequest = server.takeRequest()
        assertEquals("2", fetchedRequest.requestUrl?.queryParameter("forecast_days"))
        assertEquals("auto", fetchedRequest.requestUrl?.queryParameter("timezone"))

        // Manual refresh within 60 sec cooldown does NOT hit network
        fakeNowMs += 30_000L
        val manualWithinCooldown = repo.getWeather(33.2795, 131.5008, "大分県別府市", forceManual = true)
        assertNotNull(manualWithinCooldown)
        assertEquals(2, server.requestCount)

        // Auto refresh within 30 min returns cache without HTTP request
        fakeNowMs += 10 * 60_000L
        val cachedAuto = repo.getWeather(33.2795, 131.5008, "大分県別府市", forceManual = false)
        assertNotNull(cachedAuto)
        assertFalse(cachedAuto!!.isFromCacheFallback)
        assertEquals(2, server.requestCount)

        // Advance past 30 min TTL and simulate HTTP 500 -> returns cached fallback
        fakeNowMs += 25 * 60_000L
        server.enqueue(MockResponse().setResponseCode(500))
        val fallback = repo.getWeather(33.2795, 131.5008, "大分県別府市", forceManual = false)
        assertNotNull(fallback)
        assertTrue(fallback!!.isFromCacheFallback)
        assertEquals(14.3, fallback.temperatureC, 0.01)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `late night forecast crosses midnight and returns six full hourly items`() = runBlocking {
        val repo = OpenMeteoWeatherRepository(
            dao = database.madoiroDao(),
            baseUrl = server.url("/v1/forecast").toString(),
            clockMs = { 2_000_000_000L },
        )

        val lateNightJson = """
            {
              "current": {
                "time": "2026-12-06T22:15",
                "temperature_2m": 9.4,
                "weather_code": 2
              },
              "daily": {
                "temperature_2m_max": [15.5, 16.0],
                "temperature_2m_min": [5.2, 6.1]
              },
              "hourly": {
                "time": [
                  "2026-12-06T22:00",
                  "2026-12-06T23:00",
                  "2026-12-07T00:00",
                  "2026-12-07T01:00",
                  "2026-12-07T02:00",
                  "2026-12-07T03:00",
                  "2026-12-07T04:00"
                ],
                "temperature_2m": [9.4, 8.8, 8.1, 7.6, 7.2, 6.8, 6.5],
                "precipitation_probability": [10, 10, 20, 20, 15, 5, 0],
                "weather_code": [2, 2, 3, 3, 1, 1, 0]
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(lateNightJson))
        val snapshot = repo.getWeather(33.2795, 131.5008, "大分県別府市", forceManual = false)
        assertNotNull(snapshot)
        assertEquals(6, snapshot!!.hourly.size)
        assertEquals("22:00", snapshot.hourly.first().hourLabel)
        assertEquals("03:00", snapshot.hourly.last().hourLabel)
        assertEquals(15.5, snapshot.tempMaxC, 0.01)
        assertEquals(5.2, snapshot.tempMinC, 0.01)
    }

    @Test
    fun `handles null hourly precipitation probability, avoids stale location cache offline, and coalesces concurrent fetches`() = runBlocking {
        val repo = OpenMeteoWeatherRepository(
            dao = database.madoiroDao(),
            baseUrl = server.url("/v1/forecast").toString(),
            clockMs = { 3_000_000_000L },
        )

        val jsonWithNulls = """
            {
              "current": { "time": "2026-12-06T08:00", "temperature_2m": 12.0, "weather_code": 1 },
              "daily": { "temperature_2m_max": [16.0], "temperature_2m_min": [6.0] },
              "hourly": {
                "time": ["2026-12-06T08:00", "2026-12-06T09:00"],
                "temperature_2m": [12.0, null],
                "precipitation_probability": [null, 45],
                "weather_code": [1, null]
              }
            }
        """.trimIndent()

        // Concurrent calls for the same location must coalesce into 1 HTTP request
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBodyDelay(80, TimeUnit.MILLISECONDS)
                .setBody(jsonWithNulls),
        )
        val results = listOf(
            async { repo.getWeather(33.28, 131.50, "大分県別府市", forceManual = true) },
            async { repo.getWeather(33.28, 131.50, "大分県別府市", forceManual = true) },
        ).awaitAll()

        assertEquals(1, server.requestCount)
        assertNotNull(results[0])
        assertNotNull(results[1])
        assertEquals(0, results[0]!!.hourly[0].precipitationProbability)
        assertEquals(45, results[0]!!.hourly[1].precipitationProbability)
        assertEquals(12.0, results[0]!!.hourly[1].temperatureC, 0.01)

        // Switching to a distant location while offline must NOT return Beppu cache
        server.enqueue(MockResponse().setResponseCode(500))
        val tokyoOffline = repo.getWeather(35.68, 139.65, "東京都", forceManual = false)
        assertNull(tokyoOffline)
    }
}
