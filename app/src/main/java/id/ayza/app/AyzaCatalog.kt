package id.ayza.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class AyzaTrack(val index: Int, val title: String, val artist: String, val file: String)

object AyzaCatalog {
    @Volatile private var cached: List<AyzaTrack>? = null
    fun load(context: Context): List<AyzaTrack> {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val raw = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
            val array = JSONArray(raw)
            val tracks = buildList {
                for (i in 0 until array.length()) {
                    val row: JSONObject = array.getJSONObject(i)
                    add(AyzaTrack(row.getInt("index"), row.getString("title"), row.getString("artist"), row.getString("file")))
                }
            }
            cached = tracks
            return tracks
        }
    }
    fun playlistJson(tracks: List<AyzaTrack>): String = JSONArray().apply {
        tracks.forEach { put(JSONObject().put("index", it.index).put("title", it.title).put("artist", it.artist).put("file", it.file)) }
    }.toString()
}
