package ly.img.editor.configuration.photobook

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import ly.img.editor.configuration.photobook.model.Book
import ly.img.editor.configuration.photobook.model.BookFormat
import ly.img.editor.configuration.photobook.model.BookStyle
import ly.img.editor.configuration.photobook.model.Photo
import ly.img.editor.configuration.photobook.model.PhotoPlacement
import ly.img.editor.configuration.photobook.photo.readPhoto
import java.util.concurrent.atomic.AtomicInteger

/** The screens of the photobook flow, as in the user flow design. */
sealed interface PhotobookScreen {
    data object CreateBook : PhotobookScreen

    /** The picked photos are read; [progress] goes from 0 to 1. */
    data class Creating(
        val progress: Float,
    ) : PhotobookScreen

    data class Editor(
        val session: EditorSession,
    ) : PhotobookScreen
}

/**
 * What the editor opens.
 *
 * @param book the book to build.
 * @param photos the picked photos in selection order.
 * @param placement how [photos] reach the pages.
 * @param useExamples whether [photos] are the example photos, which come with example captions.
 */
data class EditorSession(
    val book: Book,
    val photos: List<Photo>,
    val placement: PhotoPlacement,
    val useExamples: Boolean = false,
)

/** The choices of the "Create new Book" screen. */
data class BookDraft(
    val format: BookFormat = BookFormat.Square,
    val style: BookStyle = BookStyle.Playful,
    val placement: PhotoPlacement = PhotoPlacement.AutoFill,
) {
    fun toBook() = Book(format = format, style = style)
}

/**
 * The state of the photobook flow. Nothing is kept after the editor closes: the PDF export is the result.
 *
 * The session of the open editor is kept in [savedState] too, so the editor comes back when Android discards the
 * activity in the background, and the editor restores the book.
 */
class PhotobookViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {
    private val restoredSession = savedState.get<Bundle>(KEY_SESSION)?.toEditorSession()

    private val _screen = MutableStateFlow<PhotobookScreen>(
        restoredSession?.let { PhotobookScreen.Editor(it) } ?: PhotobookScreen.CreateBook,
    )
    val screen: StateFlow<PhotobookScreen> = _screen.asStateFlow()

    private val _draft = MutableStateFlow(BookDraft())
    val draft: StateFlow<BookDraft> = _draft.asStateFlow()

    /** Whether the editor still builds the scene of the book, so the "Creating" screen stays on top. */
    private val _isBuildingBook = MutableStateFlow(restoredSession != null)
    val isBuildingBook: StateFlow<Boolean> = _isBuildingBook.asStateFlow()

    fun updateDraft(transform: (BookDraft) -> BookDraft) {
        _draft.update(transform)
    }

    /**
     * Reads the sizes of the picked photos, then opens the editor that fills the pages with the photos in
     * selection order.
     */
    fun createBook(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val draft = _draft.value
        _screen.value = PhotobookScreen.Creating(progress = 0F)
        viewModelScope.launch {
            val limit = Semaphore(PARALLEL_READS)
            val done = AtomicInteger()
            val photos = uris.map { uri ->
                async {
                    limit.withPermit { readPhoto(getApplication(), uri) }.also {
                        _screen.value = PhotobookScreen.Creating(progress = done.incrementAndGet().toFloat() / uris.size)
                    }
                }
            }.awaitAll()
            openEditor(EditorSession(book = draft.toBook(), photos = photos, placement = draft.placement))
        }
    }

    /** Opens the editor with [photos], the example photos, and the example captions of the style. */
    fun createExampleBook(photos: List<Photo>) {
        val draft = _draft.value
        openEditor(EditorSession(book = draft.toBook(), photos = photos, placement = draft.placement, useExamples = true))
    }

    private fun openEditor(session: EditorSession) {
        savedState[KEY_SESSION] = session.toBundle()
        _isBuildingBook.value = true
        _screen.value = PhotobookScreen.Editor(session)
    }

    fun onBookBuilt() {
        _isBuildingBook.value = false
    }

    /** Leaves the editor for a new "Create new Book" screen. The next book deletes the editing copies of this one. */
    fun closeEditor() {
        _isBuildingBook.value = false
        _draft.value = BookDraft()
        savedState.remove<Bundle>(KEY_SESSION)
        _screen.value = PhotobookScreen.CreateBook
    }

    private companion object {
        const val PARALLEL_READS = 4
        const val KEY_SESSION = "ly.img.photobook.session"
    }
}

private fun EditorSession.toBundle() = Bundle().apply {
    putString("format", book.format.id)
    putString("style", book.style.id)
    putString("placement", placement.name)
    putBoolean("useExamples", useExamples)
    putStringArrayList("photoUris", ArrayList(photos.map { it.uri.toString() }))
    putIntArray("photoWidths", photos.map { it.width }.toIntArray())
    putIntArray("photoHeights", photos.map { it.height }.toIntArray())
}

/** Null when the saved format or style no longer exists, for example after an app update. */
private fun Bundle.toEditorSession(): EditorSession? {
    val format = BookFormat.All.firstOrNull { it.id == getString("format") } ?: return null
    val style = BookStyle.All.firstOrNull { it.id == getString("style") } ?: return null
    val widths = requireNotNull(getIntArray("photoWidths"))
    val heights = requireNotNull(getIntArray("photoHeights"))
    return EditorSession(
        book = Book(format = format, style = style),
        photos = requireNotNull(getStringArrayList("photoUris")).mapIndexed { index, uri ->
            Photo(uri = Uri.parse(uri), width = widths[index], height = heights[index])
        },
        placement = PhotoPlacement.valueOf(requireNotNull(getString("placement"))),
        useExamples = getBoolean("useExamples"),
    )
}
