package ly.img.editor.configuration.photobook.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import ly.img.editor.core.iconpack.Close
import ly.img.editor.core.iconpack.IconPack
import kotlin.math.roundToInt

/** The state of a PDF export, shown by [ExportSheet]. */
sealed interface ExportState {
    /** The export runs; [progress] goes from 0 to 1. */
    data class Running(
        val progress: Float,
    ) : ExportState

    /** The export failed with [message]. */
    data class Failed(
        val message: String,
    ) : ExportState
}

/**
 * The sheet of the "Exporting…" screen: a progress ring with the percentage. The scrim takes every tap, so
 * the screen below cannot start a second export or close the preview.
 */
@Composable
fun ExportSheet(
    state: ExportState,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4F))
            .pointerInput(Unit) {},
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(16.dp).padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.Start)) {
                    Icon(IconPack.Close, contentDescription = "Close")
                }
                when (state) {
                    is ExportState.Running -> {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = 1F,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(120.dp),
                                strokeWidth = 6.dp,
                            )
                            CircularProgressIndicator(
                                progress = state.progress,
                                modifier = Modifier.size(120.dp),
                                strokeWidth = 6.dp,
                            )
                            Text("${(state.progress * 100).roundToInt()}%", style = MaterialTheme.typography.headlineSmall)
                        }
                        Text("Exporting PDF", style = MaterialTheme.typography.titleMedium)
                    }
                    is ExportState.Failed -> {
                        Text("Export failed", style = MaterialTheme.typography.titleMedium)
                        Text(state.message, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = onDismiss) { Text("Close") }
                    }
                }
            }
        }
    }
}
