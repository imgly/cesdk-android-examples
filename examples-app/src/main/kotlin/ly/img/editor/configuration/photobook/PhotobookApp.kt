package ly.img.editor.configuration.photobook

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import ly.img.editor.configuration.photobook.content.ImglyPhotobookContent
import ly.img.editor.configuration.photobook.content.PhotobookContent
import ly.img.editor.configuration.photobook.screen.CreateBookScreen
import ly.img.editor.configuration.photobook.screen.CreatingScreen

/**
 * The complete photobook experience: "Create new Book", the editor with its pages overview, the book
 * preview and the PDF export. Books are not saved; the exported PDF is the result.
 *
 * This is the single entry point for every host: the standalone app and the showcases app.
 *
 * @param license CE.SDK license key, or null for evaluation mode (adds a watermark).
 * @param onExit invoked by back on "Create new Book", for example to finish the activity.
 * @param content where the style scenes, the layouts and the example photos load from.
 */
@Composable
fun PhotobookApp(
    license: String?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    content: PhotobookContent = ImglyPhotobookContent,
) {
    val viewModel: PhotobookViewModel = viewModel()
    val screen by viewModel.screen.collectAsState()

    when (val current = screen) {
        PhotobookScreen.CreateBook -> {
            BackHandler(onBack = onExit)
            val draft by viewModel.draft.collectAsState()
            CreateBookScreen(
                draft = draft,
                onDraftChange = { updated -> viewModel.updateDraft { updated } },
                onPhotosPicked = viewModel::createBook,
                onUseExamples = { viewModel.createExampleBook(content.examplePhotos()) },
                onBack = onExit,
            )
        }
        is PhotobookScreen.Creating -> {
            // Reading the photos takes a moment only, so back waits for the editor.
            BackHandler {}
            val draft by viewModel.draft.collectAsState()
            CreatingScreen(style = draft.style, progress = current.progress)
        }
        is PhotobookScreen.Editor -> {
            PhotobookEditor(
                license = license,
                session = current.session,
                content = content,
                viewModel = viewModel,
                modifier = modifier,
            )
        }
    }
}
