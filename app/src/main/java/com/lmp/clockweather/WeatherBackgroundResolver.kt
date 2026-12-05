package com.lmp.clockweather

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Selects one of the bundled Carpathian photo backgrounds from Open-Meteo weather codes. */
object WeatherBackgroundResolver {
    fun resolve(weatherCode: Int, sunrise: String, sunset: String, now: Date): Int {
        val day = isDaytime(sunrise, sunset, now)
        val suffix = if (day) "day" else "night"
        val family = when (weatherCode) {
            95, 96, 99 -> "storm"
            71, 73, 75, 77, 85, 86 -> "snow"
            45, 48 -> "fog"
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "rain"
            1, 2, 3 -> "cloudy"
            0 -> "clear"
            else -> "cloudy"
        }
        return when (family to suffix) {
            "clear" to "day" -> R.drawable.bg_clear_day
            "clear" to "night" -> R.drawable.bg_clear_night
            "cloudy" to "day" -> R.drawable.bg_cloudy_day
            "cloudy" to "night" -> R.drawable.bg_cloudy_night
            "fog" to "day" -> R.drawable.bg_fog_day
            "fog" to "night" -> R.drawable.bg_fog_night
            "rain" to "day" -> R.drawable.bg_rain_day
            "rain" to "night" -> R.drawable.bg_rain_night
            "snow" to "day" -> R.drawable.bg_snow_day
            "snow" to "night" -> R.drawable.bg_snow_night
            "storm" to "day" -> R.drawable.bg_storm_day
            else -> R.drawable.bg_storm_night
        }
    }

    private fun isDaytime(sunrise: String, sunset: String, now: Date): Boolean {
        val start = parseMinutes(sunrise) ?: return isLocalDay(now)
        val end = parseMinutes(sunset) ?: return isLocalDay(now)
        val calendar = java.util.Calendar.getInstance().apply { time = now }
        val current = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60 +
            calendar.get(java.util.Calendar.MINUTE)
        return if (start <= end) current in start until end else current >= start || current < end
    }

    private fun parseMinutes(value: String): Int? {
        val parts = value.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun isLocalDay(now: Date): Boolean {
        val hour = SimpleDateFormat("H", Locale.ROOT).format(now).toIntOrNull() ?: 12
        return hour in 6..19
    }
}
