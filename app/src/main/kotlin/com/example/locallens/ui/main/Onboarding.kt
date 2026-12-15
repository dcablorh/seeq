package com.example.locallens.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.locallens.ui.PhotoPermissionScreen
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.QuietButton

@Composable
fun OnboardingFlow(
  viewModel: MainViewModel,
  hasAccess: Boolean,
  onAccessGranted: () -> Unit,
  onFinished: (openCleanup: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var stage by rememberSaveable { mutableStateOf(SetupStage.Welcome) }
  var destination by rememberSaveable { mutableStateOf(SetupDestination.Search) }
  val model by viewModel.model.collectAsStateWithLifecycle()
  val advance = setupAdvance(stage, hasAccess, model == ModelState.Ready, destination)

  LaunchedEffect(advance) {
    when (advance) {
      SetupAdvance.Stay -> Unit
      SetupAdvance.AskForPhotos -> stage = SetupStage.Photos
      SetupAdvance.SetUpSearch -> stage = SetupStage.Search
      SetupAdvance.OpenSearch -> onFinished(false)
      SetupAdvance.OpenCleanup -> onFinished(true)
    }
  }
  val goBack = { stage = SetupStage.Welcome }
  BackHandler(stage != SetupStage.Welcome, onBack = goBack)

  Box(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
    PaperArrival(stage, 12.dp, Modifier.fillMaxSize(), cue = MotionCue.Focus) {
      when (stage) {
        SetupStage.Welcome -> WelcomeStep { choice ->
          destination = choice
          if (hasAccess && choice == SetupDestination.Cleanup) onFinished(true)
          else if (hasAccess && model == ModelState.Ready) onFinished(false)
          else stage = continueFromWelcome(hasAccess)
        }
        SetupStage.Photos -> PhotoPermissionScreen(
          onResult = onAccessGranted,
          accessPurpose = if (destination == SetupDestination.Cleanup) "review your camera roll" else "search your camera roll",
          onBack = goBack,
        )
        SetupStage.Search -> ModelSetupScreen(
          viewModel = viewModel,
          state = model,
          onBack = goBack,
          onOpenCleanup = if (canOpenCleanup(stage, hasAccess)) ({ onFinished(true) }) else null,
          onOpenText = if (hasAccess) ({ viewModel.toggleTextSearch(); onFinished(false) }) else null,
        )
      }
    }
  }
}

@Composable
private fun WelcomeStep(onSelect: (SetupDestination) -> Unit) {
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val heroHeight = (maxHeight * .51f).coerceIn(196.dp, 460.dp)
    val titleSize = if (maxWidth < 370.dp) 37.sp else 44.sp
    Column(Modifier.widthIn(max = 540.dp).fillMaxSize()) {
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
        WelcomeArtwork(heroHeight)
        Column(
          modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 23.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            "That photo.\nYou know the one.",
            style = MaterialTheme.typography.headlineLarge.copy(
              fontSize = titleSize, lineHeight = titleSize * 1.02f, letterSpacing = (-1.6).sp,
            ),
            color = Ink,
            modifier = Modifier.semantics { heading() },
          )
          Text(
            "Find photos by what you remember. Clear the screenshots and large photos you’re done with.",
            style = MaterialTheme.typography.bodyLarge,
            color = Ink.copy(alpha = .74f),
          )
        }
      }
      Column(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        InkButton("Search photos", onClick = { onSelect(SetupDestination.Search) }, modifier = Modifier.fillMaxWidth())
        QuietButton("Clean up", onClick = { onSelect(SetupDestination.Cleanup) }, modifier = Modifier.fillMaxWidth())
      }
    }
  }
}
