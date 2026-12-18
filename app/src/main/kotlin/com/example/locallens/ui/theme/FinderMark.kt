package com.example.locallens.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** Seeq's aperture mark: four focus corners around a photo or an animated completion check. */
@Composable
internal fun FinderMark(modifier: Modifier = Modifier, tint: Color = HighlightYellow, checked: Boolean = false) {
  val animate = motionEnabled() && checked
  val completion = remember(animate) { Animatable(if (animate) 0f else 1f) }
  LaunchedEffect(animate) {
    if (animate) completion.animateTo(1f, tween(360))
  }
  Canvas(
    modifier.size(48.dp).background(tint, CardShape).glass().clearAndSetSemantics {},
  ) {
    val u = size.minDimension / 48f
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
      drawLine(ActionBlue, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 1.8f * u, StrokeCap.Round)
    line(12f, 17f, 12f, 12f)
    line(12f, 12f, 17f, 12f)
    line(31f, 12f, 36f, 12f)
    line(36f, 12f, 36f, 17f)
    line(12f, 31f, 12f, 36f)
    line(12f, 36f, 17f, 36f)
    line(31f, 36f, 36f, 36f)
    line(36f, 36f, 36f, 31f)
    if (checked) {
      val first = (completion.value * 3f).coerceAtMost(1f)
      val second = ((completion.value * 3f - 1f) / 2f).coerceAtLeast(0f)
      line(18f, 24f, 18f + 4f * first, 24f + 4f * first)
      if (second > 0f) line(22f, 28f, 22f + 8f * second, 28f - 8f * second)
    } else {
      drawRoundRect(ActionBlue, topLeft = Offset(18f * u, 19f * u), size = Size(12f * u, 10f * u),
        cornerRadius = CornerRadius(2f * u), style = Stroke(1.4f * u))
      drawCircle(ActionBlue, radius = 1.5f * u, center = Offset(26f * u, 22f * u))
      line(19f, 27f, 22f, 24f)
      line(22f, 24f, 25f, 27f)
    }
  }
}
