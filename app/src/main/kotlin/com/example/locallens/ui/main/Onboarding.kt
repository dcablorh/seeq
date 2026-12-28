package com.example.locallens.ui.main

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import com.example.locallens.ui.theme.ActionBlue
import com.example.locallens.ui.theme.CardShape
import com.example.locallens.ui.theme.Paper
import com.example.locallens.ui.theme.SkyTint
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.locallens.R
import androidx.compose.foundation.background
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
import com.example.locallens.ui.theme.glass
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.locallens.ui.PhotoPermissionScreen
import com.example.locallens.ui.theme.Ink
import com.example.locallens.ui.theme.PillShape
import com.example.locallens.ui.theme.EditorialNote
import com.example.locallens.ui.theme.EyebrowText
import com.example.locallens.ui.theme.Graphite
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.MotionCue
import com.example.locallens.ui.theme.PaperArrival
import com.example.locallens.ui.theme.QuietButton

@Composable
fun OnboardingFlow(
  hasAccess: Boolean,
  onAccessGranted: () -> Unit,
  onFinished: (openCleanup: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var stage by rememberSaveable { mutableStateOf(SetupStage.Welcome) }
  var destination by rememberSaveable { mutableStateOf(SetupDestination.Search) }
  val completed = completedSetup(stage, hasAccess, destination)
  LaunchedEffect(completed) {
    completed?.let { onFinished(it == SetupDestination.Cleanup) }
  }
  val goBack = { stage = SetupStage.Welcome }
  BackHandler(stage != SetupStage.Welcome, onBack = goBack)

  Box(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
    PaperArrival(stage, 12.dp, Modifier.fillMaxSize(), cue = MotionCue.Focus) {
      when (stage) {
        SetupStage.Welcome -> WelcomeStep { choice ->
          destination = choice
          if (hasAccess) onFinished(choice == SetupDestination.Cleanup)
          else stage = SetupStage.Photos
        }
        SetupStage.Photos -> PhotoPermissionScreen(
          onResult = onAccessGranted,
          accessPurpose = if (destination == SetupDestination.Cleanup) "review your camera roll" else "search your camera roll",
          onBack = goBack,
        )

      }
    }
  }
}

@Composable
private fun WelcomeStep(onSelect: (SetupDestination) -> Unit) {
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    val heroHeight = (maxHeight * .30f).coerceIn(148.dp, 260.dp)
    val titleSize = if (maxWidth < 370.dp) 37.sp else 44.sp
    Column(Modifier.widthIn(max = 540.dp).fillMaxSize()) {
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
        Column(
          modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 23.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Image(painterResource(R.drawable.seeq_aperture), contentDescription = null, modifier = Modifier.size(28.dp))
              Text("Seeq", style = MaterialTheme.typography.titleLarge, color = Ink)
            }
            EyebrowText("Works offline", Modifier.glass(PillShape).padding(horizontal = 12.dp, vertical = 8.dp))
          }
          WelcomeArtwork(heroHeight)
          Text(
            "Remember it.\nFind it.",
            style = MaterialTheme.typography.headlineLarge.copy(
              fontSize = titleSize, lineHeight = titleSize * 1.02f, letterSpacing = (-1.6).sp,
            ),
            color = Ink,
            modifier = Modifier.semantics { heading() },
          )
          Text(
            "Describe a moment, find a screenshot or look up a receipt. Everything stays on your phone.",
            style = EditorialNote,
            color = Graphite,
          )
          SearchExamplePlayground()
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


/** Example prompts explain the search model before the user grants photo access. */
@Composable
private fun SearchExamplePlayground() {
  val examples = listOf(
    "Moments" to "A beach at sunset",
    "Screenshots" to "A slide with a flowchart",
    "Receipts" to "Receipts above GHS 500",
  )
  var selected by rememberSaveable { mutableStateOf(0) }
  val view = LocalView.current
  Column(
    Modifier.fillMaxWidth().glass(CardShape).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("Example searches", color = Graphite, style = MaterialTheme.typography.labelLarge)
    PaperArrival(selected, 8.dp, Modifier.fillMaxWidth(), cue = MotionCue.Focus) {
      Row(
        Modifier.fillMaxWidth().background(Paper, PillShape).padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
      ) {
        Image(painterResource(R.drawable.seeq_aperture), contentDescription = null, modifier = Modifier.size(24.dp))
        Text(examples[selected].second, style = MaterialTheme.typography.bodyLarge, color = Ink)
      }
    }
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      examples.forEachIndexed { index, example ->
        val active = selected == index
        Box(
          Modifier.weight(1f).heightIn(min = 48.dp).clip(PillShape)
            .background(if (active) ActionBlue else SkyTint)
            .selectable(selected = active, role = Role.Tab, onClick = {
              if (!active) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                selected = index
              }
            }).padding(horizontal = 4.dp, vertical = 8.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(example.first, color = if (active) Paper else Ink,
            style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}
