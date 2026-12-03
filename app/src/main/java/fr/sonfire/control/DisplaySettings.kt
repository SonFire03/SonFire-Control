package fr.sonfire.control

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

internal val LocalControlModel = staticCompositionLocalOf<ControlModel> { error("ControlModel absent") }

@Composable internal fun SettingsMenuEntry(closeMenu: () -> Unit) {
    var opened by remember { mutableStateOf(false) }
    DropdownMenuItem(text = { Text(stringResource(R.string.settings_title)) }, onClick = { opened = true })
    if (opened) SettingsDialog { opened = false; closeMenu() }
}

@Composable private fun SettingsDialog(close: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("display-settings", Context.MODE_PRIVATE) }
    val model = LocalControlModel.current
    val state by model.state.collectAsState()
    var interval by remember { mutableIntStateOf(prefs.getInt("interval", 2)) }
    var brightness by remember { mutableIntStateOf(prefs.getInt("brightness", -1)) }
    var immersive by remember { mutableStateOf(prefs.getBoolean("immersive", true)) }
    var animations by remember { mutableStateOf(prefs.getBoolean("animations", true)) }
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val labels = listOf(R.string.settings_display_tab, R.string.settings_connection_tab, R.string.settings_alerts, R.string.settings_credits)
    androidx.compose.ui.window.Dialog(onDismissRequest = close,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.94f).fillMaxHeight(.92f).widthIn(max = 960.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp), color = Background,
            border = androidx.compose.foundation.BorderStroke(1.dp, Violet.copy(alpha = .2f))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    BadgeIcon(R.drawable.ic_commands, Violet, 38)
                    Text(stringResource(R.string.settings_title), Modifier.weight(1f).padding(start = 12.dp),
                        style = MaterialTheme.typography.headlineSmall)
                    TextButton(close) { Text(stringResource(R.string.close)) }
                }
                HorizontalDivider(color = Violet.copy(alpha = .12f))
                BoxWithConstraints(Modifier.weight(1f)) {
                    val wide = maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale > 560
                    val navigation: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            labels.forEachIndexed { index, label ->
                                Surface(onClick = { section = index }, color = if (section == index) Violet.copy(alpha = .15f) else androidx.compose.ui.graphics.Color.Transparent,
                                    shape = MaterialTheme.shapes.medium) {
                                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(10.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(androidx.compose.ui.res.painterResource(listOf(R.drawable.ic_pc, R.drawable.ic_network, R.drawable.ic_thermometer, R.drawable.ic_info)[index]), null,
                                            Modifier.size(18.dp), tint = if (section == index) Violet else Muted)
                                        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                    val body: @Composable () -> Unit = {
                        key(section) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Panel(if (section == 2) Amber else Violet) {
                                    Text(stringResource(labels[section]), style = MaterialTheme.typography.titleLarge)
                                    when (section) {
                                        0 -> {
                                            LanguageChoice()
                                            HorizontalDivider()
                                            MonitorSettingsControls(0)
                                            HorizontalDivider()
                                            Text(stringResource(R.string.settings_brightness))
                                            SettingsToggle(R.string.settings_system_brightness, brightness < 0) {
                                                brightness = if (it) -1 else 60; prefs.edit().putInt("brightness", brightness).apply()
                                            }
                                            if (brightness >= 0) {
                                                Text("$brightness %", color = Violet)
                                                Slider(brightness.toFloat(), onValueChange = { brightness = it.toInt(); prefs.edit().putInt("brightness", brightness).apply() }, valueRange = 10f..100f)
                                            }
                                            SettingsToggle(R.string.settings_bars, immersive) { immersive = it; prefs.edit().putBoolean("immersive", it).apply() }
                                            SettingsToggle(R.string.settings_animations, animations) { animations = it; prefs.edit().putBoolean("animations", it).apply() }
                                            SettingsToggle(R.string.compact_awake, state.keepAwake, model::keepAwake)
                                        }
                                        1 -> {
                                            Text(stringResource(R.string.settings_refresh))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                for (seconds in listOf(1,2,5)) FilterChip(interval == seconds,
                                                    onClick = { interval = seconds; prefs.edit().putInt("interval", seconds).apply() },
                                                    label = { Text(stringResource(R.string.settings_seconds, seconds)) })
                                            }
                                            MonitorSettingsControls(1)
                                            HorizontalDivider()
                                            Pill(stringResource(if (state.online) R.string.usb_badge else R.string.ui_offline), if (state.online) Mint else Amber, true)
                                            state.snapshot?.sampledAt?.let { Text(stringResource(R.string.settings_last, date(it))) }
                                            Text(stringResource(R.string.settings_agent_version), color = Muted, style = MaterialTheme.typography.bodySmall)
                                            OutlinedButton(enabled = state.paired, onClick = model::reconnect) { Text(stringResource(R.string.settings_reconnect)) }
                                        }
                                        2 -> MonitorSettingsControls(2)
                                        else -> {
                                            Text(stringResource(R.string.settings_version, context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()), color = Mint)
                                            Text(remember { context.assets.open("control-notices.txt").bufferedReader().use { it.readText() } },
                                                style = MaterialTheme.typography.bodySmall, color = Muted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (wide) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.width(180.dp).verticalScroll(rememberScrollState())) { navigation() }
                        Box(Modifier.weight(1f)) { body() }
                    } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        var expanded by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(labels[section]) + " ▾") }
                            DropdownMenu(expanded, { expanded = false }) {
                                labels.forEachIndexed { index, label -> DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { section = index; expanded = false }) }
                            }
                        }
                        Box(Modifier.weight(1f)) { body() }
                    }
                }
            }
        }
    }
}

@Composable internal fun motionDuration(): Int {
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("display-settings", 0)
    var enabled by remember { mutableStateOf(prefs.getBoolean("animations", true)) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "animations") enabled = prefs.getBoolean("animations", true)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return if (enabled) 240 else 0
}

@Composable private fun SettingsToggle(label: Int, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked, change)
    }
}
