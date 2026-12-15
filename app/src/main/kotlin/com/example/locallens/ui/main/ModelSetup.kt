package com.example.locallens.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.QuietButton
import com.example.locallens.ui.theme.SetupPage

@Composable
fun ModelSetupScreen(
  viewModel: MainViewModel,
  state: ModelState,
  onBack: (() -> Unit)? = null,
  onOpenCleanup: (() -> Unit)? = null,
  onOpenText: (() -> Unit)? = null,
) {
  PaperArrival(state::class, 6.dp, Modifier.fillMaxSize()) {
    ModelSetup(state, onBack, viewModel::downloadModel, onOpenCleanup, onOpenText)
  }
}

@Composable
private fun ModelSetup(
  state: ModelState,
  onBack: (() -> Unit)?,
  onDownload: () -> Unit,
  onOpenCleanup: (() -> Unit)?,
  onOpenText: (() -> Unit)?,
) {
  val body = MaterialTheme.typography.bodyLarge
  val status = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
  val headline = when (state) {
    is ModelState.Downloading -> "Getting Search ready"
    is ModelState.Failed -> "Search setup paused"
    ModelState.Ready -> "Search is ready"
    ModelState.Missing -> "Search without a connection."
  }
  SetupPage(
    label = "Offline Search",
    headline = headline,
    onBack = onBack,
    actions = {
      when (state) {
        is ModelState.Failed -> InkButton("Try again", onClick = onDownload, modifier = Modifier.fillMaxWidth())
        ModelState.Missing -> InkButton("Set up Search", onClick = onDownload, modifier = Modifier.fillMaxWidth())
        is ModelState.Downloading, ModelState.Ready -> Unit
      }
      if (onOpenText != null && state != ModelState.Ready) {
        QuietButton("Turn on Text in photos", onClick = onOpenText, modifier = Modifier.fillMaxWidth())
      }
      if (onOpenCleanup != null && state != ModelState.Ready) {
        QuietButton("Open Clean up", onClick = onOpenCleanup, modifier = Modifier.fillMaxWidth())
      }
    },
  ) {
    when (state) {
      is ModelState.Downloading -> {
        val fraction = state.fraction?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        Text("This only happens once. Your photos stay on this device.", style = body, color = Ink)
        SearchPreparation(fraction, active = true)
        if (fraction != null) {
          Text("${(fraction * 100).toInt()}% ready", style = MaterialTheme.typography.labelLarge, color = Ink)
        } else {
          Text("Preparing offline Search", style = body, modifier = status)
        }
        if (onOpenCleanup != null) {
          Text("You can use Clean up while Search gets ready.", style = body, color = Ink.copy(alpha = .72f))
        }
      }
      is ModelState.Failed -> {
        Text("Check your connection and try again. You can still use Clean up.", style = body, color = Ink, modifier = status)
      }
      ModelState.Ready -> Text("Opening your photo library.", style = body, modifier = status)
      ModelState.Missing -> {
        Text("A one-time download of about 155 MB lets you find photos by description, even offline.", style = body, color = Ink)
        if (onOpenText != null) Text("Or index Latin-script text locally without downloading the visual model. You can clear the text index anytime.", style = body, color = Ink)
        SearchPreparation(fraction = null, active = false)
        Text("Use Wi-Fi if available.", style = body, color = Ink.copy(alpha = .72f))
      }
    }
  }
}
