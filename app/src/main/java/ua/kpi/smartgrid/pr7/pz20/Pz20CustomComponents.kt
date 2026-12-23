package ua.kpi.smartgrid.pr7.pz20

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ua.kpi.smartgrid.pr7.DisplayFor
import ua.kpi.smartgrid.pr7.DisplayModeSelector
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun Pz20Screen(sensorManager: SensorManager) {
    var mode by remember { mutableStateOf(DisplayFor.BASIC_LEVEL) }
    val accelerometer = remember { sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val gyroscope = remember { sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) }

    Column(modifier = Modifier.fillMaxSize()) {
        DisplayModeSelector(selected = mode, onSelectedChange = { mode = it })
        HorizontalDivider()
        when (mode) {
            DisplayFor.BASIC_LEVEL -> Pz20Basic(sensorManager, accelerometer)
            DisplayFor.MIDDLE_LEVEL -> Pz20Medium(sensorManager, accelerometer)
            DisplayFor.ADVANCED_LEVEL -> Pz20Advanced(sensorManager, accelerometer, gyroscope)
        }
    }
}

@Composable
private fun Pz20Basic(sensorManager: SensorManager, accelerometer: Sensor?) {
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(accelerometer) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    tiltX = it.values[0]
                    tiltY = it.values[1]
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val animatedX by animateFloatAsState(targetValue = (tiltX * 15f).coerceIn(-120f, 120f), label = "x")
    val animatedY by animateFloatAsState(targetValue = (tiltY * 15f).coerceIn(-120f, 120f), label = "y")

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Базовий: Індикатор відхилення опори ЛЕП", style = MaterialTheme.typography.titleMedium)
        Text("X: ${"%.2f".format(tiltX)} | Y: ${"%.2f".format(tiltY)}")
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFFECEFF1)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(x = animatedX.dp, y = (-animatedY).dp)
                    .size(56.dp)
                    .background(Color(0xFFD32F2F), shape = CircleShape)
            )
        }
    }
}

@Composable
private fun Pz20Medium(sensorManager: SensorManager, accelerometer: Sensor?) {
    var tiltMagnitude by remember { mutableFloatStateOf(0f) }

    DisposableEffect(accelerometer) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    tiltMagnitude = sqrt(it.values[0] * it.values[0] + it.values[1] * it.values[1])
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val animatedTilt by animateFloatAsState(
        targetValue = tiltMagnitude,
        animationSpec = tween(durationMillis = 150),
        label = "tilt"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Середній: Дуговий індикатор вібрації", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("Амплітуда нахилу: ${"%.2f".format(animatedTilt)} м/с²", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(24.dp))

        val gaugeColor = when {
            animatedTilt > 10f -> Color(0xFFD32F2F)
            animatedTilt > 5f -> Color(0xFFF57C00)
            else -> Color(0xFF388E3C)
        }

        Canvas(modifier = Modifier.size(220.dp)) {
            // Фонове кільце шкали
            drawArc(
                color = Color.LightGray.copy(alpha = 0.4f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 24f)
            )
            // Активна дуга показника
            val sweepAngle = (animatedTilt * 24f).coerceIn(0f, 360f)
            drawArc(
                color = gaugeColor,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = Stroke(width = 24f, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun Pz20Advanced(
    sensorManager: SensorManager,
    accelerometer: Sensor?,
    gyroscope: Sensor?
) {
    var accelX by remember { mutableFloatStateOf(0f) }
    var accelY by remember { mutableFloatStateOf(0f) }
    var gyroZ by remember { mutableFloatStateOf(0f) }

    // Користувацькі налаштування компоненту (масштаб та колір)
    var vectorScale by remember { mutableFloatStateOf(1.0f) }
    val palette = listOf("Синій" to Color.Blue, "Зелений" to Color(0xFF2E7D32), "Фіолетовий" to Color(0xFF6A1B9A))
    var selectedColorIndex by remember { mutableIntStateOf(0) }

    DisposableEffect(accelerometer, gyroscope) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    when (it.sensor.type) {
                        Sensor.TYPE_ACCELEROMETER -> {
                            accelX = it.values[0]
                            accelY = it.values[1]
                        }
                        Sensor.TYPE_GYROSCOPE -> gyroZ = it.values[2]
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        accelerometer?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        gyroscope?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val animX by animateFloatAsState(targetValue = accelX, label = "ax")
    val animY by animateFloatAsState(targetValue = accelY, label = "ay")
    val animGyro by animateFloatAsState(targetValue = gyroZ, label = "gz")

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Просунутий: Векторний радар Smart Grid", style = MaterialTheme.typography.titleMedium)
        Text("Акселерометр X: ${"%.2f".format(animX)}, Y: ${"%.2f".format(animY)}")
        Text("Гіроскоп Z: ${"%.2f".format(animGyro)} рад/с")

        Spacer(Modifier.height(16.dp))
        SmartGridVectorCanvas(
            accelX = animX,
            accelY = animY,
            gyroZ = animGyro,
            accelColor = palette[selectedColorIndex].second,
            scale = vectorScale,
            modifier = Modifier.size(220.dp)
        )

        Spacer(Modifier.height(16.dp))
        Text("Масштаб вектора: ${"%.1f".format(vectorScale)}x")
        Slider(
            value = vectorScale,
            onValueChange = { vectorScale = it },
            valueRange = 0.5f..2.0f
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEachIndexed { idx, (name, _) ->
                OutlinedButton(
                    onClick = { selectedColorIndex = idx },
                    enabled = selectedColorIndex != idx
                ) { Text(name) }
            }
        }
    }
}

@Composable
private fun SmartGridVectorCanvas(
    accelX: Float,
    accelY: Float,
    gyroZ: Float,
    accelColor: Color,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (size.minDimension / 2f) - 16f

        // Координатна сітка радара
        drawCircle(color = Color.LightGray, radius = radius, center = center, style = Stroke(2f))
        drawLine(Color.LightGray, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 2f)
        drawLine(Color.LightGray, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 2f)

        // Вектор акселерометра
        val endAccel = Offset(
            (center.x + accelX * 12f * scale).coerceIn(0f, size.width),
            (center.y - accelY * 12f * scale).coerceIn(0f, size.height)
        )
        drawLine(color = accelColor, start = center, end = endAccel, strokeWidth = 8f, cap = StrokeCap.Round)

        // Вектор гіроскопа (червоний)
        val angle = atan2(gyroZ, 1f)
        val gyroLen = radius * 0.7f * scale.coerceAtMost(1.3f)
        val endGyro = Offset(center.x + gyroLen * cos(angle), center.y + gyroLen * sin(angle))
        drawLine(color = Color.Red, start = center, end = endGyro, strokeWidth = 6f, cap = StrokeCap.Round)
    }
}