package dev.rzkyydev.thermoscope

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Surface { Screen(tick) { tick++ } } } }
    }
    override fun onResume() { super.onResume(); tick++ }
}

@Composable
fun Screen(tick: Int, onRefresh: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val adbResult = remember { runCatching { AdbManager.get(c) } }
    var status by remember { mutableStateOf(if (adbResult.isSuccess) "Not connected" else "ADB init failed: ${adbResult.exceptionOrNull()?.message}") }
    var sd by remember { mutableStateOf<ShellData?>(null) }
    var pairPort by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var connPort by remember { mutableStateOf("") }

    val snap = remember(tick) { snapshot(c) }
    val access = remember(tick) { hasUsageAccess(c) }
    val list = remember(tick, sd) { suspects(c, access, sd) }

    fun io(ok: String, block: (AdbManager) -> Unit) {
        val a = adbResult.getOrNull() ?: return
        status = "Working..."
        scope.launch(Dispatchers.IO) {
            status = try { block(a); ok } catch (e: Throwable) { "Error: ${e.message}" }
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("ThermoScope", style = MaterialTheme.typography.headlineMedium) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${snap.tempC} °C" + if (snap.tempC >= 42f) "  ⚠ hot" else "", style = MaterialTheme.typography.titleLarge)
                    Text("Battery ${snap.level}% · ${snap.health} · " + if (snap.charging) "charging" else "not charging")
                    Text("Thermal: ${snap.thermal} · screen " + if (snap.screenOn) "on" else "off")
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Wireless debugging (this device)", style = MaterialTheme.typography.titleSmall)
                    Text("1) Developer options → Wireless debugging → Pair with code (use split-screen). 2) Enter pairing port + code, tap Pair. 3) Enter the main IP:port's port, tap Connect.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(pairPort, { pairPort = it }, label = { Text("Pairing port") }, singleLine = true)
                    OutlinedTextField(code, { code = it }, label = { Text("6-digit code") }, singleLine = true)
                    Button(onClick = { io("Paired. Now connect.") { a ->
                        if (!a.pair("127.0.0.1", pairPort.trim().toInt(), code.trim())) error("Pairing failed") } }) { Text("Pair") }
                    OutlinedTextField(connPort, { connPort = it }, label = { Text("Connect port") }, singleLine = true)
                    Button(onClick = { io("Connected") { a ->
                        if (!a.connect("127.0.0.1", connPort.trim().toInt())) error("Connect failed") } }) { Text("Connect") }
                    Button(onClick = { io("Scan done") { a -> sd = shellData(c, a); } }) { Text("Scan (CPU + wakelocks)") }
                    Text(status)
                }
            }
        }
        item { Button(onClick = onRefresh) { Text("Refresh") } }
        if (!access) item { Button(onClick = { c.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("Grant usage access (optional)") } }
        item { Text("Heat suspects", style = MaterialTheme.typography.titleMedium) }
        items(list) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${s.label}  ·  score ${s.score}", style = MaterialTheme.typography.titleSmall)
                    Text(s.reasons.joinToString(", "))
                    Row {
                        TextButton(onClick = {
                            c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${s.pkg}")))
                        }) { Text("App info") }
                        if (sd != null) TextButton(onClick = { io("Stopped ${s.label}") { a -> a.shell("am force-stop ${s.pkg}") } }) { Text("Force stop") }
                    }
                }
            }
        }
    }
}
