package id.unduhin.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.concurrent.thread

// Fase 0 (spike): UI sementara untuk membuktikan engine jalan di HP fisik.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val engine = Engine(applicationContext)
        setContent {
            MaterialTheme {
                var url by remember { mutableStateOf("") }
                var log by remember { mutableStateOf("") }
                var busy by remember { mutableStateOf(false) }
                fun exec(args: List<String>) {
                    busy = true; log = ""
                    thread {
                        val code = runCatching {
                            engine.setup()
                            engine.run(args) { l -> log += l + "\n" }
                        }.getOrElse { log += "ERROR: $it\n"; -1 }
                        log += "exit=$code\n"; busy = false
                    }
                }
                Column(Modifier.statusBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("Link") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ exec(listOf("--version")) }, enabled = !busy) { Text("Versi") }
                        Button({
                            exec(listOf("-f", "bestaudio", "-x", "--audio-format", "mp3", "--no-playlist",
                                "--newline", "-P", cacheDir.path, url))
                        }, enabled = !busy && url.isNotBlank()) { Text("Tes MP3") }
                    }
                    Text(log, Modifier.verticalScroll(rememberScrollState()))
                }
            }
        }
    }
}
