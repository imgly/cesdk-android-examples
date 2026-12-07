import android.util.Log
import ly.img.engine.ContentFillMode
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.EngineErrorCode
import ly.img.engine.EngineException
import ly.img.engine.FillType
import ly.img.engine.Keyframe
import ly.img.engine.KeyframeValue
import ly.img.engine.MimeType
import ly.img.engine.ShapeType
import java.nio.ByteBuffer

private const val TAG = "PageCamera"

data class PageCamera(
    val page: DesignBlock,
    val staticZoom: Float,
    val zoomKeyframeCount: Int,
    val offsetKeyframeCount: Int,
    val showCameraView: Boolean,
    val errorCode: String?,
)

fun pageCamera(engine: Engine): PageCamera {
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(block = page, value = 1920F)
    engine.block.setHeight(block = page, value = 1080F)
    engine.block.appendChild(parent = scene, child = page)
    engine.block.setDuration(block = page, duration = 6.0)

    // An image that fills the page, so the camera has content to show
    val image = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(block = image, shape = engine.block.createShape(ShapeType.Rect))
    val imageFill = engine.block.createFill(FillType.Image)
    engine.block.setString(
        block = imageFill,
        property = "fill/image/imageFileURI",
        value = "https://img.ly/static/ubq_samples/sample_1.jpg",
    )
    engine.block.setFill(block = image, fill = imageFill)
    engine.block.setWidth(block = image, value = 1920F)
    engine.block.setHeight(block = image, value = 1080F)
    engine.block.setContentFillMode(block = image, mode = ContentFillMode.COVER)
    engine.block.appendChild(parent = page, child = image)
    engine.block.setDuration(block = image, duration = 6.0)

    // highlight-android-static-camera
    // The camera centres on a point 200 units right of the page centre,
    // magnified 1.5 times and turned by 0.1 radians.
    engine.block.setFloat(block = page, property = "camera/offset/x", value = 200F)
    engine.block.setFloat(block = page, property = "camera/offset/y", value = 0F)
    engine.block.setFloat(block = page, property = "camera/zoom", value = 1.5F)
    engine.block.setFloat(block = page, property = "camera/rotation", value = 0.1F)
    val staticZoom = engine.block.getFloat(block = page, property = "camera/zoom")
    Log.i(TAG, "zoom: $staticZoom") // 1.5

    // Back to the default camera, which shows the page as it is
    engine.block.setFloat(block = page, property = "camera/offset/x", value = 0F)
    engine.block.setFloat(block = page, property = "camera/zoom", value = 1F)
    engine.block.setFloat(block = page, property = "camera/rotation", value = 0F)
    // highlight-android-static-camera

    // highlight-android-push-in
    // Keyframe times run from 0 to 1 over the page duration of 6 seconds,
    // so 0.5 is at 3 seconds. The zoom goes from 1 to 2.
    engine.block.setKeyframes(
        block = page,
        property = "camera/zoom",
        keyframes = listOf(
            Keyframe(time = 0F, value = KeyframeValue.Float(1F)),
            Keyframe(time = 0.5F, value = KeyframeValue.Float(2F)),
        ),
    )
    // highlight-android-push-in

    // highlight-android-pan
    // After the push-in, the camera pans 400 units to the right
    engine.block.setKeyframes(
        block = page,
        property = "camera/offset/x",
        keyframes = listOf(
            Keyframe(time = 0.5F, value = KeyframeValue.Float(0F)),
            Keyframe(time = 1F, value = KeyframeValue.Float(400F)),
        ),
    )
    // highlight-android-pan

    // highlight-android-camera-view
    // Draw the canvas through the camera. With false, the canvas shows the
    // content without the camera moves, with a dashed outline of what the camera sees.
    engine.editor.setSettingBoolean(keypath = "page/showCameraView", value = true)
    // highlight-android-camera-view

    // highlight-android-errors
    val errorCode = try {
        engine.block.setFloat(block = page, property = "camera/zoom", value = 0F)
        null
    } catch (error: EngineException) {
        if (error.code == EngineErrorCode.BLOCK_PAGE_CAMERA_VALUE_INVALID) {
            Log.i(TAG, "zoom out of range: ${error.code}")
        }
        error.code
    }
    // highlight-android-errors

    return PageCamera(
        page = page,
        staticZoom = staticZoom,
        zoomKeyframeCount = engine.block.getKeyframes(block = page, property = "camera/zoom").size,
        offsetKeyframeCount = engine.block.getKeyframes(block = page, property = "camera/offset/x").size,
        showCameraView = engine.editor.getSettingBoolean(keypath = "page/showCameraView"),
        errorCode = errorCode,
    )
}

suspend fun exportPageCameraVideo(
    engine: Engine,
    page: DesignBlock,
): ByteBuffer {
    // highlight-android-export-video
    // An export always draws the page through its camera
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
