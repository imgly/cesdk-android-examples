package ly.img.editor.configuration.photobook.scene

import android.net.Uri
import ly.img.engine.Asset
import ly.img.engine.AssetContext
import ly.img.engine.AssetSource
import ly.img.engine.DesignBlockType
import ly.img.engine.FillType
import ly.img.engine.FindAssetsQuery
import ly.img.engine.FindAssetsResult
import ly.img.engine.ShapeType

/** The photos of the open book, which the photo library shows first. */
class BookPhotosSource : AssetSource(SOURCE_ID) {
    private val uris = mutableListOf<Uri>()

    override val supportedMimeTypes = listOf("image/jpeg", "image/png", "image/heic", "image/heif", "image/webp")

    /** Adds [photos] that the source does not have yet, at the end. */
    fun add(photos: List<Uri>) {
        photos.filterNot { it in uris }.forEach { uris += it }
    }

    override suspend fun getGroups(): List<String>? = null

    override suspend fun findAssets(query: FindAssetsQuery): FindAssetsResult {
        val from = query.page * query.perPage
        val page = uris.drop(from).take(query.perPage)
        return FindAssetsResult(
            assets = page.map { it.toAsset() },
            currentPage = query.page,
            nextPage = if (from + page.size < uris.size) query.page + 1 else -1,
            total = uris.size,
        )
    }

    private fun Uri.toAsset() = Asset(
        id = toString(),
        context = AssetContext(SOURCE_ID),
        meta = mapOf(
            "uri" to toString(),
            "thumbUri" to toString(),
            "kind" to "image",
            "blockType" to DesignBlockType.Graphic.key,
            "fillType" to FillType.Image.key,
            "shapeType" to ShapeType.Rect.key,
        ),
    )

    companion object {
        const val SOURCE_ID = "ly.img.photobook.photos"
    }
}
