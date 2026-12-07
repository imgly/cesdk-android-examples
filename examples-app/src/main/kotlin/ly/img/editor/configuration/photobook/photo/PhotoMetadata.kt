package ly.img.editor.configuration.photobook.photo

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.img.editor.configuration.photobook.model.Photo

/**
 * Reads the pixel size of the photo at [uri] as it is shown, so auto-fill can match photos to frames and
 * the low resolution check can measure them. Only the header is decoded.
 * The platform [ExifInterface] is used instead of the AndroidX one, so the kit adds no dependency.
 *
 * @return the photo, with a size of 0 when the uri cannot be read, for example a remote uri.
 */
suspend fun readPhoto(
    context: Context,
    uri: Uri,
): Photo = withContext(Dispatchers.IO) {
    if (uri.scheme != "content" && uri.scheme != "file") return@withContext Photo(uri = uri)
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } }
    val orientation = runCatching {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull()
    // These orientations turn the photo by 90 degrees, so its shown width is its stored height.
    val turned = orientation in setOf(
        ExifInterface.ORIENTATION_TRANSPOSE,
        ExifInterface.ORIENTATION_ROTATE_90,
        ExifInterface.ORIENTATION_TRANSVERSE,
        ExifInterface.ORIENTATION_ROTATE_270,
    )
    val width = bounds.outWidth.coerceAtLeast(0)
    val height = bounds.outHeight.coerceAtLeast(0)
    Photo(uri = uri, width = if (turned) height else width, height = if (turned) width else height)
}
