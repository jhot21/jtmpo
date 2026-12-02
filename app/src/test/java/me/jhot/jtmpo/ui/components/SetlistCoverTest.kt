package me.jhot.jtmpo.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SetlistCoverTest {
    @Test
    fun coverColorsAreStablePerNameAndDifferAcrossNames() {
        assertEquals(coverColors("Fall Fest"), coverColors("Fall Fest"))
        val names = listOf("Fall Fest", "Setlist A (all songs)", "Setlist 2", "Wedding", "Rehearsal")
        assertEquals(names.size, names.map { coverColors(it) }.toSet().size)
    }

    @Test
    fun renamingChangesCover() {
        assertNotEquals(coverColors("Fall Fest"), coverColors("Fall Fest 2"))
    }

    @Test
    fun accentIsStablePerNameAndFollowsTheName() {
        assertEquals(coverAccent("Fall Fest"), coverAccent("Fall Fest"))
        assertNotEquals(coverAccent("Fall Fest"), coverAccent("Fall Fest 2"))
    }

    @Test
    fun accentComesFromTheSecondGradientColour() {
        // Same hue as the gradient's end colour, only more vivid: hue is the channel order, so compare the ordering.
        fun order(c: androidx.compose.ui.graphics.Color) = listOf(c.red, c.green, c.blue).withIndex().sortedBy { it.value }.map { it.index }
        for (name in listOf("Fall Fest", "Wedding", "Rehearsal", "Friday Night Set", "Acoustic Set")) {
            assertEquals(name, order(coverColors(name).second), order(coverAccent(name)))
        }
    }

    @Test
    fun accentIsVisibleOnTheDarkBackgroundForAnyName() {
        // 3:1 is the bar for non-text graphics (the playing dot, the drag thumb).
        val background = luminance(androidx.compose.ui.graphics.Color(0xFF0F0F0F))
        for (i in 0 until 500) {
            val l = luminance(coverAccent("Setlist $i"))
            assertTrue("name $i contrast ${(l + 0.05) / (background + 0.05)}", (l + 0.05) / (background + 0.05) >= 3.0)
        }
    }

    private fun luminance(c: androidx.compose.ui.graphics.Color): Double {
        fun lin(v: Float) = if (v <= 0.03928f) v / 12.92 else Math.pow(((v + 0.055) / 1.055).toDouble(), 2.4)
        return 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    }
}
