package io.github.dovecoteescapee.byedpi.activities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import io.github.dovecoteescapee.byedpi.data.FAILED_BROADCAST
import io.github.dovecoteescapee.byedpi.data.START_ACTION
import io.github.dovecoteescapee.byedpi.data.STARTED_BROADCAST
import io.github.dovecoteescapee.byedpi.data.STOP_ACTION
import io.github.dovecoteescapee.byedpi.data.STOPPED_BROADCAST
import io.github.dovecoteescapee.byedpi.services.ByeDpiVpnService
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import java.util.Locale
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean

private val Navy = Color(0xFF080D1A)
private val Panel = Color(0xFF111E33)
private val Cyan = Color(0xFF48D9FF)
private val Muted = Color(0xFF9BABC2)

private data class Probe(val service: String, val host: String, val path: String = "/")
private data class Candidate(val args: String)
private data class ProbeResult(val service: String, val host: String, val ok: Boolean, val ms: Long)
private data class CandidateResult(val number: Int, val args: String, val passed: Int, val total: Int, val ms: Long, val details: List<ProbeResult>)

private val serviceProbes = mapOf(
    "YouTube" to listOf(
        Probe("YouTube", "www.youtube.com", "/generate_204"),
        Probe("YouTube", "youtube.com", "/"),
        Probe("YouTube", "m.youtube.com", "/"),
        Probe("YouTube", "youtubei.googleapis.com", "/"),
        Probe("YouTube", "www.youtube-nocookie.com", "/"),
        Probe("YouTube", "youtu.be", "/"),
        Probe("YouTube", "i.ytimg.com", "/"),
        Probe("YouTube", "yt3.ggpht.com", "/"),
        Probe("YouTube", "googlevideo.com", "/"),
        Probe("YouTube", "www.googlevideo.com", "/"),
        Probe("YouTube", "youtube.googleapis.com", "/"),
        Probe("YouTube", "youtube.com", "/s/player"),
        Probe("YouTube", "music.youtube.com", "/"),
        Probe("YouTube", "studio.youtube.com", "/"),
        Probe("YouTube", "accounts.google.com", "/")
    ),
    "Telegram" to listOf(
        Probe("Telegram", "telegram.org"), Probe("Telegram", "www.telegram.org"),
        Probe("Telegram", "t.me"), Probe("Telegram", "telegram.me"),
        Probe("Telegram", "web.telegram.org"), Probe("Telegram", "webk.telegram.org"),
        Probe("Telegram", "webz.telegram.org"), Probe("Telegram", "api.telegram.org"),
        Probe("Telegram", "core.telegram.org"), Probe("Telegram", "desktop.telegram.org"),
        Probe("Telegram", "translations.telegram.org"), Probe("Telegram", "updates.telegram.org"),
        Probe("Telegram", "venus.web.telegram.org"), Probe("Telegram", "pluto.web.telegram.org"),
        Probe("Telegram", "flora.web.telegram.org")
    ),
    "Discord" to listOf(
        Probe("Discord", "discord.com"), Probe("Discord", "www.discord.com"),
        Probe("Discord", "discord.gg"), Probe("Discord", "discordapp.com"),
        Probe("Discord", "cdn.discordapp.com"), Probe("Discord", "media.discordapp.net"),
        Probe("Discord", "gateway.discord.gg"), Probe("Discord", "status.discord.com"),
        Probe("Discord", "discordstatus.com"), Probe("Discord", "support.discord.com"),
        Probe("Discord", "discord.dev"), Probe("Discord", "discord.new"),
        Probe("Discord", "canary.discord.com"), Probe("Discord", "ptb.discord.com"),
        Probe("Discord", "discord.gift")
    )
)

private fun makeCandidates(): List<Candidate> {
    val positions = listOf("1", "2", "3", "5", "7", "9", "11", "13", "1+s", "3+s", "5+s", "1+h", "3+h")
    val generated = linkedSetOf<String>()
    for (p in positions) generated += "--split $p"
    for (p in positions) generated += "--disorder $p"
    for (p in positions) generated += "--tlsrec $p"
    for (p in positions) generated += "--oob $p"
    for (p in positions) generated += "--disoob $p"
    for (p in positions) generated += "--fake $p --ttl 8"
    for (p in positions) generated += "--split $p --disorder ${if (p.endsWith("+s")) "5+s" else "5"}"
    for (p in positions) generated += "--auto=torst --timeout 3 --tlsrec $p"
    // Stable additional valid variations; no profile presets are exposed to the user.
    for (p in positions) generated += "--round 1 --split $p"
    for (p in positions) generated += "--proto tls --tlsrec $p"
    return generated.take(100).map { Candidate(it) }
}

class MainActivity : ComponentActivity() {
    private val runningState = mutableStateOf(false)
    private val scanningState = mutableStateOf(false)
    private val scanMessage = mutableStateOf("")
    private val resultsState = mutableStateOf<List<CandidateResult>>(emptyList())
    @Volatile private var pendingArgs = ""
    private val scanGuard = AtomicBoolean(false)
    private var permissionForScan = false
    private val signalLock = Object()
    @Volatile private var lastSignal: String? = null

    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            if (permissionForScan) { permissionForScan = false; runScan() } else startVpn()
        } else {
            permissionForScan = false
            Toast.makeText(this, "Разрешение VPN не выдано", Toast.LENGTH_SHORT).show()
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                STARTED_BROADCAST -> { runningState.value = true; signal(STARTED_BROADCAST) }
                STOPPED_BROADCAST -> { runningState.value = false; signal(STOPPED_BROADCAST) }
                FAILED_BROADCAST -> { runningState.value = false; signal(FAILED_BROADCAST) }
            }
        }
    }

    private fun signal(value: String) = synchronized(signalLock) { lastSignal = value; signalLock.notifyAll() }
    private fun resetSignal() = synchronized(signalLock) { lastSignal = null }
    private fun awaitSignal(vararg expected: String, timeoutMs: Long = 10000L) {
        val until = System.currentTimeMillis() + timeoutMs
        synchronized(signalLock) {
            while (lastSignal !in expected) {
                if (lastSignal == FAILED_BROADCAST) error("ByeDPI не смог запуститься")
                val left = until - System.currentTimeMillis()
                if (left <= 0) error("Истекло время ожидания ответа VPN-службы")
                signalLock.wait(left)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        pendingArgs = prefs.getString("byedpi_cmd_args", "--disorder 1") ?: "--disorder 1"
        setContent {
            var english by remember { mutableStateOf(Locale.getDefault().language != "ru") }
            var screen by remember { mutableStateOf("home") }
            var selectedServices by remember { mutableStateOf(setOf("YouTube", "Telegram", "Discord")) }
            var expanded by remember { mutableStateOf<Int?>(null) }
            MaterialTheme(colorScheme = darkColorScheme(background = Navy, surface = Panel, primary = Cyan, onBackground = Color.White, onSurface = Color.White)) {
                Surface(Modifier.fillMaxSize(), color = Navy) {
                    when (screen) {
                        "finder" -> FinderScreen(
                            english, scanningState.value, scanMessage.value, resultsState.value,
                            selectedServices, { selectedServices = it }, { screen = "home" },
                            { beginScan(selectedServices) }, expanded, { expanded = if (expanded == it) null else it },
                            { args -> applyArgs(args); screen = "home" }
                        )
                        "settings" -> SettingsScreen({ screen = "home" })
                        else -> HomeScreen(
                            english, runningState.value, { english = !english },
                            { if (runningState.value) stopVpn() else requestVpn(pendingArgs) },
                            { screen = "finder" }, { screen = "settings" }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply { addAction(STARTED_BROADCAST); addAction(STOPPED_BROADCAST); addAction(FAILED_BROADCAST) }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    override fun onStop() { runCatching { unregisterReceiver(receiver) }; super.onStop() }

    private fun saveArgs(args: String) {
        pendingArgs = args
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val configuredPort = prefs.getString("byedpi_proxy_port", "1080")?.toIntOrNull() ?: 1080
        val withoutPort = args.replace(Regex("(?i)(--port|-p)\\s+\\S+"), "").trim()
        val finalArgs = "$withoutPort --port $configuredPort".trim()
        pendingArgs = finalArgs
        prefs.edit()
            .putString("byedpi_mode", "vpn")
            .putBoolean("byedpi_enable_cmd_settings", true)
            .putString("byedpi_cmd_args", finalArgs)
            .apply()
    }
    private fun applyArgs(args: String) {
        saveArgs(args)
        Toast.makeText(this, "Аргументы сохранены", Toast.LENGTH_SHORT).show()
    }
    private fun requestVpn(args: String) {
        saveArgs(args)
        val consent = VpnService.prepare(this)
        if (consent == null) startVpn() else vpnPermission.launch(consent)
    }
    private fun startVpn() { ContextCompat.startForegroundService(this, Intent(this, ByeDpiVpnService::class.java).setAction(START_ACTION)) }
    private fun stopVpn() { ContextCompat.startForegroundService(this, Intent(this, ByeDpiVpnService::class.java).setAction(STOP_ACTION)) }
    private fun beginScan(services: Set<String>) {
        servicesForScan = services
        if (services.isEmpty()) { scanMessage.value = "Выбери хотя бы один сервис"; return }
        if (scanningState.value) return
        val consent = VpnService.prepare(this)
        if (consent != null) { permissionForScan = true; vpnPermission.launch(consent) } else runScan(services)
    }
    private var servicesForScan: Set<String> = setOf("YouTube", "Telegram", "Discord")
    private fun runScan(services: Set<String> = servicesForScan) {
        servicesForScan = services
        if (services.isEmpty() || !scanGuard.compareAndSet(false, true)) return
        scanningState.value = true
        resultsState.value = emptyList()
        scanMessage.value = "Подготовка проверки…"
        Thread({
            val candidates = makeCandidates()
            val probes = services.flatMap { serviceProbes[it].orEmpty() }
            val results = mutableListOf<CandidateResult>()
            var engineRunning = false
            try {
                for ((index, candidate) in candidates.withIndex()) {
                    runOnUiThread { scanMessage.value = "Комбинация ${index + 1}/100 · запуск движка…" }
                    saveArgs(candidate.args)
                    if (engineRunning || runningState.value) {
                        resetSignal()
                        stopVpn()
                        awaitSignal(STOPPED_BROADCAST, timeoutMs = 8000L)
                        engineRunning = false
                    }
                    resetSignal()
                    startVpn()
                    awaitSignal(STARTED_BROADCAST, timeoutMs = 10000L)
                    engineRunning = true

                    // Все домены одной комбинации проверяются одновременно.
                    // Общий deadline ограничивает проверку ровно пятью секундами.
                    val strategyStartedNanos = System.nanoTime()
                    val deadline = strategyStartedNanos + TimeUnit.SECONDS.toNanos(5)
                    val pool = Executors.newFixedThreadPool(probes.size.coerceAtLeast(1))
                    val futures = probes.map { probe ->
                        pool.submit<ProbeResult> {
                            val tested = testViaSocks(probe.host, probe.path, deadline)
                            ProbeResult(probe.service, probe.host, tested.first, tested.second)
                        }
                    }
                    val details = MutableList(probes.size) { i ->
                        ProbeResult(probes[i].service, probes[i].host, false, 0L)
                    }
                    try {
                        for (i in futures.indices) {
                            val left = deadline - System.nanoTime()
                            if (left <= 0L) break
                            try {
                                details[i] = futures[i].get(left, TimeUnit.NANOSECONDS)
                            } catch (_: TimeoutException) {
                                break
                            } catch (_: Exception) {
                                // Сбой одного домена не мешает остальным.
                            }
                        }
                    } finally {
                        futures.forEach { if (!it.isDone) it.cancel(true) }
                        pool.shutdownNow()
                        pool.awaitTermination(250, TimeUnit.MILLISECONDS)
                    }

                    val passed = details.count { it.ok }
                    val successfulTimes = details.filter { it.ok }.map { it.ms }
                    val latency = if (successfulTimes.isEmpty()) Long.MAX_VALUE else successfulTimes.average().toLong()
                    val item = CandidateResult(index + 1, candidate.args, passed, probes.size, latency, details)
                    results += item
                    runOnUiThread {
                        resultsState.value = results.sortedWith(compareByDescending<CandidateResult> { it.passed }.thenBy { it.ms })
                        val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - strategyStartedNanos)
                        scanMessage.value = "Готово ${index + 1}/100 · успешно $passed/${probes.size} · ${elapsed} мс"
                    }

                    resetSignal()
                    stopVpn()
                    awaitSignal(STOPPED_BROADCAST, timeoutMs = 8000L)
                    engineRunning = false
                }

                val best = results.sortedWith(compareByDescending<CandidateResult> { it.passed }.thenBy { it.ms }).firstOrNull()
                if (best != null && best.passed > 0) {
                    saveArgs(best.args)
                    resetSignal()
                    startVpn()
                    awaitSignal(STARTED_BROADCAST, timeoutMs = 10000L)
                    engineRunning = true
                    runOnUiThread { scanMessage.value = "Завершено. Лучшая комбинация: ${best.passed}/${best.total}" }
                } else {
                    runOnUiThread { scanMessage.value = "Проверены все 100 комбинаций. Успешных подключений нет — текущие аргументы сохранены." }
                }
            } catch (e: Exception) {
                // Не оставляем зависший VPN и разрешаем безопасный повторный запуск.
                if (engineRunning) {
                    runCatching {
                        resetSignal()
                        stopVpn()
                        awaitSignal(STOPPED_BROADCAST, timeoutMs = 5000L)
                    }
                }
                runOnUiThread { scanMessage.value = "Ошибка проверки: ${e.message ?: "неизвестная ошибка"}. Можно запустить поиск повторно." }
            } finally {
                runOnUiThread { scanningState.value = false }
                scanGuard.set(false)
            }
        }, "ByeDPI-Strategy-Scan").start()
    }

    // The app is excluded from the VPN TUN, so probes explicitly use the local ByeDPI SOCKS5 proxy.
    private fun testViaSocks(host: String, path: String, deadlineNanos: Long): Pair<Boolean, Long> {
        val started = System.nanoTime()
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val port = prefs.getString("byedpi_proxy_port", "1080")?.toIntOrNull() ?: 1080
        var raw: Socket? = null
        var tls: SSLSocket? = null
        fun remainingMs(): Int {
            val left = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime()).toInt()
            if (left <= 0) throw SocketTimeoutException("Истекли 5 секунд проверки стратегии")
            return left.coerceAtLeast(1)
        }
        return try {
            val rawSocket = Socket()
            raw = rawSocket
            rawSocket.connect(InetSocketAddress("127.0.0.1", port), remainingMs())
            rawSocket.soTimeout = remainingMs()
            val out = rawSocket.getOutputStream()
            val input = rawSocket.getInputStream()
            out.write(byteArrayOf(0x05, 0x01, 0x00)); out.flush()
            val hello = ByteArray(2); readFully(input, hello)
            check(hello[0].toInt() == 5 && hello[1].toInt() == 0) { "SOCKS5 auth negotiation failed" }
            val hostBytes = host.toByteArray(Charsets.US_ASCII)
            val request = byteArrayOf(0x05, 0x01, 0x00, 0x03, hostBytes.size.toByte()) + hostBytes + byteArrayOf(0x01, 0xBB.toByte())
            out.write(request); out.flush()
            val head = ByteArray(4); readFully(input, head)
            check(head[1].toInt() == 0) { "SOCKS5 connect rejected" }
            val atyp = head[3].toInt() and 0xff
            val skip = when (atyp) { 1 -> 4; 4 -> 16; 3 -> input.read().also { check(it >= 0) }; else -> error("Invalid SOCKS address") }
            repeat(skip + 2) { check(input.read() >= 0) }
            val tlsSocket = (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(rawSocket, host, 443, true) as SSLSocket
            tls = tlsSocket
            tlsSocket.soTimeout = remainingMs()
            tlsSocket.startHandshake()
            tlsSocket.soTimeout = remainingMs()
            val requestText = "GET $path HTTP/1.1\r\nHost: $host\r\nUser-Agent: ByeByeDPI-Ultimate\r\nConnection: close\r\n\r\n"
            tlsSocket.outputStream.write(requestText.toByteArray(Charsets.US_ASCII)); tlsSocket.outputStream.flush()
            tlsSocket.soTimeout = remainingMs()
            val status = BufferedReader(InputStreamReader(tlsSocket.inputStream)).readLine().orEmpty()
            val code = status.split(" ").getOrNull(1)?.toIntOrNull() ?: 0
            (code in 200..499) to TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
        } catch (_: Exception) {
            false to TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
        } finally {
            runCatching { tls?.close() }; runCatching { raw?.close() }
        }
    }
    private fun readFully(input: java.io.InputStream, target: ByteArray) {
        var offset = 0
        while (offset < target.size) {
            val n = input.read(target, offset, target.size - offset)
            if (n < 0) error("Unexpected end of SOCKS response")
            offset += n
        }
    }
}

@Composable
private fun HomeScreen(english: Boolean, running: Boolean, onLanguage: () -> Unit, onStartStop: () -> Unit, onFinder: () -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0C1830), Navy, Color(0xFF080B14)))).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ByeByeDPI", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Настройки", tint = Cyan) }
            IconButton(onClick = onLanguage) { Icon(Icons.Default.Language, "Language", tint = Cyan) }
            Text(if (english) "EN" else "RU", color = Cyan)
        }
        Spacer(Modifier.weight(1f))
        Text(if (english) "Connection" else "Соединение", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(if (running) { if (english) "Connected" else "Подключено" } else { if (english) "Not connected" else "Не подключено" }, color = if (running) Cyan else Muted)
        Spacer(Modifier.height(30.dp))
        Button(onClick = onStartStop, modifier = Modifier.size(184.dp), shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFF174A52) else Color(0xFF102B50))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (running) Icons.Default.Stop else Icons.Default.PlayArrow, null, tint = Cyan, modifier = Modifier.size(64.dp))
                Text(if (running) "STOP" else "▶ START", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(32.dp))
        Card(Modifier.fillMaxWidth().clickable { onFinder() }, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (english) "Argument finder" else "Подбор аргументов", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(if (english) "Generate and test 100 combinations" else "Генерация и проверка 100 комбинаций", color = Muted, fontSize = 12.sp)
                }
                Text("›", color = Cyan, fontSize = 28.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("FREE • OPEN SOURCE", color = Color(0xFF71839D), fontSize = 10.sp, letterSpacing = 2.sp)
    }
}

@Composable
private fun FinderScreen(
    english: Boolean, scanning: Boolean, message: String, results: List<CandidateResult>,
    selected: Set<String>, onSelected: (Set<String>) -> Unit, onBack: () -> Unit,
    onStart: () -> Unit, expanded: Int?, onExpand: (Int) -> Unit, onApply: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().background(Navy).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Назад", tint = Cyan) }
            Column { Text(if (english) "Argument finder" else "Подбор аргументов", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold); Text("100 комбинаций · до 5 секунд на проверку каждой", color = Muted, fontSize = 12.sp) }
        }
        Text("ПРОВЕРЯТЬ СЕРВИСЫ", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        listOf("YouTube", "Telegram", "Discord").forEach { service ->
            Row(Modifier.fillMaxWidth().clickable { onSelected(if (service in selected) selected - service else selected + service) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = service in selected, onCheckedChange = { onSelected(if (it) selected + service else selected - service) }, enabled = !scanning)
                Text(service, color = Color.White)
                Spacer(Modifier.weight(1f))
                Text("15 адресов", color = Muted, fontSize = 11.sp)
            }
        }
        Button(onClick = onStart, enabled = !scanning && selected.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF124A70)), shape = RoundedCornerShape(13.dp)) {
            Text(if (scanning) "ПРОВЕРКА…" else "▶  НАЙТИ ЛУЧШИЕ АРГУМЕНТЫ", color = Color.White, fontWeight = FontWeight.Bold)
        }
        if (message.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(message, color = Cyan, fontSize = 12.sp) }
        if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cyan)
        Spacer(Modifier.height(8.dp))
        Text("РЕЗУЛЬТАТЫ", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f)) {
            items(results, key = { it.number }) { item ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(11.dp)) {
                        Row(Modifier.fillMaxWidth().clickable { onExpand(item.number) }, verticalAlignment = Alignment.CenterVertically) {
                            Text("${item.number}/100", color = Cyan, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(10.dp))
                            Text("${item.passed}/${item.total} успешно", color = Color.White, modifier = Modifier.weight(1f))
                            Text(if (item.ms == Long.MAX_VALUE) "—" else "${item.ms} мс", color = Muted, fontSize = 11.sp)
                            Text(if (expanded == item.number) "⌃" else "⌄", color = Cyan)
                        }
                        Text(item.args, color = Muted, fontSize = 10.sp)
                        if (expanded == item.number) {
                            item.details.forEach { d ->
                                Text("${if (d.ok) "✓" else "✕"} ${d.service} · ${d.host} · ${if (d.ok) "${d.ms} мс" else "ошибка"}", color = if (d.ok) Cyan else Color(0xFFFF8B8B), fontSize = 10.sp)
                            }
                            TextButton(onClick = { onApply(item.args) }) { Text("ПРИМЕНИТЬ ЭТУ КОМБИНАЦИЮ", color = Cyan) }
                        }
                    }
                }
            }
        }
        results.firstOrNull()?.let { best ->
            TextButton(onClick = { onApply(best.args) }, enabled = !scanning) { Text("ПРИМЕНИТЬ ЛУЧШИЙ РЕЗУЛЬТАТ", color = Cyan) }
        }
    }
}

@Composable
private fun SettingsScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var dns by remember { mutableStateOf(prefs.getString("dns_ip", "1.1.1.1") ?: "1.1.1.1") }
    var port by remember { mutableStateOf(prefs.getString("byedpi_proxy_port", "1080") ?: "1080") }
    var args by remember { mutableStateOf(prefs.getString("byedpi_cmd_args", "--disorder 1") ?: "--disorder 1") }
    Column(Modifier.fillMaxSize().background(Navy).verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Назад", tint = Cyan) }
            Text("Настройки ByeDPI", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(dns, { dns = it }, Modifier.fillMaxWidth(), label = { Text("DNS-сервер") }, supportingText = { Text("Например 1.1.1.1 или 8.8.8.8") })
        OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, Modifier.fillMaxWidth(), label = { Text("Локальный SOCKS5-порт") })
        OutlinedTextField(args, { args = it }, Modifier.fillMaxWidth(), label = { Text("Дополнительные аргументы ByeDPI") }, minLines = 3)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            val p = port.toIntOrNull()
            if (p == null || p !in 1..65535 || dns.isBlank()) {
                Toast.makeText(context, "Проверь DNS и порт", Toast.LENGTH_SHORT).show()
            } else {
                prefs.edit().putString("dns_ip", dns.trim()).putString("byedpi_proxy_port", port)
                    .putBoolean("byedpi_enable_cmd_settings", true)
                    .putString("byedpi_cmd_args", args.trim()).apply()
                Toast.makeText(context, "Настройки сохранены", Toast.LENGTH_SHORT).show()
                onBack()
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("СОХРАНИТЬ") }
        Text("Порт должен совпадать с параметром -p/--port в аргументах движка. DNS применяется к VPN-туннелю.", color = Muted, fontSize = 11.sp)
    }
}
