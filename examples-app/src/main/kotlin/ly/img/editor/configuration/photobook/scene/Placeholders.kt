package ly.img.editor.configuration.photobook.scene

import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.Source

/*
 * What counts as placeholder content: a photo slot without a photo, and a caption whose content still equals
 * the template text it was stamped with. Auto-fill, the layouts and the validation share these rules.
 */

private const val DEFAULT_TEXT_METADATA_KEY = "photobook/defaultText"

/** The template texts of the captions, which "Use examples" replaces and validation reports. */
val CaptionDefaults = listOf("Add a caption", "Write a few lines about these photos.")

/**
 * Whether [block] holds a photo. Templates do not always set a block's kind, so the fill decides: a block
 * with an image fill is a photo slot.
 */
fun Engine.isPhotoBlock(block: DesignBlock): Boolean {
    if (!this.block.supportsFill(block)) return false
    val fill = this.block.getFill(block) ?: return false
    return this.block.isValid(fill) && this.block.getType(fill) == FillType.Image.key
}

/** A photo as an image fill stores it. Both fields are empty when there is no photo. */
data class PhotoFill(
    val imageFileUri: String,
    val sourceSet: List<Source>,
) {
    val isEmpty: Boolean get() = imageFileUri.isEmpty() && sourceSet.isEmpty()

    /** Any uri of the photo, or an empty string. */
    val uri: String get() = imageFileUri.ifEmpty { sourceSet.firstOrNull()?.uri?.toString().orEmpty() }
}

fun Engine.getPhotoFill(block: DesignBlock): PhotoFill {
    val fill = this.block.getFill(block)
    if (fill == null || !this.block.isValid(fill)) return PhotoFill("", emptyList())
    return PhotoFill(
        imageFileUri = this.block.getString(fill, "fill/image/imageFileURI"),
        sourceSet = this.block.getSourceSet(fill, "fill/image/sourceSet"),
    )
}

/**
 * Writes [photo] into the fill of [block]. A filled slot stops being a placeholder, an emptied one
 * becomes one again.
 */
fun Engine.setPhotoFill(
    block: DesignBlock,
    photo: PhotoFill,
) {
    val fill = this.block.getFill(block) ?: return
    this.block.setString(fill, "fill/image/imageFileURI", photo.imageFileUri)
    this.block.setSourceSet(fill, "fill/image/sourceSet", photo.sourceSet)
    this.block.resetCrop(block)
    setPlaceholderState(block, isPlaceholder = photo.isEmpty)
}

/**
 * Makes [block] a placeholder or a regular photo. An empty slot shows the editor's placeholder button,
 * which opens the photo library, so a tap fills it.
 */
fun Engine.setPlaceholderState(
    block: DesignBlock,
    isPlaceholder: Boolean,
) {
    val fill = this.block.getFill(block)
    if (fill != null && this.block.supportsPlaceholderBehavior(fill)) {
        this.block.setPlaceholderBehaviorEnabled(fill, isPlaceholder)
    }
    this.block.setPlaceholderControlsOverlayEnabled(block, isPlaceholder)
    this.block.setPlaceholderControlsButtonEnabled(block, isPlaceholder)
    this.block.setPlaceholderEnabled(block, isPlaceholder)
}

/** Whether [block] is a photo slot without a photo. */
fun Engine.isUnfilledImageSlot(block: DesignBlock): Boolean = isPhotoBlock(block) && getPhotoFill(block).uri.isEmpty()

/** Every photo slot of the scene. */
fun Engine.photoBlocks(): List<DesignBlock> = block.findByType(DesignBlockType.Graphic).filter { isPhotoBlock(it) }

/**
 * Remembers the template text of every text, so a layout change and the validation can tell template text
 * from the user's own text. "Duplicate" copies the stamps.
 *
 * @param blocks the blocks a template just brought in, or null for every text of the scene. Stamping the
 * whole scene later would also stamp text that the user typed.
 */
fun Engine.stampDefaultTexts(blocks: List<DesignBlock>? = null) {
    (blocks ?: block.findByType(DesignBlockType.Text))
        .filter { block.getType(it) == DesignBlockType.Text.key && !block.hasMetadata(it, DEFAULT_TEXT_METADATA_KEY) }
        .forEach { block.setMetadata(it, DEFAULT_TEXT_METADATA_KEY, block.getString(it, "text/text")) }
}

/** The template text that [block] was stamped with, or null. */
fun Engine.getDefaultText(block: DesignBlock): String? = this.block
    .takeIf { it.hasMetadata(block, DEFAULT_TEXT_METADATA_KEY) }
    ?.getMetadata(block, DEFAULT_TEXT_METADATA_KEY)

/**
 * Whether [block] is a caption that still shows its template text. Other template text, such as a title, is
 * part of the design.
 */
fun Engine.isPlaceholderText(block: DesignBlock): Boolean {
    val defaultText = getDefaultText(block) ?: return false
    return defaultText in CaptionDefaults && this.block.getString(block, "text/text") == defaultText
}
