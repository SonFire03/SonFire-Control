package fr.sonfire.control

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable internal fun ProcessFilters(data: Snapshot, query: String, change: (String) -> Unit, sort: ProcessSort, select: (ProcessSort) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!data.processesAvailable) Notice(stringResource(R.string.process_unavailable))
        ProcessSearch(query, change, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = sort == ProcessSort.CPU, onClick = { select(ProcessSort.CPU) }, label = { Text(stringResource(R.string.processor_short)) })
            FilterChip(selected = sort == ProcessSort.MEMORY, onClick = { select(ProcessSort.MEMORY) }, label = { Text(stringResource(R.string.memory_short)) })
            Spacer(Modifier.weight(1f))
            InfoButton(stringResource(R.string.process_details), stringResource(R.string.process_note))
        }
        data.processTotal?.let { Text(stringResource(R.string.process_summary, ProcessList.select(data.processes, query, sort).size, it), color = Muted, style = MaterialTheme.typography.labelSmall) }
    }
}
@Composable internal fun ProcessCard(process: PcProcess, enabled: Boolean, close: () -> Unit) {
    val metrics = stringResource(R.string.process_cpu, process.cpu?.let { decimal(it) + " %" } ?: stringResource(R.string.compact_unknown)) + ", " + stringResource(R.string.process_ram, bytes(process.rss))
    Surface(color = CardSurface, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .04f))) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).clearAndSetSemantics { }.background(Violet.copy(alpha = .10f), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                Text(process.name.take(1).uppercase(), color = Violet, style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(process.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.process_pid, process.pid), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Column(Modifier.semantics(mergeDescendants = true) { contentDescription = metrics }, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(process.cpu?.let { decimal(it) + "%" } ?: stringResource(R.string.compact_unknown), color = Violet, style = MaterialTheme.typography.labelLarge)
                Text(bytes(process.rss), color = Mint, style = MaterialTheme.typography.labelSmall)
            }
            ProcessAction(process, enabled, close)
        }
    }
}

@Composable internal fun MediaConsole(data: Snapshot, enabled: Boolean, online: Boolean, busy: Boolean, model: ControlModel) {
    val media = data.media
    Panel(Violet) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BadgeIcon(R.drawable.ic_play, Violet, 40)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.console_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.console_pc_audio), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (media.players.isEmpty()) Notice(stringResource(when (media.status) {
            "not_installed" -> R.string.media_missing; "no_player" -> R.string.media_no_player; else -> R.string.media_unavailable
        }), Violet)
        else {
            var expanded by remember { mutableStateOf(false) }
            Box(Modifier.fillMaxWidth()) {
                OutlinedButton(enabled = enabled, onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Icon(painterResource(R.drawable.ic_pc), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(media.selected?.substringBefore(".instance")?.replaceFirstChar { it.uppercaseChar() } ?: stringResource(R.string.media_select),
                        Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Icon(painterResource(R.drawable.ic_chevron), stringResource(R.string.ui_change_player), Modifier.size(18.dp))
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    media.players.forEach { player -> DropdownMenuItem(enabled = enabled, text = { Text(player) }, onClick = { expanded = false; model.selectPlayer(player) }) }
                }
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(media.title ?: stringResource(R.string.console_untitled), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                media.artist?.takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Pill(stringResource(if (!online) R.string.ui_offline else when (media.playback) {
                    "Playing" -> R.string.media_play; "Paused" -> R.string.media_pause; "Stopped" -> R.string.media_stopped; else -> R.string.unavailable
                }), if (online && media.playback == "Playing") Mint else Muted, online && media.playback == "Playing")
            }
            val player = media.selected
            val active = enabled && player != null && media.status == "available"
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(enabled = active, onClick = { player?.let { model.media(it, "previous") } }, modifier = Modifier.size(52.dp)) {
                    Icon(painterResource(R.drawable.ic_previous), stringResource(R.string.media_previous), Modifier.size(24.dp))
                }
                FilledIconButton(enabled = active, onClick = { player?.let { model.media(it, "play_pause") } }, modifier = Modifier.size(72.dp)) {
                    Icon(painterResource(if (media.playback == "Playing") R.drawable.ic_pause else R.drawable.ic_play), stringResource(if (media.playback == "Playing") R.string.media_pause else R.string.media_play), Modifier.size(30.dp))
                }
                FilledTonalIconButton(enabled = active, onClick = { player?.let { model.media(it, "next") } }, modifier = Modifier.size(52.dp)) {
                    Icon(painterResource(R.drawable.ic_next), stringResource(R.string.media_next), Modifier.size(24.dp))
                }
            }
        }
        HorizontalDivider(color = Violet.copy(alpha = .12f))
        MasterVolume(data, enabled, model)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Violet)
    }
}
@Composable internal fun AudioStreamCard(stream: AudioStream, enabled: Boolean, model: ControlModel) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BadgeIcon(R.drawable.ic_speaker, Mint, 34)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stream.name, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ui_audio_stream, stream.id), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            stream.volume?.let { Pill(stringResource(R.string.percent, it), Mint) }
        }
        if (stream.volume == null) Text(stringResource(R.string.unavailable), color = Muted)
        else {
            var dragging by remember(stream.key) { mutableStateOf(false) }
            var volume by remember(stream.key) { mutableFloatStateOf(stream.volume.coerceIn(0, 100).toFloat()) }
            LaunchedEffect(stream.volume, dragging) { if (!dragging) volume = stream.volume.coerceIn(0, 100).toFloat() }
            val description = stringResource(R.string.stream_volume, stream.name)
            Slider(value = volume, valueRange = 0f..100f, enabled = enabled,
                onValueChange = { dragging = true; volume = it }, onValueChangeFinished = { dragging = false; model.streamVolume(stream, volume.roundToInt()) },
                colors = SliderDefaults.colors(thumbColor = Mint, activeTrackColor = Mint), modifier = Modifier.fillMaxWidth().semantics { contentDescription = description })
        }
    }
}
@Composable private fun MasterVolume(data: Snapshot, enabled: Boolean, model: ControlModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(R.drawable.ic_speaker), null, Modifier.size(18.dp), tint = Blue)
            Text(stringResource(R.string.ui_master_volume), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            data.volume?.let { Text(stringResource(R.string.percent, it), color = Blue, style = MaterialTheme.typography.titleLarge) }
        }
        if (data.volume == null || data.muted == null) Text(stringResource(R.string.volume_unavailable), color = Muted)
        else {
            var dragging by remember { mutableStateOf(false) }
            var volume by remember { mutableFloatStateOf(data.volume.coerceIn(0, 100).toFloat()) }
            LaunchedEffect(data.volume, dragging) { if (!dragging) volume = data.volume.coerceIn(0, 100).toFloat() }
            val description = stringResource(R.string.volume)
            Slider(value = volume, onValueChange = { dragging = true; volume = it },
                onValueChangeFinished = { dragging = false; model.volume(volume.roundToInt()) }, valueRange = 0f..100f, enabled = enabled,
                colors = SliderDefaults.colors(thumbColor = Blue, activeTrackColor = Blue), modifier = Modifier.fillMaxWidth().semantics { contentDescription = description })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.percent, 0), color = Muted, style = MaterialTheme.typography.labelSmall)
                Text(if (dragging) stringResource(R.string.volume_level, volume.roundToInt()) else stringResource(R.string.console_pc_volume), color = Muted, style = MaterialTheme.typography.labelSmall)
                Text(stringResource(R.string.percent, 100), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            if (data.volume > 100) Text(stringResource(R.string.console_amplified), color = Amber, style = MaterialTheme.typography.bodySmall)
            FilledTonalButton(enabled = enabled, onClick = model::mute, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Icon(painterResource(if (data.muted) R.drawable.ic_speaker else R.drawable.ic_deck_mute), null, Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(if (data.muted) R.string.unmute else R.string.mute))
            }
        }
    }
}
@Composable internal fun ShortcutCard(app: Shortcut, enabled: Boolean, launch: () -> Unit) {
    val label = stringResource(R.string.ui_launch_app, app.label)
    Card(onClick = launch, enabled = enabled, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        colors = CardDefaults.cardColors(containerColor = CardSurface), border = androidx.compose.foundation.BorderStroke(1.dp, Violet.copy(alpha = .15f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BadgeIcon(when (app.id) { "browser" -> R.drawable.ic_browser; "files" -> R.drawable.ic_folder; else -> R.drawable.ic_commands }, Violet, 38)
            Text(app.label, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_open_on_pc), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Landscape console: the same player and volume commands, without portrait-sized decoration. */
@Composable internal fun LandscapeMediaConsole(data: Snapshot, enabled: Boolean, online: Boolean, model: ControlModel) {
    val media = data.media
    var expanded by remember { mutableStateOf(false) }
    val player = media.selected
    val active = enabled && player != null && media.status == "available"
    Panel(Violet) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                TextButton(enabled = enabled && media.players.isNotEmpty(), onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Icon(painterResource(R.drawable.ic_pc), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(player?.substringBefore(".instance")?.replaceFirstChar { it.uppercaseChar() } ?: stringResource(R.string.media_select), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(painterResource(R.drawable.ic_chevron), stringResource(R.string.ui_change_player), Modifier.size(18.dp))
                }
                DropdownMenu(expanded, { expanded = false }) {
                    media.players.forEach { source -> DropdownMenuItem(text = { Text(source) }, enabled = enabled, onClick = { expanded = false; model.selectPlayer(source) }) }
                }
            }
            Pill(stringResource(if (!online) R.string.ui_offline else when (media.playback) { "Playing" -> R.string.media_play; "Paused" -> R.string.media_pause; "Stopped" -> R.string.media_stopped; else -> R.string.unavailable }), if (online && media.playback == "Playing") Mint else Muted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(media.title ?: stringResource(if (media.players.isEmpty()) R.string.media_no_player else R.string.console_untitled), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            media.artist?.takeIf { it.isNotBlank() }?.let { Text(it, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(enabled = active, onClick = { player?.let { model.media(it, "previous") } }, modifier = Modifier.size(48.dp)) { Icon(painterResource(R.drawable.ic_previous), stringResource(R.string.media_previous), Modifier.size(22.dp)) }
            FilledIconButton(enabled = active, onClick = { player?.let { model.media(it, "play_pause") } }, modifier = Modifier.size(48.dp)) { Icon(painterResource(if (media.playback == "Playing") R.drawable.ic_pause else R.drawable.ic_play), stringResource(if (media.playback == "Playing") R.string.media_pause else R.string.media_play), Modifier.size(24.dp)) }
            FilledTonalIconButton(enabled = active, onClick = { player?.let { model.media(it, "next") } }, modifier = Modifier.size(48.dp)) { Icon(painterResource(R.drawable.ic_next), stringResource(R.string.media_next), Modifier.size(22.dp)) }
        }
        HorizontalDivider(color = Violet.copy(alpha = .12f))
        if (data.volume != null && data.muted != null) {
            var dragging by remember { mutableStateOf(false) }
            var volume by remember { mutableFloatStateOf(data.volume.coerceIn(0,100).toFloat()) }
            LaunchedEffect(data.volume, dragging) { if (!dragging) volume = data.volume.coerceIn(0,100).toFloat() }
            val volumeDescription = stringResource(R.string.volume)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(enabled = enabled, onClick = model::mute, modifier = Modifier.size(48.dp)) { Icon(painterResource(if (data.muted) R.drawable.ic_deck_mute else R.drawable.ic_speaker), stringResource(if (data.muted) R.string.unmute else R.string.mute), Modifier.size(20.dp)) }
                Slider(value = volume, onValueChange = { dragging = true; volume = it }, onValueChangeFinished = { dragging = false; model.volume(volume.roundToInt()) }, valueRange = 0f..100f, enabled = enabled,
                    modifier = Modifier.weight(1f).semantics { contentDescription = volumeDescription }, colors = SliderDefaults.colors(thumbColor = Blue, activeTrackColor = Blue))
                Text(stringResource(R.string.percent, if (dragging) volume.roundToInt() else data.volume), color = Blue, style = MaterialTheme.typography.labelLarge)
            }
            if (data.volume > 100) Text(stringResource(R.string.console_amplified), color = Amber, style = MaterialTheme.typography.labelSmall)
        } else Text(stringResource(R.string.volume_unavailable), color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun ProcessSearch(query: String, change: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(value = query, onValueChange = change, modifier = modifier, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium, leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(19.dp), tint = Muted) },
            placeholder = { Text(stringResource(R.string.process_search), style = MaterialTheme.typography.bodySmall) },
            shape = RoundedCornerShape(18.dp), trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { change("") }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.process_clear_search), Modifier.size(18.dp)) }
            })
}

@Composable private fun ProcessAction(process: PcProcess, enabled: Boolean, close: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
                if (process.canClose) {
                    IconButton(enabled = enabled, onClick = { menu = true }) {
                        Icon(painterResource(R.drawable.ic_more), stringResource(R.string.ui_process_actions, process.name), Modifier.size(18.dp), tint = Muted)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(enabled = enabled, text = { Text(stringResource(R.string.process_end), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; close() })
                    }
                } else Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_shield), stringResource(R.string.process_protected), Modifier.size(16.dp), tint = Muted.copy(alpha = .6f)) }
            }
}

@Composable internal fun ProcessToolbar(query: String, change: (String) -> Unit, sort: ProcessSort, select: (ProcessSort) -> Unit,
    shown: Int, total: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProcessSearch(query, change, Modifier.weight(1f))
            FilterChip(selected = sort == ProcessSort.CPU, onClick = { select(ProcessSort.CPU) },
                label = { Text(stringResource(R.string.processor_short)) })
            FilterChip(selected = sort == ProcessSort.MEMORY, onClick = { select(ProcessSort.MEMORY) },
                label = { Text(stringResource(R.string.memory_short)) })
            InfoButton(stringResource(R.string.process_details), stringResource(R.string.process_note))
        }
        total?.let { Text(stringResource(R.string.process_summary, shown, it), style = MaterialTheme.typography.labelSmall, color = Muted) }
    }
}

@Composable internal fun ProcessMonitorRow(process: PcProcess, sort: ProcessSort, totalRam: Long, online: Boolean, enabled: Boolean, close: () -> Unit) {
    val tint = if (sort == ProcessSort.CPU) Violet else Mint
    Surface(shape = RoundedCornerShape(14.dp), color = CardSurface) {
        Row(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.horizontalGradient(
            listOf(tint.copy(alpha = .09f), Color.Transparent))).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1.5f)) {
                Text(process.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.process_pid, process.pid), style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            val cpu = process.cpu.takeIf { online }
            ProcessMeter(stringResource(R.string.processor_short), cpu?.let { decimal(it) + " %" },
                cpu?.let { (it / 100).toFloat() }, Violet, Modifier.weight(1f))
            ProcessMeter(stringResource(R.string.memory_short), if (online) bytes(process.rss) else null,
                if (online && totalRam > 0) process.rss.toFloat() / totalRam else null, Mint, Modifier.weight(1f))
            ProcessAction(process, enabled, close)
        }
    }
}

@Composable private fun ProcessMeter(label: String, value: String?, fraction: Float?, tint: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Muted)
        Text(value ?: stringResource(R.string.compact_unknown), style = MaterialTheme.typography.labelLarge, color = tint)
        if (fraction != null) Bar(fraction, tint)
    }
}
