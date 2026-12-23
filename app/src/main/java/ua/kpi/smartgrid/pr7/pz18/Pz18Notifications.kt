package ua.kpi.smartgrid.pr7.pz18

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.kpi.smartgrid.pr7.DisplayFor
import ua.kpi.smartgrid.pr7.DisplayModeSelector
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt
import kotlin.random.Random

// Шина стану для синхронізації натискань у сповіщеннях із Compose UI
object SmartGridNotificationBus {
    private val _lastEventStatus = MutableStateFlow("Очікування дій користувача...")
    val lastEventStatus = _lastEventStatus.asStateFlow()

    fun updateStatus(status: String) {
        _lastEventStatus.value = status
    }
}

const val CHANNEL_BASIC = "smartgrid_basic"
const val CHANNEL_TEMP = "smartgrid_temp"
const val CHANNEL_LOAD = "smartgrid_load"
const val CHANNEL_INTERACTIVE = "smartgrid_interactive"

fun createSmartGridNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channels = listOf(
            NotificationChannel(CHANNEL_BASIC, "Базові події Smart Grid", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_TEMP, "Перегрів трансформатора", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_LOAD, "Балансування навантаження", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_INTERACTIVE, "Інтерактивні тривоги", NotificationManager.IMPORTANCE_HIGH)
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }
}

private fun canPostNotifications(context: Context): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun Pz18Screen(sensorManager: SensorManager) {
    var mode by remember { mutableStateOf(DisplayFor.BASIC_LEVEL) }
    Column(modifier = Modifier.fillMaxSize()) {
        DisplayModeSelector(selected = mode, onSelectedChange = { mode = it })
        HorizontalDivider()
        when (mode) {
            DisplayFor.BASIC_LEVEL -> Pz18Basic()
            DisplayFor.MIDDLE_LEVEL -> Pz18Medium()
            DisplayFor.ADVANCED_LEVEL -> Pz18Advanced(sensorManager)
        }
    }
}

@Composable
private fun Pz18Basic() {
    val context = LocalContext.current
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Базовий рівень: Локальне сповіщення Smart Grid", style = MaterialTheme.typography.titleMedium)
        Button(onClick = {
            if (canPostNotifications(context)) {
                val notification = NotificationCompat.Builder(context, CHANNEL_BASIC)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("Smart Grid — Статус мережі")
                    .setContentText("Розподіл навантаження на підстанціях оновлено")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .build()
                NotificationManagerCompat.from(context).notify(Random.nextInt(), notification)
            } else {
                Toast.makeText(context, "Надайте дозвіл на сповіщення", Toast.LENGTH_SHORT).show()
            }
        }) {
            Text("Надіслати базове сповіщення")
        }
    }
}

@Composable
private fun Pz18Medium() {
    val context = LocalContext.current
    var tempEnabled by remember { mutableStateOf(true) }
    var loadEnabled by remember { mutableStateOf(true) }

    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Середній рівень: Планування та категорії (WorkManager)", style = MaterialTheme.typography.titleMedium)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = tempEnabled, onCheckedChange = { tempEnabled = it })
            Spacer(Modifier.width(8.dp))
            Text("Категорія: Температура трансформатора")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = loadEnabled, onCheckedChange = { loadEnabled = it })
            Spacer(Modifier.width(8.dp))
            Text("Категорія: Балансування навантаження")
        }

        Button(
            enabled = tempEnabled,
            onClick = {
                scheduleSmartGridWork(
                    context = context,
                    title = "Smart Grid — Температура",
                    message = "Трансформатор ТП-8: перегрів 82°C!",
                    channel = CHANNEL_TEMP,
                    delaySec = 5
                )
            }
        ) {
            Text("Запланувати «Температура» (через 5 с)")
        }

        Button(
            enabled = loadEnabled,
            onClick = {
                scheduleSmartGridWork(
                    context = context,
                    title = "Smart Grid — Навантаження",
                    message = "Рекомендовано перемкнути резервну лінію",
                    channel = CHANNEL_LOAD,
                    delaySec = 10
                )
            }
        ) {
            Text("Запланувати «Навантаження» (через 10 с)")
        }
    }
}

private fun scheduleSmartGridWork(
    context: Context,
    title: String,
    message: String,
    channel: String,
    delaySec: Int
) {
    val request = OneTimeWorkRequestBuilder<NotificationWorker>()
        .setInitialDelay(delaySec.toLong(), TimeUnit.SECONDS)
        .setInputData(workDataOf("title" to title, "message" to message, "channel" to channel))
        .build()
    WorkManager.getInstance(context).enqueue(request)
    Toast.makeText(context, "Заплановано «$title» через $delaySec с", Toast.LENGTH_SHORT).show()
}

class NotificationWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    override fun doWork(): Result {
        val title = inputData.getString("title") ?: "Smart Grid"
        val message = inputData.getString("message") ?: "Подія в мережі"
        val channel = inputData.getString("channel") ?: CHANNEL_BASIC

        if (canPostNotifications(applicationContext)) {
            val notification = NotificationCompat.Builder(applicationContext, channel)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(applicationContext).notify(Random.nextInt(), notification)
        }
        return Result.success()
    }
}

@Composable
private fun Pz18Advanced(sensorManager: SensorManager) {
    val context = LocalContext.current
    val status by SmartGridNotificationBus.lastEventStatus.collectAsState()
    var liveAccel by remember { mutableFloatStateOf(0f) }

    // Синхронізація актуальних даних сенсора в реальному часі
    DisposableEffect(sensorManager) {
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    liveAccel = sqrt(
                        it.values[0] * it.values[0] +
                                it.values[1] * it.values[1] +
                                it.values[2] * it.values[2]
                    )
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        accel?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Просунутий рівень: Інтерактивні сповіщення + UI", style = MaterialTheme.typography.titleMedium)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Актуальний сенсор вузла: ${"%.2f".format(liveAccel)} м/с²")
                Spacer(Modifier.height(4.dp))
                Text("Статус останньої дії:", style = MaterialTheme.typography.labelMedium)
                Text(status, color = MaterialTheme.colorScheme.primary)
            }
        }

        Button(onClick = {
            sendInteractiveAlert(context, liveAccel)
        }) {
            Text("Надіслати інтерактивну тривогу")
        }
    }
}

private fun sendInteractiveAlert(context: Context, sensorVal: Float) {
    if (!canPostNotifications(context)) {
        Toast.makeText(context, "Немає дозволу на сповіщення", Toast.LENGTH_SHORT).show()
        return
    }
    val notificationId = 2001

    val confirmIntent = Intent(context, NotificationActionReceiver::class.java).apply {
        action = "CONFIRM"
        putExtra("notification_id", notificationId)
    }
    val confirmPending = PendingIntent.getBroadcast(
        context, notificationId + 1, confirmIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
        action = "SNOOZE"
        putExtra("notification_id", notificationId)
    }
    val snoozePending = PendingIntent.getBroadcast(
        context, notificationId + 2, snoozeIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_INTERACTIVE)
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setContentTitle("Smart Grid — Тривога підстанції")
        .setContentText("Вібрація: ${"%.2f".format(sensorVal)} м/с². Підтвердити перемикання?")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .addAction(android.R.drawable.ic_input_add, "Підтвердити", confirmPending)
        .addAction(android.R.drawable.ic_menu_recent_history, "Відкласти", snoozePending)
        .build()

    NotificationManagerCompat.from(context).notify(notificationId, notification)
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("notification_id", -1)
        val manager = NotificationManagerCompat.from(context)

        when (intent.action) {
            "CONFIRM" -> {
                SmartGridNotificationBus.updateStatus("✅ Подію підтверджено оператором")
                Toast.makeText(context, "Перемикання підтверджено", Toast.LENGTH_SHORT).show()
                if (id != -1) manager.cancel(id)
            }
            "SNOOZE" -> {
                SmartGridNotificationBus.updateStatus("⏳ Подію відкладено на 5 хв")
                Toast.makeText(context, "Сповіщення відкладено", Toast.LENGTH_SHORT).show()
                if (id != -1) manager.cancel(id)
            }
        }
    }
}