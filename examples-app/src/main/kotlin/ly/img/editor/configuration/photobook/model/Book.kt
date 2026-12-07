package ly.img.editor.configuration.photobook.model

import android.net.Uri

/**
 * The photobook that the editor builds and exports.
 */
data class Book(
    val format: BookFormat,
    val style: BookStyle,
)

/** How the picked photos reach the pages of a new book. */
enum class PhotoPlacement(
    val label: String,
    val description: String,
) {
    AutoFill(label = "Auto-Fill", description = "Insert photos automatically."),
    ByHand(label = "By Hand", description = "Place each photo yourself."),
}

/**
 * A photo of a book.
 *
 * @param uri the uri that the engine loads.
 * @param width the width in pixels as the photo is shown, or 0 when it is not known.
 * @param height the height in pixels as the photo is shown, or 0 when it is not known.
 */
data class Photo(
    val uri: Uri,
    val width: Int = 0,
    val height: Int = 0,
)
