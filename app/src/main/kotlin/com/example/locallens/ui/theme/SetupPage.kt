package com.example.locallens.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Scroll the content independently so the main action remains reachable at large text sizes. */
@Composable
internal fun SetupPage(
  step: Int? = null,
  eyebrow: String,
  headline: String,
  modifier: Modifier = Modifier,
  actions: @Composable ColumnScope.() -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
      Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        if (step != null) SetupProgress(step)
        Text(eyebrow, style = MaterialTheme.typography.titleMedium, color = Ink)
        Text(
          headline,
          style = MaterialTheme.typography.headlineLarge,
          color = Ink,
          modifier = Modifier.semantics { heading() },
        )
        content()
      }
      Column(
        Modifier.fillMaxWidth().background(Paper).padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = actions,
      )
    }
  }
}

@Composable
private fun SetupProgress(step: Int) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Step $step of 3" },
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      for (index in 1..3) {
        Box(Modifier.weight(1f).height(3.dp).background(if (index <= step) Ink else Hairline, PillShape))
      }
    }
  }
}
