package ua.kpi.smartgrid.pr7.pz19

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.CombinedChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Description
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import ua.kpi.smartgrid.pr7.DisplayFor
import ua.kpi.smartgrid.pr7.DisplayModeSelector
import kotlin.random.Random

@Composable
fun Pz19Screen() {
    var mode by remember { mutableStateOf(DisplayFor.BASIC_LEVEL) }
    Column(modifier = Modifier.fillMaxSize()) {
        DisplayModeSelector(selected = mode, onSelectedChange = { mode = it })
        HorizontalDivider()
        when (mode) {
            DisplayFor.BASIC_LEVEL -> Pz19Basic()
            DisplayFor.MIDDLE_LEVEL -> Pz19Medium()
            DisplayFor.ADVANCED_LEVEL -> Pz19Advanced()
        }
    }
}

@Composable
private fun Pz19Basic() {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Базовий: Добове навантаження Smart Grid (кВт)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        AndroidView(
            factory = { context ->
                LineChart(context).apply {
                    val random = Random(42)
                    val entries = (0..23).map { hour ->
                        Entry(hour.toFloat(), 120f + random.nextFloat() * 80f)
                    }
                    val dataSet = LineDataSet(entries, "Навантаження мережі (кВт)").apply {
                        color = AndroidColor.BLUE
                        lineWidth = 2.5f
                        setDrawCircles(true)
                        setDrawValues(false)
                    }
                    data = LineData(dataSet)
                    description = Description().apply { text = "Години доби" }
                    axisRight.isEnabled = false
                    setTouchEnabled(true)
                    setPinchZoom(true)
                    setScaleEnabled(true)
                    animateX(800)
                }
            },
            modifier = Modifier.fillMaxWidth().height(320.dp)
        )
    }
}

@Composable
private fun Pz19Medium() {
    val zones = remember { listOf("Північ", "Південь", "Схід", "Захід", "Центр") }
    var selectedBar by remember { mutableStateOf<Pair<String, Float>?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Середній: Розподіл по підстанціях Smart Grid", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
            AndroidView(
                factory = { context ->
                    BarChart(context).apply {
                        val random = Random(123)
                        val entries = zones.mapIndexed { idx, _ ->
                            BarEntry(idx.toFloat(), 80f + random.nextFloat() * 120f)
                        }
                        val dataSet = BarDataSet(entries, "Споживання (кВт)").apply {
                            color = AndroidColor.rgb(103, 80, 164)
                            valueTextColor = AndroidColor.BLACK
                            valueTextSize = 11f
                            isHighlightEnabled = true
                        }
                        xAxis.valueFormatter = object : ValueFormatter() {
                            override fun getFormattedValue(value: Float): String =
                                zones.getOrNull(value.toInt()) ?: ""
                        }
                        xAxis.granularity = 1f
                        xAxis.isGranularityEnabled = true
                        axisRight.isEnabled = false
                        data = BarData(dataSet)
                        description.text = "Підстанції"
                        setTouchEnabled(true)
                        setPinchZoom(true)
                        animateY(800)

                        setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                            override fun onValueSelected(e: Entry?, h: Highlight?) {
                                e?.let {
                                    val zone = zones.getOrNull(it.x.toInt()) ?: return
                                    selectedBar = zone to it.y
                                }
                            }
                            override fun onNothingSelected() { selectedBar = null }
                        })
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            selectedBar?.let { (zone, power) ->
                Card(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = "Підстанція: $zone\nПотужність: ${"%.1f".format(power)} кВт",
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Pz19Advanced() {
    val intervals = listOf("Години", "Дні", "Тижні")
    var selectedInterval by remember { mutableStateOf("Години") }
    var selectedPoint by remember { mutableStateOf<Pair<String, Float>?>(null) }

    // Генеруємо стабільні дані залежно від інтервалу для графіка та статистики
    val chartDataset = remember(selectedInterval) {
        val random = Random(321)
        when (selectedInterval) {
            "Години" -> (0..23).map { "$it:00" to (100f + random.nextFloat() * 100f) }
            "Дні" -> (1..7).map { "День $it" to (400f + random.nextFloat() * 250f) }
            else -> (1..4).map { "Тиждень $it" to (1800f + random.nextFloat() * 700f) }
        }
    }

    val avgLoad = remember(chartDataset) { chartDataset.map { it.second }.average() }
    val peakLoad = remember(chartDataset) { chartDataset.maxOfOrNull { it.second } ?: 0f }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Просунутий: Комбінований графік Smart Grid", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            intervals.forEach { item ->
                Button(
                    onClick = {
                        selectedInterval = item
                        selectedPoint = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedInterval == item)
                            MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondary
                    )
                ) { Text(item) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Середнє: ${"%.1f".format(avgLoad)} кВт", style = MaterialTheme.typography.labelLarge)
            Text("Пікове: ${"%.1f".format(peakLoad)} кВт", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.fillMaxWidth().height(340.dp)) {
            AndroidView(
                factory = { context ->
                    CombinedChart(context).apply {
                        description.text = "Smart Grid"
                        setTouchEnabled(true)
                        setPinchZoom(true)
                        setScaleEnabled(true)
                        axisRight.isEnabled = false
                        xAxis.granularity = 1f
                        xAxis.isGranularityEnabled = true
                    }
                },
                update = { chart ->
                    val labels = chartDataset.map { it.first }
                    val barEntries = chartDataset.mapIndexed { i, p -> BarEntry(i.toFloat(), p.second) }
                    val lineEntries = chartDataset.mapIndexed { i, p -> Entry(i.toFloat(), p.second) }

                    val barSet = BarDataSet(barEntries, "Факт (кВт)").apply {
                        color = AndroidColor.rgb(186, 104, 200)
                        setDrawValues(false)
                    }
                    val lineSet = LineDataSet(lineEntries, "Тренд (кВт)").apply {
                        color = AndroidColor.BLUE
                        lineWidth = 2.5f
                        setDrawCircles(true)
                        setDrawValues(false)
                        mode = LineDataSet.Mode.CUBIC_BEZIER
                    }

                    val combined = CombinedData().apply {
                        setData(BarData(barSet))
                        setData(LineData(lineSet))
                    }
                    chart.data = combined
                    chart.xAxis.valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float): String =
                            labels.getOrNull(value.toInt()) ?: ""
                    }
                    chart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                        override fun onValueSelected(e: Entry?, h: Highlight?) {
                            e?.let {
                                val lbl = labels.getOrNull(it.x.toInt()) ?: return
                                selectedPoint = lbl to it.y
                            }
                        }
                        override fun onNothingSelected() { selectedPoint = null }
                    })
                    chart.invalidate()
                },
                modifier = Modifier.fillMaxSize()
            )

            selectedPoint?.let { (label, value) ->
                Card(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = "Інтервал: $label\nНавантаження: ${"%.1f".format(value)} кВт",
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}