package id.ayza.app

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

object AyzaPlayback {
    fun play(context: Context, tracks: List<AyzaTrack>, selected: Int, position: Long = 0L, autoplay: Boolean = true) {
        if (tracks.isEmpty()) return
        val intent = Intent(context, Media3PlaybackService::class.java)
            .setAction(Media3PlaybackService.PLAY_TRACK)
            .putExtra("playlist", AyzaCatalog.playlistJson(tracks))
            .putExtra("index", selected.coerceIn(0, tracks.lastIndex))
            .putExtra("position", position.coerceAtLeast(0L))
            .putExtra("autoplay", autoplay)
            .putExtra("rate", 1f)
        ContextCompat.startForegroundService(context, intent)
    }
    fun command(context: Context, action: String, extras: Intent.() -> Unit = {}) {
        val intent = Intent(context, Media3PlaybackService::class.java).setAction(action).apply(extras)
        if (action == Media3PlaybackService.PLAY) ContextCompat.startForegroundService(context, intent)
        else context.startService(intent)
    }
    fun replaceQueue(context: Context, tracks: List<AyzaTrack>, selected: Int, position: Long, autoplay: Boolean) =
        command(context, Media3PlaybackService.QUEUE) {
            putExtra("playlist", AyzaCatalog.playlistJson(tracks))
            putExtra("index", selected.coerceIn(0, (tracks.size - 1).coerceAtLeast(0)))
            putExtra("position", position)
            putExtra("autoplay", autoplay)
            putExtra("rate", 1f)
        }
    fun toggle(context: Context) = command(context, if (Media3PlaybackService.isPlaying) Media3PlaybackService.PAUSE else Media3PlaybackService.PLAY)
    fun next(context: Context) = command(context, Media3PlaybackService.NEXT)
    fun previous(context: Context) = command(context, Media3PlaybackService.PREVIOUS)
    fun seek(context: Context, ms: Long) = command(context, Media3PlaybackService.SEEK) { putExtra("position", ms) }
    fun shuffle(context: Context, enabled: Boolean) = command(context, Media3PlaybackService.SHUFFLE) { putExtra("enabled", enabled) }
    fun repeat(context: Context, mode: Int) = command(context, Media3PlaybackService.REPEAT) { putExtra("mode", mode) }
    fun speed(context: Context, value: Float) = command(context, Media3PlaybackService.RATE) { putExtra("rate", value) }
    fun bass(context: Context, frequency: Int) = command(context, Media3PlaybackService.BASS) { putExtra("frequency", frequency) }
}
