package com.example.meteomap.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.meteomap.domain.model.ForecastTimestamp
import com.example.meteomap.domain.model.WeatherObservation
import com.example.meteomap.ui.theme.utcInstant
import java.time.Instant
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private const val PAST_HOURS = 72f
private const val FUTURE_HOURS = 48f

private enum class TrendMetric(val label: String, val icon: ImageVector, val unit: String, val bars: Boolean) {
    TEMPERATURE("Temperature", Icons.Filled.Thermostat, "°", bars = false),
    WIND("Wind", Icons.Filled.Air, " m/s", bars = false),
    RAIN("Rain", Icons.Filled.Umbrella, " mm", bars = true);

    fun measured(o: WeatherObservation): Double? = when (this) {
        TEMPERATURE -> o.airTemperature
        WIND -> o.windSpeed
        RAIN -> o.precipitation
    }

    fun forecast(f: ForecastTimestamp): Double? = when (this) {
        TEMPERATURE -> f.airTemperature
        WIND -> f.windSpeed
        RAIN -> f.totalPrecipitation
    }
}

/** A value at a time, in hours relative to now (negative = past). */
private data class TrendPoint(val hour: Float, val value: Float)

/**
 * Temperature, wind and rain over the past 3 days (measured at the nearest station) and the
 * next 2 days (forecast), on one chart with a "Now" line between them.
 */
@Composable
internal fun TrendSection(
    history: HistoryState,
    forecast: List<ForecastTimestamp>,
    onRetry: () -> Unit
) {
    var metric by rememberSaveable { mutableStateOf(TrendMetric.TEMPERATURE) }
    val now = remember(forecast, history) { Instant.now() }

    val observations = (history as? HistoryState.Ready)?.history?.observations.orEmpty()
    val past = remember(observations, metric, now) {
        observations.mapNotNull { o ->
            val value = metric.measured(o) ?: return@mapNotNull null
            val time = utcInstant(o.observationTimeUtc) ?: return@mapNotNull null
            TrendPoint(hoursFrom(now, time), value.toFloat())
        }.filter { it.hour >= -PAST_HOURS && it.hour <= 0f }
    }
    val future = remember(forecast, metric, now) {
        forecast.mapNotNull { f ->
            val value = metric.forecast(f) ?: return@mapNotNull null
            val time = utcInstant(f.forecastTimeUtc) ?: return@mapNotNull null
            TrendPoint(hoursFrom(now, time), value.toFloat())
        }.filter { it.hour >= -1f && it.hour <= FUTURE_HOURS }
    }

    Column {
        Text("Past 3 days and next 2", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        MetricTabs(selected = metric, onSelect = { metric = it })
        Spacer(Modifier.height(14.dp))

        if (history is HistoryState.Loading) {
            Box(Modifier.fillMaxWidth().height(CHART_HEIGHT), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
            }
        } else {
            TrendChart(past = past, future = future, bars = metric.bars, unit = metric.unit)
        }

        Spacer(Modifier.height(10.dp))
        Legend()
        Spacer(Modifier.height(6.dp))
        HistoryNote(history = history, metric = metric, past = past, onRetry = onRetry)
    }
}

private val CHART_HEIGHT = 190.dp

private fun hoursFrom(now: Instant, time: Instant): Float =
    (time.epochSecond - now.epochSecond) / 3600f

@Composable
private fun MetricTabs(selected: TrendMetric, onSelect: (TrendMetric) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.surfaceVariant)
            .padding(4.dp)
    ) {
        TrendMetric.entries.forEach { m ->
            val isSelected = m == selected
            val content = if (isSelected) colors.onPrimary else colors.onSurfaceVariant
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.primary else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(m) }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(m.icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(m.label, style = MaterialTheme.typography.labelLarge, color = content)
            }
        }
    }
}

@Composable
private fun TrendChart(past: List<TrendPoint>, future: List<TrendPoint>, bars: Boolean, unit: String) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val nowStyle = labelStyle.copy(color = colors.tertiary)

    val all = past + future
    if (all.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(CHART_HEIGHT), contentAlignment = Alignment.Center) {
            Text("No data", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        return
    }

    // Nice round y-range; rain always starts at zero.
    val rawMin = if (bars) 0f else all.minOf { it.value }
    val rawMax = all.maxOf { it.value }
    // Temperature can go below zero; wind and rain can't.
    val yMin = if (unit == "°") floor(rawMin - 1f) else max(0f, floor(rawMin - 1f))
    val yMax = if (bars) max(1f, ceil(rawMax)) else ceil(rawMax + 1f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(CHART_HEIGHT)
            .semantics { contentDescription = "Chart from 3 days ago to 2 days ahead" }
    ) {
        val leftPad = 36.dp.toPx()
        val bottomPad = 20.dp.toPx()
        val plotW = size.width - leftPad
        val plotH = size.height - bottomPad
        fun x(hour: Float) = leftPad + (hour + PAST_HOURS) / (PAST_HOURS + FUTURE_HOURS) * plotW
        fun y(v: Float) = plotH - (v - yMin) / (yMax - yMin) * plotH

        // Horizontal grid with value labels.
        val grid = colors.outlineVariant
        for (i in 0..2) {
            val v = yMin + (yMax - yMin) * i / 2f
            val gy = y(v)
            drawLine(grid, Offset(leftPad, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            val number = if (bars && yMax < 5) "%.1f".format(v) else v.roundToInt().toString()
            val text = if (unit == "°") "$number°" else number
            val layout = measurer.measure(text, labelStyle)
            drawText(layout, topLeft = Offset(0f, gy - layout.size.height / 2f))
        }

        // Day ticks along the bottom.
        listOf(-72f to "3d ago", -48f to "2d ago", -24f to "1d ago", 0f to "Now", 24f to "+1d", 48f to "+2d")
            .forEach { (hour, label) ->
                val layout = measurer.measure(label, if (hour == 0f) nowStyle else labelStyle)
                val lx = (x(hour) - layout.size.width / 2f).coerceIn(leftPad, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(lx, plotH + 4.dp.toPx()))
            }

        if (bars) {
            val barW = max(2.dp.toPx(), plotW / (PAST_HOURS + FUTURE_HOURS) * 0.7f)
            past.forEach { p ->
                if (p.value > 0f) drawRect(
                    colors.primary,
                    topLeft = Offset(x(p.hour) - barW / 2, y(p.value)),
                    size = Size(barW, plotH - y(p.value))
                )
            }
            future.forEach { p ->
                if (p.value > 0f) drawRect(
                    colors.primary.copy(alpha = 0.35f),
                    topLeft = Offset(x(p.hour) - barW / 2, y(p.value)),
                    size = Size(barW, plotH - y(p.value))
                )
            }
        } else {
            if (past.size >= 2) {
                val line = Path().apply {
                    past.forEachIndexed { i, p -> if (i == 0) moveTo(x(p.hour), y(p.value)) else lineTo(x(p.hour), y(p.value)) }
                }
                val fill = Path().apply {
                    addPath(line)
                    lineTo(x(past.last().hour), plotH)
                    lineTo(x(past.first().hour), plotH)
                    close()
                }
                drawPath(fill, Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.22f), Color.Transparent), endY = plotH))
                drawPath(line, colors.primary, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            }
            if (future.size >= 2) {
                val line = Path().apply {
                    future.forEachIndexed { i, p -> if (i == 0) moveTo(x(p.hour), y(p.value)) else lineTo(x(p.hour), y(p.value)) }
                }
                drawPath(
                    line,
                    colors.primary.copy(alpha = 0.7f),
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
                    )
                )
            }
        }

        // "Now" divider.
        drawLine(
            colors.tertiary,
            Offset(x(0f), 0f),
            Offset(x(0f), plotH),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        )
    }
}

@Composable
private fun Legend() {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(18.dp).height(3.dp).clip(CircleShape).background(colors.primary))
        Spacer(Modifier.width(6.dp))
        Text("Measured", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Row {
            repeat(3) {
                Box(Modifier.width(4.dp).height(3.dp).background(colors.primary.copy(alpha = 0.7f)))
                Spacer(Modifier.width(3.dp))
            }
        }
        Spacer(Modifier.width(3.dp))
        Text("Forecast", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun HistoryNote(
    history: HistoryState,
    metric: TrendMetric,
    past: List<TrendPoint>,
    onRetry: () -> Unit
) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    when (history) {
        is HistoryState.Ready -> {
            val h = history.history
            val summary = past.takeIf { it.isNotEmpty() }?.let { points ->
                val values = points.map { it.value }
                when (metric) {
                    TrendMetric.TEMPERATURE ->
                        "Past 3 days: low ${values.min().roundToInt()}°, high ${values.max().roundToInt()}°"
                    TrendMetric.WIND ->
                        "Past 3 days: average ${"%.1f".format(values.average())} m/s, top ${"%.1f".format(values.max())} m/s"
                    TrendMetric.RAIN ->
                        "Past 3 days: ${"%.1f".format(values.sum())} mm of rain in total"
                }
            }
            Column {
                summary?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Text(
                    "Measured at ${h.stationName}, ${h.distanceKm.roundToInt()} km away",
                    style = style,
                    color = color
                )
            }
        }
        HistoryState.NoStationNearby ->
            Text("No weather station nearby, so only the forecast is shown.", style = style, color = color)
        HistoryState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Couldn't load past measurements.",
                style = style,
                color = color,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRetry) {
                Icon(Icons.Filled.Refresh, contentDescription = "Retry past measurements")
            }
        }
        HistoryState.Loading, HistoryState.Idle -> Unit
    }
}
