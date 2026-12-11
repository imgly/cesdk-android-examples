import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.img.engine.Color
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.SceneLayout
import ly.img.engine.ShapeType
import ly.img.engine.SizeMode

suspend fun pages(engine: Engine): PagesGuideSummary = withContext(engine.dispatcher) {
    // highlight-android-pages-create-scene
    // Create a scene with VerticalStack layout for multi-page designs.
    val scene = engine.scene.create(sceneLayout = SceneLayout.VERTICAL_STACK)

    engine.block.setFloat(block = scene, property = "scene/pageSpacing", value = 20F)
    engine.block.setBoolean(
        block = scene,
        property = "scene/pageSpacingInScreenspace",
        value = true,
    )
    // highlight-android-pages-create-scene

    // highlight-android-pages-set-dimensions
    // Set page dimensions at the scene level so new pages share the same size.
    engine.block.setFloat(
        block = scene,
        property = "scene/pageDimensions/width",
        value = 800F,
    )
    engine.block.setFloat(
        block = scene,
        property = "scene/pageDimensions/height",
        value = 600F,
    )
    // highlight-android-pages-set-dimensions

    // highlight-android-pages-create-pages
    val firstPage = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(block = firstPage, value = 800F)
    engine.block.setHeight(block = firstPage, value = 600F)
    engine.block.appendChild(parent = scene, child = firstPage)

    val secondPage = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(block = secondPage, value = 800F)
    engine.block.setHeight(block = secondPage, value = 600F)
    engine.block.appendChild(parent = scene, child = secondPage)
    // highlight-android-pages-create-pages

    // highlight-android-pages-add-content
    val imageBlock = engine.block.create(DesignBlockType.Graphic)
    engine.block.appendChild(parent = firstPage, child = imageBlock)

    val rectShape = engine.block.createShape(ShapeType.Rect)
    engine.block.setShape(block = imageBlock, shape = rectShape)
    engine.block.setWidth(block = imageBlock, value = 400F)
    engine.block.setHeight(block = imageBlock, value = 300F)
    engine.block.setPositionX(block = imageBlock, value = 200F)
    engine.block.setPositionY(block = imageBlock, value = 150F)

    val imageFill = engine.block.createFill(FillType.Image)
    engine.block.setString(
        block = imageFill,
        property = "fill/image/imageFileURI",
        value = "https://img.ly/static/ubq_samples/sample_1.jpg",
    )
    engine.block.setFill(block = imageBlock, fill = imageFill)

    val textBlock = engine.block.create(DesignBlockType.Text)
    engine.block.appendChild(parent = secondPage, child = textBlock)
    engine.block.replaceText(textBlock, text = "Page 2")
    engine.block.setTextFontSize(block = textBlock, fontSize = 48F)
    engine.block.setTextColor(
        block = textBlock,
        color = Color.fromRGBA(r = 0.2F, g = 0.2F, b = 0.2F, a = 1F),
    )
    engine.block.setWidthMode(block = textBlock, mode = SizeMode.AUTO)
    engine.block.setHeightMode(block = textBlock, mode = SizeMode.AUTO)

    val textWidth = engine.block.getFrameWidth(textBlock)
    val textHeight = engine.block.getFrameHeight(textBlock)
    engine.block.setPositionX(block = textBlock, value = (800F - textWidth) / 2F)
    engine.block.setPositionY(block = textBlock, value = (600F - textHeight) / 2F)
    // highlight-android-pages-add-content

    // highlight-android-pages-page-margins
    engine.block.setBoolean(
        block = firstPage,
        property = "page/marginEnabled",
        value = true,
    )
    engine.block.setFloat(block = firstPage, property = "page/margin/top", value = 10F)
    engine.block.setFloat(block = firstPage, property = "page/margin/bottom", value = 10F)
    engine.block.setFloat(block = firstPage, property = "page/margin/left", value = 10F)
    engine.block.setFloat(block = firstPage, property = "page/margin/right", value = 10F)
    // highlight-android-pages-page-margins

    // highlight-android-pages-title-template
    engine.block.setString(
        block = firstPage,
        property = "page/titleTemplate",
        value = "Cover",
    )
    engine.block.setString(
        block = secondPage,
        property = "page/titleTemplate",
        value = "Content",
    )
    // highlight-android-pages-title-template

    // highlight-android-pages-page-background
    engine.block.setFillSolidColor(
        block = secondPage,
        color = Color.fromRGBA(r = 0.95F, g = 0.95F, b = 1F, a = 1F),
    )
    // highlight-android-pages-page-background

    // highlight-android-pages-find-pages
    val allPages = engine.scene.getPages()
    val currentPage = engine.scene.getCurrentPage()
    val pagesByType = engine.block.findByType(DesignBlockType.Page)
    val nearestPages = engine.scene.findNearestToViewPortCenterByType(DesignBlockType.Page)
    // highlight-android-pages-find-pages

    // highlight-android-pages-single-page-mode
    // Enable single page mode and show only the second page.
    engine.editor.setSettingBoolean("features/singlePageModeEnabled", true)
    engine.scene.setCurrentPages(listOf(secondPage))

    // Or show more pages. Two pages form a facing pair.
    engine.scene.setCurrentPages(listOf(firstPage, secondPage))

    // Read the shown pages. The list is empty while the mode is disabled.
    val currentPages = engine.scene.getCurrentPages()
    println("Current pages: $currentPages")

    // Turn the mode off to show every page again.
    engine.editor.setSettingBoolean("features/singlePageModeEnabled", false)
    // highlight-android-pages-single-page-mode

    // highlight-android-pages-page-changed
    // Collect page changes. The flow has no payload, so read the page in the collector.
    val pageChangeJob = launch {
        engine.scene.onCurrentPageChanged().collect {
            // The event also arrives when the last page is removed, so read the page without failing.
            val page = runCatching {
                engine.scene.getCurrentPages().firstOrNull() ?: engine.scene.getCurrentPage()
            }.getOrNull()
            println("Current page changed: $page")
        }
    }

    // Stop collecting when you no longer need the events.
    pageChangeJob.cancel()
    // highlight-android-pages-page-changed

    engine.block.forceLoadResources(listOf(imageBlock, textBlock))

    PagesGuideSummary(
        pageCount = allPages.size,
        currentPageTitle = currentPage?.let {
            engine.block.getString(block = it, property = "page/titleTemplate")
        },
        pageTitles = pagesByType.map {
            engine.block.getString(block = it, property = "page/titleTemplate")
        },
        nearestPageCount = nearestPages.size,
    )
}
