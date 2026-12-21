package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.db.MissionNodeEntity
import com.example.data.model.NodeType
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberDim
import com.example.ui.theme.SignalAlert
import com.example.ui.theme.SignalOk
import com.example.ui.theme.SignalStress
import kotlin.math.sin

/**
 * Оверлей CRT-монитора: статические кэшированные сканлайны и виньетка (drawWithCache),
 * чтобы не перерисовывать сотни линий каждый кадр и не нагружать эмулятор/браузер.
 */
@Composable
fun CrtOverlay(
    scanlinesEnabled: Boolean,
    flickerEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!scanlinesEnabled && !flickerEnabled) return

    val glow = MaterialTheme.colorScheme.primary
    val voidColor = MaterialTheme.colorScheme.background

    Box(modifier = modifier.fillMaxSize()) {
        if (scanlinesEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val stepPx = 4.dp.toPx()
                        val strokePx = 1.dp.toPx()
                        val scanColor = Color.Black.copy(alpha = 0.20f)
                        val vignette = Brush.radialGradient(
                            colors = listOf(Color.Transparent, voidColor.copy(alpha = 0.34f)),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = maxOf(size.width, size.height) * 0.75f
                        )
                        onDrawBehind {
                            var y = 0f
                            while (y < size.height) {
                                drawLine(
                                    color = scanColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = strokePx
                                )
                                y += stepPx
                            }
                            drawRect(brush = vignette)
                        }
                    }
            )
        }

        if (flickerEnabled) {
            val infiniteTransition = rememberInfiniteTransition(label = "crt")
            val flickerAlpha by infiniteTransition.animateFloat(
                initialValue = 0.0f,
                targetValue = 0.025f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 3200, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "crtFlicker"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = flickerAlpha }
                    .background(glow)
            )
        }
    }
}

/**
 * Строгая TUI-рамка в стиле псевдографики терминала с заголовком на верхней линии.
 */
@Composable
fun TuiFrame(
    title: String,
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    titleColor: Color = MaterialTheme.colorScheme.primary,
    contentPadding: Dp = 10.dp,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, borderColor)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "┌─ $title",
                style = MaterialTheme.typography.labelMedium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (trailing != null) {
                Spacer(Modifier.width(6.dp))
                trailing()
            }
        }
        androidx.compose.material3.Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 1.dp, color = borderColor),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * ASCII-полоска прогресса вида [████░░]
 */
@Composable
fun AsciiBar(
    value: Int,
    max: Int = 100,
    segments: Int = 6,
    fillColor: Color = MaterialTheme.colorScheme.primary
) {
    val ratio = (value.toFloat() / max.coerceAtLeast(1)).coerceIn(0f, 1f)
    val filled = (ratio * segments).toInt().coerceIn(0, segments)
    val bar = "█".repeat(filled) + "░".repeat(segments - filled)
    Text(
        text = "[$bar]",
        style = MaterialTheme.typography.labelSmall,
        color = fillColor
    )
}

/**
 * Живой график ЭКГ в Canvas (лёгкая геометрия без перекомпозиций родителя).
 */
@Composable
fun EcgWaveform(
    bpm: Int,
    stress: Int,
    isAlive: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ecg")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (!isAlive) 2400 else (60_000 / bpm.coerceIn(55, 180)).coerceIn(600, 1400),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ecgPhase"
    )

    val lineColor = when {
        !isAlive -> SignalAlert
        stress >= 70 -> SignalAlert
        stress >= 42 -> SignalStress
        else -> SignalOk
    }

    val desc = if (isAlive) "Пульс $bpm ударов в минуту" else "Биосигнал отсутствует"

    Canvas(
        modifier = modifier
            .height(24.dp)
            .semantics { contentDescription = desc }
    ) {
        val midY = size.height / 2f
        val phase = phaseState.value
        val path = Path()
        val steps = 28
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = t * size.width
            val y = if (!isAlive) {
                midY
            } else {
                val u = (t + phase) % 1f
                val pulse = when {
                    u in 0.10f..0.16f -> -0.25f * sin((u - 0.10f) / 0.06f * Math.PI).toFloat()
                    u in 0.22f..0.26f -> 0.28f
                    u in 0.26f..0.30f -> -0.92f
                    u in 0.30f..0.35f -> 0.46f
                    u in 0.44f..0.54f -> -0.18f * sin((u - 0.44f) / 0.10f * Math.PI).toFloat()
                    else -> 0f
                }
                val jitter = if (stress >= 55) sin(u * 36f) * 0.06f else 0f
                midY + (pulse + jitter) * (size.height * 0.44f)
            }
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawLine(
            color = lineColor.copy(alpha = 0.20f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

/**
 * Адаптивная ASCII-схема сектора с плавным миганием текущего узла в graphicsLayer.
 */
@Composable
fun AsciiSectorMap(
    nodes: List<MissionNodeEntity>,
    currentIndex: Int,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    val pulseState = rememberInfiniteTransition(label = "nodePulse").animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        nodes.forEachIndexed { idx, node ->
            val type = NodeType.entries.firstOrNull { it.name == node.nodeTypeName } ?: NodeType.TUNNEL
            val isCurrent = idx == currentIndex
            val token = when {
                isCurrent -> "[*]"
                node.hasBeacon && !node.visited -> "[!]"
                else -> "[${type.code}]"
            }
            val color = when {
                isCurrent -> AmberBright
                node.hasBeacon && !node.visited -> SignalAlert
                node.visited -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> AmberDim
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = if (isCurrent) {
                    Modifier.graphicsLayer { alpha = pulseState.value }
                } else Modifier
            ) {
                Text(
                    text = token,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = color
                )
                Text(
                    text = when {
                        isCurrent -> "▲"
                        node.hasBeacon -> "♦"
                        else -> " "
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCurrent) AmberBright else SignalAlert
                )
            }
            if (idx < nodes.lastIndex) {
                Text(
                    text = if (idx < currentIndex) "══" else "──",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx < currentIndex) MaterialTheme.colorScheme.primary else AmberDim,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
fun TerminalBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = "[$text]",
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier
    )
}

@Composable
fun BlinkingCursor(color: Color = MaterialTheme.colorScheme.primary) {
    val alphaState = rememberInfiniteTransition(label = "cursor").animateFloat(
        initialValue = 1f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "cursorAlpha"
    )
    Text(
        text = "█",
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier.graphicsLayer { alpha = alphaState.value }
    )
}
