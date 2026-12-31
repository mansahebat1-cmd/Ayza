package id.ayza.app

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.exp
import kotlin.random.Random

object AyzaAmbient {
    private const val RATE = 22050
    private var track: AudioTrack? = null
    private var current: String = ""

    @Synchronized
    fun start(name: String) {
        if (track != null && current == name) return
        stop()
        val (low, high, gain, wobble) = when (name) {
            "Ocean Waves" -> listOf(0.035, 0.008, 0.18, 0.08)
            "Forest Ambience" -> listOf(0.12, 0.055, 0.075, 0.22)
            "Fireplace" -> listOf(0.055, 0.018, 0.14, 2.1)
            "Flowing Water" -> listOf(0.085, 0.032, 0.12, 0.35)
            "Night Ambience" -> listOf(0.18, 0.09, 0.055, 3.4)
            else -> listOf(0.2, 0.01, 0.06, 0.0)
        }
        val count = RATE * 4
        val samples = ShortArray(count)
        var lp = 0.0
        var hp = 0.0
        val alpha = (1.0 - exp(-2.0 * Math.PI * low / RATE)).coerceIn(0.001, 0.99)
        val highAlpha = (1.0 - exp(-2.0 * Math.PI * high / RATE)).coerceIn(0.001, 0.99)
        val random = Random(System.nanoTime())
        for (i in 0 until count) {
            val noise = random.nextDouble(-1.0, 1.0)
            lp += alpha * (noise - lp)
            hp += highAlpha * (lp - hp)
            val shaped = when (name) {
                "White Noise" -> noise
                "Forest Ambience" -> lp * 0.75 + noise * 0.25
                "Night Ambience" -> hp * 0.8
                else -> lp - hp * 0.35
            }
            val modulation = if (wobble == 0.0) 1.0 else 0.72 + 0.28 * kotlin.math.sin(2.0 * Math.PI * wobble * i / RATE)
            samples[i] = (shaped * gain * modulation * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }
        val minBuffer = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val created = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(maxOf(minBuffer, count * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        created.write(samples, 0, samples.size)
        created.setLoopPoints(0, samples.size, -1)
        created.setVolume(1f)
        created.play()
        track = created
        current = name
    }

    @Synchronized
    fun stop() {
        track?.let {
            try { it.pause(); it.flush(); it.stop() } catch (_: Exception) {}
            it.release()
        }
        track = null
        current = ""
    }

    @Synchronized
    fun activeName(): String? = current.ifBlank { null }
}
