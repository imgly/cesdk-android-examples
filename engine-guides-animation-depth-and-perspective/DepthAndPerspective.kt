import android.util.Log
import ly.img.engine.ContentFillMode
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.EngineException
import ly.img.engine.FillType
import ly.img.engine.Keyframe
import ly.img.engine.KeyframeValue
import ly.img.engine.MimeType
import ly.img.engine.ShapeType
import ly.img.engine.SizeMode
import java.nio.ByteBuffer

private const val TAG = "DepthAndPerspective"

data class DepthAndPerspective(
    val page: DesignBlock,
    val backgroundDepth: Float,
    val sortByDepth: Boolean,
    val focusKeyframeCount: Int,
    val errorCodes: List<String>,
)

fun depthAndPerspective(engine: Engine): DepthAndPerspective {
    val scene = engine.scene.create()
    // 72 DPI, so a font size in points matches the same number of pixels
    engine.block.setFloat(block = scene, property = "scene/dpi", value = 72F)
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(block = page, value = 1920F)
    engine.block.setHeight(block = page, value = 1080F)
    engine.block.appendChild(parent = scene, child = page)
    engine.block.setDuration(block = page, duration = 8.0)

    // An image block of the given frame that lasts as long as the page
    fun addImage(
        uri: String,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ): DesignBlock {
        val block = engine.block.create(DesignBlockType.Graphic)
        engine.block.setShape(block = block, shape = engine.block.createShape(ShapeType.Rect))
        val fill = engine.block.createFill(FillType.Image)
        engine.block.setString(block = fill, property = "fill/image/imageFileURI", value = uri)
        engine.block.setFill(block = block, fill = fill)
        engine.block.setPositionX(block = block, value = x)
        engine.block.setPositionY(block = block, value = y)
        engine.block.setWidth(block = block, value = width)
        engine.block.setHeight(block = block, value = height)
        engine.block.setContentFillMode(block = block, mode = ContentFillMode.COVER)
        engine.block.setDuration(block = block, duration = 8.0)
        return block
    }

    // The title is added first, so without sorting the other layers would cover it.
    val title = engine.block.create(DesignBlockType.Text)
    engine.block.replaceText(block = title, text = "Depth and Perspective")
    engine.block.setTextFontSize(block = title, fontSize = 80F)
    engine.block.setPositionX(block = title, value = 760F)
    engine.block.setPositionY(block = title, value = 560F)
    engine.block.setWidth(block = title, value = 700F)
    engine.block.setHeightMode(block = title, mode = SizeMode.AUTO)
    engine.block.setDuration(block = title, duration = 8.0)
    engine.block.appendChild(parent = page, child = title)

    // The background is far away, so it shrinks. It is 2.2 times the page size, so it still covers the page.
    val background = addImage("https://img.ly/static/ubq_samples/sample_1.jpg", -1152F, -648F, 4224F, 2376F)
    engine.block.appendChild(parent = page, child = background)
    val card = addImage("https://img.ly/static/ubq_samples/sample_2.jpg", 510F, 190F, 900F, 600F)
    engine.block.appendChild(parent = page, child = card)

    // highlight-android-layers
    // Positive depth is farther from the camera, negative depth nearer.
    engine.block.setFloat(block = background, property = "transform/z", value = 600F)
    engine.block.setFloat(block = card, property = "transform/z", value = 200F)
    engine.block.setFloat(block = title, property = "transform/z", value = -150F)
    // highlight-android-layers

    // highlight-android-lens
    // A block at depth z scales by perspective / (perspective + z - camera/z) about the page centre:
    // the background by 1000 / 1600, the title by 1000 / 850.
    engine.block.setFloat(block = page, property = "camera/perspective", value = 1000F)
    // highlight-android-lens

    // highlight-android-sort
    // Draw the page's children from the farthest to the nearest
    engine.block.setBoolean(block = page, property = "camera/sortByDepth", value = true)
    // highlight-android-sort

    // highlight-android-push-in
    // The camera moves 300 units towards the page in the first 4 seconds.
    // The near title grows faster than the far background.
    engine.block.setKeyframes(
        block = page,
        property = "camera/z",
        keyframes = listOf(
            Keyframe(time = 0F, value = KeyframeValue.Float(0F)),
            Keyframe(time = 0.5F, value = KeyframeValue.Float(300F)),
        ),
    )
    // highlight-android-push-in

    // highlight-android-parallax
    // In the last 4 seconds the camera pans 300 units to the right. Deeper layers move less, which gives parallax.
    engine.block.setKeyframes(
        block = page,
        property = "camera/offset/x",
        keyframes = listOf(
            Keyframe(time = 0.5F, value = KeyframeValue.Float(0F)),
            Keyframe(time = 1F, value = KeyframeValue.Float(300F)),
        ),
    )
    // highlight-android-parallax

    // highlight-android-tilt
    // The tilt turns about the anchor, so the card swings about its centre.
    // Angles are in radians, the default angle unit of the scene.
    engine.block.setFloat(block = card, property = "transform/anchor/x", value = 450F)
    engine.block.setFloat(block = card, property = "transform/anchor/y", value = 300F)
    engine.block.setKeyframes(
        block = card,
        property = "transform/rotation/y",
        keyframes = listOf(
            Keyframe(time = 0F, value = KeyframeValue.Float(-0.5F)),
            Keyframe(time = 1F, value = KeyframeValue.Float(0.5F)),
        ),
    )
    // highlight-android-tilt

    // highlight-android-rack-focus
    // The aperture is the diameter of the lens. The focus moves from the title to the card and then to the background.
    engine.block.setFloat(block = page, property = "camera/aperture", value = 40F)
    engine.block.setKeyframes(
        block = page,
        property = "camera/focusZ",
        keyframes = listOf(
            Keyframe(time = 0F, value = KeyframeValue.Float(-150F)),
            Keyframe(time = 0.5F, value = KeyframeValue.Float(200F)),
            Keyframe(time = 1F, value = KeyframeValue.Float(600F)),
        ),
    )
    // highlight-android-rack-focus

    // highlight-android-camera-view
    // The canvas draws depth, tilt and depth of field. The camera view also applies
    // camera/z and the camera moves, as the export does.
    engine.editor.setSettingBoolean(keypath = "page/showCameraView", value = true)
    // highlight-android-camera-view

    // highlight-android-errors
    val errorCodes = mutableListOf<String>()

    fun logErrorCode(change: () -> Unit) {
        try {
            change()
        } catch (error: EngineException) {
            Log.i(TAG, "error: ${error.code}")
            errorCodes += error.code
        }
    }
    // EngineErrorCode.BLOCK_PAGE_CAMERA_VALUE_INVALID: the perspective is at least 1
    logErrorCode { engine.block.setFloat(block = page, property = "camera/perspective", value = 0F) }
    // EngineErrorCode.BLOCK_TYPE_CANNOT_HAVE_DEPTH: pages and groups have no depth
    logErrorCode { engine.block.setFloat(block = page, property = "transform/z", value = 100F) }
    // EngineErrorCode.BLOCK_TRANSFORM_LOCKED_DEPTH: a locked transform keeps its depth
    engine.block.setTransformLocked(block = card, locked = true)
    logErrorCode { engine.block.setFloat(block = card, property = "transform/z", value = 0F) }
    engine.block.setTransformLocked(block = card, locked = false)
    // highlight-android-errors

    return DepthAndPerspective(
        page = page,
        backgroundDepth = engine.block.getFloat(block = background, property = "transform/z"),
        sortByDepth = engine.block.getBoolean(block = page, property = "camera/sortByDepth"),
        focusKeyframeCount = engine.block.getKeyframes(block = page, property = "camera/focusZ").size,
        errorCodes = errorCodes,
    )
}

suspend fun exportDepthAndPerspectiveVideo(
    engine: Engine,
    page: DesignBlock,
): ByteBuffer {
    // highlight-android-export-video
    // An export always draws the page through its camera, with depth
    val video = engine.block.exportVideo(
        block = page,
        timeOffset = 0.0,
        duration = engine.block.getDuration(block = page),
        mimeType = MimeType.MP4,
        progressCallback = {},
    )
    // highlight-android-export-video
    return video
}
