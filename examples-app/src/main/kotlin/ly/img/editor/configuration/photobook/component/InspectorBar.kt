package ly.img.editor.configuration.photobook.component

import androidx.compose.runtime.Composable
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.iconPack.Layout
import ly.img.editor.configuration.photobook.scene.isJacketPage
import ly.img.editor.configuration.photobook.sheet.openLayoutPicker
import ly.img.editor.core.component.EditorComponentId
import ly.img.editor.core.component.InspectorBar
import ly.img.editor.core.component.remember
import ly.img.editor.core.component.rememberAdjustments
import ly.img.editor.core.component.rememberCrop
import ly.img.editor.core.component.rememberDelete
import ly.img.editor.core.component.rememberDuplicate
import ly.img.editor.core.component.rememberEditText
import ly.img.editor.core.component.rememberFilter
import ly.img.editor.core.component.rememberFormatText
import ly.img.editor.core.component.rememberReplace
import ly.img.editor.core.iconpack.IconPack
import ly.img.engine.DesignBlockType

/**
 * The bar for the selected block: "Change Layout" for the page, "Edit" and "Format" for text, and "Replace",
 * "Adjust", "Filter" and "Crop" for a photo. The style scene's permissions hide what a block does not allow.
 */
@Composable
fun PhotobookConfiguration.rememberInspectorBar() = InspectorBar.remember {
    listBuilder = {
        InspectorBar.ListBuilder.remember {
            add {
                InspectorBar.Button.remember {
                    id = { EditorComponentId("ly.img.photobook.inspectorBar.changeLayout") }
                    // The cover, the spine and the back keep the design of the style.
                    visible = {
                        editorContext.selection.type == DesignBlockType.Page &&
                            !editorContext.engine.isJacketPage(editorContext.selection.designBlock)
                    }
                    vectorIcon = { IconPack.Layout }
                    textString = { "Change Layout" }
                    onClick = {
                        openLayoutPicker(page = editorContext.selection.designBlock, isNewPage = false)
                    }
                }
            }
            add { InspectorBar.Button.rememberReplace() } // Photo
            add { InspectorBar.Button.rememberEditText() } // Text
            add { InspectorBar.Button.rememberFormatText() } // Text
            add { InspectorBar.Button.rememberAdjustments { textString = { "Adjust" } } } // Photo
            add { InspectorBar.Button.rememberFilter() } // Photo
            add { InspectorBar.Button.rememberCrop() } // Photo
            add { InspectorBar.Button.rememberDuplicate() } // Photo, text
            add { InspectorBar.Button.rememberDelete() } // Photo, text
        }
    }
}
