package ly.img.editor.configuration.photobook.callback

import kotlinx.coroutines.CancellationException
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.render.exportBookPdf
import ly.img.editor.configuration.photobook.widget.ExportState
import ly.img.editor.core.event.EditorEvent
import java.io.File

/**
 * Opens the book preview, which shows the pages of the print PDF. The book is exported first, unless it
 * has not changed since the last export, so the preview and "Share" use the same file.
 */
fun PhotobookConfiguration.openPreview() {
    showPreview = true
    if (exportedFile == null || bookChangedSinceExport) editorContext.eventHandler.send(EditorEvent.Export.Start())
}

/**
 * Exports the book as a print PDF, one PDF page for each book page, and reports the progress to the
 * export sheet.
 */
suspend fun PhotobookConfiguration.onExport() {
    // The preview shows no PDF of an older book, and a cancelled export leaves none.
    exportedFile = null
    bookChangedSinceExport = false
    exportState = ExportState.Running(progress = 0F)
    try {
        // highlight-starter-kit-on-export
        val pdf = exportBookPdf(editorContext.engine, originals) { exportState = ExportState.Running(it) }
        exportedFile = writeToFile(byteBuffer = pdf) {
            File(editorContext.activity.cacheDir, "photobook-exports").apply { mkdirs() }.resolve("Photobook.pdf")
        }
        // highlight-starter-kit-on-export
        exportState = null
    } catch (exception: CancellationException) {
        exportState = null
        throw exception
    } catch (exception: Exception) {
        exportState = ExportState.Failed(exception.message ?: exception.javaClass.simpleName)
    }
}
