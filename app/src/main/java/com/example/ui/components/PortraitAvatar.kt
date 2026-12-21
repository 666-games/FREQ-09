package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

fun portraitResForKey(key: String): Int = when (key.lowercase()) {
    "medic" -> R.drawable.img_portrait_medic_1797884990401
    "assault" -> R.drawable.img_portrait_assault_1797884990955
    "scout" -> R.drawable.img_portrait_scout_1797884991732
    else -> R.drawable.img_portrait_veteran_1797884990233
}

private val amberTintMatrix = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.95f, 0.2f, 0f, 0f, 0f,
            0.35f, 0.72f, 0f, 0f, 0f,
            0.05f, 0.08f, 0.42f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

@Composable
fun PortraitAvatar(
    portraitKey: String,
    callsign: String,
    size: Dp = 52.dp,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, borderColor)
    ) {
        Image(
            painter = painterResource(id = portraitResForKey(portraitKey)),
            contentDescription = "Фото бойца $callsign",
            contentScale = ContentScale.Crop,
            colorFilter = amberTintMatrix,
            modifier = Modifier.fillMaxSize()
        )
    }
}

fun formatRemainingRest(restUntilEpochMs: Long, nowEpochMs: Long): String {
    val leftSec = ((restUntilEpochMs - nowEpochMs) / 1000L).coerceAtLeast(0L)
    if (leftSec <= 0L) return "0с"
    val min = leftSec / 60L
    val sec = leftSec % 60L
    return if (min > 0L) "${min}м ${sec}с" else "${sec}с"
}
