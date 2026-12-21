import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.img.engine.Color
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.MimeType
import ly.img.engine.SceneAutoLayoutDirection
import ly.img.engine.ShapeType
import java.io.File
import java.nio.ByteBuffer

suspend fun pageShapes(engine: Engine): PageShapesGuideSummary = withContext(engine.dispatcher) {
    val scene = engine.scene.create()
    engine.scene.setAutoLayout(scene, direction = SceneAutoLayoutDirection.HORIZONTAL)

    // highlight-android-page-shapes-allow
    engine.editor.setSettingBoolean(keypath = "page/allowShapeChange", value = true)
    // highlight-android-page-shapes-allow

    // Each sticker is a square page with a colored block that covers it.
    val stickerColors = listOf(
        Color.fromRGBA(r = 0.95F, g = 0.45F, b = 0.2F, a = 1F),
        Color.fromRGBA(r = 0.13F, g = 0.36F, b = 0.6F, a = 1F),
        Color.fromRGBA(r = 0.85F, g = 0.15F, b = 0.3F, a = 1F),
    )
    val pages: List<DesignBlock> = stickerColors.map { color ->
        val page = engine.block.create(DesignBlockType.Page)
        engine.block.setWidth(block = page, value = 600F)
        engine.block.setHeight(block = page, value = 600F)
        engine.block.appendChild(parent = scene, child = page)

        val artwork = engine.block.create(DesignBlockType.Graphic)
        engine.block.setShape(block = artwork, shape = engine.block.createShape(ShapeType.Rect))
        val fill = engine.block.createFill(FillType.Color)
        engine.block.setColor(block = fill, property = "fill/color/value", value = color)
        engine.block.setFill(block = artwork, fill = fill)
        engine.block.setWidth(block = artwork, value = 600F)
        engine.block.setHeight(block = artwork, value = 600F)
        engine.block.appendChild(parent = page, child = artwork)
        page
    }
    val (roundPage, hexagonPage, heartPage) = pages

    // highlight-android-page-shapes-ellipse
    setPageShape(engine = engine, page = roundPage, shape = engine.block.createShape(ShapeType.Ellipse))
    // highlight-android-page-shapes-ellipse

    // highlight-android-page-shapes-polygon
    val hexagon = engine.block.createShape(ShapeType.Polygon)
    engine.block.setInt(block = hexagon, property = "shape/polygon/sides", value = 6)
    setPageShape(engine = engine, page = hexagonPage, shape = hexagon)
    // highlight-android-page-shapes-polygon

    // highlight-android-page-shapes-custom-path
    // The heart is drawn in a 100 × 100 coordinate space.
    val heart = engine.block.createShape(ShapeType.VectorPath)
    engine.block.setString(
        block = heart,
        property = "shape/vector_path/path",
        value = "M 50 30 A 20 20 0 0 1 90 30 Q 90 60 50 90 Q 10 60 10 30 A 20 20 0 0 1 50 30 Z",
    )
    engine.block.setFloat(block = heart, property = "shape/vector_path/width", value = 100F)
    engine.block.setFloat(block = heart, property = "shape/vector_path/height", value = 100F)
    setPageShape(engine = engine, page = heartPage, shape = heart)
    // highlight-android-page-shapes-custom-path

    // highlight-android-page-shapes-export
    // Each export is clipped to the page shape. The corners of the PNG are transparent.
    val stickers = listOf("round" to roundPage, "hexagon" to hexagonPage, "heart" to heartPage)
        .map { (name, page) ->
            val image = engine.block.export(block = page, mimeType = MimeType.PNG)
            writePageShapesExport(fileName = "$name.png", buffer = image)
        }
    // highlight-android-page-shapes-export

    // highlight-android-page-shapes-bleed
    // A scale of 1.1 offsets the outline by 5 % of the shorter page side, 30 px here.
    engine.block.setBoolean(block = heartPage, property = "page/marginEnabled", value = true)
    engine.block.setFloat(block = heartPage, property = "page/marginScale", value = 1.1F)

    val heartWithBleed = engine.block.export(block = heartPage, mimeType = MimeType.PNG)
    val heartWithBleedPdf = engine.block.export(block = heartPage, mimeType = MimeType.PDF)
    // highlight-android-page-shapes-bleed

    PageShapesGuideSummary(
        shapeTypes = pages.map { page -> engine.block.getType(checkNotNull(engine.block.getShape(page))) },
        stickers = stickers,
        heartWithBleed = writePageShapesExport(fileName = "heart-with-bleed.png", buffer = heartWithBleed),
        heartWithBleedPdf = writePageShapesExport(fileName = "heart-with-bleed.pdf", buffer = heartWithBleedPdf),
    )
}

// highlight-android-page-shapes-set-page-shape
private fun setPageShape(
    engine: Engine,
    page: DesignBlock,
    shape: DesignBlock,
) {
    // A page supports shapes only while page/allowShapeChange is on.
    check(engine.block.supportsShape(page)) { "Turn on page/allowShapeChange first." }
    // setShape does not destroy the shape it replaces, so we destroy it.
    val previousShape = engine.block.getShape(page)
    engine.block.setShape(block = page, shape = shape)
    previousShape?.let { engine.block.destroy(it) }
}
// highlight-android-page-shapes-set-page-shape

// highlight-android-page-shapes-write-export
private suspend fun writePageShapesExport(
    fileName: String,
    buffer: ByteBuffer,
): File = withContext(Dispatchers.IO) {
    val source = buffer.asReadOnlyBuffer()
    File.createTempFile(fileName.substringBeforeLast('.'), "." + fileName.substringAfterLast('.')).apply {
        outputStream().use { output ->
            while (source.hasRemaining()) {
                output.channel.write(source)
            }
        }
    }
}
// highlight-android-page-shapes-write-export
