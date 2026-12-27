package com.solarmonitor.local.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.solarmonitor.local.R
import com.solarmonitor.local.data.realtime.HistoryPoint
import com.solarmonitor.local.ui.format.formatPower
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun PowerLineChart(
    points: List<HistoryPoint>,
    modifier: Modifier = Modifier,
    maxPowerW: Double = 0.0,
) {
    val primary = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = androidx.compose.ui.text.TextStyle(
        fontSize = MaterialTheme.typography.labelSmall.fontSize,
        color = labelColor,
    )
    // Keyed on locale so the axis labels refresh if the user changes their
    // system language while the app is open.
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) { DateTimeFormatter.ofPattern("HH:mm", locale) }
    // Cached: this formats on every draw pass, and systemDefault() would
    // read a system property each time.
    val zoneId = remember { ZoneId.systemDefault() }
    val collectingText = stringResource(R.string.charts_collecting)
    val hasData = points.size >= 2
    val reveal by animateFloatAsState(
        targetValue = if (hasData) 1f else 0f,
        animationSpec = tween(SolarMotion.Slow, easing = SolarMotion.EasingEmphasized),
        label = "lineReveal",
    )
    // Calm breathe on the live endpoint: size + alpha together with an
    // ease-in-out loop so it never snaps. Kept small (5→8dp) so it accents
    // rather than dominates the line.
    val haloPulse = rememberInfiniteTransition(label = "liveHalo")
    val haloSize by haloPulse.animateFloat(
        initialValue = 5f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween<Float>(1600, easing = SolarMotion.EasingEaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloSize",
    )
    val haloAlpha by haloPulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(
            animation = tween<Float>(1600, easing = SolarMotion.EasingEaseInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloAlpha",
    )

    Canvas(modifier = modifier.fillMaxWidth().height(180.dp)) {
        val visible = points.takeLast(MAX_POINTS)
        if (visible.size < 2) {
            drawText(
                textMeasurer = textMeasurer,
                text = collectingText,
                style = labelStyle.copy(color = outlineColor),
                topLeft = Offset(size.width / 2 - 46.dp.toPx(), size.height / 2 - 8.dp.toPx()),
            )
            return@Canvas
        }

        val leftPad = 10.dp.toPx()
        val rightPad = 40.dp.toPx()
        val topPad = 24.dp.toPx()
        val bottomPad = 24.dp.toPx()
        val chartW = size.width - leftPad - rightPad
        val chartH = size.height - topPad - bottomPad
        val baselineY = topPad + chartH

        val maxW = if (maxPowerW > 0) maxPowerW else nextNiceMax(visible.maxOf { it.powerW })
        val stepX = chartW / (visible.size - 1)

        fun xAt(index: Int): Float = leftPad + index * stepX
        fun yAt(power: Double): Float = baselineY - (power / maxW * chartH).toFloat().coerceIn(0f, chartH)

        val pointsPos = List(visible.size) { Offset(xAt(it), yAt(visible[it].powerW)) }

        drawRect(
            color = labelColor.copy(alpha = 0.06f),
            topLeft = Offset(leftPad, topPad),
            size = Size(chartW, chartH),
        )

        val dashes = floatArrayOf(3.dp.toPx(), 3.dp.toPx())
        val dashEffect = PathEffect.dashPathEffect(dashes)
        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { fraction ->
            val gridY = topPad + chartH * (1f - fraction)
            drawLine(
                color = labelColor.copy(alpha = if (fraction == 1f) 0.28f else 0.15f),
                start = Offset(leftPad, gridY),
                end = Offset(leftPad + chartW, gridY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (fraction == 1f) null else dashEffect,
            )
            if (fraction < 1f) {
                drawText(
                    textMeasurer = textMeasurer,
                    text = formatAxisPower(maxW * fraction),
                    style = labelStyle,
                    topLeft = Offset(leftPad + chartW + 6.dp.toPx(), gridY - 7.dp.toPx()),
                )
            }
        }

        val timeIndices = listOf(0, visible.size / 2, visible.size - 1)
        timeIndices.forEach { index ->
            val tickX = xAt(index)
            drawLine(
                color = labelColor.copy(alpha = 0.08f),
                start = Offset(tickX, topPad),
                end = Offset(tickX, baselineY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect,
            )
        }

        val line = buildSmoothPath(pointsPos)

        val fill = Path().apply {
            addPath(line)
            lineTo(xAt(visible.size - 1), baselineY)
            lineTo(xAt(0), baselineY)
            close()
        }
        // Left-to-right reveal on first load; steady for live updates.
        clipRect(
            left = 0f,
            top = 0f,
            right = leftPad + chartW * reveal.coerceIn(0.001f, 1f) + rightPad * reveal,
            bottom = size.height,
        ) {
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    colors = listOf(primary.copy(alpha = 0.26f), primary.copy(alpha = 0.02f)),
                    startY = topPad,
                    endY = baselineY,
                ),
            )
            drawPath(path = line, color = primary, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        }

        val pointStep = (visible.size / 32).coerceAtLeast(1)
        pointsPos.forEachIndexed { index, offset ->
            if (index % pointStep == 0) {
                drawCircle(
                    color = primary.copy(alpha = 0.35f * reveal),
                    radius = 2.dp.toPx(),
                    center = offset,
                )
            }
        }

        val maxLabel = formatAxisPower(maxW)
        drawText(
            textMeasurer = textMeasurer,
            text = maxLabel,
            style = labelStyle,
            topLeft = Offset(leftPad + chartW + 6.dp.toPx(), 2f),
        )

        timeIndices.forEachIndexed { slot, index ->
            val timeText = LocalDateTime
                .ofInstant(Instant.ofEpochMilli(visible[index].timeMillis), zoneId)
                .format(timeFormat)
            val measured = textMeasurer.measure(AnnotatedString(timeText), style = labelStyle)
            val textX = when (slot) {
                0 -> leftPad
                timeIndices.size - 1 -> size.width - rightPad - measured.size.width
                else -> xAt(index) - measured.size.width / 2
            }
            drawText(
                textMeasurer = textMeasurer,
                text = timeText,
                style = labelStyle,
                topLeft = Offset(textX, baselineY + 6.dp.toPx()),
            )
        }

        val lastIndex = visible.size - 1
        val lastPos = pointsPos[lastIndex]
        drawCircle(
            color = primary.copy(alpha = reveal),
            radius = 4.dp.toPx(),
            center = lastPos,
        )
        drawCircle(
            color = primary.copy(alpha = haloAlpha * reveal),
            radius = haloSize.dp.toPx(),
            center = lastPos,
            style = Stroke(width = 1.dp.toPx()),
        )

        val current = formatPower(visible[lastIndex].powerW)
        val currentStyle = labelStyle.copy(
            color = primary,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        )
        val currentMeasured = textMeasurer.measure(AnnotatedString(current), style = currentStyle)
        val pillPadX = 6.dp.toPx()
        val pillPadY = 3.dp.toPx()
        val pillW = currentMeasured.size.width + pillPadX * 2
        val pillH = currentMeasured.size.height + pillPadY * 2
        val pillX = (lastPos.x - pillW / 2).coerceIn(leftPad, leftPad + chartW - pillW)
        val aboveY = lastPos.y - pillH - 8.dp.toPx()
        val pillY = if (aboveY >= topPad) aboveY else (lastPos.y + 8.dp.toPx()).coerceAtMost(baselineY - pillH)
        drawRoundRect(
            color = primary.copy(alpha = 0.12f),
            topLeft = Offset(pillX, pillY),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(8.dp.toPx()),
        )
        drawRoundRect(
            color = primary.copy(alpha = 0.3f),
            topLeft = Offset(pillX, pillY),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(8.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )
        drawText(
            textMeasurer = textMeasurer,
            text = current,
            style = currentStyle,
            topLeft = Offset(pillX + pillPadX, pillY + pillPadY),
        )
    }
}

private fun buildSmoothPath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    for (i in 0 until points.size - 1) {
        val p0 = points.getOrElse(i - 1) { points[i] }
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points.getOrElse(i + 2) { p2 }
        val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
        val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
        cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
}

private fun formatAxisPower(watts: Double): String = when {
    watts >= 1_000.0 && watts % 1000.0 == 0.0 -> "${(watts / 1000).roundToInt()}k"
    watts >= 1_000.0 -> String.format(Locale.US, "%.1fk", watts / 1000.0)
    else -> "${watts.roundToInt()}"
}

private fun nextNiceMax(value: Double): Double {
    if (value <= 0) return 100.0
    val rounded = 10.0.pow(floor(log10(value)))
    val normalized = value / rounded
    val nice = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * rounded
}

private const val MAX_POINTS = 150
