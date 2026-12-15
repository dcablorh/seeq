package com.example.locallens.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Native sans keeps the app offline; serif is reserved for one editorial moment.
val DisplayFont = FontFamily.SansSerif
val MonoFont = FontFamily.Monospace
val EditorialNote = TextStyle(fontFamily = FontFamily.Serif, fontSize = 18.sp, lineHeight = 25.sp)

val Display = TextStyle(
  fontFamily = DisplayFont,
  fontWeight = FontWeight.Medium,
  fontSize = 72.sp,
  lineHeight = 62.sp,
  letterSpacing = (-1.5).sp,
)

/** Small uppercase tracked label; callers uppercase the text. */
val Label = TextStyle(
  fontFamily = DisplayFont,
  fontWeight = FontWeight.Medium,
  fontSize = 12.sp,
  lineHeight = 14.sp,
  letterSpacing = 0.72.sp,
)

val LabelLarge = Label.copy(fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.12.sp)

val Typography =
  Typography(
    headlineLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold,
      fontSize = 40.sp, lineHeight = 43.sp, letterSpacing = (-1.45).sp),
    headlineMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold,
      fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-.85).sp),
    titleLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold,
      fontSize = 22.sp, lineHeight = 27.sp, letterSpacing = (-.24).sp),
    labelLarge = LabelLarge,
    headlineSmall = TextStyle(
      fontFamily = DisplayFont,
      fontWeight = FontWeight.Medium,
      fontSize = 27.sp,
      lineHeight = 30.sp,
      letterSpacing = (-0.5).sp,
    ),
    bodyLarge = TextStyle(
      fontFamily = FontFamily.SansSerif,
      fontWeight = FontWeight.Normal,
      fontSize = 16.sp,
      lineHeight = 22.sp,
    ),
    bodySmall = Label,
  )
