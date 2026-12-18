package com.example.locallens.index

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager

internal class IndexBudget(context: Context) {
  private val activity = requireNotNull(context.getSystemService(ActivityManager::class.java))
  private val power = requireNotNull(context.getSystemService(PowerManager::class.java))

  data class Limits(val pause: Boolean, val batch: Int, val prefetch: Int)

  fun read(): Limits {
    val memory = ActivityManager.MemoryInfo().also(activity::getMemoryInfo)
    val thermal = power.currentThermalStatus
    val pause = memory.lowMemory || thermal >= PowerManager.THERMAL_STATUS_SEVERE
    val conserve = activity.isLowRamDevice || power.isPowerSaveMode ||
      thermal >= PowerManager.THERMAL_STATUS_MODERATE ||
      memory.totalMem <= 4L * 1024 * 1024 * 1024
    return if (conserve) Limits(pause, batch = 40, prefetch = 0)
    else Limits(pause, batch = 250, prefetch = 3)
  }
}
