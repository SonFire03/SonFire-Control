package fr.sonfire.control

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class DeckAction(val id: String, val label: String, val icon: Int,
    val color: Color, val available: Boolean, val status: String, val run: () -> Unit)

/** Only existing allowlisted PC commands. A press animation acknowledges touch, never success. */
@Composable internal fun StreamDeck(state: ControlState, data: Snapshot, model: ControlModel, dashboardColumns: Int? = null) {
    val ready = state.online && !state.busy
    val actions = data.apps.map { app -> DeckAction(app.id, app.label,
        when (app.id) { "browser" -> R.drawable.ic_brand_googlechrome; "github" -> R.drawable.ic_brand_github;
            "youtube" -> R.drawable.ic_brand_youtube; "terminal" -> R.drawable.ic_terminal;
            "files" -> R.drawable.ic_folder; else -> R.drawable.ic_deck_calculator },
        when (app.id) { "browser" -> Color(0xFF8AB4F8); "youtube" -> Color(0xFFFF4555); "github" -> Color(0xFFF0F3FA); "terminal" -> Mint; else -> Violet }, true, stringResource(R.string.ui_open_on_pc)) { model.launch(app.id) } }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.deck_title), style = if (dashboardColumns != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (dashboardColumns == null) Text(stringResource(R.string.deck_note), style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Pill(stringResource(if (!state.online) R.string.ui_offline else if (state.busy) R.string.deck_sending else R.string.deck_usb), if (state.online) Mint else Amber)
        }
        val visible = actions
        val width = LocalConfiguration.current.screenWidthDp
        val fontScale = LocalDensity.current.fontScale
        val columns = dashboardColumns ?: when { fontScale > 1.6f || width < 340 -> 1; width >= 700 -> 4; else -> 3 }
        visible.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { action -> key(action.id) { DeckKey(action, ready, Modifier.weight(1f), dashboardColumns != null) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Violet)
        if (!state.online) Notice(stringResource(R.string.offline))
        if (visible.isEmpty()) Notice(stringResource(R.string.no_shortcuts), Violet)
    }
}

@Composable private fun DeckKey(action: DeckAction, ready: Boolean, modifier: Modifier, compact: Boolean = false) {
    val enabled = ready && action.available
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .95f else 1f, label = "deck press")
    val border by animateColorAsState(if (pressed) action.color else action.color.copy(alpha = if (enabled) .35f else .09f), label = "deck border")
    Surface(onClick = action.run, enabled = enabled, interactionSource = interaction,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }, shape = RoundedCornerShape(20.dp),
        color = CardSurface, border = BorderStroke(1.dp, border), shadowElevation = if (pressed) 0.dp else 4.dp) {
        Column(Modifier.fillMaxWidth().heightIn(min = if (compact) 100.dp else 142.dp)
            .background(Brush.verticalGradient(listOf(action.color.copy(alpha = if (enabled) .12f else .025f), Color.Transparent)))
            .padding(horizontal = 7.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterVertically)) {
            Icon(painterResource(action.icon), null, Modifier.size(32.dp), tint = if (enabled) action.color else Muted.copy(alpha = .45f))
            Text(action.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, color = if (enabled) Color.White else Muted)
            if (!compact) Text(action.status, style = MaterialTheme.typography.labelSmall, color = if (enabled) action.color.copy(alpha = .8f) else Muted.copy(alpha = .5f),
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}
