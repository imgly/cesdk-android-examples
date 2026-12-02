package ly.img.editor.configuration.photobook.screen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import ly.img.editor.configuration.photobook.model.BookStyle

/**
 * "Creating Photobook": a book whose pages turn while the photos are read and the pages are built.
 *
 * @param progress the share of read photos from 0 to 1, or null while the pages are built.
 */
@Composable
fun CreatingScreen(
    style: BookStyle,
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // Over the editor, it keeps the editor's buttons from taking taps while the book is built.
            .clickable(enabled = false, onClick = {}),
    ) {
        TurningPages(style)
        Text(
            text = "Creating Photobook…",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 32.dp),
        )
        Text(
            text = if (progress != null) "Adding your photos" else "Arranging the pages",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )
        if (progress != null) {
            LinearProgressIndicator(progress = progress, modifier = Modifier.width(200.dp))
        } else {
            LinearProgressIndicator(modifier = Modifier.width(200.dp))
        }
    }
}

@Composable
private fun TurningPages(style: BookStyle) {
    val transition = rememberInfiniteTransition(label = "pages")
    val pageColor = Color(style.pageColor)
    val inkColor = Color(style.textColor)
    Row(modifier = Modifier.size(width = 200.dp, height = 140.dp)) {
        // The left half is the open book; the right half holds the turning pages.
        Page(pageColor, inkColor, Modifier.weight(1F))
        Box(modifier = Modifier.weight(1F)) {
            Page(pageColor, inkColor, Modifier.fillMaxSize())
            repeat(PAGE_COUNT) { index ->
                val angle by transition.animateFloat(
                    initialValue = 0F,
                    targetValue = -180F,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = TURN_MILLIS,
                            delayMillis = index * TURN_MILLIS / PAGE_COUNT,
                            easing = FastOutSlowInEasing,
                        ),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "page$index",
                )
                Page(
                    pageColor = pageColor,
                    inkColor = inkColor,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0F, 0.5F)
                            rotationY = angle
                            cameraDistance = 12 * density
                        },
                )
            }
        }
    }
}

@Composable
private fun Page(
    pageColor: Color,
    inkColor: Color,
    modifier: Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .background(pageColor, RoundedCornerShape(4.dp))
            .padding(10.dp),
    ) {
        Box(Modifier.width(40.dp).height(6.dp).background(inkColor.copy(alpha = 0.6F)))
        Box(Modifier.weight(1F).width(80.dp).background(inkColor.copy(alpha = 0.2F), RoundedCornerShape(3.dp)))
        Box(Modifier.width(60.dp).height(4.dp).background(inkColor.copy(alpha = 0.3F)))
    }
}

private const val PAGE_COUNT = 3
private const val TURN_MILLIS = 1800
