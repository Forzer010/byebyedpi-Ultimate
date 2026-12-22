package com.byebyedpi.ultimate

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Navy = Color(0xFF080D1A)
private val Panel = Color(0xFF111E33)
private val Cyan = Color(0xFF48D9FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UltimateApp() }
    }
}

@Composable
private fun UltimateApp() {
    val context = LocalContext.current
    val systemLanguage = Locale.getDefault().language
    var english by remember { mutableStateOf(systemLanguage != "ru") }
    var connected by remember { mutableStateOf(false) }
    val title = if (english) "Connection" else "Соединение"
    val status = if (english) "Not connected" else "Не подключено"
    val mode = if (english) "Mode" else "Режим"
    val automatic = if (english) "Automatic" else "Автоматический"
    val settings = if (english) "Settings" else "Настройки"
    val language = if (english) "English" else "Русский"

    MaterialTheme(colorScheme = darkColorScheme(
        background = Navy, surface = Panel, primary = Cyan,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
            Column(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xFF0C1830), Navy, Color(0xFF080B14)))
                ).padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.size(42.dp).background(Color(0xFF12345C), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Text("A", color = Cyan, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("ByeByeDPI", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text("ULTIMATE", color = Cyan, fontSize = 10.sp, letterSpacing = 3.sp)
                    }
                    IconButton(onClick = { english = !english }) {
                        Icon(Icons.Default.Language, contentDescription = "Language", tint = Cyan)
                    }
                    Text(language, color = Color.LightGray, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(if (connected) (if (english) "Connected" else "Подключено") else status,
                    color = if (connected) Cyan else Color(0xFF9BABC2), fontSize = 14.sp)
                Spacer(Modifier.height(34.dp))
                Button(
                    onClick = {
                        connected = false
                        Toast.makeText(
                            context,
                            if (english) "Network engine is not integrated yet" else "Сетевой движок ещё не подключён",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    modifier = Modifier.size(190.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF102B50)),
                    contentPadding = PaddingValues(8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("⏻", color = Cyan, fontSize = 54.sp, lineHeight = 58.sp)
                        Text(if (english) "START" else "СТАРТ", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.height(42.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(mode, color = Color.White, fontWeight = FontWeight.Medium)
                            Text(automatic, color = Cyan)
                        }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = Color(0xFF293A54))
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(settings, color = Color.White)
                            Icon(Icons.Default.Settings, contentDescription = settings, tint = Color(0xFF9BABC2))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("FREE • OPEN SOURCE", color = Color(0xFF71839D), fontSize = 10.sp, letterSpacing = 2.sp)
            }
        }
    }
}
