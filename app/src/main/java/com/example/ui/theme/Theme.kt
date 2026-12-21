package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AmberCrtColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = SignalOnPrimary,
    primaryContainer = CrtPanelHighlight,
    onPrimaryContainer = AmberBright,
    secondary = AmberMuted,
    onSecondary = SignalOnPrimary,
    secondaryContainer = CrtPanelRaised,
    onSecondaryContainer = AmberBright,
    tertiary = SignalOk,
    onTertiary = SignalOnPrimary,
    tertiaryContainer = SignalOkBg,
    onTertiaryContainer = SignalOk,
    background = CrtVoid,
    onBackground = AmberPrimary,
    surface = CrtPanel,
    onSurface = AmberPrimary,
    surfaceVariant = CrtPanelRaised,
    onSurfaceVariant = AmberMuted,
    surfaceContainerLowest = CrtVoid,
    surfaceContainerLow = CrtPanel,
    surfaceContainer = CrtPanelRaised,
    surfaceContainerHigh = CrtPanelHighlight,
    surfaceContainerHighest = CrtPanelHighlight,
    outline = AmberBorder,
    outlineVariant = AmberDim,
    error = SignalAlert,
    onError = SignalOnPrimary,
    errorContainer = SignalAlertBg,
    onErrorContainer = SignalAlert
)

private val TerminalShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp)
)

@Composable
fun FreqNineTheme(
    fontScaleFactor: Float = 1.0f,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AmberCrtColorScheme,
        typography = buildTerminalTypography(fontScaleFactor),
        shapes = TerminalShapes,
        content = content
    )
}
