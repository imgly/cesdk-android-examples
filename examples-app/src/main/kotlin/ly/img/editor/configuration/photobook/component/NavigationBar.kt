package ly.img.editor.configuration.photobook.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.callback.openPagesOverview
import ly.img.editor.configuration.photobook.callback.openPreview
import ly.img.editor.configuration.photobook.callback.requestClose
import ly.img.editor.configuration.photobook.iconPack.TaskAlt
import ly.img.editor.configuration.photobook.sheet.openChecks
import ly.img.editor.core.component.EditorComponentId
import ly.img.editor.core.component.EditorTrigger
import ly.img.editor.core.component.NavigationBar
import ly.img.editor.core.component.remember
import ly.img.editor.core.component.rememberRedo
import ly.img.editor.core.component.rememberUndo
import ly.img.editor.core.iconpack.ArrowBack
import ly.img.editor.core.iconpack.Export
import ly.img.editor.core.iconpack.IconPack
import ly.img.editor.core.state.EditorViewMode

/**
 * Back, undo, redo, check and export. Back leaves the page editor for the pages overview, and the pages
 * overview for "Create new Book". Check opens the design check with its number of issues. Export opens the
 * book preview, which exports the print PDF.
 */
@Composable
fun PhotobookConfiguration.rememberNavigationBar() = NavigationBar.remember {
    scope = {
        val historyTrigger by EditorTrigger.remember {
            editorContext.engine.editor.onHistoryUpdatedWithKind()
        }
        remember(this, historyTrigger) {
            NavigationBar.Scope(parentScope = this)
        }
    }
    listBuilder = {
        NavigationBar.ListBuilder.remember {
            aligned(alignment = Alignment.Start) {
                add {
                    NavigationBar.Button.remember {
                        id = { EditorComponentId("ly.img.photobook.navigationBar.back") }
                        vectorIcon = { IconPack.ArrowBack }
                        contentDescription = { "Back" }
                        onClick = {
                            if (editorContext.state.value.viewMode is EditorViewMode.Pages) {
                                requestClose()
                            } else {
                                openPagesOverview()
                            }
                        }
                    }
                }
            }
            aligned(alignment = Alignment.End) {
                add { NavigationBar.Button.rememberUndo() }
                add { NavigationBar.Button.rememberRedo() }
                add {
                    NavigationBar.Button.remember {
                        id = { EditorComponentId("ly.img.photobook.navigationBar.check") }
                        vectorIcon = { IconPack.TaskAlt }
                        textString = {
                            when (val count = findings?.size) {
                                null, 0 -> "Check"
                                1 -> "1 Issue"
                                else -> "$count Issues"
                            }
                        }
                        onClick = { openChecks() }
                    }
                }
                add {
                    NavigationBar.Button.remember {
                        id = { EditorComponentId("ly.img.photobook.navigationBar.export") }
                        vectorIcon = { IconPack.Export }
                        textString = { "Export" }
                        onClick = { openPreview() }
                    }
                }
            }
        }
    }
}
