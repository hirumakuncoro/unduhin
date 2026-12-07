package id.unduhin.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Memperbarui skrip yt-dlp dari rilis resmi GitHub saat runtime (python/ffmpeg ikut rilis app). */
class Updater(private val engine: Engine, private val tmpDir: File) {
    data class Latest(val tag: String, val binUrl: String, val sumsUrl: String)

    suspend fun latest(): Latest = withContext(Dispatchers.IO) {
        val o = JSONObject(fetch("https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest").decodeToString())
        val assets = o.getJSONArray("assets")
        fun url(name: String) = (0 until assets.length()).map { assets.getJSONObject(it) }
            .first { it.getString("name") == name }.getString("browser_download_url")
        Latest(o.getString("tag_name"), url("yt-dlp"), url("SHA2-256SUMS"))
    }

    /** Pasang rilis [l]. Gagal verifikasi / tidak bisa jalan → versi lama dipulihkan. */
    suspend fun install(l: Latest) = withContext(Dispatchers.IO) {
        tmpDir.mkdirs()
        val bytes = fetch(l.binUrl)
        val want = sha256For(fetch(l.sumsUrl).decodeToString(), "yt-dlp") ?: error("Checksum tidak ditemukan")
        check(sha256(bytes) == want) { "Checksum tidak cocok, pembaruan dibatalkan" }

        val target = engine.ytdlpFile
        val bak = File(tmpDir, "yt-dlp.bak").also { target.copyTo(it, overwrite = true) }
        val new = File(tmpDir, "yt-dlp.new").also { it.writeBytes(bytes) }
        check(new.renameTo(target) || run { new.copyTo(target, overwrite = true); true })
        val ok = runCatching { engine.version() == l.tag }.getOrDefault(false)
        if (!ok) { bak.copyTo(target, overwrite = true); error("Versi baru tidak bisa dijalankan, dikembalikan ke versi lama") }
    }

    private fun fetch(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", "Unduhin")
        try {
            check(c.responseCode == 200) { "Server membalas ${c.responseCode}" }
            return c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }

    companion object {
        fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

        /** Baris SHA2-256SUMS berbentuk "<hash>  <nama>". */
        fun sha256For(sums: String, name: String): String? =
            sums.lineSequence().map { it.trim().split(Regex("\\s+"), 2) }
                .firstOrNull { it.size == 2 && it[1].removePrefix("*") == name }?.get(0)
    }
}
