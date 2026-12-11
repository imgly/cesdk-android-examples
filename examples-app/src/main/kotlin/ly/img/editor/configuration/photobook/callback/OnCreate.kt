package ly.img.editor.configuration.photobook.callback

import android.net.Uri
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.model.Photo
import ly.img.editor.configuration.photobook.model.PhotoPlacement
import ly.img.editor.configuration.photobook.photo.editingCopiesFolder
import ly.img.editor.configuration.photobook.photo.editingCopyFile
import ly.img.editor.configuration.photobook.photo.makeEditingCopy
import ly.img.editor.configuration.photobook.scene.BookPhotosSource
import ly.img.editor.configuration.photobook.scene.autoFillCaptions
import ly.img.editor.configuration.photobook.scene.autoFillPhotos
import ly.img.editor.configuration.photobook.scene.loadLayouts
import ly.img.editor.configuration.photobook.scene.prepareStyleScene
import ly.img.editor.core.library.data.AssetSourceType
import ly.img.editor.core.library.data.SystemGalleryAssetSource
import ly.img.editor.core.library.data.SystemGalleryPermission
import ly.img.engine.EngineErrorCode
import ly.img.engine.EngineException

/**
 * Loads the asset sources and the layouts, then loads the style scene of the book and fills it with the
 * picked photos. After Android discards the activity, the engine restores the book with every edit, so the book
 * keeps it and its editing copies.
 */
suspend fun PhotobookConfiguration.onCreate() {
    val engine = editorContext.engine
    // The kit's "Creating" screen shows instead of the editor's spinner.
    showLoading = false
    // Press and hold a photo, then drag it onto another photo to swap the two.
    engine.editor.setSettingBoolean(keypath = "dragToSwapFills/enabled", value = true)

    val restored = engine.scene.get() != null
    loadAssetSources()
    // The book holds the editing copies, which keep the size of their original for the low resolution check.
    val photos = if (restored) withExistingEditingCopies(session.photos) else withEditingCopies(session.photos)
    photos.forEach { photoSizes[it.uri.toString()] = it.width to it.height }
    bookPhotos.add(photos.map { it.uri })
    if (restored) return

    // highlight-starter-kit-on-create-scene
    engine.scene.loadArchive(content.styleScene(book.format, book.style))
    engine.prepareStyleScene(book.format)
    if (session.placement == PhotoPlacement.AutoFill) {
        engine.autoFillPhotos(photos)
        if (session.useExamples) engine.autoFillCaptions(book.style.exampleCaptions)
    }
    // highlight-starter-kit-on-create-scene
    // Start the history here, so undo cannot take the book apart.
    val setupHistory = engine.editor.getActiveHistory()
    engine.editor.setActiveHistory(engine.editor.createHistory())
    engine.editor.destroyHistory(setupHistory)
    engine.editor.addUndoStep()
}

/**
 * Replaces each large photo by an editing copy and notes its original in [PhotobookConfiguration.originals].
 * The copies of the previous book are deleted first, and the copies of this book wait for the delete, so
 * the delete cannot remove them. A few photos decode at a time, so the decoded camera photos fit in memory.
 */
private suspend fun PhotobookConfiguration.withEditingCopies(photos: List<Photo>): List<Photo> {
    val folder = editingCopiesFolder(editorContext.activity)
    withContext(Dispatchers.IO) {
        folder.deleteRecursively()
        folder.mkdirs()
    }
    val decoding = Semaphore(permits = 4)
    return coroutineScope {
        photos.map { photo ->
            async {
                val copy = decoding.withPermit { makeEditingCopy(editorContext.activity, photo, folder) } ?: return@async photo
                originals[copy.toString()] = photo.uri.toString()
                photo.copy(uri = copy)
            }
        }.awaitAll()
    }
}

/** Like [withEditingCopies], for a restored book: its pages show the copies that are already in the folder. */
private suspend fun PhotobookConfiguration.withExistingEditingCopies(photos: List<Photo>): List<Photo> {
    val folder = editingCopiesFolder(editorContext.activity)
    return withContext(Dispatchers.IO) {
        photos.map { photo ->
            val copy = editingCopyFile(folder, photo).takeIf { it.exists() } ?: return@map photo
            originals[Uri.fromFile(copy).toString()] = photo.uri.toString()
            photo.copy(uri = Uri.fromFile(copy))
        }
    }
}

private suspend fun PhotobookConfiguration.loadAssetSources() {
    val engine = editorContext.engine
    // highlight-starter-kit-on-load-asset-sources
    coroutineScope {
        val baseUri = editorContext.baseUri
        listOf(
            "ly.img.filter",
            "ly.img.effect",
            "ly.img.blur",
            "ly.img.typeface",
            "ly.img.crop.presets",
            "ly.img.text.styles",
            "ly.img.text.designs",
        ).forEach { id ->
            launch {
                try {
                    engine.asset.addLocalSourceFromJSON(contentUri = "$baseUri/$id/content.json".toUri())
                } catch (error: EngineException) {
                    if (id != "ly.img.text.designs" || error.code != EngineErrorCode.FETCH_JSON_FETCH_FAILED) throw error
                }
            }
        }
        launch { engine.loadLayouts(content, book.format) }
    }
    // highlight-starter-kit-on-load-asset-sources

    if (BookPhotosSource.SOURCE_ID in engine.asset.findAllSources()) {
        engine.asset.removeSource(BookPhotosSource.SOURCE_ID)
    }
    bookPhotos = BookPhotosSource()
    engine.asset.addSource(bookPhotos)

    // The photo roll: the device gallery, through the system photo picker or the media permission.
    listOf(AssetSourceType.GalleryAllVisuals, AssetSourceType.GalleryImage).forEach { type ->
        if (type.sourceId !in engine.asset.findAllSources()) {
            engine.asset.addSource(SystemGalleryAssetSource(context = engine.applicationContext, type = type))
        }
    }
    SystemGalleryPermission.setMode(systemGalleryConfiguration)
}
