package dev.w0rd3r.kochbrowser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext

private val brandCache = android.util.LruCache<String, Bitmap>(24)

@Composable
fun BrandImage(id: String, description: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(id, context) {
        brandCache.get(id) ?: runCatching {
            context.assets.open("site-icons/$id.png").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.also { brandCache.put(id, it) }
    }
    if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = description, modifier = modifier)
    else KochIcon(R.drawable.ic_globe, description, modifier)
}
