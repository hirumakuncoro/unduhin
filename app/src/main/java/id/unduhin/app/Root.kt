package id.unduhin.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private sealed interface Screen {
    data object Home : Screen
    data class Detail(val url: String) : Screen
    data object Settings : Screen
}

@Composable
fun Root(app: App, shared: MutableState<String?>) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    // Link dari menu Bagikan langsung membuka Detail.
    LaunchedEffect(shared.value) { shared.value?.let { screen = Screen.Detail(it); shared.value = null } }
    BackHandler(screen != Screen.Home) { screen = Screen.Home }

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding()) {
            when (val s = screen) {
                Screen.Home -> Home(app, onSearch = { screen = Screen.Detail(it) }, onSettings = { screen = Screen.Settings })
                is Screen.Detail -> Detail(app, s.url, onBack = { screen = Screen.Home })
                Screen.Settings -> Settings(app, onBack = { screen = Screen.Home })
            }
        }
    }
}

private fun mmss(sec: Long) = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec % 3600 / 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)
private fun mb(b: Long) = "%.1f MB".format(b / 1_048_576.0)
private fun dateTime(ms: Long) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ms))

@Composable
private fun Home(app: App, onSearch: (String) -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val tasks by app.downloads.tasks.collectAsState()
    val entries by app.downloads.entries.collectAsState()
    var url by remember { mutableStateOf("") }
    val valid = url.trim().let { it.startsWith("http://") || it.startsWith("https://") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).background(Color(0xFF111827), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(36.dp))
                    }
                    Text("Unduhin", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    TextButton(onSettings) { Text("Pengaturan") }
                }
            }
            item {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (valid) {
                            focusManager.clearFocus()
                            onSearch(url.trim())
                        }
                    }),
                    label = { Text("Link video atau musik") },
                    placeholder = { Text("https://…") },
                    trailingIcon = {
                        TextButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim()
                            if (clip.isNullOrBlank()) {
                                scope.launch { snackbar.showSnackbar("Clipboard kosong") }
                            } else {
                                url = clip
                            }
                        }) { Text("Tempel") }
                    },
                    isError = url.isNotBlank() && !valid,
                    supportingText = if (url.isNotBlank() && !valid) ({ Text("Link harus diawali http:// atau https://") }) else null,
                )
            }
            item {
                Button(
                    onClick = { focusManager.clearFocus(); onSearch(url.trim()) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = valid,
                ) { Text("Cari") }
            }
            if (tasks.isEmpty() && entries.isEmpty()) item {
                Text(
                    "Tempel link video atau musik, lalu tekan Cari. Kamu juga bisa membagikan link langsung dari aplikasi lain.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (tasks.isNotEmpty()) {
                item { Text("Sedang berjalan", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp)) }
                itemsIndexed(tasks, key = { _, task -> task.id }) { index, task ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    TaskRow(task, app)
                }
            }
            if (entries.isNotEmpty()) {
                item { Text("Riwayat", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp)) }
                itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    EntryRow(entry, app)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).imePadding().padding(16.dp))
    }
}

@Composable
private fun TaskRow(t: Task, app: App) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(t.info.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        when (val s = t.state) {
            State.Queued -> Text("Menunggu antrean", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            is State.Running -> {
                val p = s.progress
                val f = p?.fraction
                if (f != null) LinearProgressIndicator(progress = { f }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    if (p == null) "Menyiapkan…" else buildString {
                        append(if (f != null) "${(f * 100).toInt()}%" else mb(p.downloaded))
                        p.speed?.let { append(" · ${mb(it)}/dtk") }
                        p.etaSec?.let { append(" · sisa ${mmss(it)}") }
                    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is State.Failed -> Text("Gagal: ${s.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Row {
            if (t.active) TextButton({ app.downloads.cancel(t.id) }) { Text("Batal") }
            if (t.state is State.Failed) {
                TextButton({ app.downloads.dismiss(t.id); app.downloads.enqueue(t.info, t.choice) }) { Text("Coba lagi") }
                TextButton({ app.downloads.dismiss(t.id) }) { Text("Tutup") }
            }
        }
    }
}

@Composable
private fun EntryRow(e: Entry, app: App) {
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(e.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("${if (e.audio) "Audio" else "Video"} · ${dateTime(e.at)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (missing) Text("File tidak ditemukan. Mungkin sudah dihapus dari galeri.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Row {
            TextButton({
                val uri = Uri.parse(e.uri)
                val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, ctx.contentResolver.getType(uri) ?: "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                try { ctx.startActivity(i); missing = false } catch (_: ActivityNotFoundException) { missing = true }
            }) { Text("Buka") }
            TextButton({
                val i = Intent(Intent.ACTION_SEND).setType(ctx.contentResolver.getType(Uri.parse(e.uri)) ?: "*/*")
                    .putExtra(Intent.EXTRA_STREAM, Uri.parse(e.uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                ctx.startActivity(Intent.createChooser(i, null))
            }) { Text("Bagikan") }
            TextButton({ confirm = true }) { Text("Hapus") }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Hapus dari riwayat?") },
        text = { Text("Pilih apakah file-nya ikut dihapus dari perangkat.") },
        confirmButton = { TextButton({ app.downloads.removeEntry(e, deleteFile = true); confirm = false }) { Text("Hapus beserta file") } },
        dismissButton = { Row {
            TextButton({ confirm = false }) { Text("Batal") }
            TextButton({ app.downloads.removeEntry(e, deleteFile = false); confirm = false }) { Text("Riwayat saja") }
        } },
    )
}

@Composable
private fun Detail(app: App, url: String, onBack: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var info by remember(url, attempt) { mutableStateOf<VideoInfo?>(null) }
    var error by remember(url, attempt) { mutableStateOf<String?>(null) }
    LaunchedEffect(url, attempt) {
        try { info = app.engine.info(url) } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { error = e.message ?: "Gagal mengambil info" }
    }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    var audio by remember(url) { mutableStateOf(false) }
    var height by remember(url) { mutableStateOf<Int?>(null) }
    var ext by remember(url) { mutableStateOf("mp3") }

    Column(Modifier.fillMaxSize()) {
        TextButton(onBack, Modifier.padding(start = 8.dp, top = 4.dp)) { Text("‹ Kembali") }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val i = info
            when {
                error != null -> {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                    if (error!!.contains("Perbarui", true).not()) Text("Bila link benar tapi tetap gagal, coba perbarui yt-dlp di Pengaturan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button({ attempt++ }) { Text("Coba lagi") }
                }
                i == null -> { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Mengambil info…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                else -> {
                    Text(i.title, style = MaterialTheme.typography.titleLarge)
                    Text(listOf(i.uploader, if (i.durationSec > 0) mmss(i.durationSec) else "").filter { it.isNotBlank() }.joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)

                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(!audio, { audio = false }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Video") }
                        SegmentedButton(audio, { audio = true }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Audio") }
                    }
                    if (audio) {
                        Choices("Format", listOf("mp3" to "MP3", "m4a" to "M4A", "opus" to "Opus"), ext) { ext = it }
                    } else {
                        val opts = listOf<Pair<Int?, String>>(null to "Terbaik tersedia") + i.heights.map { it to "${it}p" }
                        Choices("Kualitas", opts, height) { height = it }
                    }
                }
            }
        }
        val i = info
        if (i != null && error == null) {
            Button({
                if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                app.downloads.enqueue(i, if (audio) Choice.Audio(ext) else Choice.Video(height))
                onBack()
            }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) { Text("Unduh") }
        }
    }
}

@Composable
private fun <T> Choices(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        options.forEach { (v, name) ->
            Row(Modifier.fillMaxWidth().clickable { onSelect(v) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(v == selected, { onSelect(v) })
                Text(name)
            }
        }
    }
}

@Composable
private fun Settings(app: App, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var version by remember { mutableStateOf("…") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { version = runCatching { app.engine.version() }.getOrDefault("tidak diketahui") }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onBack, Modifier.padding(start = 8.dp, top = 4.dp)) { Text("‹ Kembali") }
        Text("Pengaturan", style = MaterialTheme.typography.headlineMedium)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("yt-dlp", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Versi terpasang", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(version, style = MaterialTheme.typography.bodyMedium)
        }
        Text("Situs sering berubah. Perbarui yt-dlp jika unduhan mulai gagal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button({
            busy = true; status = "Memeriksa pembaruan…"
            scope.launch {
                status = try {
                    val l = app.updater.latest()
                    if (l.tag == version) "Sudah versi terbaru." else {
                        status = "Mengunduh ${l.tag}…"
                        app.updater.install(l); version = l.tag; "Diperbarui ke ${l.tag}."
                    }
                } catch (e: Exception) { "Gagal: ${e.message ?: "tidak ada koneksi"}" }
                busy = false
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text("Cek pembaruan") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (it.startsWith("Gagal")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(12.dp))
        Text("Gunakan hanya untuk konten yang memang boleh kamu unduh. Kamu bertanggung jawab atas pemakaiannya.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
