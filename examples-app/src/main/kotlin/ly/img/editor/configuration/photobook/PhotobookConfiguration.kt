package ly.img.editor.configuration.photobook

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import ly.img.editor.BasicConfigurationBuilder
import ly.img.editor.configuration.photobook.callback.onCreate
import ly.img.editor.configuration.photobook.callback.onExport
import ly.img.editor.configuration.photobook.callback.onLoaded
import ly.img.editor.configuration.photobook.callback.requestClose
import ly.img.editor.configuration.photobook.component.rememberAssetLibrary
import ly.img.editor.configuration.photobook.component.rememberCanvasMenu
import ly.img.editor.configuration.photobook.component.rememberDock
import ly.img.editor.configuration.photobook.component.rememberInspectorBar
import ly.img.editor.configuration.photobook.component.rememberNavigationBar
import ly.img.editor.configuration.photobook.component.rememberOverlay
import ly.img.editor.configuration.photobook.content.PhotobookContent
import ly.img.editor.configuration.photobook.model.Book
import ly.img.editor.configuration.photobook.scene.BookPhotosSource
import ly.img.editor.configuration.photobook.sheet.onSheetClosed
import ly.img.editor.configuration.photobook.validation.Finding
import ly.img.editor.configuration.photobook.widget.ExportState
import ly.img.editor.core.EditorScope
import ly.img.editor.core.ScopedProperty
import ly.img.editor.core.component.EditorComponent
import ly.img.editor.core.event.EditorEvent
import ly.img.editor.core.library.AssetLibrary
import ly.img.editor.core.sheet.SheetType
import ly.img.engine.DesignBlock
import java.io.File

/**
 * The open layout picker.
 *
 * @param page the page that gets the layout.
 * @param isNewPage whether "Add Page" just created [page]. Closing the picker removes such a page again.
 * @param sheet the editor sheet that shows the picker.
 */
data class LayoutRequest(
    val page: DesignBlock,
    val isNewPage: Boolean,
    val sheet: SheetType,
)

/**
 * The editor of one photobook: the pages overview, the page editor, the layout picker, the design check,
 * the book preview and the PDF export.
 *
 * @param session the book to build and its photos.
 * @param content where the style scenes and the layouts load from.
 * @param onBookBuilt invoked once the scene of the book is ready, to hide the "Creating" screen.
 */
@Stable
class PhotobookConfiguration(
    val session: EditorSession,
    val content: PhotobookContent,
    val onBookBuilt: () -> Unit,
) : BasicConfigurationBuilder() {
    val book: Book get() = session.book

    var showPreview: Boolean by editorContext.mutableStateOf(key = KEY_PREVIEW, initial = false)

    /** The findings of the last design check, or null while the first check runs. */
    var findings: List<Finding>? by editorContext.mutableStateOf(key = KEY_FINDINGS, initial = null)

    var exportState: ExportState? by editorContext.mutableStateOf(key = KEY_EXPORT_STATE, initial = null)

    var layoutRequest: LayoutRequest? by editorContext.mutableStateOf(key = KEY_LAYOUT_REQUEST, initial = null)

    /** The book's photos in the photo library; set in [onCreate]. */
    lateinit var bookPhotos: BookPhotosSource

    /** The pixel sizes of photos by uri, for the low resolution check. Null when a photo cannot be read. */
    val photoSizes: MutableMap<String, Pair<Int, Int>?> by editorContext.mutableStateOf(
        key = KEY_PHOTO_SIZES,
        initial = mutableMapOf(),
    )

    /** The original photo of each editing copy, by the uri of the copy. The export draws the originals. */
    val originals: MutableMap<String, String> by editorContext.mutableStateOf(
        key = KEY_ORIGINALS,
        initial = mutableMapOf(),
    )

    /** The design check that waits to run; a newer change restarts it. */
    var checkJob: Job? = null

    /** The PDF of the last export, shared from the export sheet. */
    var exportedFile: File? by editorContext.mutableStateOf(key = KEY_EXPORTED_FILE, initial = null)

    /** Whether the book changed after the export of [exportedFile] started. */
    var bookChangedSinceExport: Boolean by editorContext.mutableStateOf(key = KEY_BOOK_CHANGED, initial = true)

    /** Applies one layout at a time, so the page ends on the layout tapped last. */
    val layoutLock: Mutex by editorContext.mutableStateOf(key = KEY_LAYOUT_LOCK, initial = Mutex())

    override var onCreate: (suspend EditorScope.() -> Unit)? = { onCreate() }

    override var onLoaded: (suspend EditorScope.() -> Unit)? = { onLoaded() }

    override var onExport: (suspend EditorScope.() -> Unit)? = { onExport() }

    override var onClose: (suspend EditorScope.() -> Unit)? = { requestClose() }

    override var onEvent: (EditorScope.(EditorEvent) -> Unit)? = { event ->
        if (event is EditorEvent.Sheet.OnClosed) onSheetClosed(event.type)
        // The pages overview offers Resize for every page, and a book keeps its size: the pages are locked, so a
        // resize fails. The overview has no option to hide the button, so its sheet closes as it opens.
        if (event is EditorEvent.Sheet.Open && event.type is SheetType.ResizeAll) {
            editorContext.eventHandler.send(EditorEvent.Sheet.Close(animate = false))
        }
    }

    override var onError: (suspend EditorScope.(Throwable) -> Unit)? = {
        showLoading = false
        onBookBuilt()
        error = it
    }

    override var assetLibrary: ScopedProperty<EditorScope, AssetLibrary?>? = { rememberAssetLibrary() }

    override var navigationBar: ScopedProperty<EditorScope, EditorComponent<*>?>? = { rememberNavigationBar() }

    override var dock: ScopedProperty<EditorScope, EditorComponent<*>?>? = { rememberDock() }

    override var inspectorBar: ScopedProperty<EditorScope, EditorComponent<*>?>? = { rememberInspectorBar() }

    override var canvasMenu: ScopedProperty<EditorScope, EditorComponent<*>?>? = { rememberCanvasMenu() }

    override var overlay: ScopedProperty<EditorScope, EditorComponent<*>?>? = { rememberOverlay() }

    private companion object {
        const val KEY_PREVIEW = "ly.img.photobook.preview"
        const val KEY_FINDINGS = "ly.img.photobook.findings"
        const val KEY_EXPORT_STATE = "ly.img.photobook.exportState"
        const val KEY_LAYOUT_REQUEST = "ly.img.photobook.layoutRequest"
        const val KEY_EXPORTED_FILE = "ly.img.photobook.exportedFile"
        const val KEY_PHOTO_SIZES = "ly.img.photobook.photoSizes"
        const val KEY_ORIGINALS = "ly.img.photobook.originals"
        const val KEY_BOOK_CHANGED = "ly.img.photobook.bookChangedSinceExport"
        const val KEY_LAYOUT_LOCK = "ly.img.photobook.layoutLock"
    }
}
