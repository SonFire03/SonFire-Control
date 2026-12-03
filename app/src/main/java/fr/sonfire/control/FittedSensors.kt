package fr.sonfire.control

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONObject

@Composable internal fun FittedSensors(state: ControlState, model: ControlModel, modifier: Modifier) {
    val data = state.snapshot
    val array = data?.extended?.optJSONArray("sensors")
    val sensors = (0 until (array?.length() ?: 0)).mapNotNull { array?.optJSONObject(it) }
        .filter { it.optString("unit") in setOf("°C", "RPM") && it.optDouble("value").isFinite() }
        .sortedWith(compareBy<JSONObject> { it.optString("unit") == "RPM" }.thenBy { it.optString("name") })
    var pageCount by remember { mutableIntStateOf(1) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LandscapeHeading(state, R.string.sensors_title, R.drawable.ic_thermometer, Mint, model::keepAwake, model::disconnect)
        if (!state.online || sensors.isEmpty()) {
            Notice(stringResource(if (!state.online) R.string.ui_offline else R.string.sensors_missing))
        } else {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                val columns = (maxWidth.value / (170 * scale)).toInt().coerceIn(1, 4)
                val rows = (maxHeight.value / (70 * scale)).toInt().coerceAtLeast(1)
                val capacity = columns * rows
                val pages = (sensors.size + capacity - 1) / capacity
                val current = page.coerceIn(0, pages - 1)
                val visible = sensors.drop(current * capacity).take(capacity)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    visible.chunked(columns).forEach { group ->
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.forEach { sensor ->
                                SensorTile(sensor, Modifier.weight(1f).fillMaxHeight()) { selectedName = sensor.optString("name") }
                            }
                            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                SideEffect { pageCount = pages; if (page != current) page = current }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sensor_count_temperatures, sensors.count { it.optString("unit") == "°C" }) +
                    " · " + stringResource(R.string.sensor_count_fans, sensors.count { it.optString("unit") == "RPM" }),
                    Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Muted)
                InfoButton(stringResource(R.string.sensors_title), stringResource(R.string.sensor_grid_help))
                if (pageCount > 1) {
                    IconButton(enabled = page > 0, onClick = { page-- }) {
                        Icon(painterResource(R.drawable.ic_previous), stringResource(R.string.sensor_previous_page))
                    }
                    Text(stringResource(R.string.sensor_page, page + 1, pageCount), style = MaterialTheme.typography.labelLarge)
                    IconButton(enabled = page < pageCount - 1, onClick = { page++ }) {
                        Icon(painterResource(R.drawable.ic_next), stringResource(R.string.sensor_next_page))
                    }
                }
            }
        }
    }
    val selected = sensors.firstOrNull { it.optString("name") == selectedName }
    if (selected != null && state.online) AlertDialog(onDismissRequest = { selectedName = null },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            SensorDetail(selected, data?.sampledAt, if (selected.optString("unit") == "RPM") Blue else Mint)
        } }, confirmButton = { TextButton({ selectedName = null }) { Text(stringResource(R.string.close)) } })
}

@Composable private fun SensorTile(sensor: JSONObject, modifier: Modifier, open: () -> Unit) {
    val name = sensor.optString("name")
    val fan = sensor.optString("unit") == "RPM"
    val value = sensor.optDouble("value")
    val critical = sensor.optDouble("critical")
    val warning = value >= critical
    val tint = if (warning) Amber else if (fan) Blue else Mint
    Surface(onClick = open, modifier = modifier, color = CardSurface, shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, tint.copy(alpha = if (warning) .55f else .14f))) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(painterResource(if (fan) R.drawable.ic_fan else R.drawable.ic_thermometer), null, Modifier.size(15.dp), tint = tint)
                Text(name.substringBefore(" · "), style = MaterialTheme.typography.labelSmall, color = Muted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(decimal(value), style = MaterialTheme.typography.titleMedium, color = tint)
                Text(sensor.optString("unit"), style = MaterialTheme.typography.labelSmall, color = Muted)
                if (warning) Icon(painterResource(R.drawable.ic_info), stringResource(R.string.sensor_critical), Modifier.size(16.dp), tint = Amber)
            }
            Text(name.substringAfter(" · "), style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
