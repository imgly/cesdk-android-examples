import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.img.engine.Color
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.ExportOptions
import ly.img.engine.FillType
import ly.img.engine.MimeType
import ly.img.engine.ShapeType
import java.io.File
import java.nio.ByteBuffer

suspend fun exportToPdf(engine: Engine): List<File> {
    // Demo scaffolding: create renderable content for the export snippets. In
    // an app, start from the scene already loaded in the editor.
    val scene = engine.scene.create()

    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    val block = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(block, shape = engine.block.createShape(ShapeType.Star))
    engine.block.setPositionX(block, value = 350F)
    engine.block.setPositionY(block, value = 250F)
    engine.block.setWidth(block, value = 100F)
    engine.block.setHeight(block, value = 100F)

    val fill = engine.block.createFill(FillType.Color)
    engine.block.setFill(block, fill = fill)
    engine.block.setFillSolidColor(block, color = Color.fromRGBA(r = 0F, g = 0F, b = 1F, a = 1F))
    engine.block.appendChild(parent = page, child = block)

    // highlight-android-export-pdf
    val pdfData = engine.block.export(
        block = scene,
        mimeType = MimeType.PDF,
    )
    val defaultPdf = writePdfExport(fileName = "design-pages.pdf", buffer = pdfData)
    // highlight-android-export-pdf

    // highlight-android-progress
    // Report per-page progress as the PDF is written. The callback runs once
    // per page; only PDF exports invoke it.
    val progressData = engine.block.export(
        block = scene,
        mimeType = MimeType.PDF,
        progressCallback = { progress ->
            println("Exported ${progress.exportedPages} of ${progress.totalPages} pages")
        },
    )
    val progressPdf = writePdfExport(fileName = "design-with-progress.pdf", buffer = progressData)
    // highlight-android-progress

    // highlight-android-stream
    // Write the PDF into the file while it is encoded, so the finished
    // document is never held in memory as a whole. Open the file off the
    // main thread; the export writes it from its own background thread.
    val streamedPdf = withContext(Dispatchers.IO) { File.createTempFile("design-streamed", ".pdf") }
    try {
        withContext(Dispatchers.IO) { streamedPdf.outputStream() }.use { output ->
            engine.block.export(
                block = scene,
                output = output,
                mimeType = MimeType.PDF,
                progressCallback = { progress ->
                    println("Streamed ${progress.exportedPages} of ${progress.totalPages} pages")
                },
            )
        }
    } catch (exception: Exception) {
        // A failed or cancelled export leaves an incomplete document in the file.
        withContext(NonCancellable + Dispatchers.IO) { streamedPdf.delete() }
        throw exception
    }
    // highlight-android-stream

    // highlight-android-chunk-size
    // A chunk is the memory held at one time. Raise the bound when each chunk
    // costs extra work, for example one network request per chunk.
    val boundedChunksPdf = withContext(Dispatchers.IO) { File.createTempFile("design-bounded-chunks", ".pdf") }
    withContext(Dispatchers.IO) { boundedChunksPdf.outputStream() }.use { output ->
        engine.block.export(
            block = scene,
            output = output,
            mimeType = MimeType.PDF,
            options = ExportOptions(pdfChunkSize = 64 * 1024),
        )
    }
    // highlight-android-chunk-size

    // highlight-android-flow
    // Collect the chunks as a flow when they feed a coroutine pipeline. Write
    // each chunk and drop it: a collector that keeps the chunks holds the
    // whole document in memory again.
    val flowPdf = withContext(Dispatchers.IO) { File.createTempFile("design-flow", ".pdf") }
    withContext(Dispatchers.IO) { flowPdf.outputStream() }.use { output ->
        engine.block.export(block = scene).collect { chunk ->
            withContext(Dispatchers.IO) {
                while (chunk.hasRemaining()) {
                    output.channel.write(chunk)
                }
            }
        }
    }
    // highlight-android-flow

    // highlight-android-cancel
    // Cancelling the coroutine that runs the export stops the export itself.
    // Keep the job in your view model and cancel it from your Cancel button.
    coroutineScope {
        val exportJob = launch {
            try {
                engine.block.export(block = scene, mimeType = MimeType.PDF)
            } catch (cancellation: CancellationException) {
                // A cancelled export produces no data.
                println("Export cancelled")
                throw cancellation
            }
        }
        exportJob.cancel()
    }
    // highlight-android-cancel

    // highlight-android-high-compatibility
    val highCompatibilityOptions = ExportOptions(exportPdfWithHighCompatibility = true)
    val highCompatibilityData = engine.block.export(
        block = page,
        mimeType = MimeType.PDF,
        options = highCompatibilityOptions,
    )
    val highCompatibilityPdf = writePdfExport(
        fileName = "design-high-compatibility.pdf",
        buffer = highCompatibilityData,
    )
    // highlight-android-high-compatibility

    // highlight-android-spot-color
    engine.editor.setSpotColor(
        name = "UnderlayerWhite",
        Color.fromRGBA(r = 0.8F, g = 0.8F, b = 0.8F),
    )
    // highlight-android-spot-color

    // highlight-android-underlayer
    val underlayerOptions = ExportOptions(
        exportPdfWithHighCompatibility = true,
        exportPdfWithUnderlayer = true,
        underlayerSpotColorName = "UnderlayerWhite",
        underlayerOffset = -2.0F,
    )
    val underlayerData = engine.block.export(
        block = page,
        mimeType = MimeType.PDF,
        options = underlayerOptions,
    )
    val underlayerPdf = writePdfExport(fileName = "design-with-underlayer.pdf", buffer = underlayerData)
    // highlight-android-underlayer

    // highlight-android-target-size
    val a4Options = ExportOptions(targetWidth = 2480F, targetHeight = 3508F)
    val a4Data = engine.block.export(
        block = page,
        mimeType = MimeType.PDF,
        options = a4Options,
    )
    val a4Pdf = writePdfExport(fileName = "design-a4.pdf", buffer = a4Data)
    // highlight-android-target-size

    // highlight-android-tagged
    val taggedData = engine.block.export(
        block = scene,
        mimeType = MimeType.PDF,
        options = ExportOptions(exportPdfWithTags = true),
    )
    val taggedPdf = writePdfExport(fileName = "design-tagged.pdf", buffer = taggedData)
    // highlight-android-tagged

    // highlight-android-cover-time
    // Show each page at 2 seconds, whatever its playback time is.
    engine.block.findByType(DesignBlockType.Page).forEach { coverPage ->
        engine.block.setDouble(coverPage, property = "playback/coverTime", value = 2.0)
        engine.block.setBoolean(coverPage, property = "playback/coverTimeEnabled", value = true)
    }
    val coverTimeData = engine.block.export(block = scene, mimeType = MimeType.PDF)
    val coverTimePdf = writePdfExport(fileName = "design-cover-time.pdf", buffer = coverTimeData)
    // highlight-android-cover-time

    return listOf(
        defaultPdf,
        progressPdf,
        streamedPdf,
        boundedChunksPdf,
        flowPdf,
        highCompatibilityPdf,
        underlayerPdf,
        a4Pdf,
        taggedPdf,
        coverTimePdf,
    )
}

// highlight-android-save-pdf
private suspend fun writePdfExport(
    fileName: String,
    buffer: ByteBuffer,
): File = withContext(Dispatchers.IO) {
    val prefix = fileName.substringBeforeLast(".pdf")
    val source = buffer.asReadOnlyBuffer()
    File.createTempFile(prefix, ".pdf").apply {
        outputStream().use { output ->
            while (source.hasRemaining()) {
                output.channel.write(source)
            }
        }
        check(length() > 0L) { "PDF export was empty." }
    }
}
// highlight-android-save-pdf
