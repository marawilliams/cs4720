package edu.virginia.cs4720.dijo.data.repositories

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object WeatherRepository {
    private const val TAG = "WeatherRepository"

    suspend fun fetchWeather(lat: Double = 38.0293, lon: Double = -78.4767): String = withContext(Dispatchers.IO) {
        try {
            val urlStr = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&temperature_unit=fahrenheit"
            val url = URL(urlStr)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val responseStr = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseStr)
                val current = json.getJSONObject("current")
                val temp = current.getDouble("temperature_2m")
                val weatherCode = current.getInt("weather_code")

                val descriptor = getWeatherDescription(weatherCode)
                return@withContext "$descriptor, ${temp.toInt()}°F"
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch weather", e)
        }
        return@withContext "Sunny, 58°F" // Fallback
    }

    private fun getWeatherDescription(code: Int): String {
        return when (code) {
            0 -> "Sunny"
            1, 2 -> "Partly Cloudy"
            3 -> "Cloudy"
            45, 48 -> "Foggy"
            51, 53, 55, 61, 63, 65 -> "Rainy"
            71, 73, 75, 77 -> "Snowy"
            95, 96, 99 -> "Thunderstorms"
            else -> "Clear"
        }
    }
}
