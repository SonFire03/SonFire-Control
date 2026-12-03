package fr.sonfire.control

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

internal val appLanguages = linkedMapOf(
    "fr" to "Français", "en" to "English", "zh-CN" to "简体中文",
    "ja" to "日本語", "hi" to "हिन्दी", "ru" to "Русский",
    "ar" to "العربية", "de" to "Deutsch", "es" to "Español", "pt" to "Português"
)

@Composable internal fun LanguageChoice() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("display-settings", 0) }
    var language by remember { mutableStateOf(prefs.getString("language", "").orEmpty()) }
    var expanded by remember { mutableStateOf(false) }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "language") language = prefs.getString("language", "").orEmpty()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    Surface(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(),
        color = Violet.copy(alpha = .10f), shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BadgeIcon(R.drawable.ic_language, Violet, 38)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.settings_language), color = Muted, style = MaterialTheme.typography.labelLarge)
                Text(appLanguages[language] ?: stringResource(R.string.settings_language_system), style = MaterialTheme.typography.titleMedium)
            }
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(18.dp), tint = Violet)
        }
    }
    if (expanded) androidx.compose.ui.window.Dialog(onDismissRequest = { expanded = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(.88f).heightIn(max = 480.dp), shape = MaterialTheme.shapes.large, color = Background) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_language), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton({ expanded = false }) { Text(stringResource(R.string.close)) }
                }
                val choices = linkedMapOf("" to stringResource(R.string.settings_language_system)) + appLanguages
                LazyVerticalGrid(columns = GridCells.Adaptive(210.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(choices.entries.toList(), key = { it.key }) { (tag, label) ->
                        val selected = language == tag
                        Surface(onClick = {
                            expanded = false
                            language = tag
                            prefs.edit().putString("language", tag).apply()
                        }, color = if (selected) Violet.copy(alpha = .18f) else CardSurface, shape = MaterialTheme.shapes.medium) {
                            Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.titleMedium)
                                    if (tag.isNotEmpty()) Text(java.util.Locale.forLanguageTag(tag).getDisplayLanguage(context.resources.configuration.locales[0]),
                                        color = Muted, style = MaterialTheme.typography.labelSmall)
                                }
                                RadioButton(selected, onClick = null)
                            }
                        }
                    }
                }
            }
        }
    }
}
