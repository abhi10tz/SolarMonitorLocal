package com.solarmonitor.local.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    pulsing: Boolean = false,
) {
    if (!pulsing) {
        Box(
            modifier = modifier.size(10.dp).background(color, CircleShape),
        )
        return
    }
    LiveStatusDot(color = color, pulsing = true, modifier = modifier)
}

/**
 * Live status dot. When [pulsing] is true the dot breathes with an infinite
 * scale + alpha halo so producing plants feel alive.
 *
 * The [modifier] defines the layout footprint (it may carry padding) — the
 * dot itself is always 10.dp centered inside, so the halo can overflow
 * without being clipped.
 */
@Composable
fun LiveStatusDot(
    color: Color,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!pulsing) {
        Box(modifier = modifier.size(10.dp).background(color, CircleShape))
        return
    }
    val pulse = rememberInfiniteTransition(label = "statusPulse")
    // Ease-in-out both ways so the breathe loops seamlessly (FastOutSlowIn
    // reversed would feel lopsided).
    val pulseSpec = tween<Float>(1600, easing = SolarMotion.EasingEaseInOut)
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = pulseSpec,
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )
    val alpha by pulse.animateFloat(
        initialValue = 0.5f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(
            animation = pulseSpec,
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloAlpha",
    )
    Box(
        modifier = modifier,
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Box(
            Modifier
                .size(10.dp)
                .scale(scale)
                .alpha(alpha)
                .background(color, CircleShape),
        )
        Box(Modifier.size(10.dp).background(color, CircleShape))
    }
}
