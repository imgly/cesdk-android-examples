package ly.img.editor.configuration.photobook.callback

import ly.img.editor.configuration.photobook.PhotobookConfiguration

/**
 * Asks before the editor closes. Books are not saved, so leaving the editor discards the book.
 */
fun PhotobookConfiguration.requestClose() {
    showCloseConfirmationDialog = true
}
