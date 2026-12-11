import android.net.Uri
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.Font
import ly.img.engine.FontStyle
import ly.img.engine.FontWeight
import ly.img.engine.SizeMode
import ly.img.engine.Typeface

fun textVerticalText(engine: Engine): TextVerticalTextResult {
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    // highlight-android-create-text
    val text = engine.block.create(DesignBlockType.Text)
    engine.block.replaceText(block = text, text = "縦書きの文章です。CE.SDK 2026年")
    engine.block.setPositionX(text, value = 300F)
    engine.block.setPositionY(text, value = 50F)
    engine.block.setTextFontSize(text, fontSize = 48F)
    engine.block.appendChild(parent = page, child = text)
    // Noto Sans JP has vertical metrics and vertical punctuation forms. Use the SC or KR file of the same folder
    // for Chinese or Korean text.
    val notoSansJP = Typeface(
        name = "Noto Sans JP",
        fonts = listOf(
            Font(
                uri = Uri.parse("https://cdn.jsdelivr.net/gh/notofonts/noto-cjk@Sans2.004/Sans/SubsetOTF/JP/NotoSansJP-Regular.otf"),
                subFamily = "Regular",
                weight = FontWeight.NORMAL,
                style = FontStyle.NORMAL,
            ),
        ),
    )
    engine.block.setTypeface(block = text, typeface = notoSansJP)
    // highlight-android-create-text

    // highlight-android-list-modes
    val writingModes = engine.block.getEnumValues(enumProperty = "text/writingMode")
    // highlight-android-list-modes

    // highlight-android-set-vertical
    engine.block.setEnum(block = text, property = "text/writingMode", value = "VerticalRightToLeft")
    val writingMode = engine.block.getEnum(block = text, property = "text/writingMode")
    // highlight-android-set-vertical

    // highlight-android-fixed-height
    // In vertical mode the height sets the column length, so the text wraps into a new column on its left.
    engine.block.setHeightMode(text, mode = SizeMode.ABSOLUTE)
    engine.block.setHeight(text, value = 400F)
    engine.block.setWidthMode(text, mode = SizeMode.AUTO)
    // highlight-android-fixed-height

    // highlight-android-set-vertical-lr
    // Columns start at the left edge and follow to the right.
    val leftToRightText = engine.block.duplicate(text)
    engine.block.setEnum(block = leftToRightText, property = "text/writingMode", value = "VerticalLeftToRight")
    engine.block.setPositionX(leftToRightText, value = 560F)
    engine.block.setPositionY(leftToRightText, value = 50F)
    // highlight-android-set-vertical-lr

    // highlight-android-set-horizontal
    val horizontalText = engine.block.duplicate(text)
    engine.block.setEnum(block = horizontalText, property = "text/writingMode", value = "Horizontal")
    engine.block.setHeightMode(horizontalText, mode = SizeMode.AUTO)
    engine.block.setPositionX(horizontalText, value = 40F)
    engine.block.setPositionY(horizontalText, value = 500F)
    engine.block.setTextFontSize(horizontalText, fontSize = 32F)
    // highlight-android-set-horizontal

    return TextVerticalTextResult(
        writingModes = writingModes,
        writingMode = writingMode,
        horizontalMode = engine.block.getEnum(block = horizontalText, property = "text/writingMode"),
    )
}
