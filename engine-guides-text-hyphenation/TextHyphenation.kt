import ly.img.engine.BlockState
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine

private const val COLUMN_TEXT =
    "Die Donaudampfschifffahrtsgesellschaft veröffentlicht ihre Sommerfahrpläne."

suspend fun textHyphenation(engine: Engine): TextHyphenationResult {
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    // highlight-android-create-columns
    fun createColumn(x: Float): DesignBlock {
        val text = engine.block.create(DesignBlockType.Text)
        engine.block.replaceText(block = text, text = COLUMN_TEXT)
        // A fixed width makes the text wrap, which hyphenation needs.
        engine.block.setWidth(text, value = 200F)
        engine.block.setPositionX(text, value = x)
        engine.block.setPositionY(text, value = 50F)
        engine.block.setTextFontSize(text, fontSize = 32F)
        engine.block.appendChild(parent = page, child = text)
        return text
    }

    val autoColumn = createColumn(x = 40F)
    val manualColumn = createColumn(x = 300F)
    val noneColumn = createColumn(x = 560F)
    // highlight-android-create-columns

    // highlight-android-list-languages
    val languages = engine.editor.getHyphenationLanguages()
    val hasGerman = "de" in languages
    // highlight-android-list-languages

    // highlight-android-auto
    if (hasGerman) {
        engine.block.setEnum(block = autoColumn, property = "text/hyphens", value = "Auto")
        engine.block.setString(block = autoColumn, property = "text/languageTag", value = "de-DE")
    }
    val autoMode = engine.block.getEnum(block = autoColumn, property = "text/hyphens")
    val autoLanguage = engine.block.getString(block = autoColumn, property = "text/languageTag")
    // highlight-android-auto

    // highlight-android-soft-hyphens
    // U+00AD marks where a word may break; it stays invisible unless a line breaks there.
    engine.block.replaceText(
        block = manualColumn,
        text = "Die Donau­dampf­schiff­fahrts­gesellschaft veröffentlicht ihre Sommer­fahrpläne.",
    )
    val manualMode = engine.block.getEnum(block = manualColumn, property = "text/hyphens")
    // highlight-android-soft-hyphens

    // highlight-android-none
    engine.block.setEnum(block = noneColumn, property = "text/hyphens", value = "None")
    // highlight-android-none

    // highlight-android-dictionary-base-uri
    // Replace this with the folder on your server that holds the `<id>.txt` dictionaries.
    engine.editor.setSettingString(
        keypath = "hyphenationDictionaryBaseUri",
        value = "https://assets.example.com/cesdk/hyphenation",
    )
    // highlight-android-dictionary-base-uri

    // highlight-android-loading-state
    val stillLoading = listOf(autoColumn, manualColumn, noneColumn).any { block ->
        engine.block.getState(block) is BlockState.Pending
    }
    // highlight-android-loading-state

    return TextHyphenationResult(
        languages = languages,
        modes = listOf(
            autoMode,
            manualMode,
            engine.block.getEnum(block = noneColumn, property = "text/hyphens"),
        ),
        languageTag = autoLanguage,
        stillLoading = stillLoading,
    )
}
