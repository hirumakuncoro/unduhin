package id.unduhin.app

import android.content.Context
import org.apache.commons.compress.archivers.zip.ZipFile
import kotlinx.coroutines.*
import java.io.File
import java.nio.file.Files

/** Menjalankan yt-dlp (Python) + ffmpeg yang dibundel sebagai .so di nativeLibraryDir. */
class Engine(private val ctx: Context) {
    private val nativeDir = File(ctx.applicationInfo.nativeLibraryDir)
    private val pyDir = File(ctx.filesDir, "python")
    private val ffDir = File(ctx.filesDir, "ffmpeg")
    private val ytdlp = File(ctx.filesDir, "ytdlp/yt-dlp")

    /** Idempoten: ekstrak hanya bila versi app berubah. */
    fun setup() {
        val stamp = File(ctx.filesDir, "engine.stamp")
        val ver = ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode.toString()
        if (stamp.exists() && stamp.readText() == ver && ytdlp.exists()) return
        unzip(File(nativeDir, "libpython.zip.so"), pyDir)
        unzip(File(nativeDir, "libffmpeg.zip.so"), ffDir)
        if (!ytdlp.exists()) installBundledYtdlp() // jangan timpa yt-dlp hasil update runtime
        stamp.writeText(ver)
    }

    val ytdlpFile: File get() = ytdlp

    fun installBundledYtdlp() {
        ytdlp.parentFile!!.mkdirs()
        ctx.assets.open("yt-dlp").use { i -> ytdlp.outputStream().use { i.copyTo(it) } }
    }

    private fun start(args: List<String>): Process {
        val cmd = listOf(File(nativeDir, "libpython.so").path, ytdlp.path,
            "--ffmpeg-location", File(nativeDir, "libffmpeg.so").path,
            "--js-runtimes", "quickjs:" + File(nativeDir, "libqjs.so").path,
            "--no-cache-dir", "--no-warnings") + args
        val pb = ProcessBuilder(cmd).redirectErrorStream(true)
        pb.environment().apply {
            put("PYTHONHOME", "$pyDir/usr")
            put("LD_LIBRARY_PATH", "$pyDir/usr/lib:$ffDir/usr/lib")
            put("SSL_CERT_FILE", "$pyDir/usr/etc/tls/cert.pem")
            put("HOME", ctx.filesDir.path)
            put("TMPDIR", ctx.cacheDir.path)
            put("PATH", "${nativeDir.path}:${get("PATH")}")
        }
        return pb.start()
    }

    /** Jalankan yt-dlp sampai selesai; batal bila coroutine dibatalkan. Mengembalikan semua baris output. */
    private suspend fun exec(args: List<String>, onLine: (String) -> Unit = {}): Pair<Int, List<String>> =
        withContext(Dispatchers.IO) {
            setup()
            val p = start(args)
            val lines = mutableListOf<String>()
            coroutineScope {
                // shortcut: hanya proses python yang dimatikan; ffmpeg anak-nya selesai sendiri. Upgrade: kill descendants (API 33+).
                val killer = launch { try { awaitCancellation() } finally { p.destroyForcibly() } }
                try {
                    p.inputStream.bufferedReader().forEachLine { lines += it; onLine(it) }
                } finally { killer.cancel() }
            }
            p.waitFor() to lines
        }

    suspend fun info(url: String): VideoInfo {
        requireHttp(url)
        val (code, lines) = exec(listOf("--dump-json", "--no-playlist", "--", url))
        lines.lastOrNull { it.startsWith("{") }?.let { if (code == 0) return Parse.info(url, it) }
        throw lines.lastOrNull { it.startsWith("ERROR") }?.let(Parse::error) ?: EngineError.Other("yt-dlp keluar dengan kode $code")
    }

    /** Unduh ke [outDir]; mengembalikan file hasil akhir. */
    suspend fun download(url: String, choice: Choice, outDir: File, onProgress: (Progress) -> Unit): File {
        requireHttp(url)
        outDir.mkdirs()
        var result: String? = null
        val (code, lines) = exec(
            Parse.args(choice) + listOf("--no-playlist", "--newline", "--no-mtime", "--progress",
                "--progress-template", Parse.PROGRESS_TEMPLATE,
                "--print", "after_move:${Parse.FILE_PREFIX}%(filepath)s",
                "-P", outDir.path, "-o", "%(title).120B.%(ext)s", "--", url),
        ) { l ->
            Parse.progress(l)?.let(onProgress)
            if (l.startsWith(Parse.FILE_PREFIX)) result = l.removePrefix(Parse.FILE_PREFIX)
        }
        val f = result?.let(::File)?.takeIf { code == 0 && it.exists() }
        return f ?: throw lines.lastOrNull { it.startsWith("ERROR") }?.let(Parse::error)
            ?: EngineError.Other("Unduhan gagal (kode $code)")
    }

    // Batas kepercayaan: input user tidak boleh terbaca sebagai opsi yt-dlp.
    private fun requireHttp(url: String) { if (!url.startsWith("http://") && !url.startsWith("https://")) throw EngineError.BadLink() }

    /** Versi yt-dlp yang sedang aktif. */
    suspend fun version(): String = exec(listOf("--version")).second.lastOrNull().orEmpty()

    // java.util.zip tidak mengerti symlink; arsip python berisi puluhan symlink.
    private fun unzip(zip: File, dest: File) {
        dest.deleteRecursively()
        ZipFile.builder().setFile(zip).get().use { z ->
            for (e in z.entries) {
                val out = File(dest, e.name)
                require(out.canonicalPath.startsWith(dest.canonicalPath)) { "zip-slip: ${e.name}" }
                when {
                    e.isDirectory -> out.mkdirs()
                    e.isUnixSymlink -> {
                        out.parentFile!!.mkdirs()
                        Files.createSymbolicLink(out.toPath(), File(z.getInputStream(e).readBytes().decodeToString()).toPath())
                    }
                    else -> {
                        out.parentFile!!.mkdirs()
                        z.getInputStream(e).use { i -> out.outputStream().use { i.copyTo(it) } }
                    }
                }
            }
        }
    }
}
