package com.example.locallens.ui.main

/** After permission, route straight to the workspace selected on the welcome screen. */
internal enum class SetupStage { Welcome, Photos }

internal enum class SetupDestination { Search, Cleanup }

internal fun completedSetup(
  stage: SetupStage,
  hasAccess: Boolean,
  destination: SetupDestination,
): SetupDestination? = destination.takeIf { stage == SetupStage.Photos && hasAccess }
