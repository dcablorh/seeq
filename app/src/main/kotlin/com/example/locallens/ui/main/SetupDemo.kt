package com.example.locallens.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.locallens.R
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.Mist
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PillShape
import com.example.locallens.ui.theme.motionEnabled
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun SetupDemo(privateLibrary: Boolean = false) {
  val enabled = motionEnabled()
  val pose = remember { Animatable(0f) }
  var review by remember { mutableStateOf(false) }
  LaunchedEffect(enabled, privateLibrary) {
    review = false
    pose.snapTo(0f)
    if (!enabled) return@LaunchedEffect
    repeat(if (privateLibrary) 1 else 2) { scene ->
      review = scene == 1
      pose.snapTo(0f)
      delay(500)
      pose.animateTo(1f, tween(durationMillis = 800))
      if (!privateLibrary && scene == 0) delay(1400)
    }
  }

  val photos = ImageBitmap.imageResource(R.drawable.setup_contact_sheet)
  BoxWithConstraints(
    Modifier.fillMaxWidth().height(220.dp).clip(CardShape).background(Ink)
      .clearAndSetSemantics {},
    contentAlignment = Alignment.Center,
  ) {
    val side = (maxWidth * .30f).coerceAtMost(116.dp)
    val positions = if (review) listOf(-.28f, .28f, 0f) else listOf(-.86f, .86f, 0f)
    val tiles = if (review) listOf(3, 1, 2) else listOf(1, 3, 0)
    for (index in positions.indices) {
      val front = index == 2
      DemoPhoto(photos, tiles[index], Modifier.size(side).graphicsLayer {
        val progress = if (enabled) pose.value else 1f
        val swipe = if (review && front) progress else 0f
        translationX = positions[index] * side.toPx() - swipe * side.toPx() * 1.7f
        translationY = if (front) -2.dp.toPx() else 12.dp.toPx()
        rotationZ = positions[index] * 8f - swipe * 13f
        val scale = if (front && !privateLibrary && !review) 1f + progress * .14f else 1f
        scaleX = scale
        scaleY = scale
        alpha = when {
          privateLibrary && !front -> 1f - progress * .68f
          review && front -> 1f - swipe
          !review && !front -> 1f - progress * .45f
          else -> 1f
        }
      })
    }
    Text(
      when {
        privateLibrary -> "Only the photos you choose"
        review -> if (pose.value > .9f) "Added to review queue" else "Swipe to queue"
        else -> "car at night"
      },
      modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
        .background(Paper, PillShape).padding(horizontal = 14.dp, vertical = 7.dp),
      style = MaterialTheme.typography.labelLarge,
      color = Ink,
    )
  }
}

@Composable
private fun DemoPhoto(photos: ImageBitmap, tile: Int, modifier: Modifier) {
  Canvas(modifier.clip(CardShape).border(1.dp, Hairline, CardShape)) {
    val tileSize = IntSize(photos.width / 2, photos.height / 2)
    drawImage(
      image = photos,
      srcOffset = IntOffset(tile % 2 * tileSize.width, tile / 2 * tileSize.height),
      srcSize = tileSize,
      dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
    )
  }
}

@Composable
internal fun SearchPreparation(fraction: Float?) {
  val enabled = motionEnabled()
  val reveal = remember { Animatable(0f) }
  val easedFraction by animateFloatAsState(fraction ?: 0f, label = "Preparing Search")
  LaunchedEffect(enabled, fraction != null) {
    if (enabled && fraction == null) {
      while (true) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(1800, easing = LinearEasing))
        delay(260)
      }
    }
  }
  val tiles = listOf(1, 2, 3, 0)
  val photos = ImageBitmap.imageResource(R.drawable.setup_contact_sheet)
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    BoxWithConstraints(
      Modifier.fillMaxWidth().height(144.dp).clip(CardShape).background(Mist).clearAndSetSemantics {},
      contentAlignment = Alignment.Center,
    ) {
      val side = (maxWidth * .23f).coerceAtMost(80.dp)
      tiles.forEachIndexed { index, tile ->
        DemoPhoto(photos, tile, Modifier.size(side).graphicsLayer {
          val progress = when {
            fraction != null -> if (enabled) easedFraction else fraction
            enabled -> reveal.value
            else -> .5f
          }
          translationX = (index - 1.5f) * side.toPx() * .87f
          rotationZ = (index - 1.5f) * 7f
          alpha = .3f + ((progress * tiles.size - index).coerceIn(0f, 1f) * .7f)
        })
      }
    }
  }
}
