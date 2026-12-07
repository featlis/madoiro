package jp.featlis.madoiro.data.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Reads coarse location strictly on-demand in foreground when ACCESS_COARSE_LOCATION is granted.
 * Uses Android platform LocationManager with zero Google Play Services dependency.
 */
class CoarseLocationProvider(
    private val context: Context,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCoarseCoordinates(): Pair<Double, Double>? {
        if (!hasPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null

        val lastKnown = bestRecentLastKnownLocation(manager)
        if (lastKnown != null) {
            return roundCoordinates(lastKnown)
        }

        val provider = pickActiveProvider(manager) ?: return null
        val current = withTimeoutOrNull(CURRENT_LOCATION_TIMEOUT_MS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                requestOneShotLocationApi30(manager, provider)
            } else {
                requestOneShotLocationLegacy(manager, provider)
            }
        }
        if (current != null && isValidCoordinate(current)) {
            return roundCoordinates(current)
        }

        return null
    }

    @SuppressLint("MissingPermission")
    private fun bestRecentLastKnownLocation(manager: LocationManager): Location? {
        val now = clockMs()
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        return providers
            .mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }
            .filter { loc ->
                isValidCoordinate(loc) && (now - loc.time) in 0L..MAX_LAST_KNOWN_AGE_MS
            }
            .maxByOrNull { it.time }
    }

    private fun pickActiveProvider(manager: LocationManager): String? {
        val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
        } else {
            listOf(LocationManager.NETWORK_PROVIDER)
        }
        return candidates.firstOrNull { provider ->
            runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestOneShotLocationApi30(
        manager: LocationManager,
        provider: String,
    ): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            runCatching {
                manager.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (cont.isActive) {
                        cont.resume(location)
                    }
                }
            }.onFailure {
                if (cont.isActive) {
                    cont.resume(null)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private suspend fun requestOneShotLocationLegacy(
        manager: LocationManager,
        provider: String,
    ): Location? {
        return suspendCancellableCoroutine { cont ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) {
                        cont.resume(location)
                    }
                }

                @Deprecated("Deprecated in API 29")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
            }
            cont.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }
            runCatching {
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }.onFailure {
                runCatching { manager.removeUpdates(listener) }
                if (cont.isActive) {
                    cont.resume(null)
                }
            }
        }
    }

    private fun roundCoordinates(location: Location): Pair<Double, Double> {
        val lat = (location.latitude * 100.0).roundToInt() / 100.0
        val lon = (location.longitude * 100.0).roundToInt() / 100.0
        return lat to lon
    }

    private fun isValidCoordinate(location: Location): Boolean {
        return !location.latitude.isNaN() &&
            !location.longitude.isNaN() &&
            location.latitude in -90.0..90.0 &&
            location.longitude in -180.0..180.0
    }

    companion object {
        const val MAX_LAST_KNOWN_AGE_MS = 30 * 60_000L
        const val CURRENT_LOCATION_TIMEOUT_MS = 5_000L
    }
}
