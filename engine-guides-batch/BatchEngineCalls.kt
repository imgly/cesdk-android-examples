import android.util.Log
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.yield
import ly.img.engine.BatchSettled
import ly.img.engine.Color
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.EngineException
import ly.img.engine.FillType
import ly.img.engine.ShapeType

private const val TAG = "BatchEngineCalls"

// Engine calls run on the main thread, and so does a batch.
suspend fun batchEngineCalls(engine: Engine): List<DesignBlock> {
    // highlight-batchEngineCalls-createScene
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)
    // highlight-batchEngineCalls-createScene

    // highlight-batchEngineCalls-createBlocks
    val colors = listOf(
        Color.fromRGBA(r = 230, g = 77, b = 77),
        Color.fromRGBA(r = 230, g = 153, b = 51),
        Color.fromRGBA(r = 77, g = 179, b = 102),
        Color.fromRGBA(r = 51, g = 128, b = 230),
        Color.fromRGBA(r = 153, g = 77, b = 204),
    )
    val blockResults = engine.batch { batch ->
        colors.mapIndexed { index, color ->
            val block = batch.block.create(DesignBlockType.Graphic)
            batch.block.setShape(block, shape = batch.block.createShape(ShapeType.Rect))
            val fill = batch.block.createFill(FillType.Color)
            batch.block.setColor(fill, property = "fill/color/value", value = color)
            batch.block.setFill(block, fill = fill)
            batch.block.setWidth(block, value = 120F)
            batch.block.setHeight(block, value = 120F)
            batch.block.setPositionX(block, value = 40F + index * 150F)
            batch.block.setPositionY(block, value = 240F)
            batch.block.appendChild(parent = page, child = block)
            block
        }
    }
    val blocks = blockResults.map { it.value }
    // highlight-batchEngineCalls-createBlocks

    // highlight-batchEngineCalls-readResults
    val (xResults, firstY) = engine.batch { batch ->
        blocks.map { batch.block.getPositionX(it) } to batch.block.getPositionY(blocks.first())
    }
    val positionsX = xResults.map { it.value }
    Log.i(TAG, "x positions: $positionsX, y of the first block: ${firstY.value}")
    // highlight-batchEngineCalls-readResults

    // highlight-batchEngineCalls-batchSettled
    val removed = engine.block.create(DesignBlockType.Graphic)
    engine.block.destroy(removed)
    val (opacity, removedOpacity) = engine.batchSettled { batch ->
        batch.block.getOpacity(blocks.first()) to batch.block.getOpacity(removed)
    }
    (opacity.settled as? BatchSettled.Fulfilled)?.let { Log.i(TAG, "Opacity: ${it.value}") }
    val removedRead = removedOpacity.settled
    if (removedRead is BatchSettled.Rejected) {
        Log.i(TAG, "The read of a destroyed block failed: ${removedRead.error.message}")
    }
    // highlight-batchEngineCalls-batchSettled

    // highlight-batchEngineCalls-batchError
    try {
        engine.batch { batch ->
            batch.block.setOpacity(blocks[0], value = 0.5F)
            batch.block.getOpacity(removed)
            batch.block.setOpacity(blocks[1], value = 0.5F)
        }
    } catch (error: EngineException) {
        // The first call ran, the third did not.
        Log.i(TAG, "The batch stopped: ${error.message}")
    }
    // highlight-batchEngineCalls-batchError

    // highlight-batchEngineCalls-oneUndoStep
    // The engine records an undo step at its next update, so wait for it.
    suspend fun recordStep(change: () -> Unit) = coroutineScope {
        val recorded = async(start = CoroutineStart.UNDISPATCHED) {
            engine.editor.onHistoryUpdatedWithKind().first()
        }
        // The subscription starts on the next dispatch, and the engine loop can update before it, so yield first.
        yield()
        change()
        recorded.await()
    }
    recordStep { engine.editor.addUndoStep() }
    recordStep {
        engine.batch(oneUndoStep = true) { batch ->
            blocks.forEach { batch.block.setPositionY(it, value = 80F) }
        }
    }
    // One undo moves every block back.
    engine.editor.undo()
    // highlight-batchEngineCalls-oneUndoStep

    return blocks
}
