package jp.featlis.madoiro.data.weather

import android.Manifest
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CoarseLocationProviderTest {

    @Test
    fun `rounds last known coordinates to two decimal places`() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        val manager = app.getSystemService(LocationManager::class.java)!!
        val shadowManager = shadowOf(manager)

        val fine = Location(LocationManager.PASSIVE_PROVIDER).apply {
            latitude = 35.67629
            longitude = 139.65031
            time = 10_000L
        }
        shadowManager.setLastKnownLocation(LocationManager.PASSIVE_PROVIDER, fine)

        val provider = CoarseLocationProvider(app, clockMs = { 15_000L })
        val coords = provider.getCoarseCoordinates()
        assertNotNull(coords)
        assertEquals(35.68, coords!!.first, 0.0001)
        assertEquals(139.65, coords.second, 0.0001)
    }

    @Test
    fun `api 28 falls back to requestSingleUpdate when lastKnown is missing and rounds result`() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        val manager = app.getSystemService(LocationManager::class.java)!!
        val shadowManager = shadowOf(manager)
        shadowManager.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)

        val provider = CoarseLocationProvider(app, clockMs = { 50_000L })
        val deferred = async { provider.getCoarseCoordinates() }

        // Allow coroutine to register listener on main looper
        shadowOf(Looper.getMainLooper()).idle()
        val live = Location(LocationManager.NETWORK_PROVIDER).apply {
            latitude = 33.27951
            longitude = 131.50089
            time = 50_000L
        }
        shadowManager.simulateLocation(live)
        shadowOf(Looper.getMainLooper()).idle()

        val coords = deferred.await()
        assertNotNull(coords)
        assertEquals(33.28, coords!!.first, 0.0001)
        assertEquals(131.50, coords.second, 0.0001)
    }
}
