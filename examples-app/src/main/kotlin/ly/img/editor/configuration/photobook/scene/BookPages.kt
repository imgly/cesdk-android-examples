package ly.img.editor.configuration.photobook.scene

import ly.img.editor.configuration.photobook.model.BookFormat
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine

/** The kinds that a style scene gives its jacket pages. */
object PageKind {
    const val COVER = "photobook/cover"
    const val SPINE = "photobook/spine"
    const val BACK = "photobook/back"
}

/**
 * Marks the pages the kit has set up with the page's own id, so a page from "Add Page" can be told apart.
 * "Duplicate" copies the metadata, so on a duplicate the id names the page it was copied from.
 */
private const val PAGE_METADATA_KEY = "ly.img.photobook.page"

/** The scopes a page from "Add Page" gets, so it can be selected, deleted and duplicated like a book page. */
private val ADDED_PAGE_GRANTS = listOf("editor/select", "lifecycle/destroy", "lifecycle/duplicate")

/** The scopes a page from "Add Page" loses: its color belongs to the style. */
private val ADDED_PAGE_DENIALS = listOf("stroke/change", "fill/change")

/**
 * Sets up a style scene that was just loaded: the size of pages added later, the selectable pages, the
 * caption placeholders and the empty photo slots.
 */
fun Engine.prepareStyleScene(format: BookFormat) {
    val scene = requireNotNull(scene.get())
    // The style scenes leave this size at the spine's width. "Add Page" copies the size of the current page
    // instead, so adoptNewPages sets the size of an added page too.
    block.setFloat(scene, "scene/pageDimensions/width", format.widthMm)
    block.setFloat(scene, "scene/pageDimensions/height", format.heightMm)
    // The template denies selecting pages, but the pages overview and "Change Layout" need it.
    this.scene.getPages().forEach {
        block.setScopeEnabled(it, "editor/select", true)
        block.setMetadata(it, PAGE_METADATA_KEY, it.toString())
    }
    stampDefaultTexts()
    photoBlocks().filter { isUnfilledImageSlot(it) }.forEach { setPlaceholderState(it, isPlaceholder = true) }
}

/** The bleed of a page, which the PDF export turns on. */
private val PAGE_MARGINS = listOf("page/margin/top", "page/margin/bottom", "page/margin/left", "page/margin/right")

/**
 * Sets up the pages that "Add Page" or "Duplicate" created since the last call.
 *
 * @param format the format of the book, whose size a page from "Add Page" takes.
 * @return the pages that were set up.
 */
fun Engine.adoptNewPages(format: BookFormat): List<DesignBlock> {
    val pages = scene.getPages()
    // A page from "Add Page" has the engine's default bleed, not the style's, so it takes that of a page the kit
    // has set up, an inside page if one is left.
    val bleedSource = pages.filter { pageMarker(it) == it.toString() }.let { setUpPages ->
        setUpPages.firstOrNull { !isJacketPage(it) } ?: setUpPages.firstOrNull()
    }
    return pages.filter { pageMarker(it) != it.toString() }.onEach { page ->
        val source = pageMarker(page)?.toIntOrNull()?.takeIf { block.isValid(it) && isPage(it) }
        if (source != null) {
            // The editor's Adopter role enables every scope on a duplicate, so the source's scopes are copied.
            copyScopes(from = source, to = page)
            // The photos waiting on the source stay there, otherwise a larger layout places them twice.
            clearStash(page)
        } else {
            ADDED_PAGE_GRANTS.forEach { block.setScopeEnabled(page, it, true) }
            ADDED_PAGE_DENIALS.forEach { block.setScopeEnabled(page, it, false) }
            // "Add Page" copies the size of the current page, which can be the spine.
            block.setWidth(page, format.widthMm)
            block.setHeight(page, format.heightMm)
            bleedSource?.let { stylePage ->
                PAGE_MARGINS.forEach { block.setFloat(page, it, block.getFloat(stylePage, it)) }
            }
        }
        block.setMetadata(page, PAGE_METADATA_KEY, page.toString())
    }
}

private fun Engine.pageMarker(page: DesignBlock): String? =
    if (block.hasMetadata(page, PAGE_METADATA_KEY)) block.getMetadata(page, PAGE_METADATA_KEY) else null

/** Gives [to] and its descendants the scopes of [from] and its descendants, which have the same structure. */
private fun Engine.copyScopes(
    from: DesignBlock,
    to: DesignBlock,
) {
    val scopes = editor.findAllScopes()
    (listOf(from) + childrenTree(from)).zip(listOf(to) + childrenTree(to)).forEach { (source, target) ->
        scopes.forEach { block.setScopeEnabled(target, it, block.isScopeEnabled(source, it)) }
    }
}

/** Whether [page] is the cover, the spine or the back, which stay in place. */
fun Engine.isJacketPage(page: DesignBlock): Boolean = block.getKind(page) in setOf(PageKind.COVER, PageKind.SPINE, PageKind.BACK)

/**
 * Puts the cover first and the spine and the back last, after the pages overview moved a page past them.
 * Its "Move Up", "Move Down" and "Add Page" buttons cannot be limited, so the order is repaired instead.
 *
 * @return whether a page moved.
 */
fun Engine.keepJacketInPlace(): Boolean {
    val pages = scene.getPages()
    val stack = pages.firstOrNull()?.let { block.getParent(it) } ?: return false
    val cover = pages.firstOrNull { block.getKind(it) == PageKind.COVER }
    val spine = pages.firstOrNull { block.getKind(it) == PageKind.SPINE }
    val back = pages.firstOrNull { block.getKind(it) == PageKind.BACK }
    val inside = pages.filterNot { it == cover || it == spine || it == back }
    val order = listOfNotNull(cover) + inside + listOfNotNull(spine, back)
    if (order == pages) return false
    order.forEachIndexed { index, page -> block.insertChild(parent = stack, child = page, index = index) }
    return true
}

/** Shows every page. The page editor hides them again when it opens. */
fun Engine.showAllPages() {
    scene.getPages().forEach { page ->
        val allowed = block.isScopeEnabled(page, "layer/visibility")
        block.setScopeEnabled(page, "layer/visibility", true)
        block.setVisible(page, true)
        block.setScopeEnabled(page, "layer/visibility", allowed)
    }
}

/** Whether [block] is a page. */
fun Engine.isPage(block: DesignBlock): Boolean = this.block.getType(block) == DesignBlockType.Page.key
