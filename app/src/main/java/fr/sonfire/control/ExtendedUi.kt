package fr.sonfire.control

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.json.JSONObject

private fun Snapshot.rows(key: String): List<JSONObject> {
    val array = extended.optJSONArray(key) ?: return emptyList()
    return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
}

@Composable internal fun NetworkSummary(data: Snapshot, online: Boolean, compact: Boolean = false) {
    val networks = data.rows("network")
    var expanded by remember { mutableStateOf(false) }
    Surface(color = CardSurface, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_network), null, Modifier.size(18.dp), tint = Blue)
                val primary = networks.firstOrNull { it.optString("name") == "wlo1" } ?: networks.firstOrNull()
                Column(Modifier.weight(1f)) {
                    Text(if (compact) primary?.optString("name") ?: stringResource(R.string.network_title) else stringResource(R.string.network_title), style = MaterialTheme.typography.labelLarge)
                    if (!compact && online && primary != null) Text(primary.optString("name"), color = Muted, style = MaterialTheme.typography.labelSmall)
                }
                if (online && primary != null) {
                    NetworkRate(primary, "download", R.string.network_download)
                    NetworkRate(primary, "upload", R.string.network_upload)
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(painterResource(if (expanded) R.drawable.ic_close else R.drawable.ic_more),
                            stringResource(if (expanded) R.string.network_collapse else R.string.view_all), tint = Blue)
                    }
                } else Text(stringResource(R.string.unavailable), color = Muted)
            }
            if (expanded && online) networks.forEach { network ->
                HorizontalDivider()
                Text(network.optString("name"), color = Blue)
                NetworkTrend(network, data.sampledAt)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    NetworkRate(network, "download", R.string.network_download)
                    NetworkRate(network, "upload", R.string.network_upload)
                }
                Text(stringResource(R.string.network_totals, bytes(network.optLong("received")), bytes(network.optLong("sent"))),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
    }
}

@Composable private fun NetworkRate(network: JSONObject, field: String, label: Int) {
    Column {
        Text(stringResource(label), color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(networkSpeed(if (network.isNull(field)) null else network.optLong(field)), color = if (field == "download") Blue else Mint,
            style = MaterialTheme.typography.labelLarge)
    }
}

@Composable internal fun SensorReadings(data: Snapshot, online: Boolean, landscape: Boolean) {
    val sensors = data.rows("sensors")
    if (!online || sensors.isEmpty()) {
        Notice(stringResource(if (online) R.string.sensors_missing else R.string.ui_offline))
        return
    }
    val thermal = sensors.filter { it.optString("unit") == "°C" }
    val fans = sensors.filter { it.optString("unit") == "RPM" }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (landscape) {
            LandscapeSensors(thermal, fans, data.sampledAt, maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale >= 470)
            return@BoxWithConstraints
        }
        val wide = maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale >= 500
        if (wide && fans.isNotEmpty() && thermal.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1.2f)) { SensorGroup(thermal, false) }
                Column(Modifier.weight(1f)) { SensorGroup(fans, true) }
            }
        } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (thermal.isNotEmpty()) SensorGroup(thermal, false)
            if (fans.isNotEmpty()) SensorGroup(fans, true)
        }
    }
}

@Composable private fun SensorGroup(readings: List<JSONObject>, fans: Boolean) {
    val accent = if (fans) Blue else Mint
    Panel(accent) {
        SectionTitle(stringResource(if (fans) R.string.sensor_fans else R.string.sensor_thermal),
            if (fans) R.drawable.ic_fan else R.drawable.ic_thermometer)
        readings.groupBy { it.optString("name").substringBefore(" · ") }.forEach { (chip, group) ->
            HorizontalDivider(color = accent.copy(alpha = .18f))
            Text(chip, style = MaterialTheme.typography.labelLarge, color = accent)
            group.forEach { sensor ->
                val value = sensor.optDouble("value")
                val critical = value >= sensor.optDouble("critical")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(sensor.optString("name").substringAfter(" · "), style = MaterialTheme.typography.bodyMedium)
                        if (critical) Text(stringResource(R.string.sensor_critical), color = Amber, style = MaterialTheme.typography.labelSmall)
                    }
                    Text(decimal(value) + " " + sensor.optString("unit"),
                        style = MaterialTheme.typography.titleMedium, color = if (critical) Amber else accent)
                }
            }
        }
    }
}

@Composable internal fun AudioOutputsAndSystem(data: Snapshot, ready: Boolean, model: ControlModel) {
    var pending by remember { mutableStateOf<String?>(null) }
    val operations = listOf("lock" to R.string.pc_lock, "suspend" to R.string.pc_suspend, "poweroff" to R.string.pc_poweroff)
    Panel(Amber) {
        Text(stringResource(R.string.pc_system), style = MaterialTheme.typography.titleMedium)
        @Composable fun Command(operation: String, label: Int, modifier: Modifier) {
            val accent = when (operation) { "poweroff" -> MaterialTheme.colorScheme.error; "suspend" -> Amber; else -> Blue }
            val icon = when (operation) { "poweroff" -> R.drawable.ic_power; "suspend" -> R.drawable.ic_sleep; else -> R.drawable.ic_lock }
            Surface(onClick = { pending = operation }, enabled = ready, modifier = modifier, shape = MaterialTheme.shapes.medium,
                color = accent.copy(alpha = .10f), contentColor = if (ready) accent else Muted) {
                Row(Modifier.heightIn(min = 52.dp).padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(painterResource(icon), null, Modifier.size(20.dp))
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        BoxWithConstraints {
            if (maxWidth >= 520.dp) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                operations.forEach { (op, label) -> Command(op, label, Modifier.weight(1f)) }
            } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                operations.forEach { (op, label) -> Command(op, label, Modifier.fillMaxWidth()) }
            }
        }
    }
    Panel(Blue) {
        Text(stringResource(R.string.audio_outputs), style = MaterialTheme.typography.titleMedium)
        val outputs = data.rows("outputs")
        if (outputs.isEmpty()) Text(stringResource(R.string.unavailable), color = Muted)
        outputs.forEach { output ->
            val selected = output.optBoolean("selected")
            Surface(shape = MaterialTheme.shapes.medium, color = if (selected && ready) Blue.copy(alpha = .14f) else CardSurface) {
                Row(Modifier.fillMaxWidth().selectable(selected, enabled = ready, role = Role.RadioButton,
                    onClick = { if (!selected) model.audioOutput(output.getString("id")) }).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(painterResource(R.drawable.ic_speaker), null, tint = if (ready && selected) Blue else Muted)
                    Text(output.optString("name"), Modifier.weight(1f))
                    RadioButton(selected, onClick = null, enabled = ready)
                }
            }
        }
    }
    pending?.let { operation ->
        AlertDialog(onDismissRequest = { pending = null },
            title = { Text(stringResource(operations.first { it.first == operation }.second)) },
            text = { Text(stringResource(when (operation) { "poweroff" -> R.string.poweroff_note; "suspend" -> R.string.sleep_note; else -> R.string.lock_note })) },
            confirmButton = { TextButton(enabled = ready, onClick = { pending = null; model.systemCommand(operation) }) { Text(stringResource(operations.first { it.first == operation }.second)) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel)) } })
    }
}


@Composable private fun NetworkTrend(network: JSONObject, sampledAt: Long?) {
    val history = remember(network.optString("name")) { mutableStateListOf<Pair<Float, Float>>() }
    LaunchedEffect(sampledAt) {
        if (!network.isNull("download") && !network.isNull("upload")) {
            history.add(network.optLong("download").toFloat() to network.optLong("upload").toFloat())
            if (history.size > 40) history.removeAt(0)
        }
    }
    if (history.size >= 2) Canvas(Modifier.fillMaxWidth().height(44.dp)) {
        val peak = history.maxOf { maxOf(it.first, it.second) }.coerceAtLeast(1f)
        for (series in 0..1) {
            val path = Path()
            history.forEachIndexed { index, pair ->
                val value = if (series == 0) pair.first else pair.second
                val x = size.width * index / history.lastIndex
                val y = 2.dp.toPx() + (size.height - 4.dp.toPx()) * (1 - value / peak)
                if (index == 0) path.moveTo(x,y) else path.lineTo(x,y)
            }
            drawPath(path, if (series == 0) Blue else Mint, style = Stroke(2.dp.toPx()))
        }
    }
}
