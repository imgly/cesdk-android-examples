package ly.img.editor.configuration.photobook.callback

import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.core.event.EditorEvent
import ly.img.editor.core.state.EditorViewMode

/**
 * Opens the pages overview, or rebuilds it after the kit changed the page order. The pages stay hidden until
 * the overview is open, see [showPagesInOverview].
 */
fun PhotobookConfiguration.openPagesOverview() {
    editorContext.eventHandler.send(EditorEvent.SetViewMode(EditorViewMode.Pages()))
}
