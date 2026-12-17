// highlight-font-size-limits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine

fun fontSizeLimits(
    license: String?, // pass null or empty for evaluation mode with watermark
    userId: String,
) = CoroutineScope(Dispatchers.Main).launch {
    val engine = Engine.getInstance(id = "ly.img.engine.example")
    engine.start(license = license, userId = userId)
    engine.bindOffscreen(width = 1080, height = 1920)

    // highlight-font-size-limits-setup
    val scene = engine.scene.create()

    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    val text = engine.block.create(DesignBlockType.Text)
    engine.block.replaceText(text, text = "Hello World")
    engine.block.appendChild(parent = page, child = text)
    // highlight-font-size-limits-setup

    // highlight-font-size-limits-set
    // Keep every font size between 12 and 72 points.
    engine.editor.setSettingFloat("text/minFontSize", value = 12F)
    engine.editor.setSettingFloat("text/maxFontSize", value = 72F)
    // highlight-font-size-limits-set

    // highlight-font-size-limits-clamp
    // A size above the maximum becomes 72.
    engine.block.setTextFontSize(text, fontSize = 200F)
    val fontSizes = engine.block.getTextFontSizes(text)
    // highlight-font-size-limits-clamp

    // highlight-font-size-limits-remove
    // 0 removes the limit.
    engine.editor.setSettingFloat("text/minFontSize", value = 0F)
    engine.editor.setSettingFloat("text/maxFontSize", value = 0F)
    // highlight-font-size-limits-remove

    // highlight-allowed-typefaces-set
    // Allow only these typefaces in this text block.
    engine.block.setTextAllowedTypefaces(text, typefaceNames = listOf("Roboto", "Inter"))
    // highlight-allowed-typefaces-set

    // highlight-allowed-typefaces-read
    val allowedTypefaces = engine.block.getTextAllowedTypefaces(text)
    // highlight-allowed-typefaces-read

    // highlight-allowed-typefaces-remove
    // An empty list allows all typefaces again.
    engine.block.setTextAllowedTypefaces(text, typefaceNames = emptyList())
    // highlight-allowed-typefaces-remove

    engine.stop()
}

// highlight-font-size-limits
