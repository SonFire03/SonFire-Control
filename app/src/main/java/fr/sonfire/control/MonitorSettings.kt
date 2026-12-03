package fr.sonfire.control

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

internal object MonitorRules {
    fun networkRate(bytes: Long, bits: Boolean): Double = bytes.coerceAtLeast(0).toDouble() * (if (bits) 8 else 1) / 1_000_000
    fun hot(value: Double?, limit: Int) = value != null && value.isFinite() && value >= limit
    fun low(free: Long?, total: Long?, percent: Int) =
        free != null && total != null && total > 0 && free >= 0 && free <= total && free.toDouble() / total * 100 <= percent
}

@Composable internal fun monitorPreference(key: String, default: Int): Int {
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("display-settings", Context.MODE_PRIVATE)
    var value by remember(prefs, key) { mutableIntStateOf(prefs.getInt(key, default)) }
    DisposableEffect(prefs, key) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            if (key == changed) value = prefs.getInt(key, default)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return value
}

@Composable internal fun networkSpeed(value: Long?): String {
    val bits = monitorPreference("network-bits", 0) == 1
    return if (value == null) stringResource(R.string.compact_unknown)
        else stringResource(if (bits) R.string.settings_mbps else R.string.settings_megabytes,
            decimal(MonitorRules.networkRate(value, bits)))
}

@Composable internal fun MonitorSettingsControls(section: Int = 0) {
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("display-settings", 0)
    val orientation = monitorPreference("orientation", 0)
    val bits = monitorPreference("network-bits", 0)
    val alerts = monitorPreference("alerts", 0)
    val thermal = monitorPreference("alert-temperature", 85)
    val disk = monitorPreference("alert-disk", 10)
    if (section == 0) {
    Text(stringResource(R.string.settings_orientation), style = MaterialTheme.typography.titleMedium)
    SettingChoices(listOf(stringResource(R.string.settings_auto), stringResource(R.string.settings_landscape), stringResource(R.string.settings_portrait)),
        listOf(R.drawable.ic_refresh, R.drawable.ic_pc, R.drawable.ic_compact), orientation) {
        prefs.edit().putInt("orientation", it).apply()
    }
    }
    if (section == 1) {
    Text(stringResource(R.string.settings_network_units))
    SettingChoices(listOf("Mo/s", "Mb/s"), listOf(R.drawable.ic_network, R.drawable.ic_network), bits) {
        prefs.edit().putInt("network-bits", it).apply()
    }
    Text(stringResource(R.string.settings_network_explain), style = MaterialTheme.typography.labelSmall, color = Muted)
    }
    if (section == 2) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(stringResource(R.string.settings_alerts), Modifier.weight(1f))
        Switch(alerts == 1, { prefs.edit().putInt("alerts", if (it) 1 else 0).apply() })
    }
    if (alerts == 1) {
        Surface(color = Amber.copy(alpha = .08f), shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(14.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_thermometer), null, Modifier.size(20.dp), tint = Amber)
            Text(stringResource(R.string.settings_temperature_limit, thermal), style = MaterialTheme.typography.titleMedium)
        }
        Slider(thermal.toFloat(), onValueChange = { prefs.edit().putInt("alert-temperature", it.toInt()).apply() },
            valueRange = 50f..110f, steps = 11, colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber))
        } }
        Surface(color = Blue.copy(alpha = .08f), shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(14.dp)) {
        Text(stringResource(R.string.settings_disk_limit, disk))
        Slider(disk.toFloat(), onValueChange = { prefs.edit().putInt("alert-disk", it.toInt()).apply() },
            valueRange = 5f..30f, steps = 4, colors = SliderDefaults.colors(thumbColor = Blue, activeTrackColor = Blue))
        } }
    }
    Text(stringResource(R.string.settings_alert_explain), style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}

@Composable internal fun MonitorAlertIndicator(state: ControlState) {
    val enabled = monitorPreference("alerts", 0) == 1
    val thermal = monitorPreference("alert-temperature", 85)
    val diskLimit = monitorPreference("alert-disk", 10)
    var show by remember { mutableStateOf(false) }
    val messages = mutableListOf<String>()
    val data = state.snapshot
    if (enabled && state.online && data != null) {
        val array = data.extended.optJSONArray("sensors")
        val temperatures = (0 until (array?.length() ?: 0)).mapNotNull { array?.optJSONObject(it) }
            .filter { it.optString("unit") == "°C" }
        for (sensor in temperatures) if (MonitorRules.hot(sensor.optDouble("value"), thermal))
            messages += stringResource(R.string.settings_hot, sensor.optString("name"), decimal(sensor.optDouble("value")))
        if (MonitorRules.hot(data.gpuTemperature?.toDouble(), thermal))
            messages += stringResource(R.string.settings_hot, stringResource(R.string.graphics_short), data.gpuTemperature.toString())
        if (data.disksStatus == "available") for (disk in data.disks)
            if (MonitorRules.low(disk.free, disk.total, diskLimit))
                messages += stringResource(R.string.settings_low_disk, disk.name, diskLimit)
    }
    if (messages.isNotEmpty()) IconButton(onClick = { show = true }) {
        Icon(painterResource(R.drawable.ic_info), stringResource(R.string.settings_active_alerts, messages.size), tint = Amber)
    }
    if (show) AlertDialog(onDismissRequest = { show = false }, title = { Text(stringResource(R.string.settings_alerts)) },
        text = { Text(messages.joinToString("\n").ifEmpty { stringResource(R.string.settings_no_alert) }) },
        confirmButton = { TextButton({ show = false }) { Text(stringResource(R.string.close)) } })
}

@Composable private fun SettingChoices(labels: List<String>, icons: List<Int>, selected: Int, change: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale < 400
        @Composable fun Choice(index: Int, modifier: Modifier) {
            Surface(selected = selected == index, onClick = { change(index) }, modifier = modifier,
                shape = MaterialTheme.shapes.medium, color = if (selected == index) Violet.copy(alpha = .16f) else Background) {
                Row(Modifier.heightIn(min = 56.dp).padding(10.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(painterResource(icons[index]), null, Modifier.size(20.dp), tint = if (selected == index) Violet else Muted)
                    Text(labels[index], style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (compact) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            labels.indices.forEach { Choice(it, Modifier.fillMaxWidth()) }
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.indices.forEach { Choice(it, Modifier.weight(1f)) }
        }
    }
}
