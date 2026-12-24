package com.z4gauges.app.data

import org.json.JSONException
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, STORM }

/** Weather at one moment: [temperature] in °C and [wind] in m/s. */
data class Weather(val temperature: Float, val wind: Float?, val text: String, val sky: Sky, val night: Boolean) {
    companion object {
        /** The address asked from Open-Meteo. The position is rounded to one decimal, which is about 10 km. */
        fun address(latitude: Double, longitude: Double): String {
            fun rough(v: Double) = String.format(Locale.ROOT, "%.1f", (v * 10).roundToInt() / 10.0)
            return "https://api.open-meteo.com/v1/forecast?latitude=${rough(latitude)}&longitude=${rough(longitude)}" +
                "&current=temperature_2m,weather_code,is_day,wind_speed_10m&wind_speed_unit=ms"
        }

        /** Null when the answer is not understood. */
        fun parse(json: String): Weather? = try {
            val now = JSONObject(json).getJSONObject("current")
            val temperature = now.getDouble("temperature_2m").toFloat()
            val (text, sky) = describe(now.getInt("weather_code"))
            if (temperature !in -80f..60f) null
            else Weather(temperature, now.optDouble("wind_speed_10m").toFloat().takeIf { it in 0f..120f }, text, sky, now.optInt("is_day", 1) == 0)
        } catch (_: JSONException) { null }

        /** Words for the WMO weather codes that Open-Meteo uses. */
        fun describe(code: Int): Pair<String, Sky> = when (code) {
            0 -> "Clear" to Sky.CLEAR
            1 -> "Mostly clear" to Sky.CLEAR
            2 -> "Partly cloudy" to Sky.PARTLY
            3 -> "Cloudy" to Sky.CLOUDY
            45, 48 -> "Fog" to Sky.FOG
            51, 53, 55 -> "Drizzle" to Sky.RAIN
            56, 57, 66, 67 -> "Freezing rain" to Sky.RAIN
            61 -> "Light rain" to Sky.RAIN
            63 -> "Rain" to Sky.RAIN
            65 -> "Heavy rain" to Sky.RAIN
            80, 81, 82 -> "Rain showers" to Sky.RAIN
            71 -> "Light snow" to Sky.SNOW
            73, 77 -> "Snow" to Sky.SNOW
            75 -> "Heavy snow" to Sky.SNOW
            85, 86 -> "Snow showers" to Sky.SNOW
            in 95..99 -> "Thunderstorm" to Sky.STORM
            else -> "Weather" to Sky.CLOUDY
        }
    }
}
