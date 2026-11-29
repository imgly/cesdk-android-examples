package ly.img.editor.configuration.photobook.component

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.callback.openPagesOverview
import ly.img.editor.configuration.photobook.iconPack.Layout
import ly.img.editor.configuration.photobook.scene.childrenTree
import ly.img.editor.configuration.photobook.scene.isJacketPage
import ly.img.editor.configuration.photobook.scene.isPhotoBlock
import ly.img.editor.configuration.photobook.scene.isUnfilledImageSlot
import ly.img.editor.configuration.photobook.scene.parentPage
import ly.img.editor.configuration.photobook.scene.visuallySorted
import ly.img.editor.configuration.photobook.sheet.openLayoutPicker
import ly.img.editor.core.component.Dock
import ly.img.editor.core.component.EditorComponentId
import ly.img.editor.core.component.remember
import ly.img.editor.core.component.rememberImagesLibrary
import ly.img.editor.core.event.EditorEvent
import ly.img.editor.core.iconpack.IconPack
import ly.img.editor.core.iconpack.Pages
import ly.img.editor.core.sheet.SheetType
import ly.img.editor.core.state.EditorViewMode

/**
 * The dock of the page editor: "Pages", "Layout" and "Photos". "Photos" opens the photo library for the
 * selected photo, or else for the first empty slot of the page, so a photo always lands in a slot of the
 * layout. The pages overview has its own dock, so this dock hides there.
 */
@Composable
fun PhotobookConfiguration.rememberDock() = Dock.remember {
    visible = {
        val state by editorContext.state.collectAsState()
        state.viewMode is EditorViewMode.Edit
    }
    horizontalArrangement = { Arrangement.SpaceEvenly }
    listBuilder = {
        Dock.ListBuilder.remember {
            add {
                Dock.Button.remember {
                    id = { EditorComponentId("ly.img.photobook.dock.pages") }
                    vectorIcon = { IconPack.Pages }
                    textString = { "Pages" }
                    onClick = { openPagesOverview() }
                }
            }
            add {
                Dock.Button.remember {
                    id = { EditorComponentId("ly.img.photobook.dock.layout") }
                    vectorIcon = { IconPack.Layout }
                    textString = { "Layout" }
                    // The cover, the spine and the back keep the design of the style.
                    enabled = {
                        val page = editorContext.engine.scene.getCurrentPage()
                        page != null && !editorContext.engine.isJacketPage(page)
                    }
                    onClick = {
                        editorContext.engine.scene.getCurrentPage()?.let { openLayoutPicker(page = it, isNewPage = false) }
                    }
                }
            }
            add {
                Dock.Button.rememberImagesLibrary {
                    textString = { "Photos" }
                    onClick = { openPhotoLibrary() }
                }
            }
        }
    }
}

/**
 * Selects the photo slot that a picked photo goes into, then opens the editor's "Replace" sheet for it. The
 * "Add" sheet would place a loose photo on the page.
 */
private fun PhotobookConfiguration.openPhotoLibrary() {
    val engine = editorContext.engine
    val page = engine.scene.getCurrentPage() ?: return
    val selected = engine.block.findAllSelected().firstOrNull {
        engine.isPhotoBlock(it) && engine.parentPage(it) == page
    }
    val slot = selected
        ?: engine.visuallySorted(engine.childrenTree(page)).firstOrNull { engine.isUnfilledImageSlot(it) }
    if (slot == null) {
        Toast.makeText(editorContext.activity, "This page has no empty photo slot. Select a photo to replace it.", Toast.LENGTH_LONG).show()
        return
    }
    if (slot != selected) {
        engine.block.findAllSelected().forEach { engine.block.setSelected(it, false) }
        engine.block.setSelected(slot, true)
    }
    val assetLibrary = requireNotNull(editorContext.configuration.value?.assetLibrary)
    editorContext.eventHandler.send(EditorEvent.Sheet.Open(SheetType.LibraryReplace(libraryCategory = assetLibrary.images())))
}
