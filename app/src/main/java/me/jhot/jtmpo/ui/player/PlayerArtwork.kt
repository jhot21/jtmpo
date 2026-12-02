package me.jhot.jtmpo.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlin.math.roundToInt

/** The player header's height with the setlist closed and at the half stop; the artwork's collapsed top edge sits below it. */
val PlayerHeaderHeight = 64.dp
val PlayerHeaderCompactHeight = 48.dp

/** How far the artwork reaches down behind the title as the setlist opens, and how tall its fade into the background is. */
private val ArtworkTitleReach = 64.dp
private val ArtworkFadeHeight = 72.dp

/** A faint dark wash over the whole artwork, so white text stays readable on the brightest generated gradients (lime, yellow). */
private const val ArtworkScrimAlpha = 0.2f

/** Darkness at the top edge of the open artwork, so the status-bar icons stay visible on a bright gradient. */
private const val ArtworkTopScrimAlpha = 0.35f

/**
 * Draws the setlist gradient behind the header and tempo area, which must be this node's content, starting at its top
 * (the top of the window plus [topInset]). Collapsed it is a rounded card under the header; with [progress] at 1 it is
 * edge to edge, reaches up behind the status bar and header and down behind the title, and fades into [background].
 *
 * Everything is read in the draw lambda, so a drag of the sheet redraws without recomposing.
 */
internal fun Modifier.playerArtwork(
    colors: () -> Pair<Color, Color>,
    background: Color,
    topInset: Dp,
    progress: () -> Float,
): Modifier = drawBehind {
    val p = progress().coerceIn(0f, 1f)
    val (from, to) = colors()
    val headerPx = (lerp(PlayerHeaderHeight, PlayerHeaderCompactHeight, p) + topInset).toPx()
    val inset = artworkSideInset(p).toPx()
    val top = headerPx * (1f - p)
    val bottom = size.height + ArtworkTitleReach.toPx() * p
    val width = size.width - 2 * inset
    val height = (bottom - top).coerceAtLeast(0f)
    val radius = artworkCornerRadius(p).toPx()
    drawRoundRect(
        brush = Brush.linearGradient(listOf(from, to), start = Offset(inset, top), end = Offset(inset + width, top + height)),
        topLeft = Offset(inset, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(radius),
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = ArtworkScrimAlpha),
        topLeft = Offset(inset, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(radius),
    )
    if (p > 0f) {
        val fade = ArtworkFadeHeight.toPx()
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, background), startY = bottom - fade, endY = bottom),
            topLeft = Offset(0f, bottom - fade),
            size = Size(size.width, fade),
            alpha = p,
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = ArtworkTopScrimAlpha), Color.Transparent), startY = 0f, endY = headerPx),
            size = Size(size.width, headerPx),
            alpha = p,
        )
    }
}

/**
 * A column whose first child (the artwork block: header and tempo area) takes what the others leave of the height it is
 * offered, but never less than [artworkFloor] and never more than it needs.
 *
 * When the others do not fit beside the artwork's floor, the children listed in [dropOrder] (indices, first to go first)
 * give up their height in that order, fading as they shrink, so nothing overlaps and the change follows the sheet's drag
 * instead of popping. Only when even that is not enough is the column taller than offered, and the player scrolls.
 *
 * A weighted child cannot do this: it is only given what is left over, which can be below the floor, and a child's size
 * cannot exceed its constraints.
 */
@Composable
internal fun ArtworkColumn(
    artworkFloor: Dp,
    dropOrder: List<Int>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val rest = measurables.drop(1).map { it.measure(loose) }
        val floor = artworkFloor.roundToPx()
        // How much of each child is kept: 1 when everything fits, falling to 0 in drop order as the deficit grows.
        val kept = FloatArray(rest.size) { 1f }
        var deficit = floor + rest.sumOf { it.height } - constraints.minHeight
        for (index in dropOrder) {
            val child = rest.getOrNull(index - 1) ?: continue
            if (deficit <= 0) break
            val taken = minOf(deficit, child.height)
            kept[index - 1] = if (child.height == 0) 0f else 1f - taken.toFloat() / child.height
            deficit -= taken
        }
        val heights = rest.mapIndexed { i, p -> (p.height * kept[i]).roundToInt() }
        val restHeight = heights.sum()
        val available = (constraints.minHeight - restHeight).coerceAtLeast(floor)
        val artwork = measurables.first().measure(Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth, maxHeight = available))
        val height = (artwork.height + restHeight).coerceAtLeast(constraints.minHeight)
        layout(constraints.maxWidth, height) {
            artwork.place(0, 0)
            var y = artwork.height
            rest.forEachIndexed { i, placeable ->
                val alpha = kept[i]
                placeable.placeWithLayer((constraints.maxWidth - placeable.width) / 2, y) { this.alpha = alpha }
                y += heights[i]
            }
        }
    }
}
