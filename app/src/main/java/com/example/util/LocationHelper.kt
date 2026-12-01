package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.example.model.GpsCoords
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.round

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentGps(context: Context): GpsCoords {
        // 1. Try Google Play Services FusedLocationProviderClient first
        val fusedLocation = runCatching {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val fresh = withTimeoutOrNull(12_000L) {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            }
            fresh ?: client.lastLocation.await()
        }.getOrNull()

        if (fusedLocation != null && isUsable(fusedLocation)) {
            return fusedLocation.toGpsCoords()
        }

        // 2. Fallback to Android framework LocationManager (works on AOSP emulators without Play Services)
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: throw IllegalStateException("Location service is unavailable on this device.")

        val gpsEnabled = runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val netEnabled = runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)

        if (!gpsEnabled && !netEnabled) {
            throw IllegalStateException("Location services are turned off. Please enable GPS.")
        }

        val freshFramework = withTimeoutOrNull(10_000L) {
            requestSingleUpdate(manager, if (gpsEnabled) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER)
        }
        if (freshFramework != null && isUsable(freshFramework)) {
            return freshFramework.toGpsCoords()
        }

        val lastKnown = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .firstOrNull { isUsable(it) }

        if (lastKnown != null) {
            return lastKnown.toGpsCoords()
        }

        throw IllegalStateException("GPS signal timed out. Please ensure location is enabled and try again.")
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleUpdate(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            runCatching {
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
            cont.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }
        }

    private fun isUsable(loc: Location): Boolean {
        return !(loc.latitude == 0.0 && loc.longitude == 0.0)
    }

    private fun Location.toGpsCoords(): GpsCoords {
        val roundedLat = round(latitude * 10_000_000.0) / 10_000_000.0
        val roundedLng = round(longitude * 10_000_000.0) / 10_000_000.0
        val roundedAcc = round(accuracy.toDouble() * 100.0) / 100.0
        return GpsCoords(lat = roundedLat, lng = roundedLng, accuracyM = roundedAcc)
    }
}
