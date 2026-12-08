package ly.img.editor.configuration.photobook.model

/**
 * The look of a photobook. The design itself, with its typefaces, colors, cover, spine and back, comes from
 * the style scene that [ly.img.editor.configuration.photobook.content.PhotobookContent] loads for the style.
 *
 * @param id the name of the style in the style scene file names, for example "playful".
 * @param name the name shown in the style picker.
 * @param thumbnail the picker image, as a path in the app's assets.
 * @param pageColor the page color of the "Creating" screen, as 0xAARRGGBB.
 * @param textColor the accent color of the "Creating" screen, as 0xAARRGGBB.
 * @param exampleCaptions the captions that "Use examples" writes into the caption placeholders, in page
 * order. They repeat when the book has more captions.
 */
data class BookStyle(
    val id: String,
    val name: String,
    val thumbnail: String,
    val pageColor: Long,
    val textColor: Long,
    val exampleCaptions: List<String>,
) {
    companion object {
        val Playful = BookStyle(
            id = "playful",
            name = "Playful",
            thumbnail = "ly.img.photobook/style-playful.png",
            pageColor = 0xFFFFF5EF,
            textColor = 0xFF1E3B2A,
            exampleCaptions = listOf(
                "Tuesday, no plans",
                "Lost twice, on purpose",
                "Gelato before lunch. Twice.",
                "He insisted this was a shortcut",
                "Four flights up, worth it",
                "The cat owned that doorway",
                "We walked 19 kilometres today",
                "Nobody could read the map",
                "Second breakfast, obviously",
                "That fountain, again",
                "Too hot to argue about dinner",
                "One more piazza, then home",
            ),
        )
        val Chic = BookStyle(
            id = "chic",
            name = "Chic",
            thumbnail = "ly.img.photobook/style-chic.png",
            pageColor = 0xFFE6DFD7,
            textColor = 0xFF111111,
            exampleCaptions = listOf(
                "Golden hour on the Aventine",
                "The long way back through Trastevere",
                "Shutters closed until five",
                "Espresso standing at the bar",
                "Stone worn smooth by August",
                "A courtyard we were not looking for",
                "Orange trees above the river",
                "Evening light on the Tiber",
                "The quiet side of the Pantheon",
                "Laundry lines over Monti",
                "Rain for eleven minutes",
                "Last table on the terrace",
            ),
        )

        /** The styles offered when a book is created. The picker shows them in this order. */
        val All = listOf(Playful, Chic)
    }
}
