package ly.img.editor.configuration.photobook.content

import android.content.Context
import android.net.Uri
import java.io.FileNotFoundException
import java.io.InputStream
import java.net.URL

/**
 * Opens the content at [uri]: a web address, a file in the app's assets (`file:///android_asset/…`), or a
 * `file` or `content` uri. Call it off the main thread.
 */
fun openContent(
    context: Context,
    uri: Uri,
): InputStream {
    val path = uri.path.orEmpty()
    return when {
        // With timeouts, otherwise a stalled network keeps the "Creating" screen open.
        uri.scheme == "http" || uri.scheme == "https" -> URL(uri.toString()).openConnection().apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
        }.getInputStream()
        // The asset folder is no real folder on the device, so only the asset manager can read it.
        uri.scheme == "file" && path.startsWith(ASSET_PREFIX) -> context.assets.open(path.removePrefix(ASSET_PREFIX))
        else -> context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
    }
}

private const val ASSET_PREFIX = "/android_asset/"
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 30_000
