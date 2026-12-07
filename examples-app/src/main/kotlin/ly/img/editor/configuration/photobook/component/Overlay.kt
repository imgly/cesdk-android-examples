package ly.img.editor.configuration.photobook.component

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.callback.openPagesOverview
import ly.img.editor.configuration.photobook.callback.requestClose
import ly.img.editor.configuration.photobook.render.PdfPageRenderer
import ly.img.editor.configuration.photobook.render.previewPages
import ly.img.editor.configuration.photobook.screen.BookPreviewScreen
import ly.img.editor.configuration.photobook.widget.ExportSheet
import ly.img.editor.configuration.photobook.widget.ExportState
import ly.img.editor.core.component.EditorComponent
import ly.img.editor.core.component.remember
import ly.img.editor.core.event.EditorEvent
import ly.img.editor.core.state.EditorViewMode
import ly.img.engine.MimeType

/**
 * Everything the kit draws over the editor: the book preview, the export progress, the leave dialog, and the
 * back handling between the pages overview and "Create new Book".
 */
@Composable
fun PhotobookConfiguration.rememberOverlay() = EditorComponent.remember {
    decoration = { PhotobookOverlay() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotobookConfiguration.PhotobookOverlay() {
    val state by editorContext.state.collectAsState()

    // The editor turns back in the pages overview into "go to the page editor". In this kit, back from the
    // pages overview leaves the book, and back from the page editor opens the pages overview.
    val leavesPages = state.viewMode is EditorViewMode.Pages && state.activeSheet == null
    val leavesEdit = state.viewMode is EditorViewMode.Edit && !state.isBackHandlerEnabled
    BackHandler(enabled = leavesPages || leavesEdit) {
        if (leavesPages) {
            requestClose()
        } else {
            openPagesOverview()
        }
    }

    Overlay(
        backHandler = {},
        closeConfirmationDialog = {
            if (showCloseConfirmationDialog) {
                CloseConfirmationDialog(
                    title = { Text("Leave this book?") },
                    text = { Text("The book is not saved. Export it as PDF to keep it.") },
                    confirmButton = {
                        TextButton(onClick = {
                            showCloseConfirmationDialog = false
                            editorContext.eventHandler.send(EditorEvent.CloseEditor())
                        }) { Text("Leave") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCloseConfirmationDialog = false }) { Text("Stay") }
                    },
                )
            }
        },
    )

    if (showPreview) {
        val pages = remember { editorContext.engine.previewPages() }
        val file = exportedFile
        // Opened off the main thread. A damaged PDF closes the preview, and the next preview exports again.
        val renderer by produceState<PdfPageRenderer?>(initialValue = null, file) {
            val opened = file?.let { withContext(Dispatchers.IO) { runCatching { PdfPageRenderer(it, pages) }.getOrNull() } }
            if (file != null && opened == null) {
                Toast.makeText(editorContext.activity, "The PDF could not be opened.", Toast.LENGTH_SHORT).show()
                exportedFile = null
                showPreview = false
            }
            value = opened
            awaitDispose { opened?.close() }
        }
        BackHandler { showPreview = false }
        BookPreviewScreen(
            pages = pages,
            renderer = renderer,
            onBack = { showPreview = false },
            onShare = { file?.let { shareFile(file = it, mimeType = MimeType.PDF) } },
            modifier = Modifier.clickable(enabled = false, onClick = {}),
        )
    }

    exportState?.let { exportState ->
        BackHandler { dismissExport() }
        ExportSheet(state = exportState, onDismiss = { dismissExport() })
    }
}

/** Closes the export sheet. A running export stops, and the preview closes, because it has no PDF to show. */
private fun PhotobookConfiguration.dismissExport() {
    if (exportState is ExportState.Running) {
        editorContext.eventHandler.send(EditorEvent.Export.Cancel())
    }
    exportState = null
    if (exportedFile == null) showPreview = false
}
