import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import ly.img.engine.CameraPadding
import ly.img.engine.CameraPositionClamp
import ly.img.engine.CameraTarget
import ly.img.engine.CameraZoomClamp
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.ZoomAutoFitAxis

data class SetZoomLevelSummary(
    val zoom100: Float,
    val zoom50: Float,
    val autoFitEnabled: Boolean,
    val autoFitDisabled: Boolean,
    val zoomClampingEnabled: Boolean,
    val positionClampingEnabled: Boolean,
    val finalZoom: Float,
)

suspend fun setZoomLevel(engine: Engine): SetZoomLevelSummary = coroutineScope {
    val scene = engine.scene.create()

    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    // highlight-android-get-set-zoom-level
    engine.scene.setZoomLevel(level = 1F)
    val zoom100 = engine.scene.getZoomLevel()

    engine.scene.setZoomLevel(level = zoom100 * 0.5F)
    val zoom50 = engine.scene.getZoomLevel()
    // highlight-android-get-set-zoom-level

    // highlight-android-zoom-to-block
    engine.scene.zoomToBlock(
        block = page,
        paddingLeft = 20F,
        paddingTop = 20F,
        paddingRight = 20F,
        paddingBottom = 20F,
    )

    engine.scene.immediateZoomToBlock(
        block = page,
        paddingLeft = 20F,
        paddingTop = 20F,
        paddingRight = 20F,
        paddingBottom = 20F,
        forceUpdate = true,
    )
    // highlight-android-zoom-to-block

    // highlight-android-zoom-to-blocks
    engine.scene.zoomToBlocks(
        blocks = engine.scene.getPages(),
        paddingLeft = 20F,
        paddingTop = 20F,
        paddingRight = 20F,
        paddingBottom = 20F,
    )
    // highlight-android-zoom-to-blocks

    // highlight-android-camera-position
    val cameraPosition = engine.scene.getCameraPosition(scene)
    engine.scene.setCameraPosition(scene, x = cameraPosition.x + 100F, y = cameraPosition.y)
    // highlight-android-camera-position

    // highlight-android-set-camera-view
    val moveResult = engine.scene.setCameraView(
        scene = scene,
        target = CameraTarget(centerOn = page, zoomLevel = 1.5F),
    )
    // highlight-android-set-camera-view

    // highlight-android-get-camera-state
    val camera = engine.scene.getCameraState(scene)
    val pageLeftInViewport = engine.block.getGlobalBoundingBoxX(page) * camera.scale + camera.translation.x
    val scrollableRect = engine.scene.getScrollableRect(scene)
    // highlight-android-get-camera-state

    // highlight-android-visible-rect
    val visibleRect = engine.scene.getVisibleRect(scene)
    val pageIsFullyVisible = visibleRect.contains(0F, 0F, 800F, 600F)
    // highlight-android-visible-rect

    // highlight-android-viewport-conversion
    val tapInScene = engine.scene.viewportToScene(scene, x = 120F, y = 80F)
    val tapInViewport = engine.scene.sceneToViewport(scene, x = tapInScene.x, y = tapInScene.y)
    // highlight-android-viewport-conversion

    // highlight-android-auto-fit-blocks
    engine.scene.enableZoomAutoFit(
        blocks = engine.scene.getPages(),
        axis = ZoomAutoFitAxis.HORIZONTAL,
        paddingLeft = 20F,
        paddingRight = 20F,
    )
    // highlight-android-auto-fit-blocks

    // highlight-android-auto-fit-zoom
    engine.scene.enableZoomAutoFit(
        block = page,
        axis = ZoomAutoFitAxis.BOTH,
        paddingLeft = 20F,
        paddingTop = 20F,
        paddingRight = 20F,
        paddingBottom = 20F,
    )
    val autoFitEnabled = engine.scene.isZoomAutoFitEnabled(page)
    // highlight-android-auto-fit-zoom

    // highlight-android-disable-auto-fit
    engine.scene.disableZoomAutoFit(page)
    val autoFitDisabled = engine.scene.isZoomAutoFitEnabled(page).not()
    // highlight-android-disable-auto-fit

    val zoomClampingEnabled = configureZoomClamping(engine = engine, page = page)
    val positionClampingEnabled = configurePositionClamping(engine = engine, scene = scene)

    engine.scene.setZoomLevel(level = 2F)
    val finalZoom = engine.scene.getZoomLevel()

    val summary = SetZoomLevelSummary(
        zoom100 = zoom100,
        zoom50 = zoom50,
        autoFitEnabled = autoFitEnabled,
        autoFitDisabled = autoFitDisabled,
        zoomClampingEnabled = zoomClampingEnabled,
        positionClampingEnabled = positionClampingEnabled,
        finalZoom = finalZoom,
    )

    // highlight-android-remove-clamps
    engine.scene.setCameraZoomClamp(scene, clamp = null)
    engine.scene.setCameraPositionClamp(scene, clamp = null)
    // highlight-android-remove-clamps

    summary
}

// highlight-android-zoom-clamping
fun configureZoomClamping(
    engine: Engine,
    page: DesignBlock,
): Boolean {
    engine.scene.setCameraZoomClamp(
        scene = page,
        clamp = CameraZoomClamp(
            blocks = listOf(page),
            minZoomLimit = 0.125F,
            maxZoomLimit = 8F,
        ),
    )
    val zoomClamp = engine.scene.getCameraZoomClamp(page)
    return zoomClamp != null
}
// highlight-android-zoom-clamping

// highlight-android-subscribe-zoom-changes
fun observeZoomLevel(
    engine: Engine,
    zoomControlScope: CoroutineScope,
    onZoomChanged: (Float) -> Unit,
): Job = engine.scene.onCameraChanged()
    .onEach { camera ->
        onZoomChanged(camera.zoomLevel)
    }
    .launchIn(zoomControlScope)
// highlight-android-subscribe-zoom-changes

suspend fun verifyZoomChangeSubscription(
    engine: Engine,
    zoomControlScope: CoroutineScope,
    pumpEngine: () -> Unit,
): Float {
    val observedEventCount = CompletableDeferred<Int>()
    val observedZoomLevels = mutableListOf<Float>()
    val zoomEvents = observeZoomLevel(
        engine = engine,
        zoomControlScope = zoomControlScope,
    ) { zoomLevel ->
        observedZoomLevels += zoomLevel
        if (observedZoomLevels.size == 3) {
            observedEventCount.complete(observedZoomLevels.size)
        }
    }

    // The offscreen smoke test has no render loop, so yield until the Flow is
    // subscribed and manually pump the engine after each zoom change.
    yield()
    pumpEngine()
    listOf(1F, 2F, 3F).forEach { zoomLevel ->
        engine.scene.setZoomLevel(level = zoomLevel)
        pumpEngine()
        yield()
    }
    withTimeout(5_000) {
        while (isActive && observedEventCount.isCompleted.not()) {
            pumpEngine()
            yield()
        }
        observedEventCount.await()
    }
    zoomEvents.cancel()
    return observedZoomLevels.last()
}

// highlight-android-position-clamping
fun configurePositionClamping(
    engine: Engine,
    scene: DesignBlock,
): Boolean {
    engine.scene.setCameraPositionClamp(
        scene = scene,
        clamp = CameraPositionClamp(
            blocks = listOf(scene),
            padding = CameraPadding(left = 10F, top = 10F, right = 10F, bottom = 10F),
        ),
    )
    val positionClamp = engine.scene.getCameraPositionClamp(scene)
    return positionClamp != null
}
// highlight-android-position-clamping
