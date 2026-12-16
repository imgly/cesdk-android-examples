package ly.img.editor.configuration.photobook.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.img.editor.configuration.photobook.model.Photo
import java.io.File
import kotlin.math.max

/**
 * Writes a smaller copy of [photo] into [folder], which the editor draws instead of the original. A camera
 * photo has several times the pixels that a phone screen shows, and the pages overview decodes every photo
 * of the book. The export draws the original again, see [ly.img.editor.configuration.photobook.render.prepareBookForExport].
 *
 * @return the uri of the copy, or null when the photo is small enough to draw as it is, or cannot be read.
 */
suspend fun makeEditingCopy(
    context: Context,
    photo: Photo,
    folder: File,
): Uri? = withContext(Dispatchers.IO) {
    val longEdge = max(photo.width, photo.height)
    if (longEdge <= MAX_EDGE) return@withContext null
    runCatching {
        // A decode at a power of two reads only every second or fourth pixel, so it needs no extra scaling.
        var sample = 2
        while (longEdge / sample > MAX_EDGE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(photo.uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return@runCatching null
        val file = editingCopyFile(folder, photo)
        val upright = decoded.upright(readOrientation(context, photo.uri))
        file.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        // Freed at once, otherwise the parallel decodes of camera photos hold about 100 MB until the next GC.
        if (upright !== decoded) upright.recycle()
        decoded.recycle()
        Uri.fromFile(file)
    }.getOrNull()
}

/** The file of the editing copy of [photo]. Its name comes from the photo's uri, so a restored book finds it again. */
fun editingCopyFile(
    folder: File,
    photo: Photo,
): File = File(folder, "${photo.uri.toString().hashCode().toUInt()}.jpg")

/** The folder of the editing copies. It is in the cache, so the copies stay out of the device backup. */
fun editingCopiesFolder(context: Context): File = File(context.cacheDir, "photobook-copies")

private fun readOrientation(
    context: Context,
    uri: Uri,
): Int = context.contentResolver.openInputStream(uri)?.use {
    ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
} ?: ExifInterface.ORIENTATION_NORMAL

/** Turns the decoded pixels as the EXIF [orientation] says, because the copy carries no EXIF data. */
private fun Bitmap.upright(orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1F, 1F)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180F)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1F, -1F)
        ExifInterface.ORIENTATION_TRANSPOSE -> matrix.apply { postRotate(90F) }.postScale(-1F, 1F)
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90F)
        ExifInterface.ORIENTATION_TRANSVERSE -> matrix.apply { postRotate(-90F) }.postScale(-1F, 1F)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270F)
        else -> return this
    }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

/** The longest edge of a copy. A phone shows a photo slot at most about 1400 pixels wide. */
private const val MAX_EDGE = 2048
