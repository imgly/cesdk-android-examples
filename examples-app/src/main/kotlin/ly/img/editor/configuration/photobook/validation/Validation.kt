package ly.img.editor.configuration.photobook.validation

import ly.img.editor.configuration.photobook.scene.getPhotoFill
import ly.img.editor.configuration.photobook.scene.isPhotoBlock
import ly.img.editor.configuration.photobook.scene.isPlaceholderText
import ly.img.editor.configuration.photobook.scene.isUnfilledImageSlot
import ly.img.editor.configuration.photobook.scene.parentPage
import ly.img.editor.configuration.photobook.scene.photoBlocks
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import kotlin.math.max
import kotlin.math.min

/** How serious a finding is. Neither blocks the export. */
enum class Severity { Failed, Warning }

/**
 * A check of the book's design.
 *
 * @param title the name shown in the check sheet.
 */
enum class Check(
    val title: String,
) {
    OutsidePage("Outside of page"),
    ProtrudesFromPage("Protrudes from page"),
    LowResolution("Low resolution"),
    DuplicateImage("Duplicate image"),
    EmptyPage("Empty page"),
    PlaceholderImage("Placeholder image"),
    PlaceholderText("Placeholder text"),
}

/** What a block is, for the icon and the name in the check sheet. */
enum class BlockKind { Image, Text, Page, Other }

data class Finding(
    val check: Check,
    val block: DesignBlock,
    val severity: Severity,
    val kind: BlockKind,
)

// highlight-starter-kit-low-resolution-thresholds

/**
 * When a photo counts as too low a resolution to print. Quality is the photo's pixels divided by the
 * pixels its slot needs at the scene's DPI, so 1 is exactly enough.
 *
 * These are demo values. Adjust them for production print.
 */
object LowResolutionThresholds {
    const val FAILED = 0.15F
    const val WARNING = 0.25F
}
// highlight-starter-kit-low-resolution-thresholds

/**
 * How much of a block may sit outside its page before it counts as protruding. A full-bleed photo is
 * larger than the page on purpose, so only a block that leaves a tenth of itself outside is reported.
 */
private const val PAGE_OVERLAP_THRESHOLD = 0.9F

/**
 * Runs every check on the scene in [engine].
 *
 * @param photoSize returns the pixel width and height of the photo at a uri, or null when it is not known.
 * A photo of unknown size passes the low resolution check.
 */
suspend fun Engine.validateBook(photoSize: suspend (String) -> Pair<Int, Int>?): List<Finding> {
    val findings = mutableListOf<Finding>()

    fun add(
        check: Check,
        blocks: List<DesignBlock>,
        severity: Severity,
    ) = blocks.forEach { findings += Finding(check, it, severity, kindOf(it)) }

    val overlaps = overlapsWithPage()
    add(Check.OutsidePage, overlaps.filterValues { it == 0F }.keys.toList(), Severity.Failed)
    add(Check.ProtrudesFromPage, overlaps.filterValues { it > 0F && it < PAGE_OVERLAP_THRESHOLD }.keys.toList(), Severity.Warning)

    photoBlocks().filterNot { isUnfilledImageSlot(it) }.forEach { photo ->
        val quality = imageQuality(photo, photoSize)
        if (!block.isValid(photo)) return@forEach
        when {
            quality < LowResolutionThresholds.FAILED -> add(Check.LowResolution, listOf(photo), Severity.Failed)
            quality < LowResolutionThresholds.WARNING -> add(Check.LowResolution, listOf(photo), Severity.Warning)
        }
    }

    add(Check.DuplicateImage, duplicateImageBlocks(), Severity.Warning)
    add(Check.EmptyPage, scene.getPages().filter { block.getChildren(it).isEmpty() }, Severity.Warning)
    add(Check.PlaceholderImage, photoBlocks().filter { isUnfilledImageSlot(it) }, Severity.Warning)
    add(Check.PlaceholderText, block.findByType(DesignBlockType.Text).filter { isPlaceholderText(it) }, Severity.Warning)
    return sortedByPage(findings)
}

/**
 * Sorts [findings] by their page, in the order of the pages overview. Within a page the check order stays.
 * A finding whose block is gone goes last.
 */
private fun Engine.sortedByPage(findings: List<Finding>): List<Finding> {
    val pageOrder = scene.getPages().withIndex().associate { (index, page) -> page to index }
    return findings.sortedBy { finding ->
        val page = when {
            !block.isValid(finding.block) -> null
            finding.kind == BlockKind.Page -> finding.block
            else -> parentPage(finding.block)
        }
        page?.let { pageOrder[it] } ?: Int.MAX_VALUE
    }
}

private fun Engine.kindOf(block: DesignBlock): BlockKind = when {
    isPhotoBlock(block) -> BlockKind.Image
    this.block.getType(block) == DesignBlockType.Text.key -> BlockKind.Text
    this.block.getType(block) == DesignBlockType.Page.key -> BlockKind.Page
    else -> BlockKind.Other
}

/**
 * The share of each text and graphic that lies on its own page, from 0 to 1.
 */
private fun Engine.overlapsWithPage(): Map<DesignBlock, Float> {
    val result = mutableMapOf<DesignBlock, Float>()
    (block.findByType(DesignBlockType.Text) + block.findByType(DesignBlockType.Graphic)).forEach { item ->
        val page = parentPage(item) ?: return@forEach
        val box = pageLocalBox(item, page) ?: return@forEach
        val pageWidth = runCatching { block.getFrameWidth(page) }.getOrNull() ?: return@forEach
        val pageHeight = runCatching { block.getFrameHeight(page) }.getOrNull() ?: return@forEach
        result[item] = shareOnPage(box[0], box[2], pageWidth) * shareOnPage(box[1], box[3], pageHeight)
    }
    return result
}

/**
 * The share of the span from [low] to [high] that lies between 0 and [limit]. A line has no width or no height, so
 * on that axis the share is 1 when it lies inside the page and 0 when not.
 */
private fun shareOnPage(
    low: Float,
    high: Float,
    limit: Float,
): Float {
    if (high <= low) return if (low in 0F..limit) 1F else 0F
    return max(0F, min(high, limit) - max(low, 0F)) / (high - low)
}

/**
 * The box of [item] as left, top, right and bottom, relative to the corner of [page]. The global boxes of both
 * come from the same layout, so their difference holds while the stacked pages move.
 */
private fun Engine.pageLocalBox(
    item: DesignBlock,
    page: DesignBlock,
): FloatArray? = runCatching {
    val left = block.getGlobalBoundingBoxX(item) - block.getGlobalBoundingBoxX(page)
    val top = block.getGlobalBoundingBoxY(item) - block.getGlobalBoundingBoxY(page)
    floatArrayOf(
        left,
        top,
        left + block.getGlobalBoundingBoxWidth(item),
        top + block.getGlobalBoundingBoxHeight(item),
    )
}.getOrNull()

/** The photo blocks that share a photo with another block. Empty slots are the placeholder check's. */
private fun Engine.duplicateImageBlocks(): List<DesignBlock> {
    val urisByBlock = photoBlocks()
        .filterNot { isUnfilledImageSlot(it) }
        .associateWith { photo ->
            val fill = getPhotoFill(photo)
            (listOf(fill.imageFileUri) + fill.sourceSet.map { it.uri.toString() }).filter { it.isNotEmpty() }.toSet()
        }
    val counts = urisByBlock.values.flatten().groupingBy { it }.eachCount()
    return urisByBlock.filterValues { uris -> uris.any { counts.getValue(it) > 1 } }.keys.toList()
}

/**
 * The print quality of a photo: its pixels divided by the pixels its slot needs at the scene's DPI, taking
 * the crop into account. 1 when the photo or the slot cannot be measured.
 */
private suspend fun Engine.imageQuality(
    photo: DesignBlock,
    photoSize: suspend (String) -> Pair<Int, Int>?,
): Float {
    val scene = scene.get() ?: return 1F
    val frameWidth = runCatching { block.getFrameWidth(photo) }.getOrNull() ?: return 1F
    val frameHeight = runCatching { block.getFrameHeight(photo) }.getOrNull() ?: return 1F
    val unit = block.getEnum(scene, "scene/designUnit")
    val dpi = block.getFloat(scene, "scene/dpi")

    fun toPixels(value: Float) = when (unit) {
        "Pixel" -> value
        "Millimeter" -> value * dpi / 25.4F
        else -> value * dpi
    }
    val (width, height) = photoSize(getPhotoFill(photo).uri)?.takeIf { it.first > 0 && it.second > 0 } ?: return 1F
    if (!block.isValid(photo)) return 1F
    val scaleX = block.getCropScaleX(photo).takeIf { it != 0F } ?: 1F
    val scaleY = block.getCropScaleY(photo).takeIf { it != 0F } ?: 1F
    val coverRatio = max(toPixels(frameWidth) / (width / scaleX), toPixels(frameHeight) / (height / scaleY))
    return 1F / coverRatio
}
