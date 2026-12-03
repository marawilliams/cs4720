package edu.virginia.cs4720.dijo.data.repositories

import android.content.Context
import android.content.SharedPreferences

object HomeBaseManager {
    private const val PREFS_NAME = "dijo_home_base_prefs"
    private const val KEY_LAT = "home_lat"
    private const val KEY_LON = "home_lon"
    private const val KEY_IS_SET = "home_is_set"
    private const val KEY_RADIUS = "home_radius"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveHomeBase(context: Context, lat: Double, lon: Double) {
        prefs(context).edit()
            .putFloat(KEY_LAT, lat.toFloat())
            .putFloat(KEY_LON, lon.toFloat())
            .putBoolean(KEY_IS_SET, true)
            .apply()
    }

    fun getHomeBase(context: Context): Pair<Double, Double>? {
        val p = prefs(context)
        if (!p.getBoolean(KEY_IS_SET, false)) return null
        val lat = p.getFloat(KEY_LAT, 38.0293f).toDouble()
        val lon = p.getFloat(KEY_LON, -78.4767f).toDouble()
        return lat to lon
    }

    fun isHomeBaseSet(context: Context): Boolean = prefs(context).getBoolean(KEY_IS_SET, false)
    fun isHomeSet(context: Context): Boolean = isHomeBaseSet(context)

    fun saveRadius(context: Context, radius: Float) {
        prefs(context).edit().putFloat(KEY_RADIUS, radius).apply()
    }

    fun getRadius(context: Context): Float {
        return prefs(context).getFloat(KEY_RADIUS, 100f)
    }
}
