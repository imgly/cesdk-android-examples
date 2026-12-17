import ly.img.engine.CMYKColor
import ly.img.engine.Color
import ly.img.engine.ColorSpace
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.GradientColorStop
import ly.img.engine.GrayColor
import ly.img.engine.ProfileColorSpace
import ly.img.engine.RGBAColor
import ly.img.engine.ShapeType

data class CMYKColors(
    val fillColor: CMYKColor,
    val tintedColor: CMYKColor,
    val strokeColor: CMYKColor,
    val shadowColor: CMYKColor,
    val readColor: CMYKColor,
    val convertedCmyk: CMYKColor,
    val convertedSrgb: RGBAColor,
    val gradientStops: List<GradientColorStop>,
    val grayColor: GrayColor,
    val convertedGray: GrayColor,
    val grayAsSrgb: RGBAColor,
)

suspend fun cmykColors(engine: Engine): CMYKColors {
    // highlight-android-create-cmyk
    // CMYK components (c, m, y, k) and tint all range from 0F to 1F.
    val cmykCyan = Color.fromCMYK(c = 1F, m = 0F, y = 0F, k = 0F, tint = 1F)
    val cmykMagenta = Color.fromCMYK(c = 0F, m = 1F, y = 0F, k = 0F, tint = 1F)
    val cmykYellow = Color.fromCMYK(c = 0F, m = 0F, y = 1F, k = 0F, tint = 1F)
    val cmykBlack = Color.fromCMYK(c = 0F, m = 0F, y = 0F, k = 1F, tint = 1F)
    // highlight-android-create-cmyk

    // highlight-android-apply-fill
    val fillBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(fillBlock, shape = engine.block.createShape(ShapeType.Rect))

    val fill = engine.block.createFill(FillType.Color)
    engine.block.setFill(fillBlock, fill = fill)

    // Color fill values currently use the generic color property key.
    engine.block.setColor(fill, property = "fill/color/value", value = cmykCyan)
    // highlight-android-apply-fill

    // highlight-android-tint
    // Tint scales the color intensity without changing the CMYK components.
    val cmykHalfMagenta = Color.fromCMYK(c = 0F, m = 1F, y = 0F, k = 0F, tint = 0.5F)
    val tintedBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(tintedBlock, shape = engine.block.createShape(ShapeType.Rect))
    val tintedFill = engine.block.createFill(FillType.Color)
    engine.block.setFill(tintedBlock, fill = tintedFill)
    engine.block.setColor(tintedFill, property = "fill/color/value", value = cmykHalfMagenta)
    // highlight-android-tint

    // highlight-android-stroke
    val strokeBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(strokeBlock, shape = engine.block.createShape(ShapeType.Rect))

    engine.block.setStrokeEnabled(strokeBlock, enabled = true)
    engine.block.setStrokeWidth(strokeBlock, width = 8F)

    val cmykStrokeColor = Color.fromCMYK(c = 0.8F, m = 0.2F, y = 0F, k = 0.1F, tint = 1F)
    engine.block.setStrokeColor(strokeBlock, color = cmykStrokeColor)
    // highlight-android-stroke

    // highlight-android-shadow
    val shadowBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(shadowBlock, shape = engine.block.createShape(ShapeType.Rect))

    engine.block.setDropShadowEnabled(shadowBlock, enabled = true)
    engine.block.setDropShadowOffsetX(shadowBlock, offsetX = 8F)
    engine.block.setDropShadowOffsetY(shadowBlock, offsetY = 8F)
    engine.block.setDropShadowBlurRadiusX(shadowBlock, blurRadiusX = 12F)
    engine.block.setDropShadowBlurRadiusY(shadowBlock, blurRadiusY = 12F)

    val cmykShadowColor = cmykBlack
    engine.block.setDropShadowColor(shadowBlock, color = cmykShadowColor)
    // highlight-android-shadow

    // highlight-android-read
    val readBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(readBlock, shape = engine.block.createShape(ShapeType.Rect))
    val readFill = engine.block.createFill(FillType.Color)
    engine.block.setFill(readBlock, fill = readFill)
    val cmykOrange = Color.fromCMYK(c = 0F, m = 0.5F, y = 1F, k = 0F, tint = 1F)
    engine.block.setColor(readFill, property = "fill/color/value", value = cmykOrange)

    val retrievedColor = engine.block.getColor(readFill, property = "fill/color/value")
    val retrievedCmyk = when (retrievedColor) {
        is CMYKColor -> retrievedColor
        else -> error("Expected a CMYK color, got $retrievedColor")
    }
    println(
        "CMYK Color - C: ${retrievedCmyk.c}, M: ${retrievedCmyk.m}, " +
            "Y: ${retrievedCmyk.y}, K: ${retrievedCmyk.k}, Tint: ${retrievedCmyk.tint}",
    )
    // highlight-android-read

    // highlight-android-convert
    // Converting CMYK to sRGB reads the document CMYK profile, which is a resource. Load it once
    // first, so the conversion does not have to handle COLOR.PROFILE_NOT_LOADED.
    engine.editor.loadColorProfiles()
    val rgbBlue = Color.fromRGBA(r = 0.2F, g = 0.4F, b = 0.9F, a = 1F)
    val convertedCmyk = engine.editor.convertColorToColorSpace(
        color = rgbBlue,
        colorSpace = ColorSpace.CMYK,
    )

    val cmykGreen = Color.fromCMYK(c = 0.7F, m = 0F, y = 1F, k = 0.2F, tint = 1F)
    val convertedSrgb = engine.editor.convertColorToColorSpace(
        color = cmykGreen,
        colorSpace = ColorSpace.SRGB,
    )
    // highlight-android-convert

    // highlight-android-gray
    // A Gray color has a gray value from 0F (black) to 1F (white) and a tint, and no alpha.
    val gray = Color.fromGray(gray = 0.4F, tint = 1F)
    val grayBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(grayBlock, shape = engine.block.createShape(ShapeType.Rect))
    val grayFill = engine.block.createFill(FillType.Color)
    engine.block.setFill(grayBlock, fill = grayFill)
    engine.block.setColor(grayFill, property = "fill/color/value", value = gray)

    // Convert an sRGB color to Gray, and a Gray color to sRGB.
    val convertedGray = engine.editor.convertColorToColorSpace(color = rgbBlue, colorSpace = ColorSpace.GRAY)
    val grayAsSrgb = engine.editor.convertColorToColorSpace(color = gray, colorSpace = ColorSpace.SRGB)
    // highlight-android-gray

    // highlight-android-gradient
    val gradientBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(gradientBlock, shape = engine.block.createShape(ShapeType.Rect))

    val gradientFill = engine.block.createFill(FillType.LinearGradient)
    engine.block.setFill(gradientBlock, fill = gradientFill)

    val gradientStops = listOf(
        GradientColorStop(stop = 0F, color = cmykCyan),
        GradientColorStop(stop = 0.5F, color = cmykMagenta),
        GradientColorStop(stop = 1F, color = cmykYellow),
    )
    // Gradient fills currently expose their stops through the generic property key.
    engine.block.setGradientColorStops(
        gradientFill,
        property = "fill/gradient/colors",
        colorStops = gradientStops,
    )
    // highlight-android-gradient

    val previousProofEnabled = engine.editor.isSoftProofEnabled()
    val previousProofSpace = engine.editor.getSoftProofColorSpace()

    // highlight-android-soft-proof-cmyk
    engine.editor.setSoftProofColorSpace(ProfileColorSpace.CMYK)
    engine.editor.setSoftProofEnabled(true)
    // highlight-android-soft-proof-cmyk

    // highlight-android-soft-proof-rgb
    engine.editor.setSoftProofColorSpace(ProfileColorSpace.RGB)
    // highlight-android-soft-proof-rgb

    // highlight-android-soft-proof-gray
    engine.editor.setSoftProofColorSpace(ProfileColorSpace.GRAY)
    // highlight-android-soft-proof-gray

    engine.editor.setSoftProofColorSpace(previousProofSpace)
    engine.editor.setSoftProofEnabled(previousProofEnabled)

    return CMYKColors(
        fillColor = engine.block.getColor(fill, property = "fill/color/value") as CMYKColor,
        tintedColor = engine.block.getColor(tintedFill, property = "fill/color/value") as CMYKColor,
        strokeColor = engine.block.getStrokeColor(strokeBlock) as CMYKColor,
        shadowColor = engine.block.getDropShadowColor(shadowBlock) as CMYKColor,
        readColor = retrievedCmyk,
        convertedCmyk = convertedCmyk as CMYKColor,
        convertedSrgb = convertedSrgb as RGBAColor,
        gradientStops = engine.block.getGradientColorStops(
            gradientFill,
            property = "fill/gradient/colors",
        ),
        grayColor = engine.block.getColor(grayFill, property = "fill/color/value") as GrayColor,
        convertedGray = convertedGray as GrayColor,
        grayAsSrgb = grayAsSrgb as RGBAColor,
    )
}
