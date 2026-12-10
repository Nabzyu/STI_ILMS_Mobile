package com.example.stismartlib.ui.dashboard.floorplan

import com.composables.icons.lucide.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.stismartlib.data.bookLocation
import com.example.stismartlib.data.detailLine
import com.example.stismartlib.data.floorPlanImage
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.data.shelfText
import com.example.stismartlib.network.dto.BookLocationDto
import com.example.stismartlib.network.dto.FloorPlanImageDto
import com.example.stismartlib.ui.components.ElmsBanner
import com.example.stismartlib.ui.components.ElmsEmptyState
import com.example.stismartlib.ui.components.ElmsLoadingBlock
import com.example.stismartlib.ui.components.PageHeader
import com.example.stismartlib.ui.components.PortalButton
import com.example.stismartlib.ui.components.PortalButtonVariant
import com.example.stismartlib.ui.components.SectionCard
import com.example.stismartlib.ui.feedback.userFacingMessage
import com.example.stismartlib.ui.format.formatDateMedium
import com.example.stismartlib.ui.components.Shape2Xl
import com.example.stismartlib.ui.theme.LightSurface
import com.example.stismartlib.ui.theme.isAppDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal const val MAX_ZOOM = 5f

// Decode above frame size so zoomed text stays sharp, bounded so a large upload cannot exhaust memory on API 26.
private const val MAX_DECODE_PX = 2048

// Four taps go from 1x to 5x; the web steps by 1.25 with no upper bound.
internal const val ZOOM_STEP = 1.5f

internal fun zoomedScale(scale: Float, factor: Float): Float = (scale * factor).coerceIn(1f, MAX_ZOOM)

/** Largest pan either way that keeps the zoomed image covering the frame. */
internal fun panLimit(extent: Int, scale: Float): Float = extent * (scale - 1f) / 2f

/** [value] clamped so the image at [scale] still covers a frame of [size]. */
internal fun clampedOffset(value: Offset, size: IntSize, scale: Float): Offset {
    val maxX = panLimit(size.width, scale)
    val maxY = panLimit(size.height, scale)
    return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
}

/** Offset that keeps the frame-centre point fixed when a button zoom moves scale from [from] to [to]. */
internal fun zoomedOffset(offset: Offset, from: Float, to: Float, size: IntSize): Offset =
    clampedOffset(offset * (to / from), size, to)

internal fun canZoomIn(scale: Float): Boolean = scale < MAX_ZOOM

/** Also gates Reset view: at 1x there is nothing to reset. */
internal fun canZoomOut(scale: Float): Boolean = scale > 1f

/** Library floor plan image; with [titleId], also the shelf where that book is kept. */
@Composable
fun FloorPlanScreen(titleId: String? = null) {
    val repository = rememberLibraryRepository()
    var image by remember { mutableStateOf<FloorPlanImageDto?>(null) }
    var location by remember { mutableStateOf<BookLocationDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(titleId, reloadKey) {
        loading = true
        try {
            coroutineScope {
                val nextImage = async { repository.floorPlanImage() }
                val nextLocation = async { titleId?.let { repository.bookLocation(it) } }
                image = nextImage.await()
                location = nextLocation.await()
            }
            error = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = userFacingMessage(failure, "Unable to load the floor plan. Try again.")
        } finally {
            loading = false
        }
    }

    FloorPlanContent(
        showLocation = titleId != null,
        image = image,
        location = location,
        loading = loading,
        error = error,
        onRefresh = { if (!loading) reloadKey++ },
    )
}

@Composable
internal fun FloorPlanContent(
    showLocation: Boolean,
    image: FloorPlanImageDto?,
    location: BookLocationDto?,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        PageHeader(
            eyebrow = "Library guide",
            title = "Library floor plan",
            description = "View the library image and use the shelf label to find a book.",
            action = {
                PortalButton(
                    text = "Refresh",
                    onClick = onRefresh,
                    variant = PortalButtonVariant.Secondary,
                    enabled = !loading,
                    leadingIcon = Lucide.RefreshCw,
                )
            }
        )
        if (showLocation) {
            Spacer(modifier = Modifier.height(16.dp))
            BookLocationCard(location = location, loading = loading, failed = error != null)
        }
        if (error != null) {
            Spacer(modifier = Modifier.height(16.dp))
            ElmsBanner(message = error)
        }
        Spacer(modifier = Modifier.height(16.dp))
        FloorPlanImageArea(image = image, loading = loading, failed = error != null, onRetry = onRefresh)
    }
}

@Composable
private fun BookLocationCard(location: BookLocationDto?, loading: Boolean, failed: Boolean) {
    SectionCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                Lucide.MapPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = location?.title ?: "Book location",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Shelf: ${location.shelfText(loading, failed)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                )
                location?.detailLine()?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.FloorPlanImageArea(
    image: FloorPlanImageDto?,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
) {
    val imageUrl = image?.imageUrl
    when {
        loading -> ElmsLoadingBlock()
        imageUrl != null -> {
            ZoomableFloorPlan(imageUrl = imageUrl, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = listOfNotNull(
                    "Pinch to zoom. Double-tap to reset.",
                    image.uploadedAt?.let { at ->
                        "Uploaded ${formatDateMedium(at.take(10))}" + image.uploadedBy?.let { " by $it" }.orEmpty()
                    },
                ).joinToString("\n"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        failed -> ElmsEmptyState(
            title = "Floor plan unavailable",
            description = "Unable to load the floor plan.",
            actionLabel = "Try again",
            onAction = onRetry,
        )
        else -> ElmsEmptyState(
            title = "No floor plan yet",
            description = "Floor plan image not available yet.",
        )
    }
}

@Composable
private fun ZoomableFloorPlan(imageUrl: String, modifier: Modifier = Modifier) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // Dark theme only: a light backing keeps the plan readable; the image itself is never recolored.
    val backing = if (isAppDarkTheme()) LightSurface else Color.Transparent
    // The app has no Surface around this screen, so an uncoloured IconButton icon is black and vanishes in dark theme.
    val iconColors = IconButtonDefaults.iconButtonColors(
        contentColor = MaterialTheme.colorScheme.onSurface,
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    )
    val context = LocalContext.current
    val request = remember(imageUrl) { ImageRequest.Builder(context).data(imageUrl).size(MAX_DECODE_PX).build() }
    // Keep the zoomed image covering the frame: pan at most half the extra width/height.
    fun clamp(value: Offset, atScale: Float): Offset = clampedOffset(value, size, atScale)
    fun zoomBy(factor: Float) {
        val next = zoomedScale(scale, factor)
        offset = zoomedOffset(offset, scale, next, size)
        scale = next
    }
    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }
    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        scale = zoomedScale(scale, zoomChange)
        offset = clamp(offset + panChange, scale)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { zoomBy(ZOOM_STEP) },
                enabled = canZoomIn(scale),
                colors = iconColors,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(Lucide.Plus, contentDescription = "Zoom in")
            }
            IconButton(
                onClick = { zoomBy(1f / ZOOM_STEP) },
                enabled = canZoomOut(scale),
                colors = iconColors,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(Lucide.Minus, contentDescription = "Zoom out")
            }
            PortalButton(
                text = "Reset view",
                onClick = { reset() },
                variant = PortalButtonVariant.Secondary,
                enabled = canZoomOut(scale),
                leadingIcon = Lucide.RotateCcw,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(Shape2Xl)
                .background(backing)
                .border(1.dp, MaterialTheme.colorScheme.outline, Shape2Xl)
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { reset() })
                }
                .transformable(transform)
        ) {
            AsyncImage(
                model = request,
                contentDescription = "Current library floor plan",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        }
    }
}
