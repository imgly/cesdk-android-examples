import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import ly.img.editor.Editor
import ly.img.editor.core.EditorContext
import ly.img.editor.core.EditorScope
import ly.img.editor.core.ScopedProperty
import ly.img.editor.core.component.Dock
import ly.img.editor.core.component.EditorComponentId
import ly.img.editor.core.component.NavigationBar
import ly.img.editor.core.component.Timeline
import ly.img.editor.core.component.UnalignedListBuilder
import ly.img.editor.core.component.remember
import ly.img.editor.core.component.rememberAddAudio
import ly.img.editor.core.component.rememberAddClip
import ly.img.editor.core.component.rememberAudiosLibrary
import ly.img.editor.core.component.rememberCamera
import ly.img.editor.core.component.rememberCloseEditor
import ly.img.editor.core.component.rememberLibrary
import ly.img.editor.core.component.rememberMusic
import ly.img.editor.core.component.rememberOverlaysLibrary
import ly.img.editor.core.component.rememberPlayPause
import ly.img.editor.core.component.rememberRedo
import ly.img.editor.core.component.rememberStickersAndShapesLibrary
import ly.img.editor.core.component.rememberSystemGallery
import ly.img.editor.core.component.rememberTextLibrary
import ly.img.editor.core.component.rememberTimecode
import ly.img.editor.core.component.rememberToggleExpanded
import ly.img.editor.core.component.rememberUndo
import ly.img.editor.core.component.rememberVoiceover
import ly.img.editor.core.configuration.EditorConfiguration
import ly.img.editor.core.configuration.EditorConfigurationBuilder
import ly.img.editor.core.configuration.EditorLayout
import ly.img.editor.core.configuration.remember
import ly.img.editor.core.configuration.then

private const val TAG = "EditorLayout"

// Add this composable to your NavHost.
// The demo starts side by side and switches the layout while the editor is open. EditorLayoutBuilderEditor and
// EditorLayoutSubclassEditor set the layout once. They are not mounted; they exist so that every snippet the guide
// renders is compiled.
@Composable
fun EditorLayoutEditorSolution(
    license: String,
    onClose: (Throwable?) -> Unit,
) {
    // highlight-android-state
    var selectedLayout by rememberSaveable { mutableStateOf(EditorLayout.SIDE_BY_SIDE) }
    // highlight-android-state

    Editor(
        license = license, // pass null or empty for evaluation mode with watermark
        configuration = {
            EditorConfiguration.remember {
                onCreate = { createEditorLayoutDemoScene(editorContext) }
                // highlight-android-live-switch
                layout = { selectedLayout }
                navigationBar = {
                    NavigationBar.remember {
                        listBuilder = {
                            NavigationBar.ListBuilder.remember {
                                aligned(alignment = Alignment.Start) {
                                    add { NavigationBar.Button.rememberCloseEditor() }
                                }
                                aligned(alignment = Alignment.End) {
                                    add {
                                        NavigationBar.Button.remember {
                                            id = { EditorComponentId("my.package.navigationBar.button.switchLayout") }
                                            textString = { "Switch Layout" }
                                            onClick = {
                                                selectedLayout = if (selectedLayout == EditorLayout.SIDE_BY_SIDE) {
                                                    EditorLayout.STACKED
                                                } else {
                                                    EditorLayout.SIDE_BY_SIDE
                                                }
                                            }
                                        }
                                    }
                                    add { NavigationBar.Button.rememberUndo() }
                                    add { NavigationBar.Button.rememberRedo() }
                                }
                            }
                        }
                    }
                }
                // highlight-android-live-switch
                // highlight-android-read-back
                onLoaded = {
                    editorContext.state
                        .map { it.layout }
                        .distinctUntilChanged()
                        .collect { layout ->
                            Log.i(TAG, "The editor shows the layout $layout")
                        }
                }
                // highlight-android-read-back
                addEditorLayoutVideoPanels(builder = this)
            }
        },
        onClose = onClose,
    )
}

@Composable
private fun EditorLayoutBuilderEditor(
    license: String,
    onClose: (Throwable?) -> Unit,
) {
    Editor(
        license = license,
        configuration = {
            EditorConfiguration.remember {
                onCreate = { createEditorLayoutDemoScene(editorContext) }
                // highlight-android-builder
                layout = { EditorLayout.SIDE_BY_SIDE }
                // highlight-android-builder
                addEditorLayoutVideoPanels(builder = this)
            }
        },
        onClose = onClose,
    )
}

@Composable
private fun EditorLayoutSubclassEditor(
    license: String,
    onClose: (Throwable?) -> Unit,
) {
    Editor(
        license = license,
        configuration = {
            // highlight-android-subclass-compose
            EditorConfiguration.remember(::SideBySideConfigurationBuilder) {
                addEditorLayoutVideoPanels(builder = this)
            }
                // highlight-android-subclass-compose
                .then { onCreate = { createEditorLayoutDemoScene(editorContext) } }
        },
        onClose = onClose,
    )
}

// highlight-android-subclass
class SideBySideConfigurationBuilder : EditorConfigurationBuilder() {
    override var layout: ScopedProperty<EditorScope, EditorLayout>? = { EditorLayout.SIDE_BY_SIDE }
}
// highlight-android-subclass

// highlight-android-bottom-panel
// Adds what the side-by-side column holds: the timeline as the bottom panel, and the dock.
fun addEditorLayoutVideoPanels(builder: EditorConfigurationBuilder) {
    builder.bottomPanel = {
        Timeline.remember {
            headerListBuilder = {
                Timeline.HeaderListBuilder.remember {
                    aligned(alignment = Alignment.Start) {
                        add { Timeline.Label.rememberTimecode() }
                    }
                    aligned(alignment = Alignment.CenterHorizontally) {
                        add { Timeline.Button.rememberPlayPause() }
                    }
                    aligned(alignment = Alignment.End) {
                        add { Timeline.Button.rememberToggleExpanded() }
                    }
                }
            }
            addClipButton = {
                Timeline.Button.rememberAddClip {
                    optionsBuilder = {
                        UnalignedListBuilder.remember {
                            add { Timeline.AddClipOption.rememberCamera() }
                            add { Timeline.AddClipOption.rememberLibrary() }
                        }
                    }
                }
            }
            addAudioButton = {
                Timeline.Button.rememberAddAudio {
                    optionsBuilder = {
                        UnalignedListBuilder.remember {
                            add { Timeline.AddAudioOption.rememberMusic() }
                            add { Timeline.AddAudioOption.rememberVoiceover() }
                        }
                    }
                }
            }
        }
    }
    builder.dock = {
        Dock.remember {
            listBuilder = {
                Dock.ListBuilder.remember {
                    add { Dock.Button.rememberSystemGallery() }
                    add { Dock.Button.rememberOverlaysLibrary() }
                    add { Dock.Button.rememberTextLibrary() }
                    add { Dock.Button.rememberStickersAndShapesLibrary() }
                    add { Dock.Button.rememberAudiosLibrary() }
                }
            }
        }
    }
}
// highlight-android-bottom-panel

// Demo scaffolding, not part of the lesson: a video template with several clips, text and audio, so the timeline
// has tracks to show, and the asset sources that the dock and the timeline buttons open.
private suspend fun createEditorLayoutDemoScene(editorContext: EditorContext) {
    val engine = editorContext.engine
    engine.scene.load(
        sceneUri = editorContext.baseUri.buildUpon()
            .appendPath("ly.img.templates")
            .appendPath("templates")
            .appendPath("milli-surf-school.scene")
            .build(),
    )
    // The template opens on a blurred intro, so start where its clips show.
    engine.scene.getCurrentPage()?.let { page -> engine.block.setPlaybackTime(page, time = 7.0) }
    // The template turns off every scope of its blocks, so a user could not select or edit a clip.
    val scopes = engine.editor.findAllScopes()
    engine.block.findAll().forEach { block ->
        scopes.forEach { scope -> engine.block.setScopeEnabled(block, key = scope, enabled = true) }
    }
    listOf(
        "ly.img.image",
        "ly.img.video",
        "ly.img.audio",
        "ly.img.sticker",
        "ly.img.vector.shape",
        "ly.img.typeface",
        "ly.img.text",
    ).forEach { sourceId ->
        engine.asset.addLocalSourceFromJSON(
            contentUri = editorContext.baseUri.buildUpon()
                .appendPath(sourceId)
                .appendPath("content.json")
                .build(),
        )
    }
}
