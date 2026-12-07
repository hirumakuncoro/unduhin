package id.unduhin.app

import org.json.JSONObject

data class Format(val id: String, val height: Int, val ext: String, val sizeBytes: Long?)

data class VideoInfo(
    val url: String,
    val title: String,
    val uploader: String,
    val thumbnail: String?,
    val durationSec: Long,
    val heights: List<Int>, // tinggi video yang tersedia, besar → kecil
)

data class Progress(val downloaded: Long, val total: Long?, val speed: Long?, val etaSec: Long?) {
    val fraction: Float? get() = total?.takeIf { it > 0 }?.let { (downloaded.toFloat() / it).coerceIn(0f, 1f) }
}

/** Pilihan user di layar Detail. */
sealed interface Choice {
    data class Video(val maxHeight: Int?) : Choice // null = terbaik
    data class Audio(val ext: String) : Choice // mp3 | m4a | opus
}

sealed class EngineError(msg: String) : Exception(msg) {
    class Offline : EngineError("Tidak ada koneksi internet")
    class NeedLogin : EngineError("Konten ini butuh login")
    class Unavailable : EngineError("Video tidak tersedia atau diblokir di wilayahmu")
    class BadLink : EngineError("Link tidak dikenali")
    class Other(detail: String) : EngineError(detail)
}

object Parse {
    const val PROGRESS_PREFIX = "UNDUHIN "
    const val FILE_PREFIX = "UNDUHIN_FILE "
    const val PROGRESS_TEMPLATE =
        "download:${PROGRESS_PREFIX}%(progress.downloaded_bytes)s %(progress.total_bytes)s " +
            "%(progress.total_bytes_estimate)s %(progress.speed)s %(progress.eta)s"

    fun info(url: String, json: String): VideoInfo {
        val o = JSONObject(json)
        val formats = o.optJSONArray("formats")
        val heights = buildSet {
            if (formats != null) for (i in 0 until formats.length()) {
                val f = formats.getJSONObject(i)
                val h = f.optInt("height", 0)
                if (h > 0 && f.optString("vcodec", "none") != "none") add(h)
            }
        }.sortedDescending()
        return VideoInfo(
            url = url,
            title = o.optString("title", url),
            uploader = o.optString("uploader", ""),
            thumbnail = o.optString("thumbnail").takeIf { it.isNotBlank() },
            durationSec = o.optLong("duration", 0),
            heights = heights,
        )
    }

    /** Baris dari --progress-template; null bila bukan baris progress. Nilai "NA" → null. */
    fun progress(line: String): Progress? {
        if (!line.startsWith(PROGRESS_PREFIX)) return null
        val p = line.removePrefix(PROGRESS_PREFIX).trim().split(' ')
        if (p.size < 5) return null
        fun n(s: String) = s.toDoubleOrNull()?.toLong()
        val done = n(p[0]) ?: return null
        return Progress(done, n(p[1]) ?: n(p[2]), n(p[3]), n(p[4]))
    }

    /** Baris "ERROR: ..." dari yt-dlp → error yang bisa dibaca user. */
    fun error(line: String): EngineError {
        val l = line.lowercase()
        return when {
            "unable to download" in l && ("resolve" in l || "network" in l || "connection" in l) -> EngineError.Offline()
            "name or service not known" in l || "temporary failure in name resolution" in l -> EngineError.Offline()
            "sign in" in l || "login" in l || "private video" in l || "cookies" in l -> EngineError.NeedLogin()
            "not available" in l || "geo" in l || "removed" in l || "unavailable" in l -> EngineError.Unavailable()
            "unsupported url" in l || "is not a valid url" in l -> EngineError.BadLink()
            else -> EngineError.Other(line.removePrefix("ERROR: ").take(200))
        }
    }

    /** Argumen yt-dlp untuk pilihan user. */
    fun args(c: Choice): List<String> = when (c) {
        is Choice.Video -> listOf("-f",
            if (c.maxHeight == null) "bv*+ba/b" else "bv*[height<=${c.maxHeight}]+ba/b[height<=${c.maxHeight}]",
            "--merge-output-format", "mp4")
        is Choice.Audio -> listOf("-f", "bestaudio", "-x", "--audio-format", c.ext)
    }
}
