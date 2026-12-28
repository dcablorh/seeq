package com.example.locallens.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import com.example.locallens.R
import kotlinx.coroutines.delay

internal enum class EyeMode { Still, Welcome, Gaze, Searching, Indexing, Success }

/** Two original optical-glass vector layers; no animated bitmap or network assets needed. */
@Composable
internal fun EyeMark(
  modifier: Modifier = Modifier,
  mode: EyeMode = EyeMode.Still,
  gaze: Float = 0f,
) {
  val motion = motionEnabled()
  val gazePosition by animateFloatAsState(
    if (mode == EyeMode.Gaze) gaze.coerceIn(-1f, 1f) * .045f else 0f,
    if (motion) PaperMotion.settle else snap(), label = "Eye gaze",
  )
  val blink = remember { Animatable(1f) }
  LaunchedEffect(mode, motion) {
    blink.snapTo(1f)
    if (motion && mode == EyeMode.Welcome) {
      delay(450)
      blink.animateTo(.16f, tween(100))
      blink.animateTo(1f, tween(170))
    }
    if (motion && mode == EyeMode.Success) {
      blink.animateTo(.82f, tween(100))
      blink.animateTo(1f, PaperMotion.settle)
    }
  }
  val activity = if (motion && (mode == EyeMode.Searching || mode == EyeMode.Indexing)) {
    val transition = rememberInfiniteTransition(label = "Eye activity")
    transition.animateFloat(
      initialValue = -1f, targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(if (mode == EyeMode.Searching) 660 else 1050), RepeatMode.Reverse),
      label = "Eye focus",
    )
  } else null
  // Static marks and reduced-motion states never start an infinite animation.
  Box(modifier.graphicsLayer { scaleY = if (motion) blink.value else 1f }) {
    Image(painterResource(R.drawable.seeq_eye_outline), contentDescription = null, modifier = Modifier.fillMaxSize())
    Image(
      painterResource(R.drawable.seeq_eye_iris), contentDescription = null,
      modifier = Modifier.fillMaxSize().graphicsLayer {
        val wave = activity?.value ?: 0f
        translationX = size.width * (gazePosition + if (mode == EyeMode.Searching) .045f * wave else 0f)
        val scale = if (mode == EyeMode.Indexing && motion) 1f + .075f * wave else 1f
        scaleX = scale
        scaleY = scale
      },
    )
  }
}
