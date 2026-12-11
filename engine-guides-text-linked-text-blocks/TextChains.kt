import android.util.Log
import ly.img.engine.Color
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.DesignUnit
import ly.img.engine.Engine
import ly.img.engine.SizeMode

private const val TAG = "TextChains"

data class TextChains(
    val chainBeforeUnlink: List<DesignBlock>,
    val storyLength: Int,
    val oversetLength: Int,
    val chainScopeWhileLocked: Boolean,
    val chainAfterUnlink: List<DesignBlock>,
    val chainAfterBreak: List<DesignBlock>,
    val first: DesignBlock,
    val second: DesignBlock,
    val third: DesignBlock,
    val fourth: DesignBlock,
)

suspend fun textChains(engine: Engine): TextChains {
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL)
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    // highlight-android-create-story
    fun addFrame(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ): DesignBlock {
        val block = engine.block.create(DesignBlockType.Text)
        engine.block.appendChild(parent = page, child = block)
        engine.block.setWidthMode(block, mode = SizeMode.ABSOLUTE)
        engine.block.setHeightMode(block, mode = SizeMode.ABSOLUTE)
        engine.block.setWidth(block, value = width)
        engine.block.setHeight(block, value = height)
        engine.block.setPositionX(block, value = x)
        engine.block.setPositionY(block, value = y)
        engine.block.replaceText(block, text = "")
        return block
    }

    val paragraph = "Linked text blocks let one text run through several text blocks. " +
        "When a block is full, the text continues in the next linked block."
    val story = List(30) { paragraph }.joinToString(separator = "\n")
    val first = addFrame(x = 40F, y = 40F, width = 340F, height = 250F)
    engine.block.replaceText(first, text = story)
    engine.block.setTextFontSize(first, fontSize = 12F)
    // highlight-android-create-story

    // highlight-android-link
    val second = addFrame(x = 420F, y = 40F, width = 340F, height = 250F)
    engine.block.linkTextBlocks(previous = first, block = second)
    // highlight-android-link

    // highlight-android-create-linked-block
    val third = addFrame(x = 40F, y = 330F, width = 340F, height = 220F)
    val fourth = addFrame(x = 420F, y = 330F, width = 340F, height = 220F)
    engine.block.linkTextBlocks(previous = second, block = third)
    engine.block.linkTextBlocks(previous = third, block = fourth)
    // highlight-android-create-linked-block

    engine.block.forceLoadResources(listOf(first, second, third, fourth))

    // highlight-android-read-chain
    val chain = engine.block.getLinkedTextBlocks(fourth)
    val wholeStory = engine.block.getString(chain[0], property = "text/text")
    Log.i(TAG, "Blocks in reading order: $chain, text length: ${wholeStory.length}")
    // highlight-android-read-chain

    // highlight-android-overset
    val overset = engine.block.getTextOversetLength(fourth)
    Log.i(TAG, "Characters that do not fit: $overset")
    // highlight-android-overset

    // highlight-android-unlink
    engine.block.unlinkTextBlockAfter(third)
    val chainAfterUnlink = engine.block.getLinkedTextBlocks(first)
    Log.i(TAG, "Linked blocks after the unlink: $chainAfterUnlink")
    engine.block.unlinkTextBlockAfter(first)
    val chainAfterBreak = engine.block.getLinkedTextBlocks(first)
    Log.i(TAG, "Linked blocks of the first block at the end: $chainAfterBreak")
    // highlight-android-unlink

    // highlight-android-scope
    engine.block.setScopeEnabled(first, key = "text/link", enabled = false)
    val chainScopeWhileLocked = engine.block.isScopeEnabled(first, key = "text/link")
    Log.i(TAG, "Can change the links: $chainScopeWhileLocked")
    engine.block.setScopeEnabled(first, key = "text/link", enabled = true)
    // highlight-android-scope

    // highlight-android-controls
    engine.editor.setSettingBoolean("linkedText/showControls", value = true)
    engine.editor.setSettingColor("textOversetColor", value = Color.fromRGBA(r = 0.8F, g = 0.1F, b = 0.2F, a = 1F))
    // highlight-android-controls

    // highlight-android-migration
    val canTurnOffClipping = engine.block.getLinkedTextBlocks(fourth).last() == fourth
    Log.i(TAG, "Clipping can change on the last block: $canTurnOffClipping")
    // highlight-android-migration

    return TextChains(
        chainBeforeUnlink = chain,
        storyLength = wholeStory.length,
        oversetLength = overset,
        chainScopeWhileLocked = chainScopeWhileLocked,
        chainAfterUnlink = chainAfterUnlink,
        chainAfterBreak = chainAfterBreak,
        first = first,
        second = second,
        third = third,
        fourth = fourth,
    )
}
