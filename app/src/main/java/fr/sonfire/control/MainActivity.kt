package fr.sonfire.control

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: android.content.Context) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            super.attachBaseContext(base)
        } else {
            val language = base.getSharedPreferences("display-settings", 0).getString("language", "").orEmpty()
            if (language.isEmpty()) super.attachBaseContext(base)
            else {
                val config = android.content.res.Configuration(base.resources.configuration)
                config.setLocales(android.os.LocaleList.forLanguageTags(language))
                super.attachBaseContext(base.createConfigurationContext(config))
            }
        }
    }
    private val displayPrefs by lazy { getSharedPreferences("display-settings", 0) }
    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "language") {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                getSystemService(android.app.LocaleManager::class.java).applicationLocales =
                    android.os.LocaleList.forLanguageTags(displayPrefs.getString("language", "").orEmpty())
            } else recreate()
        } else applyDisplay()
    }
    private fun applyDisplay() {
        val orientation = when (displayPrefs.getInt("orientation", 0)) {
            1 -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            2 -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (requestedOrientation != orientation) requestedOrientation = orientation
        window.attributes = window.attributes.apply {
            screenBrightness = displayPrefs.getInt("brightness", -1).let { if (it < 0) -1f else it / 100f }
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (displayPrefs.getBoolean("immersive", true)) hide(WindowInsetsCompat.Type.systemBars())
            else show(WindowInsetsCompat.Type.systemBars())
        }
    }
    override fun onDestroy() { displayPrefs.unregisterOnSharedPreferenceChangeListener(listener); super.onDestroy() }
    private val model by viewModels<ControlModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            displayPrefs.edit().putString("language", getSystemService(android.app.LocaleManager::class.java).applicationLocales.toLanguageTags()).apply()
        }
        displayPrefs.registerOnSharedPreferenceChangeListener(listener)
        applyDisplay()
        model.pair(intent)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { state ->
                    if (ControlPolicy.keepScreenOn(state.keepAwake)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
        setContent {
            ControlTheme {
                val state by model.state.collectAsState()
                Dashboard(model)
                if (state.pairingConfirmationRequired) {
                    AlertDialog(
                        onDismissRequest = model::rejectPairing,
                        title = { Text(stringResource(R.string.pairing_confirm_title)) },
                        text = { Text(stringResource(R.string.pairing_confirm_body)) },
                        confirmButton = {
                            TextButton(onClick = model::acceptPairing) {
                                Text(stringResource(R.string.pairing_confirm_accept))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = model::rejectPairing) {
                                Text(stringResource(R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); model.pair(intent) }
    override fun onStart() { super.onStart(); model.start() }
    override fun onStop() { model.stop(); window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); super.onStop() }
}

