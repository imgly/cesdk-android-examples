import ly.img.engine.DesignBlockType
import ly.img.engine.DesignUnit
import ly.img.engine.Engine
import ly.img.engine.ExportOptions
import ly.img.engine.MimeType
import ly.img.engine.SizeMode
import java.nio.ByteBuffer

data class TextWarp(
    val styles: List<String>,
    val warpStyle: String,
    val bend: Float,
    val horizontalDistortion: Float,
    val verticalDistortion: Float,
    val styleAfterReset: String,
    val warpedPreviewPng: ByteBuffer,
)

suspend fun textWarp(engine: Engine): TextWarp {
    // Demo scaffolding: a page that frames the warped text for the preview export below.
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL)
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 500F)
    engine.block.appendChild(parent = scene, child = page)

    // highlight-android-create-text
    val text = engine.block.create(DesignBlockType.Text)
    engine.block.appendChild(parent = page, child = text)
    engine.block.setWidthMode(text, mode = SizeMode.AUTO)
    engine.block.setHeightMode(text, mode = SizeMode.AUTO)
    engine.block.replaceText(text, text = "WARPED TEXT")
    engine.block.setTextFontSize(text, fontSize = 96F)
    engine.block.setPositionX(text, value = 100F)
    engine.block.setPositionY(text, value = 150F)
    // highlight-android-create-text

    // highlight-android-list-styles
    val styles = engine.block.getEnumValues(enumProperty = "text/warpStyle")
    // highlight-android-list-styles

    // highlight-android-set-style
    engine.block.setEnum(text, property = "text/warpStyle", value = "Arch")
    val warpStyle = engine.block.getEnum(text, property = "text/warpStyle")
    // highlight-android-set-style

    // highlight-android-bend
    engine.block.setFloat(text, property = "text/warpBend", value = 0.7F)
    val bend = engine.block.getFloat(text, property = "text/warpBend")
    // highlight-android-bend

    // highlight-android-distortion
    engine.block.setFloat(text, property = "text/warpHorizontalDistortion", value = 0.3F)
    engine.block.setFloat(text, property = "text/warpVerticalDistortion", value = -0.2F)
    val horizontalDistortion = engine.block.getFloat(text, property = "text/warpHorizontalDistortion")
    val verticalDistortion = engine.block.getFloat(text, property = "text/warpVerticalDistortion")
    // highlight-android-distortion

    // Export a preview of the warped state so the smoke test can verify the rendered result.
    val warpedPreviewPng = engine.block.export(
        block = page,
        mimeType = MimeType.PNG,
        options = ExportOptions(targetWidth = 800F, targetHeight = 500F),
    )

    // highlight-android-reset
    engine.block.setEnum(text, property = "text/warpStyle", value = "None")
    val styleAfterReset = engine.block.getEnum(text, property = "text/warpStyle")
    // highlight-android-reset

    check("Arch" in styles)
    check(warpStyle == "Arch")
    check(bend == 0.7F)
    check(styleAfterReset == "None")
    check(warpedPreviewPng.hasRemaining()) { "Warped text preview export is empty." }

    return TextWarp(
        styles = styles,
        warpStyle = warpStyle,
        bend = bend,
        horizontalDistortion = horizontalDistortion,
        verticalDistortion = verticalDistortion,
        styleAfterReset = styleAfterReset,
        warpedPreviewPng = warpedPreviewPng.asReadOnlyBuffer(),
    )
}
