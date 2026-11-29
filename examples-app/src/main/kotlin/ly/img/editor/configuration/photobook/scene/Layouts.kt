package ly.img.editor.configuration.photobook.scene

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.img.editor.configuration.photobook.content.PhotobookContent
import ly.img.editor.configuration.photobook.content.openContent
import ly.img.editor.configuration.photobook.model.BookFormat
import ly.img.engine.Asset
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FindAssetsQuery
import ly.img.engine.GlobalScope
import ly.img.engine.Source
import org.json.JSONArray
import org.json.JSONObject

/** The asset source with the page layouts of the open book. */
const val LAYOUTS_SOURCE_ID = "ly.img.photobook.layouts"

/** A page layout: a page of photo slots and texts, stored as a `.blocks` file. */
data class PageLayout(
    val id: String,
    val group: String,
    val thumbnail: Uri,
    val blocks: Uri,
)

/**
 * Adds the layouts for [format] as the asset source [LAYOUTS_SOURCE_ID]. Layouts are designed for one page
 * format, so a square book is not offered portrait layouts.
 */
suspend fun Engine.loadLayouts(
    content: PhotobookContent,
    format: BookFormat,
) {
    val json = withContext(Dispatchers.IO) {
        openContent(applicationContext, content.layouts(format)).use { it.reader().readText() }
    }
    // The source id is fixed, so the layout picker finds the layouts of every format.
    val withId = JSONObject(json).put("id", LAYOUTS_SOURCE_ID).toString()
    if (LAYOUTS_SOURCE_ID in asset.findAllSources()) asset.removeSource(LAYOUTS_SOURCE_ID)
    asset.addLocalSourceFromJSON(contentJSON = withId, basePath = content.layoutsBaseUri.toString())
}

/**
 * The layouts of [LAYOUTS_SOURCE_ID], grouped by their number of photos. The groups are in the order
 * "Titles", "1 Image", "2 Images" and so on.
 */
suspend fun Engine.findLayouts(): Map<String, List<PageLayout>> = asset
    .findAssets(LAYOUTS_SOURCE_ID, FindAssetsQuery(perPage = MAX_LAYOUTS, page = 0))
    .assets
    .mapNotNull { it.toPageLayout() }
    .groupBy { it.group }
    .toSortedMap(compareBy({ it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }, { it }))

private fun Asset.toPageLayout(): PageLayout? {
    val blocks = meta?.get("uri") ?: return null
    return PageLayout(
        id = id,
        group = groups?.firstOrNull().orEmpty(),
        thumbnail = Uri.parse(meta?.get("thumbUri").orEmpty()),
        blocks = Uri.parse(blocks),
    )
}

private const val MAX_LAYOUTS = 1000

/**
 * Applies [layout] to [page]: the page's blocks are replaced by the layout's, the user's text is carried
 * over slot by slot, and the photos move to the new slots in reading order with their filters, adjustments
 * and blur. Each photo is fitted to its new slot, so its crop is reset. Photos that no longer fit wait in the
 * page's stash without their edits, and empty slots take photos from it. Creates one undo step.
 *
 * @return false when the page was deleted while the layout loaded.
 */
suspend fun Engine.applyLayout(
    page: DesignBlock,
    layout: PageLayout,
): Boolean {
    // The layout's fonts and images sit beside its blocks file, so the engine resolves them against its URL.
    val layoutPage = block.loadFromURL(layout.blocks).first()
    stampDefaultTexts(childrenTree(layoutPage))
    // The page can be deleted while the layout loads.
    if (!block.isValid(page)) {
        block.destroy(layoutPage)
        return false
    }

    val oldStash = getStash(page)
    val raisedScopes = listOf("lifecycle/destroy", "lifecycle/duplicate", "appearance/effect", "appearance/blur")
    val scopes = raisedScopes.associateWith { editor.getGlobalScope(it) }
    raisedScopes.forEach { editor.setGlobalScope(it, GlobalScope.ALLOW) }
    var oldPage: DesignBlock? = null
    var applied = false
    try {
        // A layout is designed for one page format. A content aware resize reflows it to the page instead of
        // stretching it, and it needs the layout attached to the scene.
        block.getParent(page)?.let { block.appendChild(parent = it, child = layoutPage) }
        block.resizeContentAware(listOf(layoutPage), block.getWidth(page), block.getHeight(page))

        oldPage = block.duplicate(page)
        block.getChildren(page).forEach { block.destroy(it) }
        block.getChildren(layoutPage).forEach { block.appendChild(parent = page, child = it) }

        val from = partition(oldPage)
        val to = partition(page)
        copyTexts(from.texts, to.texts)
        // An empty slot has nothing worth carrying over.
        val fromPhotos = from.photos.filterNot { isUnfilledImageSlot(it) }
        val count = minOf(fromPhotos.size, to.photos.size)
        repeat(count) {
            setPhotoFill(to.photos[it], getPhotoFill(fromPhotos[it]))
            copyPhotoEdits(from = fromPhotos[it], to = to.photos[it])
        }
        // The overflow comes earlier in the book than the photos that already wait, so it goes first.
        val waiting = fromPhotos.drop(count).map { getPhotoFill(it) } + oldStash
        val openSlots = to.photos.drop(count)
        waiting.take(openSlots.size).forEachIndexed { index, photo -> setPhotoFill(openSlots[index], photo) }
        setStash(page, waiting.drop(openSlots.size))
        openSlots.filter { isUnfilledImageSlot(it) }.forEach { setPlaceholderState(it, isPlaceholder = true) }
        applied = true
    } finally {
        // The temporary pages and the raised scope must not outlive a failure.
        oldPage?.takeIf { block.isValid(it) }?.let { copy ->
            // The copy holds the old blocks, so a failed change puts them and the stash back before the copy goes.
            if (!applied && block.isValid(page)) {
                runCatching {
                    block.getChildren(page).forEach { block.destroy(it) }
                    block.getChildren(copy).forEach { block.appendChild(parent = page, child = it) }
                    setStash(page, oldStash)
                }
            }
            block.destroy(copy)
        }
        if (block.isValid(layoutPage)) block.destroy(layoutPage)
        scopes.forEach { (scope, value) -> editor.setGlobalScope(scope, value) }
    }
    // Without a load the moved photos keep showing the loading look until something else redraws them. The load
    // throws when a photo cannot load, but the layout change is done, so it still gets its undo step.
    try {
        block.forceLoadResources(listOf(page))
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        // The photo shows as failed on the page, and the design check reports it.
    }
    editor.addUndoStep()
    return true
}

private class PageBlocks(
    val texts: List<DesignBlock>,
    val photos: List<DesignBlock>,
)

private fun Engine.partition(page: DesignBlock): PageBlocks {
    val children = visuallySorted(childrenTree(page))
    return PageBlocks(
        texts = children.filter { block.getType(it) == DesignBlockType.Text.key },
        photos = children.filter { isPhotoBlock(it) },
    )
}

/** Gives [to] copies of the effects of [from], such as a filter or the adjustments, and of its blur. */
private fun Engine.copyPhotoEdits(
    from: DesignBlock,
    to: DesignBlock,
) {
    if (block.supportsEffects(from) && block.supportsEffects(to)) {
        block.getEffects(from).forEach { block.appendEffect(to, block.duplicate(it, attachToParent = false)) }
    }
    // A block that never had a blur returns an invalid handle, not null.
    val blur = if (block.supportsBlur(from)) block.getBlur(from)?.takeIf { block.isValid(it) } else null
    if (blur != null && block.supportsBlur(to)) {
        block.setBlur(to, block.duplicate(blur, attachToParent = false))
        block.setBlurEnabled(to, block.isBlurEnabled(from))
    }
}

/** Copies the user's text with its font and color, slot by slot. Template text stays the new layout's. */
private fun Engine.copyTexts(
    from: List<DesignBlock>,
    to: List<DesignBlock>,
) {
    from.zip(to).forEach { (source, target) ->
        val text = block.getString(source, "text/text")
        if (text == getDefaultText(source)) return@forEach
        runCatching {
            block.setFont(target, Uri.parse(block.getString(source, "text/fontFileUri")), block.getTypeface(source))
        }
        block.setString(target, "text/text", text)
        block.setColor(target, "fill/solid/color", block.getColor(source, "fill/solid/color"))
    }
}

/*
 * The stash: photos that a layout change took off a page, until a layout with enough slots takes them back.
 * It is stored in the page's metadata, so undo, redo and deleting the page keep it in step with the page.
 */

private const val STASH_METADATA_KEY = "photobook/stash"

private fun Engine.getStash(page: DesignBlock): List<PhotoFill> {
    if (!block.hasMetadata(page, STASH_METADATA_KEY)) return emptyList()
    val photos = JSONArray(block.getMetadata(page, STASH_METADATA_KEY))
    return List(photos.length()) { index ->
        val photo = photos.getJSONObject(index)
        val sources = photo.getJSONArray("sourceSet")
        PhotoFill(
            imageFileUri = photo.getString("imageFileUri"),
            sourceSet = List(sources.length()) {
                val source = sources.getJSONObject(it)
                Source(Uri.parse(source.getString("uri")), source.getInt("width"), source.getInt("height"))
            },
        )
    }
}

/** Removes the photos waiting on [page]. */
fun Engine.clearStash(page: DesignBlock) = setStash(page, emptyList())

private fun Engine.setStash(
    page: DesignBlock,
    photos: List<PhotoFill>,
) {
    if (photos.isEmpty()) {
        if (block.hasMetadata(page, STASH_METADATA_KEY)) block.removeMetadata(page, STASH_METADATA_KEY)
        return
    }
    val json = JSONArray()
    photos.forEach { photo ->
        val sources = JSONArray()
        photo.sourceSet.forEach {
            sources.put(JSONObject().put("uri", it.uri.toString()).put("width", it.width).put("height", it.height))
        }
        json.put(JSONObject().put("imageFileUri", photo.imageFileUri).put("sourceSet", sources))
    }
    block.setMetadata(page, STASH_METADATA_KEY, json.toString())
}
