package com.lmp.clockweather

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

/** Shared Open-Meteo data source and per-location cache for all LMP widgets. */
object WidgetWeatherRepository {

    private const val PREFS_NAME = "lmp_widget_weather_cache_v120"
    private const val CACHE_TTL_MS = 20 * 60 * 1000L
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 12_000

    data class WeatherData(
        val city: String,
        val latitude: Double,
        val longitude: Double,
        val temperatureC: Int,
        val weatherCode: Int,
        val highC: Int,
        val lowC: Int,
        val humidityPercent: Int?,
        val windKmh: Int?,
        val pressureHpa: Int?,
        val fetchedAt: Long
    ) {
        fun temperature(context: Context, mode: WidgetSettingsStore.TemperatureMode): Int {
            val celsius = when (mode) {
                WidgetSettingsStore.TemperatureMode.CELSIUS -> true
                WidgetSettingsStore.TemperatureMode.FAHRENHEIT -> false
                WidgetSettingsStore.TemperatureMode.FOLLOW_APP -> TemperatureUnits.isCelsius(context)
            }
            return TemperatureUnits.format(temperatureC, celsius)
        }

        fun high(context: Context, mode: WidgetSettingsStore.TemperatureMode): Int =
            convert(highC, context, mode)

        fun low(context: Context, mode: WidgetSettingsStore.TemperatureMode): Int =
            convert(lowC, context, mode)

        private fun convert(value: Int, context: Context, mode: WidgetSettingsStore.TemperatureMode): Int {
            val celsius = when (mode) {
                WidgetSettingsStore.TemperatureMode.CELSIUS -> true
                WidgetSettingsStore.TemperatureMode.FAHRENHEIT -> false
                WidgetSettingsStore.TemperatureMode.FOLLOW_APP -> TemperatureUnits.isCelsius(context)
            }
            return TemperatureUnits.format(value, celsius)
        }

        fun temperatureUnit(context: Context, mode: WidgetSettingsStore.TemperatureMode): String =
            when (mode) {
                WidgetSettingsStore.TemperatureMode.CELSIUS -> "°C"
                WidgetSettingsStore.TemperatureMode.FAHRENHEIT -> "°F"
                WidgetSettingsStore.TemperatureMode.FOLLOW_APP -> TemperatureUnits.symbol(context)
            }
    }

    /** Returns fresh cached data when available; on network failure, falls back to stale cache. */
    suspend fun getWeather(
        context: Context,
        settings: WidgetSettingsStore.WidgetSettings,
        forceRefresh: Boolean = false
    ): WeatherData = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val location = resolveLocation(appContext, settings)
        val cacheKey = cacheKey(location.latitude, location.longitude)
        val cached = readCache(appContext, cacheKey)
        val now = System.currentTimeMillis()

        if (!forceRefresh && cached != null && now - cached.fetchedAt in 0..CACHE_TTL_MS) {
            return@withContext cached.copy(city = location.city)
        }

        try {
            val fresh = requestWeather(location)
            writeCache(appContext, cacheKey, fresh)
            fresh
        } catch (error: Exception) {
            if (cached != null) cached.copy(city = location.city) else throw error
        }
    }

    private data class Location(
        val latitude: Double,
        val longitude: Double,
        val city: String
    )

    private fun resolveLocation(
        context: Context,
        settings: WidgetSettingsStore.WidgetSettings
    ): Location {
        return when (settings.locationMode) {
            WidgetSettingsStore.LocationMode.SAVED_CITY -> {
                val lat = settings.latitude ?: throw IllegalStateException("Не задано широту міста")
                val lon = settings.longitude ?: throw IllegalStateException("Не задано довготу міста")
                require(lat in -90.0..90.0 && lon in -180.0..180.0) { "Некоректні координати міста" }
                Location(lat, lon, settings.cityName.ifBlank { "Вибране місто" })
            }
            WidgetSettingsStore.LocationMode.AUTO -> {
                val saved = LocationStore.get(context)
                    ?: throw IllegalStateException("Немає актуальної геолокації. Відкрий застосунок та онови місцезнаходження.")
                Location(saved.latitude, saved.longitude, saved.city)
            }
        }
    }

    private fun requestWeather(location: Location): WeatherData {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(
                "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${location.latitude}" +
                    "&longitude=${location.longitude}" +
                    "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m,surface_pressure" +
                    "&daily=temperature_2m_max,temperature_2m_min" +
                    "&temperature_unit=celsius&wind_speed_unit=kmh&timezone=auto&forecast_days=1"
            )
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) throw IOException("Open-Meteo HTTP $responseCode")

            val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            val current = json.getJSONObject("current")
            val daily = json.getJSONObject("daily")
            val temp = current.getDouble("temperature_2m").roundToInt()
            val high = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt()
            val low = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt()

            return WeatherData(
                city = location.city,
                latitude = location.latitude,
                longitude = location.longitude,
                temperatureC = temp,
                weatherCode = current.getInt("weather_code"),
                highC = high,
                lowC = low,
                humidityPercent = current.optIntOrNull("relative_humidity_2m"),
                windKmh = current.optDoubleOrNull("wind_speed_10m")?.roundToInt(),
                pressureHpa = current.optDoubleOrNull("surface_pressure")?.roundToInt(),
                fetchedAt = System.currentTimeMillis()
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (isNull(key) || !has(key)) null else optInt(key).takeIf { it in 0..100 }

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (isNull(key) || !has(key)) null else optDouble(key).takeIf { it.isFinite() }

    private fun cacheKey(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.3f_%.3f", latitude, longitude)

    private fun readCache(context: Context, key: String): WeatherData? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(key, null)
            ?: return null
        return runCatching {
            val json = JSONObject(raw)
            WeatherData(
                city = json.optString("city", "Місцезнаходження"),
                latitude = json.getDouble("latitude"),
                longitude = json.getDouble("longitude"),
                temperatureC = json.getInt("temperature_c"),
                weatherCode = json.getInt("weather_code"),
                highC = json.getInt("high_c"),
                lowC = json.getInt("low_c"),
                humidityPercent = if (json.isNull("humidity")) null else json.optInt("humidity"),
                windKmh = if (json.isNull("wind_kmh")) null else json.optInt("wind_kmh"),
                pressureHpa = if (json.isNull("pressure_hpa")) null else json.optInt("pressure_hpa"),
                fetchedAt = json.getLong("fetched_at")
            )
        }.getOrNull()
    }

    private fun writeCache(context: Context, key: String, data: WeatherData) {
        val json = JSONObject().apply {
            put("city", data.city)
            put("latitude", data.latitude)
            put("longitude", data.longitude)
            put("temperature_c", data.temperatureC)
            put("weather_code", data.weatherCode)
            put("high_c", data.highC)
            put("low_c", data.lowC)
            put("humidity", data.humidityPercent ?: JSONObject.NULL)
            put("wind_kmh", data.windKmh ?: JSONObject.NULL)
            put("pressure_hpa", data.pressureHpa ?: JSONObject.NULL)
            put("fetched_at", data.fetchedAt)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key, json.toString())
            .apply()
    }
}
