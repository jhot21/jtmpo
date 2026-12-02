package me.jhot.jtmpo.ui.player

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkMorphTest {
    @Test
    fun insetAndRadiusAreCollapsedAtZero() {
        assertEquals(16.dp, artworkSideInset(0f))
        assertEquals(16.dp, artworkCornerRadius(0f))
    }

    @Test
    fun bothAreZeroAtFullProgress() {
        assertEquals(0.dp, artworkSideInset(1f))
        assertEquals(0.dp, artworkCornerRadius(1f))
    }

    @Test
    fun midpointIsHalf() {
        assertEquals(8.dp, artworkSideInset(0.5f))
        assertEquals(8.dp, artworkCornerRadius(0.5f))
    }

    @Test
    fun outOfRangeProgressIsClamped() {
        assertEquals(16.dp, artworkSideInset(-1f))
        assertEquals(16.dp, artworkCornerRadius(-1f))
        assertEquals(0.dp, artworkSideInset(2f))
        assertEquals(0.dp, artworkCornerRadius(2f))
    }

    @Test
    fun neverIncreasesAsProgressGrows() {
        for (i in 1..20) {
            val previous = i / 20f - 0.05f
            val current = i / 20f
            assertTrue(
                "inset grew from $previous to $current",
                artworkSideInset(current) <= artworkSideInset(previous),
            )
            assertTrue(
                "radius grew from $previous to $current",
                artworkCornerRadius(current) <= artworkCornerRadius(previous),
            )
        }
    }
}
