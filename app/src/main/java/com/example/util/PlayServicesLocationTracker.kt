package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

sealed interface PlayServicesLocationState {
    data object PermissionRequired : PlayServicesLocationState
    data class PlayServicesUnavailable(val message: String) : PlayServicesLocationState
    data object Locating : PlayServicesLocationState
    data class Active(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float,
        val speedKmh: Float,
        val bearingDegrees: Float,
        val updatedAtMillis: Long
    ) : PlayServicesLocationState

    data class GpsError(val message: String) : PlayServicesLocationState
}

/**
 * Real-time location tracker powered by Google Play services
 * (`FusedLocationProviderClient` + `SettingsClient` + `LocationCallback`).
 */
object PlayServicesLocationTracker {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isPlayServicesAvailable(context: Context): Boolean {
        val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return status == ConnectionResult.SUCCESS
    }

    @SuppressLint("MissingPermission")
    fun observeLiveLocation(
        context: Context,
        intervalMillis: Long = 3_000L
    ): Flow<PlayServicesLocationState> = callbackFlow {
        val appContext = context.applicationContext
        if (!hasLocationPermission(appContext)) {
            trySend(PlayServicesLocationState.PermissionRequired)
            awaitClose { }
            return@callbackFlow
        }

        if (!isPlayServicesAvailable(appContext)) {
            trySend(
                PlayServicesLocationState.PlayServicesUnavailable(
                    "Google Play services is unavailable on this device."
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        trySend(PlayServicesLocationState.Locating)

        val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMillis)
            .setMinUpdateIntervalMillis((intervalMillis / 2L).coerceAtLeast(1_000L))
            .setWaitForAccurateLocation(false)
            .build()

        fun emitLocation(loc: Location) {
            val speedKmh = if (loc.hasSpeed()) {
                ((loc.speed * 3.6f) * 10f).roundToInt() / 10f
            } else {
                0f
            }
            trySend(
                PlayServicesLocationState.Active(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else 25f,
                    speedKmh = speedKmh,
                    bearingDegrees = if (loc.hasBearing()) loc.bearing else 0f,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }

        // Fast initial last-known location fix via Google Play services
        fusedClient.lastLocation.addOnSuccessListener { lastLoc ->
            if (lastLoc != null) {
                emitLocation(lastLoc)
            }
        }

        // Validate device LocationSettings via Play Services SettingsClient
        val settingsReq = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .setAlwaysShow(true)
            .build()

        val settingsClient = LocationServices.getSettingsClient(appContext)
        settingsClient.checkLocationSettings(settingsReq)
            .addOnFailureListener { ex ->
                trySend(
                    PlayServicesLocationState.GpsError(
                        ex.localizedMessage ?: "Enable device GPS / Location services for live Play Services tracking."
                    )
                )
            }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    emitLocation(loc)
                }
            }
        }

        fusedClient.requestLocationUpdates(
            locationRequest,
            callback,
            Looper.getMainLooper()
        ).addOnFailureListener { ex ->
            trySend(
                PlayServicesLocationState.GpsError(
                    ex.localizedMessage ?: "Unable to stream Google Play services GPS updates."
                )
            )
        }

        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }
}
