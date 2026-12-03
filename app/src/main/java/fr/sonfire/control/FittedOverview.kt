package fr.sonfire.control

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable internal fun FittedOverview(state: ControlState, model: ControlModel, modifier: Modifier,
    processes: () -> Unit, disks: () -> Unit, codex: () -> Unit) {
    val data = state.snapshot ?: return
    Column(modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        LandscapeHeading(state, R.string.ui_overview, R.drawable.ic_overview, Violet, model::keepAwake, model::disconnect)
        NetworkSummary(data, state.online, compact = true)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val values = listOf(
                Triple(R.string.processor_short, data.cpu?.let { "$it %" }, Violet),
                Triple(R.string.memory_short, bytes(data.ramUsed), Blue),
                Triple(R.string.graphics_short, data.gpuUsage?.let { "$it %" }, Mint),
                Triple(R.string.ui_free_space, data.disks.takeIf { it.isNotEmpty() && it.all { disk -> disk.free != null } }?.sumOf { it.free!! }?.let { bytes(it) }, Amber)
            )
            values.forEach { (label, value, tint) ->
                Surface(Modifier.weight(1f), color = CardSurface, shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(painterResource(when(label) {
                                R.string.processor_short -> R.drawable.ic_processes
                                R.string.memory_short -> R.drawable.ic_overview
                                R.string.graphics_short -> R.drawable.ic_pc
                                else -> R.drawable.ic_disks
                            }), null, Modifier.size(14.dp), tint = tint)
                            Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = Muted)
                        }
                        Text(if (state.online) value ?: stringResource(R.string.unavailable) else stringResource(R.string.ui_offline),
                            style = MaterialTheme.typography.titleLarge, color = tint, maxLines = 1)
                    }
                }
            }
        }
        Box { OverviewExtras(state, processes, compact = true) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(onClick = disks, modifier = Modifier.weight(1f), color = CardSurface, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(painterResource(R.drawable.ic_disks), null, Modifier.size(18.dp), tint = Mint)
                    Text(stringResource(R.string.tab_disks), color = Mint)
                    Text(stringResource(R.string.ui_volume_count, data.disks.size), style = MaterialTheme.typography.labelLarge)
                }
            }
            Surface(onClick = codex, modifier = Modifier.weight(1.65f), color = CardSurface, shape = MaterialTheme.shapes.medium) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(painterResource(R.drawable.ic_codex), null, Modifier.size(18.dp), tint = Violet)
                    Text(stringResource(R.string.tab_codex), color = Violet)
                    Text(if (state.online) data.codex.windows.take(2).map { quotaDuration(it.minutes) + " · " + decimal(it.used) + " %" }.joinToString("   /   ")
                        else stringResource(R.string.ui_offline), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

    }
}
