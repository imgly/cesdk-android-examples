package ly.img.editor.configuration.photobook

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import ly.img.editor.Editor
import ly.img.editor.configuration.photobook.content.PhotobookContent
import ly.img.editor.configuration.photobook.screen.CreatingScreen
import ly.img.editor.core.configuration.EditorConfiguration
import ly.img.editor.core.configuration.remember

/**
 * Hosts the [Editor] for [session]. While the editor builds the pages of a new book, the "Creating"
 * screen stays on top.
 *
 * @param license CE.SDK license key, or null for evaluation mode (adds a watermark).
 */
@Composable
fun PhotobookEditor(
    license: String?,
    session: EditorSession,
    content: PhotobookContent,
    viewModel: PhotobookViewModel,
    modifier: Modifier = Modifier,
) {
    val isBuildingBook by viewModel.isBuildingBook.collectAsState()
    // Typed as Function0 so that it binds to the generic remember(builder, block) overload.
    val configurationBuilder: () -> PhotobookConfiguration = {
        PhotobookConfiguration(
            session = session,
            content = content,
            onBookBuilt = viewModel::onBookBuilt,
        )
    }
    Box(modifier = modifier.fillMaxSize()) {
        Editor(
            license = license,
            configuration = { EditorConfiguration.remember(configurationBuilder) },
            onClose = { viewModel.closeEditor() },
        )
        if (isBuildingBook) {
            CreatingScreen(style = session.book.style, progress = null)
        }
    }
}
