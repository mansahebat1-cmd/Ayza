package id.ayza.app

import android.content.Context
import org.json.JSONArray

data class AyzaSongDetail(val description: String, val creator: String, val album: String)

object AyzaDetails {
    @Volatile private var cached: List<AyzaSongDetail>? = null
    fun load(context: Context): List<AyzaSongDetail> {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val raw = context.assets.open("song-details.json").bufferedReader().use { it.readText() }
            val array = JSONArray(raw)
            val result = buildList {
                for (i in 0 until array.length()) {
                    val row = array.getJSONObject(i)
                    add(AyzaSongDetail(row.optString("description"), row.optString("creator"), row.optString("album")))
                }
            }
            cached = result
            return result
        }
    }
}
