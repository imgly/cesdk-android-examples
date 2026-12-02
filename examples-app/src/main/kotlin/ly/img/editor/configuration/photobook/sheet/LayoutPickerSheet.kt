package ly.img.editor.configuration.photobook.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ly.img.editor.configuration.photobook.scene.PageLayout
import ly.img.editor.configuration.photobook.widget.RemoteImage
import ly.img.editor.core.ui.SheetHeader

/**
 * "Select Layout": the layouts grouped by their number of photos. A tap applies a layout and keeps the sheet
 * open, so several layouts can be tried; each one is a separate undo step.
 *
 * @param loadLayouts returns the layouts by group.
 * @param onApply applies a layout to the page, and then invokes its second parameter with whether that worked.
 * @param onClose closes the sheet.
 */
@Composable
fun LayoutPickerSheet(
    loadLayouts: suspend () -> Map<String, List<PageLayout>>,
    onApply: (PageLayout, (Boolean) -> Unit) -> Unit,
    onClose: () -> Unit,
) {
    var selected by remember { mutableStateOf<PageLayout?>(null) }
    var applied by remember { mutableStateOf<PageLayout?>(null) }
    val layouts by produceState<Map<String, List<PageLayout>>?>(initialValue = null) { value = loadLayouts() }
    Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        SheetHeader(title = "Select Layout", onClose = onClose)
        val groups = layouts
        if (groups == null) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp))
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                groups.forEach { (group, items) ->
                    item(key = group) {
                        Text(
                            text = group.replace("Image", "Photo"),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(items, key = { it.id }) { layout ->
                                val isSelected = layout == selected
                                RemoteImage(
                                    uri = layout.thumbnail,
                                    modifier = Modifier
                                        .size(THUMBNAIL_SIZE)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(
                                            width = if (isSelected) 2.dp else 0.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = RoundedCornerShape(6.dp),
                                        )
                                        .clickable {
                                            selected = layout
                                            onApply(layout) { done ->
                                                if (done) {
                                                    applied = layout
                                                } else if (selected == layout) {
                                                    selected = applied
                                                }
                                            }
                                        }
                                        .padding(4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val THUMBNAIL_SIZE = 96.dp
