package fr.sonfire.control

import android.content.Intent
import android.util.Base64
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.Proxy
import java.net.URL
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory

internal object ControlPolicy {
    fun port(value: Int): Int { require(value in 1024..65535); return value }
    fun token(value: String): String { require(value.matches(Regex("[A-Za-z0-9_-]{40,128}"))); return value }
    fun volume(value: Int): Int { require(value in 0..100); return value }
    fun keepScreenOn(requested: Boolean) = requested
    fun process(pid: Int, ticks: Long) { require(pid > 1 && ticks > 0) }
    fun player(value: String): String { require(value.matches(Regex("[A-Za-z_][A-Za-z0-9_.-]{0,127}"))); return value }
    fun stream(id: Int, key: String) { require(id >= 0 && key.matches(Regex("[a-f0-9]{32}"))) }
    fun app(value: String): String { require(value in setOf("browser", "files", "calculator", "terminal", "github", "youtube")); return value }
}

internal class RequestFailure(val status: Int) : Exception()

internal class Session(token: String, certificate: String, port: Int) {
    private val token = ControlPolicy.token(token)
    private val port = ControlPolicy.port(port)
    private val pairedCertificate = certificate
    private val tls: SSLContext

    fun matches(token: String, certificate: String, port: Int): Boolean =
        this.token == token && pairedCertificate == certificate && this.port == port

    init {
        require(certificate.length in 100..8192)
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(
            ByteArrayInputStream(Base64.decode(certificate, Base64.DEFAULT))) as X509Certificate
        cert.checkValidity()
        val keys = KeyStore.getInstance(KeyStore.getDefaultType()).apply { load(null); setCertificateEntry("pc", cert) }
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(keys) }
        tls = SSLContext.getInstance("TLS").apply { init(null, trust.trustManagers, null) }
    }
    fun request(action: JSONObject? = null): JSONObject {
        val path = if (action == null) "status" else "action"
        val connection = URL("https://127.0.0.1:$port/v1/$path").openConnection(Proxy.NO_PROXY) as HttpsURLConnection
        try {
            connection.sslSocketFactory = tls.socketFactory
            // Keep the default hostname verifier: the certificate must cover 127.0.0.1.
            connection.connectTimeout = 3000; connection.readTimeout = if (action == null) 4000 else 10000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            if (action != null) {
                connection.requestMethod = "POST"; connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                val body = action.toString().toByteArray(Charsets.UTF_8)
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            if (status != 200) throw RequestFailure(status)
            val body = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size() + count <= 65536)
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            require(body.size <= 65536)
            return JSONObject(String(body, Charsets.UTF_8))
        } finally { connection.disconnect() }
    }
}

internal data class Shortcut(val id: String, val label: String)
internal data class DiskStat(val id: String, val name: String, val mount: String, val filesystem: String,
    val system: Boolean, val total: Long?, val used: Long?, val free: Long?,
    val readRate: Long?, val writeRate: Long?, val busy: Double?)
internal data class QuotaWindow(val name: String, val used: Double, val minutes: Long?, val resetsAt: Long?)
internal data class CodexStat(val status: String, val fetchedAt: Long?, val windows: List<QuotaWindow>,
    val lifetimeTokens: Long?, val latestDate: String?, val latestTokens: Long?, val daily: Map<java.time.LocalDate, Long> = emptyMap())

internal data class PcProcess(val pid: Int, val name: String, val startTicks: Long, val rss: Long, val cpu: Double?, val canClose: Boolean)
internal data class AudioStream(val id: Int, val key: String, val name: String, val volume: Int?)
internal data class MediaStat(val status: String, val players: List<String>, val selected: String?, val playback: String?,
    val title: String?, val artist: String?, val streams: List<AudioStream>, val streamsStatus: String)
internal data class Snapshot(
    val pc: String, val cpu: Int?, val ramUsed: Long, val ramTotal: Long, val diskUsed: Long, val diskTotal: Long,
    val volume: Int?, val muted: Boolean?, val gpuName: String?, val gpuUsage: Int?, val gpuTemperature: Int?, val apps: List<Shortcut>,
    val disks: List<DiskStat>, val disksStatus: String, val codex: CodexStat, val sampledAt: Long?,
    val processes: List<PcProcess>, val processTotal: Int?, val processesAvailable: Boolean, val media: MediaStat,
    val extended: JSONObject = JSONObject(),
) {
    companion object {
        fun parse(json: JSONObject): Snapshot {
            fun number(name: String) = if (json.isNull(name)) null else json.getDouble(name).toInt()
            val memory = json.getJSONObject("memory")
            val disk = json.getJSONObject("disk")
            val gpu = json.optJSONObject("gpu")
            val apps = json.getJSONArray("apps")
            fun JSONObject.nullableLong(key: String): Long? = if (isNull(key)) null else optLong(key)
            fun JSONObject.nullableText(key: String): String? = if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
            fun objects(array: org.json.JSONArray?) = if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optJSONObject(it) }
            val codex = json.optJSONObject("codex") ?: JSONObject()
            val windows = objects(codex.optJSONArray("windows")).map { QuotaWindow(it.optString("name", "Codex"),
                it.getDouble("usedPercent"), it.nullableLong("durationMinutes"), it.nullableLong("resetsAt")) }
            val disks = objects(json.optJSONArray("disks")).map { DiskStat(it.getString("id"), it.getString("name"),
                it.getString("mount"), it.getString("filesystem"), it.optBoolean("system"),
                it.nullableLong("total"), it.nullableLong("used"), it.nullableLong("free"),
                it.nullableLong("readBytesPerSecond"), it.nullableLong("writeBytesPerSecond"), if (it.isNull("busyPercent")) null else it.getDouble("busyPercent")) }
            val processRoot = json.optJSONObject("processes")
            val processes = objects(processRoot?.optJSONArray("items")).map { PcProcess(it.getInt("pid"), it.getString("name"),
                it.getLong("startTicks"), it.getLong("rss"), if (it.isNull("cpu")) null else it.getDouble("cpu"), it.optBoolean("canClose")) }
            val media = json.optJSONObject("media") ?: JSONObject()
            val players = media.optJSONArray("players")
            val streams = objects(media.optJSONArray("streams")).map { AudioStream(it.getInt("id"), it.getString("key"), it.getString("name"),
                if (it.isNull("volume")) null else it.getInt("volume")) }
            return Snapshot(json.getString("pc"), number("cpu"), memory.getLong("used"), memory.getLong("total"),
                disk.getLong("used"), disk.getLong("total"), number("volume"),
                if (json.isNull("muted")) null else json.getBoolean("muted"), gpu?.getString("name"),
                gpu?.getDouble("usage")?.toInt(), gpu?.getDouble("temperature")?.toInt(),
                (0 until apps.length()).map { apps.getJSONObject(it) }.map { Shortcut(ControlPolicy.app(it.getString("id")), it.getString("label")) },
                disks, json.optString("disksStatus", "not_reported"),
                CodexStat(codex.optString("status", "not_reported"), codex.nullableLong("fetchedAt"), windows,
                    codex.nullableLong("lifetimeTokens"), codex.nullableText("latestDate"), codex.nullableLong("latestTokens"),
                    objects(codex.optJSONArray("daily")).mapNotNull { row ->
                        val day = runCatching { java.time.LocalDate.parse(row.optString("date")) }.getOrNull()
                        val tokens = row.nullableLong("tokens")
                        if (day != null && tokens != null && tokens >= 0) day to tokens else null
                    }.toMap()),
                json.nullableLong("sampledAt"), processes, processRoot?.nullableLong("total")?.toInt(),
                processRoot != null && !processRoot.optBoolean("unavailable"),
                MediaStat(media.optString("status", "not_reported"), if (players == null) emptyList() else (0 until players.length()).map { players.getString(it) },
                    media.nullableText("selected"), media.nullableText("playback"), media.nullableText("title"), media.nullableText("artist"), streams, media.optString("streamsStatus", "unavailable")), json.optJSONObject("extended") ?: JSONObject())
        }
    }
}

internal data class MonitorSample(val time: Long, val cpu: Int?, val gpu: Int?, val temperature: Int?, val download: Long?, val upload: Long?)

internal data class ControlState(val paired: Boolean = false, val online: Boolean = false, val snapshot: Snapshot? = null,
    val history: List<Int> = emptyList(), val busy: Boolean = false, val message: Int? = null,
    val keepAwake: Boolean = true, val samples: List<MonitorSample> = emptyList(),
    val pairingConfirmationRequired: Boolean = false)

internal class ControlModel(application: Application, storeName: String) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, "control-ui")
    private val preferences = application.getSharedPreferences(storeName, Context.MODE_PRIVATE)
    private fun emptyState() = ControlState(keepAwake = preferences.getBoolean("keep_awake", true))
    private val mutable = MutableStateFlow(emptyState())
    val state = mutable.asStateFlow()
    private var session: Session? = null
    private val pairingApproval = PairingApproval<Session>()
    private var polling: Job? = null
    private var action: Job? = null
    private var foreground = false

    fun pair(intent: Intent) {
        if (!intent.hasExtra("token")) return
        try {
            if (mutable.value.pairingConfirmationRequired) return
            val token = intent.getStringExtra("token").orEmpty()
            val certificate = intent.getStringExtra("certificate").orEmpty()
            val port = intent.getIntExtra("port", 18765)
            if (session?.matches(token, certificate, port) == true) return
            if (pairingApproval.offer(Session(token, certificate, port))) {
                mutable.value = mutable.value.copy(pairingConfirmationRequired = true)
            }
        } catch (_: Exception) {
            if (session == null) mutable.value = mutable.value.copy(message = R.string.pairing_invalid)
        } finally {
            intent.removeExtra("token")
            intent.removeExtra("certificate")
            intent.removeExtra("port")
        }
    }

    fun acceptPairing() {
        val candidate = pairingApproval.accept() ?: return
        disconnect()
        session = candidate
        mutable.value = emptyState().copy(paired = true)
        if (foreground) start()
    }

    fun rejectPairing() {
        pairingApproval.reject()
        mutable.value = mutable.value.copy(pairingConfirmationRequired = false)
    }
    fun start() {
        foreground = true
        if (polling?.isActive == true || session == null) return
        val current = session!!
        polling = viewModelScope.launch {
            while (isActive && session === current) {
                try {
                    val data = withContext(Dispatchers.IO) { Snapshot.parse(current.request()) }
                    ensureActive()
                    mutable.value = mutable.value.copy(online = true, snapshot = data,
                        samples = (mutable.value.samples + MonitorSample(android.os.SystemClock.elapsedRealtime(), data.cpu, data.gpuUsage, data.gpuTemperature, data.networkRate("download"), data.networkRate("upload"))).filter { android.os.SystemClock.elapsedRealtime() - it.time <= 300000 },
                        history = (mutable.value.history + listOfNotNull(data.cpu)).takeLast(40),
                        message = mutable.value.message.takeUnless { it == R.string.offline })
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { mutable.value = mutable.value.copy(online = false, message = R.string.offline) }
                delay(getApplication<Application>().getSharedPreferences("display-settings", 0).getInt("interval", 2).coerceIn(1,5) * 1000L)
            }
        }
    }
    fun reconnect() { stop(); start() }
    fun stop() { foreground = false; polling?.cancel(); polling = null; mutable.value = mutable.value.copy(online = false) }
    fun disconnect() {
        pairingApproval.reject()
        polling?.cancel(); polling = null; action?.cancel(); action = null; session = null
        mutable.value = emptyState()
    }
    fun keepAwake(value: Boolean) { preferences.edit().putBoolean("keep_awake", value).apply(); mutable.value = mutable.value.copy(keepAwake = value) }
    fun terminate(process: PcProcess) {
        ControlPolicy.process(process.pid, process.startTicks)
        if (process.canClose) execute(JSONObject().put("action", "terminate_process").put("pid", process.pid).put("startTicks", process.startTicks), R.string.process_signal_sent)
    }
    fun selectPlayer(player: String) { execute(JSONObject().put("action", "select_player").put("player", ControlPolicy.player(player))) }
    fun media(player: String, command: String) {
        require(command in setOf("play_pause", "previous", "next"))
        execute(JSONObject().put("action", "media").put("player", ControlPolicy.player(player)).put("command", command))
    }
    fun streamVolume(stream: AudioStream, value: Int) {
        ControlPolicy.stream(stream.id, stream.key)
        execute(JSONObject().put("action", "stream_volume").put("id", stream.id).put("key", stream.key).put("value", ControlPolicy.volume(value)))
    }
    fun audioOutput(id: String) { execute(JSONObject().put("action", "audio_output").put("output", id)) }
    fun systemCommand(operation: String) {
        require(operation in listOf("lock", "suspend", "poweroff"))
        execute(JSONObject().put("action", "system").put("operation", operation).put("confirmed", true))
    }
    fun dismiss() { mutable.value = mutable.value.copy(message = null) }
    fun volume(value: Int) { execute(JSONObject().put("action", "volume").put("value", ControlPolicy.volume(value))) }
    fun refreshCodex() { execute(JSONObject().put("action", "refresh_codex"), R.string.codex_refresh_requested) }
    fun mute() { execute(JSONObject().put("action", "mute")) }
    fun launch(id: String) { execute(JSONObject().put("action", "launch").put("app", ControlPolicy.app(id))) }
    private fun execute(body: JSONObject, successMessage: Int = R.string.command_ok) {
        val current = session ?: return
        if (!mutable.value.online || mutable.value.busy) return
        mutable.value = mutable.value.copy(busy = true)
        action = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { current.request(body) }
                ensureActive()
                if (session === current) mutable.value = mutable.value.copy(message = successMessage)
            } catch (cancel: CancellationException) { throw cancel }
            catch (failure: RequestFailure) { if (session === current) mutable.value = mutable.value.copy(message = if (failure.status == 409) R.string.process_changed else R.string.command_failed) }
            catch (_: Exception) { if (session === current) mutable.value = mutable.value.copy(message = R.string.command_failed) }
            finally { if (session === current) mutable.value = mutable.value.copy(busy = false) }
        }
    }
}


internal fun Snapshot.networkRate(field: String): Long? {
    val array = extended.optJSONArray("network") ?: return null
    val rows = (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    val row = rows.firstOrNull { it.optString("name") == "wlo1" } ?: rows.firstOrNull() ?: return null
    return if (row.isNull(field)) null else row.optLong(field)
}
