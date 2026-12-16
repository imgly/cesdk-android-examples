import kotlinx.coroutines.delay
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.DesignUnit
import ly.img.engine.Engine
import ly.img.engine.SizeMode

private const val HEADLINE = "Fresh bread and good coffee every morning in the old town"

suspend fun textWrapStyle(engine: Engine): TextWrapStyleResult {
    // A pixel scene, so the font size is in pixels too.
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL)
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 1200F)
    engine.block.setHeight(page, value = 400F)
    engine.block.appendChild(parent = scene, child = page)

    // highlight-android-create-columns
    fun createColumn(x: Float): DesignBlock {
        val column = engine.block.create(DesignBlockType.Text)
        engine.block.appendChild(parent = page, child = column)
        engine.block.setPositionX(column, value = x)
        engine.block.setPositionY(column, value = 110F)
        // A fixed width makes the text wrap, and the height follows the lines.
        engine.block.setWidthMode(column, mode = SizeMode.ABSOLUTE)
        engine.block.setWidth(column, value = 330F)
        engine.block.setHeightMode(column, mode = SizeMode.AUTO)
        engine.block.setTextFontSize(column, fontSize = 36F)
        engine.block.replaceText(block = column, text = HEADLINE)
        return column
    }

    val autoColumn = createColumn(x = 45F)
    val balanceColumn = createColumn(x = 435F)
    val prettyColumn = createColumn(x = 825F)
    // highlight-android-create-columns

    // highlight-android-list-styles
    val wrapStyles = engine.block.getEnumValues(enumProperty = "text/wrapStyle")
    // highlight-android-list-styles

    // highlight-android-balance
    engine.block.setEnum(block = balanceColumn, property = "text/wrapStyle", value = "Balance")
    // highlight-android-balance

    // highlight-android-pretty
    engine.block.setEnum(block = prettyColumn, property = "text/wrapStyle", value = "Pretty")
    val prettyStyle = engine.block.getEnum(block = prettyColumn, property = "text/wrapStyle")
    // highlight-android-pretty

    // highlight-android-read-lines
    // Wait for the font, otherwise the lines come from another font.
    engine.block.forceLoadResources(listOf(autoColumn, balanceColumn, prettyColumn))

    fun readLines(block: DesignBlock): List<String> = List(engine.block.getTextVisibleLineCount(block)) { line ->
        engine.block.getTextVisibleLineContent(block = block, lineIndex = line)
    }

    val autoLines = readLines(autoColumn)
    val balanceLines = readLines(balanceColumn)
    val prettyLines = readLines(prettyColumn)
    // highlight-android-read-lines

    return TextWrapStyleResult(
        wrapStyles = wrapStyles,
        prettyStyle = prettyStyle,
        autoLines = autoLines,
        balanceLines = balanceLines,
        prettyLines = prettyLines,
    )
}

suspend fun captionWrapStyle(engine: Engine): List<String> {
    // Captions live on a caption track of a video scene.
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL)
    engine.block.setEnum(block = scene, property = "scene/mode", value = "Video")
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 1280F)
    engine.block.setHeight(page, value = 720F)
    engine.block.appendChild(parent = scene, child = page)
    val captionTrack = engine.block.create(DesignBlockType.CaptionTrack)
    engine.block.appendChild(parent = page, child = captionTrack)
    val captions = listOf(HEADLINE, "Open every day from seven").mapIndexed { index, text ->
        val caption = engine.block.create(DesignBlockType.Caption)
        engine.block.setString(block = caption, property = "caption/text", value = text)
        engine.block.setTimeOffset(caption, offset = 3.0 * index)
        engine.block.setDuration(caption, duration = 3.0)
        engine.block.appendChild(parent = captionTrack, child = caption)
        caption
    }
    val caption = captions.first()

    // highlight-android-captions
    engine.block.setEnum(block = caption, property = "caption/wrapStyle", value = "Balance")
    // highlight-android-captions

    fun captionStyles() = captions.map { engine.block.getEnum(block = it, property = "caption/wrapStyle") }
    waitForScheduledEngineUpdate { captionStyles().all { it == "Balance" } }
    return captionStyles()
}

// The other captions take the style in the next engine update, which the bound engine runs on a later frame.
private suspend fun waitForScheduledEngineUpdate(isDone: () -> Boolean) {
    // The limit of about 5 s only ends a wait for a style that never syncs.
    repeat(300) {
        if (isDone()) return
        delay(16)
    }
}
