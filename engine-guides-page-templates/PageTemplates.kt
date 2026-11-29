import android.net.Uri
import android.util.Log
import ly.img.engine.AssetDefinition
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.DesignUnit
import ly.img.engine.Engine
import ly.img.engine.EngineException
import ly.img.engine.FontUnit
import ly.img.engine.SizeMode
import java.io.File

private const val TAG = "PageTemplates"

data class PageTemplates(
    val pageCount: Int,
    val firstPageText: String,
    val appliedPageKeptId: Boolean,
    val appliedPageText: String,
    val outOfRangeIndexRejected: Boolean,
)

suspend fun pageTemplates(engine: Engine): PageTemplates {
    // highlight-android-template-inputs
    val springTemplate = createPageTemplate(engine = engine, headlineText = "Spring Postcard")
    val summerTemplate = createPageTemplate(engine = engine, headlineText = "Summer Postcard")
    val springTemplateFile = File.createTempFile("spring-postcard", ".imgly").apply {
        writeText(springTemplate)
    }
    // highlight-android-template-inputs

    try {
        return usePageTemplates(
            engine = engine,
            springTemplateUri = Uri.fromFile(springTemplateFile),
            summerTemplate = summerTemplate,
        )
    } finally {
        springTemplateFile.delete()
    }
}

private suspend fun usePageTemplates(
    engine: Engine,
    springTemplateUri: Uri,
    summerTemplate: String,
): PageTemplates {
    // highlight-android-setup
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL, fontSizeUnit = FontUnit.PIXEL)
    engine.block.setFloat(block = scene, property = "scene/pageDimensions/width", value = 1200F)
    engine.block.setFloat(block = scene, property = "scene/pageDimensions/height", value = 800F)
    val firstPage = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(block = firstPage, value = 1200F)
    engine.block.setHeight(block = firstPage, value = 800F)
    engine.block.appendChild(parent = scene, child = firstPage)
    // highlight-android-setup

    // highlight-android-register-source
    // The pages view of the editor offers page templates from every source that supports this mime type.
    val pageTemplateMimeType = "application/ubq-page-template"
    engine.asset.addLocalSource(
        sourceId = "ly.img.page.templates",
        supportedMimeTypes = listOf(pageTemplateMimeType),
    )
    engine.asset.addAsset(
        sourceId = "ly.img.page.templates",
        asset = AssetDefinition(
            id = "spring-postcard",
            label = mapOf("en" to "Spring Postcard"),
            meta = mapOf(
                "uri" to springTemplateUri.toString(),
                "mimeType" to pageTemplateMimeType,
            ),
        ),
    )
    // highlight-android-register-source

    // highlight-android-insert-uri
    // Without an index, the new page follows the last page.
    val secondPage = engine.scene.insertPageTemplate(templateUri = springTemplateUri)
    // highlight-android-insert-uri

    // highlight-android-insert-index
    // Index 0 makes the new page the first page.
    engine.scene.insertPageTemplate(template = summerTemplate, index = 0)
    // highlight-android-insert-index

    // highlight-android-apply
    // The page keeps its id, position and size. Its content is replaced.
    engine.scene.applyPageTemplate(page = secondPage, template = summerTemplate)
    // highlight-android-apply

    // highlight-android-save-page
    // A saved page is a page template that the insert and apply calls accept.
    val savedPageTemplate = engine.block.saveToString(blocks = listOf(secondPage))
    engine.scene.insertPageTemplate(template = savedPageTemplate)
    // highlight-android-save-page

    // highlight-android-asset-apply
    // The default apply of a page template asset inserts it after the current page.
    val asset = engine.asset.fetchAsset(sourceId = "ly.img.page.templates", assetId = "spring-postcard")
    if (asset != null) {
        engine.asset.applyAssetSourceAsset(sourceId = "ly.img.page.templates", asset = asset)
    }
    // highlight-android-asset-apply

    // highlight-android-errors
    val outOfRangeIndexRejected = try {
        engine.scene.insertPageTemplate(templateUri = springTemplateUri, index = 99)
        false
    } catch (error: EngineException) {
        // An index past the number of pages fails, and the scene stays unchanged.
        Log.w(TAG, "Page template not inserted", error)
        true
    }
    // highlight-android-errors

    val pages = engine.scene.getPages()
    return PageTemplates(
        pageCount = pages.size,
        firstPageText = headlineOf(engine = engine, page = pages.first()),
        appliedPageKeptId = engine.block.isValid(secondPage) && pages.contains(secondPage),
        appliedPageText = headlineOf(engine = engine, page = secondPage),
        outOfRangeIndexRejected = outOfRangeIndexRejected,
    )
}

// Smoke-test readback of the first text block on a page.
private fun headlineOf(
    engine: Engine,
    page: DesignBlock,
): String {
    val text = engine.block.getChildren(page).first { engine.block.getType(it) == DesignBlockType.Text.key }
    return engine.block.getString(block = text, property = "text/text")
}

// highlight-android-create-template
private suspend fun createPageTemplate(
    engine: Engine,
    headlineText: String,
): String {
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL, fontSizeUnit = FontUnit.PIXEL)
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidthMode(block = page, mode = SizeMode.ABSOLUTE)
    engine.block.setHeightMode(block = page, mode = SizeMode.ABSOLUTE)
    engine.block.setWidth(block = page, value = 1200F)
    engine.block.setHeight(block = page, value = 800F)
    engine.block.appendChild(parent = scene, child = page)

    val headline = engine.block.create(DesignBlockType.Text)
    engine.block.replaceText(block = headline, text = headlineText)
    engine.block.setPositionX(block = headline, value = 100F)
    engine.block.setPositionY(block = headline, value = 100F)
    engine.block.setWidth(block = headline, value = 1000F)
    engine.block.setHeight(block = headline, value = 200F)
    engine.block.appendChild(parent = page, child = headline)

    // A page template is one saved page.
    return engine.block.saveToString(blocks = listOf(page))
}
// highlight-android-create-template
