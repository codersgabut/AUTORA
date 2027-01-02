package id.sarama.autora.network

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
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.core.content.ContextCompat
import id.sarama.autora.data.ParkingSpot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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

    const val TARGET_ACCURACY_METERS = 5f
    const val FALLBACK_ACCURACY_METERS = 20f
    const val SAME_PARKING_SPOT_RADIUS_METERS = 50f
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val MAX_FRESH_CACHE_AGE_MS = 8_000L
    private const val MAX_FIX_AGE_MS = 12_000L
    private const val TARGET_PRECISION_SAMPLES = 3
    private const val MAX_AVERAGING_SAMPLES = 5

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val h = sin(dLat / 2.0).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLng / 2.0).pow(2)
        return (2.0 * EARTH_RADIUS_METERS * asin(sqrt(h.coerceIn(0.0, 1.0)))).toFloat()
    }

    fun resolveParkingNoteForNewFix(
        explicitNote: String,
        existingSpot: ParkingSpot?,
        newLat: Double,
        newLng: Double
    ): String {
        val trimmedExplicit = explicitNote.trim()
        if (trimmedExplicit.isNotEmpty()) return trimmedExplicit
        if (existingSpot != null &&
            existingSpot.note.isNotBlank() &&
            distanceMeters(existingSpot.latitude, existingSpot.longitude, newLat, newLng) <= SAME_PARKING_SPOT_RADIUS_METERS
        ) {
            return existingSpot.note.trim()
        }
        return ""
    }

    /** Returns Pair(photoPathToKeep, stalePhotoPathToDelete). Keeps photo only within 50m of the same spot. */
    fun resolveParkingPhotoForNewFix(
        existingSpot: ParkingSpot?,
        newLat: Double,
        newLng: Double
    ): Pair<String, String?> {
        val existingPath = existingSpot?.photoPath?.trim().orEmpty()
        if (existingSpot != null &&
            existingPath.isNotEmpty() &&
            distanceMeters(existingSpot.latitude, existingSpot.longitude, newLat, newLng) <= SAME_PARKING_SPOT_RADIUS_METERS
        ) {
            return existingPath to null
        }
        return "" to existingPath.takeIf { it.isNotEmpty() }
    }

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

    private fun computeWeightedLocation(samples: List<Location>): CapturedLocation {
        var sumW = 0.0
        var sumLat = 0.0
        var sumLng = 0.0
        var bestAcc = Float.MAX_VALUE
        for (loc in samples) {
            val acc = loc.accuracy.coerceAtLeast(1.0f)
            val w = 1.0 / (acc.toDouble() * acc.toDouble())
            sumW += w
            sumLat += loc.latitude * w
            sumLng += loc.longitude * w
            if (acc < bestAcc) bestAcc = acc
        }
        return CapturedLocation(
            latitude = sumLat / sumW,
            longitude = sumLng / sumW,
            accuracyMeters = bestAcc
        )
    }

    /**
     * Captures a high-precision foreground GPS fix (< [maxAccuracyMeters], default 5m)
     * using FUSED_PROVIDER (Android 12+) + fast GPS_PROVIDER polling and inverse-variance
     * weighted multi-sample averaging to suppress GPS drift.
     * In covered/indoor areas where < 5m is unreachable within [timeoutMs], falls back to
     * saving the best weighted fix within [FALLBACK_ACCURACY_METERS] (<= 20m).
     */
    @SuppressLint("MissingPermission")
    suspend fun captureAccurateLocation(
        context: Context,
        maxAccuracyMeters: Float = TARGET_ACCURACY_METERS,
        timeoutMs: Long = 25_000L,
        onAccuracyUpdate: (Float) -> Unit = {}
    ): ParkingCaptureResult = withContext(Dispatchers.Main) {
        if (!hasPreciseLocationPermission(context)) return@withContext ParkingCaptureResult.PermissionMissing
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext ParkingCaptureResult.GpsDisabled

        val gpsEnabled = runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val netEnabled = runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        val fusedAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching {
                lm.allProviders.contains(LocationManager.FUSED_PROVIDER) &&
                    lm.isProviderEnabled(LocationManager.FUSED_PROVIDER)
            }.getOrDefault(false)
        if (!gpsEnabled && !netEnabled && !fusedAvailable) {
            return@withContext ParkingCaptureResult.GpsDisabled
        }

        // Fast path: if a very fresh (<8s) ultra-precise (<5m) fix already exists, use it immediately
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
        val targetSamples = ArrayList<Location>(MAX_AVERAGING_SAMPLES)
        val fallbackSamples = ArrayList<Location>(MAX_AVERAGING_SAMPLES)

        val lockedLocation: CapturedLocation? = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        val ageMs = computeFixAgeMs(location)
                        if (ageMs > MAX_FIX_AGE_MS) return
                        if (!location.hasAccuracy() || location.accuracy <= 0f) return

                        val acc = location.accuracy
                        val prevBest = bestObservedAccuracy
                        if (prevBest == null || acc < prevBest) {
                            bestObservedAccuracy = acc
                            bestObservedLocation = location
                        }
                        onAccuracyUpdate(acc)

                        if (acc <= FALLBACK_ACCURACY_METERS) {
                            if (fallbackSamples.size >= MAX_AVERAGING_SAMPLES) {
                                fallbackSamples.removeAt(0)
                            }
                            fallbackSamples.add(location)
                        }

                        if (acc < maxAccuracyMeters) {
                            if (targetSamples.size >= MAX_AVERAGING_SAMPLES) {
                                targetSamples.removeAt(0)
                            }
                            targetSamples.add(location)
                            val ready = targetSamples.size >= TARGET_PRECISION_SAMPLES ||
                                (acc <= 3.5f && targetSamples.size >= 2)
                            if (ready && cont.isActive) {
                                runCatching { lm.removeUpdates(this) }
                                cont.resume(computeWeightedLocation(targetSamples))
                            }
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
                if (fusedAvailable) {
                    runCatching {
                        lm.requestLocationUpdates(
                            LocationManager.FUSED_PROVIDER,
                            250L,
                            0f,
                            listener,
                            Looper.getMainLooper()
                        )
                        registeredAny = true
                    }
                }
                if (gpsEnabled) {
                    runCatching {
                        lm.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            250L,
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

        val fallbackLastKnown = bestObservedLocation ?: findFreshAccurateLastKnown(lm, FALLBACK_ACCURACY_METERS)
        when {
            lockedLocation != null -> {
                ParkingCaptureResult.Locked(
                    location = lockedLocation,
                    isApproximate = false
                )
            }
            targetSamples.isNotEmpty() -> {
                ParkingCaptureResult.Locked(
                    location = computeWeightedLocation(targetSamples),
                    isApproximate = false
                )
            }
            fallbackSamples.isNotEmpty() -> {
                ParkingCaptureResult.Locked(
                    location = computeWeightedLocation(fallbackSamples),
                    isApproximate = true
                )
            }
            fallbackLastKnown != null && fallbackLastKnown.accuracy <= FALLBACK_ACCURACY_METERS -> {
                ParkingCaptureResult.Locked(
                    location = CapturedLocation(
                        latitude = fallbackLastKnown.latitude,
                        longitude = fallbackLastKnown.longitude,
                        accuracyMeters = fallbackLastKnown.accuracy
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
        val encodedLabel = Uri.encode(label.ifBlank { "Lokasi Parkir" })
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
        val openedGeo = runCatching {
            context.startActivity(geoIntent)
            true
        }.getOrDefault(false)
        if (openedGeo) return true

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=walking")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedWeb = runCatching {
            context.startActivity(webIntent)
            true
        }.getOrDefault(false)
        if (!openedWeb) {
            Toast.makeText(context, "Aplikasi peta tidak tersedia", Toast.LENGTH_SHORT).show()
        }
        return openedWeb
    }

    /** Formats elapsed parking duration in concise Indonesian copy (pure, unit-testable). */
    fun formatParkingDuration(savedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val elapsedMs = (nowMs - savedAtMs).coerceAtLeast(0L)
        val totalMinutes = elapsedMs / 60_000L
        return when {
            totalMinutes < 1L -> "Baru saja"
            totalMinutes < 60L -> "$totalMinutes mnt"
            totalMinutes < 24L * 60L -> {
                val hours = totalMinutes / 60L
                val remMinutes = totalMinutes % 60L
                if (remMinutes == 0L) "$hours jam" else "$hours jam $remMinutes mnt"
            }
            else -> {
                val days = totalMinutes / (24L * 60L)
                val remHours = (totalMinutes % (24L * 60L)) / 60L
                if (remHours == 0L) "$days hari" else "$days hari $remHours jam"
            }
        }
    }

    /** Builds plain-text share payload with Google Maps link (pure, unit-testable). */
    fun buildParkingShareText(
        label: String,
        latitude: Double,
        longitude: Double,
        note: String = "",
        durationLabel: String = ""
    ): String {
        val cleanLabel = label.trim().ifBlank { "Kendaraan" }
        val coords = String.format(java.util.Locale.US, "%.6f,%.6f", latitude, longitude)
        return buildString {
            append("Lokasi parkir ")
            append(cleanLabel)
            if (durationLabel.isNotBlank()) {
                append(" (")
                append(durationLabel.trim())
                append(")")
            }
            if (note.isNotBlank()) {
                append("\nCatatan: ")
                append(note.trim())
            }
            append("\nhttps://maps.google.com/?q=")
            append(coords)
        }
    }

    fun shareParkingLocation(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String,
        note: String = "",
        durationLabel: String = ""
    ): Boolean {
        val shareText = buildParkingShareText(
            label = label,
            latitude = latitude,
            longitude = longitude,
            note = note,
            durationLabel = durationLabel
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(sendIntent, "Bagikan Lokasi Parkir").apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrElse {
            Toast.makeText(context, "Tidak ada aplikasi untuk membagikan lokasi", Toast.LENGTH_SHORT).show()
            false
        }
    }
}
