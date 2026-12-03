package edu.virginia.cs4720.dijo.data.repositories

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object LocationTracker {

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Location? = suspendCancellableCoroutine { continuation ->
        try {
            val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context.applicationContext)
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                CancellationTokenSource().token
            ).addOnSuccessListener { location: Location? ->
                if (location != null) {
                    continuation.resume(location)
                } else {
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { lastLoc: Location? ->
                            if (lastLoc != null) {
                                continuation.resume(lastLoc)
                            } else {
                                val fallback = Location("fallback").apply {
                                    latitude = 38.0293
                                    longitude = -78.4767
                                }
                                continuation.resume(fallback)
                            }
                        }
                        .addOnFailureListener {
                            val fallback = Location("fallback").apply {
                                latitude = 38.0293
                                longitude = -78.4767
                            }
                            continuation.resume(fallback)
                        }
                }
            }.addOnFailureListener {
                val fallback = Location("fallback").apply {
                    latitude = 38.0293
                    longitude = -78.4767
                }
                continuation.resume(fallback)
            }
        } catch (_: Exception) {
            val fallback = Location("fallback").apply {
                latitude = 38.0293
                longitude = -78.4767
            }
            continuation.resume(fallback)
        }
    }

    suspend fun isUserOutside(context: Context): Boolean {
        val currentLocation = getCurrentLocation(context) ?: return false
        
        val homeCoords = HomeBaseManager.getHomeBase(context) ?: return false
        val (homeLat, homeLon) = homeCoords
        val radiusMeters = HomeBaseManager.getRadius(context)

        val results = FloatArray(1)
        Location.distanceBetween(
            homeLat, homeLon,
            currentLocation.latitude, currentLocation.longitude,
            results
        )
        return results[0] > radiusMeters
    }

    suspend fun calculateOutsideMinutes(context: Context): Pair<Int, Location?> {
        val currentLocation = getCurrentLocation(context) ?: return 0 to null
        return 0 to currentLocation
    }
}
