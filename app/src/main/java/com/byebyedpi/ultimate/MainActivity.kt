package com.byebyedpi.ultimate

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Navy = Color(0xFF080D1A)
private val Panel = Color(0xFF111E33)
private val Cyan = Color(0xFF48D9FF)

private data class Strategy(
    val id: String, val name: String, val description: String, val args: String
)

private val strategies = listOf(
    Strategy("auto", "Автоматический режим", "ByeDPI применяет параметры при обнаружении признаков блокировки.", "--auto=torst --timeout 3 --tlsrec 3+s"),
    Strategy("disorder", "Disorder", "Изменение порядка отправки частей запроса.", "--disorder 1"),
    Strategy("split-disorder", "Split + Disorder", "Разделение запроса и изменение порядка частей.", "--split 1+s --disorder 3+s"),
    Strategy("tlsrec", "TLS record", "Разделение TLS ClientHello на отдельные записи.", "--tlsrec 3+s"),
    Strategy("fake", "Fake", "Отправка фрагмента с поддельными данными перед оригинальным запросом.", "--fake -1")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UltimateApp() }
    }
}

@Composable
private fun UltimateApp() {
    val context = LocalContext.current
    var english by remember { mutableStateOf(Locale.getDefault().language != "ru") }
    var picker by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf("auto") }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Navy, surface = Panel, primary = Cyan,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = Navy) {
            if (picker) {
                StrategyScreen(
                    selectedId = selected,
                    onSelect = { selected = it },
                    onBack = { picker = false },
                    onCopy = { args ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("ByeDPI arguments", args))
                        Toast.makeText(context, "Команда скопирована", Toast.LENGTH_SHORT).show()
                    }
                )
            } else {
                Column(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color(0xFF0C1830), Navy, Color(0xFF080B14)))
                    ).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("ByeByeDPI", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = { english = !english }) {
                            Icon(Icons.Default.Language, contentDescription = "Language", tint = Cyan)
                        }
                        Text(if (english) "EN" else "RU", color = Cyan)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(if (english) "Connection" else "Соединение",
                        color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(if (english) "Not connected" else "Не подключено",
                        color = Color(0xFF9BABC2), fontSize = 14.sp)
                    Spacer(Modifier.height(30.dp))
                    Button(
                        onClick = {
                            Toast.makeText(context,
                                if (english) "Engine is not integrated in this app build yet"
                                else "Движок ещё не встроен в эту сборку приложения",
                                Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.size(184.dp), shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF102B50))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("⏻", color = Cyan, fontSize = 52.sp)
                            Text(if (english) "START" else "СТАРТ", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                    Card(
                        Modifier.fillMaxWidth().clickable { picker = true },
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (english) "Strategy finder" else "Подбор команд",
                                    color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(if (english) "Choose a ByeDPI preset" else "Выбрать параметры ByeDPI",
                                    color = Color(0xFF9BABC2), fontSize = 12.sp)
                            }
                            Text("›", color = Cyan, fontSize = 28.sp)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("FREE • OPEN SOURCE", color = Color(0xFF71839D), fontSize = 10.sp, letterSpacing = 2.sp)
                }
            }
        }
    }
}

@Composable
private fun StrategyScreen(
    selectedId: String,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    onCopy: (String) -> Unit
) {
    val selected = strategies.first { it.id == selectedId }
    Column(Modifier.fillMaxSize().background(Navy).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Назад", tint = Cyan)
            }
            Column {
                Text("Подбор команд", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Профили параметров ByeDPI", color = Color(0xFF9BABC2), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF172A43))) {
            Text(
                "Это первый этап: можно выбрать профиль и скопировать его параметры. Автоматический тест скорости и доступности YouTube появится после интеграции движка в Ultimate.",
                color = Color(0xFFD4E3F5), fontSize = 13.sp, modifier = Modifier.padding(14.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        strategies.forEach { item ->
            val active = item.id == selectedId
            Card(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { onSelect(item.id) },
                colors = CardDefaults.cardColors(
                    containerColor = if (active) Color(0xFF183B5A) else Panel
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.name, color = Color.White, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f))
                        Text(if (active) "●" else "○", color = Cyan)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(item.description, color = Color(0xFFB4C3D8), fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Surface(color = Color(0xFF091321), shape = RoundedCornerShape(8.dp)) {
                        Text(item.args, color = Cyan, fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(10.dp))
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { onCopy(selected.args) },
            Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF123B61)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("СКОПИРОВАТЬ КОМАНДУ", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
