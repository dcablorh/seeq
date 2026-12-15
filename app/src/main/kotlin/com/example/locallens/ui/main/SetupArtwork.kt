package com.example.locallens.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.locallens.ui.theme.ActionBlue
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.HighlightYellow
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.PeachNote
import com.example.locallens.ui.theme.SkyTint
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperMotion
import com.example.locallens.ui.theme.motionEnabled

@Composable
internal fun WelcomeArtwork(height: Dp) {
  val motion = motionEnabled()
  var focused by remember { mutableStateOf(!motion) }
  LaunchedEffect(Unit) { focused = true }
  val progress by animateFloatAsState(if (focused) 1f else 0f, PaperMotion.settle, label = "Photo card focus")
  Box(
    Modifier.fillMaxWidth().height(height).clip(CardShape).background(SkyTint)
      .border(1.dp, Hairline, CardShape),
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val focus = if (motion) progress else if (focused) 1f else 0f
      val w = size.width
      val h = size.height
      val center = Offset(w * .50f, h * .40f)
      val side = minOf(w * .33f, h * .56f)
      val radius = CornerRadius(8.dp.toPx())
      val border = Stroke(1.35.dp.toPx())
      fun card(color: Color, offset: Offset, rotation: Float) {
        rotate(rotation, offset + Offset(side * .5f, side * .5f)) {
          drawRoundRect(color, offset, Size(side, side), radius)
          drawRoundRect(Ink, offset, Size(side, side), radius, style = border)
        }
      }
      card(HighlightYellow, center - Offset(side * 1.04f, side * .43f), -15f + 5f * focus)
      card(PeachNote, center - Offset(side * -.07f, side * .39f), 13f - 4f * focus)
      val front = center - Offset(side * .5f, side * (.47f + .06f * focus))
      card(Paper, front, 0f)
      val margin = side * .10f
      val picture = front + Offset(margin, margin)
      val width = side - 2 * margin
      val pictureHeight = side * .65f
      drawRoundRect(SkyTint, picture, Size(width, pictureHeight), CornerRadius(4.dp.toPx()))
      drawCircle(HighlightYellow, side * .096f, picture + Offset(width * .69f, pictureHeight * .28f))
      val ridge = androidx.compose.ui.graphics.Path().apply {
        moveTo(picture.x, picture.y + pictureHeight)
        lineTo(picture.x + width * .28f, picture.y + pictureHeight * .31f)
        lineTo(picture.x + width * .56f, picture.y + pictureHeight * .78f)
        lineTo(picture.x + width * .74f, picture.y + pictureHeight * .56f)
        lineTo(picture.x + width, picture.y + pictureHeight)
        close()
      }
      drawPath(ridge, ActionBlue)
      val lens = center + Offset(side * .64f, side * .48f)
      drawCircle(Paper, side * .19f, lens)
      drawCircle(ActionBlue, side * .19f, lens, style = Stroke(2.5.dp.toPx()))
      drawLine(ActionBlue, lens + Offset(side * .13f, side * .13f),
        lens + Offset(side * .30f, side * .30f), 3.dp.toPx(), StrokeCap.Round)
    }
    Row(
      modifier = Modifier.align(Alignment.BottomCenter)
        .padding(horizontal = 12.dp, vertical = 12.dp)
        .clip(CardShape).background(Paper)
        .border(1.dp, Hairline, CardShape)
        .clickable(role = Role.Button,
          onClickLabel = if (focused) "Reset the sample photo cards" else "Bring the sample photo forward",
        ) { focused = !focused }.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Try the finder", style = MaterialTheme.typography.labelLarge, color = ActionBlue)
    }
  }
}

@Composable
internal fun SearchPreparation(fraction: Float?, active: Boolean) {
  val motion = motionEnabled()
  val progress by animateFloatAsState(fraction ?: 0f, PaperMotion.settle, label = "Search preparation")
  val indeterminate = active && fraction == null
  val rotation = if (indeterminate && motion) {
    val transition = rememberInfiniteTransition(label = "Finding focus")
    transition.animateFloat(
      initialValue = 0f, targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(1260, easing = LinearEasing)),
      label = "Focus rotation",
    )
  } else null
  val background = Ink.copy(alpha = .12f)
  Box(
    Modifier.fillMaxWidth().height(150.dp),
    contentAlignment = Alignment.CenterStart,
  ) {
    Canvas(Modifier.size(132.dp).semantics {
      if (active) {
        progressBarRangeInfo = if (fraction == null) ProgressBarRangeInfo.Indeterminate
        else ProgressBarRangeInfo(fraction, 0f..1f)
      }
    }) {
      val sweep = when {
        !active -> 360f
        indeterminate -> if (motion) 72f else 0f
        else -> (if (motion) progress else fraction ?: 0f) * 360f
      }
      val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
      val inset = 6.dp.toPx()
      val bounds = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset)
      drawArc(background, -90f, 360f, false, topLeft = Offset(inset, inset), size = bounds, style = stroke)
      if (sweep > 0f) {
        drawArc(Ink, -90f + (rotation?.value ?: 0f), sweep, false,
          topLeft = Offset(inset, inset), size = bounds, style = stroke)
      }
      val cornerDistance = 22.dp.toPx()
      val tip = 8.dp.toPx()
      for (horizontal in listOf(-1, 1)) {
        for (vertical in listOf(-1, 1)) {
          val corner = center + Offset(horizontal * cornerDistance, vertical * cornerDistance)
          drawLine(Ink, corner, corner - Offset(horizontal * tip, 0f), 2.dp.toPx(), StrokeCap.Round)
          drawLine(Ink, corner, corner - Offset(0f, vertical * tip), 2.dp.toPx(), StrokeCap.Round)
        }
      }
      drawCircle(Ink, radius = 9.dp.toPx(), style = stroke)
    }
  }
}
