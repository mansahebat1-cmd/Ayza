package id.ayza.app

import android.content.Context
import org.json.JSONObject

object AyzaLyrics {
    @Volatile private var records: JSONObject? = null
    fun load(context: Context, index: Int): String {
        if (index < 0) return ""
        return try {
            val data = records ?: synchronized(this) {
                records ?: JSONObject(
                    context.assets.open("lyrics-data.json").bufferedReader().use { it.readText() }
                ).also { records = it }
            }
            val row = data.optJSONObject(index.toString()) ?: return ""
            val synced = row.optString("syncedLyrics")
            if (synced.isNotBlank()) synced else row.optString("plainLyrics")
        } catch (_: Exception) {
            ""
        }
    }
}
