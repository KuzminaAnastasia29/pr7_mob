package ua.kpi.smartgrid.pr7

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import ua.kpi.smartgrid.pr7.pz17.Pz17Screen
import ua.kpi.smartgrid.pr7.pz18.Pz18Screen
import ua.kpi.smartgrid.pr7.pz18.createSmartGridNotificationChannels
import ua.kpi.smartgrid.pr7.pz19.Pz19Screen
import ua.kpi.smartgrid.pr7.pz20.Pz20Screen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Фіксуємо портретну орієнтацію для коректної роботи сенсорів (ПЗ №20)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        val sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        createSmartGridNotificationChannels(this)
        requestNotificationPermissionIfNeeded()

        setContent {
            MaterialTheme {
                var selectedTab by remember { mutableIntStateOf(0) }
                val tabs = listOf("ПЗ 17", "ПЗ 18", "ПЗ 19", "ПЗ 20")

                Scaffold(
                    topBar = {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            TabRow(selectedTabIndex = selectedTab) {
                                tabs.forEachIndexed { index, title ->
                                    Tab(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        text = { Text(title) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> Pz17Screen(sensorManager)
                            1 -> Pz18Screen(sensorManager)
                            2 -> Pz19Screen()
                            3 -> Pz20Screen(sensorManager)
                        }
                    }
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }
}