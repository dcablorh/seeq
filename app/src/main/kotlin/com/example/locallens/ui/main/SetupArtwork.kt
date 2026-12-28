package com.example.locallens.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import com.example.locallens.ui.theme.EyeMark
import com.example.locallens.ui.theme.EyeMode
import kotlinx.coroutines.delay
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.locallens.R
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
  var visible by remember { mutableStateOf(!motion) }
  LaunchedEffect(Unit) { visible = true }
  val scale by animateFloatAsState(if (visible) 1f else 1.06f, PaperMotion.settle, label = "Eye arrival")
  val blink = remember { Animatable(1f) }
  LaunchedEffect(motion) {
    blink.snapTo(1f)
    if (motion) {
      delay(600)
      blink.animateTo(.12f, tween(110))
      blink.animateTo(1f, tween(180))
    }
  }
  Box(
    Modifier.fillMaxWidth().height(height).clip(CardShape).background(Color(0xFFDAF2FB))
      .border(1.dp, Hairline, CardShape),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(R.drawable.seeq_logo_glass),
      contentDescription = null,
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize().graphicsLayer {
        scaleX = scale
        scaleY = scale * (if (motion) blink.value else 1f)
      },
    )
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
    contentAlignment = Alignment.Center,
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
        drawArc(ActionBlue, -90f + (rotation?.value ?: 0f), sweep, false,
          topLeft = Offset(inset, inset), size = bounds, style = stroke)
      }
    }
    EyeMark(Modifier.size(98.dp), if (active) EyeMode.Indexing else EyeMode.Still)
  }
}
