package com.example.locallens.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// The look is a single light "paper" theme; there is no dark variant.
private val PaperColorScheme = lightColorScheme(
  primary = ActionBlue,
  onPrimary = Paper,
  primaryContainer = SkyTint,
  onPrimaryContainer = Ink,
  secondary = Graphite,
  onSecondary = Paper,
  background = Canvas,
  onBackground = Ink,
  surface = Paper,
  onSurface = Ink,
  surfaceVariant = Mist,
  onSurfaceVariant = Ink,
  outline = Hairline,
  outlineVariant = Hairline,
  error = ErrorRed,
)

private val NotebookShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(12.dp),
  extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun LocalLensTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = PaperColorScheme, typography = Typography, shapes = NotebookShapes, content = content)
}
