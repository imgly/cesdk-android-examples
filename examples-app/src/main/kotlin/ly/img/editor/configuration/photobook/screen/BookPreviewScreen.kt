package ly.img.editor.configuration.photobook.screen

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ly.img.editor.configuration.photobook.iconPack.ViewCarousel
import ly.img.editor.configuration.photobook.iconPack.ViewList
import ly.img.editor.configuration.photobook.render.PageRenderer
import ly.img.editor.configuration.photobook.render.PageRole
import ly.img.editor.configuration.photobook.render.PreviewPage
import ly.img.editor.configuration.photobook.widget.TopBar
import ly.img.editor.core.iconpack.ArrowBack
import ly.img.editor.core.iconpack.IconPack
import ly.img.editor.core.theme.surface1
import ly.img.editor.core.theme.surface2
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * What the preview shows side by side: the pages, and null for a blank page.
 */
private typealias Spread = List<PreviewPage?>

/**
 * The spreads of a bound book. It opens on its jacket: the back, the spine and the cover lie flat side by
 * side. The inside pages then face each other in pairs, which puts the first inside page on the right with
 * a blank page on its left. A blank page closes the book too, when the number of inside pages is even.
 */
private fun spreadsOf(pages: List<PreviewPage>): List<Spread> {
    if (pages.size < 3) return pages.map { listOf(it) }
    val cover = pages.firstOrNull { it.role == PageRole.Cover } ?: pages.first()
    val spine = pages.firstOrNull { it.role == PageRole.Spine } ?: pages[pages.lastIndex - 1]
    val back = pages.firstOrNull { it.role == PageRole.Back } ?: pages.last()
    val inside = pages.filterNot { it == cover || it == spine || it == back }
    val sides = listOf(null) + inside + if (inside.size % 2 == 0) listOf(null) else emptyList()
    return listOf(listOf(back, spine, cover)) + if (inside.isEmpty()) emptyList() else sides.chunked(2)
}

/**
 * "Preview Book": the book as double pages, either as a list or one double page per swipe. A pinch or a
 * double tap zooms in place: the whole list, like a PDF reader, or the double page on screen. The swipe mode
 * fills a landscape screen with one double page.
 *
 * @param pages the pages of the book.
 * @param renderer renders the pages of the exported PDF, or null while the PDF is exported.
 * @param onShare shares the PDF that the preview shows.
 */
@Composable
fun BookPreviewScreen(
    pages: List<PreviewPage>,
    renderer: PageRenderer?,
    onBack: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var swipeMode by rememberSaveable { mutableStateOf(false) }
    val spreads = remember(pages) { spreadsOf(pages) }
    val labels = remember(pages) { labelsOf(pages) }
    // The editor's canvas color. The content color is set by hand, because Surface derives it only for the
    // scheme's own colors, and the elevated surfaces are blends.
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface1,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Surface(color = MaterialTheme.colorScheme.surface2, contentColor = MaterialTheme.colorScheme.onSurface) {
                TopBar(
                    title = "Preview Book",
                    navigationIcon = IconPack.ArrowBack,
                    onNavigation = onBack,
                    modifier = Modifier.statusBarsPadding(),
                ) {
                    IconButton(onClick = { swipeMode = !swipeMode }) {
                        Icon(if (swipeMode) IconPack.ViewList else IconPack.ViewCarousel, contentDescription = "Switch view")
                    }
                    TextButton(onClick = onShare, enabled = renderer != null) { Text("Share") }
                }
            }
            if (renderer != null) {
                if (swipeMode) {
                    SpreadPager(spreads, labels, renderer)
                } else {
                    SpreadList(spreads, labels, renderer)
                }
            }
        }
    }
}

/** One spread per swipe. Each spread zooms in place, see [ZoomableSpread]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpreadPager(
    spreads: List<Spread>,
    labels: Map<Int, String>,
    renderer: PageRenderer,
) {
    val state = rememberLazyListState()
    LazyRow(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(spreads) { index, spread ->
            ZoomableSpread(
                spread = spread,
                labels = labels,
                renderer = renderer,
                isCurrent = state.firstVisibleItemIndex == index,
                modifier = Modifier.fillParentMaxSize(),
            )
        }
    }
}

/**
 * A spread of the pager. A pinch or a double tap zooms it up to [MAX_ZOOM], and a drag moves it while it is
 * zoomed. Its gestures take one finger only while it is zoomed, so at 1 a swipe goes to the pager. It zooms back
 * out when the pager leaves it.
 */
@Composable
private fun ZoomableSpread(
    spread: Spread,
    labels: Map<Int, String>,
    renderer: PageRenderer,
    isCurrent: Boolean,
    modifier: Modifier,
) {
    var zoom by remember { mutableStateOf(1F) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(isCurrent) {
        if (!isCurrent) {
            zoom = 1F
            offset = Offset.Zero
        }
    }

    // The spread scales about the center of the box. A drag stops where the zoomed spread still covers the box.
    fun clamped(value: Offset): Offset {
        val maxX = size.width * (zoom - 1) / 2
        val maxY = size.height * (zoom - 1) / 2
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    // Zooms to [target], and keeps the content at [focus] under the finger.
    fun zoomAbout(
        target: Float,
        focus: Offset,
    ) {
        val fromCenter = focus - Offset(size.width / 2F, size.height / 2F)
        val newZoom = target.coerceIn(1F, MAX_ZOOM)
        offset = fromCenter - (fromCenter - offset) * (newZoom / zoom)
        zoom = newZoom
        offset = clamped(offset)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { zoomAbout(if (zoom > 1F) 1F else DOUBLE_TAP_ZOOM, it) })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        // The event that lifts the last finger has no centroid.
                        val centroid = event.calculateCentroid()
                        if ((event.changes.count { it.pressed } >= 2 || zoom > 1F) && centroid.isSpecified) {
                            zoomAbout(zoom * event.calculateZoom(), centroid)
                            offset = clamped(offset + event.calculatePan())
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .padding(16.dp),
    ) {
        SpreadView(
            spread = spread,
            labels = labels,
            renderer = renderer,
            // Whole steps, so a pinch renders the pages again only a few times.
            renderScale = ceil(zoom),
            modifier = Modifier.graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = offset.x
                translationY = offset.y
            },
        )
    }
}

/**
 * The spreads one below the other. A pinch or a double tap zooms the whole list up to [MAX_ZOOM], like a PDF
 * reader, and a zoomed list scrolls both ways. The list is laid out again at the zoom, not scaled, so only the
 * spreads on screen render large. While the fingers are down, the list is scaled for a quick preview, and the
 * new layout follows when they lift.
 */
@Composable
private fun SpreadList(
    spreads: List<Spread>,
    labels: Map<Int, String>,
    renderer: PageRenderer,
) {
    val listState = rememberLazyListState()
    val horizontal = rememberScrollState()
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableStateOf(1F) }
    var pinch by remember { mutableStateOf(1F) }
    var pinchCenter by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    // Zooms to [target] and scrolls so the content at [focus] stays where it is. Everything in the list scales
    // with the zoom, so a point moves by the same factor on both axes.
    fun zoomAbout(
        target: Float,
        focus: Offset,
    ) {
        val newZoom = target.coerceIn(1F, MAX_ZOOM)
        val factor = newZoom / zoom
        if (factor == 1F) return
        // Item offsets leave out the padding above the list, which scales with the zoom too.
        val padding = listState.layoutInfo.beforeContentPadding
        val anchor = listState.layoutInfo.visibleItemsInfo.lastOrNull { it.offset + padding <= focus.y }
            ?: listState.layoutInfo.visibleItemsInfo.firstOrNull()
        val anchorTop = anchor?.let { focus.y - (focus.y - it.offset - padding) * factor }
        val left = (horizontal.value + focus.x) * factor - focus.x
        zoom = newZoom
        scope.launch {
            // The scroll positions apply to the layout at the new zoom, which is measured in the next frame.
            withFrameNanos { }
            withFrameNanos { }
            if (anchor != null && anchorTop != null) {
                // scrollToItem puts the item right below the padding.
                listState.scrollToItem(anchor.index)
                listState.scrollBy(listState.layoutInfo.beforeContentPadding - anchorTop)
            }
            horizontal.scrollTo(left.roundToInt())
        }
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { zoomAbout(if (zoom > 1F) 1F else DOUBLE_TAP_ZOOM, it) })
            }
            .pointerInput(Unit) {
                // Two fingers zoom. The initial pass takes them before the list scrolls with them.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val centroid = event.calculateCentroid()
                        if (event.changes.count { it.pressed } >= 2 && centroid.isSpecified) {
                            pinch = (pinch * event.calculateZoom()).coerceIn(1F / zoom, MAX_ZOOM / zoom)
                            pinchCenter = centroid
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (pinch != 1F) {
                        zoomAbout(zoom * pinch, pinchCenter)
                        pinch = 1F
                    }
                }
            }
            .graphicsLayer {
                scaleX = pinch
                scaleY = pinch
                if (size.width > 0 && size.height > 0) {
                    transformOrigin = TransformOrigin(pinchCenter.x / size.width, pinchCenter.y / size.height)
                }
            },
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp * zoom),
            verticalArrangement = Arrangement.spacedBy(24.dp * zoom),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .horizontalScroll(horizontal)
                .width(maxWidth * zoom)
                .fillMaxHeight(),
        ) {
            itemsIndexed(spreads) { _, spread ->
                SpreadView(spread, labels, renderer, labelScale = zoom)
            }
        }
    }
}

/**
 * The pages of [spread] side by side, with their labels below.
 *
 * @param renderScale how many times larger than on screen the pages render, for a zoomed spread.
 * @param labelScale how many times larger the labels are, for a list that is laid out at a zoom.
 */
@Composable
private fun SpreadView(
    spread: Spread,
    labels: Map<Int, String>,
    renderer: PageRenderer,
    modifier: Modifier = Modifier,
    renderScale: Float = 1F,
    labelScale: Float = 1F,
) {
    // A blank page takes the shape of the page it faces.
    val ratios = spread.map { page -> page?.aspectRatio ?: spread.firstNotNullOfOrNull { it }?.aspectRatio ?: 1F }
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        // The pages side by side, as large as the box allows, with a row of labels below.
        val spreadRatio = ratios.sum()
        val labelHeight = LABEL_HEIGHT * labelScale
        val availableHeight = if (constraints.hasBoundedHeight) maxHeight - labelHeight else Dp.Infinity
        val width = if (availableHeight == Dp.Infinity) maxWidth else minOf(maxWidth, availableHeight * spreadRatio)
        Column(modifier = modifier.width(width)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(spreadRatio),
            ) {
                spread.forEachIndexed { side, page ->
                    PageView(page, renderer, renderScale, Modifier.weight(ratios[side]).fillMaxHeight())
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(labelHeight),
            ) {
                spread.forEachIndexed { side, page ->
                    Text(
                        text = page?.let { labels[it.index] }.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.let {
                            it.copy(fontSize = it.fontSize * labelScale, lineHeight = it.lineHeight * labelScale)
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(ratios[side]),
                    )
                }
            }
        }
    }
}

/**
 * The label under each page by scene index: "Back", "Cover", "Page 2" and so on. The spine has none. An inside
 * page has the number of the pages overview, which counts the cover too, as "Check Book" does.
 */
private fun labelsOf(pages: List<PreviewPage>): Map<Int, String> = pages.associate { page ->
    page.index to when (page.role) {
        PageRole.Cover -> "Cover"
        PageRole.Back -> "Back"
        PageRole.Spine -> ""
        PageRole.Inside -> "Page ${page.index + 1}"
    }
}

@Composable
private fun PageView(
    page: PreviewPage?,
    renderer: PageRenderer,
    renderScale: Float,
    modifier: Modifier,
) {
    if (page == null) {
        Box(modifier.shadow(PAGE_ELEVATION).background(BlankPageColor))
        return
    }
    BoxWithConstraints(
        modifier = modifier.shadow(PAGE_ELEVATION).background(PagePlaceholderColor),
        contentAlignment = Alignment.Center,
    ) {
        val widthPx = with(LocalDensity.current) { (maxWidth.toPx() * renderScale).toInt() }.coerceIn(MIN_RENDER_PX, MAX_RENDER_PX)
        // Null until the first render ends. Then a success with the bitmap, or with null when the page cannot
        // render, which leaves the page empty. A render at a new width keeps the old bitmap until it ends.
        val bitmap by produceState<Result<Bitmap?>?>(initialValue = null, renderer, page.index, widthPx) {
            value = try {
                Result.success(renderer.render(page.index, widthPx))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                Result.success(null)
            } catch (error: OutOfMemoryError) {
                Result.success(null)
            }
        }
        val current = bitmap?.getOrNull()
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (bitmap == null) {
            CircularProgressIndicator(modifier = Modifier.width(24.dp))
        }
    }
}

/** The paper of a blank page, which stays white in dark mode. */
private val BlankPageColor = Color.White

/** A neutral page color for pages that are still rendering. */
private val PagePlaceholderColor = Color(0xFFE6E6EA)

private val LABEL_HEIGHT = 24.dp
private val PAGE_ELEVATION = 4.dp
private const val MIN_RENDER_PX = 200
private const val MAX_RENDER_PX = 3000
private const val MAX_ZOOM = 4F
private const val DOUBLE_TAP_ZOOM = 2.5F
