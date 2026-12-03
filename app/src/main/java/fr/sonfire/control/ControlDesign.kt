package fr.sonfire.control

import android.text.format.Formatter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

internal val Violet = Color(0xFFB4A7FF)
internal val Mint = Color(0xFF67E8CE)
internal val Blue = Color(0xFF83BDFF)
internal val Amber = Color(0xFFFFD28A)
internal val Background = Color(0xFF080D14)
internal val CardSurface = Color(0xFF17212D)
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable internal fun ControlTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Violet, secondary = Mint, background = Background,
        surface = CardSurface, surfaceVariant = Color(0xFF253446),
        onSurface = Color(0xFFF0F4F8), onBackground = Color(0xFFF0F4F8),
        onSurfaceVariant = Color(0xFFB4C1CF), outline = Color(0xFF8392A4)),
        typography = Typography(
            headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.7).sp),
            headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            headlineSmall = TextStyle(fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold),
            titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
            labelLarge = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, letterSpacing = .3.sp),
            labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = .12.sp)), content = content)
}

@Composable internal fun Panel(border: Color? = null, modifier: Modifier = Modifier, compactContent: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardSurface,
        border = BorderStroke(1.dp, (border ?: Color.White).copy(alpha = if (border == null) .07f else .14f))) {
        Column(Modifier.background(Brush.verticalGradient(listOf((border ?: Blue).copy(alpha = .07f), Color.Transparent)))
            .padding(if (compactContent) 10.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(if (compactContent) 4.dp else 12.dp), content = content)
    }
}
@Composable internal fun SectionTitle(title: String, icon: Int, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BadgeIcon(icon, MaterialTheme.colorScheme.primary, 30)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); trailing()
    }
}
@Composable internal fun BadgeIcon(icon: Int, color: Color, size: Int = 40) {
    Box(Modifier.size(size.dp).background(color.copy(alpha = .10f), RoundedCornerShape((size * .3f).dp)), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size((size * .5f).dp), tint = color)
    }
}
@Composable internal fun Pill(text: String, color: Color = Violet, dot: Boolean = false) {
    Row(Modifier.background(color.copy(alpha = .10f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (dot) Dot(color)
        Text(text, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 2)
    }
}
@Composable internal fun Dot(color: Color) { Box(Modifier.size(6.dp).background(color, CircleShape)) }
@Composable internal fun Ring(value: Float?, color: Color, modifier: Modifier) {
    val progress by animateFloatAsState(value?.coerceIn(0f, 1f) ?: 0f, animationSpec = androidx.compose.animation.core.tween(motionDuration()), label = "meter")
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(progress = { 1f }, Modifier.fillMaxSize(), color.copy(alpha = .12f), strokeWidth = 5.dp)
        if (value != null) CircularProgressIndicator(progress = { progress }, Modifier.fillMaxSize(), color, strokeWidth = 5.dp)
    }
}
@Composable internal fun Bar(value: Float, color: Color) {
    val progress by animateFloatAsState(value.coerceIn(0f, 1f), animationSpec = androidx.compose.animation.core.tween(motionDuration()), label = "bar")
    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(5.dp), color = color, trackColor = color.copy(alpha = .10f), gapSize = 0.dp, drawStopIndicator = {})
}
@Composable internal fun Notice(text: String, color: Color = Amber) {
    Row(Modifier.fillMaxWidth().background(color.copy(alpha = .08f), RoundedCornerShape(16.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_info), null, Modifier.size(18.dp), tint = color)
        Text(text, color = color, style = MaterialTheme.typography.bodySmall)
    }
}
@Composable internal fun SmallValue(label: String, value: String, color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = color, style = MaterialTheme.typography.titleMedium)
    }
}
@Composable internal fun InfoButton(title: String, text: String) {
    var visible by remember { mutableStateOf(false) }
    IconButton(onClick = { visible = true }) { Icon(painterResource(R.drawable.ic_info), stringResource(R.string.ui_info), Modifier.size(19.dp), tint = Muted) }
    if (visible) AlertDialog(onDismissRequest = { visible = false }, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(onClick = { visible = false }) { Text(stringResource(R.string.close)) } })
}
@Composable internal fun bytes(value: Long): String = Formatter.formatShortFileSize(LocalContext.current, value)
@Composable internal fun speed(value: Long?): String = when (value) {
    null -> stringResource(R.string.compact_unknown)
    0L -> stringResource(R.string.ui_rate_zero)
    else -> stringResource(R.string.disk_rate, bytes(value))
}
internal fun decimal(value: Double): String = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(value)
internal fun date(seconds: Long): String = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(seconds * 1000))
internal fun clockTime(seconds: Long): String = DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(seconds * 1000))
internal fun accent(index: Int) = listOf(Violet, Mint, Blue, Amber)[index % 4]
@Composable internal fun quotaDuration(minutes: Long?): String = when {
    minutes == null || minutes <= 0 -> stringResource(R.string.codex_window_unknown)
    minutes % 1440 == 0L -> stringResource(R.string.ui_short_days, minutes / 1440)
    minutes % 60 == 0L -> stringResource(R.string.ui_short_hours, minutes / 60)
    else -> stringResource(R.string.ui_short_minutes, minutes)
}
