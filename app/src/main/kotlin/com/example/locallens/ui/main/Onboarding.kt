package com.example.locallens.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.locallens.R
import com.example.locallens.ui.PhotoPermissionScreen
import com.example.locallens.ui.theme.Canvas
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.EyebrowText
import com.example.locallens.ui.theme.FinderMark
import com.example.locallens.ui.theme.Hairline
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.Paper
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
    eyebrow = "SEEQ / YOUR CAMERA ROLL",
    headline = "Find the photo.\nClear the clutter.",
    actions = { InkButton("Set up Seeq", modifier = Modifier.fillMaxWidth(), onClick = onContinue) },
  ) {
    FinderMark()
    Text(
      "Search by what you remember, or review your library a few photos at a time.",
      style = MaterialTheme.typography.bodyLarge,
      color = Ink,
    )
    SearchSample()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      WelcomeFeature("01  SEARCH", "Type a description instead of scrolling through your camera roll.")
      WelcomeFeature("02  CLEAN UP", "Review photos in small groups. Seeq won't delete anything.")
    }
  }
}

@Composable
private fun SearchSample() {
  Column(
    Modifier.fillMaxWidth().background(Canvas, CardShape).border(1.dp, Hairline, CardShape).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    EyebrowText("EXAMPLE SEARCH")
    Text(
      "“car at night”",
      modifier = Modifier.fillMaxWidth().background(Paper, CardShape).padding(horizontal = 14.dp, vertical = 10.dp),
      style = MaterialTheme.typography.bodyLarge,
      color = Ink,
    )
    Row(
      Modifier.fillMaxWidth().clearAndSetSemantics {},
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PhotoCard(R.drawable.onb_car_blue, Modifier.weight(1f).height(90.dp))
      PhotoCard(R.drawable.onb_car_red, Modifier.weight(1f).height(90.dp))
      PhotoCard(R.drawable.onb_car_yellow, Modifier.weight(1f).height(90.dp))
    }
  }
}

@Composable
private fun WelcomeFeature(label: String, detail: String) {
  Column(
    Modifier.fillMaxWidth().background(Paper, CardShape).border(1.dp, Hairline, CardShape).padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    EyebrowText(label)
    Text(detail, style = MaterialTheme.typography.bodyMedium, color = Ink)
  }
}

@Composable
private fun PhotoCard(drawable: Int, modifier: Modifier) {
  Image(
    painter = painterResource(drawable),
    contentDescription = null,
    contentScale = ContentScale.Crop,
    modifier = modifier.clip(CardShape),
  )
}
