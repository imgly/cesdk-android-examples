@file:Suppress("UnusedReceiverParameter")

package ly.img.editor.configuration.video.component

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ly.img.editor.configuration.video.VideoConfigurationBuilder
import ly.img.editor.configuration.video.iconPack.IconPack
import ly.img.editor.configuration.video.iconPack.SplitView
import ly.img.editor.core.R
import ly.img.editor.core.component.EditorComponentId
import ly.img.editor.core.component.EditorTrigger
import ly.img.editor.core.component.NavigationBar
import ly.img.editor.core.component.remember
import ly.img.editor.core.component.rememberCloseEditor
import ly.img.editor.core.component.rememberExport
import ly.img.editor.core.component.rememberRedo
import ly.img.editor.core.component.rememberUndo
import ly.img.editor.core.configuration.EditorLayout
import kotlin.time.Duration.Companion.milliseconds

/**
 * The configuration of the component that is displayed as horizontal list of items at the top of the editor.
 */
@Composable
fun VideoConfigurationBuilder.rememberNavigationBar() = NavigationBar.remember {
    scope = {
        val activeSceneTrigger by EditorTrigger.remember {
            editorContext.engine.scene.onActiveChanged()
        }
        val historyTrigger by EditorTrigger.remember(activeSceneTrigger) {
            editorContext.engine.editor.onHistoryUpdatedWithKind()
        }
        // Update NavigationBar whenever the active scene or editor history changes.
        remember(this, historyTrigger) {
            NavigationBar.Scope(parentScope = this)
        }
    }
    listBuilder = {
        NavigationBar.ListBuilder.remember {
            aligned(alignment = Alignment.Start) {
                add { NavigationBar.Button.rememberCloseEditor() }
            }
            aligned(alignment = Alignment.End) {
                // highlight-starter-kit-layout-button
                // Uncomment to let app users switch between stacked and side by side.
                // add { rememberLayoutButton() }
                // highlight-starter-kit-layout-button
                add { NavigationBar.Button.rememberUndo() }
                add { NavigationBar.Button.rememberRedo() }
                add {
                    NavigationBar.Button.rememberExport {
                        enabled = {
                            // Show export button if the duration of scene is greater than 0
                            remember(this) {
                                editorContext.engine.scene.get()?.let {
                                    editorContext.engine.block.getDuration(it) > 0
                                } ?: false
                            }
                        }
                    }
                }
            }
        }
    }
}

// Longer than the editor takes to report a switch after a pick, otherwise the notice shows although the editor switches.
private val LAYOUT_NOTICE_WAIT = 500.milliseconds

/**
 * A button that switches the editor layout between stacked and side by side, through
 * [VideoConfigurationBuilder.layoutPreference]. The navigation bar does not show it by default: uncomment its line in
 * [rememberNavigationBar] to let app users choose. Where side by side does not apply, such as on a phone in portrait,
 * the editor stays stacked and shows the choice after the next rotation. A pick of side by side then shows a short notice.
 */
@Composable
fun VideoConfigurationBuilder.rememberLayoutButton() = NavigationBar.Button.remember {
    id = { EditorComponentId("ly.img.starterkit.video.navigationBar.button.layout") }
    vectorIcon = { IconPack.SplitView }
    contentDescription = {
        if (layoutPreference == EditorLayout.SIDE_BY_SIDE) {
            stringResource(R.string.ly_img_editor_navigation_bar_button_layout_stacked)
        } else {
            stringResource(R.string.ly_img_editor_navigation_bar_button_layout_side_by_side)
        }
    }
    var noticeJob: Job? = null
    onClick = {
        // Cancelled on each tap, otherwise the wait of an earlier pick sees a later pick of side by side and shows the notice twice.
        noticeJob?.cancel()
        val pick = if (layoutPreference == EditorLayout.SIDE_BY_SIDE) EditorLayout.STACKED else EditorLayout.SIDE_BY_SIDE
        layoutPreference = pick
        if (pick == EditorLayout.SIDE_BY_SIDE) {
            noticeJob = editorContext.coroutineScope.launch {
                // The editor state reports a switch and reports nothing when the editor stays stacked, so the wait has a limit.
                val switched = withTimeoutOrNull(LAYOUT_NOTICE_WAIT) {
                    editorContext.state.first { it.layout == EditorLayout.SIDE_BY_SIDE }
                }
                if (switched == null && layoutPreference == EditorLayout.SIDE_BY_SIDE) {
                    val notice = R.string.ly_img_editor_navigation_bar_layout_notice_needs_wider_screen
                    Toast.makeText(editorContext.activity, notice, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
