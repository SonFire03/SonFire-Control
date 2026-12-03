package fr.sonfire.control

import androidx.compose.ui.Alignment
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable internal fun OverviewExtras(state: ControlState, processes: () -> Unit, compact: Boolean = false) {
    val order = listOf("process", "curves")
    var memory by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!compact) Text(stringResource(R.string.overview_activity), style = MaterialTheme.typography.titleMedium)
        @Composable fun Block(key: String) { when (key) {
            "process" -> {
                val data = state.snapshot
                val selected = data?.processes?.let { ProcessList.select(it, "", if (memory) ProcessSort.MEMORY else ProcessSort.CPU).firstOrNull() }
                Surface(onClick = processes, modifier = if (compact) Modifier.fillMaxHeight() else Modifier, color = CardSurface, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(if (compact) 12.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(painterResource(R.drawable.ic_processes), null, Modifier.size(17.dp), tint = Mint)
                            Text(stringResource(R.string.overview_top), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 2)
                            TextButton({ memory = !memory }) { Text(if (memory) "RAM" else "CPU") }
                        }
                        if (!state.online || data?.processesAvailable != true || selected == null)
                            Text(stringResource(R.string.unavailable), color = Muted)
                        else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(selected.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(if (memory) bytes(selected.rss) else selected.cpu?.let { decimal(it) + " %" } ?: stringResource(R.string.unavailable), color = Mint)
                            }
                            val fraction = if (memory) data.ramTotal.takeIf { it > 0 }?.let { selected.rss.toFloat() / it }
                                else selected.cpu?.let { (it / 100).toFloat() }
                            fraction?.let { Bar(it, Mint) }
                        }
                    }
                }
            }
            "curves" -> Panel(Violet, compactContent = compact) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(R.drawable.ic_overview), null, Modifier.size(17.dp), tint = Violet)
                    Text(stringResource(R.string.overview_curves), style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium)
                }
                val latest = state.samples.lastOrNull()
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("CPU " + (latest?.cpu?.let { "$it %" } ?: "—"), color = Violet, style = MaterialTheme.typography.labelSmall)
                    Text("GPU " + (latest?.gpu?.let { "$it %" } ?: "—"), color = Blue, style = MaterialTheme.typography.labelSmall)
                    Text("GPU " + (latest?.temperature?.let { "$it °C" } ?: "—"), color = Mint, style = MaterialTheme.typography.labelSmall)
                }
                val samples = state.samples
                if (!state.online || samples.size < 2) Text(stringResource(if (state.online) R.string.sampling else R.string.ui_offline))
                else Canvas(Modifier.fillMaxWidth().height(if (compact) 40.dp else 70.dp)) {
                    for (i in 1..3) drawLine(Violet.copy(alpha=.12f), Offset(0f,size.height*i/4), Offset(size.width,size.height*i/4))
                    val end = samples.last().time
                    val duration = (end - samples.first().time).coerceIn(1000L, 300000L).toFloat()
                    for (series in 0..2) {
                        var previous: MonitorSample? = null
                        val path = Path()
                        for (sample in samples) {
                            val value = when(series) { 0 -> sample.cpu; 1 -> sample.gpu; else -> sample.temperature }
                            if (value == null) { previous = null; continue }
                            val x = size.width * (1 - (end - sample.time) / duration)
                            val y = size.height * (1 - value.coerceIn(0,100)/100f)
                            if (previous == null || sample.time - previous.time > 6000) path.moveTo(x,y) else path.lineTo(x,y)
                            previous = sample
                        }
                        drawPath(path, listOf(Violet,Blue,Mint)[series], style=Stroke(2.dp.toPx()))
                    }
                }
                if (state.online && samples.size >= 2) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.overview_elapsed, ((samples.last().time - samples.first().time).coerceAtMost(300000) / 1000).toInt()), color = Muted, style = MaterialTheme.typography.labelSmall)
                        Text(stringResource(R.string.overview_now), color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    val peak = samples.flatMap { listOfNotNull(it.download, it.upload) }.maxOrNull()?.coerceAtLeast(1)
                    if (peak != null) {
                        Text(stringResource(R.string.overview_network_scale, networkSpeed(peak)), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = Muted)
                        Canvas(Modifier.fillMaxWidth().height(if (compact) 20.dp else 45.dp)) {
                            val end = samples.last().time
                    val duration = (end - samples.first().time).coerceIn(1000L, 300000L).toFloat()
                            for (upload in listOf(false, true)) {
                                val path = Path()
                                var last: MonitorSample? = null
                                for (sample in samples) {
                                    val rate = if (upload) sample.upload else sample.download
                                    if (rate == null) { last = null; continue }
                                    val x = size.width * (1 - (end - sample.time) / duration)
                                    val y = size.height * (1 - rate.toDouble() / peak).toFloat()
                                    if (last == null || sample.time - last.time > 6000) path.moveTo(x,y) else path.lineTo(x,y)
                                    last = sample
                                }
                                drawPath(path, if (upload) Mint else Blue, style = Stroke(2.dp.toPx()))
                            }
                        }
                    }
                }
            }
        } }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth.value / androidx.compose.ui.platform.LocalDensity.current.fontScale >= 540 && order.size == 2) {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (key in order) Box(Modifier.weight(if (key == "curves") 1.65f else 1f).fillMaxHeight()) { Block(key) }
                }
            } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { order.forEach { Block(it) } }
        }
    }
}
