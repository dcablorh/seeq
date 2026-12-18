package com.example.locallens.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SetupPage(
  label: String,
  headline: String,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  actions: @Composable ColumnScope.() -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  Box(modifier.fillMaxSize().paperGrid(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 540.dp).fillMaxSize()) {
      if (onBack != null) {
        Row(
          Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onBack) { Text("Back", color = Ink) }
          Text("seeq", style = MaterialTheme.typography.titleLarge, color = Ink)
        }
      }
      Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp),
      ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Graphite)
        Text(
          headline,
          style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = (-.8).sp),
          color = Ink,
          modifier = Modifier.semantics { heading() },
        )
        Column(
          Modifier.fillMaxWidth().glass().padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
      }
      Column(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = actions,
      )
    }
  }
}
