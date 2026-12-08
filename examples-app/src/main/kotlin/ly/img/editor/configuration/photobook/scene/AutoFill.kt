package ly.img.editor.configuration.photobook.scene

import ly.img.editor.configuration.photobook.model.Photo
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import kotlin.math.ln

/**
 * Fills the empty photo slots of the book with [photos]. The photos reach the pages in their order, and
 * within a page each photo goes to the slot whose shape crops it least. Each photo is placed once, so
 * slots stay empty when the photos run out.
 */
fun Engine.autoFillPhotos(photos: List<Photo>) {
    var next = 0
    scene.getPages().forEach { page ->
        if (next >= photos.size) return
        val slots = visuallySorted(childrenTree(page)).filter { isUnfilledImageSlot(it) }.take(photos.size - next)
        val pagePhotos = photos.subList(next, next + slots.size)
        next += slots.size
        matchPhotosToSlots(slots, pagePhotos).forEach { (slot, photo) ->
            setPhotoFill(slot, PhotoFill(imageFileUri = photo.uri.toString(), sourceSet = emptyList()))
        }
    }
}

/**
 * Pairs each photo with the slot of the most similar shape. Sorting both by aspect ratio on a logarithmic
 * scale, so 2:1 and 1:2 are as far from square, and pairing them in order gives the smallest total
 * mismatch. Without a known size for every photo and slot, the reading order stays.
 */
private fun Engine.matchPhotosToSlots(
    slots: List<DesignBlock>,
    photos: List<Photo>,
): List<Pair<DesignBlock, Photo>> {
    val slotRatios = slots.map { logRatio(block.getFrameWidth(it), block.getFrameHeight(it)) }
    val photoRatios = photos.map { logRatio(it.width.toFloat(), it.height.toFloat()) }
    if ((slotRatios + photoRatios).any { !it.isFinite() }) return slots.zip(photos)
    val slotOrder = slots.indices.sortedBy { slotRatios[it] }
    val photoOrder = photos.indices.sortedBy { photoRatios[it] }
    return slotOrder.zip(photoOrder) { slot, photo -> slots[slot] to photos[photo] }
}

private fun logRatio(
    width: Float,
    height: Float,
): Float = ln(width / height)

/**
 * Replaces the caption placeholders with [captions], page by page and top to bottom, so the same book
 * always reads the same. The captions repeat when they run out.
 */
fun Engine.autoFillCaptions(captions: List<String>) {
    if (captions.isEmpty()) return
    var next = 0
    scene.getPages().forEach { page ->
        visuallySorted(childrenTree(page))
            .filter { block.getType(it) == DesignBlockType.Text.key && isPlaceholderText(it) }
            .forEach { block.setString(it, "text/text", captions[next++ % captions.size]) }
    }
}
