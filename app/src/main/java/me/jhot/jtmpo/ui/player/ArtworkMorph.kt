package me.jhot.jtmpo.ui.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

/** The artwork's side margin and corner radius while the setlist sheet is closed. */
val ArtworkCollapsedInset = 16.dp
val ArtworkCollapsedRadius = 16.dp

/** Side margin of the artwork: [ArtworkCollapsedInset] when collapsed, edge to edge when the sheet is fully open. */
fun artworkSideInset(progress: Float): Dp =
    lerp(ArtworkCollapsedInset, 0.dp, progress.coerceIn(0f, 1f))

/** Corner radius of the artwork, following the same collapse as [artworkSideInset]. */
fun artworkCornerRadius(progress: Float): Dp =
    lerp(ArtworkCollapsedRadius, 0.dp, progress.coerceIn(0f, 1f))
