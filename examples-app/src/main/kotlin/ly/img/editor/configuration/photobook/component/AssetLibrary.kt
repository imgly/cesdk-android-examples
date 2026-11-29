package ly.img.editor.configuration.photobook.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ly.img.editor.configuration.photobook.PhotobookConfiguration
import ly.img.editor.configuration.photobook.scene.BookPhotosSource
import ly.img.editor.core.R
import ly.img.editor.core.iconpack.IconPack
import ly.img.editor.core.iconpack.Image
import ly.img.editor.core.iconpack.ImageOutline
import ly.img.editor.core.library.AssetLibrary
import ly.img.editor.core.library.AssetType
import ly.img.editor.core.library.LibraryCategory
import ly.img.editor.core.library.LibraryContent
import ly.img.editor.core.library.data.AssetSourceType

/**
 * The photo library of "Replace" and of the dock's "Photos" button: the photos of the book first,
 * then the photo roll of the device.
 *
 * The section titles reuse the editor's string resources ("Images" and "Gallery"), because the showcases
 * app merges only the kit's Kotlin sources and assets, not its resources.
 */
@Composable
fun PhotobookConfiguration.rememberAssetLibrary(): AssetLibrary = remember {
    val bookPhotos = AssetSourceType(sourceId = BookPhotosSource.SOURCE_ID)
    val photos = LibraryCategory(
        tabTitleRes = R.string.ly_img_editor_asset_library_title_images,
        tabSelectedIcon = IconPack.Image,
        tabUnselectedIcon = IconPack.ImageOutline,
        content = LibraryContent.Sections(
            titleRes = R.string.ly_img_editor_asset_library_title_images,
            sections = listOf(
                LibraryContent.Section(
                    titleRes = R.string.ly_img_editor_asset_library_section_images,
                    sourceTypes = listOf(bookPhotos),
                    assetType = AssetType.Image,
                    count = BOOK_PHOTOS_PREVIEW_COUNT,
                ),
                LibraryContent.Section(
                    titleRes = R.string.ly_img_editor_asset_library_section_gallery,
                    sourceTypes = listOf(AssetSourceType.GalleryImage),
                    assetType = AssetType.Image,
                ),
            ),
        ),
    )
    AssetLibrary.getDefault(
        tabs = listOf(AssetLibrary.Tab.IMAGES),
        images = photos,
    )
}

private const val BOOK_PHOTOS_PREVIEW_COUNT = 20
