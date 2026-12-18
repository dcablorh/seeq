package com.example.locallens.index

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.locallens.ml.ModelDownloadWorker
import java.util.concurrent.TimeUnit

object IndexScheduler {
  internal const val TEXT_NOW = "index-text-now"
  private const val TEXT_PERIODIC = "index-text-periodic"
  private const val NOW = "index-now"
  private const val PERIODIC = "index-periodic"
  private const val RESTART_DELAY_SECONDS = 10L

  /** Schedules indexing while preserving ongoing work and resource-related backoff. */
  fun runNow(context: Context) {
    val request = OneTimeWorkRequestBuilder<IndexWorker>()
      .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
      .setBackoffCriteria(BackoffPolicy.LINEAR, RESTART_DELAY_SECONDS, TimeUnit.SECONDS)
      .build()
    WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, request)
  }

  /** Extracts the packaged model in the background. */
  fun downloadModel(context: Context) {
    val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
      .build()
    WorkManager.getInstance(context).enqueueUniqueWork(ModelDownloadWorker.UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
  }

  fun scanText(context: Context) {
    val work = OneTimeWorkRequestBuilder<OcrWorker>()
      .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
      .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
      .build()
    WorkManager.getInstance(context).enqueueUniqueWork(TEXT_NOW, ExistingWorkPolicy.KEEP, work)
  }

  fun scheduleTextPeriodic(context: Context) {
    val work = PeriodicWorkRequestBuilder<OcrWorker>(12, TimeUnit.HOURS)
      .setConstraints(Constraints.Builder().setRequiresCharging(true).build())
      .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(TEXT_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, work)
  }

  fun stopText(context: Context) {
    val manager = WorkManager.getInstance(context)
    manager.cancelUniqueWork(TEXT_NOW)
    manager.cancelUniqueWork(TEXT_PERIODIC)
  }

  /** Picks up new photos in the background, only while charging. */
  fun schedulePeriodic(context: Context) {
    val request = PeriodicWorkRequestBuilder<IndexWorker>(12, TimeUnit.HOURS)
      .setConstraints(Constraints.Builder().setRequiresCharging(true).build())
      .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
  }
}
