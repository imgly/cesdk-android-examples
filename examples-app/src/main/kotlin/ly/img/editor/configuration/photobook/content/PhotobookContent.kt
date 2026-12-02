package ly.img.editor.configuration.photobook.content

import android.net.Uri
import ly.img.editor.configuration.photobook.model.BookFormat
import ly.img.editor.configuration.photobook.model.BookStyle
import ly.img.editor.configuration.photobook.model.Photo

// highlight-starter-kit-photobook-content

/**
 * The designed content of the kit: the scene each size and style starts from, the page layouts, and the
 * photos behind "Use examples". Implement it to serve the content from your own server or the app's assets.
 */
interface PhotobookContent {
    /**
     * The scene archive (`.imgly`) that a book of [format] and [style] starts from. The scene has a cover
     * page, inner pages, a spine and a back page, whose kinds are `photobook/cover`, `photobook/spine`
     * and `photobook/back`.
     */
    fun styleScene(
        format: BookFormat,
        style: BookStyle,
    ): Uri

    /**
     * The asset source JSON (`content.json`) of the layouts for [format]. Each asset's `meta.uri` points to a
     * `.blocks` file with one page, and `meta.thumbUri` to its preview image.
     */
    fun layouts(format: BookFormat): Uri

    /** The value that replaces `{{base_url}}` in the JSON of [layouts]. */
    val layoutsBaseUri: Uri

    /** The photos behind "Use examples". */
    fun examplePhotos(): List<Photo>
}
// highlight-starter-kit-photobook-content

/**
 * The content of the web photobook starter kit on the IMG.LY CDN. The photos, scenes and layouts are demo
 * content: replace them with your own before production.
 */
object ImglyPhotobookContent : PhotobookContent {
    // The A4 Landscape scenes and layouts were added in the 1.86.0 folder; its other files equal those of 1.85.0.
    private const val BASE_URL =
        "https://staticimgly.com/imgly/cesdk-web-examples-data/1.86.0/starterkit-photobook-editor/assets"

    override fun styleScene(
        format: BookFormat,
        style: BookStyle,
    ): Uri = Uri.parse("$BASE_URL/style-${style.id}-${format.id}.imgly")

    override fun layouts(format: BookFormat): Uri = Uri.parse("$BASE_URL/layouts/${format.id}/content.json")

    override val layoutsBaseUri: Uri = Uri.parse("$BASE_URL/layouts")

    override fun examplePhotos(): List<Photo> = (1..EXAMPLE_PHOTO_COUNT).map { number ->
        val landscape = number in LANDSCAPE_NUMBERS
        Photo(
            uri = Uri.parse("$BASE_URL/photos/chic$number.jpg"),
            width = if (landscape) 1024 else 765,
            height = if (landscape) 572 else 1024,
        )
    }

    private const val EXAMPLE_PHOTO_COUNT = 50

    /** The example photos in landscape; every other one is portrait. */
    private val LANDSCAPE_NUMBERS = setOf(24, 25, 26, 27, 28, 29, 31, 38, 39, 42, 43, 44, 45, 46, 47)
}
