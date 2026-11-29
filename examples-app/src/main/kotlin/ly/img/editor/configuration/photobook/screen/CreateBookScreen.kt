package ly.img.editor.configuration.photobook.screen

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ly.img.editor.configuration.photobook.BookDraft
import ly.img.editor.configuration.photobook.model.BookFormat
import ly.img.editor.configuration.photobook.model.BookStyle
import ly.img.editor.configuration.photobook.model.PhotoPlacement
import ly.img.editor.core.iconpack.ArrowBack
import ly.img.editor.core.iconpack.IconPack

/**
 * "Create new Book": size, style and photo placement, the choices of the web photobook starter kit, as
 * Material 3 components that follow the app theme. Each choice is a row of tiles, so the whole screen fits
 * on a phone without scrolling. "Upload Photos" opens the system photo picker, which needs no storage
 * permission. "Use examples" fills the book with the example photos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateBookScreen(
    draft: BookDraft,
    onDraftChange: (BookDraft) -> Unit,
    onPhotosPicked: (List<Uri>) -> Unit,
    onUseExamples: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(PHOTO_LIMIT)) { uris ->
        // A device without the system photo picker falls back to a file picker that has no limit.
        if (uris.size > PHOTO_LIMIT) {
            Toast.makeText(
                context,
                "You can select up to $PHOTO_LIMIT photos. The book uses the first $PHOTO_LIMIT.",
                Toast.LENGTH_LONG,
            ).show()
        }
        onPhotosPicked(uris.take(PHOTO_LIMIT))
    }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create new Book") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(IconPack.ArrowBack, contentDescription = "Back") }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    OutlinedButton(onClick = onUseExamples, modifier = Modifier.weight(1F)) { Text("Use examples") }
                    Button(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1F),
                    ) { Text("Upload Photos") }
                }
            }
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            SectionHeader("Size")
            ChoiceRow {
                BookFormat.All.forEach { format ->
                    ChoiceTile(
                        label = format.name,
                        supporting = format.label,
                        selected = format == draft.format,
                        onClick = { onDraftChange(draft.copy(format = format)) },
                    ) { FormatImage(format) }
                }
            }

            SectionHeader("Style")
            ChoiceRow {
                BookStyle.All.forEach { style ->
                    ChoiceTile(
                        label = style.name,
                        selected = style == draft.style,
                        onClick = { onDraftChange(draft.copy(style = style)) },
                    ) {
                        AssetImage(
                            path = style.thumbnail,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(STYLE_ASPECT_RATIO),
                        )
                    }
                }
                // The tiles keep the width of the size tiles above.
                repeat(BookFormat.All.size - BookStyle.All.size) { Spacer(Modifier.weight(1F)) }
            }

            SectionHeader("Photo placement")
            ChoiceRow {
                PhotoPlacement.values().forEach { placement ->
                    ChoiceTile(
                        label = placement.label,
                        supporting = placement.description,
                        selected = placement == draft.placement,
                        onClick = { onDraftChange(draft.copy(placement = placement)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

/** A single choice group of [ChoiceTile]s with equal widths and heights. */
@Composable
private fun ChoiceRow(content: @Composable RowScope.() -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .height(IntrinsicSize.Min)
            .selectableGroup(),
        content = content,
    )
}

/**
 * An outlined tile of a single choice group: an optional preview, a label and a supporting line. The
 * selected tile has the primary color border and a tinted container.
 */
@Composable
private fun RowScope.ChoiceTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    supporting: String? = null,
    preview: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.secondaryContainer else colors.surface,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        border = if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .weight(1F)
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(8.dp),
        ) {
            preview?.invoke()
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The web photobook starter kit's picture of [format]: a page with crop marks. */
@Composable
private fun FormatImage(format: BookFormat) {
    Image(
        bitmap = rememberAssetBitmap(format.thumbnail),
        contentDescription = null,
        modifier = Modifier
            .size(FORMAT_IMAGE_SIZE)
            .clip(MaterialTheme.shapes.small)
            // The image is a white page, so it needs a backdrop that is not white.
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

/** A style image from the app's assets, with a thin outline. */
@Composable
private fun AssetImage(
    path: String,
    modifier: Modifier,
) {
    Image(
        bitmap = rememberAssetBitmap(path),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small),
    )
}

/** An image from the app's assets. The thumbnails are a few KB, so they decode on the main thread. */
@Composable
private fun rememberAssetBitmap(path: String): ImageBitmap {
    val context = LocalContext.current
    return remember(path) { context.assets.open(path).use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
}

/** The most photos a book takes, as in the web photobook starter kit. */
private const val PHOTO_LIMIT = 50

private const val STYLE_ASPECT_RATIO = 0.8F
private val FORMAT_IMAGE_SIZE = 48.dp
