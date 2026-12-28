package com.example.locallens.ui.main

/** After permission, route straight to the workspace selected during onboarding. */
internal enum class SetupStage { Welcome, SearchExamples, Workspace, Photos }

internal enum class SetupDestination { Search, Cleanup }

internal fun completedSetup(
  stage: SetupStage,
  hasAccess: Boolean,
  destination: SetupDestination,
): SetupDestination? = destination.takeIf { stage == SetupStage.Photos && hasAccess }
