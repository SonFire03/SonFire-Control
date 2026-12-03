package fr.sonfire.control

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay

@Composable internal fun resetDescription(epoch: Long): String {
    var now by remember(epoch) { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(epoch) {
        while (true) {
            now = System.currentTimeMillis() / 1000
            delay(1000L * (60 - now % 60))
        }
    }
    if (epoch <= now) return stringResource(R.string.codex_reset_pending)
    val minutes = (epoch - now + 59) / 60
    val duration = if (minutes >= 1440) stringResource(R.string.reset_days_hours, minutes / 1440, minutes / 60 % 24)
        else stringResource(R.string.reset_hours_minutes, minutes / 60, minutes % 60)
    val local = java.time.Instant.ofEpochSecond(epoch).atZone(java.time.ZoneId.systemDefault())
    return stringResource(R.string.reset_compact, local.format(DateTimeFormatter.ofPattern("dd/MM HH:mm")), duration)
}

@Composable internal fun CodexDailyChart(daily: Map<LocalDate, Long>) {
    val end = daily.keys.maxOrNull() ?: return
    var period by rememberSaveable { mutableIntStateOf(7) }
    var offset by rememberSaveable(period, end.toEpochDay()) { mutableIntStateOf(period - 1) }
    val start = end.minusDays(period - 1L)
    val days = (0 until period).map { start.plusDays(it.toLong()) }
    val known = days.mapNotNull { day -> daily[day]?.let { day to it } }
    val peak = known.maxBy { it.second }
    val sum = known.sumOf { it.second.toBigInteger() }
    val numbers = NumberFormat.getNumberInstance()
    val dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val selected = days[offset]
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.codex_chart_range, dates.format(start), dates.format(end)), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Muted)
            for (n in listOf(7, 30)) FilterChip(selected = n == period, onClick = { period = n },
                label = { Text(stringResource(R.string.codex_period, n)) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(enabled = offset > 0, onClick = { offset-- }) { Icon(painterResource(R.drawable.ic_previous), stringResource(R.string.codex_previous_day)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(dates.format(selected), style = MaterialTheme.typography.labelSmall)
                Text(daily[selected]?.let { stringResource(R.string.ui_exact_tokens, numbers.format(it)) }
                    ?: stringResource(R.string.codex_missing_day), color = Mint, style = MaterialTheme.typography.headlineSmall)
            }
            IconButton(enabled = offset < period - 1, onClick = { offset++ }) { Icon(painterResource(R.drawable.ic_next), stringResource(R.string.codex_next_day)) }
        }
        Canvas(Modifier.fillMaxWidth().height(56.dp).pointerInput(period, end) {
            detectTapGestures { offset = (it.x / size.width * period).toInt().coerceIn(days.indices) }
        }) {
            val step = size.width / period
            for (i in 1..3) {
                val y = size.height * i / 3f
                drawLine(Blue.copy(alpha = .13f), Offset(0f, y), Offset(size.width, y))
            }
            for ((index, day) in days.withIndex()) {
                val x = step * index
                if (index == offset) drawRoundRect(Mint.copy(alpha = .09f), Offset(x + step * .06f, 0f),
                    Size(step * .88f, size.height), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                val tokens = daily[day]
                val width = step * .68f
                if (tokens == null) {
                    drawLine(MutedChart, Offset(x + step * .2f, size.height - 2f), Offset(x + step * .8f, size.height - 2f))
                } else {
                    val height = (size.height * tokens.toDouble() / peak.second.coerceAtLeast(1)).toFloat().coerceAtLeast(2.dp.toPx())
                    drawRoundRect(if (index == offset) Mint else Blue.copy(alpha = .8f), Offset(x + (step - width) / 2, size.height - height), Size(width, height), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                }
            }
        }
        HorizontalDivider(color = Mint.copy(alpha = .16f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f).background(Mint.copy(alpha = .07f), RoundedCornerShape(12.dp)).padding(7.dp)) {
                SmallValue(stringResource(R.string.codex_stat_total), numbers.format(sum), Mint)
            }
            Column(Modifier.weight(1f).background(Blue.copy(alpha = .07f), RoundedCornerShape(12.dp)).padding(7.dp)) {
                SmallValue(stringResource(R.string.codex_stat_mean), NumberFormat.getIntegerInstance().format(sum.toDouble() / known.size), Blue)
            }
        }
        Text(stringResource(R.string.codex_period_peak, dates.format(peak.first), numbers.format(peak.second)), style = MaterialTheme.typography.labelSmall)
        Text(stringResource(R.string.codex_coverage, known.size, period), color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}
private val MutedChart = androidx.compose.ui.graphics.Color.Gray
