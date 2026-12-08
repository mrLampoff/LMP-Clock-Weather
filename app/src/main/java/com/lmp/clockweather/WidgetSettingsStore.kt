package com.lmp.clockweather

import android.content.Context

/**
 * Per-instance settings for LMP home-screen widgets.
 * Every AppWidgetId owns an independent settings record.
 */
object WidgetSettingsStore {

    private const val PREFS_NAME = "lmp_widget_settings_v120"
    private const val KEY_PREFIX = "widget_"

    enum class WidgetType {
        COMPACT,
        WEATHER_PLUS,
        CLOCK_WEATHER
    }

    enum class LocationMode {
        AUTO,
        SAVED_CITY
    }

    enum class TemperatureMode {
        FOLLOW_APP,
        CELSIUS,
        FAHRENHEIT
    }

    enum class Appearance {
        MINIMAL_LIGHT,
        MINIMAL_DARK,
        GLASS,
        SOLID
    }

    data class WidgetSettings(
        val appWidgetId: Int,
        val type: WidgetType,
        val locationMode: LocationMode,
        val cityName: String,
        val latitude: Double?,
        val longitude: Double?,
        val temperatureMode: TemperatureMode,
        val appearance: Appearance,
        val transparency: Int,
        val showDescription: Boolean,
        val showHighLow: Boolean,
        val showHumidity: Boolean,
        val showWind: Boolean,
        val showPressure: Boolean,
        val showDate: Boolean,
        val use24HourClock: Boolean,
        val clockScale: Int
    )

    /** Returns settings for one widget, or sensible defaults for its type. */
    fun get(
        context: Context,
        appWidgetId: Int,
        type: WidgetType = WidgetType.CLOCK_WEATHER
    ): WidgetSettings {
        val prefs = preferences(context)
        val key = key(appWidgetId)

        if (!prefs.contains("${key}type")) {
            return defaults(appWidgetId, type)
        }

        return WidgetSettings(
            appWidgetId = appWidgetId,
            type = enumValue(prefs.getString("${key}type", null), type),
            locationMode = enumValue(
                prefs.getString("${key}location_mode", null),
                LocationMode.AUTO
            ),
            cityName = prefs.getString("${key}city_name", "") ?: "",
            latitude = prefs.getString("${key}latitude", null)?.toDoubleOrNull(),
            longitude = prefs.getString("${key}longitude", null)?.toDoubleOrNull(),
            temperatureMode = enumValue(
                prefs.getString("${key}temperature_mode", null),
                TemperatureMode.FOLLOW_APP
            ),
            appearance = enumValue(
                prefs.getString("${key}appearance", null),
                defaultAppearance(type)
            ),
            transparency = prefs.getInt("${key}transparency", 72).coerceIn(0, 100),
            showDescription = prefs.getBoolean("${key}show_description", true),
            showHighLow = prefs.getBoolean("${key}show_high_low", true),
            showHumidity = prefs.getBoolean("${key}show_humidity", true),
            showWind = prefs.getBoolean("${key}show_wind", true),
            showPressure = prefs.getBoolean("${key}show_pressure", false),
            showDate = prefs.getBoolean("${key}show_date", true),
            use24HourClock = prefs.getBoolean("${key}use_24_hour", true),
            clockScale = prefs.getInt("${key}clock_scale", 100).coerceIn(70, 130)
        )
    }

    /** Saves only the selected widget instance; other widgets remain untouched. */
    fun save(context: Context, settings: WidgetSettings) {
        require(settings.appWidgetId >= 0) { "Invalid AppWidgetId" }

        val key = key(settings.appWidgetId)
        preferences(context).edit()
            .putString("${key}type", settings.type.name)
            .putString("${key}location_mode", settings.locationMode.name)
            .putString("${key}city_name", settings.cityName.trim())
            .putString("${key}latitude", settings.latitude?.toString())
            .putString("${key}longitude", settings.longitude?.toString())
            .putString("${key}temperature_mode", settings.temperatureMode.name)
            .putString("${key}appearance", settings.appearance.name)
            .putInt("${key}transparency", settings.transparency.coerceIn(0, 100))
            .putBoolean("${key}show_description", settings.showDescription)
            .putBoolean("${key}show_high_low", settings.showHighLow)
            .putBoolean("${key}show_humidity", settings.showHumidity)
            .putBoolean("${key}show_wind", settings.showWind)
            .putBoolean("${key}show_pressure", settings.showPressure)
            .putBoolean("${key}show_date", settings.showDate)
            .putBoolean("${key}use_24_hour", settings.use24HourClock)
            .putInt("${key}clock_scale", settings.clockScale.coerceIn(70, 130))
            .apply()
    }

    /** Removes settings when Android deletes that exact widget instance. */
    fun delete(context: Context, appWidgetId: Int) {
        val key = key(appWidgetId)
        val prefs = preferences(context)
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith(key) }
            .forEach(editor::remove)
        editor.apply()
    }

    private fun defaults(appWidgetId: Int, type: WidgetType) = WidgetSettings(
        appWidgetId = appWidgetId,
        type = type,
        locationMode = LocationMode.AUTO,
        cityName = "",
        latitude = null,
        longitude = null,
        temperatureMode = TemperatureMode.FOLLOW_APP,
        appearance = defaultAppearance(type),
        transparency = if (type == WidgetType.WEATHER_PLUS) 68 else 72,
        showDescription = true,
        showHighLow = type != WidgetType.COMPACT,
        showHumidity = type == WidgetType.WEATHER_PLUS,
        showWind = type == WidgetType.WEATHER_PLUS,
        showPressure = false,
        showDate = type == WidgetType.CLOCK_WEATHER,
        use24HourClock = true,
        clockScale = 100
    )

    private fun defaultAppearance(type: WidgetType): Appearance = when (type) {
        WidgetType.COMPACT -> Appearance.MINIMAL_DARK
        WidgetType.WEATHER_PLUS -> Appearance.GLASS
        WidgetType.CLOCK_WEATHER -> Appearance.GLASS
    }

    private inline fun <reified T : Enum<T>> enumValue(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun key(appWidgetId: Int): String = "${KEY_PREFIX}${appWidgetId}_"
}
