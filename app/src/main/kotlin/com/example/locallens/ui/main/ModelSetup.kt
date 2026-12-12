package com.example.locallens.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.locallens.ui.theme.ButtonShape
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.InfoRow
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.Mist
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.SetupPage
import com.example.locallens.ui.theme.motionEnabled

/** One-time setup for Search. Clean up does not use this model. */
@Composable
fun ModelSetupScreen(
  viewModel: MainViewModel,
  state: ModelState,
  setupStep: Int? = null,
  onOpenCleanup: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
    // The model downloads whether or not progress notifications are allowed.
    viewModel.downloadModel()
  }
  val onDownload = {
    val needsAsk = Build.VERSION.SDK_INT >= 33 &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
    if (needsAsk) notifications.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.downloadModel()
  }
  PaperArrival(state::class, 6.dp, Modifier.fillMaxSize()) {
    ModelSetup(state, setupStep, onDownload, onOpenCleanup)
  }
}

@Composable
private fun ModelSetup(
  state: ModelState,
  step: Int?,
  onDownload: () -> Unit,
  onOpenCleanup: (() -> Unit)?,
) {
  val body = MaterialTheme.typography.bodyLarge
  val statusModifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
  val headline = when (state) {
    is ModelState.Downloading -> "Downloading for Search"
    is ModelState.Failed -> "Download interrupted"
    ModelState.Ready -> "Search is ready"
    else -> "Set up photo search"
  }
  SetupPage(
    step = step,
    eyebrow = "SEARCH / ONE-TIME DOWNLOAD",
    headline = headline,
    actions = {
      when (state) {
        is ModelState.Failed -> InkButton("Retry download", onClick = onDownload, modifier = Modifier.fillMaxWidth())
        is ModelState.Downloading, ModelState.Ready -> Unit
        else -> InkButton("Download search model", onClick = onDownload, modifier = Modifier.fillMaxWidth())
      }
      if (onOpenCleanup != null) {
        OutlinedButton(
          onClick = onOpenCleanup,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          shape = ButtonShape,
        ) {
          Text("Open Clean up first", color = Ink)
        }
      }
    },
  ) {
    when (state) {
      is ModelState.Downloading -> {
        val fraction = state.fraction?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        Text(
          "You can use Clean up while the download runs. Search will work offline once it's ready.",
          style = body,
          color = Ink,
        )
        if (fraction != null) {
          LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
            color = Ink,
            trackColor = Mist,
          )
        } else if (motionEnabled()) {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Ink, trackColor = Mist)
        } else {
          Text("Preparing your download…", style = body, modifier = statusModifier)
        }
      }
      is ModelState.Failed -> {
        Text("Try again, or use Clean up without downloading anything.", style = body, color = Ink)
        Text(state.message, style = body, color = MaterialTheme.colorScheme.error, modifier = statusModifier)
      }
      ModelState.Ready -> Text("Getting your local search workspace ready.", style = body, modifier = statusModifier)
      else -> {
        Text(
          "To recognize descriptions like “car at night,” Seeq needs a one-time download. The model runs on this phone; your photos aren't part of the download.",
          style = body,
          color = Ink,
        )
        Column(
          Modifier.fillMaxWidth().background(Paper, CardShape).border(1.dp, Hairline, CardShape)
            .padding(horizontal = 16.dp),
        ) {
          InfoRow("Download", "About 155 MB")
          InfoRow("After setup", "Search offline")
          InfoRow("Clean up", "No model needed")
        }
        Text(
          "Wi-Fi is recommended. You can decline download progress notifications and still download.",
          style = MaterialTheme.typography.bodyMedium,
          color = Ink,
        )
      }
    }
  }
}
