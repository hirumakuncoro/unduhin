package id.unduhin.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Entry(val id: Long, val title: String, val uri: String, val audio: Boolean, val at: Long)

/** Riwayat unduhan sebagai satu file JSON. shortcut: dibaca penuh tiap perubahan, cukup untuk ratusan item; pindah ke Room bila lebih. */
class History(private val file: File) {
    @Synchronized fun load(): List<Entry> = runCatching {
        val a = JSONArray(file.readText())
        List(a.length()) { a.getJSONObject(it).let { o -> Entry(o.getLong("id"), o.getString("title"), o.getString("uri"), o.getBoolean("audio"), o.getLong("at")) } }
    }.getOrDefault(emptyList())

    @Synchronized fun save(list: List<Entry>) {
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("uri", it.uri).put("audio", it.audio).put("at", it.at)) }
        val tmp = File(file.path + ".tmp"); tmp.writeText(a.toString()); tmp.renameTo(file) // atomik: crash tidak merusak riwayat
    }
}
