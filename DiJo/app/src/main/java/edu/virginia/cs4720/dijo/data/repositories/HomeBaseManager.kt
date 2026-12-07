
package edu.virginia.cs4720.dijo.data.repositories

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth

object HomeBaseManager {

    private const val KEY_LAT = "home_lat"
    private const val KEY_LON = "home_lon"
    private const val KEY_RADIUS = "home_radius"

    private fun prefs(
        context: Context
    ): SharedPreferences? {

        val uid =
            FirebaseAuth.getInstance().currentUser?.uid
                ?: return null

        return context.getSharedPreferences(
            "dijo_home_base_$uid",
            Context.MODE_PRIVATE
        )
    }

    fun saveHomeBase(
        context: Context,
        lat: Double,
        lon: Double
    ) {

        prefs(context)?.edit()
            ?.putString(KEY_LAT, lat.toString())
            ?.putString(KEY_LON, lon.toString())
            ?.apply()
    }

    fun getHomeBase(
        context: Context
    ): Pair<Double, Double>? {

        val p = prefs(context) ?: return null

        val lat = p.getString(KEY_LAT, null)
            ?.toDoubleOrNull()
            ?: return null

        val lon = p.getString(KEY_LON, null)
            ?.toDoubleOrNull()
            ?: return null

        return lat to lon
    }

    fun isHomeBaseSet(context: Context): Boolean =
        getHomeBase(context) != null

    fun isHomeSet(context: Context): Boolean =
        isHomeBaseSet(context)

    fun saveRadius(
        context: Context,
        radius: Float
    ) {

        prefs(context)?.edit()
            ?.putFloat(
                KEY_RADIUS,
                radius.coerceIn(50f, 1000f)
            )
            ?.apply()
    }

    fun getRadius(context: Context): Float =
        prefs(context)?.getFloat(
            KEY_RADIUS,
            100f
        ) ?: 100f

    fun clearHomeBase(context: Context) {

        prefs(context)?.edit()
            ?.remove(KEY_LAT)
            ?.remove(KEY_LON)
            ?.apply()
    }
}
