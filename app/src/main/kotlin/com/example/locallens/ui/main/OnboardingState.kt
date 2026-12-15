package com.example.locallens.ui.main

/** First-run navigation stays deterministic across Android permission and download callbacks. */
internal enum class SetupStage { Welcome, Photos, Search }

internal enum class SetupDestination { Search, Cleanup }

internal enum class SetupAdvance { Stay, AskForPhotos, SetUpSearch, OpenSearch, OpenCleanup }

internal fun continueFromWelcome(hasAccess: Boolean) =
  if (hasAccess) SetupStage.Search else SetupStage.Photos

internal fun setupAdvance(
  stage: SetupStage,
  hasAccess: Boolean,
  modelReady: Boolean,
  destination: SetupDestination = SetupDestination.Search,
): SetupAdvance = when {
  stage == SetupStage.Welcome -> SetupAdvance.Stay
  hasAccess && destination == SetupDestination.Cleanup -> SetupAdvance.OpenCleanup
  stage == SetupStage.Photos && hasAccess -> SetupAdvance.SetUpSearch
  stage == SetupStage.Search && !hasAccess -> SetupAdvance.AskForPhotos
  stage == SetupStage.Search && modelReady -> SetupAdvance.OpenSearch
  else -> SetupAdvance.Stay
}

internal fun canOpenCleanup(stage: SetupStage, hasAccess: Boolean) =
  stage == SetupStage.Search && hasAccess
