package id.unduhin.app

import android.content.Context
import org.apache.commons.compress.archivers.zip.ZipFile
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
        if (!ytdlp.exists()) { // jangan timpa yt-dlp hasil update runtime
            ytdlp.parentFile!!.mkdirs()
            ctx.assets.open("yt-dlp").use { i -> ytdlp.outputStream().use { i.copyTo(it) } }
        }
        stamp.writeText(ver)
    }

    /** Jalankan yt-dlp; setiap baris stdout+stderr dikirim ke [onLine]. Mengembalikan exit code. */
    fun run(args: List<String>, onLine: (String) -> Unit = {}): Int {
        val cmd = listOf(File(nativeDir, "libpython.so").path, ytdlp.path,
            "--ffmpeg-location", File(nativeDir, "libffmpeg.so").path) + args
        val pb = ProcessBuilder(cmd).redirectErrorStream(true)
        pb.environment().apply {
            put("PYTHONHOME", "$pyDir/usr")
            put("LD_LIBRARY_PATH", "$pyDir/usr/lib:$ffDir/usr/lib")
            put("SSL_CERT_FILE", "$pyDir/usr/etc/tls/cert.pem")
            put("HOME", ctx.filesDir.path)
            put("TMPDIR", ctx.cacheDir.path)
            put("PATH", "${nativeDir.path}:${get("PATH")}")
        }
        val p = pb.start()
        p.inputStream.bufferedReader().forEachLine(onLine)
        return p.waitFor()
    }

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
