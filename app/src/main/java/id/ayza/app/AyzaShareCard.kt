package id.ayza.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object AyzaShareCard {
    fun share(context: Context, track: AyzaTrack, position: Long, duration: Long) {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(8, 8, 11))
        paint.shader = android.graphics.LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
            Color.rgb(69, 38, 72), Color.rgb(13, 13, 20), android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        paint.color = Color.WHITE
        paint.textSize = 52f
        paint.typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
        canvas.drawText("AYZA", 76f, 140f, paint)
        paint.textSize = 24f
        paint.alpha = 170
        canvas.drawText("MUSIK YANG MENEMANI HARIMU", 78f, 190f, paint)
        paint.alpha = 255
        val art = try { context.assets.open("artwork/${track.index}.jpg").use { BitmapFactory.decodeStream(it) } } catch (_: Exception) { null }
        val artRect = RectF(90f, 410f, 990f, 1310f)
        if (art != null) {
            val shader = android.graphics.BitmapShader(art, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
            val matrix = android.graphics.Matrix()
            val scale = maxOf(900f / art.width, 900f / art.height)
            matrix.setScale(scale, scale)
            matrix.postTranslate((900f - art.width * scale) / 2f, (900f - art.height * scale) / 2f)
            shader.setLocalMatrix(matrix)
            paint.shader = shader
            canvas.drawCircle(540f, 860f, 450f, paint)
            paint.shader = null
            art.recycle()
        } else {
            paint.color = Color.rgb(55, 38, 60)
            canvas.drawCircle(540f, 860f, 450f, paint)
            paint.color = Color.WHITE
        }
        paint.textSize = 58f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        canvas.drawText(track.title.take(32), 78f, 1470f, paint)
        paint.textSize = 34f
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        paint.alpha = 205
        canvas.drawText(track.artist.take(42), 80f, 1530f, paint)
        paint.alpha = 90
        canvas.drawRoundRect(80f, 1610f, 1000f, 1624f, 7f, 7f, paint)
        paint.alpha = 255
        paint.color = Color.rgb(255, 93, 162)
        val progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
        canvas.drawRoundRect(80f, 1610f, 80f + 920f * progress, 1624f, 7f, 7f, paint)
        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.alpha = 160
        canvas.drawText("DIBUAT DENGAN AYZA", 80f, 1740f, paint)
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, "ayza-" + track.index + ".png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "id.ayza.app.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, track.title + " • " + track.artist + " | Ayza")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan kartu Ayza").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
