package dev.w0rd3r.kochbrowser

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.caverock.androidsvg.SVG

private val brandCache = android.util.LruCache<Int, Bitmap>(12)

@Composable
fun BrandImage(id: Int, description: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(id, context) {
        brandCache.get(id) ?: runCatching {
            val original = context.resources.openRawResource(id).bufferedReader().use { it.readText() }
            // SVG 2 uses href; AndroidSVG expects the SVG 1.1 namespace.
            val xml = if ("<use href=" in original) original.replaceFirst("<svg ", "<svg xmlns:xlink=\"http://www.w3.org/1999/xlink\" ").replace("<use href=", "<use xlink:href=") else original
            val svg = SVG.getFromString(xml)
            val image = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
            svg.setDocumentWidth(192f)
            svg.setDocumentHeight(192f)
            svg.renderToCanvas(Canvas(image))
            brandCache.put(id, image)
            image
        }.getOrNull()
    }
    if (bitmap != null) Image(bitmap.asImageBitmap(), contentDescription = description, modifier = modifier)
    else KochIcon(R.drawable.ic_globe, description, modifier)
}
