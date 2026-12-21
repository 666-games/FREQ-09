package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// JetBrains Mono & IBM Plex Mono — для латиницы, частот, цифр и заголовков кода
val JetBrainsLatinMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal)
)

val IbmPlexLatinMono = FontFamily(
    Font(R.font.ibm_plex_mono, FontWeight.Normal)
)

// Основное моноширинное семейство для кириллицы и псевдографики с ровной шириной глифов
val TerminalMono = FontFamily.Monospace

fun buildTerminalTypography(scaleFactor: Float): Typography = Typography(
    displaySmall = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Bold,
        fontSize = (22f * scaleFactor).sp,
        lineHeight = (26f * scaleFactor).sp,
        letterSpacing = 0.8.sp
    ),
    titleLarge = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Bold,
        fontSize = (18f * scaleFactor).sp,
        lineHeight = (22f * scaleFactor).sp,
        letterSpacing = 0.6.sp
    ),
    titleMedium = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Bold,
        fontSize = (15f * scaleFactor).sp,
        lineHeight = (20f * scaleFactor).sp,
        letterSpacing = 0.5.sp
    ),
    titleSmall = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.SemiBold,
        fontSize = (13f * scaleFactor).sp,
        lineHeight = (18f * scaleFactor).sp,
        letterSpacing = 0.4.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Normal,
        fontSize = (14f * scaleFactor).sp,
        lineHeight = (20f * scaleFactor).sp,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Normal,
        fontSize = (12.5f * scaleFactor).sp,
        lineHeight = (17.5f * scaleFactor).sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Normal,
        fontSize = (11f * scaleFactor).sp,
        lineHeight = (15f * scaleFactor).sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Bold,
        fontSize = (13f * scaleFactor).sp,
        lineHeight = (16f * scaleFactor).sp,
        letterSpacing = 0.6.sp
    ),
    labelMedium = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Medium,
        fontSize = (11f * scaleFactor).sp,
        lineHeight = (14f * scaleFactor).sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = TerminalMono,
        fontWeight = FontWeight.Medium,
        fontSize = (10f * scaleFactor).sp,
        lineHeight = (13f * scaleFactor).sp,
        letterSpacing = 0.4.sp
    )
)
