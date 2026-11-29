package ly.img.editor.configuration.photobook.sheet

import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import ly.img.editor.configuration.photobook.LayoutRequest
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.scene.PageKind
import ly.img.editor.configuration.photobook.scene.PageLayout
import ly.img.editor.configuration.photobook.scene.applyLayout
import ly.img.editor.configuration.photobook.scene.findLayouts
import ly.img.editor.configuration.photobook.scene.isPage
import ly.img.editor.configuration.photobook.scene.parentPage
import ly.img.editor.configuration.photobook.validation.BlockKind
import ly.img.editor.configuration.photobook.validation.Finding
import ly.img.editor.core.component.data.Height
import ly.img.editor.core.event.EditorEvent
import ly.img.editor.core.sheet.SheetStyle
import ly.img.editor.core.sheet.SheetType
import ly.img.editor.core.state.EditorViewMode
import ly.img.engine.DesignBlock

/*
 * The kit's sheets open in the editor's bottom sheet, which handles back, dragging and the insets.
 */

/** Opens "Check Book" with the findings of the last design check. */
fun PhotobookConfiguration.openChecks() {
    val sheet = SheetType.Custom(style = SheetStyle(maxHeight = Height.Fraction(SHEET_HEIGHT))) {
        ChecksSheet(
            findings = findings,
            blockName = { blockName(it) },
            onSelect = {
                closeSheet()
                showBlock(it.block)
            },
            onClose = { closeSheet() },
        )
    }
    editorContext.eventHandler.send(EditorEvent.Sheet.Open(sheet))
}

/**
 * Opens "Select Layout" for [page].
 *
 * @param isNewPage whether "Add Page" just created [page]. Closing the sheet removes such a page again while
 * it is blank.
 */
fun PhotobookConfiguration.openLayoutPicker(
    page: DesignBlock,
    isNewPage: Boolean,
) {
    val engine = editorContext.engine
    val sheet = SheetType.Custom(style = SheetStyle(maxHeight = Height.Fraction(SHEET_HEIGHT))) {
        LayoutPickerSheet(
            loadLayouts = { engine.findLayouts() },
            onApply = { layout, onDone ->
                editorContext.coroutineScope.launch {
                    val applied = layoutLock.withLock { tryApplyLayout(page, layout) }
                    onDone(applied)
                }
            },
            onClose = { closeSheet() },
        )
    }
    layoutRequest = LayoutRequest(page = page, isNewPage = isNewPage, sheet = sheet)
    editorContext.eventHandler.send(EditorEvent.Sheet.Open(sheet))
}

/** Removes the page from "Add Page" when the layout picker closes and the page is still blank. */
fun PhotobookConfiguration.onSheetClosed(sheet: SheetType) {
    val request = layoutRequest?.takeIf { it.sheet === sheet } ?: return
    layoutRequest = null
    if (!request.isNewPage) return
    val engine = editorContext.engine
    editorContext.coroutineScope.launch {
        // Waits for the layouts that are still being applied.
        layoutLock.withLock {
            if (engine.block.isValid(request.page) && engine.block.getChildren(request.page).isEmpty()) {
                engine.block.destroy(request.page)
                engine.editor.addUndoStep()
            }
        }
    }
}

private fun PhotobookConfiguration.closeSheet() {
    editorContext.eventHandler.send(EditorEvent.Sheet.Close(animate = true))
}

/** Applies [layout] to [page]. A layout that fails to load leaves the page as it is and shows a message. */
private suspend fun PhotobookConfiguration.tryApplyLayout(
    page: DesignBlock,
    layout: PageLayout,
): Boolean {
    val engine = editorContext.engine
    return try {
        engine.block.isValid(page) && engine.applyLayout(page, layout)
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Toast.makeText(editorContext.activity, "The layout could not be loaded.", Toast.LENGTH_SHORT).show()
        false
    }
}

/** The name of a finding's block in the check sheet: the text itself, or where the block is. */
private fun PhotobookConfiguration.blockName(finding: Finding): String {
    val engine = editorContext.engine
    if (!engine.block.isValid(finding.block)) return ""
    val page = if (engine.isPage(finding.block)) finding.block else engine.parentPage(finding.block)
    val pageName = page?.let { pageName(it) }.orEmpty()
    return when (finding.kind) {
        BlockKind.Text -> engine.block.getString(finding.block, "text/text").let {
            if (it.length > MAX_TEXT_LENGTH) it.take(MAX_TEXT_LENGTH - 1) + "…" else it
        }
        BlockKind.Image -> "Image on $pageName"
        BlockKind.Page -> pageName
        BlockKind.Other -> "Element on $pageName"
    }
}

private fun PhotobookConfiguration.pageName(page: DesignBlock): String {
    val engine = editorContext.engine
    return when (engine.block.getKind(page)) {
        PageKind.COVER -> "the cover"
        PageKind.SPINE -> "the spine"
        PageKind.BACK -> "the back"
        // The number in the pages overview, which counts the cover too.
        else -> "page ${engine.scene.getPages().indexOf(page) + 1}"
    }
}

/**
 * Opens the page editor on the page of [block] and selects [block]. The editor offers no event to open a
 * page by index, so the page is reached with "next page" and "previous page" steps.
 */
private fun PhotobookConfiguration.showBlock(block: DesignBlock) {
    val engine = editorContext.engine
    if (!engine.block.isValid(block)) return
    val page = (if (engine.isPage(block)) block else engine.parentPage(block)) ?: return
    val editMode = EditorViewMode.Edit()
    editorContext.eventHandler.send(EditorEvent.SetViewMode(editMode))
    editorContext.coroutineScope.launch {
        // The view mode change runs first, otherwise it resets the page. The editor keeps the mode it was sent,
        // and it sets the page right after it publishes the mode, so the steps start one dispatch later.
        withTimeoutOrNull(WAIT_LIMIT_MS) { editorContext.state.first { it.viewMode === editMode } } ?: return@launch
        yield()
        val pages = engine.scene.getPages()
        val steps = pages.indexOf(page) - pages.indexOf(engine.scene.getCurrentPage())
        repeat(kotlin.math.abs(steps)) {
            editorContext.eventHandler.send(
                if (steps > 0) EditorEvent.Navigation.ToNextPage() else EditorEvent.Navigation.ToPreviousPage(),
            )
        }
        // The editor has no signal for a page change, so the current page is read once a frame.
        withTimeoutOrNull(WAIT_LIMIT_MS) { while (engine.scene.getCurrentPage() != page) delay(FRAME_MS) } ?: return@launch
        if (block != page && engine.block.isValid(block) && engine.block.isAllowedByScope(block, "editor/select")) {
            engine.block.findAllSelected().forEach { engine.block.setSelected(it, false) }
            engine.block.setSelected(block, true)
        }
    }
}

private const val MAX_TEXT_LENGTH = 25
private const val WAIT_LIMIT_MS = 2000L
private const val FRAME_MS = 16L
private const val SHEET_HEIGHT = 0.5F
