package id.ayza.app

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
fun AyzaArtwork(index: Int, modifier: Modifier = Modifier, circular: Boolean = false) {
    val context = LocalContext.current
    val bitmap = remember(index) {
        try {
            context.assets.open("artwork/$index.jpg").use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) { null }
    }
    Box(modifier.clip(if (circular) CircleShape else RoundedCornerShape(14))) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), contentDescription = "Sampul lagu", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF53364D), Color(0xFF23232C)))))
        }
    }
}
