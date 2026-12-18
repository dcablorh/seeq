package com.example.locallens.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

internal object PaperMotion {
  const val PaneMs = 210
  const val CardMs = 220
  val arrive get() = tween<Float>(PaneMs, easing = CubicBezierEasing(.19f, 1f, .22f, 1f))
  val settle get() = spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
}

@Composable
internal fun motionEnabled(): Boolean =
  (rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f) > 0f

/**
 * Only the current surface participates in layout, focus, and hit testing. Keep the animation in
 * the layer so a transition never composes a second image grid or a second set of action buttons.
 */
@Composable
internal fun PaperArrival(
  transitionKey: Any,
  travel: Dp,
  modifier: Modifier = Modifier,
  horizontal: Boolean = false,
  cue: MotionCue = MotionCue.Navigate,
  content: @Composable () -> Unit,
) {
  val enabled = motionEnabled()
  val arrival = remember(transitionKey, cue) { Animatable(if (enabled) 0f else 1f) }
  val distance = with(LocalDensity.current) { travel.toPx() }
  LaunchedEffect(arrival, enabled) {
    if (enabled) arrival.animateTo(1f, tween(cue.durationMs, easing = CubicBezierEasing(.19f, 1f, .22f, 1f))) else arrival.snapTo(1f)
  }
  Box(modifier.graphicsLayer {
    val pose = paperPose(cue, arrival.value, enabled)
    alpha = pose.alpha
    scaleX = pose.scale
    scaleY = pose.scale
    if (horizontal) translationX = distance * pose.travelFraction else translationY = distance * pose.travelFraction
  }) { content() }
}
