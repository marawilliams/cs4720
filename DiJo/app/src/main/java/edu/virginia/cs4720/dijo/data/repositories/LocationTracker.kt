
package edu.virginia.cs4720.dijo.data.repositories

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

object LocationTracker {

    fun hasFinePermission(context: Context): Boolean {

        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasLocationPermission(
        context: Context
    ): Boolean {

        return hasFinePermission(context) ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(
        context: Context
    ): Location? {

        if (!hasLocationPermission(context)) {
            return null
        }

        val priority =
            if (hasFinePermission(context)) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }

        return withTimeoutOrNull(15_000L.milliseconds) {

            suspendCancellableCoroutine { continuation ->

                val tokenSource =
                    CancellationTokenSource()

                continuation.invokeOnCancellation {
                    tokenSource.cancel()
                }

                try {

                    val client =
                        LocationServices
                            .getFusedLocationProviderClient(
                                context.applicationContext
                            )

                    client.getCurrentLocation(
                        priority,
                        tokenSource.token
                    )
                        .addOnSuccessListener { location ->

                            if (continuation.isActive) {
                                continuation.resume(location)
                            }
                        }
                        .addOnFailureListener {

                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }
                        .addOnCanceledListener {

                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }

                } catch (_: SecurityException) {

                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            }
        }
    }

    suspend fun isUserOutside(
        context: Context
    ): Boolean? {

        if (!hasFinePermission(context)) {
            return null
        }

        val home =
            HomeBaseManager.getHomeBase(context)
                ?: return null

        val location =
            getCurrentLocation(context)
                ?: return null

        val radius =
            HomeBaseManager.getRadius(context)

        if (
            !location.hasAccuracy() ||
            location.accuracy > radius / 2
        ) {
            return null
        }

        val results = FloatArray(1)

        Location.distanceBetween(
            home.first,
            home.second,
            location.latitude,
            location.longitude,
            results
        )

        val distance = results[0]

        return when {

            distance - location.accuracy > radius ->
                true

            distance + location.accuracy < radius ->
                false

            else -> null
        }
    }

    suspend fun calculateOutsideMinutes(
        context: Context
    ): Pair<Int, Location?> {

        return 0 to getCurrentLocation(context)
    }
}
