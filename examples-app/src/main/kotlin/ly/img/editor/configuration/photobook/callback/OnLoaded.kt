package ly.img.editor.configuration.photobook.callback

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.photo.readPhoto
import ly.img.editor.configuration.photobook.scene.adoptNewPages
import ly.img.editor.configuration.photobook.scene.getPhotoFill
import ly.img.editor.configuration.photobook.scene.keepJacketInPlace
import ly.img.editor.configuration.photobook.scene.photoBlocks
import ly.img.editor.configuration.photobook.scene.setPlaceholderState
import ly.img.editor.configuration.photobook.scene.showAllPages
import ly.img.editor.configuration.photobook.sheet.openLayoutPicker
import ly.img.editor.configuration.photobook.validation.validateBook
import ly.img.editor.core.state.EditorViewMode

/**
 * Opens the pages overview, and then follows every change of the scene: it keeps the cover, spine and back
 * in place, sets up added pages, and checks the design again.
 */
suspend fun PhotobookConfiguration.onLoaded() {
    val engine = editorContext.engine
    // The editor sets up a loaded scene in a coroutine that resumes just before onLoaded runs: page 1, the page
    // editor, a new history. Yield so that set-up runs first, otherwise it replaces the pages overview.
    yield()
    openPagesOverview()
    onBookBuilt()
    scheduleCheck()

    var pageCount = engine.scene.getPages().size
    editorContext.coroutineScope.launch {
        engine.editor.onHistoryUpdatedWithKind().collect {
            // The PDF may no longer show the book, so the next preview exports it again.
            bookChangedSinceExport = true
            // "Add Page" inserts a blank page, which gets its layout from the layout picker. A duplicated
            // page brings its content along. The pages overview can also move a page past the jacket.
            val moved = engine.keepJacketInPlace()
            val pages = engine.scene.getPages()
            val adopted = engine.adoptNewPages(book.format)
            // The repair and the set-up join the step of the change, so one undo takes back both, and an undo
            // never brings a page back without its set-up. The removal updates the history again, and that
            // pass finds nothing to do, so one pass handles both.
            if (moved || adopted.isNotEmpty()) {
                engine.editor.removeUndoStep()
                engine.editor.addUndoStep()
            }
            // The pages overview shows the page order it had before the repair, so it is rebuilt.
            if (moved && editorContext.state.value.viewMode is EditorViewMode.Pages) openPagesOverview()
            // "Replace" fills a slot, but leaves it a placeholder with its "+" button.
            engine.photoBlocks()
                .filter { engine.block.isPlaceholderEnabled(it) && engine.getPhotoFill(it).uri.isNotEmpty() }
                .forEach { engine.setPlaceholderState(it, isPlaceholder = false) }
            adopted
                .filter { pages.size > pageCount && engine.block.getChildren(it).isEmpty() }
                .forEach { openLayoutPicker(page = it, isNewPage = true) }
            pageCount = pages.size
            scheduleCheck()
        }
    }
    editorContext.coroutineScope.launch { showPagesInOverview() }
    observeEditorEditMode()
}

/**
 * Shows every page while the pages overview is open. The page editor hides every page but the current
 * one, and so does
 * selecting a page in the overview, which renders hidden pages blank. The pages are shown only once the
 * overview is open: before, the editor still follows the page at the center of the camera, and with every
 * page shown that is no longer the current one.
 */
private suspend fun PhotobookConfiguration.showPagesInOverview() {
    val engine = editorContext.engine
    val overviewOpened = editorContext.state.map { it.viewMode is EditorViewMode.Pages }.distinctUntilChanged()
    merge(overviewOpened.map { }, engine.event.subscribe().map { }).collect {
        val inOverview = editorContext.state.value.viewMode is EditorViewMode.Pages
        if (inOverview && engine.scene.getPages().any { !engine.block.isVisible(it) }) {
            engine.showAllPages()
        }
    }
}

/** Checks the design shortly after the last change, so a burst of changes runs one check. */
private fun PhotobookConfiguration.scheduleCheck() {
    checkJob?.cancel()
    checkJob = editorContext.coroutineScope.launch {
        delay(CHECK_DELAY_MS)
        val engine = editorContext.engine
        if (engine.scene.get() == null) return@launch
        findings = engine.validateBook { uri ->
            // A photo that cannot be read is stored as null, and getOrPut would read it again on every check.
            if (photoSizes.containsKey(uri)) {
                photoSizes[uri]
            } else {
                readPhoto(editorContext.activity, android.net.Uri.parse(uri))
                    .takeIf { it.width > 0 && it.height > 0 }
                    ?.let { it.width to it.height }
                    .also { photoSizes[uri] = it }
            }
        }
    }
}

private const val CHECK_DELAY_MS = 300L
