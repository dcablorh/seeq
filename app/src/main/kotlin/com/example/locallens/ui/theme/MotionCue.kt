package com.example.locallens.ui.theme

import kotlin.math.sin

/** Small role-based motion grammar: orient, guide attention, and acknowledge real completion. */
internal enum class MotionCue(val durationMs: Int, val entryScale: Float, val entryAlpha: Float) {
  Navigate(310, 0.994f, 0.82f),
  Focus(285, 0.982f, 0.78f),
  Receipt(380, 0.94f, 0.81f),
}

internal data class PaperPose(val travelFraction: Float, val scale: Float, val alpha: Float)

internal fun paperPose(cue: MotionCue, progress: Float, enabled: Boolean): PaperPose {
  if (!enabled) return PaperPose(0f, 1f, 1f)
  val fraction = progress.coerceIn(0f, 1f)
  val startWeight = 1f - fraction
  val lift = if (cue == MotionCue.Receipt) 0.033f * sin(fraction * Math.PI).toFloat() else 0f
  return PaperPose(startWeight, 1f - (1f - cue.entryScale) * startWeight + lift,
    1f - (1f - cue.entryAlpha) * startWeight)
}
