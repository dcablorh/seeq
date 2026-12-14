package com.example.locallens.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.locallens.ui.PhotoPermissionScreen
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.SetupPage

/** Ask for photos first, then let people choose local cleanup or set up photo search. */
@Composable
fun OnboardingFlow(
  viewModel: MainViewModel,
  hasAccess: Boolean,
  onAccessGranted: () -> Unit,
  onFinished: (openCleanup: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var stage by rememberSaveable { mutableStateOf(SetupStage.Welcome) }
  val model by viewModel.model.collectAsStateWithLifecycle()
  val advance = setupAdvance(stage, hasAccess, model == ModelState.Ready)

  LaunchedEffect(advance) {
    when (advance) {
      SetupAdvance.Stay -> Unit
      SetupAdvance.AskForPhotos -> stage = SetupStage.Photos
      SetupAdvance.SetUpSearch -> stage = SetupStage.Search
      SetupAdvance.OpenSearch -> onFinished(false)
    }
  }
  BackHandler(stage != SetupStage.Welcome) { stage = SetupStage.Welcome }

  Box(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
    PaperArrival(stage, 12.dp, Modifier.fillMaxSize(), cue = MotionCue.Focus) {
      when (stage) {
        SetupStage.Welcome -> WelcomeStep { stage = continueFromWelcome(hasAccess) }
        SetupStage.Photos -> PhotoPermissionScreen(
          onResult = onAccessGranted,
          setupStep = 2,
        )
        SetupStage.Search -> ModelSetupScreen(
          viewModel = viewModel,
          state = model,
          setupStep = 3,
          onOpenCleanup = if (canOpenCleanup(stage, hasAccess)) ({ onFinished(true) }) else null,
        )
      }
    }
  }
}

@Composable
private fun WelcomeStep(onContinue: () -> Unit) {
  SetupPage(
    step = 1,
    eyebrow = "seeq",
    headline = "Find what you remember.",
    actions = { InkButton("Get started", modifier = Modifier.fillMaxWidth(), onClick = onContinue) },
  ) {
    SetupDemo()
    Text(
      "Describe a photo to find it. Review screenshots and large photos to see what's taking up space.",
      style = MaterialTheme.typography.bodyLarge,
      color = Ink,
    )
  }
}
