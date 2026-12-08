package ly.img.editor.configuration.photobook.model

import java.text.NumberFormat

/**
 * The trim size of a photobook. Every page of a book has this size.
 *
 * @param id the name of the format in the style scene and layout file names, for example "square".
 * @param name the name shown in the size picker.
 * @param widthMm the page width in millimeters.
 * @param heightMm the page height in millimeters.
 * @param thumbnail the picker image, as a path in the app's assets.
 */
data class BookFormat(
    val id: String,
    val name: String,
    val widthMm: Float,
    val heightMm: Float,
    val thumbnail: String,
) {
    /** The size in centimeters in the device language, for example "22 × 28.6 cm" in English. */
    val label: String get() = "${centimeters(widthMm)} × ${centimeters(heightMm)} cm"

    companion object {
        val Portrait = BookFormat(
            id = "portrait",
            name = "Portrait",
            widthMm = 220F,
            heightMm = 286F,
            thumbnail = "ly.img.photobook/size-portrait.png",
        )
        val Square = BookFormat(
            id = "square",
            name = "Square",
            widthMm = 250F,
            heightMm = 250F,
            thumbnail = "ly.img.photobook/size-square.png",
        )

        // highlight-starter-kit-book-formats
        val A4 = BookFormat(
            id = "a4",
            name = "A4",
            widthMm = 210F,
            heightMm = 297F,
            thumbnail = "ly.img.photobook/size-a4.png",
        )
        val A4Landscape = BookFormat(
            id = "a4-landscape",
            name = "A4 Landscape",
            widthMm = 297F,
            heightMm = 210F,
            thumbnail = "ly.img.photobook/size-a4-landscape.png",
        )

        /** The sizes offered when a book is created, in the order of the picker. */
        val All = listOf(Portrait, Square, A4, A4Landscape)
        // highlight-starter-kit-book-formats

        /** Whole centimeters without a decimal, the others with one, all in the digits of the device language. */
        private fun centimeters(mm: Float): String = NumberFormat.getInstance().apply { maximumFractionDigits = 1 }.format(mm / 10F)
    }
}
