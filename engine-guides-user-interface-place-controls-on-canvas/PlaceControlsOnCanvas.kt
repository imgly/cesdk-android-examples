import android.app.Activity
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSavedStateRegistryOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import ly.img.editor.core.iconpack.Delete
import ly.img.editor.core.iconpack.Duplicate
import ly.img.editor.core.iconpack.IconPack
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.SceneAutoLayoutDirection
import ly.img.engine.ScreenAnchor
import ly.img.engine.ScreenAnchorUpdate

// Two 32 dp buttons with a gap of 8 dp.
private const val PAGE_ACTIONS_WIDTH = 72F

@Composable
fun PlaceControlsOnCanvasScreen(
    license: String,
    onClose: () -> Unit,
) {
    val activity = LocalContext.current as Activity
    val savedStateRegistryOwner = LocalSavedStateRegistryOwner.current
    val engine = remember(activity.application) {
        Engine.init(activity.application)
        Engine.getInstance(id = "ly.img.engine.examples.place-controls-on-canvas")
    }
    // A TextureView draws the canvas in the frame of the app, so the canvas and the buttons move together.
    // A SurfaceView has its own layer, so a button can show one frame after the canvas.
    val textureView = remember { TextureView(activity) }

    // highlight-android-state
    // The last update of each anchor. The value is null until the first update comes.
    val anchors = remember { mutableStateMapOf<ScreenAnchor, ScreenAnchorUpdate?>() }
    // The anchors of the duplicate and delete buttons. The other anchors are for the add buttons.
    val pageActionAnchors = remember { mutableSetOf<ScreenAnchor>() }
    // The pages that the anchors belong to, so a change of the pages shows.
    val anchoredPages = remember { mutableListOf<DesignBlock>() }
    // highlight-android-state

    // highlight-android-add-anchor
    fun anchorButtons(page: DesignBlock) {
        val scene = requireNotNull(engine.scene.get())
        val spacing = engine.block.getFloat(block = scene, property = "scene/pageSpacing")
        // Center of the right edge of the page, moved to the middle of the gap after it.
        val addAnchor = engine.block.addScreenAnchor(block = page, x = 1F, y = 0.5F, offsetX = spacing / 2F)
        anchors[addAnchor] = null
        // Top left corner of the page, moved 40 dp up, so the buttons do not cover the page title.
        val actionsAnchor = engine.block.addScreenAnchor(block = page, x = 0F, y = 0F, offsetY = -40F)
        pageActionAnchors += actionsAnchor
        anchors[actionsAnchor] = null
    }

    fun removeAnchors() {
        // The engine ends the anchor of a destroyed page itself, so the removal can fail.
        anchors.keys.forEach { runCatching { engine.block.removeScreenAnchor(it) } }
        anchors.clear()
        pageActionAnchors.clear()
    }

    // The app and the engine can change the pages, for example with undo or a scene load.
    // When the list of pages changed, anchor the buttons to the new pages.
    fun syncAnchors(force: Boolean = false) {
        val pages = engine.scene.getPages()
        if (!force && pages == anchoredPages) return
        anchoredPages.clear()
        anchoredPages.addAll(pages)
        removeAnchors()
        pages.forEach { anchorButtons(it) }
    }
    // highlight-android-add-anchor

    // highlight-android-insert-page
    fun insertPage(after: DesignBlock) {
        val scene = requireNotNull(engine.scene.get())
        val page = engine.block.create(DesignBlockType.Page)
        engine.block.setWidth(block = page, value = engine.block.getWidth(after))
        engine.block.setHeight(block = page, value = engine.block.getHeight(after))
        val index = engine.block.getChildren(scene).indexOf(after) + 1
        engine.block.insertChild(parent = scene, child = page, index = index)
        engine.editor.addUndoStep()
        // The event collector below sees the new page and anchors the buttons again.
    }

    fun duplicatePage(page: DesignBlock) {
        val scene = requireNotNull(engine.scene.get())
        // The copy is not attached, so that it goes after the page and not to the end of the book.
        val copy = engine.block.duplicate(block = page, attachToParent = false)
        val index = engine.block.getChildren(scene).indexOf(page) + 1
        engine.block.insertChild(parent = scene, child = copy, index = index)
        engine.editor.addUndoStep()
    }

    fun deletePage(page: DesignBlock) {
        // Keep one page, otherwise the book has no button to add a page.
        if (engine.scene.getPages().size == 1) return
        engine.block.destroy(page)
        engine.editor.addUndoStep()
    }
    // highlight-android-insert-page

    BackHandler(onBack = onClose)

    // highlight-android-overlay
    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { textureView })
        for (update in anchors.values) {
            // The anchor point can leave the canvas before the button does, so show OUTSIDE_VIEWPORT buttons too.
            // This is safe for page anchors only: a block in a page out of view keeps its old position.
            if (update == null || update.state == ScreenAnchorUpdate.State.HIDDEN) continue
            key(update.anchor) {
                // The anchor positions are in dp, relative to the top left corner of the canvas view.
                if (update.anchor in pageActionAnchors) {
                    // A row that is not wider than its page ends before the next page starts,
                    // so the rows of neighbour pages do not overlap.
                    if (update.rect.width() >= PAGE_ACTIONS_WIDTH) {
                        // The bottom left corner of the 32 dp high row is on the anchor point.
                        Row(
                            modifier = Modifier
                                .offset(x = update.x.dp, y = update.y.dp - 32.dp)
                                .height(32.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // An icon button has no text, so the content description gives screen readers its name.
                            FilledTonalIconButton(
                                onClick = { duplicatePage(update.block) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(imageVector = IconPack.Duplicate, contentDescription = "Duplicate page")
                            }
                            FilledTonalIconButton(
                                onClick = { deletePage(update.block) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(imageVector = IconPack.Delete, contentDescription = "Delete page")
                            }
                        }
                    }
                } else {
                    FilledIconButton(
                        onClick = { insertPage(after = update.block) },
                        modifier = Modifier
                            .offset(x = update.x.dp - 20.dp, y = update.y.dp - 20.dp)
                            .size(40.dp),
                    ) {
                        Text(text = "+")
                    }
                }
            }
        }
    }
    // highlight-android-overlay

    LaunchedEffect(engine, textureView, savedStateRegistryOwner) {
        engine.start(
            license = license.takeIf { it.isNotBlank() },
            userId = "place-controls-on-canvas",
            savedStateRegistryOwner = savedStateRegistryOwner,
        )
        engine.bindTextureView(textureView)
        // A pinch zooms the canvas, and a drag scrolls it.
        engine.editor.setSettingEnum(keypath = "touch/pinchAction", value = "Zoom")

        // A configuration change keeps the engine and its scene, so create the photo book only once.
        // highlight-android-photo-book
        val scene = engine.scene.get() ?: engine.scene.create().also { newScene ->
            engine.scene.setAutoLayout(scene = newScene, direction = SceneAutoLayoutDirection.HORIZONTAL)
            // The button offset is in screen units, so keep the gap in screen units too.
            engine.block.setBoolean(block = newScene, property = "scene/pageSpacingInScreenspace", value = true)
            engine.block.setFloat(block = newScene, property = "scene/pageSpacing", value = 64F)
            repeat(3) {
                val page = engine.block.create(DesignBlockType.Page)
                engine.block.setWidth(block = page, value = 800F)
                engine.block.setHeight(block = page, value = 600F)
                engine.block.appendChild(parent = newScene, child = page)
            }
        }
        syncAnchors()
        // highlight-android-photo-book
        engine.scene.zoomToBlock(
            block = scene,
            paddingLeft = 40F,
            paddingTop = 40F,
            paddingRight = 40F,
            paddingBottom = 40F,
        )

        // highlight-android-sync
        // The block events come after each update in which a block changed.
        launch { engine.event.subscribe().collect { syncAnchors() } }
        // highlight-android-sync

        // highlight-android-collect
        engine.block.onScreenAnchorsChanged().collect { updates ->
            var buttonRemoved = false
            for (update in updates) {
                when {
                    // The engine ended the anchor, so do not call removeScreenAnchor for it.
                    update.state == ScreenAnchorUpdate.State.REMOVED -> {
                        buttonRemoved = buttonRemoved || update.anchor in anchors
                        anchors.remove(update.anchor)
                        pageActionAnchors.remove(update.anchor)
                    }
                    // An emission can still carry an anchor that the app removed after the engine sent it.
                    update.anchor in anchors -> anchors[update.anchor] = update
                }
            }
            // A loaded scene can use the old page ids for other pages, so the list of pages stays the same.
            if (buttonRemoved) syncAnchors(force = true)
        }
        // highlight-android-collect
    }

    DisposableEffect(activity, engine) {
        onDispose {
            if (engine.isEngineRunning()) {
                // highlight-android-remove-anchor
                removeAnchors()
                // highlight-android-remove-anchor
                engine.unbind()
                if (!activity.isChangingConfigurations) {
                    engine.stop()
                }
            }
        }
    }
}
