package fr.sonfire.control

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun LandscapeSensors(thermal: List<JSONObject>, fans: List<JSONObject>, sampledAt: Long?, split: Boolean) {
    var wantFans by rememberSaveable { mutableStateOf(false) }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val fanMode = fans.isNotEmpty() && (wantFans || thermal.isEmpty())
    val rows = (if (fanMode) fans else thermal).filter { it.optDouble("value").isFinite() }
    val selected = rows.firstOrNull { it.optString("name") == selectedName }
        ?: rows.maxByOrNull { it.optDouble("value") }
    if (selected == null) { Notice(stringResource(R.string.sensors_missing)); return }
    val accent = if (fanMode) Blue else Mint
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val selector: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth().background(CardSurface, RoundedCornerShape(16.dp)).padding(3.dp)) {
                listOf(false to thermal, true to fans).forEach { (fan, items) ->
                    val chosen = fanMode == fan
                    Surface(selected = chosen, enabled = items.isNotEmpty(), modifier = Modifier.weight(1f),
                        onClick = { wantFans = fan; selectedName = null },
                        shape = RoundedCornerShape(13.dp), color = if (chosen) accent.copy(alpha = .16f) else Color.Transparent) {
                        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(if (fan) R.string.sensor_fans else R.string.sensor_thermal) + " · " + items.size,
                                color = if (chosen) accent else Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        val detail: @Composable () -> Unit = {
            SensorDetail(selected, sampledAt, accent)
        }
        val list: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                selector()
                rows.groupBy { it.optString("name").substringBefore(" · ") }.forEach { (chip, group) ->
                    Text(chip, Modifier.padding(start = 8.dp, top = 8.dp), color = Muted, style = MaterialTheme.typography.labelLarge)
                    group.forEach { sensor ->
                        val active = sensor === selected
                        val critical = sensor.optDouble("value") >= sensor.optDouble("critical")
                        val tint = if (critical) Amber else accent
                        Surface(onClick = { selectedName = sensor.optString("name") }, shape = RoundedCornerShape(12.dp),
                            color = if (active) CardSurface else Color.Transparent) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(3.dp, 18.dp).background(if (active) tint else Color.Transparent, RoundedCornerShape(2.dp)))
                                if (critical) Icon(painterResource(R.drawable.ic_info), stringResource(R.string.sensor_critical), Modifier.size(16.dp), tint = Amber)
                                Text(sensor.optString("name").substringAfter(" · "), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(sensorReading(sensor), color = tint, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
        if (split) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { detail() }
            Box(Modifier.weight(1.15f)) { list() }
        } else { detail(); list() }
    }
}

private fun sensorReading(sensor: JSONObject) = decimal(sensor.optDouble("value")) + " " + sensor.optString("unit")

@Composable internal fun SensorDetail(sensor: JSONObject, sampledAt: Long?, accent: Color) {
    val name = sensor.optString("name")
    val value = sensor.optDouble("value")
    val threshold = sensor.optDouble("critical")
    val tint = if (value >= threshold) Amber else accent
    val history = remember(name) { mutableStateListOf<Double>() }
    LaunchedEffect(name, sampledAt) {
        if (sampledAt != null) {
            history.add(value)
            if (history.size > 48) history.removeAt(0)
        }
    }
    Surface(color = CardSurface, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tint.copy(alpha = .16f), Color.Transparent)))
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(if (sensor.optString("unit") == "RPM") R.drawable.ic_fan else R.drawable.ic_thermometer),
                    null, Modifier.size(18.dp), tint = tint)
                Text(name, style = MaterialTheme.typography.titleSmall)
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 108.dp), contentAlignment = Alignment.Center) {
                if (threshold.isFinite() && threshold > 0) Canvas(Modifier.size(120.dp, 108.dp)) {
                    val diameter = size.minDimension * .94f
                    val origin = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val bounds = androidx.compose.ui.geometry.Size(diameter, diameter)
                    val stroke = Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawArc(tint.copy(alpha = .13f), 140f, 260f, false, origin, bounds, style = stroke)
                    val sweep = 260f * (value / threshold).coerceIn(0.0, 1.0).toFloat()
                    if (sweep > 0f) drawArc(tint, 140f, sweep, false, origin, bounds, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(decimal(value), color = tint, style = MaterialTheme.typography.headlineLarge)
                    Text(sensor.optString("unit"), color = Muted, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (threshold.isFinite()) {
                Text(stringResource(R.string.sensor_limit, decimal(threshold), sensor.optString("unit")),
                    Modifier.align(Alignment.CenterHorizontally), color = Muted, style = MaterialTheme.typography.labelSmall)
                if (value >= threshold) Text(stringResource(R.string.sensor_critical), color = Amber)
            }
            HorizontalDivider(color = tint.copy(alpha = .18f))
            if (history.size < 2) Text(stringResource(R.string.sampling), color = Muted, style = MaterialTheme.typography.labelSmall)
            else {
                val low = history.min()
                val high = history.max()
                Canvas(Modifier.fillMaxWidth().height(54.dp)) {
                    for (i in 1..3) {
                        val y = size.height * i / 4
                        drawLine(tint.copy(alpha = .12f), Offset(0f, y), Offset(size.width, y))
                    }
                    val path = Path()
                    history.forEachIndexed { i, v ->
                        val x = size.width * i / history.lastIndex
                        val norm = if (high == low) .5 else (v - low) / (high - low)
                        val y = size.height * (.9 - .8 * norm).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    val area = Path().apply {
                        addPath(path)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(tint.copy(alpha = .26f), Color.Transparent)))
                    drawPath(path, tint, style = Stroke(2.dp.toPx()))
                }
                Text(stringResource(R.string.sensor_range, decimal(low), decimal(high), sensor.optString("unit")),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
    }
}
