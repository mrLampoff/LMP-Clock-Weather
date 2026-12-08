package com.lmp.clockweather

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Settings screen for one concrete Android home-screen widget instance. */
class WidgetSettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        val requestedType = intent.getStringExtra(EXTRA_WIDGET_TYPE)
            ?.let { runCatching { WidgetSettingsStore.WidgetType.valueOf(it) }.getOrNull() }
            ?: WidgetSettingsStore.WidgetType.CLOCK_WEATHER

        val initial = WidgetSettingsStore.get(this, widgetId, requestedType)
        setContent {
            MaterialTheme {
                WidgetSettingsScreen(
                    initial = initial,
                    onCancel = {
                        setResult(Activity.RESULT_CANCELED)
                        finish()
                    },
                    onSave = { updated ->
                        WidgetSettingsStore.save(this, updated)
                        setResult(
                            Activity.RESULT_OK,
                            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        )
                        finish()
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_TYPE = "com.lmp.clockweather.EXTRA_WIDGET_TYPE"
    }
}

@Composable
private fun WidgetSettingsScreen(
    initial: WidgetSettingsStore.WidgetSettings,
    onCancel: () -> Unit,
    onSave: (WidgetSettingsStore.WidgetSettings) -> Unit
) {
    var locationMode by remember { mutableStateOf(initial.locationMode) }
    var cityName by remember { mutableStateOf(initial.cityName) }
    var latitude by remember { mutableStateOf(initial.latitude?.toString().orEmpty()) }
    var longitude by remember { mutableStateOf(initial.longitude?.toString().orEmpty()) }
    var temperatureMode by remember { mutableStateOf(initial.temperatureMode) }
    var appearance by remember { mutableStateOf(initial.appearance) }
    var transparency by remember { mutableStateOf(initial.transparency.toFloat()) }
    var showDescription by remember { mutableStateOf(initial.showDescription) }
    var showHighLow by remember { mutableStateOf(initial.showHighLow) }
    var showHumidity by remember { mutableStateOf(initial.showHumidity) }
    var showWind by remember { mutableStateOf(initial.showWind) }
    var showPressure by remember { mutableStateOf(initial.showPressure) }
    var showDate by remember { mutableStateOf(initial.showDate) }
    var use24HourClock by remember { mutableStateOf(initial.use24HourClock) }
    var clockScale by remember { mutableStateOf(initial.clockScale.toFloat()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isClockWidget = initial.type == WidgetSettingsStore.WidgetType.CLOCK_WEATHER
    val isPlusWidget = initial.type == WidgetSettingsStore.WidgetType.WEATHER_PLUS

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Налаштування віджета", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(widgetTypeTitle(initial.type), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

            SectionTitle("Місцезнаходження")
            ChoiceDropdown(
                label = "Джерело погоди",
                selected = locationMode,
                options = WidgetSettingsStore.LocationMode.values().toList(),
                optionLabel = { if (it == WidgetSettingsStore.LocationMode.AUTO) "Автоматична геолокація" else "Збережене місто" },
                onSelected = { locationMode = it }
            )
            if (locationMode == WidgetSettingsStore.LocationMode.SAVED_CITY) {
                OutlinedTextField(
                    value = cityName,
                    onValueChange = { cityName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Назва міста") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Широта") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Довгота") },
                    singleLine = true
                )
                Text("Для вибраного міста вкажи координати. Пошук міста за назвою додамо окремо.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            HorizontalDivider()
            SectionTitle("Температура та оформлення")
            ChoiceDropdown(
                label = "Одиниці температури",
                selected = temperatureMode,
                options = WidgetSettingsStore.TemperatureMode.values().toList(),
                optionLabel = {
                    when (it) {
                        WidgetSettingsStore.TemperatureMode.FOLLOW_APP -> "Як у програмі"
                        WidgetSettingsStore.TemperatureMode.CELSIUS -> "Цельсій (°C)"
                        WidgetSettingsStore.TemperatureMode.FAHRENHEIT -> "Фаренгейт (°F)"
                    }
                },
                onSelected = { temperatureMode = it }
            )
            ChoiceDropdown(
                label = "Стиль віджета",
                selected = appearance,
                options = WidgetSettingsStore.Appearance.values().toList(),
                optionLabel = {
                    when (it) {
                        WidgetSettingsStore.Appearance.MINIMAL_LIGHT -> "Мінімалістичний світлий"
                        WidgetSettingsStore.Appearance.MINIMAL_DARK -> "Мінімалістичний темний"
                        WidgetSettingsStore.Appearance.GLASS -> "Скляний"
                        WidgetSettingsStore.Appearance.SOLID -> "Суцільний фон"
                    }
                },
                onSelected = { appearance = it }
            )
            Text("Прозорість фону: ${transparency.toInt()}%", style = MaterialTheme.typography.bodyMedium)
            Slider(value = transparency, onValueChange = { transparency = it }, valueRange = 0f..100f)

            HorizontalDivider()
            SectionTitle("Відображення інформації")
            SettingSwitch("Опис погоди", showDescription) { showDescription = it }
            SettingSwitch("Максимальна та мінімальна температура", showHighLow) { showHighLow = it }
            SettingSwitch("Вологість", showHumidity) { showHumidity = it }
            SettingSwitch("Вітер", showWind) { showWind = it }
            SettingSwitch("Атмосферний тиск", showPressure) { showPressure = it }
            if (isClockWidget) SettingSwitch("Дата", showDate) { showDate = it }

            if (isClockWidget) {
                HorizontalDivider()
                SectionTitle("Годинник")
                SettingSwitch("24-годинний формат", use24HourClock) { use24HourClock = it }
                Text("Масштаб годинника: ${clockScale.toInt()}%", style = MaterialTheme.typography.bodyMedium)
                Slider(value = clockScale, onValueChange = { clockScale = it }, valueRange = 70f..130f)
            }

            if (isPlusWidget) {
                Text("Показники можна вмикати та вимикати незалежно один від одного.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            validationError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Скасувати") }
                Button(
                    onClick = {
                        val lat = if (locationMode == WidgetSettingsStore.LocationMode.SAVED_CITY) latitude.toDoubleOrNull() else null
                        val lon = if (locationMode == WidgetSettingsStore.LocationMode.SAVED_CITY) longitude.toDoubleOrNull() else null
                        val invalidSavedCity = locationMode == WidgetSettingsStore.LocationMode.SAVED_CITY &&
                            (cityName.isBlank() || lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0)
                        if (invalidSavedCity) {
                            validationError = "Вкажи назву міста та коректні координати: широта −90…90, довгота −180…180."
                        } else {
                            validationError = null
                            onSave(
                                initial.copy(
                                    locationMode = locationMode,
                                    cityName = cityName.trim(),
                                    latitude = lat,
                                    longitude = lon,
                                    temperatureMode = temperatureMode,
                                    appearance = appearance,
                                    transparency = transparency.toInt(),
                                    showDescription = showDescription,
                                    showHighLow = showHighLow,
                                    showHumidity = showHumidity,
                                    showWind = showWind,
                                    showPressure = showPressure,
                                    showDate = showDate,
                                    use24HourClock = use24HourClock,
                                    clockScale = clockScale.toInt()
                                )
                            )
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Зберегти") }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> ChoiceDropdown(
    label: String,
    selected: T,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(optionLabel(selected), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = { expanded = true }) { Text("Змінити") }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option)) },
                        onClick = {
                            onSelected(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

private fun widgetTypeTitle(type: WidgetSettingsStore.WidgetType): String = when (type) {
    WidgetSettingsStore.WidgetType.COMPACT -> "LMP Compact Weather"
    WidgetSettingsStore.WidgetType.WEATHER_PLUS -> "LMP Weather Plus"
    WidgetSettingsStore.WidgetType.CLOCK_WEATHER -> "LMP Clock & Weather"
}
