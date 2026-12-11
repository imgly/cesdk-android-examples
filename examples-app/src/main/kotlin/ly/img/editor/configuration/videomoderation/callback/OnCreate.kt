@file:OptIn(UnstableEditorApi::class)
@file:Suppress("UnusedReceiverParameter")

package ly.img.editor.configuration.videomoderation.callback

import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ly.img.editor.configuration.videomoderation.VideoModerationConfigurationBuilder
import ly.img.editor.core.UnstableEditorApi
import ly.img.editor.core.library.data.AssetSourceType
import ly.img.editor.core.library.data.SystemGalleryAssetSource
import ly.img.editor.core.library.data.SystemGalleryPermission
import ly.img.engine.Color
import ly.img.engine.EngineException

/**
 * The callback that is invoked when the editor is created.
 */
suspend fun VideoModerationConfigurationBuilder.onCreate(
    preCreateScene: suspend VideoModerationConfigurationBuilder.() -> Unit = {
        onPreCreateScene()
    },
    createScene: suspend VideoModerationConfigurationBuilder.() -> Unit = {
        onCreateScene()
    },
    loadAssetSources: suspend VideoModerationConfigurationBuilder.() -> Unit = {
        onLoadAssetSources()
    },
    postCreateScene: suspend VideoModerationConfigurationBuilder.() -> Unit = {
        onPostCreateScene()
    },
    finally: suspend VideoModerationConfigurationBuilder.() -> Unit = {
        onCreateFinally()
    },
) {
    try {
        preCreateScene()
        createScene()
        loadAssetSources()
        postCreateScene()
    } finally {
        finally()
    }
}

/**
 * The callback that is invoked before the scene is created.
 */
fun VideoModerationConfigurationBuilder.onPreCreateScene() {
    showLoading = true
    val engine = editorContext.engine
    engine.editor.setSettingBoolean(keypath = "clip/defaultTransitionOverlapEnabled", value = false)
    engine.editor.setSettingEnum(keypath = "touch/pinchAction", value = "Scale")
    engine.editor.setSettingBoolean(
        keypath = "controlGizmo/showRotateHandles",
        value = false,
    )
    engine.editor.setSettingBoolean(
        keypath = "controlGizmo/showScaleHandles",
        value = false,
    )
    engine.editor.setSettingBoolean(keypath = "controlGizmo/showMoveHandles", value = false)
    engine.editor.setSettingBoolean(keypath = "touch/singlePointPanning", value = false)
    engine.editor.setSettingColor(
        keypath = "page/innerBorderColor",
        value = Color.fromRGBA(0.67f, 0.67f, 0.67f, 0.5f),
    )
    // Press and hold an image, then drag it onto another image to exchange the two.
    engine.editor.setSettingBoolean(keypath = "dragToSwapFills/enabled", value = true)
}

/**
 * The callback that is responsible for creating the scene.
 */
// highlight-starter-kit-on-create-scene
suspend fun VideoModerationConfigurationBuilder.onCreateScene() {
    getOrLoadScene(sceneUri = "file:///android_asset/scene/video-moderation.scene".toUri())
}
// highlight-starter-kit-on-create-scene

/**
 * The callback that loads all the required assets sources.
 */
// highlight-starter-kit-on-load-asset-sources
suspend fun VideoModerationConfigurationBuilder.onLoadAssetSources() {
    // Load asset sources in parallel from content.json files
    coroutineScope {
        val baseUri = editorContext.baseUri
        val sourceIds = listOf(
            "ly.img.sticker",
            "ly.img.vector.shape",
            "ly.img.filter",
            "ly.img.color.palette",
            "ly.img.effect",
            "ly.img.blur",
            "ly.img.typeface",
            "ly.img.crop.presets",
            "ly.img.page.presets",
            "ly.img.text",
            "ly.img.text.styles",
            "ly.img.text.designs",
            "ly.img.text.curves",
            "ly.img.text.components",
            "ly.img.caption.presets",
            "ly.img.image",
            "ly.img.audio",
            "ly.img.video",
            "ly.img.transitions",
        )
        sourceIds.forEach { id ->
            launch {
                // A base URI from an older release can lack a source, so the kit opens without that library.
                try {
                    editorContext.engine.asset.addLocalSourceFromJSON(
                        contentUri = "$baseUri/$id/content.json".toUri(),
                    )
                } catch (error: EngineException) {
                    Log.w("StarterKit", "The asset source $id did not load.", error)
                }
            }
        }
    }

    // Load local asset sources
    editorContext.engine.asset.addLocalSource(
        sourceId = "ly.img.image.upload",
        supportedMimeTypes = listOf(
            "image/jpeg",
            "image/png",
            "image/heic",
            "image/heif",
            "image/svg+xml",
            "image/gif",
            "image/apng",
            "image/bmp",
        ),
    )

    editorContext.engine.asset.addLocalSource(
        sourceId = "ly.img.audio.upload",
        supportedMimeTypes = listOf(
            "audio/x-m4a",
            "audio/mp3",
            "audio/mpeg",
        ),
    )
    editorContext.engine.asset.addLocalSource(
        sourceId = "ly.img.video.upload",
        supportedMimeTypes = listOf(
            "video/mp4",
        ),
    )

    // Register gallery asset sources
    listOf(
        AssetSourceType.GalleryAllVisuals,
        AssetSourceType.GalleryImage,
        AssetSourceType.GalleryVideo,
    ).forEach { type ->
        editorContext.engine.asset.addSource(
            source = SystemGalleryAssetSource(
                context = editorContext.engine.applicationContext,
                type = type,
            ),
        )
    }
    SystemGalleryPermission.setMode(systemGalleryConfiguration)
}
// highlight-starter-kit-on-load-asset-sources

/**
 * The callback that is invoked right after [onCreateScene], after the scene is created.
 */
fun VideoModerationConfigurationBuilder.onPostCreateScene() {
    // Do nothing
}

/**
 * The callback that is invoked as the last step of [onCreate].
 * It always runs, no matter success or failure on previous steps.
 */
fun VideoModerationConfigurationBuilder.onCreateFinally() {
    showLoading = false
}
