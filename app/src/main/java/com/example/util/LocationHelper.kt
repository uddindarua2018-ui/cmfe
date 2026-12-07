package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.example.model.GpsCoords
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

object LocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun captureCurrentLocation(context: Context): GpsCoords? {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        val current: Location? = withTimeoutOrNull(12_000L) {
            runCatching {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            }.getOrNull()
        }
        val loc = current ?: runCatching { client.lastLocation.await() }.getOrNull() ?: return null
        return GpsCoords(
            lat = loc.latitude,
            lng = loc.longitude,
            accuracyM = if (loc.hasAccuracy()) loc.accuracy.toDouble() else 25.0
        )
    }
}
