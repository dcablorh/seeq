package com.example.locallens.search

import com.example.locallens.data.ScoredPhoto
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlin.math.sqrt

private val shortScene = Regex("[A-Za-z][A-Za-z0-9 '’-]*[A-Za-z0-9]|[A-Za-z]")
private val alreadyContextual = Regex("^(?:(?:a|the|an) )?(?:photo|photos|image|images|picture|pictures|screenshot|screenshots) (?:of|showing|with)\\b")
private val whitespace = Regex("\\s+")

internal fun visualPrompt(text: String): String? {
  if (quotedSpans(text).isNotEmpty()) return null
  val scene = text.trim().trimEnd('.', '!', '?').replace(whitespace, " ")
  if (scene.length !in 1..80 || !shortScene.matches(scene)) return null
  val lower = scene.lowercase(Locale.ROOT)
  val words = scene.split(' ')
  if (words.size > 10 || alreadyContextual.containsMatchIn(lower)) return null
  // Singular one-word objects benefit from the article: “watch” can otherwise read as a verb.
  val article = when {
    words.size != 1 || lower.endsWith('s') -> ""
    lower.first() in "aeiou" -> "an "
    else -> "a "
  }
  return "a photo of $article$scene."
}

/** Query-only prompt ensemble. The stored photo embeddings and downloaded weights stay unchanged. */
internal suspend fun visualQueryVector(text: String, embed: suspend (String) -> FloatArray): FloatArray {
  val original = embed(text)
  val prompt = visualPrompt(text) ?: return original
  val contextual = try {
    embed(prompt)
  } catch (cancelled: CancellationException) {
    throw cancelled
  } catch (_: Exception) {
    // The raw vector is usable even if the optional second text pass is not.
    return original
  }
  if (contextual.size != original.size || contextual.any { !it.isFinite() }) return original
  val combined = FloatArray(original.size) { i -> original[i] * 0.5f + contextual[i] * 0.5f }
  val squaredNorm = combined.sumOf { it.toDouble() * it }
  if (!squaredNorm.isFinite() || squaredNorm <= 1e-12) return original
  val norm = sqrt(squaredNorm)
  return FloatArray(combined.size) { i -> (combined[i] / norm).toFloat() }
}

/**
 * CLIP cosine scores are relative similarities, not calibrated probabilities. Keep candidates
 * close to the best result. When scores are nearly flat, show a short list rather than 60
 * equally ambiguous matches. These conservative defaults need calibration on real galleries.
 */
internal fun strongestVisualMatches(ranked: List<ScoredPhoto>): List<ScoredPhoto> {
  val best = ranked.firstOrNull()?.score ?: return emptyList()
  if (!best.isFinite() || best <= 0f) return emptyList()
  val plausible = ranked.takeWhile { it.score.isFinite() && best - it.score <= 0.055f }
  return if (ranked.size >= 12 && best - ranked.last().score <= 0.012f) plausible.take(8) else plausible
}
