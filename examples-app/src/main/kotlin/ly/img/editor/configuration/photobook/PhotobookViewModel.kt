package ly.img.editor.configuration.photobook

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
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
 */
class PhotobookViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val _screen = MutableStateFlow<PhotobookScreen>(PhotobookScreen.CreateBook)
    val screen: StateFlow<PhotobookScreen> = _screen.asStateFlow()

    private val _draft = MutableStateFlow(BookDraft())
    val draft: StateFlow<BookDraft> = _draft.asStateFlow()

    /** Whether the editor still builds the scene of the book, so the "Creating" screen stays on top. */
    private val _isBuildingBook = MutableStateFlow(false)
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
            _isBuildingBook.value = true
            _screen.value = PhotobookScreen.Editor(
                EditorSession(book = draft.toBook(), photos = photos, placement = draft.placement),
            )
        }
    }

    /** Opens the editor with [photos], the example photos, and the example captions of the style. */
    fun createExampleBook(photos: List<Photo>) {
        val draft = _draft.value
        _isBuildingBook.value = true
        _screen.value = PhotobookScreen.Editor(
            EditorSession(book = draft.toBook(), photos = photos, placement = draft.placement, useExamples = true),
        )
    }

    fun onBookBuilt() {
        _isBuildingBook.value = false
    }

    /** Leaves the editor for a new "Create new Book" screen. The next book deletes the editing copies of this one. */
    fun closeEditor() {
        _isBuildingBook.value = false
        _draft.value = BookDraft()
        _screen.value = PhotobookScreen.CreateBook
    }

    private companion object {
        const val PARALLEL_READS = 4
    }
}
