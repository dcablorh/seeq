package com.example.locallens.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import com.example.locallens.ui.theme.InkButton
import com.example.locallens.ui.theme.SetupPage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.locallens.R
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat

/** Permissions to ask for, by Android version. Android 14 also lets the user share only some photos. */
fun photoPermissions(): Array<String> = when {
  Build.VERSION.SDK_INT >= 34 ->
    arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
  Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
  else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

/** Checked live each time, never cached, because the user can revoke access in Settings at any moment. */
fun hasPhotoAccess(context: Context): Boolean {
  fun granted(permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
  return photoPermissions().any(::granted)
}

/** On Android 14+ a limited selection is distinct from the full photos permission. */
internal fun hasSelectedPhotoAccess(context: Context): Boolean =
  Build.VERSION.SDK_INT >= 34 &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) != PackageManager.PERMISSION_GRANTED &&
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED

private enum class AskState { First, Rationale, PermanentlyDenied }

/** Explains why photo access is needed and walks through ask, rationale, and "open Settings". */
@Composable
fun PhotoPermissionScreen(
  onResult: () -> Unit,
  modifier: Modifier = Modifier,
  accessPurpose: String? = null,
  onBack: (() -> Unit)? = null,
  showArtwork: Boolean = onBack != null,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val activity: Activity? = LocalActivity.current
  var state by rememberSaveable { mutableStateOf(AskState.First) }

  fun shouldShowRationale() = activity != null &&
    photoPermissions().any { activity.shouldShowRequestPermissionRationale(it) }

  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    if (hasPhotoAccess(context)) {
      onResult()
    } else {
      state = if (shouldShowRationale()) AskState.Rationale else AskState.PermanentlyDenied
    }
  }

  SetupPage(
    label = "Photo access",
    headline = "You choose what Seeq sees.",
    modifier = modifier,
    onBack = onBack,
    actions = {
      if (state == AskState.PermanentlyDenied) {
        InkButton("Open Settings", modifier = Modifier.fillMaxWidth(), onClick = {
          context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
              data = Uri.fromParts("package", context.packageName, null)
            },
          )
        })
      } else {
        InkButton(
          if (Build.VERSION.SDK_INT >= 34) "Choose photos" else "Allow photo access",
          modifier = Modifier.fillMaxWidth(),
          onClick = { launcher.launch(photoPermissions()) },
        )
      }
    },
  ) {
    Text(
      when (state) {
        AskState.First -> if (Build.VERSION.SDK_INT >= 34) {
          val purpose = accessPurpose ?: "use Search and Clean up"
          "Choose selected photos or your full library to $purpose. Your photos stay on this device."
        } else {
          "Allow photo access to ${accessPurpose ?: "search and review your library"}. Your photos stay on this device."
        }
        AskState.Rationale -> "No photos were shared. You can try again to use Search or Clean up."
        AskState.PermanentlyDenied -> "Photo access is off. Grant it in Android Settings to use Search or Clean up."
      },
      style = MaterialTheme.typography.bodyLarge,
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    if (state == AskState.First && showArtwork) {
      com.example.locallens.ui.theme.EyeMark(Modifier.size(144.dp), com.example.locallens.ui.theme.EyeMode.Welcome)
    }
  }
}
