package fr.sonfire.control

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.NumberFormat

private enum class Page(val tint: Color, val label: Int, val icon: Int, val title: Int, val note: Int) {
    OVERVIEW(Violet, R.string.tab_overview, R.drawable.ic_overview, R.string.ui_overview, R.string.ui_overview_note),
    DISKS(Blue, R.string.tab_disks, R.drawable.ic_disks, R.string.storage_title, R.string.ui_disks_note),
    CODEX(Violet, R.string.tab_codex, R.drawable.ic_codex, R.string.codex_title, R.string.ui_codex_note),
    PROCESSES(Blue, R.string.tab_processes, R.drawable.ic_processes, R.string.ui_processes_short, R.string.ui_process_note),
    SENSORS(Mint, R.string.tab_sensors, R.drawable.ic_thermometer, R.string.sensors_title, R.string.sensors_note),
    COMMANDS(Amber, R.string.tab_commands, R.drawable.ic_commands, R.string.tab_commands, R.string.ui_control_note)
}

@Composable internal fun Dashboard(model: ControlModel, fixtureState: ControlState? = null) {
    CompositionLocalProvider(LocalControlModel provides model) { DashboardContent(model, fixtureState) }
}
@Composable private fun DashboardContent(model: ControlModel, fixtureState: ControlState?) {
    val liveState by model.state.collectAsStateWithLifecycle()
    val state = fixtureState ?: liveState
    val data = state.snapshot
    var page by rememberSaveable { mutableStateOf(Page.OVERVIEW) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(ProcessSort.CPU) }
    var pendingClose by remember { mutableStateOf<PcProcess?>(null) }
    val metricOrder = listOf("cpu", "ram", "gpu", "disks")
    val grid = rememberLazyGridState()
    val snackbar = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val fontScale = LocalDensity.current.fontScale
    val configuration = LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val columns = dashboardColumns(configuration.screenWidthDp, configuration.screenHeightDp, fontScale)
    val wide = columns >= 4
    val split = landscape && columns >= 2
    LaunchedEffect(page) { grid.scrollToItem(0) }
    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null && message != R.string.offline) {
            snackbar.showSnackbar(context.getString(message), context.getString(R.string.close), duration = SnackbarDuration.Short)
            if (model.state.value.message == message) model.dismiss()
        }
    }
    pendingClose?.let { process ->
        AlertDialog(onDismissRequest = { pendingClose = null }, icon = { Icon(painterResource(R.drawable.ic_processes), null) },
            title = { Text(stringResource(R.string.process_confirm, process.name)) },
            text = { Text(stringResource(R.string.process_confirm_note, process.pid)) },
            confirmButton = { TextButton(enabled = state.online && !state.busy, onClick = { pendingClose = null; model.terminate(process) }) {
                Text(stringResource(R.string.process_end), color = MaterialTheme.colorScheme.error)
            } }, dismissButton = { TextButton(onClick = { pendingClose = null }) { Text(stringResource(R.string.cancel)) } })
    }
    Scaffold(containerColor = Background, contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { if (!landscape) TopBar(state, model::keepAwake, model::disconnect) },
        bottomBar = { if (!landscape) Navigation(page) { page = it } }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        @Composable fun Content(modifier: Modifier) {
        LazyVerticalGrid(columns = GridCells.Fixed(columns), state = grid,
            modifier = modifier.background(Brush.verticalGradient(listOf(
                androidx.compose.ui.graphics.lerp(Background, page.tint, .065f), Background, Background))), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (landscape) 4.dp else 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (landscape) LandscapeHeading(state, page.title, page.icon, page.tint, model::keepAwake, model::disconnect)
                    else PageHeading(page, data?.sampledAt.takeIf { state.online })
                    if (!state.online && data != null) Notice(stringResource(R.string.disconnected_values))
                }
            }
            if (!state.paired) item(span = { GridItemSpan(maxLineSpan) }) { Pairing() }
            else if (data == null) item(span = { GridItemSpan(maxLineSpan) }) { Panel {
                if (state.message != R.string.offline) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(if (state.message == R.string.offline) R.string.offline else R.string.sampling))
                Text(stringResource(R.string.reconnect_note), color = Muted)
            } }
            else when (page) {
                Page.OVERVIEW -> {
                    item(span = { GridItemSpan(maxLineSpan) }) { NetworkSummary(data, state.online) }
                    for (metric in metricOrder) when(metric) {
                        "cpu" -> {
                    item { Metric(stringResource(R.string.processor_short), R.drawable.ic_processes,
                        data.cpu.takeIf { state.online }?.let { stringResource(R.string.percent, it) }, data.cpu.takeIf { state.online }?.div(100f), Violet,
                        stringResource(R.string.processor_note), landscape) }
                        }
                        "ram" -> {
                    item { Metric(stringResource(R.string.memory_short), R.drawable.ic_overview,
                        if (state.online) bytes(data.ramUsed) else null,
                        if (state.online && data.ramTotal > 0) data.ramUsed.toFloat() / data.ramTotal else null, Blue,
                        if (state.online) stringResource(R.string.ui_total_capacity, bytes(data.ramTotal)) else stringResource(R.string.unavailable), landscape) }
                        }
                        "gpu" -> {
                    item { Metric(stringResource(R.string.graphics_short), R.drawable.ic_pc,
                        data.gpuUsage.takeIf { state.online }?.let { stringResource(R.string.percent, it) }, data.gpuUsage.takeIf { state.online }?.div(100f), Mint,
                        if (state.online && data.gpuTemperature != null) stringResource(R.string.ui_gpu_temperature, data.gpuTemperature, data.gpuName.orEmpty()) else data.gpuName ?: stringResource(R.string.unavailable), landscape) }
                        }
                        "disks" -> {
                    item {
                        val known = state.online && data.disksStatus == "available" && data.disks.isNotEmpty() && data.disks.all { it.free != null && it.total != null }
                        val free = if (known) data.disks.sumOf { it.free!! } else null
                        val total = if (known) data.disks.sumOf { it.total!! } else null
                        Metric(stringResource(R.string.ui_free_space), R.drawable.ic_disks, free?.let { bytes(it) },
                            if (free != null && total != null && total > 0) free.toFloat() / total else null, Amber,
                            stringResource(R.string.ui_volume_count, data.disks.size), landscape)
                    }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) { OverviewExtras(state, { page = Page.PROCESSES }) }
                    if (landscape && wide) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LandscapeOverviewDetails(data, state, { page = Page.DISKS }, { page = Page.CODEX })
                        }
                    } else {
                        if (state.online && state.history.size >= 2) item(span = { GridItemSpan(if (split) columns / 2 else maxLineSpan) }) { History(state.history) }
                        item(span = { GridItemSpan(if (split) columns / 2 else maxLineSpan) }) { Panel {
                            SectionTitle(stringResource(R.string.ui_storage_preview), R.drawable.ic_disks) {
                                TextButton(onClick = { page = Page.DISKS }) { Text(stringResource(R.string.view_all)) }
                            }
                            data.disks.forEachIndexed { index, disk -> DiskPreview(disk, state.online && data.disksStatus == "available", accent(index)) }
                        } }
                        item(span = { GridItemSpan(if (split) columns / 2 else maxLineSpan) }) { Panel(Violet) {
                            SectionTitle(stringResource(R.string.ui_quota_preview), R.drawable.ic_codex) {
                                TextButton(onClick = { page = Page.CODEX }) { Text(stringResource(R.string.open_codex)) }
                            }
                            CodexStatus(data.codex)
                            data.codex.windows.take(2).forEach { window ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(quotaDuration(window.minutes), Modifier.widthIn(min = 42.dp), style = MaterialTheme.typography.labelLarge)
                                    Box(Modifier.weight(1f)) { Bar((window.used / 100).toFloat(), if (state.online && data.codex.status == "available") Violet else Muted) }
                                    Text(stringResource(R.string.codex_used, decimal(window.used)), style = MaterialTheme.typography.labelLarge, color = Violet)
                                }
                            }
                            data.codex.fetchedAt?.let { Text(stringResource(R.string.codex_updated, date(it)), color = Muted, style = MaterialTheme.typography.labelSmall) }
                        } }
                    }
                }
                Page.SENSORS -> {
                    item(span = { GridItemSpan(maxLineSpan) }) { SensorReadings(data, state.online, landscape) }
                }
                Page.DISKS -> {
                    if (split) {
                        item(span = { GridItemSpan(maxLineSpan) }) { DiskComparisonHeader() }
                        itemsIndexed(data.disks, key = { _, disk -> disk.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, disk ->
                            DiskComparisonRow(disk, state.online && data.disksStatus == "available", accent(index))
                        }
                    } else itemsIndexed(data.disks, key = { _, disk -> disk.id }, span = { _, _ -> GridItemSpan(if (wide) 2 else maxLineSpan) }) { index, disk -> DiskCard(disk, state.online && data.disksStatus == "available", accent(index)) }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(if (state.online && data.disksStatus == "available") R.string.storage_count else R.string.storage_count_cached, data.disks.size),
                                    Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = Muted)
                                InfoButton(stringResource(R.string.ui_storage_info), stringResource(R.string.storage_note) + "\n\n" + stringResource(R.string.disk_io_note))
                            }
                            if (data.disksStatus != "available") Notice(stringResource(R.string.storage_partial))
                            if (data.disks.isEmpty()) Text(stringResource(R.string.storage_empty))
                        }
                    }

                }
                Page.CODEX -> if (landscape) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LandscapeCodex(data.codex, state.online, !state.busy, split, model::refreshCodex)
                    }
                } else {
                    item(span = { GridItemSpan(maxLineSpan) }) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.codex_quota), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        InfoButton(stringResource(R.string.ui_tokens_info), stringResource(R.string.codex_note) + "\n\n" + stringResource(R.string.codex_token_note))
                        IconButton(enabled = state.online && !state.busy, onClick = model::refreshCodex) { Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.retry)) }
                    } }
                    if (data.codex.status != "available") item(span = { GridItemSpan(maxLineSpan) }) { Panel { CodexStatus(data.codex) } }
                    items(data.codex.windows, span = { GridItemSpan(if (wide) 2 else maxLineSpan) }) { window -> QuotaCard(window, state.online && data.codex.status == "available") }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            if (data.codex.windows.isEmpty() && data.codex.status == "available") Text(stringResource(R.string.codex_no_window), color = Muted)
                            data.codex.fetchedAt?.let { Text(stringResource(R.string.codex_updated, date(it)), color = Muted, style = MaterialTheme.typography.labelSmall) }
                            SectionTitle(stringResource(R.string.ui_tokens), R.drawable.ic_codex)
                        }
                    }
                    if (data.codex.daily.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Panel(Mint) { CodexDailyChart(data.codex.daily) } }
                    else data.codex.latestTokens?.let { tokens -> item(span = { GridItemSpan(if (wide) 2 else 1) }) { TokenCard(R.string.codex_latest_tokens, tokens, data.codex.latestDate) } }
                    data.codex.lifetimeTokens?.let { tokens -> item(span = { GridItemSpan(if (wide) 2 else 1) }) { TokenCard(R.string.codex_total_tokens, tokens, null) } }
                    item(span = { GridItemSpan(maxLineSpan) }) { Text(stringResource(R.string.codex_token_note), color = Muted, style = MaterialTheme.typography.bodySmall) }
                }
                Page.PROCESSES -> {
                    val processes = ProcessList.select(data.processes, query, sort)
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        if (split) ProcessToolbar(query, { query = it }, sort, { sort = it }, processes.size, data.processTotal)
                        else ProcessFilters(data, query, { query = it }, sort, { sort = it })
                    }
                    if (split && !data.processesAvailable) item(span = { GridItemSpan(maxLineSpan) }) { Notice(stringResource(R.string.process_unavailable)) }
                    if (data.processesAvailable && processes.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Notice(stringResource(R.string.process_empty), Violet) }
                    items(processes, key = { "${it.pid}-${it.startTicks}" }, span = { GridItemSpan(maxLineSpan) }) { process ->
                        val enabled = state.online && !state.busy && data.processesAvailable
                        if (split) ProcessMonitorRow(process, sort, data.ramTotal, state.online && data.processesAvailable, enabled) { pendingClose = process }
                        else ProcessCard(process, enabled) { pendingClose = process }
                    }
                }
                Page.COMMANDS -> {
                    item(span = { GridItemSpan(maxLineSpan) }) { if (split) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Box(Modifier.weight(1f)) { StreamDeck(state, data, model, dashboardColumns = if (fontScale > 1.2f) 2 else 3) }
                            Box(Modifier.weight(1f)) { LandscapeMediaConsole(data, state.online && !state.busy, state.online, model) }
                        }
                    } else StreamDeck(state, data, model) }
                    item(span = { GridItemSpan(maxLineSpan) }) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { AudioOutputsAndSystem(data, state.online && !state.busy, model) } }
                    if (!split) item(span = { GridItemSpan(maxLineSpan) }) { MediaConsole(data, state.online && !state.busy, state.online, state.busy, model) }
                    item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.ui_audio_apps), R.drawable.ic_speaker) }
                    if (data.media.streams.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Notice(stringResource(if (data.media.streamsStatus == "available") R.string.streams_none else R.string.streams_unavailable), Blue) }
                    items(data.media.streams, key = { it.key }, span = { GridItemSpan(if (wide) 2 else maxLineSpan) }) { AudioStreamCard(it, state.online && !state.busy, model) }

                }
            }
        }
        }
        if (landscape) Row(Modifier.fillMaxSize().padding(padding)) {
            LandscapeNavigation(page, { page = it })
            if (page == Page.OVERVIEW && state.paired && data != null && fontScale <= 1.3f)
                FittedOverview(state, model, Modifier.weight(1f).fillMaxHeight(),
                    { page = Page.PROCESSES }, { page = Page.DISKS }, { page = Page.CODEX })
            else if (page == Page.SENSORS && state.paired && data != null)
                FittedSensors(state, model, Modifier.weight(1f).fillMaxHeight())
            else Content(Modifier.weight(1f).fillMaxHeight())
        } else Content(Modifier.fillMaxSize().padding(padding))
    }
}

@Composable private fun LandscapeNavigation(page: Page, change: (Page) -> Unit) {
    Surface(color = CardSurface, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp).width(82.dp).fillMaxHeight(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(horizontal = 5.dp, vertical = 4.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Page.entries.forEach { entry ->
                val selected = page == entry
                Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(if (selected) entry.tint.copy(alpha = .17f) else Color.Transparent, RoundedCornerShape(16.dp))
                    .selectable(selected, role = Role.Tab, onClick = { change(entry) }).padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SonFireNavIcon(entry.name, selected, if (selected) entry.tint else Muted)
                    Text(stringResource(entry.label), color = if (selected) entry.tint else Muted, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

@Composable private fun TopBar(state: ControlState, keepAwake: (Boolean) -> Unit, disconnect: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Surface(color = Background.copy(alpha = .98f)) {
        Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BadgeIcon(R.drawable.ic_pc, Violet, 42)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.ui_brand), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Dot(if (state.online) Mint else Amber)
                    Text(state.snapshot?.pc ?: stringResource(R.string.ui_brand_subtitle), color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            MonitorAlertIndicator(state)
        Pill(stringResource(if (state.online) R.string.usb_badge else R.string.ui_offline), if (state.online) Mint else Amber)
            Box {
                IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.ui_more), Modifier.size(20.dp), tint = Muted) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.compact_awake)) },
                    trailingIcon = { Switch(checked = state.keepAwake, onCheckedChange = null) },
                    onClick = { keepAwake(!state.keepAwake); menu = false })
                SettingsMenuEntry { menu = false }
                if (state.paired) DropdownMenuItem(text = { Text(stringResource(R.string.forget)) }, onClick = { menu = false; disconnect() })
                }
            }
        }
    }
}
@Composable private fun Navigation(page: Page, change: (Page) -> Unit) {
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Surface(color = CardSurface, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .07f)), shadowElevation = 12.dp) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(6.dp)) {
                Page.entries.forEach { value ->
                    val selected = page == value
                    val color by animateColorAsState(if (selected) value.tint else Muted, animationSpec = androidx.compose.animation.core.tween(motionDuration()), label = "navigation")
                    Column(Modifier.weight(1f).heightIn(min = 60.dp).fillMaxHeight().background(if (selected) value.tint.copy(alpha = .16f) else Color.Transparent, RoundedCornerShape(13.dp))
                        .selectable(selected = selected, role = Role.Tab, onClick = { change(value) }).padding(vertical = 10.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
                        SonFireNavIcon(value.name, selected, color)
                        Text(stringResource(value.label), color = color, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
}
@Composable private fun PageHeading(page: Page, sampledAt: Long?) {
    Column(Modifier.padding(top = 4.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BadgeIcon(page.icon, page.tint, 44)
            Text(stringResource(page.title), style = MaterialTheme.typography.headlineLarge)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(page.note), Modifier.weight(1f), color = Muted, style = MaterialTheme.typography.bodySmall)
            if (page == Page.OVERVIEW && sampledAt != null) Text(clockTime(sampledAt), color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}
@Composable private fun Metric(label: String, icon: Int, value: String?, progress: Float?, color: Color, detail: String, compact: Boolean = false) {
    if (compact) { LandscapeMetric(label, icon, value, progress, color, detail); return }
    Panel(color) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = color)
            Ring(progress, color, Modifier.size(36.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value ?: stringResource(R.string.compact_unknown), style = MaterialTheme.typography.headlineMedium, maxLines = 2)
            Text(label, style = MaterialTheme.typography.labelLarge, color = color)
        }
        Text(detail, style = MaterialTheme.typography.labelSmall, color = Muted, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
@Composable private fun History(values: List<Int>) {
    val description = stringResource(R.string.ui_cpu_graph, values.last(), values.min(), values.max(), values.size)
    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.history_short), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ui_sample_count, values.size), style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Pill(stringResource(R.string.percent, values.last()), Violet)
        }
        Canvas(Modifier.fillMaxWidth().height(90.dp).semantics { contentDescription = description }) {
            for (line in 1..3) drawLine(Color.White.copy(alpha = .04f), Offset(0f, size.height * line / 4), Offset(size.width, size.height * line / 4), 1f)
            val line = Path()
            values.forEachIndexed { index, value ->
                val x = size.width * index / (values.size - 1)
                val y = size.height * (1 - value / 100f)
                if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
            }
            val area = Path().apply { addPath(line); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
            drawPath(area, Brush.verticalGradient(listOf(Violet.copy(alpha = .24f), Violet.copy(alpha = .015f))))
            drawPath(line, Violet, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        Text(stringResource(R.string.ui_cpu_range, values.min(), values.max()), color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}
@Composable private fun DiskPreview(disk: DiskStat, online: Boolean, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BadgeIcon(R.drawable.ic_disks, color, 34)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(disk.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(disk.free?.takeIf { online }?.let { stringResource(R.string.ui_disk_free_value, bytes(it)) } ?: stringResource(R.string.compact_unknown), color = color, style = MaterialTheme.typography.labelLarge)
            }
            if (online && disk.used != null && disk.total != null && disk.total > 0) Bar(disk.used.toFloat() / disk.total, color)
        }
    }
}
@Composable private fun DiskCard(disk: DiskStat, online: Boolean, color: Color) {
    Panel(color) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BadgeIcon(R.drawable.ic_disks, color, 46)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(disk.name, style = MaterialTheme.typography.titleLarge)
                Text(disk.mount, color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Pill(disk.filesystem.uppercase(), color)
        }
        if (online && disk.used != null && disk.total != null && disk.total > 0) {
            Bar(disk.used.toFloat() / disk.total, color)
            Text(stringResource(R.string.ui_occupied, decimal(disk.used * 100.0 / disk.total)), color = color, style = MaterialTheme.typography.labelSmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallValue(stringResource(R.string.storage_used), disk.used?.takeIf { online }?.let { bytes(it) } ?: stringResource(R.string.compact_unknown), modifier = Modifier.weight(1f))
            SmallValue(stringResource(R.string.storage_free), disk.free?.takeIf { online }?.let { bytes(it) } ?: stringResource(R.string.compact_unknown), Mint, Modifier.weight(1f))
            SmallValue(stringResource(R.string.storage_total), disk.total?.takeIf { online }?.let { bytes(it) } ?: stringResource(R.string.compact_unknown), modifier = Modifier.weight(1f))
        }
        HorizontalDivider(color = Color.White.copy(alpha = .06f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IoValue(R.string.disk_read, disk.readRate.takeIf { online }, Blue, Modifier.weight(1f))
            IoValue(R.string.disk_write, disk.writeRate.takeIf { online }, Mint, Modifier.weight(1f))
        }
        disk.busy?.takeIf { online }?.let { Text(stringResource(R.string.disk_busy, decimal(it)), color = Muted, style = MaterialTheme.typography.labelSmall) }
    }
}
@Composable private fun IoValue(label: Int, rate: Long?, color: Color, modifier: Modifier) {
    Column(modifier.background(color.copy(alpha = .055f), RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = Muted)
        Text(speed(rate), style = MaterialTheme.typography.titleMedium, color = color)
    }
}
@Composable internal fun CodexStatus(data: CodexStat) {
    when (data.status) {
        "available" -> Unit
        "stale" -> Notice(stringResource(R.string.codex_stale))
        "loading" -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(stringResource(R.string.codex_loading), color = Muted) }
        else -> Notice(stringResource(when (data.status) { "not_installed" -> R.string.codex_missing; "not_reported" -> R.string.codex_old_agent; else -> R.string.codex_unavailable }), Violet)
    }
}
@Composable private fun QuotaCard(window: QuotaWindow, live: Boolean) {
    val color = if (!live) Muted else if (window.used >= 90) Amber else Violet
    Panel(color) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                Ring((window.used / 100).toFloat(), color, Modifier.fillMaxSize())
                Text(decimal(window.used) + "%", style = MaterialTheme.typography.titleLarge, color = color)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(quotaDuration(window.minutes), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.ui_quota_usage), color = Muted, style = MaterialTheme.typography.bodySmall)
                if (window.name !in setOf("codex", "Codex")) Text(window.name, color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        window.resetsAt?.let { Text(if (it * 1000 <= System.currentTimeMillis()) stringResource(R.string.codex_reset_pending)
            else stringResource(R.string.codex_reset, date(it)), color = Muted, style = MaterialTheme.typography.labelSmall) }
    }
}
@Composable private fun TokenCard(label: Int, count: Long, note: String?) {
    val short = when {
        count >= 1_000_000_000 -> stringResource(R.string.ui_token_short_billion, decimal(count / 1_000_000_000.0))
        count >= 1_000_000 -> stringResource(R.string.ui_token_short_million, decimal(count / 1_000_000.0))
        count >= 1000 -> stringResource(R.string.ui_token_short_thousand, decimal(count / 1000.0))
        else -> count.toString()
    }
    Panel {
        Icon(painterResource(R.drawable.ic_codex), null, Modifier.size(20.dp), tint = Mint)
        Text(short, style = MaterialTheme.typography.headlineMedium, color = Mint)
        Text(stringResource(label), color = Muted, style = MaterialTheme.typography.labelLarge, minLines = 2)
        Text(stringResource(R.string.ui_exact_tokens, NumberFormat.getIntegerInstance().format(count)), color = Muted, style = MaterialTheme.typography.labelSmall)
        note?.let { Text(it, color = Violet, style = MaterialTheme.typography.labelSmall) }
    }
}
@Composable private fun Pairing() {
    Panel(Violet) {
        BadgeIcon(R.drawable.ic_pc, Violet, 56)
        Text(stringResource(R.string.ui_pair_title), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.connect_note), color = Muted)
        listOf(R.string.ui_pair_step_one, R.string.ui_pair_step_two, R.string.ui_pair_step_three).forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
        Surface(color = Background, shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.connect_command), Modifier.padding(16.dp), style = MaterialTheme.typography.labelLarge) }
        Text(stringResource(R.string.reconnect_note), color = Muted, style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.security_note), color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}
