package ly.img.editor.configuration.photobook.render

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import ly.img.engine.Engine
import ly.img.engine.ExportOptions
import ly.img.engine.MimeType
import java.nio.ByteBuffer

/**
 * Exports the scene loaded in [engine] as a print PDF with one PDF page for each book page. The pages keep
 * the bleed of the style scene, which is off while editing, and get crop and registration marks.
 * The PDF is not converted to PDF/X: that needs a converter such as Ghostscript, which the kit does not add.
 *
 * @param originals the original photo of each editing copy, by the uri of the copy.
 * @param onProgress receives the share of exported pages, from 0 to 1, on the caller's thread.
 */
suspend fun exportBookPdf(
    engine: Engine,
    originals: Map<String, String>,
    onProgress: (Float) -> Unit,
): ByteBuffer = coroutineScope {
    // The engine reports progress from its export thread, so the value hops to the caller's thread.
    val progress = MutableStateFlow(0F)
    val reporter = launch { progress.collect(onProgress) }
    try {
        // highlight-starter-kit-export-pdf
        engine.block.export(
            block = requireNotNull(engine.scene.get()),
            mimeType = MimeType.PDF,
            options = ExportOptions(
                exportPdfWithHighCompatibility = false,
                exportPdfWithCropMarks = true,
                exportPdfWithRegistrationMarks = true,
            ),
            progressCallback = {
                if (it.totalPages > 0) progress.value = it.exportedPages.toFloat() / it.totalPages
            },
            onPreExport = { prepareBookForExport(originals) },
        )
        // highlight-starter-kit-export-pdf
    } finally {
        reporter.cancel()
    }
}
