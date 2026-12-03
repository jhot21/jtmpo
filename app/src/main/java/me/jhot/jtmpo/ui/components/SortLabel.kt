package me.jhot.jtmpo.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import me.jhot.jtmpo.R

private val arrows = mapOf(
    '→' to R.drawable.ic_arrow_right,
    '←' to R.drawable.ic_arrow_left,
    '↓' to R.drawable.ic_arrow_down,
    '↑' to R.drawable.ic_arrow_up,
)

/**
 * A sort chip's label with its arrows drawn as icons: as text they come from a fallback font, small and off centre.
 * The character stays as the icon's alternate text.
 */
@Composable
fun SortLabel(label: String) {
    Text(
        buildAnnotatedString {
            label.forEach { if (it in arrows) appendInlineContent(it.toString(), it.toString()) else append(it) }
        },
        inlineContent = arrows.entries.associate { (char, icon) ->
            char.toString() to InlineTextContent(Placeholder(0.9.em, 0.9.em, PlaceholderVerticalAlign.TextCenter)) {
                // The tint follows the chip's label colour.
                Icon(painterResource(icon), contentDescription = null, Modifier.fillMaxSize())
            }
        },
    )
}
