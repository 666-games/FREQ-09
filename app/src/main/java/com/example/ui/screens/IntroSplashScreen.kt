package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val DeepBg = Color(0xFF080504)
private val DevilRed = Color(0xFFFF2424)
private val DevilBright = Color(0xFFFF5A3D)
private val DevilDark = Color(0xFF6B0909)
private val EmberAmber = Color(0xFFFFA630)

@Composable
fun IntroSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enterScale = remember { Animatable(0.78f) }
    val enterAlpha = remember { Animatable(0f) }
    val forkSlide = remember { Animatable(-1f) }
    val exitAlpha = remember { Animatable(1f) }

    val pulseTransition = rememberInfiniteTransition(label = "devil_pulse")
    val tailWag by pulseTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tail_wag"
    )
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val sparkPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spark_phase"
    )

    LaunchedEffect(Unit) {
        launch {
            enterAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
        launch {
            enterScale.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            forkSlide.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        }
        delay(1900L)
        exitAlpha.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(DeepBg)
            .semantics { contentDescription = "Заставка 666 games. Нажмите, чтобы пропустить." }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("intro_splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Мягкое багровое свечение + лёгкие искры на фоне
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DevilRed.copy(alpha = glowPulse * 0.65f),
                        DevilDark.copy(alpha = 0.25f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.48f),
                    radius = size.minDimension * 0.68f
                )
            )
            // Искры, поднимающиеся снизу
            val seeds = listOf(0.22f, 0.34f, 0.47f, 0.56f, 0.68f, 0.79f)
            seeds.forEachIndexed { idx, xFrac ->
                val p = (sparkPhase + idx * 0.17f) % 1f
                val x = size.width * xFrac + sin((p * 2 * PI + idx).toDouble()).toFloat() * 16f
                val y = size.height * (0.72f - p * 0.42f)
                val a = sin((p * PI).toDouble()).toFloat().coerceIn(0f, 1f) * 0.75f
                drawCircle(
                    color = if (idx % 2 == 0) DevilBright.copy(alpha = a) else EmberAmber.copy(alpha = a),
                    radius = if (idx % 2 == 0) 3.5f else 2.5f,
                    center = Offset(x, y)
                )
            }
            // Тонкие сканлайны в духе терминала
            val step = 6f
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.22f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5f
                )
                y += step
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                alpha = enterAlpha.value
                scaleX = enterScale.value
                scaleY = enterScale.value
            }
        ) {
            Box(
                modifier = Modifier.size(width = 290.dp, height = 210.dp),
                contentAlignment = Alignment.Center
            ) {
                // Рожки, хвост с пикой и вилы (трезубец)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.48f
                    val cy = h * 0.56f

                    // --- ВИЛЫ (трезубец) сбоку по диагонали ---
                    withTransform({
                        translate(left = -forkSlide.value * w * 0.22f, top = forkSlide.value * h * 0.14f)
                        rotate(degrees = 26f, pivot = Offset(w * 0.73f, h * 0.54f))
                    }) {
                        val fx = w * 0.74f
                        val shaftTop = h * 0.24f
                        val shaftBottom = h * 0.90f
                        // Ореол вил
                        drawLine(
                            color = DevilRed.copy(alpha = 0.35f),
                            start = Offset(fx, shaftTop),
                            end = Offset(fx, shaftBottom),
                            strokeWidth = 14f,
                            cap = StrokeCap.Round
                        )
                        // Древко
                        drawLine(
                            brush = Brush.verticalGradient(listOf(DevilBright, DevilRed, DevilDark)),
                            start = Offset(fx, shaftTop),
                            end = Offset(fx, shaftBottom),
                            strokeWidth = 6.5f,
                            cap = StrokeCap.Round
                        )
                        // Перекладина трезубца
                        val forkY = h * 0.28f
                        val prongSpan = w * 0.082f
                        val prongTop = h * 0.07f
                        val tridentPath = Path().apply {
                            // Левый зубец
                            moveTo(fx - prongSpan, prongTop + h * 0.03f)
                            cubicTo(
                                fx - prongSpan * 1.15f, forkY - h * 0.02f,
                                fx - prongSpan * 0.75f, forkY + h * 0.02f,
                                fx, forkY + h * 0.02f
                            )
                            // Правый зубец
                            cubicTo(
                                fx + prongSpan * 0.75f, forkY + h * 0.02f,
                                fx + prongSpan * 1.15f, forkY - h * 0.02f,
                                fx + prongSpan, prongTop + h * 0.03f
                            )
                        }
                        drawPath(
                            path = tridentPath,
                            color = DevilRed.copy(alpha = 0.35f),
                            style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = tridentPath,
                            brush = Brush.verticalGradient(listOf(DevilBright, DevilRed, DevilDark)),
                            style = Stroke(width = 6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        // Центральный зубец
                        drawLine(
                            brush = Brush.verticalGradient(listOf(DevilBright, DevilRed)),
                            start = Offset(fx, prongTop),
                            end = Offset(fx, forkY + h * 0.03f),
                            strokeWidth = 6.5f,
                            cap = StrokeCap.Round
                        )
                        // Острия зубцов
                        val tips = listOf(
                            Offset(fx - prongSpan, prongTop + h * 0.01f),
                            Offset(fx, prongTop - h * 0.03f),
                            Offset(fx + prongSpan, prongTop + h * 0.01f)
                        )
                        tips.forEachIndexed { idx, tip ->
                            val spear = Path().apply {
                                moveTo(tip.x, tip.y)
                                lineTo(tip.x - 6f, tip.y + if (idx == 1) 18f else 15f)
                                lineTo(tip.x + 6f, tip.y + if (idx == 1) 18f else 15f)
                                close()
                            }
                            drawPath(spear, color = DevilBright)
                        }
                    }

                    // --- ЛЕВЫЙ И ПРАВЫЙ РОЖКИ ---
                    val leftHorn = Path().apply {
                        moveTo(cx - w * 0.24f, h * 0.36f)
                        cubicTo(cx - w * 0.30f, h * 0.21f, cx - w * 0.24f, h * 0.09f, cx - w * 0.16f, h * 0.04f)
                        cubicTo(cx - w * 0.19f, h * 0.13f, cx - w * 0.17f, h * 0.24f, cx - w * 0.13f, h * 0.33f)
                        close()
                    }
                    val rightHorn = Path().apply {
                        moveTo(cx + w * 0.22f, h * 0.36f)
                        cubicTo(cx + w * 0.28f, h * 0.21f, cx + w * 0.22f, h * 0.09f, cx + w * 0.14f, h * 0.04f)
                        cubicTo(cx + w * 0.17f, h * 0.13f, cx + w * 0.15f, h * 0.24f, cx + w * 0.11f, h * 0.33f)
                        close()
                    }
                    val hornBrush = Brush.verticalGradient(
                        colors = listOf(DevilBright, DevilRed, DevilDark),
                        startY = h * 0.04f,
                        endY = h * 0.36f
                    )
                    // Ореол рожек
                    drawPath(leftHorn, color = DevilRed.copy(alpha = 0.28f), style = Stroke(width = 10f))
                    drawPath(rightHorn, color = DevilRed.copy(alpha = 0.28f), style = Stroke(width = 10f))
                    drawPath(leftHorn, brush = hornBrush)
                    drawPath(rightHorn, brush = hornBrush)
                    // Лёгкий блик на рожках
                    drawPath(
                        Path().apply {
                            moveTo(cx - w * 0.22f, h * 0.31f)
                            cubicTo(cx - w * 0.25f, h * 0.21f, cx - w * 0.22f, h * 0.12f, cx - w * 0.17f, h * 0.07f)
                        },
                        color = EmberAmber.copy(alpha = 0.55f),
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )
                    drawPath(
                        Path().apply {
                            moveTo(cx + w * 0.20f, h * 0.31f)
                            cubicTo(cx + w * 0.23f, h * 0.21f, cx + w * 0.20f, h * 0.12f, cx + w * 0.15f, h * 0.07f)
                        },
                        color = EmberAmber.copy(alpha = 0.55f),
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )

                    // --- ИЗВИВАЮЩИЙСЯ ДЬЯВОЛЬСКИЙ ХВОСТ С ПИКОЙ ---
                    rotate(degrees = tailWag, pivot = Offset(cx + w * 0.06f, cy + h * 0.18f)) {
                        val tailPath = Path().apply {
                            moveTo(cx + w * 0.06f, cy + h * 0.16f)
                            cubicTo(
                                cx + w * 0.18f, cy + h * 0.34f,
                                cx - w * 0.08f, cy + h * 0.42f,
                                cx - w * 0.24f, cy + h * 0.31f
                            )
                            cubicTo(
                                cx - w * 0.34f, cy + h * 0.24f,
                                cx - w * 0.38f, cy + h * 0.14f,
                                cx - w * 0.34f, cy + h * 0.04f
                            )
                        }
                        drawPath(
                            path = tailPath,
                            color = DevilRed.copy(alpha = 0.32f),
                            style = Stroke(width = 14f, cap = StrokeCap.Round)
                        )
                        drawPath(
                            path = tailPath,
                            brush = Brush.horizontalGradient(listOf(DevilBright, DevilRed, DevilDark)),
                            style = Stroke(width = 6.5f, cap = StrokeCap.Round)
                        )
                        // Острый наконечник-пика на хвосте
                        val tipX = cx - w * 0.34f
                        val tipY = cy - h * 0.01f
                        val arrowPath = Path().apply {
                            moveTo(tipX, tipY)
                            lineTo(tipX - 18f, tipY + 26f)
                            lineTo(tipX - 2f, tipY + 19f)
                            lineTo(tipX + 14f, tipY + 28f)
                            close()
                        }
                        drawPath(arrowPath, color = DevilRed)
                        drawPath(arrowPath, color = DevilBright, style = Stroke(width = 1.8f, join = StrokeJoin.Round))
                    }
                }

                // Крупная неоновая цифра 666 поверх основания рожек
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "666",
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 84.sp,
                            letterSpacing = (-2).sp,
                            color = DevilRed.copy(alpha = 0.38f)
                        ),
                        modifier = Modifier.graphicsLayer {
                            scaleX = 1.045f
                            scaleY = 1.045f
                        }
                    )
                    Text(
                        text = "666",
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 84.sp,
                            letterSpacing = (-2).sp,
                            color = DevilBright
                        )
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.width(34.dp).height(2.dp).background(DevilRed.copy(alpha = 0.8f)))
                Text(
                    text = "GAMES",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        letterSpacing = 9.sp,
                        color = EmberAmber
                    )
                )
                Box(modifier = Modifier.width(34.dp).height(2.dp).background(DevilRed.copy(alpha = 0.8f)))
            }
        }
    }
}
