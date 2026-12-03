package fr.sonfire.control

import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Reserve the rail before choosing a readable card width. Portrait keeps its existing policy. */
internal fun dashboardColumns(width: Int, height: Int, fontScale: Float): Int {
    if (width <= height) return if (width >= 700 && fontScale <= 1.4f) 4 else if (fontScale > 1.4f || width < 340) 1 else 2
    val available = (width - 128).coerceAtLeast(1)
    return when {
        available / fontScale >= 640 -> 4
        available / fontScale >= 420 -> 2
        else -> 1
    }
}

@Composable internal fun LandscapeHeading(state: ControlState, title: Int, icon: Int, tint: Color, keepAwake: (Boolean) -> Unit, disconnect: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BadgeIcon(icon, tint, 38)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(state.snapshot?.pc ?: stringResource(R.string.ui_brand_subtitle), color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MonitorAlertIndicator(state)
        Pill(stringResource(if (state.online) R.string.usb_badge else R.string.ui_offline), if (state.online) Mint else Amber, dot = true)
        Box {
            IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.ui_more), Modifier.size(20.dp), tint = Muted) }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.compact_awake)) },
                    trailingIcon = { Switch(checked = state.keepAwake, onCheckedChange = null) },
                    onClick = { keepAwake(!state.keepAwake); menu = false })
                SettingsMenuEntry { menu = false }
                if (state.paired) DropdownMenuItem(text = { Text(stringResource(R.string.forget)) }, onClick = { menu = false; disconnect() })
            }
        }
    }
}

@Composable internal fun LandscapeMetric(label: String, icon: Int, value: String?, progress: Float?, color: Color, detail: String) {
    Surface(shape = RoundedCornerShape(16.dp), color = CardSurface) {
        Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(color.copy(alpha = .09f), Color.Transparent))).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(label, color = Muted, style = MaterialTheme.typography.labelMedium)
                    Text(value ?: stringResource(R.string.compact_unknown), style = MaterialTheme.typography.titleLarge)
                }
                Box(contentAlignment = Alignment.Center) {
                    Ring(progress, color, Modifier.size(34.dp))
                    Icon(painterResource(icon), null, Modifier.size(15.dp), tint = color)
                }
            }
            Text(detail, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable internal fun LandscapeOverviewDetails(
    data: Snapshot,
    state: ControlState,
    openDisks: () -> Unit,
    openCodex: () -> Unit
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            MonitorPanel(stringResource(R.string.history_short), Violet) {
                val history = state.history
                if (state.online && history.size >= 2) {
                    val description = stringResource(R.string.ui_cpu_graph, history.last(), history.min(), history.max(), history.size)
                    Canvas(Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = description }) {
                        for (step in 1..3) {
                            val y = size.height * step / 4f
                            drawLine(Violet.copy(alpha = .13f), Offset(0f, y), Offset(size.width, y))
                        }
                        val path = Path()
                        val margin = 3.dp.toPx()
                        fun ordinate(value: Int) = margin + (size.height - margin * 2) * (1 - value.coerceIn(0, 100) / 100f)
                        history.forEachIndexed { index, value ->
                            val x = margin + (size.width - margin * 2) * index / history.lastIndex
                            if (index == 0) path.moveTo(x, ordinate(value)) else path.lineTo(x, ordinate(value))
                        }
                        val area = Path().apply {
                            addPath(path)
                            lineTo(size.width - margin, size.height)
                            lineTo(margin, size.height)
                            close()
                        }
                        drawPath(area, Brush.verticalGradient(listOf(Violet.copy(alpha = .32f), Color.Transparent)))
                        drawPath(path, Violet, style = Stroke(2.dp.toPx()))
                        drawCircle(Violet, margin, Offset(size.width - margin, ordinate(history.last())))
                    }
                    Text(stringResource(R.string.ui_cpu_range, history.min(), history.max()), style = MaterialTheme.typography.labelSmall, color = Muted)
                } else Text(stringResource(if (state.online) R.string.sampling else R.string.unavailable), color = Muted)
            }
        }
        Column(Modifier.weight(1.15f)) {
            MonitorPanel(stringResource(R.string.tab_disks), Mint, openDisks) {
                if (data.disks.isEmpty()) Text(stringResource(R.string.storage_empty), color = Muted)
                data.disks.forEach { disk ->
                    val free = disk.free.takeIf { state.online && data.disksStatus == "available" }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(disk.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        Text(free?.let { stringResource(R.string.ui_disk_free_value, bytes(it)) } ?: stringResource(R.string.compact_unknown), color = Mint, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Column(Modifier.weight(1f)) {
            MonitorPanel(stringResource(R.string.ui_quota_preview), Blue, openCodex) {
                if (!state.online) Text(stringResource(R.string.ui_offline), color = Muted)
                else if (data.codex.status != "available") CodexStatus(data.codex)
                else if (data.codex.windows.isEmpty()) Text(stringResource(R.string.codex_no_window), color = Muted)
                else data.codex.windows.take(2).forEach { window ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(quotaDuration(window.minutes), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.codex_used, decimal(window.used)), color = Blue, style = MaterialTheme.typography.labelSmall)
                    }
                    Bar((window.used / 100).toFloat(), Blue)
                }
            }
        }
    }
}

@Composable private fun MonitorPanel(title: String, accent: Color, open: (() -> Unit)? = null, compact: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().padding(if (compact) 10.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(end = 8.dp).size(3.dp, 16.dp).background(accent, RoundedCornerShape(2.dp)))
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (open != null) Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(16.dp), tint = accent)
            }
            content()
        }
    }
    val shape = RoundedCornerShape(18.dp)
    if (open == null) Surface(shape = shape, color = CardSurface, content = body)
    else Surface(onClick = open, shape = shape, color = CardSurface, content = body)
}


@Composable internal fun LandscapeCodex(data: CodexStat, online: Boolean, ready: Boolean, split: Boolean, refresh: () -> Unit) {
    val quotas: @Composable () -> Unit = {
        MonitorPanel(stringResource(R.string.codex_quota), Violet, compact = true) {
            if (!online) Pill(stringResource(R.string.ui_offline), Amber)
            if (data.status != "available") CodexStatus(data)
            if (data.windows.isEmpty() && data.status == "available") {
                Text(stringResource(R.string.codex_no_window), color = Muted)
            }
            data.windows.forEach { window ->
                val tint = when {
                    !online || data.status != "available" -> Muted
                    window.used >= 90 -> Amber
                    else -> Violet
                }
                Surface(color = tint.copy(alpha = .07f), shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tint.copy(alpha = .14f))) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
                            Ring((window.used / 100).toFloat(), tint, Modifier.fillMaxSize())
                            Text(decimal(window.used) + "%", color = tint, style = MaterialTheme.typography.titleMedium)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(quotaDuration(window.minutes), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.quota_remaining, decimal((100 - window.used).coerceAtLeast(0.0))),
                                    color = tint, style = MaterialTheme.typography.labelLarge)
                            }
                            Text(stringResource(R.string.ui_quota_usage), color = Muted, style = MaterialTheme.typography.labelSmall)
                            if (window.name.isNotBlank() && !window.name.equals("codex", true) && window.name.filterNot { it.isWhitespace() } != quotaDuration(window.minutes).filterNot { it.isWhitespace() })
                                Text(window.name, color = Muted, style = MaterialTheme.typography.labelSmall)
                            window.resetsAt?.let { Text(resetDescription(it), style = MaterialTheme.typography.labelSmall, color = Muted) }
                        }
                    }
                }
            }
            data.lifetimeTokens?.let { count ->
                HorizontalDivider(color = Mint.copy(alpha = .18f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BadgeIcon(R.drawable.ic_codex, Mint, 32)
                    Column {
                        Text(stringResource(R.string.codex_total_tokens), style = MaterialTheme.typography.labelSmall, color = Muted)
                        TokenCount(count)
                    }
                }
            }
        }
    }
    val tokens: @Composable () -> Unit = {
        MonitorPanel(stringResource(R.string.ui_tokens), Mint, compact = true) {
            if (data.latestTokens == null && data.lifetimeTokens == null) {
                Text(stringResource(R.string.codex_no_tokens), color = Muted)
            }
            if (data.daily.isNotEmpty()) CodexDailyChart(data.daily) else data.latestTokens?.let { count ->
                Text(stringResource(R.string.codex_latest_tokens), style = MaterialTheme.typography.labelLarge, color = Muted)
                TokenCount(count)
                data.latestDate?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Muted) }
            }

        }
    }
    val footer: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                data.fetchedAt?.let { Text(stringResource(R.string.codex_updated, date(it)), color = Muted, style = MaterialTheme.typography.labelSmall) }
            }
            InfoButton(stringResource(R.string.ui_tokens_info), stringResource(R.string.codex_note) + "\n\n" + stringResource(R.string.codex_token_note))
            IconButton(enabled = online && ready, onClick = refresh) {
                Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.retry), tint = if (online && ready) Violet else Muted)
            }
        }
    }
    if (split) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(.95f)) { quotas(); footer() }
        Box(Modifier.weight(1.2f)) { tokens() }
    } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { quotas(); tokens(); footer() }
}

@Composable private fun TokenCount(count: Long) {
    Text(java.text.NumberFormat.getIntegerInstance().format(count), style = MaterialTheme.typography.headlineSmall, color = Mint)
}


@Composable internal fun DiskComparisonHeader() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(R.string.disk_volume_header to 1.45f, R.string.disk_fill_header to 1.4f,
            R.string.storage_free to 1f, R.string.disk_read to .9f, R.string.disk_write to .9f).forEach { (label, width) ->
            Text(stringResource(label), Modifier.weight(width), style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}

@Composable internal fun DiskComparisonRow(disk: DiskStat, live: Boolean, tint: Color) {
    var expanded by androidx.compose.runtime.saveable.rememberSaveable(disk.id) { mutableStateOf(false) }
    val unknown = stringResource(R.string.compact_unknown)
    val fraction = if (live && disk.used != null && disk.total != null && disk.total > 0) disk.used.toDouble() / disk.total else null
    val accent = if (fraction != null && fraction >= .9) Amber else tint
    Surface(onClick = { expanded = !expanded }, shape = RoundedCornerShape(16.dp), color = CardSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = .13f))) {
        Column(Modifier.background(Brush.horizontalGradient(listOf(accent.copy(alpha = .07f), Color.Transparent)))
            .padding(horizontal = 12.dp, vertical = 7.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1.45f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BadgeIcon(R.drawable.ic_disks, accent, 30)
                    Column(Modifier.weight(1f)) {
                        Text(disk.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (disk.system) stringResource(R.string.storage_system) else disk.filesystem.uppercase(),
                            color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row {
                        Text(fraction?.let { decimal(it * 100) + " %" } ?: unknown,
                            Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = accent)
                        Text(disk.total?.takeIf { live }?.let { bytes(it) } ?: unknown,
                            style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                    if (fraction != null) Bar(fraction.toFloat(), accent)
                }
                Text(disk.free?.takeIf { live }?.let { bytes(it) } ?: unknown, Modifier.weight(1f),
                    color = accent, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(speed(disk.readRate.takeIf { live }), Modifier.weight(.9f), color = Blue,
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.weight(.9f), verticalAlignment = Alignment.CenterVertically) {
                    Text(speed(disk.writeRate.takeIf { live }), Modifier.weight(1f), color = Mint,
                        style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(painterResource(R.drawable.ic_chevron), null,
                        Modifier.size(12.dp).rotate(if (expanded) 90f else 0f), tint = Muted)
                }
            }
            if (expanded) Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = accent.copy(alpha = .2f))
                Text(disk.name + " · " + disk.filesystem.uppercase() + " · " + disk.mount,
                    style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    SmallValue(stringResource(R.string.storage_used), disk.used?.takeIf { live }?.let { bytes(it) } ?: unknown)
                    SmallValue(stringResource(R.string.storage_total), disk.total?.takeIf { live }?.let { bytes(it) } ?: unknown)
                }
                disk.busy?.takeIf { live }?.let { Text(stringResource(R.string.disk_busy, decimal(it)), style = MaterialTheme.typography.labelSmall, color = Muted) }
            }
        }
    }
}
