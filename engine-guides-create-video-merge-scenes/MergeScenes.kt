import android.net.Uri
import android.util.Log
import ly.img.editor.defaultBaseUri
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.ShapeType
import ly.img.engine.SizeMode

private const val TAG = "MergeScenes"

data class MergeScenes(
    val introBlocks: List<DesignBlock>,
    val titleBlocks: List<DesignBlock>,
    val pageDuration: Double,
    val mergeErrorThrown: Boolean,
    val pageDurationAfterError: Double,
)

suspend fun mergeScenes(
    engine: Engine,
    assetBaseUri: Uri = defaultBaseUri,
): MergeScenes {
    fun videoUri(fileName: String): Uri = assetBaseUri.buildUpon()
        .appendPath("ly.img.video")
        .appendPath("videos")
        .appendPath(fileName)
        .build()

    val waveUri = videoUri("pexels-drone-footage-of-a-surfer-barrelling-a-wave-12715991.mp4")
    val mainUri = videoUri("pexels-tony-schnagl-5528015.mp4")
    val titleUri = videoUri("pexels-taryn-elliott-8713114.mp4")

    // highlight-android-build-scenes
    // Each call builds a one-page video scene and saves it to a string.
    suspend fun buildScene(
        videoUri: Uri,
        duration: Double,
        title: String,
    ): String {
        val scene = engine.scene.create()
        engine.block.setEnum(scene, "scene/mode", "Video")
        val page = engine.block.create(DesignBlockType.Page)
        engine.block.appendChild(parent = scene, child = page)
        engine.block.setWidth(page, value = 1920F)
        engine.block.setHeight(page, value = 1080F)

        // The background track places its clips one after another and sets the page duration.
        val backgroundTrack = engine.block.create(DesignBlockType.Track)
        engine.block.appendChild(parent = page, child = backgroundTrack)
        engine.block.setAlwaysOnBottom(backgroundTrack, enabled = true)
        engine.block.setPageDurationSource(page = page, block = backgroundTrack)

        val clip = engine.block.create(DesignBlockType.Graphic)
        engine.block.setShape(clip, shape = engine.block.createShape(ShapeType.Rect))
        engine.block.setWidth(clip, value = 1920F)
        engine.block.setHeight(clip, value = 1080F)
        val fill = engine.block.createFill(FillType.Video)
        engine.block.setUri(block = fill, property = "fill/video/fileURI", value = videoUri)
        engine.block.setFill(block = clip, fill = fill)
        engine.block.forceLoadAVResource(block = fill)
        engine.block.setDuration(clip, duration = duration)
        engine.block.appendChild(parent = backgroundTrack, child = clip)

        val text = engine.block.create(DesignBlockType.Text)
        engine.block.replaceText(text, text = title)
        engine.block.setTextFontSize(text, fontSize = 120F)
        engine.block.setWidthMode(text, mode = SizeMode.AUTO)
        engine.block.setHeightMode(text, mode = SizeMode.AUTO)
        engine.block.setPositionX(text, value = 160F)
        engine.block.setPositionY(text, value = 120F)
        engine.block.setDuration(text, duration = duration)
        engine.block.appendChild(parent = page, child = text)

        return engine.scene.saveToString(scene = scene)
    }

    val intro = buildScene(waveUri, duration = 3.0, title = "Intro")
    val outro = buildScene(waveUri, duration = 3.0, title = "Outro")
    val titleCard = buildScene(titleUri, duration = 2.0, title = "Chapter 2")

    // The main scene stays loaded, and the other scenes merge into it.
    buildScene(mainUri, duration = 8.0, title = "Main")
    val page = requireNotNull(engine.scene.getCurrentPage())
    // highlight-android-build-scenes

    // highlight-android-merge-intro
    // Time 0 puts the intro first. The main clip moves 3 seconds later.
    val introBlocks = engine.scene.mergeScene(scene = intro, time = 0.0)
    // highlight-android-merge-intro

    // highlight-android-merge-outro
    // Without a time, the outro goes after the end.
    engine.scene.mergeScene(scene = outro)
    // highlight-android-merge-outro

    // highlight-android-merge-at-time
    // At 7 seconds, the main clip splits and the title card plays between its parts.
    val titleBlocks = engine.scene.mergeScene(scene = titleCard, time = 7.0)
    // highlight-android-merge-at-time

    // highlight-android-read-result
    Log.i(TAG, "Intro blocks: $introBlocks, title blocks: $titleBlocks")
    // 3 s intro + 8 s main + 2 s title card + 3 s outro
    val pageDuration = engine.block.getDuration(page)
    Log.i(TAG, "Page duration: $pageDuration")
    // highlight-android-read-result

    // highlight-android-merge-error
    // A time after the end of the page fails, and the scene stays unchanged.
    var mergeErrorThrown = false
    try {
        engine.scene.mergeScene(scene = outro, time = 1000.0)
    } catch (error: Exception) {
        mergeErrorThrown = true
        Log.i(TAG, "Merge failed: ${error.message}")
    }
    // highlight-android-merge-error

    engine.block.setPlaybackTime(page, time = 1.0)

    return MergeScenes(
        introBlocks = introBlocks,
        titleBlocks = titleBlocks,
        pageDuration = pageDuration,
        mergeErrorThrown = mergeErrorThrown,
        pageDurationAfterError = engine.block.getDuration(page),
    )
}
