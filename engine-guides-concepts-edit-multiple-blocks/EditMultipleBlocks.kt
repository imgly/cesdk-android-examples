import android.util.Log
import ly.img.engine.Color
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.DesignUnit
import ly.img.engine.Engine
import ly.img.engine.EngineErrorCode
import ly.img.engine.EngineException
import ly.img.engine.FillType
import ly.img.engine.GlobalScope
import ly.img.engine.ShapeType
import ly.img.engine.SizeMode
import kotlin.math.PI

private const val TAG = "EditMultipleBlocks"

fun editMultipleBlocks(engine: Engine) {
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL)
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    val fills = mutableListOf<DesignBlock>()

    fun createRect(
        x: Float,
        r: Float,
        g: Float,
        b: Float,
    ): DesignBlock {
        val block = engine.block.create(DesignBlockType.Graphic)
        engine.block.setShape(block, shape = engine.block.createShape(ShapeType.Rect))
        val fill = engine.block.createFill(FillType.Color)
        engine.block.setColor(fill, property = "fill/color/value", value = Color.fromRGBA(r = r, g = g, b = b, a = 1F))
        engine.block.setFill(block, fill = fill)
        fills += fill
        engine.block.setWidth(block, value = 180F)
        engine.block.setHeight(block, value = 180F)
        engine.block.setPositionX(block, value = x)
        engine.block.setPositionY(block, value = 150F)
        engine.block.appendChild(parent = page, child = block)
        return block
    }
    val rects = listOf(
        createRect(80F, 0.95F, 0.3F, 0.3F),
        createRect(310F, 0.3F, 0.75F, 0.45F),
        createRect(540F, 0.3F, 0.45F, 0.95F),
    )
    val text = engine.block.create(DesignBlockType.Text)
    engine.block.replaceText(text, text = "Edit them all at once")
    engine.block.setTextFontSize(text, fontSize = 32F)
    engine.block.setWidthMode(text, mode = SizeMode.AUTO)
    engine.block.setHeightMode(text, mode = SizeMode.AUTO)
    engine.block.setPositionX(text, value = 80F)
    engine.block.setPositionY(text, value = 420F)
    engine.block.appendChild(parent = page, child = text)

    // highlight-android-list-call
    // Pass a list of blocks to change every block in one call.
    // select() clears the selection, such as the page, then setSelected() adds.
    engine.block.select(rects[0])
    rects.forEach { engine.block.setSelected(it, selected = true) }
    val selected = engine.block.findAllSelected()
    engine.block.setOpacity(selected, value = 0.8F)
    engine.block.setFloat(selected, property = "rotation", value = (PI / 16).toFloat())
    // highlight-android-list-call
    check(rects.all { engine.block.getOpacity(it) == 0.8F })

    // highlight-android-list-edge-cases
    // An empty list changes nothing, and a repeated block changes once.
    engine.block.setOpacity(emptyList(), value = 0.2F)
    engine.block.setPositionY(listOf(rects[0], rects[0]), value = 160F)
    // highlight-android-list-edge-cases

    // highlight-android-mixed-values
    // Show a mixed state when the blocks hold different values.
    val sameOpacity = engine.block.hasSameValue(rects, property = "opacity")
    val sameFillColor = engine.block.hasSameValue(fills, property = "fill/color/value")
    Log.i(TAG, "Same opacity: $sameOpacity") // true
    Log.i(TAG, "Same fill color: $sameFillColor") // false
    // highlight-android-mixed-values
    check(sameOpacity && !sameFillColor)

    // highlight-android-all-or-nothing
    // A list call checks every block first: one block that fails changes none.
    val textColorBefore = engine.block.getTextColors(text).first()
    try {
        engine.block.setTextColor(listOf(text, rects[0]), color = Color.fromRGBA(r = 1F, g = 0F, b = 0F, a = 1F))
    } catch (error: EngineException) {
        Log.i(TAG, "Refused: ${error.code}")
    }
    // highlight-android-all-or-nothing
    check(engine.block.getTextColors(text).first() == textColorBefore)

    // highlight-android-filter
    // Keep only the blocks that accept the change, then change them.
    // API calls check scopes only with this setting.
    engine.editor.setSettingBoolean("debug/enforceScopesInAPIs", value = true)
    engine.editor.setGlobalScope("layer/opacity", globalScope = GlobalScope.DEFER)
    engine.block.setScopeEnabled(rects, key = "layer/opacity", enabled = true)
    engine.block.setScopeEnabled(rects[1], key = "layer/opacity", enabled = false)
    val editable = engine.block.findBlocksWithProperty(rects, property = "opacity")
    Log.i(TAG, "Editable: ${editable.size}") // 2
    engine.block.setFloat(editable, property = "opacity", value = 1F)
    // highlight-android-filter
    check(editable == listOf(rects[0], rects[2]))
    engine.editor.setSettingBoolean("debug/enforceScopesInAPIs", value = false)

    // highlight-android-duplicate-destroy
    // Duplicate and destroy several blocks in one call.
    val copies = engine.block.duplicate(listOf(rects[0], rects[2]))
    engine.block.destroy(copies)
    // highlight-android-duplicate-destroy
    check(copies.size == 2 && copies.none { engine.block.isValid(it) })

    // highlight-android-not-settable
    // Some properties cannot be set on a list, such as playback state.
    try {
        engine.block.findBlocksWithProperty(rects, property = "playback/playing")
    } catch (error: EngineException) {
        Log.i(TAG, "Refused: ${error.code}") // BLOCK.PROPERTY_NOT_SETTABLE_FOR_LIST
    }
    // highlight-android-not-settable
    val listError = runCatching { engine.block.findBlocksWithProperty(rects, property = "playback/playing") }.exceptionOrNull()
    check((listError as? EngineException)?.code == EngineErrorCode.BLOCK_PROPERTY_NOT_SETTABLE_FOR_LIST)
}
