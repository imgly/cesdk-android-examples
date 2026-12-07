package ly.img.editor.configuration.photobook.render

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ly.img.editor.configuration.photobook.scene.PageKind
import ly.img.editor.configuration.photobook.scene.getPhotoFill
import ly.img.editor.configuration.photobook.scene.photoBlocks
import ly.img.engine.DesignUnit
import ly.img.engine.Engine
import java.io.Closeable
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/** Where a page sits in the bound book. */
enum class PageRole { Cover, Spine, Back, Inside }

/**
 * A page of the book as the preview lays it out.
 *
 * @param index the index of the page in the scene, which is also its page in the PDF.
 * @param role where the page sits in the bound book.
 * @param widthPt the trim width of the page in PDF points.
 * @param heightPt the trim height of the page in PDF points.
 */
data class PreviewPage(
    val index: Int,
    val role: PageRole,
    val widthPt: Float,
    val heightPt: Float,
) {
    val aspectRatio: Float get() = widthPt / heightPt
}

/**
 * Renders the pages of a book to bitmaps for the book preview.
 */
interface PageRenderer {
    /** The pages in scene order. */
    val pages: List<PreviewPage>

    /**
     * Renders the page at [index] about [widthPx] pixels wide.
     *
     * @return the bitmap, or null when the page cannot be rendered.
     */
    suspend fun render(
        index: Int,
        widthPx: Int,
    ): Bitmap?
}

/** The pages of the scene, with their trim sizes in PDF points. */
fun Engine.previewPages(): List<PreviewPage> {
    val pointsPerUnit = when (scene.getDesignUnit()) {
        DesignUnit.MILLIMETER -> 72F / 25.4F
        DesignUnit.INCH -> 72F
        DesignUnit.PIXEL -> 72F / block.getFloat(requireNotNull(scene.get()), "scene/dpi")
    }
    return scene.getPages().mapIndexed { index, page ->
        PreviewPage(
            index = index,
            role = when (block.getKind(page)) {
                PageKind.COVER -> PageRole.Cover
                PageKind.SPINE -> PageRole.Spine
                PageKind.BACK -> PageRole.Back
                else -> PageRole.Inside
            },
            widthPt = block.getWidth(page) * pointsPerUnit,
            heightPt = block.getHeight(page) * pointsPerUnit,
        )
    }
}

/**
 * Renders the pages of the print PDF in [file], which [exportBookPdf] wrote. Each PDF page has the bleed and
 * the crop marks around the page, an equal margin on each side, so a render shows only the trimmed page.
 *
 * [PdfRenderer] opens one page at a time, so renders run one after another. The results stay in a small cache.
 */
class PdfPageRenderer(
    file: File,
    override val pages: List<PreviewPage>,
) : PageRenderer,
    Closeable {
    private val renderer = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
    private val mutex = Mutex()
    private val closeRequested = AtomicBoolean(false)
    private var isRendererClosed = false
    private val cache = object : LruCache<Int, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(
            key: Int,
            value: Bitmap,
        ) = value.byteCount
    }

    override suspend fun render(
        index: Int,
        widthPx: Int,
    ): Bitmap? = try {
        mutex.withLock { if (closeRequested.get()) null else renderPage(index, widthPx) }
    } finally {
        closeIfRequested()
    }

    override fun close() {
        closeRequested.set(true)
        closeIfRequested()
    }

    /**
     * Closes the renderer under the render lock, because [PdfRenderer.close] throws while a page is open. When a
     * render holds the lock, that render closes the renderer as it ends.
     */
    private fun closeIfRequested() {
        if (!closeRequested.get() || !mutex.tryLock()) return
        try {
            if (!isRendererClosed) {
                isRendererClosed = true
                renderer.close()
            }
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun renderPage(
        index: Int,
        widthPx: Int,
    ): Bitmap? {
        cache.get(index)?.takeIf { it.width >= widthPx }?.let { return it }
        val page = pages.getOrNull(index)?.takeIf { index < renderer.pageCount } ?: return null
        return withContext(Dispatchers.IO) {
            renderer.openPage(index).use { pdfPage ->
                val scale = widthPx / page.widthPt
                val bitmap = Bitmap.createBitmap(widthPx, (page.heightPt * scale).roundToInt(), Bitmap.Config.ARGB_8888)
                // The page renders onto transparent pixels, and a printed page is white.
                bitmap.eraseColor(Color.WHITE)
                val transform = Matrix().apply {
                    postTranslate(-(pdfPage.width - page.widthPt) / 2, -(pdfPage.height - page.heightPt) / 2)
                    postScale(scale, scale)
                }
                pdfPage.render(bitmap, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap
            }
        }.also { cache.put(index, it) }
    }

    private companion object {
        const val CACHE_BYTES = 64 * 1024 * 1024
    }
}

/**
 * Prepares the background engine of the PDF export. The editor hides every page but the current one, so all
 * pages are shown again, and they get back the bleed of the style scene, which is off while editing. Empty
 * photo frames are removed: they have no image to load, so the engine reports them as failed blocks and
 * cancels the export, and an empty frame does not belong in a printed book anyway.
 *
 * @param originals the original photo of each editing copy, by the uri of the copy. The export draws them.
 */
fun Engine.prepareBookForExport(originals: Map<String, String>) {
    scene.getPages().forEach {
        block.setScopeEnabled(it, key = "layer/visibility", enabled = true)
        block.setVisible(it, visible = true)
        block.setBoolean(it, property = "page/marginEnabled", value = true)
    }
    photoBlocks().forEach { slot ->
        val photo = getPhotoFill(slot)
        if (photo.isEmpty) {
            block.destroy(slot)
        } else {
            val fill = block.getFill(slot) ?: return@forEach
            originals[photo.imageFileUri]?.let { block.setString(fill, "fill/image/imageFileURI", it) }
        }
    }
}
