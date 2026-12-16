package com.sarama.autora.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float
)

sealed class ParkingCaptureResult {
    data class Locked(
        val location: CapturedLocation,
        val isApproximate: Boolean = false
    ) : ParkingCaptureResult()
    data class LowAccuracyTimeout(val bestAccuracyMeters: Float?) : ParkingCaptureResult()
    data object PermissionMissing : ParkingCaptureResult()
    data object GpsDisabled : ParkingCaptureResult()
}

object ParkingLocationHelper {

    const val TARGET_ACCURACY_METERS = 10f
    const val FALLBACK_ACCURACY_METERS = 40f
    private const val MAX_FRESH_CACHE_AGE_MS = 10_000L
    private const val MAX_FIX_AGE_MS = 15_000L

    fun hasPreciseLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasLocationPermission(context: Context): Boolean {
        return hasPreciseLocationPermission(context)
    }

    private fun computeFixAgeMs(location: Location): Long {
        val elapsedNanos = location.elapsedRealtimeNanos
        return if (elapsedNanos > 0L) {
            ((SystemClock.elapsedRealtimeNanos() - elapsedNanos) / 1_000_000L).coerceAtLeast(0L)
        } else {
            (System.currentTimeMillis() - location.time).coerceAtLeast(0L)
        }
    }

    /**
     * Captures a high-accuracy foreground GPS fix (< [maxAccuracyMeters], default 10m).
     * In covered/indoor parking structures where < 10m is unreachable within [timeoutMs],
     * falls back to saving the best fresh fix within [FALLBACK_ACCURACY_METERS] (<= 40m)
     * marked with `isApproximate = true`.
     */
    @SuppressLint("MissingPermission")
    suspend fun captureAccurateLocation(
        context: Context,
        maxAccuracyMeters: Float = TARGET_ACCURACY_METERS,
        timeoutMs: Long = 18_000L,
        onAccuracyUpdate: (Float) -> Unit = {}
    ): ParkingCaptureResult = withContext(Dispatchers.Main) {
        if (!hasPreciseLocationPermission(context)) return@withContext ParkingCaptureResult.PermissionMissing
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext ParkingCaptureResult.GpsDisabled

        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val netEnabled = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        if (!gpsEnabled && !netEnabled) {
            return@withContext ParkingCaptureResult.GpsDisabled
        }

        // Fast path: if a very fresh (<10s) high-accuracy (<10m) GPS fix already exists, use it immediately
        val freshHighAccuracy = findFreshAccurateLastKnown(lm, maxAccuracyMeters)
        if (freshHighAccuracy != null) {
            return@withContext ParkingCaptureResult.Locked(
                location = CapturedLocation(
                    latitude = freshHighAccuracy.latitude,
                    longitude = freshHighAccuracy.longitude,
                    accuracyMeters = freshHighAccuracy.accuracy
                ),
                isApproximate = false
            )
        }

        var bestObservedAccuracy: Float? = null
        var bestObservedLocation: Location? = null

        val lockedLocation: Location? = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        val ageMs = computeFixAgeMs(location)
                        if (ageMs > MAX_FIX_AGE_MS) return
                        if (!location.hasAccuracy() || location.accuracy <= 0f) return

                        val acc = location.accuracy
                        if (bestObservedAccuracy == null || acc < bestObservedAccuracy!!) {
                            bestObservedAccuracy = acc
                            bestObservedLocation = location
                        }
                        onAccuracyUpdate(acc)

                        if (acc < maxAccuracyMeters && cont.isActive) {
                            runCatching { lm.removeUpdates(this) }
                            cont.resume(location)
                        }
                    }

                    @Deprecated("Deprecated in Android API")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }

                cont.invokeOnCancellation {
                    runCatching { lm.removeUpdates(listener) }
                }

                var registeredAny = false
                if (gpsEnabled) {
                    runCatching {
                        lm.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            500L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                        registeredAny = true
                    }
                }
                if (netEnabled) {
                    runCatching {
                        lm.requestLocationUpdates(
                            LocationManager.NETWORK_PROVIDER,
                            1000L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                        registeredAny = true
                    }
                }

                if (!registeredAny && cont.isActive) {
                    cont.resume(null)
                }
            }
        }

        val fallbackLocation = bestObservedLocation ?: findFreshAccurateLastKnown(lm, FALLBACK_ACCURACY_METERS)
        when {
            lockedLocation != null && lockedLocation.accuracy < maxAccuracyMeters -> {
                ParkingCaptureResult.Locked(
                    location = CapturedLocation(
                        latitude = lockedLocation.latitude,
                        longitude = lockedLocation.longitude,
                        accuracyMeters = lockedLocation.accuracy
                    ),
                    isApproximate = false
                )
            }
            fallbackLocation != null && fallbackLocation.accuracy <= FALLBACK_ACCURACY_METERS -> {
                ParkingCaptureResult.Locked(
                    location = CapturedLocation(
                        latitude = fallbackLocation.latitude,
                        longitude = fallbackLocation.longitude,
                        accuracyMeters = fallbackLocation.accuracy
                    ),
                    isApproximate = true
                )
            }
            else -> {
                ParkingCaptureResult.LowAccuracyTimeout(bestAccuracyMeters = bestObservedAccuracy)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun findFreshAccurateLastKnown(lm: LocationManager, maxAccuracyMeters: Float): Location? {
        val providers = runCatching { lm.getProviders(true) }.getOrNull().orEmpty()
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            val ageMs = computeFixAgeMs(loc)
            if (ageMs <= MAX_FRESH_CACHE_AGE_MS &&
                loc.hasAccuracy() &&
                loc.accuracy > 0f &&
                loc.accuracy < maxAccuracyMeters
            ) {
                if (best == null || loc.accuracy < best.accuracy) {
                    best = loc
                }
            }
        }
        return best
    }

    fun openWalkingNavigation(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String
    ): Boolean {
        val encodedLabel = Uri.encode(label.ifBlank { "Parkir Motor" })
        val navIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=$latitude,$longitude&mode=w")
        ).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(navIntent)
            return true
        } catch (_: ActivityNotFoundException) {
            // Fall back to universal geo URI
        }

        val geoIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(geoIntent)
            true
        }.getOrDefault(false)
    }
}
