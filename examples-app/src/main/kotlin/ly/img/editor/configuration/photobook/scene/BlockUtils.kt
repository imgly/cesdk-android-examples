package ly.img.editor.configuration.photobook.scene

import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine

/** The children of [block] and all their descendants. */
fun Engine.childrenTree(block: DesignBlock): List<DesignBlock> = this.block.getChildren(block).flatMap { listOf(it) + childrenTree(it) }

/** The page that [block] sits on, or null. */
fun Engine.parentPage(block: DesignBlock): DesignBlock? {
    val parent = this.block.getParent(block) ?: return null
    return if (this.block.getType(parent) == DesignBlockType.Page.key) parent else parentPage(parent)
}

/**
 * Sorts [blocks] top to bottom, then left to right. Blocks whose tops are closer than half the smaller
 * height count as one row, so small offsets do not change the reading order. Global boxes are used, so a
 * slot inside a group sorts against the page and not against its group.
 */
fun Engine.visuallySorted(blocks: List<DesignBlock>): List<DesignBlock> {
    data class Box(
        val block: DesignBlock,
        val x: Float,
        val y: Float,
        val height: Float,
    )
    val boxes = blocks
        .map {
            Box(
                block = it,
                x = block.getGlobalBoundingBoxX(it),
                y = block.getGlobalBoundingBoxY(it),
                height = block.getGlobalBoundingBoxHeight(it),
            )
        }
        .sortedBy { it.y }
    // Rows are formed first and sorted by x after, because a comparator with a tolerance is not transitive
    // and makes the JVM sort throw.
    val rows = mutableListOf<MutableList<Box>>()
    boxes.forEach { box ->
        val row = rows.lastOrNull()
        val first = row?.first()
        if (first != null && box.y - first.y < minOf(first.height, box.height) / 2) row.add(box) else rows.add(mutableListOf(box))
    }
    return rows.flatMap { row -> row.sortedBy { it.x }.map { it.block } }
}
