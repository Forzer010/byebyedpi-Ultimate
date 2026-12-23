package io.github.dovecoteescapee.byedpi.activities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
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
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val Navy = Color(0xFF080D1A)
private val Panel = Color(0xFF111E33)
private val Cyan = Color(0xFF48D9FF)
private val Muted = Color(0xFF9BABC2)

private data class Strategy(
    val id: String,
    val name: String,
    val description: String,
    val args: String
)

private val strategies = listOf(
    Strategy("auto", "Автоматический", "Автоматические приёмы ByeDPI.", "--auto=torst --timeout 3 --tlsrec 3+s"),
    Strategy("disorder", "Disorder", "Меняет порядок отправки частей запроса.", "--disorder 1"),
    Strategy("split-disorder", "Split + Disorder", "Разделяет запрос и меняет порядок частей.", "--split 1+s --disorder 3+s"),
    Strategy("tlsrec", "TLS record", "Разделяет TLS ClientHello на отдельные записи.", "--tlsrec 3+s"),
    Strategy("fake", "Fake", "Добавляет поддельный фрагмент перед исходным запросом.", "--fake -1")
)

class MainActivity : ComponentActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingArgs = strategies.first().args
    private var permissionForScan = false
    private val runningState = mutableStateOf(false)
    private val scanningState = mutableStateOf(false)
    private val scanMessage = mutableStateOf("")
    private val selectedState = mutableStateOf("auto")

    private val serviceSignalLock = java.lang.Object()
    @Volatile private var lastServiceSignal: String? = null

    private fun signalServiceState(action: String) {
        synchronized(serviceSignalLock) {
            lastServiceSignal = action
            serviceSignalLock.notifyAll()
        }
    }

    private fun resetServiceSignal() {
        synchronized(serviceSignalLock) { lastServiceSignal = null }
    }

    private fun awaitServiceState(timeoutMs: Long, vararg expected: String): String {
        val deadline = System.currentTimeMillis() + timeoutMs
        synchronized(serviceSignalLock) {
            while (true) {
                val signal = lastServiceSignal
                if (signal == FAILED_BROADCAST) {
                    throw IllegalStateException("VPN-служба сообщила об ошибке")
                }
                if (signal != null && expected.contains(signal)) return signal
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0L) {
                    throw IllegalStateException("VPN-служба не подтвердила запуск или остановку")
                }
                serviceSignalLock.wait(remaining)
            }
        }
    }

    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            if (permissionForScan) {
                permissionForScan = false
                runStrategyScan()
            } else {
                startVpnService()
            }
        } else {
            permissionForScan = false
            Toast.makeText(this, "Разрешение VPN не выдано", Toast.LENGTH_SHORT).show()
        }
    }

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                STARTED_BROADCAST -> {
                    runningState.value = true
                    signalServiceState(STARTED_BROADCAST)
                }
                STOPPED_BROADCAST -> {
                    runningState.value = false
                    signalServiceState(STOPPED_BROADCAST)
                }
                FAILED_BROADCAST -> {
                    runningState.value = false
                    signalServiceState(FAILED_BROADCAST)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        pendingArgs = prefs.getString("byedpi_cmd_args", strategies.first().args) ?: strategies.first().args
        selectedState.value = prefs.getString("ultimate_selected_strategy", "auto") ?: "auto"

        setContent {
            val running by runningState
            val scanning by scanningState
            val message by scanMessage
            val selected by selectedState
            var english by remember { mutableStateOf(Locale.getDefault().language != "ru") }
            var picker by remember { mutableStateOf(false) }

            MaterialTheme(colorScheme = darkColorScheme(
                background = Navy, surface = Panel, primary = Cyan,
                onBackground = Color.White, onSurface = Color.White
            )) {
                Surface(Modifier.fillMaxSize(), color = Navy) {
                    if (picker) {
                        StrategyScreen(
                            selectedId = selected,
                            currentArgs = pendingArgs,
                            scanning = scanning,
                            scanMessage = message,
                            onSelect = { selectedState.value = it },
                            onBack = { picker = false },
                            onApply = { id, args ->
                                selectedState.value = id
                                pendingArgs = args
                                saveCommand(args, id)
                                picker = false
                                Toast.makeText(this, "Профиль применён при следующем запуске", Toast.LENGTH_SHORT).show()
                            },
                            onAutoScan = { beginStrategyScan() }
                        )
                    } else {
                        HomeScreen(
                            english = english, running = running,
                            onLanguage = { english = !english },
                            onStartStop = {
                                if (running) stopVpnService() else requestVpn(pendingArgs)
                            },
                            onOpenPicker = { picker = true }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(STARTED_BROADCAST)
            addAction(STOPPED_BROADCAST)
            addAction(FAILED_BROADCAST)
        }
        ContextCompat.registerReceiver(this, statusReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        runCatching { unregisterReceiver(statusReceiver) }
        super.onStop()
    }

    private fun saveCommand(args: String, id: String = selectedState.value) {
        PreferenceManager.getDefaultSharedPreferences(this).edit()
            .putString("byedpi_mode", "vpn")
            .putBoolean("byedpi_enable_cmd_settings", true)
            .putString("byedpi_cmd_args", args)
            .putString("ultimate_selected_strategy", id)
            .apply()
    }

    private fun requestVpn(args: String) {
        pendingArgs = args
        saveCommand(args)
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent == null) startVpnService() else vpnPermission.launch(prepareIntent)
    }

    private fun startVpnService() {
        val intent = Intent(this, ByeDpiVpnService::class.java).setAction(START_ACTION)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopVpnService() {
        val intent = Intent(this, ByeDpiVpnService::class.java).setAction(STOP_ACTION)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun beginStrategyScan() {
        if (scanningState.value) return
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            permissionForScan = true
            vpnPermission.launch(prepareIntent)
        } else {
            runStrategyScan()
        }
    }

    private fun runStrategyScan() {
        if (scanningState.value) return
        scanningState.value = true
        scanMessage.value = "Подготовка тестирования…"

        Thread {
            val results = mutableListOf<Triple<Strategy, Boolean, Long>>()
            var failureMessage: String? = null
            var best = strategies.first()

            try {
                if (runningState.value) {
                    mainHandler.post { scanMessage.value = "Остановка текущего профиля…" }
                    resetServiceSignal()
                    stopVpnService()
                    awaitServiceState(10_000L, STOPPED_BROADCAST)
                }

                for ((index, strategy) in strategies.withIndex()) {
                    mainHandler.post {
                        scanMessage.value = "Проверка ${index + 1}/${strategies.size}: ${strategy.name}"
                    }

                    saveCommand(strategy.args, strategy.id)
                    resetServiceSignal()
                    startVpnService()
                    awaitServiceState(15_000L, STARTED_BROADCAST)

                    val result = testYoutubeEndpoint()
                    results.add(Triple(strategy, result.first, result.second))

                    resetServiceSignal()
                    stopVpnService()
                    awaitServiceState(10_000L, STOPPED_BROADCAST)
                }

                val successful = results.filter { it.second }
                if (successful.isNotEmpty()) {
                    best = successful.minByOrNull { it.third }!!.first
                } else {
                    failureMessage = "YouTube не ответил ни на одном профиле."
                }
            } catch (e: Exception) {
                failureMessage = e.message ?: "Не удалось проверить стратегии."
            } finally {
                try {
                    saveCommand(best.args, best.id)
                    if (runningState.value) {
                        resetServiceSignal()
                        stopVpnService()
                        awaitServiceState(10_000L, STOPPED_BROADCAST)
                    }
                    resetServiceSignal()
                    startVpnService()
                    awaitServiceState(15_000L, STARTED_BROADCAST)
                } catch (e: Exception) {
                    val reason = e.message ?: "Не удалось запустить выбранный профиль."
                    failureMessage = listOfNotNull(failureMessage, reason).joinToString(" ")
                }

                val finalMessage = failureMessage
                mainHandler.post {
                    selectedState.value = best.id
                    pendingArgs = best.args
                    saveCommand(best.args, best.id)
                    val bestResult = results.firstOrNull { it.first.id == best.id && it.second }
                    scanMessage.value = if (bestResult != null) {
                        "Лучший профиль: ${best.name} · ответ YouTube ${bestResult.third} мс"
                    } else {
                        finalMessage ?: "Проверка завершена. Выбран автоматический профиль."
                    }
                    scanningState.value = false
                    Toast.makeText(
                        this,
                        if (bestResult != null) "Лучшая проверенная стратегия выбрана"
                        else "Не удалось найти успешную стратегию",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }.start()
    }

    private fun testYoutubeEndpoint(): Pair<Boolean, Long> {
        var connection: HttpURLConnection? = null
        val start = System.currentTimeMillis()
        return try {
            connection = (URL("https://www.youtube.com/generate_204").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 Android ByeByeDPI-Ultimate")
            }
            val code = connection.responseCode
            val elapsed = System.currentTimeMillis() - start
            (code in 200..399) to elapsed
        } catch (_: Exception) {
            false to (System.currentTimeMillis() - start)
        } finally {
            connection?.disconnect()
        }
    }
}

@Composable
private fun HomeScreen(
    english: Boolean, running: Boolean, onLanguage: () -> Unit,
    onStartStop: () -> Unit, onOpenPicker: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0C1830), Navy, Color(0xFF080B14)))
        ).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ByeByeDPI", color = Color.White, fontSize = 21.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onLanguage) {
                Icon(Icons.Default.Language, contentDescription = "Language", tint = Cyan)
            }
            Text(if (english) "EN" else "RU", color = Cyan)
        }
        Spacer(Modifier.weight(1f))
        Text(if (english) "Connection" else "Соединение",
            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            if (running) { if (english) "Connected" else "Подключено" }
            else { if (english) "Not connected" else "Не подключено" },
            color = if (running) Cyan else Muted, fontSize = 14.sp
        )
        Spacer(Modifier.height(30.dp))
        Button(
            onClick = onStartStop, modifier = Modifier.size(184.dp), shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) Color(0xFF174A52) else Color(0xFF102B50)
            )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (running) {
                    Icon(Icons.Default.Stop, contentDescription = if (english) "Stop" else "Остановить",
                        tint = Cyan, modifier = Modifier.size(54.dp))
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = if (english) "Start" else "Запустить",
                        tint = Cyan, modifier = Modifier.size(68.dp))
                }
                Text(
                    if (running) { if (english) "STOP" else "СТОП" }
                    else { if (english) "START" else "СТАРТ" },
                    color = Color.White, fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(32.dp))
        Card(
            Modifier.fillMaxWidth().clickable { onOpenPicker() },
            colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (english) "Strategy finder" else "Подбор команд",
                        color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(if (english) "Auto-test and ByeDPI settings" else "Автопоиск и настройки ByeDPI",
                        color = Muted, fontSize = 12.sp)
                }
                Text("›", color = Cyan, fontSize = 28.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("FREE • OPEN SOURCE", color = Color(0xFF71839D),
            fontSize = 10.sp, letterSpacing = 2.sp)
    }
}

@Composable
private fun StrategyScreen(
    selectedId: String,
    currentArgs: String,
    scanning: Boolean,
    scanMessage: String,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    onApply: (String, String) -> Unit,
    onAutoScan: () -> Unit
) {
    val selected = strategies.firstOrNull { it.id == selectedId } ?: strategies.first()
    var customArgs by remember(currentArgs) { mutableStateOf(currentArgs) }

    Column(Modifier.fillMaxSize().background(Navy).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Назад", tint = Cyan)
            }
            Column {
                Text("Подбор команд", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Настройки и тестирование ByeDPI", color = Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onAutoScan,
            enabled = !scanning,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF124A70)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (scanning) "ИДЁТ ПРОВЕРКА…" else "▶  НАЙТИ ЛУЧШУЮ СТРАТЕГИЮ",
                color = Color.White, fontWeight = FontWeight.Bold)
        }
        if (scanMessage.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(scanMessage, color = Cyan, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text("ГОТОВЫЕ ПРОФИЛИ", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            strategies.forEach { item ->
                val active = item.id == selectedId
                Card(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                        onSelect(item.id)
                        customArgs = item.args
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = if (active) Color(0xFF183B5A) else Panel
                    ),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f))
                            Text(if (active) "●" else "○", color = Cyan)
                        }
                        Text(item.description, color = Muted, fontSize = 11.sp)
                        Spacer(Modifier.height(5.dp))
                        Text(item.args, color = Cyan, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("СВОИ ПАРАМЕТРЫ", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            OutlinedTextField(
                value = customArgs,
                onValueChange = { customArgs = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !scanning,
                label = { Text("Аргументы ByeDPI") },
                placeholder = { Text("--disorder 1") },
                textStyle = LocalTextStyle.current.copy(color = Cyan, fontSize = 13.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Cyan, unfocusedBorderColor = Color(0xFF42516A),
                    focusedLabelColor = Cyan, unfocusedLabelColor = Muted,
                    cursorColor = Cyan
                ),
                shape = RoundedCornerShape(12.dp),
                minLines = 2
            )
            Text("Проверка измеряет ответ YouTube generate_204 и задержку. Это не замер скорости самого видеопотока.",
                color = Muted, fontSize = 10.sp)
        }
        Button(
            onClick = { onApply(selected.id, customArgs.trim()) },
            enabled = !scanning && customArgs.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF123B61)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("СОХРАНИТЬ И ПРИМЕНИТЬ", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
