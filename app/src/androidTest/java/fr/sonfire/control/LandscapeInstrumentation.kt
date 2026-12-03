package fr.sonfire.control

import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.os.*
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import java.io.File
import java.util.UUID

/** Explicit runner: private fixture preferences and PixelCopy of the fixture window only. */
class LandscapeInstrumentation: Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val checks=mutableListOf<String>();val store="landscape_fixture_"+UUID.randomUUID();var code=0
        var model: ControlModel?=null
        fun main(block:()->Unit)=runOnMainSync(block)
        fun await(block:()->Boolean){val end=System.currentTimeMillis()+7000;while(!block() && System.currentTimeMillis()<end)Thread.sleep(70);check(block())}
        fun nodes(): List<AccessibilityNodeInfo> {
            if(Build.VERSION.SDK_INT>=33)uiAutomation.clearCache()
            fun walk(n: AccessibilityNodeInfo): List<AccessibilityNodeInfo> = listOf(n)+(0 until n.childCount).flatMap {n.getChild(it)?.let(::walk) ?: emptyList()}
            return uiAutomation.rootInActiveWindow?.let(::walk) ?: emptyList()
        }
        fun tapText(label:String) {
            await {nodes().any {it.text?.toString()==label}}
            val clickable=nodes().filter {it.text?.toString()==label}.firstNotNullOfOrNull {node->
                var n:AccessibilityNodeInfo?=node
                while(n!=null && !n.isClickable)n=n.parent
                n
            }
            check(requireNotNull(clickable).performAction(AccessibilityNodeInfo.ACTION_CLICK));waitForIdleSync();Thread.sleep(350)
        }
        fun tap(id: Int) = tapText(targetContext.getString(id))
        fun capture(name:String) {
            if (name == "settings") {
                val bitmap = requireNotNull(uiAutomation.takeScreenshot())
                File(targetContext.cacheDir, "landscape-settings-fixture.jpg").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)
                }
                bitmap.recycle()
                return
            }
            val a=requireNotNull(LandscapeFixtureActivity.current);val v=a.window.decorView
            val bitmap=Bitmap.createBitmap(v.width,v.height,Bitmap.Config.ARGB_8888);val latch=java.util.concurrent.CountDownLatch(1);var ok=false
            android.view.PixelCopy.request(a.window,bitmap,{ok=it==android.view.PixelCopy.SUCCESS;latch.countDown()},Handler(Looper.getMainLooper()))
            check(latch.await(5,java.util.concurrent.TimeUnit.SECONDS) && ok)
            File(targetContext.cacheDir,"landscape-$name-fixture.jpg").outputStream().use {bitmap.compress(Bitmap.CompressFormat.JPEG,85,it)};bitmap.recycle()
        }
        try {
            for ((tag, _) in appLanguages) {
                val config = android.content.res.Configuration(targetContext.resources.configuration)
                config.setLocales(android.os.LocaleList.forLanguageTags(tag))
                val translated = targetContext.createConfigurationContext(config)
                check(translated.getString(R.string.settings_language).isNotBlank())
                if (tag != "fr") check(translated.getString(R.string.settings_language) != targetContext.getString(R.string.settings_language))
                check(translated.getString(R.string.settings_seconds, 2).contains("2") ||
                    translated.getString(R.string.settings_seconds, 2).contains("٢"))
                if (tag == "ar") check(config.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL)
            }
            checks += "ten_language_resources_and_arabic_direction"
            targetContext.getSharedPreferences("fixture-display-settings", 0).edit().remove("language").commit()
            main {model=ControlModel(targetContext.applicationContext as Application,store);LandscapeFixtureActivity.model=model}
            startActivitySync(Intent(targetContext,LandscapeFixtureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            await {LandscapeFixtureActivity.current?.window?.decorView?.let {it.width>it.height}==true};waitForIdleSync();Thread.sleep(600)
            await {nodes().any {it.text?.toString()=="SONFIRE · PC DE TEST"}}
            var more = nodes().first { it.contentDescription?.toString() == targetContext.getString(R.string.ui_more) }
            while (!more.isClickable) more = requireNotNull(more.parent)
            check(more.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            waitForIdleSync()
            tap(R.string.settings_title)
            await { nodes().any { it.text?.toString() == targetContext.getString(R.string.settings_orientation) } }
            capture("settings")
            tap(R.string.settings_language_system)
            tapText("English")
            val languagePrefs = requireNotNull(LandscapeFixtureActivity.current).getSharedPreferences("display-settings", 0)
            check(languagePrefs.getString("language", "") == "en")
            tap(R.string.close)
            var languageMore = nodes().first { it.contentDescription?.toString() == targetContext.getString(R.string.ui_more) }
            while (!languageMore.isClickable) languageMore = requireNotNull(languageMore.parent)
            check(languageMore.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            waitForIdleSync()
            tap(R.string.settings_title)
            await { nodes().any { it.text?.toString() == "English" } }
            languagePrefs.edit().remove("language").commit()
            checks += "language_selection_persists_on_fixture"
            tap(R.string.settings_connection_tab)
            await { nodes().any { it.text?.toString() == targetContext.getString(R.string.settings_refresh) } }
            tap(R.string.settings_alerts)
            await { nodes().any { it.text?.toString() == targetContext.getString(R.string.settings_alert_explain) } }
            tap(R.string.settings_credits)
            await { nodes().any { it.text?.toString()?.startsWith("Application ") == true } }
            tap(R.string.close)
            checks += "settings_sections_navigation_and_close"
            val fixturePrefs = requireNotNull(LandscapeFixtureActivity.current).getSharedPreferences("display-settings", 0)
            main { fixturePrefs.edit().putInt("alerts", 1).putInt("alert-temperature", 50).apply() }
            await { nodes().any { it.contentDescription?.toString()?.endsWith("alertes du PC") == true } }
            main { fixturePrefs.edit().putInt("alerts", 0).apply() }
            await { nodes().none { it.contentDescription?.toString()?.endsWith("alertes du PC") == true } }
            checks += "temperature_alert_appears_and_disables_on_fixture"

            capture("overview");checks+="landscape_overview_with_synthetic_cpu_ram_gpu_and_four_disks"
            for((id,name) in listOf(R.string.tab_disks to "disks",R.string.tab_codex to "codex",R.string.tab_processes to "processes",R.string.tab_sensors to "sensors",R.string.tab_commands to "commands")){
                tap(id);capture(name);checks+="rail_navigation_$name"
                if (name == "sensors") {
                    for (label in listOf("Package", "Châssis", "Composite") + (0..7).map { "Core $it" }) {
                        check(nodes().any { it.text?.toString() == label && it.isVisibleToUser }) { "Sensor missing: $label" }
                    }
                    tapText("Package")
                    await { nodes().any { it.text?.toString() == "CPU · Package" && it.isVisibleToUser } }
                    tap(R.string.close)
                    main { LandscapeFixtureActivity.sensorOverflow = true }
                    await { nodes().any { it.contentDescription?.toString() == targetContext.getString(R.string.sensor_next_page) } }
                    var next = nodes().first { it.contentDescription?.toString() == targetContext.getString(R.string.sensor_next_page) }
                    while (!next.isClickable) next = requireNotNull(next.parent)
                    check(next.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                    waitForIdleSync()
                    check(nodes().none { it.text?.toString() == "Châssis" })
                    main { LandscapeFixtureActivity.sensorOverflow = false }
                    checks += "eleven_sensors_fit_detail_and_overflow_pages"
                }
                if (name == "processes") {
                    fun rowTop(name: String): Int {
                        val bounds = android.graphics.Rect()
                        nodes().first { it.text?.toString() == name && it.isVisibleToUser }.getBoundsInScreen(bounds)
                        return bounds.top
                    }
                    check(rowTop("Processus de test") < rowTop("Studio test"))
                    tap(R.string.memory_short)
                    check(rowTop("Studio test") < rowTop("Processus de test"))
                    checks += "landscape_process_order_switches_from_cpu_to_ram"
                }
                if (name == "disks") {
                    for (i in 1..4) check(nodes().any { it.text?.toString() == "Disque $i" && it.isVisibleToUser })
                    checks += "landscape_four_volumes_visible"
                }
                if (name == "codex") {
                    fun boundsOf(label: Int): android.graphics.Rect {
                        val node = nodes().first { it.text?.toString() == targetContext.getString(label) && it.isVisibleToUser }
                        return android.graphics.Rect().also(node::getBoundsInScreen)
                    }
                    val quotas = boundsOf(R.string.codex_quota)
                    val tokens = boundsOf(R.string.ui_tokens)
                    check(quotas.right <= tokens.left && quotas.top < tokens.bottom && tokens.top < quotas.bottom)
                    checks += "landscape_codex_quotas_and_tokens_side_by_side"
                    tapText(targetContext.getString(R.string.codex_period, 30))
                    fun previousDay() {
                        var node = nodes().first { it.contentDescription == targetContext.getString(R.string.codex_previous_day) }
                        while (!node.isClickable) node = requireNotNull(node.parent)
                        check(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                        waitForIdleSync()
                    }
                    previousDay()
                    await { nodes().any { it.text?.toString() == targetContext.getString(R.string.codex_missing_day) } }
                    previousDay()
                    await { nodes().any { it.text?.toString() == targetContext.getString(R.string.ui_exact_tokens, "0") } }
                    checks += "codex_daily_missing_and_reported_zero"
                }
                if(name=="commands") {
                    val viewport=android.graphics.Rect();requireNotNull(uiAutomation.rootInActiveWindow).getBoundsInScreen(viewport)
                    for(action in listOf(R.string.media_previous,R.string.media_next,R.string.mute,R.string.volume)) {
                        val label=targetContext.getString(action)
                        val node=requireNotNull(nodes().firstOrNull {it.contentDescription?.toString()==label}) {"Missing control: $label"}
                        val bounds=android.graphics.Rect();node.getBoundsInScreen(bounds)
                        check(node.isVisibleToUser && !bounds.isEmpty && viewport.contains(bounds)) {"Control clipped: $label $bounds"}
                    }
                    check(nodes().any {it.text?.toString()=="Calculatrice" && it.isVisibleToUser})
                    checks+="landscape_media_volume_and_six_app_keys_fit_viewport"
                }
            }
            tap(R.string.tab_overview)
            main {LandscapeFixtureActivity.online=false};waitForIdleSync();Thread.sleep(250)
            check(nodes().none {it.text?.toString()=="24 %"});capture("offline");checks+="offline_fixture_clears_live_metrics"
            main {LandscapeFixtureActivity.online=true;LandscapeFixtureActivity.fontScale=1.5f};waitForIdleSync();Thread.sleep(350)
            tap(R.string.tab_disks);capture("large-font");checks+="large_font_rail_remains_operable"
            main {LandscapeFixtureActivity.fontScale=1f;LandscapeFixtureActivity.current!!.requestedOrientation=android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
            await {LandscapeFixtureActivity.current?.let {it.lifecycle.currentState==androidx.lifecycle.Lifecycle.State.RESUMED && it.window.decorView.height>it.window.decorView.width}==true}
            waitForIdleSync();Thread.sleep(600);tap(R.string.tab_overview);capture("portrait");checks+="portrait_navigation_after_rotation"
        } catch(t:Throwable) {code=1;checks+="FAIL ${t.javaClass.simpleName}: ${t.message} ${t.stackTrace.firstOrNull {it.className.startsWith("fr.sonfire")}}"}
        finally {main {LandscapeFixtureActivity.current?.finish();LandscapeFixtureActivity.model=null;LandscapeFixtureActivity.fontScale=1f;LandscapeFixtureActivity.online=true;model?.viewModelScope?.cancel()};targetContext.deleteSharedPreferences(store)}
        finish(code,Bundle().apply {putString("stream",(if(code==0)"PASS" else "FAIL")+" landscape checks: ${checks.size}\n"+checks.joinToString("\n")+"\n")})
    }
}
