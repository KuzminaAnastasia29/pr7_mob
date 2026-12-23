package ua.kpi.smartgrid.pr7.pz17

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ua.kpi.smartgrid.pr7.DisplayFor
import ua.kpi.smartgrid.pr7.DisplayModeSelector
import kotlin.math.sqrt

@Composable
fun Pz17Screen(sensorManager: SensorManager) {
    var mode by remember { mutableStateOf(DisplayFor.BASIC_LEVEL) }
    val accelerometer = remember { sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val lightSensor = remember { sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT) }
    val gyroscope = remember { sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) }

    Column(modifier = Modifier.fillMaxSize()) {
        DisplayModeSelector(selected = mode, onSelectedChange = { mode = it })
        HorizontalDivider()
        when (mode) {
            DisplayFor.BASIC_LEVEL -> Pz17Basic(sensorManager, accelerometer)
            DisplayFor.MIDDLE_LEVEL -> Pz17Medium(sensorManager, accelerometer, lightSensor)
            DisplayFor.ADVANCED_LEVEL -> Pz17Advanced(
                sensorManager = sensorManager,
                sensors = listOfNotNull(accelerometer, lightSensor, gyroscope)
            )
        }
    }
}

@Composable
private fun Pz17Basic(sensorManager: SensorManager, accelerometer: Sensor?) {
    var accelMagnitude by remember { mutableFloatStateOf(0f) }

    // Реєстрація слухача сенсора з автоматичною відпискою
    DisposableEffect(accelerometer) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    val x = it.values[0]; val y = it.values[1]; val z = it.values[2]
                    val mag = sqrt(x * x + y * y + z * z)
                    if (!mag.isNaN() && mag.isFinite()) accelMagnitude = mag
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            "Базовий рівень: Моніторинг вібрації вузла Smart Grid",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Акселерометр (модуль прискорення)")
                Text(
                    text = "${"%.2f".format(accelMagnitude)} м/с²",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun Pz17Medium(
    sensorManager: SensorManager,
    accelerometer: Sensor?,
    lightSensor: Sensor?
) {
    var accelVal by remember { mutableFloatStateOf(0f) }
    var lightVal by remember { mutableFloatStateOf(0f) }

    DisposableEffect(accelerometer, lightSensor) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    when (it.sensor.type) {
                        Sensor.TYPE_ACCELEROMETER -> {
                            accelVal = sqrt(
                                it.values[0] * it.values[0] +
                                        it.values[1] * it.values[1] +
                                        it.values[2] * it.values[2]
                            )
                        }
                        Sensor.TYPE_LIGHT -> lightVal = it.values[0]
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        lightSensor?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Середній рівень: Сенсори підстанції Smart Grid",
            style = MaterialTheme.typography.titleMedium
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Вібрація трансформатора (Акселерометр)", style = MaterialTheme.typography.titleSmall)
                Text("Показник: ${"%.2f".format(accelVal)} м/с²")
                Text("Стан: ${if (accelVal > 12f) "Підвищена вібрація" else "Норма"}", color = Color.Gray)
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Освітленість / Інсоляція вузла (Датчик світла)", style = MaterialTheme.typography.titleSmall)
                Text("Показник: ${"%.1f".format(lightVal)} lx")
                Text(
                    "Оцінка генерації: ${if (lightVal > 5000f) "Висока" else "Низька / Хмарно"}",
                    color = Color.Gray
                )
            }
        }
    }
}

private data class SensorReading(
    val type: Int,
    val label: String,
    val value: Float,
    val unit: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Pz17Advanced(sensorManager: SensorManager, sensors: List<Sensor>) {
    var readings by remember { mutableStateOf(emptyMap<Int, SensorReading>()) }
    var enabledTypes by remember { mutableStateOf(sensors.map { it.type }.toSet()) }
    var threshold by remember { mutableFloatStateOf(15f) }
    var onlyAboveThreshold by remember { mutableStateOf(false) }
    var sortDescending by remember { mutableStateOf(true) }
    DisposableEffect(sensors) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let { ev ->
                    val (label, value, unit) = when (ev.sensor.type) {
                        Sensor.TYPE_ACCELEROMETER -> Triple(
                            "Акселерометр (вібрація)",
                            sqrt(ev.values[0] * ev.values[0] + ev.values[1] * ev.values[1] + ev.values[2] * ev.values[2]),
                            "м/с²"
                        )
                        Sensor.TYPE_LIGHT -> Triple("Датчик світла (інсоляція)", ev.values[0], "lx")
                        Sensor.TYPE_GYROSCOPE -> Triple(
                            "Гіроскоп (обертання)",
                            sqrt(ev.values[0] * ev.values[0] + ev.values[1] * ev.values[1] + ev.values[2] * ev.values[2]),
                            "рад/с"
                        )
                        else -> Triple(ev.sensor.name, ev.values.firstOrNull() ?: 0f, "")
                    }
                    readings = readings + (ev.sensor.type to SensorReading(ev.sensor.type, label, value, unit))
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensors.forEach {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val filteredList = readings.values
        .filter { it.type in enabledTypes }
        .filter { !onlyAboveThreshold || it.value > threshold }
        .let { list ->
            if (sortDescending) list.sortedByDescending { it.value }
            else list.sortedBy { it.label }
        }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Просунутий рівень: Панель моніторингу Smart Grid", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))

        // Вибір активних сенсорів
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sensors.forEach { sensor ->
                val shortName = when (sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> "Аксел."
                    Sensor.TYPE_LIGHT -> "Світло"
                    Sensor.TYPE_GYROSCOPE -> "Гіроскоп"
                    else -> sensor.name.take(8)
                }
                val isSelected = sensor.type in enabledTypes
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        enabledTypes = if (isSelected) enabledTypes - sensor.type else enabledTypes + sensor.type
                    },
                    label = { Text(shortName) }
                )
            }
        }

        // Поріг тривоги
        Text("Поріг попередження: ${"%.1f".format(threshold)}")
        Slider(
            value = threshold,
            onValueChange = { threshold = it },
            valueRange = 0f..50f
        )

        // Фільтр та сортування
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = onlyAboveThreshold,
                onClick = { onlyAboveThreshold = !onlyAboveThreshold },
                label = { Text("Лише перевищення") }
            )
            OutlinedButton(onClick = { sortDescending = !sortDescending }) {
                Text(if (sortDescending) "Сорт: за знач. ↓" else "Сорт: за назвою")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filteredList, key = { it.type }) { item ->
                val isAlert = item.value > threshold
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isAlert) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(item.label, style = MaterialTheme.typography.titleSmall)
                            Text("${"%.2f".format(item.value)} ${item.unit}")
                        }
                        if (isAlert) {
                            Text(
                                "⚠ ПОРІГ!",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}