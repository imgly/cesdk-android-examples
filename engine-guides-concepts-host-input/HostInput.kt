@file:Suppress("ktlint:standard:filename")

import android.util.Log
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.EngineErrorCode
import ly.img.engine.EngineException
import ly.img.engine.FillType
import ly.img.engine.InteractionKind
import ly.img.engine.InteractionModifiers
import ly.img.engine.PointerType
import ly.img.engine.ShapeType
import ly.img.engine.SizeMode

private const val TAG = "HostInput"

data class HostInputGuideSummary(
    val hits: List<DesignBlock>,
    val sceneCenterX: Float,
    val imageBlock: DesignBlock,
    val imageWidth: Float,
    val scaledImageWidth: Float,
    val selectedByRect: List<DesignBlock>,
    val touchPointerType: PointerType,
    val text: String,
    val refusedCommitCode: String?,
    val refusedGestureCode: String?,
)

suspend fun hostInput(engine: Engine): HostInputGuideSummary = withContext(engine.dispatcher) {
    engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(block = page, value = 800F)
    engine.block.setHeight(block = page, value = 600F)
    engine.block.appendChild(parent = engine.scene.get()!!, child = page)

    val imageBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.appendChild(parent = page, child = imageBlock)
    engine.block.setShape(block = imageBlock, shape = engine.block.createShape(ShapeType.Rect))
    engine.block.setWidth(block = imageBlock, value = 350F)
    engine.block.setHeight(block = imageBlock, value = 250F)
    engine.block.setPositionX(block = imageBlock, value = 50F)
    engine.block.setPositionY(block = imageBlock, value = 175F)
    val imageFill = engine.block.createFill(FillType.Image)
    engine.block.setString(
        block = imageFill,
        property = "fill/image/imageFileURI",
        value = "https://img.ly/static/ubq_samples/sample_1.jpg",
    )
    engine.block.setFill(block = imageBlock, fill = imageFill)

    val textBlock = engine.block.create(DesignBlockType.Text)
    engine.block.appendChild(parent = page, child = textBlock)
    engine.block.replaceText(block = textBlock, text = "Hello world")
    engine.block.setTextFontSize(block = textBlock, fontSize = 16F)
    engine.block.setWidthMode(block = textBlock, mode = SizeMode.AUTO)
    engine.block.setHeightMode(block = textBlock, mode = SizeMode.AUTO)
    engine.block.setPositionX(block = textBlock, value = 270F)
    engine.block.setPositionY(block = textBlock, value = 460F)

    engine.scene.zoomToBlock(
        block = page,
        paddingLeft = 40F,
        paddingTop = 40F,
        paddingRight = 40F,
        paddingBottom = 40F,
    )

    // highlight-android-screen-space
    // Screen points are in the space of getScreenSpaceBoundingBoxRect, from the top left of the canvas.
    val imageRect = engine.block.getScreenSpaceBoundingBoxRect(listOf(imageBlock))
    val imageCenterX = imageRect.centerX()
    val imageCenterY = imageRect.centerY()
    // highlight-android-screen-space

    // highlight-android-scene-point
    // Converts a screen point to design units in the scene.
    val scenePoint = engine.scene.viewportToScene(scene = page, x = imageCenterX, y = imageCenterY)
    Log.i(TAG, "Scene point: ${scenePoint.x}, ${scenePoint.y}")
    // highlight-android-scene-point

    // highlight-android-find-blocks
    // The front-most block comes first, and the page is part of the list.
    val hits = engine.block.findBlocksAtScreenPoint(x = imageCenterX, y = imageCenterY)
    Log.i(TAG, "Blocks under the point: $hits")
    // highlight-android-find-blocks

    // highlight-android-hover
    engine.block.setHovered(block = imageBlock, hovered = true)
    Log.i(TAG, "Image hovered: ${engine.block.isHovered(imageBlock)}")
    engine.block.setHovered(block = imageBlock, hovered = false)
    // highlight-android-hover

    // highlight-android-click-count
    // A count of 2 is the second tap of a double tap, 3 the third tap of a triple tap.
    val clickJob = launch {
        engine.block.onClickedWithCount().collect { click ->
            when (click.clickCount) {
                1 -> Log.i(TAG, "Tap on ${click.block}")
                2 -> Log.i(TAG, "Double tap on ${click.block}")
                else -> Log.i(TAG, "${click.clickCount} taps on ${click.block}")
            }
        }
    }
    val confirmedJob = launch {
        engine.block.onClickConfirmed().collect { click ->
            when (click.clickCount) {
                1 -> Log.i(TAG, "Single tap on ${click.block}")
                else -> Log.i(TAG, "${click.clickCount} taps on ${click.block}")
            }
        }
    }
    // highlight-android-click-count
    // The sample stops listening at once; an app keeps the collectors while the canvas is shown.
    clickJob.cancel()
    confirmedJob.cancel()

    // highlight-android-move
    // Interactions act on the selection, so select the block first.
    engine.block.select(imageBlock)
    engine.editor.beginInteraction(
        kind = InteractionKind.MOVE,
        handleX = 0F,
        handleY = 0F,
        x = imageCenterX,
        y = imageCenterY,
    )
    engine.editor.updateInteraction(
        x = imageCenterX + imageRect.width() * 0.1F,
        y = imageCenterY + imageRect.height() * 0.1F,
    )
    engine.editor.commitInteraction()
    // highlight-android-move

    // highlight-android-resize
    // The handle position (1, 1) is the bottom-right handle.
    val box = engine.block.getScreenSpaceBoundingBoxRect(listOf(imageBlock))
    engine.editor.beginInteraction(
        kind = InteractionKind.RESIZE,
        handleX = 1F,
        handleY = 1F,
        x = box.right,
        y = box.bottom,
    )
    engine.editor.updateInteraction(x = box.right - box.width() * 0.1F, y = box.bottom - box.height() * 0.1F)
    engine.editor.commitInteraction()
    // highlight-android-resize

    // highlight-android-scale
    // The factor is the pointer's distance from the block center, divided by that distance at the press.
    val imageWidth = engine.block.getWidth(imageBlock)
    val scaleBox = engine.block.getScreenSpaceBoundingBoxRect(listOf(imageBlock))
    engine.editor.beginInteraction(
        kind = InteractionKind.SCALE,
        handleX = 0F,
        handleY = 0F,
        x = scaleBox.centerX() + scaleBox.width() * 0.1F,
        y = scaleBox.centerY(),
    )
    // Twice the distance doubles the size of the block.
    engine.editor.updateInteraction(x = scaleBox.centerX() + scaleBox.width() * 0.2F, y = scaleBox.centerY())
    engine.editor.commitInteraction()
    val scaledImageWidth = engine.block.getWidth(imageBlock)
    // highlight-android-scale

    // highlight-android-cancel
    val rotateBox = engine.block.getScreenSpaceBoundingBoxRect(listOf(imageBlock))
    engine.editor.beginInteraction(
        kind = InteractionKind.ROTATE,
        handleX = 0F,
        handleY = 0F,
        x = rotateBox.right,
        y = rotateBox.top,
    )
    engine.editor.updateInteraction(
        x = rotateBox.right + rotateBox.width() * 0.1F,
        y = rotateBox.top + rotateBox.height() * 0.2F,
    )
    if (engine.editor.isInteractionActive()) {
        // Reverts the rotation and adds no undo step.
        engine.editor.cancelInteraction()
    }
    // highlight-android-cancel

    // highlight-android-modifiers
    // Control turns snapping off for this update, as the held key does.
    engine.editor.beginInteraction(
        kind = InteractionKind.MOVE,
        handleX = 0F,
        handleY = 0F,
        x = rotateBox.left + rotateBox.width() * 0.05F,
        y = rotateBox.top + rotateBox.height() * 0.05F,
    )
    engine.editor.updateInteraction(
        x = rotateBox.left + rotateBox.width() * 0.06F,
        y = rotateBox.top + rotateBox.height() * 0.05F,
        modifiers = InteractionModifiers(control = true),
    )
    engine.editor.commitInteraction()
    // highlight-android-modifiers

    // highlight-android-crop
    engine.editor.setEditMode("Crop")
    val cropBox = engine.block.getScreenSpaceBoundingBoxRect(listOf(imageBlock))
    engine.editor.beginInteraction(
        kind = InteractionKind.CROP_RESIZE,
        handleX = 1F,
        handleY = 0.5F,
        x = cropBox.right,
        y = cropBox.centerY(),
    )
    engine.editor.updateInteraction(x = cropBox.right - cropBox.width() * 0.15F, y = cropBox.centerY())
    engine.editor.commitInteraction()
    engine.editor.setEditMode("Transform")
    // highlight-android-crop

    // highlight-android-pointer-type
    // Touch input gets larger hit areas, touch thresholds and no hover.
    engine.editor.setPointerType(PointerType.TOUCH)
    val touchPointerType = engine.editor.getPointerType()
    Log.i(TAG, "Pointer type: $touchPointerType")
    // highlight-android-pointer-type

    // highlight-android-find-interaction
    // Asks what a press at the point starts, then starts exactly that.
    val pressBox = engine.block.getScreenSpaceBoundingBoxRect(listOf(imageBlock))
    val pressX = pressBox.centerX()
    val pressY = pressBox.centerY()
    val target = engine.editor.findInteractionAtScreenPoint(x = pressX, y = pressY)
    Log.i(TAG, "A press starts: ${target.kind}")
    engine.editor.beginInteraction(
        kind = target.kind,
        handleX = target.handleX,
        handleY = target.handleY,
        x = pressX,
        y = pressY,
    )
    engine.editor.updateInteraction(x = pressX + pressBox.width() * 0.1F, y = pressY)
    engine.editor.commitInteraction()
    // highlight-android-find-interaction

    // highlight-android-gesture
    // The engine decides what the press does, as for a finger on the canvas.
    engine.editor.beginInteraction(
        kind = InteractionKind.GESTURE,
        handleX = 0F,
        handleY = 0F,
        x = pressX,
        y = pressY,
    )
    // The second finger: the centroid, the scale and the turn in radians since this two-finger part began.
    engine.editor.updateGestureInteraction(x = pressX, y = pressY, scale = 1.2F, rotation = 0.26F)
    engine.editor.updateGestureInteraction(
        x = pressX + pressBox.width() * 0.05F,
        y = pressY,
        scale = 1.4F,
        rotation = 0.52F,
    )
    engine.editor.commitInteraction()
    // highlight-android-gesture

    // highlight-android-tap
    // Selects as a tap does and returns the selection afterwards.
    val selectedByTap = engine.editor.tapAtScreenPoint(x = pressX, y = pressY)
    Log.i(TAG, "Selected by the tap: $selectedByTap")
    // highlight-android-tap
    engine.editor.setPointerType(PointerType.MOUSE)

    // highlight-android-marquee
    val pageRect = engine.block.getScreenSpaceBoundingBoxRect(listOf(page))
    val insetX = pageRect.width() * 0.02F
    val insetY = pageRect.height() * 0.02F
    val selectedByRect = engine.block.selectBlocksInScreenRect(
        x = pageRect.left + insetX,
        y = pageRect.top + insetY,
        width = pageRect.width() - 2F * insetX,
        height = pageRect.height() - 2F * insetY,
    )
    Log.i(TAG, "Selected by the rectangle: $selectedByRect")
    // highlight-android-marquee

    // highlight-android-select-rect
    // A mouse press on the page background or the empty canvas starts a marquee drag.
    // A block under the press starts another kind, so the drag starts only where the engine reports a marquee.
    val dragX = pageRect.left + insetX
    val dragY = pageRect.top + insetY
    if (engine.editor.findInteractionAtScreenPoint(dragX, dragY).kind == InteractionKind.SELECT_RECT) {
        engine.editor.beginInteraction(
            kind = InteractionKind.SELECT_RECT,
            handleX = 0F,
            handleY = 0F,
            x = dragX,
            y = dragY,
        )
        engine.editor.updateInteraction(x = pageRect.right - insetX, y = pageRect.bottom - insetY)
        engine.editor.commitInteraction()
        Log.i(TAG, "Selected by the drag: ${engine.block.findAllSelected()}")
    }
    // highlight-android-select-rect

    // highlight-android-text-cursor
    // The text edit mode needs the laid-out text, and its font may still be loading.
    engine.block.forceLoadResources(listOf(textBlock))
    engine.block.select(textBlock)
    engine.editor.setEditMode("Text")
    val textRect = engine.block.getScreenSpaceBoundingBoxRect(listOf(textBlock))
    // Places the cursor as a press on the text does.
    engine.block.setTextCursorAtScreenPoint(x = textRect.centerX(), y = textRect.centerY())
    // highlight-android-text-cursor

    // highlight-android-text-select
    // A double tap selects the word, a triple tap the line.
    engine.block.selectTextWordAtScreenPoint(x = textRect.left + textRect.width() * 0.25F, y = textRect.centerY())
    engine.block.selectTextLineAtScreenPoint(x = textRect.left + textRect.width() * 0.25F, y = textRect.centerY())
    // highlight-android-text-select

    // highlight-android-text-drag
    // A drag over the edited text selects from the press to the pointer.
    engine.editor.beginInteraction(
        kind = InteractionKind.TEXT_SELECT,
        handleX = 0F,
        handleY = 0F,
        x = textRect.left + textRect.width() * 0.02F,
        y = textRect.centerY(),
    )
    engine.editor.updateInteraction(x = textRect.right - textRect.width() * 0.02F, y = textRect.centerY())
    engine.editor.commitInteraction()
    // highlight-android-text-drag

    // highlight-android-insert-text
    // Replaces the selected text, as typing does.
    engine.block.insertTextAtCursor("Hello CE.SDK")
    engine.editor.setEditMode("Transform")
    val text = engine.block.getString(block = textBlock, property = "text/text")
    Log.i(TAG, "Text: $text")
    // highlight-android-insert-text

    // highlight-android-errors
    val refusedCommitCode = try {
        // No interaction runs, so this fails with EDITOR.INTERACTION_NOT_ACTIVE.
        engine.editor.commitInteraction()
        null
    } catch (error: EngineException) {
        if (error.code != EngineErrorCode.EDITOR_INTERACTION_NOT_ACTIVE) throw error
        error.code
    }

    engine.block.select(imageBlock)
    val errorBox = engine.block.getScreenSpaceBoundingBoxRect(listOf(imageBlock))
    engine.editor.beginInteraction(
        kind = InteractionKind.MOVE,
        handleX = 0F,
        handleY = 0F,
        x = errorBox.centerX(),
        y = errorBox.centerY(),
    )
    val refusedGestureCode = try {
        // Only a GESTURE takes two fingers, so this fails with EDITOR.INTERACTION_KIND_MISMATCH.
        engine.editor.updateGestureInteraction(
            x = errorBox.centerX(),
            y = errorBox.centerY(),
            scale = 1.5F,
            rotation = 0F,
        )
        null
    } catch (error: EngineException) {
        if (error.code != EngineErrorCode.EDITOR_INTERACTION_KIND_MISMATCH) throw error
        error.code
    }
    if (engine.editor.isInteractionActive()) {
        engine.editor.cancelInteraction()
    }
    // highlight-android-errors

    HostInputGuideSummary(
        hits = hits,
        sceneCenterX = scenePoint.x,
        imageBlock = imageBlock,
        imageWidth = imageWidth,
        scaledImageWidth = scaledImageWidth,
        selectedByRect = selectedByRect,
        touchPointerType = touchPointerType,
        text = text,
        refusedCommitCode = refusedCommitCode,
        refusedGestureCode = refusedGestureCode,
    )
}
