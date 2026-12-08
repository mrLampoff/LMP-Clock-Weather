package com.lmp.clockweather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class WeatherWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        if (intent.action == ACTION_REFRESH) {
            val request = OneTimeWorkRequestBuilder<WidgetWeatherWorker>()
                .setInputData(
                    Data.Builder()
                        .putBoolean(WidgetWeatherWorker.KEY_FORCE_REFRESH, true)
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueue(request)
        }
    }

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        ids.forEach { id ->
            updateWidget(
                context = context,
                manager = manager,
                id = id,
                description = "Завантажуємо погоду…",
                temperature = "—°",
                icon = "🌤️",
                highLow = "Макс. —°  ·  Мін. —°"
            )
        }

        scheduleWeatherWork(context)
        enqueueWeatherWork(context)
    }

    override fun onEnabled(context: Context) {
        scheduleWeatherWork(context)
        enqueueWeatherWork(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            WidgetSettingsStore.delete(context, id)
        }
        super.onDeleted(context, appWidgetIds)
    }

    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        super.onDisabled(context)
    }

    private fun scheduleWeatherWork(context: Context) {
        val periodic = PeriodicWorkRequestBuilder<WidgetWeatherWorker>(
            30,
            TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodic
        )
    }

    private fun enqueueWeatherWork(context: Context) {
        WorkManager.getInstance(context)
            .enqueue(OneTimeWorkRequestBuilder<WidgetWeatherWorker>().build())
    }

    companion object {
        private const val ACTION_REFRESH =
            "com.lmp.clockweather.ACTION_REFRESH_WIDGET"

        private const val UNIQUE_WORK_NAME = "lmp_widget_weather"

        private const val SAMSUNG_CLOCK_PACKAGE = "com.sec.android.app.clockpackage"
        private const val SAMSUNG_CLOCK_ACTIVITY = "com.sec.android.app.clockpackage.ClockPackage"

        fun createClockPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val clockIntent = Intent().apply {
                setClassName(SAMSUNG_CLOCK_PACKAGE, SAMSUNG_CLOCK_ACTIVITY)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            return PendingIntent.getActivity(
                context,
                requestCode,
                clockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createCalendarPendingIntent(
            context: Context,
            requestCode: Int
        ): PendingIntent {
            val calendarIntent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_APP_CALENDAR)

            return PendingIntent.getActivity(
                context,
                requestCode,
                calendarIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createWeatherPendingIntent(
            context: Context,
            requestCode: Int
        ): PendingIntent {
            val weatherIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }

            return PendingIntent.getActivity(
                context,
                requestCode,
                weatherIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            id: Int,
            description: String,
            temperature: String,
            icon: String,
            highLow: String?
        ) {
            val views = RemoteViews(context.packageName, R.layout.weather_widget)

            views.setTextViewText(
                R.id.widget_city,
                LocationStore.get(context)?.city ?: "Місцезнаходження недоступне"
            )
            views.setTextViewText(R.id.widget_weather, description)
            views.setTextViewText(R.id.widget_temperature, temperature)
            views.setTextViewText(R.id.widget_icon, icon)

            if (highLow != null) {
                views.setTextViewText(R.id.widget_high_low, highLow)
            }

            views.setOnClickPendingIntent(
                R.id.widget_clock_area,
                createClockPendingIntent(context, id * 10 + 1)
            )
            views.setOnClickPendingIntent(
                R.id.widget_date,
                createCalendarPendingIntent(context, id * 10 + 2)
            )
            views.setOnClickPendingIntent(
                R.id.widget_weather_area,
                createWeatherPendingIntent(context, id * 10 + 3)
            )

            val refreshIntent = Intent(context, WeatherWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                id * 10 + 4,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_refresh, refreshPending)

            manager.updateAppWidget(id, views)
        }
    }
}

class WidgetWeatherWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val manager = AppWidgetManager.getInstance(applicationContext)
        val component = ComponentName(applicationContext, WeatherWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)

        if (widgetIds.isEmpty()) return Result.success()

        val forceRefresh = inputData.getBoolean(KEY_FORCE_REFRESH, false)
        var updatedCount = 0
        var hadFailure = false

        for (id in widgetIds) {
            try {
                val settings = WidgetSettingsStore.get(
                    applicationContext,
                    id,
                    WidgetSettingsStore.WidgetType.CLOCK_WEATHER
                )

                val weather = WidgetWeatherRepository.getWeather(
                    context = applicationContext,
                    settings = settings,
                    forceRefresh = forceRefresh
                )

                val temperature = weather.temperature(
                    applicationContext,
                    settings.temperatureMode
                )
                val high = weather.high(applicationContext, settings.temperatureMode)
                val low = weather.low(applicationContext, settings.temperatureMode)
                val unit = weather.temperatureUnit(
                    applicationContext,
                    settings.temperatureMode
                )

                updateWidgetFromWorker(
                    appWidgetId = id,
                    city = weather.city,
                    description = describeWeather(weather.weatherCode),
                    temperature = "$temperature$unit",
                    icon = weatherIcon(weather.weatherCode),
                    highLow = "Макс. $high$unit  ·  Мін. $low$unit"
                )
                updatedCount++
            } catch (_: Exception) {
                hadFailure = true
            }
        }

        return when {
            updatedCount > 0 -> Result.success()
            hadFailure -> Result.retry()
            else -> Result.success()
        }
    }

    private fun updateWidgetFromWorker(
        appWidgetId: Int,
        city: String,
        description: String,
        temperature: String,
        icon: String,
        highLow: String
    ) {
        val manager = AppWidgetManager.getInstance(applicationContext)
        val views = RemoteViews(applicationContext.packageName, R.layout.weather_widget)

        views.setTextViewText(R.id.widget_city, city)
        views.setTextViewText(R.id.widget_weather, description)
        views.setTextViewText(R.id.widget_temperature, temperature)
        views.setTextViewText(R.id.widget_icon, icon)
        views.setTextViewText(R.id.widget_high_low, highLow)

        val refreshIntent = Intent(
            applicationContext,
            WeatherWidgetProvider::class.java
        ).apply {
            action = ACTION_REFRESH_WIDGET
        }
        val refreshPending = PendingIntent.getBroadcast(
            applicationContext,
            appWidgetId * 10 + 4,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshPending)

        views.setOnClickPendingIntent(
            R.id.widget_clock_area,
            WeatherWidgetProvider.createClockPendingIntent(
                applicationContext,
                appWidgetId * 10 + 1
            )
        )

        val calendarPending = PendingIntent.getActivity(
            applicationContext,
            appWidgetId * 10 + 2,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_date, calendarPending)

        val weatherPending = PendingIntent.getActivity(
            applicationContext,
            appWidgetId * 10 + 3,
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_weather_area, weatherPending)

        manager.updateAppWidget(appWidgetId, views)
    }

    private fun weatherIcon(code: Int): String = when (code) {
        0 -> "☀️"
        1, 2 -> "🌤️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        in 51..67 -> "🌧️"
        in 71..77 -> "❄️"
        in 80..82 -> "🌧️"
        in 95..99 -> "⛈️"
        else -> "🌤️"
    }

    private fun describeWeather(code: Int): String = when (code) {
        0 -> "Ясно"
        1 -> "Переважно ясно"
        2 -> "Мінлива хмарність"
        3 -> "Хмарно"
        45, 48 -> "Туман"
        in 51..57 -> "Мряка"
        in 61..67 -> "Дощ"
        in 71..77 -> "Сніг"
        in 80..82 -> "Зливи"
        in 95..99 -> "Гроза"
        else -> "Змінна погода"
    }

    companion object {
        const val KEY_FORCE_REFRESH = "force_refresh"
        private const val ACTION_REFRESH_WIDGET =
            "com.lmp.clockweather.ACTION_REFRESH_WIDGET"
    }
}
