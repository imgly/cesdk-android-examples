@file:OptIn(UnstableEditorApi::class)

package ly.img.editor.configuration.memories.callback

import kotlinx.coroutines.CancellationException
import ly.img.editor.configuration.memories.MemoriesConfiguration
import ly.img.editor.configuration.memories.model.ExportStatus
import ly.img.editor.core.ExportFormat
import ly.img.editor.core.UnstableEditorApi
import ly.img.engine.ExportVideoOptions
import ly.img.engine.VideoCodec
import java.nio.ByteBuffer

/**
 * Render the slideshow page to an MP4, reporting progress through [MemoriesConfiguration.exportStatus]
 * so the overlay can show a progress circle, then a share button on success.
 */
suspend fun MemoriesConfiguration.onExport() {
    try {
        // Null below the minimum video duration: the overlay then shows the limit, and no export starts.
        val duration = videoExportDuration() ?: return
        exportStatus = ExportStatus.Loading(progress = 0f)
        val format = exportFormat(default = ExportFormat.MP4)
        val buffer = exportSlideshow(duration, format)
        val file = writeToFile(byteBuffer = buffer, format = format)
        exportStatus = ExportStatus.Success(file = file, mimeType = format.videoMimeType)
    } catch (cancellation: CancellationException) {
        exportStatus = null
        throw cancellation
    } catch (exception: Exception) {
        exportStatus = ExportStatus.Error(exception)
    }
}

private suspend fun MemoriesConfiguration.exportSlideshow(
    duration: Double,
    format: ExportFormat,
): ByteBuffer {
    val engine = editorContext.engine
    val page = requireNotNull(engine.scene.getCurrentPage())
    return engine.block.exportVideo(
        block = page,
        timeOffset = 0.0,
        duration = duration,
        mimeType = format.videoMimeType,
        progressCallback = { progress ->
            if (progress.totalFrames > 0) {
                val fraction = progress.encodedFrames.toFloat() / progress.totalFrames
                val current = exportStatus
                // Only push a new state on a visible (~1%) change to avoid churning recomposition.
                if (current !is ExportStatus.Loading || fraction >= current.progress + 0.01f) {
                    exportStatus = ExportStatus.Loading(progress = fraction)
                }
            }
        },
        options = ExportVideoOptions(videoCodec = format.videoCodec ?: VideoCodec.AUTO),
    )
}
