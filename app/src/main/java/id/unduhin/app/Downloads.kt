package id.unduhin.app

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File

sealed interface State {
    data object Queued : State
    data class Running(val progress: Progress?) : State
    data class Failed(val message: String) : State
}

data class Task(val id: Long, val info: VideoInfo, val choice: Choice, val state: State) {
    val active get() = state is State.Queued || state is State.Running
}

/** Antrean unduhan di memori; maksimal [parallel] berjalan bersamaan. */
class Downloads(private val ctx: Context, private val engine: Engine, private val history: History, parallel: Int = 2) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sem = Semaphore(parallel)
    private val running = java.util.concurrent.ConcurrentHashMap<Long, Job>()
    private var nextId = System.currentTimeMillis()
    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks
    val entries = MutableStateFlow(history.load())

    private fun update(id: Long, f: (Task) -> Task) = _tasks.update { l -> l.map { if (it.id == id) f(it) else it } }

    @Synchronized fun enqueue(info: VideoInfo, choice: Choice) {
        val id = nextId++
        _tasks.update { it + Task(id, info, choice, State.Queued) }
        ContextCompat.startForegroundService(ctx, Intent(ctx, DownloadService::class.java))
        running[id] = scope.launch(start = CoroutineStart.LAZY) { sem.withPermit { run(id, info, choice) } }.also { it.start() }
    }

    private suspend fun run(id: Long, info: VideoInfo, choice: Choice) {
        update(id) { it.copy(state = State.Running(null)) }
        val dir = File(ctx.cacheDir, "dl/$id")
        try {
            val f = engine.download(info.url, choice, dir) { p -> update(id) { it.copy(state = State.Running(p)) } }
            val uri = withContext(Dispatchers.IO) { Saver.save(ctx, f) }
            val e = Entry(id, info.title, uri.toString(), choice is Choice.Audio, System.currentTimeMillis())
            entries.update { (listOf(e) + it).also(history::save) }
            _tasks.update { l -> l.filterNot { it.id == id } } // selesai: pindah ke riwayat
        } catch (c: CancellationException) {
            _tasks.update { l -> l.filterNot { it.id == id } }; throw c
        } catch (e: Exception) {
            update(id) { it.copy(state = State.Failed(e.message ?: "Unduhan gagal")) }
        } finally {
            running.remove(id)
            dir.deleteRecursively()
        }
    }

    fun cancel(id: Long) { running.remove(id)?.cancel() }
    fun cancelAll() = _tasks.value.filter { it.active }.forEach { cancel(it.id) }
    fun dismiss(id: Long) = _tasks.update { l -> l.filterNot { it.id == id && !it.active } }

    fun removeEntry(e: Entry, deleteFile: Boolean) {
        if (deleteFile) try { ctx.contentResolver.delete(android.net.Uri.parse(e.uri), null, null) } catch (_: Exception) { /* file sudah hilang; riwayat tetap dihapus */ }
        entries.update { l -> (l - e).also(history::save) }
    }
}
