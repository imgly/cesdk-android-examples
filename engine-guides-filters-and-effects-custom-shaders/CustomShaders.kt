import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.img.engine.Color
import ly.img.engine.CustomShaderChannelDefinition
import ly.img.engine.CustomShaderChannelSource
import ly.img.engine.CustomShaderInputBinding
import ly.img.engine.CustomShaderParameterDefinition
import ly.img.engine.CustomShaderParameterOption
import ly.img.engine.CustomShaderPassDefinition
import ly.img.engine.CustomShaderProgramDefinition
import ly.img.engine.DesignBlock
import ly.img.engine.DesignBlockType
import ly.img.engine.DesignUnit
import ly.img.engine.EffectType
import ly.img.engine.Engine
import ly.img.engine.ExportVideoOptions
import ly.img.engine.FillType
import ly.img.engine.MimeType
import ly.img.engine.ShapeType
import java.nio.ByteBuffer

/** Uses an existing, started engine. The caller owns its lifecycle and returned buffers. */
suspend fun customShaders(
    engine: Engine,
    imageUri: Uri,
    videoUri: Uri? = null,
    exportMovie: Boolean = false,
): CustomShaderOutputs = withContext(Dispatchers.Main.immediate) {
    val scene = engine.scene.create(designUnit = DesignUnit.PIXEL)
    engine.block.setEnum(scene, "scene/mode", "Video")
    val page = engine.block.create(DesignBlockType.Page)
    engine.block.appendChild(scene, page)
    engine.block.setWidth(page, 256F)
    engine.block.setHeight(page, 192F)
    engine.block.setDuration(page, 1.0)
    engine.block.setClipped(page, true)
    rectangle(engine, page, 0F, 0F, 128F, 192F, Color.fromRGBA(0.1F, 0.3F, 0.9F))
    rectangle(engine, page, 128F, 0F, 128F, 192F, Color.fromRGBA(1F, 0.4F, 0.1F))
    val content = rectangle(engine, page, 48F, 48F, 160F, 96F, Color.fromRGBA(1F, 1F, 1F))

    // highlight-android-group-clock
    val owner = engine.block.group(listOf(content))
    engine.block.setBoolean(owner, "group/composition", true)
    engine.block.setBoolean(owner, "group/effectsEnabled", true)
    engine.block.setTimeOffset(owner, 0.125)
    engine.block.setDuration(owner, 1.0)
    engine.block.setPlaybackSpeed(owner, 1.5F)
    // highlight-android-group-clock

    // highlight-android-input
    val media = engine.block.createFill(if (videoUri == null) FillType.Image else FillType.Video)
    engine.block.setFill(content, media)
    if (videoUri == null) {
        engine.block.setUri(media, "fill/image/imageFileURI", imageUri)
        engine.block.forceLoadResources(listOf(media))
    } else {
        engine.block.setUri(media, "fill/video/fileURI", videoUri)
        engine.block.forceLoadAVResource(media)
    }
    // highlight-android-input

    // highlight-android-register
    val programId = "guide/custom-shader"
    val definition = CustomShaderProgramDefinition(
        passes = listOf(
            CustomShaderPassDefinition(
                name = "State",
                source = FEEDBACK_SOURCE,
                channels = listOf(
                    CustomShaderChannelDefinition(CustomShaderChannelSource.INPUT, name = "media"),
                    CustomShaderChannelDefinition(CustomShaderChannelSource.PREVIOUS_PASS, name = "State"),
                ),
                width = 160,
                height = 96,
            ),
            CustomShaderPassDefinition(
                name = "Image",
                source = CLOCK_SOURCE,
                channels = listOf(
                    CustomShaderChannelDefinition(CustomShaderChannelSource.CURRENT_PASS, name = "State"),
                ),
            ),
        ),
    )
    engine.block.registerCustomShaderProgram(programId, definition)
    // highlight-android-register

    // highlight-android-attach
    val effect = engine.block.createEffect(EffectType.CustomShader)
    engine.block.setCustomShaderProgram(effect, programId)
    engine.block.setCustomShaderInputs(effect, listOf(CustomShaderInputBinding("media", media)))
    engine.block.setInt(effect, "effect/custom_shader/simulationWidth", 160)
    engine.block.setInt(effect, "effect/custom_shader/simulationHeight", 96)
    engine.block.setInt(effect, "effect/custom_shader/simulationRate", 60)
    engine.block.setInt(effect, "effect/custom_shader/simulationSeed", 42)
    engine.block.appendEffect(owner, effect)
    // highlight-android-attach

    // highlight-android-seek
    suspend fun capture(time: Double): ByteBuffer {
        engine.block.setPlaybackTime(page, time)
        return engine.block.export(page, MimeType.PNG)
    }
    val previousTime = engine.block.getPlaybackTime(page)
    val feedbackPng = try {
        val first = capture(0.75)
        capture(0.25)
        val repeated = capture(0.75)
        check(first.duplicate().equals(repeated.duplicate())) { "Repeated PNG bytes differ" }
        first
    } finally {
        engine.block.setPlaybackTime(page, previousTime)
    }
    // highlight-android-seek

    // highlight-android-export
    val movie = if (exportMovie) {
        engine.block.exportVideo(
            block = page,
            timeOffset = 0.0,
            duration = 1.0,
            mimeType = MimeType.MP4,
            progressCallback = {},
            options = ExportVideoOptions(frameRate = 30F, coverTimeOffset = 0.5),
        )
    } else {
        null
    }
    // highlight-android-export

    // highlight-android-backdrop
    engine.block.setFloat(effect, "effect/custom_shader/backdropPadding", 16F)
    engine.block.replaceCustomShaderProgram(programId, backdropDefinition())
    engine.block.setCustomShaderInputs(effect, emptyList())
    val backdropPng = capture(0.75)
    // highlight-android-backdrop
    CustomShaderOutputs(feedbackPng, backdropPng, movie)
}

// highlight-android-parameters
fun attachTint(
    engine: Engine,
    effect: DesignBlock,
) {
    val source = """
void mainImage(out vec4 color, in vec2 fragCoord) {
  vec4 image = texture(iChannel0, fragCoord / iResolution.xy);
  vec3 tinted = mode == 0 ? image.rgb * tint.rgb : mix(image.rgb, tint.rgb, 0.5);
  color = vec4(mix(image.rgb, tinted, strength), image.a);
}
    """.trimIndent()
    engine.block.registerCustomShaderProgram(
        "example/tint",
        CustomShaderProgramDefinition(
            passes = listOf(
                CustomShaderPassDefinition(
                    name = "Image",
                    source = source,
                    channels = listOf(CustomShaderChannelDefinition(source = CustomShaderChannelSource.EFFECT_INPUT)),
                ),
            ),
            parameters = listOf(
                CustomShaderParameterDefinition.FloatParameter(
                    name = "strength",
                    label = mapOf("en" to "Strength", "de" to "Stärke"),
                    defaultValue = 0.5F,
                    minimum = 0F,
                    maximum = 1F,
                ),
                CustomShaderParameterDefinition.EnumParameter(
                    name = "mode",
                    label = mapOf("en" to "Mode", "de" to "Modus"),
                    options = listOf(
                        CustomShaderParameterOption("multiply", mapOf("en" to "Multiply", "de" to "Multiplizieren")),
                        CustomShaderParameterOption("mix", mapOf("en" to "Mix", "de" to "Mischen")),
                    ),
                    defaultValue = "multiply",
                ),
                CustomShaderParameterDefinition.ColorParameter(
                    name = "tint",
                    label = mapOf("en" to "Tint", "de" to "Farbton"),
                    defaultValue = Color.fromRGBA(r = 1F, g = 0.6F, b = 0.2F),
                ),
            ),
        ),
    )
    engine.block.setCustomShaderProgram(effect, "example/tint")
    engine.block.setFloat(effect, "effect/custom_shader/parameter/float/strength", 0.8F)
    engine.block.setEnum(effect, "effect/custom_shader/parameter/enum/mode", "mix")
}
// highlight-android-parameters

private fun rectangle(
    engine: Engine,
    page: DesignBlock,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    color: ly.img.engine.RGBAColor,
): DesignBlock {
    val block = engine.block.create(DesignBlockType.Graphic)
    engine.block.setShape(block, engine.block.createShape(ShapeType.Rect))
    engine.block.setFill(block, engine.block.createFill(FillType.Color))
    engine.block.setFillSolidColor(block, color)
    engine.block.setWidth(block, width)
    engine.block.setHeight(block, height)
    engine.block.setPositionX(block, x)
    engine.block.setPositionY(block, y)
    engine.block.setDuration(block, 1.0)
    engine.block.appendChild(page, block)
    return block
}

// highlight-android-glsl
private val FEEDBACK_SOURCE = """
    void mainImage(out vec4 color, in vec2 p) {
      vec2 uv = p / iResolution.xy;
      vec4 media = texture(iChannel0, uv);
      vec4 previous = texture(iChannel1, uv);
      color = iFrame == 0 ? media : mix(previous, media, 0.1);
    }
""".trimIndent()

private val CLOCK_SOURCE = """
    void mainImage(out vec4 color, in vec2 p) {
      vec2 uv = p / iResolution.xy;
      color = texture(iChannel0, uv);
      if (uv.y < 0.08) color = vec4(vec3(uv.x < clamp(iTime, 0.0, 1.0) ? 1.0 : 0.0), 1.0);
      if (uv.y > 0.92) color = vec4(vec3(uv.x < clamp(iLocalTime, 0.0, 1.0) ? 1.0 : 0.0), 1.0);
    }
""".trimIndent()
// highlight-android-glsl

// highlight-android-backdrop-definition
private fun backdropDefinition() = CustomShaderProgramDefinition(
    passes = listOf(
        CustomShaderPassDefinition(
            name = "Horizontal",
            width = 192,
            height = 128,
            channels = listOf(CustomShaderChannelDefinition(CustomShaderChannelSource.BACKDROP)),
            source = """
                void mainImage(out vec4 color, in vec2 p) {
                  vec2 uv = p / iResolution.xy;
                  vec2 d = vec2(4.0 / iChannelResolution[0].x, 0.0);
                  color = (texture(iChannel0, uv-d) + texture(iChannel0, uv)
                         + texture(iChannel0, uv+d)) / 3.0;
                }
            """.trimIndent(),
        ),
        CustomShaderPassDefinition(
            name = "Image",
            channels = listOf(
                CustomShaderChannelDefinition(CustomShaderChannelSource.CURRENT_PASS, name = "Horizontal"),
            ),
            source = """
                void mainImage(out vec4 color, in vec2 p) {
                  vec2 ownerUV = p / iResolution.xy;
                  vec2 uv = (ownerUV - iBackdropDomain.xy) / iBackdropDomain.zw;
                  vec2 d = vec2(0.0, 4.0 / iChannelResolution[0].y);
                  color = (texture(iChannel0, uv-d) + texture(iChannel0, uv)
                         + texture(iChannel0, uv+d)) / 3.0;
                }
            """.trimIndent(),
        ),
    ),
)
// highlight-android-backdrop-definition
