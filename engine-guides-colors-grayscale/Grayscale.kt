import android.net.Uri
import android.util.Log
import ly.img.editor.defaultBaseUri
import ly.img.engine.Color
import ly.img.engine.ColorSpace
import ly.img.engine.DesignBlockType
import ly.img.engine.EffectType
import ly.img.engine.Engine
import ly.img.engine.ExportOptions
import ly.img.engine.FillType
import ly.img.engine.GrayColor
import ly.img.engine.MimeType
import ly.img.engine.OutputProfileMode
import ly.img.engine.ProfileColorSpace
import ly.img.engine.ProfileRole
import ly.img.engine.ProfileSlot
import ly.img.engine.RGBAColor
import ly.img.engine.ShapeType
import java.nio.ByteBuffer

private const val TAG = "Grayscale"

data class Grayscale(
    val saturation: Float,
    val fillColor: GrayColor,
    val strokeColor: GrayColor,
    val fromRgb: GrayColor,
    val asRgb: RGBAColor,
    val sceneString: String,
    val grayPdf: ByteBuffer,
    val grayPng: ByteBuffer,
)

/**
 * Turns a design gray and exports it in one gray channel.
 *
 * @param grayProfileUri a Gray ICC profile, such as a file that your app ships.
 */
suspend fun grayscale(
    engine: Engine,
    grayProfileUri: Uri,
): Grayscale {
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    val imageBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(imageBlock, shape = engine.block.createShape(ShapeType.Rect))
    val imageFill = engine.block.createFill(FillType.Image)
    engine.block.setUri(
        block = imageFill,
        property = "fill/image/imageFileURI",
        value = Uri.parse("https://img.ly/static/ubq_samples/sample_1.jpg"),
    )
    engine.block.setFill(imageBlock, fill = imageFill)
    engine.block.setWidth(imageBlock, value = 240F)
    engine.block.setHeight(imageBlock, value = 240F)
    engine.block.setPositionX(imageBlock, value = 20F)
    engine.block.setPositionY(imageBlock, value = 20F)
    engine.block.appendChild(parent = page, child = imageBlock)

    // highlight-android-black-and-white
    // Remove the color of the image. The rest of the design keeps its colors.
    if (engine.block.supportsEffects(imageBlock)) {
        val adjustments = engine.block.createEffect(type = EffectType.Adjustments)
        engine.block.setFloat(adjustments, property = "effect/adjustments/saturation", value = -1F)
        engine.block.appendEffect(block = imageBlock, effectBlock = adjustments)
    }
    // highlight-android-black-and-white

    // highlight-android-duotone
    // Map the shadows and highlights of a second image to two colors.
    val duotoneBlock = engine.block.duplicate(imageBlock)
    engine.block.setPositionX(duotoneBlock, value = 280F)
    // removeEffect detaches the copied effect, so destroy it too.
    val duotoneCopiedAdjustments = engine.block.getEffects(duotoneBlock).first()
    engine.block.removeEffect(duotoneBlock, index = 0)
    engine.block.destroy(duotoneCopiedAdjustments)
    val duotone = engine.block.createEffect(type = EffectType.DuoToneFilter)
    engine.block.setColor(
        duotone,
        property = "effect/duotone_filter/darkColor",
        value = Color.fromRGBA(r = 0.1F, g = 0.1F, b = 0.2F, a = 1F),
    )
    engine.block.setColor(
        duotone,
        property = "effect/duotone_filter/lightColor",
        value = Color.fromRGBA(r = 0.95F, g = 0.9F, b = 0.8F, a = 1F),
    )
    engine.block.setFloat(duotone, property = "effect/duotone_filter/intensity", value = 1F)
    engine.block.appendEffect(block = duotoneBlock, effectBlock = duotone)
    // highlight-android-duotone

    // highlight-android-lut
    // Or apply a black-and-white LUT to a third image.
    val lutBlock = engine.block.duplicate(imageBlock)
    engine.block.setPositionX(lutBlock, value = 540F)
    // removeEffect detaches the copied effect, so destroy it too.
    val lutCopiedAdjustments = engine.block.getEffects(lutBlock).first()
    engine.block.removeEffect(lutBlock, index = 0)
    engine.block.destroy(lutCopiedAdjustments)
    val lutFilter = engine.block.createEffect(type = EffectType.LutFilter)
    val bwLutUri = defaultBaseUri.buildUpon()
        .appendPath("ly.img.filter.lut")
        .appendPath("LUTs")
        .appendPath("imgly_lut_bw_5_5_128.png")
        .build()
    engine.block.setUri(lutFilter, property = "effect/lut_filter/lutFileURI", value = bwLutUri)
    engine.block.setInt(lutFilter, property = "effect/lut_filter/horizontalTileCount", value = 5)
    engine.block.setInt(lutFilter, property = "effect/lut_filter/verticalTileCount", value = 5)
    engine.block.setFloat(lutFilter, property = "effect/lut_filter/intensity", value = 1F)
    engine.block.appendEffect(block = lutBlock, effectBlock = lutFilter)
    // highlight-android-lut

    // highlight-android-gray-color
    // A Gray color has a gray value from 0F (black) to 1F (white) and a tint.
    val darkGray = Color.fromGray(gray = 0.2F, tint = 1F)
    val rect = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(rect, shape = engine.block.createShape(ShapeType.Rect))
    val rectFill = engine.block.createFill(FillType.Color)
    // setFillSolidColor takes RGBA only, so a Gray fill uses the color property.
    engine.block.setColor(rectFill, property = "fill/color/value", value = darkGray)
    engine.block.setFill(rect, fill = rectFill)
    engine.block.setWidth(rect, value = 760F)
    engine.block.setHeight(rect, value = 280F)
    engine.block.setPositionX(rect, value = 20F)
    engine.block.setPositionY(rect, value = 300F)
    engine.block.appendChild(parent = page, child = rect)

    // The stroke uses the same black ink at half strength.
    engine.block.setStrokeEnabled(rect, enabled = true)
    engine.block.setStrokeWidth(rect, width = 8F)
    engine.block.setStrokeColor(rect, color = Color.fromGray(gray = 0F, tint = 0.5F))
    // highlight-android-gray-color

    // highlight-android-gray-convert
    // Convert any color to Gray, and a Gray color to sRGB.
    val fromRgb = engine.editor.convertColorToColorSpace(
        color = Color.fromRGBA(r = 0.2F, g = 0.4F, b = 0.8F, a = 1F),
        colorSpace = ColorSpace.GRAY,
    )
    Log.i(TAG, "sRGB blue as Gray: $fromRgb")
    val asRgb = engine.editor.convertColorToColorSpace(color = darkGray, colorSpace = ColorSpace.SRGB)
    Log.i(TAG, "Gray 0.2 as sRGB: $asRgb")
    // highlight-android-gray-convert

    // highlight-android-gray-check
    val color = engine.block.getColor(rectFill, property = "fill/color/value")
    if (color is GrayColor) {
        Log.i(TAG, "Gray ${color.gray}, tint ${color.tint}")
    }
    // highlight-android-gray-check

    // highlight-android-gray-soft-proof
    // Turn on the editor soft proof with the Gray target.
    engine.editor.setSoftProofColorSpace(ProfileColorSpace.GRAY)
    engine.editor.setSoftProofEnabled(true)
    // highlight-android-gray-soft-proof
    engine.editor.setSoftProofEnabled(false)

    val sceneString = engine.scene.saveToString(scene)

    // highlight-android-gray-profile
    // A Gray export converts into the profile of the Output Gray slot.
    engine.scene.setDocumentColorProfile(
        slot = ProfileSlot(ProfileRole.OUTPUT, ProfileColorSpace.GRAY),
        uri = grayProfileUri,
    )
    // highlight-android-gray-profile

    // highlight-android-export-pdf
    val grayPdf = engine.block.export(
        page,
        mimeType = MimeType.PDF,
        options = ExportOptions(
            outputColorSpace = ProfileColorSpace.GRAY,
            outputProfileMode = OutputProfileMode.CONVERT,
            embedProfiles = true,
        ),
    )
    // highlight-android-export-pdf

    // highlight-android-export-raster
    val grayPng = engine.block.export(
        page,
        mimeType = MimeType.PNG,
        options = ExportOptions(
            outputColorSpace = ProfileColorSpace.GRAY,
            outputProfileMode = OutputProfileMode.ASSIGN,
        ),
    )
    // highlight-android-export-raster

    return Grayscale(
        saturation = engine.block.getFloat(
            engine.block.getEffects(imageBlock).first(),
            property = "effect/adjustments/saturation",
        ),
        fillColor = engine.block.getColor(rectFill, property = "fill/color/value") as GrayColor,
        strokeColor = engine.block.getStrokeColor(rect) as GrayColor,
        fromRgb = fromRgb as GrayColor,
        asRgb = asRgb as RGBAColor,
        sceneString = sceneString,
        grayPdf = grayPdf,
        grayPng = grayPng,
    )
}
