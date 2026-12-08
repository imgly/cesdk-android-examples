// highlight-size-constraints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.ShapeType
import ly.img.engine.SizeConstraint

fun sizeConstraints(
    license: String?, // pass null or empty for evaluation mode with watermark
    userId: String,
) = CoroutineScope(Dispatchers.Main).launch {
    val engine = Engine.getInstance(id = "ly.img.engine.example")
    engine.start(license = license, userId = userId)
    engine.bindOffscreen(width = 1080, height = 1920)

    // highlight-size-constraint-setup
    val scene = engine.scene.create()

    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    val logo = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(logo, shape = engine.block.createShape(ShapeType.Rect))
    engine.block.setFill(logo, fill = engine.block.createFill(FillType.Color))
    engine.block.setWidth(logo, value = 200F)
    engine.block.setHeight(logo, value = 100F)
    engine.block.appendChild(parent = page, child = logo)
    // highlight-size-constraint-setup

    // highlight-size-constraint-set
    // Keep the logo between 100 and 400 units wide, and at least 50 units high.
    engine.editor.setSizeConstraint(
        block = logo,
        constraint = SizeConstraint(minWidth = 100F, maxWidth = 400F, minHeight = 50F),
    )
    // highlight-size-constraint-set

    // highlight-size-constraint-read
    // Read the range of the block. It is null when the block has none.
    val constraint = engine.editor.getSizeConstraint(logo)
    // highlight-size-constraint-read

    // highlight-size-constraint-remove
    // Remove the range, so user interactions can give the block any size.
    engine.editor.removeSizeConstraint(logo)
    // highlight-size-constraint-remove

    engine.stop()
}

// highlight-size-constraints
