package ly.img.editor.configuration.photobook.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.img.editor.configuration.photobook.content.openContent

/**
 * A small image from the web or the app, such as a layout thumbnail. The kit adds no image loading library, so
 * the image is read with [openContent] and kept in a memory cache. The box stays empty while it loads or when
 * it fails.
 */
@Composable
fun RemoteImage(
    uri: Uri,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap by produceState(initialValue = cache.get(uri.toString()), uri) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching { openContent(context, uri).use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }?.also { cache.put(uri.toString(), it) }
        }
    }
    val current = bitmap
    if (current == null) {
        Box(modifier)
    } else {
        Image(bitmap = current.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
    }
}

private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
    override fun sizeOf(
        key: String,
        value: Bitmap,
    ) = value.byteCount
}
