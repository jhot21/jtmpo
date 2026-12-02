package me.jhot.jtmpo.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import me.jhot.jtmpo.R
import me.jhot.jtmpo.ui.theme.SurfaceCard
import me.jhot.jtmpo.ui.theme.TextSecondary

/** How [TempoCard] is backed: Practice's card, or drawn straight onto the player's artwork. */
enum class TempoCardStyle { Card, OnArtwork }

/**
 * The big live tempo with the existing per-click flash, shared by the player and Practice.
 *
 * The flash is driven by the audio output's own timing, not a UI timer: one flash per audible click.
 * [extra] slots a screen's own line (Practice's bar counter) between the tempo and the control.
 */
@Composable
fun TempoCard(
    tempo: Int,
    unitLabel: String,
    pulses: SharedFlow<Unit>,
    onTempo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: TempoCardStyle = TempoCardStyle.Card,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(pulses) {
        // collectLatest: a new click restarts the flash instead of queueing behind the previous one.
        pulses.collectLatest {
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(durationMillis = 160))
        }
    }
    when (style) {
        TempoCardStyle.Card -> Surface(
            modifier.fillMaxWidth().widthIn(max = 480.dp),
            color = SurfaceCard,
            shape = MaterialTheme.shapes.large,
        ) {
            TempoCardContent(tempo, unitLabel, pulse, onTempo, onArtwork = false, extra = extra)
        }
        // No surface and no width cap: the caller owns the artwork area's size, and the content sits straight on it.
        TempoCardStyle.OnArtwork -> Box(modifier.fillMaxWidth()) {
            TempoCardContent(tempo, unitLabel, pulse, onTempo, onArtwork = true, extra = extra)
        }
    }
}

/** The card's height at its smallest (smallest number, no space reserved for the bubble) and at its natural size. */
val TempoCardMinHeight = 145.dp
val TempoCardNaturalHeight = 274.dp

@Composable
private fun TempoCardContent(
    tempo: Int,
    unitLabel: String,
    pulse: Animatable<Float, *>,
    onTempo: (Int) -> Unit,
    onArtwork: Boolean,
    extra: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current.density
    // White on the gradient needs a shadow to survive the bright hues; the card has its own surface colour.
    val textShadow = if (onArtwork) {
        Shadow(
            color = Color.Black.copy(alpha = 0.35f),
            offset = Offset(0f, 2f * density),
            blurRadius = 12f * density,
        )
    } else {
        null
    }
    // The card is as tall as it naturally is, and only gets smaller when the height it is offered is less (the player
    // with its setlist open): the number, the padding and the space for the drag bubble all shrink together with the
    // offered height, and never grow past their natural size. Without a bounded height (Practice) it is natural.
    BoxWithConstraints(propagateMinConstraints = true) {
        val t = if (constraints.hasBoundedHeight) {
            ((maxHeight - TempoCardMinHeight) / (TempoCardNaturalHeight - TempoCardMinHeight)).coerceIn(0f, 1f)
        } else 1f
        val numberSize = 48f + 36f * t
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp + 10.dp * t),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "$tempo",
                fontSize = numberSize.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = (numberSize + 4f).sp,
                color = if (onArtwork) Color.White else MaterialTheme.colorScheme.onSurface,
                style = textShadow?.let { shadow -> TextStyle(shadow = shadow) } ?: LocalTextStyle.current,
                modifier = Modifier.graphicsLayer {
                    // No offscreen layer: it would clip the text shadow at the text's bounds.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    val p = pulse.value
                    scaleX = 1f + 0.08f * p
                    scaleY = 1f + 0.08f * p
                    alpha = 0.72f + 0.28f * p
                },
            )
            Text(
                "${stringResource(R.string.bpm)} $unitLabel".trim(),
                style = MaterialTheme.typography.labelMedium.copy(shadow = textShadow ?: TextStyle.Default.shadow),
                color = if (onArtwork) Color.White.copy(alpha = 0.9f) else TextSecondary,
                letterSpacing = 2.sp,
            )
            extra()
            TempoDragControl(
                tempo,
                onTempo,
                Modifier.padding(top = 4.dp),
                bubbleSpace = TempoBubbleSpace * t,
                onArtwork = onArtwork,
            )
        }
    }
}
