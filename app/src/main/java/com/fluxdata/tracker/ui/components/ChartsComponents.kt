package com.fluxdata.tracker.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fluxdata.tracker.domain.HeatmapCell
import com.fluxdata.tracker.domain.TimePoint
import com.fluxdata.tracker.ui.theme.MobileBlue
import com.fluxdata.tracker.ui.theme.WifiGreen
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter

@Composable
fun UsageLineChart(
    series: List<TimePoint>,
    modifier: Modifier = Modifier
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
        factory = { ctx ->
            LineChart(ctx).apply {
                description.isEnabled = false
                axisRight.isEnabled = false
                legend.isEnabled = true
                setTouchEnabled(true)
                isDragEnabled = true
                setScaleEnabled(false)
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.granularity = 1f
            }
        },
        update = { chart ->
            val wifiEntries = series.mapIndexed { idx, p ->
                Entry(idx.toFloat(), p.wifiBytes / (1024f * 1024f))
            }
            val mobileEntries = series.mapIndexed { idx, p ->
                Entry(idx.toFloat(), p.mobileBytes / (1024f * 1024f))
            }

            val wifiSet = LineDataSet(wifiEntries, "Wi-Fi (Mo)").apply {
                color = WifiGreen.toArgb()
                setCircleColor(WifiGreen.toArgb())
                lineWidth = 2.2f
                circleRadius = 3f
                setDrawValues(false)
                mode = LineDataSet.Mode.CUBIC_BEZIER
            }
            val mobileSet = LineDataSet(mobileEntries, "Mobile (Mo)").apply {
                color = MobileBlue.toArgb()
                setCircleColor(MobileBlue.toArgb())
                lineWidth = 2.2f
                circleRadius = 3f
                setDrawValues(false)
                mode = LineDataSet.Mode.CUBIC_BEZIER
            }

            chart.xAxis.textColor = labelColor
            chart.axisLeft.textColor = labelColor
            chart.legend.textColor = labelColor
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(series.map { it.label })
            chart.data = if (series.isEmpty()) null else LineData(wifiSet, mobileSet)
            chart.invalidate()
        }
    )
}

@Composable
fun StackedWifiMobileBarChart(
    series: List<TimePoint>,
    modifier: Modifier = Modifier
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
        factory = { ctx ->
            BarChart(ctx).apply {
                description.isEnabled = false
                axisRight.isEnabled = false
                legend.isEnabled = true
                setTouchEnabled(true)
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.granularity = 1f
            }
        },
        update = { chart ->
            val entries = series.mapIndexed { idx, p ->
                BarEntry(
                    idx.toFloat(),
                    floatArrayOf(
                        p.mobileBytes / (1024f * 1024f),
                        p.wifiBytes / (1024f * 1024f)
                    )
                )
            }
            val dataSet = BarDataSet(entries, "").apply {
                stackLabels = arrayOf("Mobile (Mo)", "Wi-Fi (Mo)")
                setColors(MobileBlue.toArgb(), WifiGreen.toArgb())
                setDrawValues(false)
            }

            chart.xAxis.textColor = labelColor
            chart.axisLeft.textColor = labelColor
            chart.legend.textColor = labelColor
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(series.map { it.label })
            chart.data = if (series.isEmpty()) null else BarData(dataSet).apply { barWidth = 0.6f }
            chart.invalidate()
        }
    )
}

@Composable
fun NetworkDonutChart(
    entries: List<Pair<String, Float>>,
    colors: List<Color>,
    centerText: String,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val legendColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
        factory = { ctx ->
            PieChart(ctx).apply {
                description.isEnabled = false
                isDrawHoleEnabled = true
                holeRadius = 60f
                transparentCircleRadius = 65f
                setHoleColor(AndroidColor.TRANSPARENT)
                setDrawEntryLabels(false)
                legend.isEnabled = true
            }
        },
        update = { chart ->
            val pieEntries = entries.filter { it.second > 0f }.map { PieEntry(it.second, it.first) }
            val dataSet = PieDataSet(pieEntries, "").apply {
                setColors(colors.map { it.toArgb() })
                sliceSpace = 2f
                setDrawValues(false)
            }
            chart.centerText = centerText
            chart.setCenterTextColor(textColor)
            chart.setCenterTextSize(13f)
            chart.legend.textColor = legendColor
            chart.data = if (pieEntries.isEmpty()) null else PieData(dataSet)
            chart.invalidate()
        }
    )
}

@Composable
fun UsageHeatmap(
    cells: List<HeatmapCell>,
    modifier: Modifier = Modifier
) {
    val days = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
    val maxBytes = (cells.maxOfOrNull { it.bytes } ?: 1L).coerceAtLeast(1L)
    val baseEmpty = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("0h", "6h", "12h", "18h", "23h").forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val byKey = cells.associateBy { it.dayOfWeek to it.hour }
        for (d in 0 until 7) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(
                    text = days[d],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(30.dp)
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(16.dp)
                ) {
                    val gap = 2.dp.toPx()
                    val cellW = (size.width - gap * 23) / 24f
                    for (h in 0 until 24) {
                        val bytes = byKey[d to h]?.bytes ?: 0L
                        val intensity = (bytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)
                        val color = if (bytes == 0L) baseEmpty else primary.copy(alpha = 0.2f + 0.8f * intensity)
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(h * (cellW + gap), 0f),
                            size = Size(cellW, size.height),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }
            }
        }
    }
}
