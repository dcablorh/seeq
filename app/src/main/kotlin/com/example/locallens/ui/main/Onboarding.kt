package com.example.locallens.ui.main

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.locallens.ui.PhotoPermissionScreen
import com.example.locallens.ui.theme.*

@Composable
fun OnboardingFlow(
  hasAccess: Boolean,
  onAccessGranted: () -> Unit,
  onFinished: (openCleanup: Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var stage by rememberSaveable { mutableStateOf(SetupStage.Welcome) }
  var destination by rememberSaveable { mutableStateOf(SetupDestination.Search) }
  var permissionReturned by rememberSaveable { mutableStateOf(false) }
  val completed = completedSetup(stage, hasAccess && permissionReturned, destination)
  LaunchedEffect(completed) {
    completed?.let { onFinished(it == SetupDestination.Cleanup) }
  }
  val goBack = {
    permissionReturned = false
    stage = when (stage) {
      SetupStage.Welcome -> SetupStage.Welcome
      SetupStage.SearchExamples -> SetupStage.Welcome
      SetupStage.Workspace -> SetupStage.SearchExamples
      SetupStage.Photos -> SetupStage.Workspace
    }
  }
  BackHandler(stage != SetupStage.Welcome, onBack = goBack)
  Box(modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 540.dp).fillMaxSize()) {
      Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        if (stage != SetupStage.Welcome) TextButton(onClick = goBack) { Text("Back") }
        else Row(verticalAlignment = Alignment.CenterVertically) {
          EyeMark(Modifier.size(32.dp))
          Text("Seeq", style = MaterialTheme.typography.titleLarge, color = Ink)
        }
        Text("${stage.ordinal + 1} of 4", style = MaterialTheme.typography.labelLarge, color = Graphite)
      }
      Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        SetupStage.entries.forEachIndexed { index, _ ->
          Box(Modifier.weight(1f).height(4.dp).clip(PillShape)
            .background(if (index <= stage.ordinal) ActionBlue else Mist))
        }
      }
      PaperArrival(stage, 12.dp, Modifier.weight(1f).fillMaxWidth(), cue = MotionCue.Focus) {
        when (stage) {
          SetupStage.Welcome -> WelcomeStep { stage = SetupStage.SearchExamples }
          SetupStage.SearchExamples -> ExampleStep { stage = SetupStage.Workspace }
          SetupStage.Workspace -> WorkspaceStep { choice ->
            destination = choice
            stage = SetupStage.Photos
          }
          SetupStage.Photos -> if (hasAccess) {
            OnboardingPage("Your photos are ready.", "Seeq can search and review the photos you've allowed.",
              actions = { InkButton("Open Seeq", { onFinished(destination == SetupDestination.Cleanup) }, Modifier.fillMaxWidth()) }) {
              EyeMark(Modifier.fillMaxWidth().height(180.dp), EyeMode.Success)
            }
          } else {
            PhotoPermissionScreen(
              onResult = { permissionReturned = true; onAccessGranted() },
              accessPurpose = if (destination == SetupDestination.Cleanup) "review your camera roll" else "search your camera roll",
              showArtwork = true,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OnboardingPage(
  title: String,
  subtitle: String,
  actions: @Composable () -> Unit,
  content: @Composable () -> Unit,
) {
  Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Text(title, style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-1.2).sp),
        color = Ink, modifier = Modifier.semantics { heading() })
      Text(subtitle, style = EditorialNote, color = Graphite)
      content()
    }
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
  }
}

@Composable
private fun WelcomeStep(onContinue: () -> Unit) {
  BoxWithConstraints(Modifier.fillMaxSize()) {
    val heroHeight = (maxHeight * .40f).coerceIn(150.dp, 300.dp)
    OnboardingPage("Remember it.\nFind it.",
      "Describe a moment, find a screenshot or look up a receipt. Everything stays on your phone.",
      actions = { InkButton("Get started", onContinue, Modifier.fillMaxWidth()) }) {
      WelcomeArtwork(heroHeight)
      Text("Works offline", style = MaterialTheme.typography.labelLarge, color = ActionBlue,
        modifier = Modifier.glass(PillShape).padding(horizontal = 14.dp, vertical = 8.dp))
    }
  }
}

@Composable
private fun ExampleStep(onContinue: () -> Unit) {
  var selected by rememberSaveable { mutableStateOf(0) }
  val examples = listOf(
    "Moments" to "A beach at sunset",
    "Screenshots" to "A slide with a flowchart",
    "Receipts" to "Receipts above GHS 500",
  )
  val view = LocalView.current
  OnboardingPage("Find by memory.", "Try a description. Search for the things inside photos, screenshots and receipts.",
    actions = { InkButton("Continue", onContinue, Modifier.fillMaxWidth()) }) {
    Column(Modifier.fillMaxWidth().glass(CardShape).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)) {
      EyeMark(Modifier.fillMaxWidth().height(132.dp), EyeMode.Gaze, gaze = (selected - 1).toFloat())
      PaperArrival(selected, 8.dp, Modifier.fillMaxWidth(), cue = MotionCue.Focus) {
        Row(Modifier.fillMaxWidth().background(Paper, PillShape).padding(horizontal = 14.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
          EyeMark(Modifier.size(24.dp), EyeMode.Gaze, gaze = (selected - 1).toFloat())
          Text(examples[selected].second, style = MaterialTheme.typography.bodyLarge, color = Ink)
        }
      }
      Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        examples.forEachIndexed { index, example ->
          val active = selected == index
          Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(PillShape)
            .background(if (active) ActionBlue else SkyTint)
            .selectable(selected = active, role = Role.Tab, onClick = {
              if (!active) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                selected = index
              }
            }).padding(horizontal = 4.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center) {
            Text(example.first, color = if (active) Paper else Ink,
              style = MaterialTheme.typography.labelMedium)
          }
        }
      }
    }
  }
}

@Composable
private fun WorkspaceStep(onSelect: (SetupDestination) -> Unit) {
  OnboardingPage("Make room for what matters.", "Search your library or review photos you no longer need. Switch between both anytime.",
    actions = {
      InkButton("Search photos", { onSelect(SetupDestination.Search) }, Modifier.fillMaxWidth())
      QuietButton("Clean up", { onSelect(SetupDestination.Cleanup) }, Modifier.fillMaxWidth())
    }) {
    EyeMark(Modifier.fillMaxWidth().height(144.dp), EyeMode.Welcome)
    Column(Modifier.fillMaxWidth().glass(CardShape).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("Private by design", style = MaterialTheme.typography.titleMedium, color = Ink)
      Text("Your photos and searches stay on this device. You choose which photos Seeq can access.",
        style = MaterialTheme.typography.bodyLarge, color = Graphite)
      Text("Review before deleting", style = MaterialTheme.typography.titleMedium, color = Ink)
      Text("Keep the photos you love. Move others to the Recycle Bin and restore them before deletion.",
        style = MaterialTheme.typography.bodyLarge, color = Graphite)
    }
  }
}
