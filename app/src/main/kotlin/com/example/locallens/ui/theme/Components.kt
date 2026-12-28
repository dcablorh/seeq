package com.example.locallens.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

val CardShape = RoundedCornerShape(28.dp)
val ButtonShape = RoundedCornerShape(100.dp)
val PillShape = RoundedCornerShape(160.dp)

/** A soft, light-filled background shared by the library and setup screens. */
@Suppress("UNUSED_PARAMETER")
fun Modifier.paperGrid(spacing: Int = 36): Modifier = this.background(
  Brush.verticalGradient(listOf(Paper, Canvas, Paper)),
)

internal fun Modifier.glass(shape: Shape = CardShape): Modifier = this
  .shadow(2.dp, shape, clip = false, ambientColor = ActionBlue.copy(alpha = .06f), spotColor = ActionBlue.copy(alpha = .10f))
  .clip(shape)
  .background(Brush.linearGradient(listOf(Paper.copy(alpha = .97f), Paper.copy(alpha = .86f), SkyTint.copy(alpha = .38f))))
  .border(1.dp, Brush.verticalGradient(listOf(Paper, Paper.copy(alpha = .65f), Hairline)), shape)

private fun Modifier.primaryGlass(): Modifier = this
  .shadow(2.dp, ButtonShape, ambientColor = ActionBlue.copy(alpha = .12f), spotColor = ActionBlue.copy(alpha = .18f))
  .clip(ButtonShape)
  .background(Brush.verticalGradient(listOf(SignalGreen, ActionBlue)))
  .border(1.dp, Paper.copy(alpha = .36f), ButtonShape)

@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
  ActionButton(text, onClick, modifier, enabled, filled = true)
}

@Composable
internal fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
  ActionButton(text, onClick, modifier, enabled, filled = false)
}

@Composable
private fun ActionButton(text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, filled: Boolean) {
  val interactions = remember { MutableInteractionSource() }
  val pressed by interactions.collectIsPressedAsState()
  val animatePress = motionEnabled()
  val scale by animateFloatAsState(
    if (pressed && enabled && animatePress) .94f else 1f,
    animationSpec = if (animatePress) PaperMotion.settle else snap(), label = "Button press",
  )
  val foreground = when {
    !enabled -> Ink.copy(alpha = .48f)
    filled -> Paper
    else -> ActionBlue
  }
  val surface = when {
    !enabled -> Modifier.background(Mist, ButtonShape)
    filled -> Modifier.primaryGlass()
    else -> Modifier.glass(ButtonShape)
  }
  Box(
    modifier.heightIn(min = 50.dp).graphicsLayer { scaleX = if (animatePress) scale else 1f; scaleY = scaleX }
      .then(surface).clip(ButtonShape)
      .clickable(
        enabled = enabled, role = Role.Button, interactionSource = interactions,
        indication = LocalIndication.current, onClick = onClick,
      ).padding(horizontal = 18.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = foreground, textAlign = TextAlign.Center)
  }
}

/** Shared layout of the setup steps: eyebrow, headline, body content, then the actions pinned to the bottom. */
@Composable
fun StepLayout(
  eyebrow: String,
  headline: String,
  modifier: Modifier = Modifier,
  // Turn off when the content already fills the space with its own weighted child.
  pushActionsDown: Boolean = true,
  actions: @Composable ColumnScope.() -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = modifier.fillMaxSize().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
    horizontalAlignment = Alignment.Start,
  ) {
    EyebrowText(eyebrow)
    Text(
      headline,
      style = MaterialTheme.typography.headlineSmall.copy(fontSize = 32.sp, lineHeight = 36.sp),
      color = Ink,
    )
    content()
    if (pushActionsDown) Spacer(Modifier.weight(1f))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = actions)
  }
}

/** A mono label and value separated by hairlines, like a spec sheet. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
  Row(
    modifier.fillMaxWidth().drawBehind {
      drawLine(Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }.padding(vertical = 14.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    EyebrowText(label)
    EyebrowText(value)
  }
}

/** A line of body text led by a small green status dot. */
@Composable
fun BulletRow(text: String, modifier: Modifier = Modifier) {
  Row(
    modifier.fillMaxWidth().drawBehind {
      drawLine(Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    }.padding(vertical = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(Modifier.size(8.dp).background(SignalGreen, CircleShape))
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Ink)
  }
}

/** Ghost action: tracked mono text with no fill or border. */
@Composable
fun GhostLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Text(
    text,
    style = Label,
    color = Ink,
    modifier = modifier.clickable(onClick = onClick).heightIn(min = 48.dp).padding(vertical = 14.dp),
  )
}

@Composable
fun EyebrowText(text: String, modifier: Modifier = Modifier) {
  Text(text, style = Label, color = Ink, modifier = modifier)
}

/** Glass search field with a stable, accessible action target. */
@Composable
fun PillSearchBar(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  onSearch: () -> Unit = {},
  enabled: Boolean = true,
  focusRequester: FocusRequester? = null,
) {
  var focused by remember { mutableStateOf(false) }
  val outline by animateColorAsState(if (focused) ActionBlue else Hairline,
    animationSpec = if (motionEnabled()) tween(160) else snap(), label = "Search focus")
  Row(
    modifier = modifier
      .fillMaxWidth()
      .glass(PillShape)
      .border(1.dp, outline, PillShape)
      .padding(start = 16.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      modifier = Modifier.weight(1f).heightIn(min = 48.dp).onFocusChanged { focused = it.isFocused }.then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
      enabled = enabled,
      singleLine = true,
      textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
      cursorBrush = SolidColor(ActionBlue),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      keyboardActions = KeyboardActions(onSearch = { if (enabled && value.isNotBlank()) onSearch() }),
      decorationBox = { inner ->
        Box(contentAlignment = Alignment.CenterStart) {
          if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Ink.copy(alpha = .64f))
          inner()
        }
      },
    )
    androidx.compose.animation.AnimatedVisibility(visible = value.isNotEmpty()) {
      IconButton(
        onClick = { onValueChange("") },
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = "Clear search" },
      ) {
        androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
          val inset = 3.dp.toPx()
          val far = size.width - inset
          drawLine(Ink, Offset(inset, inset), Offset(far, far), strokeWidth = 1.5.dp.toPx())
          drawLine(Ink, Offset(far, inset), Offset(inset, far), strokeWidth = 1.5.dp.toPx())
        }
      }
    }
    IconButton(
      onClick = onSearch, enabled = enabled && value.isNotBlank(),
      modifier = Modifier.size(48.dp).background(if (enabled && value.isNotBlank()) ActionBlue else Mist, CircleShape)
        .semantics { contentDescription = "Search" },
    ) {
      androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
        val color = if (enabled && value.isNotBlank()) Paper else Graphite
        val lens = Offset(size.width * .42f, size.height * .42f)
        drawCircle(color, size.width * .30f, lens, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        drawLine(color, center * 1.28f, center * 1.82f, 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
      }
    }
  }
}
