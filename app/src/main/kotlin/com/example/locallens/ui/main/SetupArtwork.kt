package com.example.locallens.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.locallens.R
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperMotion
import com.example.locallens.ui.theme.PillShape
import com.example.locallens.ui.theme.motionEnabled

@Composable
internal fun WelcomeArtwork(height: Dp) {
  val motion = motionEnabled()
  var focused by remember { mutableStateOf(!motion) }
  LaunchedEffect(Unit) { focused = true }
  val progress by animateFloatAsState(if (focused) 1f else 0f, PaperMotion.settle, label = "Photo focus")

  Box(Modifier.fillMaxWidth().height(height).clipToBounds().background(Ink)) {
    Image(
      painterResource(R.drawable.welcome_umbrella),
      contentDescription = "A white umbrella crossing a wet street",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize().graphicsLayer {
        val focus = if (motion) progress else if (focused) 1f else 0f
        scaleX = 1f + .1f * focus
        scaleY = scaleX
      },
    )
    Box(
      Modifier.fillMaxSize().background(
        Brush.verticalGradient(
          0f to Color.Black.copy(alpha = .67f),
          .34f to Color.Transparent,
          .66f to Color.Transparent,
          1f to Color.Black.copy(alpha = .66f),
        ),
      ),
    )
    Text(
      "seeq",
      color = Paper,
      style = MaterialTheme.typography.headlineSmall,
      modifier = Modifier.align(Alignment.TopStart).padding(horizontal = 24.dp, vertical = 16.dp),
    )
    Canvas(Modifier.fillMaxSize()) {
      val focus = if (motion) progress else if (focused) 1f else 0f
      val cropHeight = maxOf(size.height, size.width * 1.5f) * (1f + .1f * focus)
      val center = Offset(size.width * .5f, size.height * .5f - cropHeight * .071f)
      val half = size.width * (.23f - .081f * focus)
      val tip = 12.dp.toPx().coerceAtMost(half / 2)
      for (horizontal in listOf(-1, 1)) {
        for (vertical in listOf(-1, 1)) {
          val corner = center + Offset(horizontal * half, vertical * half)
          val ink = Paper.copy(alpha = .38f + .57f * focus)
          drawLine(ink, corner, corner - Offset(horizontal * tip, 0f), 1.6.dp.toPx(), StrokeCap.Round)
          drawLine(ink, corner, corner - Offset(0f, vertical * tip), 1.6.dp.toPx(), StrokeCap.Round)
        }
      }
    }
    Row(
      modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 18.dp, vertical = 18.dp)
        .clip(PillShape).background(Paper).clickable(
          role = Role.Button,
          onClickLabel = if (focused) "Widen sample photo" else "Focus on sample photo",
        ) { focused = !focused }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
      Canvas(Modifier.size(16.dp)) {
        val lens = Offset(size.width * .40f, size.height * .40f)
        drawCircle(Ink, size.width * .28f, lens, style = Stroke(1.5.dp.toPx()))
        drawLine(Ink, Offset(size.width * .63f, size.height * .63f),
          Offset(size.width * .86f, size.height * .86f), 1.5.dp.toPx(), StrokeCap.Round)
      }
      Text("white umbrella in the rain", style = MaterialTheme.typography.labelLarge, color = Ink)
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
