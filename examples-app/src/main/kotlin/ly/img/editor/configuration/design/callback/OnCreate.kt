package ly.img.editor.configuration.design.callback

import androidx.core.net.toUri
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ly.img.editor.configuration.design.DesignConfigurationBuilder
import ly.img.editor.core.library.data.AssetSourceType
import ly.img.editor.core.library.data.SystemGalleryAssetSource
import ly.img.editor.core.library.data.SystemGalleryPermission
import ly.img.engine.EngineErrorCode
import ly.img.engine.EngineException
import ly.img.engine.SceneAutoLayoutDirection

/**
 * The callback that is invoked when the editor is created.
 */
suspend fun DesignConfigurationBuilder.onCreate(
    preCreateScene: suspend DesignConfigurationBuilder.() -> Unit = {
        onPreCreateScene()
    },
    createScene: suspend DesignConfigurationBuilder.() -> Unit = {
        onCreateScene()
    },
    loadAssetSources: suspend DesignConfigurationBuilder.() -> Unit = {
        onLoadAssetSources()
    },
    postCreateScene: suspend DesignConfigurationBuilder.() -> Unit = {
        onPostCreateScene()
    },
    finally: suspend DesignConfigurationBuilder.() -> Unit = {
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
fun DesignConfigurationBuilder.onPreCreateScene() {
    editorContext.engine.editor.setSettingBoolean(keypath = "clip/defaultTransitionOverlapEnabled", value = false)
    showLoading = true
    // Enable horizontal sliding between pages
    editorContext.engine.editor.setSettingBoolean(
        keypath = "features/pageCarouselEnabled",
        value = true,
    )
    // Press and hold an image, then drag it onto another image to exchange the two.
    editorContext.engine.editor.setSettingBoolean(keypath = "dragToSwapFills/enabled", value = true)
    // Show the controls of linked text blocks on the canvas.
    editorContext.engine.editor.setSettingBoolean(keypath = "linkedText/showControls", value = true)
}

/**
 * The callback that is responsible for creating the scene.
 */
// highlight-starter-kit-on-create-scene
suspend fun DesignConfigurationBuilder.onCreateScene() {
    getOrLoadScene(sceneUri = "file:///android_asset/scene/design.scene".toUri())
}
// highlight-starter-kit-on-create-scene

/**
 * The callback that loads all the required assets sources.
 */
// highlight-starter-kit-on-load-asset-sources
suspend fun DesignConfigurationBuilder.onLoadAssetSources() {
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
            "ly.img.image",
        )
        sourceIds.forEach { id ->
            launch {
                try {
                    editorContext.engine.asset.addLocalSourceFromJSON(
                        contentUri = "$baseUri/$id/content.json".toUri(),
                    )
                } catch (error: EngineException) {
                    if (id != "ly.img.text.designs" || error.code != EngineErrorCode.FETCH_JSON_FETCH_FAILED) throw error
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
fun DesignConfigurationBuilder.onPostCreateScene() {
    val engine = editorContext.engine
    engine.scene
        .get()
        ?.takeIf { engine.scene.getAutoLayout(it) != null }
        ?.let {
            // Display all pages side by side.
            engine.scene.setAutoLayout(it, SceneAutoLayoutDirection.HORIZONTAL)
        }
}

/**
 * The callback that is invoked as the last step of [onCreate].
 * It always runs, no matter success or failure on previous steps.
 */
fun DesignConfigurationBuilder.onCreateFinally() {
    showLoading = false
}
