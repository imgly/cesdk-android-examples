package ly.img.editor.configuration.postcard.callback

import android.content.res.Configuration
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import ly.img.editor.configuration.postcard.PostcardConfigurationBuilder
import ly.img.editor.core.state.EditorViewMode
import ly.img.engine.SceneAutoLayoutDirection

/**
 * The callback that is invoked when the editor is loaded and ready to be used.
 */
suspend fun PostcardConfigurationBuilder.onLoaded() {
    coroutineScope {
        launch { observeEditorViewMode() }
        launch { observeEditorEditMode() }
        launch { observePageChange() }
    }
}

/**
 * Function that replaces the undo history whenever the editor shows another page, so that undo and redo
 * only reach the changes made on the current page.
 */
suspend fun PostcardConfigurationBuilder.observePageChange() {
    val engine = editorContext.engine
    engine.scene.onActiveChanged()
        .onStart { emit(Unit) }
        .collectLatest {
            if (engine.scene.get() == null) return@collectLatest
            val pages = engine.scene.getPages()
            // The editor shows a page by hiding the others; preview mode shows all of them, so it has no shown page.
            // getCurrentPage is no signal here, because it follows the camera and the selection.
            val shownPage = { pages.singleOrNull { engine.block.isValid(it) && engine.block.isVisible(it) } }
            var lastShownPage = shownPage()
            engine.event.subscribe(pages)
                .mapNotNull { shownPage() }
                .collect { page ->
                    if (lastShownPage != null && page != lastShownPage) {
                        val oldHistory = engine.editor.getActiveHistory()
                        engine.editor.setActiveHistory(engine.editor.createHistory())
                        engine.editor.destroyHistory(oldHistory)
                        engine.editor.addUndoStep()
                    }
                    lastShownPage = page
                }
        }
}

/**
 * Function that displays both pages vertically stacked and zooms out so that both of the pages are visible
 * when the [EditorViewMode] is preview.
 */
suspend fun PostcardConfigurationBuilder.observeEditorViewMode(stackSpacing: Float = 16F) {
    editorContext.state
        .distinctUntilChangedBy { it.viewMode to it.insets }
        .filter { it.viewMode is EditorViewMode.Preview }
        .collect { state ->
            val engine = editorContext.engine
            // Display pages vertically stacked
            val direction = if (editorContext.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                SceneAutoLayoutDirection.HORIZONTAL
            } else {
                SceneAutoLayoutDirection.VERTICAL
            }
            engine.scene
                .get()
                ?.takeIf { engine.scene.getAutoLayout(it) != null }
                ?.let {
                    engine.scene.setAutoLayout(it, direction)
                    engine.block.setFloat(block = it, property = "scene/pageSpacing", value = stackSpacing)
                }
            // Display both pages in preview mode
            engine.scene.getPages().forEach {
                engine.block.setVisible(block = it, visible = true)
            }
            engine.scene.immediateZoomToBlock(
                block = requireNotNull(engine.scene.get()),
                paddingLeft = state.insets.left.value,
                paddingTop = state.insets.top.value,
                paddingRight = state.insets.right.value,
                paddingBottom = 0F,
                forceUpdate = true,
            )
        }
}
