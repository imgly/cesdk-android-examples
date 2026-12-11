package ly.img.editor.configuration.memories.callback

import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import ly.img.editor.configuration.memories.MemoriesConfiguration
import ly.img.editor.configuration.memories.MemoriesViewModel
import ly.img.editor.configuration.memories.extension.onLoadAssetSources
import ly.img.editor.configuration.memories.scene.createBurstImages
import ly.img.editor.configuration.memories.scene.createMainImageSequence
import ly.img.editor.configuration.memories.scene.createSlideshowScene
import ly.img.editor.configuration.memories.scene.createTitleBlock
import ly.img.editor.configuration.memories.scene.setupEventSubscriptions
import ly.img.editor.configuration.memories.scene.setupTracks
import ly.img.editor.configuration.memories.style.VideoStyles
import ly.img.editor.configuration.memories.style.loadStyleThumbnails
import ly.img.editor.configuration.memories.util.AnimationPair
import ly.img.editor.configuration.memories.util.Animations
import ly.img.editor.configuration.memories.util.CANVAS_PADDING_DP
import ly.img.editor.core.EditorScope
import ly.img.editor.core.component.data.Insets
import ly.img.editor.core.event.EditorEvent
import ly.img.engine.DesignBlock

/**
 * The slideshow is edited through the dock and the timeline strip, so the canvas does not pan, zoom
 * or rotate. The editor sets its own touch settings before onCreate, so these override them.
 */
private fun EditorScope.lockCanvas() {
    with(editorContext.engine.editor) {
        setSettingBoolean("touch/singlePointPanning", false)
        setSettingEnum("touch/pinchAction", "None")
        setSettingEnum("touch/rotateAction", "None")
    }
}

private fun EditorScope.applyCanvasPadding() {
    editorContext.eventHandler.send(EditorEvent.Insets.SetExtra(insets = Insets(CANVAS_PADDING_DP.dp)))
}

fun MemoriesConfiguration.onCreateConfiguration(viewModel: MemoriesViewModel): (suspend EditorScope.() -> Unit) = onCreate@{
    val engine = editorContext.engine
    engine.editor.setSettingBoolean("clip/defaultTransitionOverlapEnabled", false)
    showLoading = true
    viewModel.setEditorContext(editorContext)
    lockCanvas()

    // After Android discards the activity, the engine restores the slideshow with every edit, so only the state outside
    // the scene is set up again.
    val restoredPage = engine.scene.get()?.let { engine.scene.getPages().first() }
    val page = restoredPage ?: createSlideshowScene(engine)
    onLoadAssetSources()
    // Resolve the style picker thumbnails from the custom asset source now that it is registered.
    viewModel.setStyleThumbnails(engine.loadStyleThumbnails())

    // Without this the engine flattens the slideshow's tracks on snapshot-restore (e.g. undo): it
    // strips "foreground" tracks and reparents their clips to the page. Must be set after the
    // scene exists.
    engine.editor.setSettingBoolean("features/removeForegroundTracksOnSceneLoad", false)

    val animationPairs = Animations.createAnimationPairs()
    viewModel.setAnimationPairs(animationPairs)
    if (restoredPage == null) buildSlideshow(page, viewModel, animationPairs)

    viewModel.initializeEditorState()
    showLoading = false

    setupEventSubscriptions(engine, editorContext, viewModel)
    applyCanvasPadding()
}

private suspend fun EditorScope.buildSlideshow(
    page: DesignBlock,
    viewModel: MemoriesViewModel,
    animationPairs: List<AnimationPair>,
) {
    val engine = editorContext.engine
    val tracks = setupTracks(engine, page)

    val images = viewModel.gridImages.first()
    val hasTitle = createTitleBlock(engine, page, viewModel.videoTitle.first(), tracks.textTrack)
    createBurstImages(engine, page, runCatching { viewModel.getContext() }.getOrNull(), images, hasTitle)

    // Every clip on one media track, blended by the default style's transition. A style chosen
    // later re-blends them (see applyStyleToSlideshow), which is why nothing else here assumes a
    // particular overlap. Returns where the engine's reflow put the end of the montage.
    val totalDuration = createMainImageSequence(
        engine = engine,
        page = page,
        images = images,
        hasTitle = hasTitle,
        animationPairs = animationPairs,
        transition = VideoStyles.DEFAULT.transition,
    )
    engine.block.setDuration(page, duration = totalDuration)
    engine.block.setDuration(tracks.backgroundBlock, duration = totalDuration)

    engine.block.fillParent(tracks.backgroundTrack)
    engine.block.fillParent(tracks.textTrack)
}
