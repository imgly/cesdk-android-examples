import android.net.Uri
import ly.img.engine.Color
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.ExportOptions
import ly.img.engine.FillType
import ly.img.engine.FindAssetsQuery
import ly.img.engine.MimeType
import java.nio.ByteBuffer

data class TextDesigns(
    val blocks: DesignBlock,
    val rotated: DesignBlock,
    val previewPng: ByteBuffer,
)

suspend fun textDesigns(
    engine: Engine,
    assetBaseUri: Uri,
): TextDesigns {
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.appendChild(parent = scene, child = page)
    engine.block.setWidth(page, value = 1000F)
    engine.block.setHeight(page, value = 460F)
    engine.block.setFill(page, fill = engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(page, color = Color.fromHex("#FFF1F5F9"))

    // highlight-android-load-designs
    val sourceId = "ly.img.text.designs"
    if (sourceId !in engine.asset.findAllSources()) {
        val catalog = assetBaseUri.buildUpon().appendPath(sourceId).appendPath("content.json").build()
        engine.asset.addLocalSourceFromJSON(contentUri = catalog)
    }
    // highlight-android-load-designs

    // highlight-android-insert-designs
    val presets = engine.asset.findAssets(
        sourceId = sourceId,
        query = FindAssetsQuery(page = 0, perPage = 50),
    ).assets

    suspend fun insert(id: String): DesignBlock {
        val preset = presets.first { it.id == id }
        return checkNotNull(engine.asset.applyAssetSourceAsset(sourceId = sourceId, asset = preset))
    }
    val blocks = insert("imgly_text_design_blocks")
    val rotated = insert("imgly_text_design_rotated")
    // highlight-android-insert-designs

    // highlight-android-edit-designs
    engine.block.forceLoadResources(blocks = listOf(blocks, rotated))
    engine.block.replaceText(blocks, text = "Make every little moment count today")
    if (engine.block.getBoolean(blocks, property = "text/designHasVariations")) {
        engine.block.setInt(blocks, property = "text/designSeed", value = 65)
    }
    engine.block.replaceText(rotated, text = "Find your own rhythm")
    engine.block.setTextColor(blocks, color = Color.fromHex("#FF183B55"))
    engine.block.setTextColor(rotated, color = Color.fromHex("#FF943421"))
    val designs = listOf(blocks, rotated)
    designs.forEach { engine.block.setWidth(it, value = 420F) }
    // highlight-android-edit-designs

    engine.block.setPositionX(blocks, value = 40F)
    engine.block.setPositionY(blocks, value = 80F)
    engine.block.setPositionX(rotated, value = 540F)
    engine.block.setPositionY(rotated, value = 60F)

    engine.block.forceLoadResources(blocks = listOf(page))
    val previewPng = engine.block.export(
        block = page,
        mimeType = MimeType.PNG,
        options = ExportOptions(targetWidth = 1000F, targetHeight = 460F),
    )
    return TextDesigns(blocks, rotated, previewPng)
}
