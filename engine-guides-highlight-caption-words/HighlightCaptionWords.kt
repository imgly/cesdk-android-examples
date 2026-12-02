import android.net.Uri
import android.util.Log
import ly.img.engine.AnimationType
import ly.img.engine.AssetDefinition
import ly.img.engine.AssetPayload
import ly.img.engine.CaptionMerge
import ly.img.engine.Color
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.Engine
import ly.img.engine.EngineException
import ly.img.engine.Font
import ly.img.engine.FontStyle
import ly.img.engine.FontWeight
import ly.img.engine.MimeType
import ly.img.engine.PositionMode
import ly.img.engine.SizeMode
import ly.img.engine.TextTiming
import ly.img.engine.Typeface
import java.io.File
import java.nio.ByteBuffer

private const val TAG = "HighlightCaptionWords"
private const val HIGHLIGHTS_SOURCE_ID = "my.caption.highlights"

data class HighlightCaptionWords(
    val importedTimings: List<TextTiming>,
    val transcriptTimings: List<TextTiming>,
    val presetSelectors: List<List<String>>,
    val popWritingStyle: String,
    val popFollowsTextTimings: Boolean,
    val boxPresetRegistered: Boolean,
    val frames: List<ByteBuffer>,
    val correctedText: String,
    val correctedTiming: TextTiming,
    val errorCode: String?,
    val timingsAfterError: List<TextTiming>,
    val noPreviousErrorCode: String?,
    val firstPartDuration: Double,
    val secondPartText: String,
    val merge: CaptionMerge,
    val transcriptCaption: DesignBlock,
    val lastPartText: String,
    val lastPartOffset: Double,
    val lastPartTimings: List<TextTiming>,
)

// highlight-android-create-highlight
// Creates an animator that styles the words in one timing state, and attaches it to the caption
private fun addHighlight(
    engine: Engine,
    caption: DesignBlock,
    state: String,
    look: (animator: DesignBlock) -> Unit,
) {
    val animator = engine.block.createTextAnimator()
    engine.block.setEnum(block = animator, property = "text_animator/selectorTiming", value = state)
    // Engines before 1.87 read only the range, and a range after the text keeps them from highlighting all of it
    engine.block.setFloat(block = animator, property = "text_animator/selectorStart", value = 2F)
    engine.block.setFloat(block = animator, property = "text_animator/selectorEnd", value = 2F)
    look(animator)
    engine.block.appendTextAnimator(block = caption, animatorBlock = animator)
}
// highlight-android-create-highlight

/**
 * Highlights caption words as they are spoken.
 */
suspend fun highlightCaptionWords(engine: Engine): HighlightCaptionWords {
    // highlight-android-setup
    // A 15 second page with an empty caption track
    val scene = engine.scene.create()
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.setWidth(block = page, value = 1920F)
    engine.block.setHeight(block = page, value = 1080F)
    engine.block.appendChild(parent = scene, child = page)
    engine.block.setDuration(block = page, duration = 15.0)

    val captionTrack = engine.block.create(DesignBlockType.CaptionTrack)
    engine.block.appendChild(parent = page, child = captionTrack)
    // highlight-android-setup

    // highlight-android-import-webvtt
    // An inline timestamp before each word gives the word its time
    val webVtt = """
        WEBVTT

        00:00:00.000 --> 00:00:03.000
        Every <00:00:00.500>word <00:00:01.000>lights <00:00:01.600>up

        00:00:03.000 --> 00:00:06.000
        Spoken <00:00:03.600>words <00:00:04.300>fill <00:00:05.000>in

        00:00:06.000 --> 00:00:09.000
        The <00:00:06.400>spoken <00:00:07.000>word <00:00:07.600>grows

        00:00:09.000 --> 00:00:12.000
        Words <00:00:09.500>appear <00:00:10.200>as <00:00:10.600>spoken
    """.trimIndent()
    val webVttFile = File.createTempFile("word-times", ".vtt").apply { writeText(webVtt) }

    val importedCaptions = engine.block.createCaptionsFromURI(uri = Uri.fromFile(webVttFile).toString())
    importedCaptions.forEach { caption -> engine.block.appendChild(parent = captionTrack, child = caption) }

    // The word times count from the start of each caption
    val spokenText = engine.block.getString(block = importedCaptions[1], property = "caption/text")
    val importedTimings = engine.block.getTextTimings(block = importedCaptions[1])
    importedTimings.forEach { (from, to, start) -> Log.i(TAG, "${spokenText.substring(from, to)} $start") }
    // Spoken 0.0, words 0.6, fill 1.3, in 2.0
    // highlight-android-import-webvtt
    webVttFile.delete()

    // highlight-android-transcript
    // A transcript gives each word its time in the media
    val transcript = listOf("The" to 12.0, "spotlight" to 12.25, "follows" to 13.0, "the" to 13.5, "speach" to 13.75)

    val transcriptCaption = engine.block.create(DesignBlockType.Caption)
    engine.block.setTimeOffset(block = transcriptCaption, offset = 12.0)
    engine.block.setDuration(block = transcriptCaption, duration = 3.0)
    val text = transcript.joinToString(separator = " ") { (word, _) -> word }
    engine.block.setString(block = transcriptCaption, property = "caption/text", value = text)

    // One range per word, with its start counted from the caption's start
    val offset = engine.block.getTimeOffset(block = transcriptCaption)
    val timings = mutableListOf<TextTiming>()
    var wordStart = 0
    for ((word, time) in transcript) {
        timings += TextTiming(from = wordStart, to = wordStart + word.length, start = time - offset)
        wordStart += word.length + 1 // the space after the word
    }
    engine.block.setTextTimings(block = transcriptCaption, timings = timings)
    engine.block.appendChild(parent = captionTrack, child = transcriptCaption)
    // highlight-android-transcript
    val transcriptTimings = engine.block.getTextTimings(block = transcriptCaption)

    // Captions share their place and look, so set them on one caption
    val captions = importedCaptions + transcriptCaption
    val firstCaption = captions.first()
    engine.block.setPositionXMode(block = firstCaption, mode = PositionMode.PERCENT)
    engine.block.setPositionYMode(block = firstCaption, mode = PositionMode.PERCENT)
    engine.block.setWidthMode(block = firstCaption, mode = SizeMode.PERCENT)
    engine.block.setHeightMode(block = firstCaption, mode = SizeMode.PERCENT)
    engine.block.setPositionX(block = firstCaption, value = 0.05F)
    engine.block.setPositionY(block = firstCaption, value = 0.7F)
    engine.block.setWidth(block = firstCaption, value = 0.9F)
    engine.block.setHeight(block = firstCaption, value = 0.2F)
    engine.block.setFloat(block = firstCaption, property = "caption/fontSize", value = 20F)
    engine.block.setColor(block = firstCaption, property = "fill/solid/color", value = Color.fromRGBA(r = 1F, g = 1F, b = 1F, a = 1F))
    engine.block.setBoolean(block = firstCaption, property = "backgroundColor/enabled", value = true)
    engine.block.setColor(
        block = firstCaption,
        property = "backgroundColor/color",
        value = Color.fromRGBA(r = 0F, g = 0F, b = 0F, a = 0.7F),
    )

    // highlight-android-karaoke
    // Karaoke: the spoken word and the words before it turn yellow, on every caption of the track
    val yellow = Color.fromRGBA(r = 1F, g = 0.83F, b = 0F, a = 1F)
    for (caption in captions) {
        for (state in listOf("Past", "Current")) {
            addHighlight(engine = engine, caption = caption, state = state) { animator ->
                engine.block.setBoolean(block = animator, property = "text_animator/fillColorEnabled", value = true)
                engine.block.setColor(block = animator, property = "text_animator/fillColor", value = yellow)
            }
        }
    }
    val presetSelectors = captions.map { caption ->
        engine.block.getTextAnimators(block = caption).map { animator ->
            engine.block.getEnum(block = animator, property = "text_animator/selectorTiming")
        }
    }
    Log.i(TAG, "$presetSelectors") // [Past, Current] for each caption
    // highlight-android-karaoke

    // highlight-android-pop
    // Pop: each word of the third caption pops in when it is spoken
    val popCaption = captions[2]
    val pop = engine.block.createAnimation(type = AnimationType.Pop)
    engine.block.setInAnimation(block = popCaption, animation = pop)
    engine.block.setDuration(block = pop, duration = 0.2)
    engine.block.setEnum(block = pop, property = "textAnimationWritingStyle", value = "Word")
    engine.block.setFloat(block = pop, property = "textAnimationOverlap", value = 0.35F)
    // True by default: each word starts at its word time. False spreads the words evenly over the duration.
    engine.block.setBoolean(block = pop, property = "textAnimationFollowTextTimings", value = true)
    // highlight-android-pop
    val popWritingStyle = engine.block.getEnum(block = pop, property = "textAnimationWritingStyle")
    val popFollowsTextTimings = engine.block.getBoolean(block = pop, property = "textAnimationFollowTextTimings")

    // highlight-android-box
    // Box: a yellow box behind the spoken word, with dark text on it
    val dark = Color.fromRGBA(r = 0.1F, g = 0.1F, b = 0.1F, a = 1F)
    addHighlight(engine = engine, caption = transcriptCaption, state = "Current") { animator ->
        engine.block.setBoolean(block = animator, property = "text_animator/backgroundColorEnabled", value = true)
        engine.block.setColor(block = animator, property = "text_animator/backgroundColor", value = yellow)
        engine.block.setBoolean(block = animator, property = "text_animator/fillColorEnabled", value = true)
        engine.block.setColor(block = animator, property = "text_animator/fillColor", value = dark)
    }
    // The box takes the background padding and corner radius of the caption
    for (side in listOf("left", "right")) {
        engine.block.setFloat(block = transcriptCaption, property = "caption/backgroundPadding/$side", value = 6F)
    }
    engine.block.setFloat(block = transcriptCaption, property = "caption/backgroundCornerRadius", value = 6F)
    // highlight-android-box

    // highlight-android-style-preset
    // The box highlight as a style preset for the whole track.
    // "merge" only adds the highlight, and keeps the rest of the captions' look.
    val boxPreset = """
        {
          "blockType": "//ly.img.ubq/caption",
          "mode": "merge",
          "textAnimators": [
            {
              "properties": {
                "text_animator/selectorTiming": "Current",
                "text_animator/backgroundColorEnabled": true,
                "text_animator/backgroundColor": { "r": 1, "g": 0.83, "b": 0, "a": 1 },
                "text_animator/fillColorEnabled": true,
                "text_animator/fillColor": { "r": 0.1, "g": 0.1, "b": 0.1, "a": 1 },
                "text_animator/selectorStart": 2,
                "text_animator/selectorEnd": 2
              }
            }
          ]
        }
    """.trimIndent()
    // highlight-android-style-preset

    // highlight-android-register-preset
    // Keep the box preset in an asset source of your own, and apply it from your UI
    engine.asset.addLocalSource(sourceId = HIGHLIGHTS_SOURCE_ID, supportedMimeTypes = emptyList())
    engine.asset.addAsset(
        sourceId = HIGHLIGHTS_SOURCE_ID,
        asset = AssetDefinition(
            id = "box-highlight",
            label = mapOf("en" to "Box Highlight"),
            groups = listOf("caption"),
            payload = AssetPayload(stylePreset = boxPreset),
        ),
    )
    // highlight-android-register-preset
    val boxPresetRegistered = engine.asset.fetchAsset(sourceId = HIGHLIGHTS_SOURCE_ID, assetId = "box-highlight") != null

    // highlight-android-export-frames
    // Export a frame of the karaoke highlight and one of the box
    val frames = listOf(4.5, 13.2).map { time ->
        engine.block.setPlaybackTime(block = page, time = time)
        engine.block.export(block = page, mimeType = MimeType.PNG)
    }
    // highlight-android-export-frames

    // highlight-android-replace-word
    // A word replaced by one other word keeps its time
    val misspelled = engine.block.getString(block = transcriptCaption, property = "caption/text").indexOf("speach")
    engine.block.replaceText(block = transcriptCaption, text = "speech", from = misspelled, to = misspelled + "speach".length)
    val correctedTiming = engine.block.getTextTimings(block = transcriptCaption)[4]
    Log.i(TAG, "$correctedTiming") // TextTiming(from=26, to=32, start=1.75)
    // highlight-android-replace-word
    val correctedText = engine.block.getString(block = transcriptCaption, property = "caption/text")

    // highlight-android-retime-rewrite
    // A corrected transcript rewrites the whole text of the second caption
    val correctedWords = listOf("Spoken" to 0.0, "words" to 0.6, "light" to 1.3, "up" to 1.7, "the" to 2.1, "screen" to 2.4)
    val rewritten = importedCaptions[1]
    val rewrittenText = correctedWords.joinToString(separator = " ") { (word, _) -> word }
    engine.block.setString(block = rewritten, property = "caption/text", value = rewrittenText)

    // The engine does not time new words, so set the times of all words again
    val correctedTimings = mutableListOf<TextTiming>()
    var correctedStart = 0
    for ((word, start) in correctedWords) {
        correctedTimings += TextTiming(from = correctedStart, to = correctedStart + word.length, start = start)
        correctedStart += word.length + 1 // the space after the word
    }
    engine.block.setTextTimings(block = rewritten, timings = correctedTimings)
    Log.i(TAG, "${engine.block.getTextTimings(block = rewritten).size}") // 6
    // highlight-android-retime-rewrite

    // highlight-android-handle-errors
    val errorCode = try {
        // "The spotlight" and "spotlight follows" share "spotlight"
        engine.block.setTextTimings(
            block = transcriptCaption,
            timings = listOf(
                TextTiming(from = 0, to = 13, start = 0.0),
                TextTiming(from = 4, to = 21, start = 0.25),
            ),
        )
        null
    } catch (error: EngineException) {
        error.code // BLOCK.TEXT_TIMINGS_OVERLAP
    }
    Log.i(TAG, "$errorCode")

    // A rejected call keeps the word times
    val timingsAfterError = engine.block.getTextTimings(block = transcriptCaption)
    Log.i(TAG, "${timingsAfterError.size}") // 5

    val noPreviousErrorCode = try {
        // The first caption of the track has no caption before it
        engine.block.mergeCaptionWithPrevious(block = firstCaption)
        null
    } catch (error: EngineException) {
        error.code // BLOCK.CAPTION_NO_PREVIOUS
    }
    Log.i(TAG, "$noPreviousErrorCode")
    // highlight-android-handle-errors

    // highlight-android-split-caption
    // Split the text before "follows": the first part ends when "follows" starts
    val second = engine.block.splitCaption(
        block = transcriptCaption,
        textIndex = engine.block.getString(block = transcriptCaption, property = "caption/text").indexOf("follows"),
    )
    val firstPartDuration = engine.block.getDuration(block = transcriptCaption)
    val secondPartText = engine.block.getString(block = second, property = "caption/text")
    Log.i(TAG, "$firstPartDuration $secondPartText") // 1.0 follows the speech
    // highlight-android-split-caption

    // highlight-android-merge-caption
    // Merge the second part back, with one space between the texts
    val merge = engine.block.mergeCaptionWithPrevious(block = second)
    Log.i(TAG, "${merge.caption == transcriptCaption} ${merge.textIndex}") // true 15
    // highlight-android-merge-caption

    // highlight-android-split-at-time
    // Split at 1.6 s: the text is cut before "speech", the first word that starts later
    val last = engine.block.splitCaptionAtTime(block = transcriptCaption, atTime = 1.6)
    val lastPartText = engine.block.getString(block = last, property = "caption/text")
    Log.i(TAG, lastPartText) // speech
    // highlight-android-split-at-time

    // highlight-android-caption-start
    // Trim the start of the last part and keep its end and the time of its word
    engine.block.setCaptionStart(block = last, timeOffset = 13.7)
    val lastPartOffset = engine.block.getTimeOffset(block = last)
    val lastPartTimings = engine.block.getTextTimings(block = last)
    Log.i(TAG, "$lastPartOffset ${lastPartTimings[0].start}") // 13.7, about 0.05
    // highlight-android-caption-start

    // highlight-android-style-words
    // Make "lights" in the first caption bigger, orange and bold
    val keyword = "lights"
    val keywordFrom = engine.block.getString(block = firstCaption, property = "caption/text").indexOf(keyword)
    val keywordTo = keywordFrom + keyword.length
    engine.block.setTextFontSize(block = firstCaption, fontSize = 28F, from = keywordFrom, to = keywordTo)
    engine.block.setTextColor(
        block = firstCaption,
        color = Color.fromRGBA(r = 1F, g = 0.45F, b = 0F, a = 1F),
        from = keywordFrom,
        to = keywordTo,
    )
    val robotoBold = Typeface(
        name = "Roboto",
        fonts = listOf(
            Font(
                uri = Uri.parse("https://cdn.img.ly/assets/v2/ly.img.typeface/fonts/Roboto/Roboto-Bold.ttf"),
                subFamily = "Bold",
                weight = FontWeight.BOLD,
                style = FontStyle.NORMAL,
            ),
        ),
    )
    engine.block.setTypeface(block = firstCaption, typeface = robotoBold, from = keywordFrom, to = keywordTo)

    // An outline is a stroke, and it applies to every caption of the track
    engine.block.setStrokeEnabled(block = firstCaption, enabled = true)
    engine.block.setStrokeWidth(block = firstCaption, width = 2F)
    engine.block.setStrokeColor(block = firstCaption, color = Color.fromRGBA(r = 0F, g = 0F, b = 0F, a = 1F))
    // highlight-android-style-words

    return HighlightCaptionWords(
        importedTimings = importedTimings,
        transcriptTimings = transcriptTimings,
        presetSelectors = presetSelectors,
        popWritingStyle = popWritingStyle,
        popFollowsTextTimings = popFollowsTextTimings,
        boxPresetRegistered = boxPresetRegistered,
        frames = frames,
        correctedText = correctedText,
        correctedTiming = correctedTiming,
        errorCode = errorCode,
        timingsAfterError = timingsAfterError,
        noPreviousErrorCode = noPreviousErrorCode,
        firstPartDuration = firstPartDuration,
        secondPartText = secondPartText,
        merge = merge,
        transcriptCaption = transcriptCaption,
        lastPartText = lastPartText,
        lastPartOffset = lastPartOffset,
        lastPartTimings = lastPartTimings,
    )
}
