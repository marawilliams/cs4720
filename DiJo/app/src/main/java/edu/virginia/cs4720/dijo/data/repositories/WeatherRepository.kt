package edu.virginia.cs4720.dijo.data.repositories

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

object WeatherRepository {
    suspend fun fetchWeather(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        require(lat.isFinite() && lat in -90.0..90.0 && lon.isFinite() && lon in -180.0..180.0)
        // City-scale coordinates are sufficient for weather.
        val latitude = (lat * 100).roundToInt() / 100.0
        val longitude = (lon * 100).roundToInt() / 100.0
        val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,weather_code&temperature_unit=fahrenheit")
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "Weather request failed" }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(body).getJSONObject("current")
            val temperature = current.getDouble("temperature_2m").roundToInt()
            val description = when (current.getInt("weather_code")) {
                0 -> "Clear"
                1, 2 -> "Partly cloudy"
                3 -> "Cloudy"
                45, 48 -> "Foggy"
                51, 53, 55 -> "Drizzle"
                56, 57, 66, 67 -> "Freezing rain"
                61, 63, 65, 80, 81, 82 -> "Rainy"
                71, 73, 75, 77, 85, 86 -> "Snowy"
                95, 96, 99 -> "Thunderstorms"
                else -> "Unknown conditions"
            }
            "$description, $temperature°F"
        } finally {
            connection.disconnect()
        }
    }
}
