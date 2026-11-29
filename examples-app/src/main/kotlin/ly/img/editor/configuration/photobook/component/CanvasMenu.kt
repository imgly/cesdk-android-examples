package ly.img.editor.configuration.photobook.component

import androidx.compose.runtime.Composable
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.core.component.CanvasMenu
import ly.img.editor.core.component.remember
import ly.img.editor.core.component.rememberBringForward
import ly.img.editor.core.component.rememberDelete
import ly.img.editor.core.component.rememberDuplicate
import ly.img.editor.core.component.rememberSendBackward

/**
 * The menu next to the selected block.
 */
@Composable
fun PhotobookConfiguration.rememberCanvasMenu() = CanvasMenu.remember {
    listBuilder = {
        CanvasMenu.ListBuilder.remember {
            add { CanvasMenu.Button.rememberBringForward() }
            add { CanvasMenu.Button.rememberSendBackward() }
            add { CanvasMenu.Button.rememberDuplicate() }
            add { CanvasMenu.Button.rememberDelete() }
        }
    }
}
