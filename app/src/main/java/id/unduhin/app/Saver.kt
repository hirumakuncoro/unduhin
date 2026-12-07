package id.unduhin.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File

/** Memindahkan hasil unduhan dari cache ke MediaStore (tanpa izin storage; minSdk 26 → scoped storage dipakai mulai API 29). */
object Saver {
    private val audioExt = setOf("mp3", "m4a", "opus", "ogg", "aac", "flac", "wav")

    fun isAudio(f: File) = f.extension.lowercase() in audioExt

    /** Mengembalikan Uri file di galeri/player, lalu menghapus file cache. */
    fun save(ctx: Context, f: File): Uri {
        val audio = isAudio(f)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase())
            ?: if (audio) "audio/*" else "video/*"
        val collection = if (audio) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val dir = (if (audio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES) + "/Unduhin"
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, f.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, dir)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val r = ctx.contentResolver
        val uri = r.insert(collection, v) ?: error("Gagal membuat file di penyimpanan")
        try {
            r.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
            r.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            r.delete(uri, null, null); throw e // jangan tinggalkan file setengah jadi
        }
        f.delete()
        return uri
    }
}
