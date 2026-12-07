import android.net.Uri
import android.util.Log
import ly.img.editor.defaultBaseUri
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.FillType
import ly.img.engine.ShapeType

private const val TAG = "ReversePlayback"

data class ReversePlayback(
    val fillSupportsReverse: Boolean,
    val blockSupportsReverse: Boolean,
    val firstClipReversed: Boolean,
    val fastClipDuration: Double,
    val firstHalfTrimOffset: Double,
    val secondHalfTrimOffset: Double,
    val secondHalfReversed: Boolean,
    val audioReversed: Boolean,
    val reversedClipsAfterLoad: Int,
)

suspend fun reversePlayback(
    engine: Engine,
    assetBaseUri: Uri = defaultBaseUri,
): ReversePlayback {
    // highlight-android-setup
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.appendChild(parent = scene, child = page)
    engine.block.setWidth(block = page, value = 1920F)
    engine.block.setHeight(block = page, value = 1080F)

    // The clips play one after another in a track.
    val track = engine.block.create(DesignBlockType.Track)
    engine.block.appendChild(parent = page, child = track)
    engine.block.fillParent(block = track)
    // highlight-android-setup

    // highlight-android-add-clip
    val videoUri = assetBaseUri.buildUpon()
        .appendPath("ly.img.video")
        .appendPath("videos")
        .appendPath("pexels-kampus-production-8154913.mp4")
        .build()

    data class TrimmedClip(
        val block: DesignBlock,
        val fill: DesignBlock,
    )

    suspend fun addTrimmedClip(
        trimOffset: Double,
        trimLength: Double,
    ): TrimmedClip {
        val block = engine.block.create(DesignBlockType.Graphic)
        engine.block.setShape(block = block, shape = engine.block.createShape(ShapeType.Rect))
        val fill = engine.block.createFill(FillType.Video)
        engine.block.setUri(block = fill, property = "fill/video/fileURI", value = videoUri)
        engine.block.setFill(block = block, fill = fill)
        engine.block.appendChild(parent = track, child = block)
        engine.block.forceLoadAVResource(block = fill)
        engine.block.setTrimOffset(block = fill, offset = trimOffset)
        engine.block.setTrimLength(block = fill, length = trimLength)
        engine.block.setDuration(block = block, duration = trimLength)
        return TrimmedClip(block = block, fill = fill)
    }
    // highlight-android-add-clip

    // highlight-android-check-support
    val firstClip = addTrimmedClip(trimOffset = 2.0, trimLength = 5.0)

    // The property lives on the video fill, not on the graphic block.
    val fillSupportsReverse = engine.block.findAllProperties(block = firstClip.fill)
        .contains("playback/reversed")
    val blockSupportsReverse = engine.block.findAllProperties(block = firstClip.block)
        .contains("playback/reversed")
    Log.i(TAG, "Video fill supports reverse: $fillSupportsReverse")
    Log.i(TAG, "Graphic block supports reverse: $blockSupportsReverse")
    // highlight-android-check-support

    // highlight-android-reverse-video
    // Play the trimmed range from its end to its start.
    engine.block.setBoolean(block = firstClip.fill, property = "playback/reversed", value = true)
    val firstClipReversed = engine.block.getBoolean(block = firstClip.fill, property = "playback/reversed")
    Log.i(TAG, "First clip reversed: $firstClipReversed")
    // highlight-android-reverse-video

    // highlight-android-reverse-with-speed
    val fastClip = addTrimmedClip(trimOffset = 2.0, trimLength = 5.0)
    engine.block.setBoolean(block = fastClip.fill, property = "playback/reversed", value = true)

    // Speed stays positive and shortens the reversed clip as it does a forward one.
    engine.block.setPlaybackSpeed(block = fastClip.fill, speed = 2.0F)
    val fastClipDuration = engine.block.getDuration(block = fastClip.block)
    Log.i(TAG, "Reversed clip at 2x, duration: $fastClipDuration")
    // highlight-android-reverse-with-speed

    // highlight-android-reverse-with-looping
    val loopingClip = addTrimmedClip(trimOffset = 1.0, trimLength = 2.0)
    engine.block.setLooping(block = loopingClip.fill, looping = true)
    engine.block.setBoolean(block = loopingClip.fill, property = "playback/reversed", value = true)

    // Three trim lengths play the reversed range three times.
    engine.block.setDuration(block = loopingClip.block, duration = 6.0)
    // highlight-android-reverse-with-looping

    // highlight-android-split-reversed
    val splitClip = addTrimmedClip(trimOffset = 0.0, trimLength = 6.0)
    engine.block.setBoolean(block = splitClip.fill, property = "playback/reversed", value = true)

    val secondHalf = engine.block.split(block = splitClip.block, atTime = 2.0)
    val secondHalfFill = requireNotNull(engine.block.getFill(block = secondHalf))

    // The first half shows the later part of the source, so its offset is larger.
    val firstHalfTrimOffset = engine.block.getTrimOffset(block = splitClip.fill)
    val secondHalfTrimOffset = engine.block.getTrimOffset(block = secondHalfFill)
    val secondHalfReversed = engine.block.getBoolean(block = secondHalfFill, property = "playback/reversed")
    Log.i(TAG, "First half trim offset: $firstHalfTrimOffset, second half trim offset: $secondHalfTrimOffset")
    Log.i(TAG, "Second half reversed: $secondHalfReversed")
    // highlight-android-split-reversed

    // Fit the page to the clips.
    val trackDuration = engine.block.getChildren(block = track).sumOf { engine.block.getDuration(block = it) }
    engine.block.setDuration(block = page, duration = trackDuration)

    // highlight-android-reverse-audio
    val audioUri = assetBaseUri.buildUpon()
        .appendPath("ly.img.audio")
        .appendPath("audios")
        .appendPath("far_from_home.m4a")
        .build()
    val audioBlock = engine.block.create(DesignBlockType.Audio)
    engine.block.appendChild(parent = page, child = audioBlock)
    engine.block.setUri(block = audioBlock, property = "audio/fileURI", value = audioUri)
    engine.block.forceLoadAVResource(block = audioBlock)

    // Trim the audio to the length of the page, then reverse it.
    val audioLength = minOf(engine.block.getAVResourceTotalDuration(block = audioBlock), trackDuration)
    engine.block.setTrimOffset(block = audioBlock, offset = 0.0)
    engine.block.setTrimLength(block = audioBlock, length = audioLength)
    engine.block.setDuration(block = audioBlock, duration = audioLength)
    engine.block.setBoolean(block = audioBlock, property = "playback/reversed", value = true)
    // highlight-android-reverse-audio
    val audioReversed = engine.block.getBoolean(block = audioBlock, property = "playback/reversed")

    // highlight-android-save-and-load
    // The saved scene keeps the direction of each clip.
    val sceneString = engine.scene.saveToString(scene = scene)
    engine.scene.load(scene = sceneString)

    val videoFills = engine.block.findByType(DesignBlockType.Graphic).mapNotNull { engine.block.getFill(block = it) }
    val audioBlocks = engine.block.findByType(DesignBlockType.Audio)
    val reversedClipsAfterLoad = (videoFills + audioBlocks).count {
        engine.block.getBoolean(block = it, property = "playback/reversed")
    }
    Log.i(TAG, "Reversed clips after loading: $reversedClipsAfterLoad")
    // highlight-android-save-and-load

    return ReversePlayback(
        fillSupportsReverse = fillSupportsReverse,
        blockSupportsReverse = blockSupportsReverse,
        firstClipReversed = firstClipReversed,
        fastClipDuration = fastClipDuration,
        firstHalfTrimOffset = firstHalfTrimOffset,
        secondHalfTrimOffset = secondHalfTrimOffset,
        secondHalfReversed = secondHalfReversed,
        audioReversed = audioReversed,
        reversedClipsAfterLoad = reversedClipsAfterLoad,
    )
}
