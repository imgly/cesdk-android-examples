// highlight-upscale-constraints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.ShapeType
import ly.img.engine.UpscaleConstraintRule
import ly.img.engine.UpscaleConstraintScope

fun upscaleConstraints(
    license: String?, // pass null or empty for evaluation mode with watermark
    userId: String,
) = CoroutineScope(Dispatchers.Main).launch {
    val engine = Engine.getInstance(id = "ly.img.engine.example")
    engine.start(license = license, userId = userId)
    engine.bindOffscreen(width = 1080, height = 1920)

    // highlight-upscale-constraint-setup
    val scene = engine.scene.create()

    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(page, value = 800F)
    engine.block.setHeight(page, value = 600F)
    engine.block.appendChild(parent = scene, child = page)

    val sticker = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(sticker, shape = engine.block.createShape(ShapeType.Rect))
    val fill = engine.block.createFill(FillType.Image)
    engine.block.setString(
        block = fill,
        property = "fill/image/imageFileURI",
        value = "https://img.ly/static/ubq_samples/sample_1.jpg",
    )
    engine.block.setFill(sticker, fill = fill)
    engine.block.appendChild(parent = page, child = sticker)
    // highlight-upscale-constraint-setup

    // highlight-upscale-constraint-scene-wide
    // Let every image in the scene grow to twice its source resolution.
    engine.editor.setUpscaleConstraint(UpscaleConstraintRule(maxUpscale = 2F))
    // highlight-upscale-constraint-scene-wide

    // highlight-upscale-constraint-per-block
    // Stop this sticker at its source resolution.
    engine.editor.setUpscaleConstraint(
        UpscaleConstraintRule(maxUpscale = 1F, scope = UpscaleConstraintScope.Block(sticker)),
    )
    // highlight-upscale-constraint-per-block

    // highlight-upscale-constraint-read
    // Read the rule that holds for the block: its own, else the scene-wide default.
    // It is null when no rule holds.
    val active = engine.editor.getUpscaleConstraint(sticker)
    // highlight-upscale-constraint-read

    // highlight-upscale-constraint-remove
    // Remove the rule of the block, so it falls back to the scene-wide default. Use no
    // argument to remove the scene-wide default.
    engine.editor.removeUpscaleConstraint(UpscaleConstraintScope.Block(sticker))
    engine.editor.removeUpscaleConstraint()
    // highlight-upscale-constraint-remove

    engine.stop()
}

// highlight-upscale-constraints
