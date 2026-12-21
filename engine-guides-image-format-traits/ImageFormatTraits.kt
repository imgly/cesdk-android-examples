import android.net.Uri
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.ExportOptions
import ly.img.engine.FillType
import ly.img.engine.ShapeType
import java.nio.ByteBuffer

// A 16 x 12 pixel gradient as a JPEG XL file, synthetic and CC0.
private const val JPEG_XL_SAMPLE = "data:image/jxl;base64," +
    "/wpYMLChuBAATIAoAJABtZ/gJYzN9lwoGCSMomDEBsRgmDF4uBisz4XzjP/f4f////9H/nP+gsY1/6/RAJD9M4xnyl0/lVCeaRhjSJCD" +
    "AYhUkkiEyMb2K4gWVND7x7/76Z7JuCSkoAMIAAAAyJqHhLRFBQ=="

suspend fun imageFormatTraits(engine: Engine): ByteBuffer {
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    // highlight-android-import
    val imageFill = engine.block.createFill(FillType.Image)
    engine.block.setUri(
        block = imageFill,
        property = "fill/image/imageFileURI",
        value = Uri.parse(JPEG_XL_SAMPLE),
    )

    val image = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(image, shape = engine.block.createShape(ShapeType.Rect))
    engine.block.setFill(image, fill = imageFill)
    engine.block.setWidth(image, value = 800F)
    engine.block.setHeight(image, value = 600F)
    engine.block.appendChild(parent = page, child = image)
    // highlight-android-import

    // highlight-android-export
    val tiff = engine.block.export(
        block = page,
        mimeType = "image/tiff",
        options = ExportOptions(encoderOptions = """{"compression":"deflate"}"""),
    )
    // highlight-android-export

    return tiff
}
