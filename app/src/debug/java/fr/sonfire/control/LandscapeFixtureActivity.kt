package fr.sonfire.control

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Read-only synthetic PC. No agent connection or production preference store. */
class LandscapeFixtureActivity: ComponentActivity() {
    companion object {
        internal var current: LandscapeFixtureActivity? = null
        internal var model: ControlModel? = null
        internal var fontScale by mutableFloatStateOf(1f)
        internal var sensorOverflow by mutableStateOf(false)
        internal var online by mutableStateOf(true)
    }
    override fun getSharedPreferences(name: String, mode: Int): android.content.SharedPreferences =
        super.getSharedPreferences(if (name == "display-settings") "fixture-display-settings" else name, mode)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                ControlTheme { model?.let { Dashboard(it, fixture().copy(online = online)) } }
            }
        }
        current = this
    }
    override fun onDestroy() { if(current===this) current=null; super.onDestroy() }
}
private fun fixture(): ControlState {
    val disks=(1..4).map { DiskStat("fixture-$it", "Disque $it", "/fixture/$it", "ext4", it==1, 1000000000000, 400000000000, 600000000000, 120000, 64000, 2.0) }
    val sensorData = org.json.JSONObject("""{"sensors":[{"name":"CPU · Package","value":53,"unit":"°C","critical":95},{"name":"Carte mère · Châssis","value":1240,"unit":"RPM"}]}""")
    val sensorRows = sensorData.getJSONArray("sensors")
    for (i in 0..7) sensorRows.put(org.json.JSONObject().put("name", "CPU · Core $i").put("value", 40 + i).put("unit", "°C").put("critical", 95))
    sensorRows.put(org.json.JSONObject().put("name","NVMe · Composite").put("value",32).put("unit","°C"))
    if (LandscapeFixtureActivity.sensorOverflow) for (i in 1..30) sensorRows.put(org.json.JSONObject().put("name", "Extra · Probe $i").put("value",30).put("unit","°C"))
    val snapshot=Snapshot(pc="SONFIRE · PC DE TEST", cpu=24, ramUsed=12000000000, ramTotal=32000000000, diskUsed=400000000000, diskTotal=1000000000000,
        volume=45, muted=false, gpuName="GPU de test", gpuUsage=38, gpuTemperature=52,
        apps=listOf(Shortcut("browser","Chrome"),Shortcut("terminal","Terminal"),Shortcut("files","Fichiers"),Shortcut("github","GitHub"),Shortcut("youtube","YouTube"),Shortcut("calculator","Calculatrice")),
        disks=disks, disksStatus="available", codex=CodexStat("available",null,listOf(QuotaWindow("5h",23.0,300,null),QuotaWindow("7j",41.0,10080,null)),1234567,"2026-11-07",12345, mapOf(java.time.LocalDate.parse("2026-11-05") to 0L, java.time.LocalDate.parse("2026-11-07") to 12345L)),
        extended=sensorData, sampledAt=null, processes=listOf(PcProcess(42,"Processus de test",123,123000000,3.0,false), PcProcess(43,"Studio test",124,450000000,1.0,true)), processTotal=2, processesAvailable=true,
        media=MediaStat("available",listOf("fixture"),"fixture","Paused","Piste de démonstration","SonFire",emptyList(),"available"))
    return ControlState(paired=true,online=true,snapshot=snapshot,history=listOf(12,18,32,25,17,24,29,20,24), samples=(0..20).map { MonitorSample(it * 2000L, 24 + it % 8, 38, 52, 12000L, 3000L) })
}
