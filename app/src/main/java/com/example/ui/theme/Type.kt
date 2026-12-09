package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.model.FontSizeScale

fun scaledTypography(scale: FontSizeScale): Typography {
  val m = scale.multiplier
  val family = FontFamily.SansSerif
  return Typography(
    displaySmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = (32f * m).sp,
        lineHeight = (38f * m).sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Bold,
        fontSize = (24f * m).sp,
        lineHeight = (31f * m).sp,
      ),
    headlineSmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = (21f * m).sp,
        lineHeight = (27f * m).sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = (19f * m).sp,
        lineHeight = (25f * m).sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = (16f * m).sp,
        lineHeight = (22f * m).sp,
      ),
    titleSmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = (14f * m).sp,
        lineHeight = (20f * m).sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = (16f * m).sp,
        lineHeight = (24f * m).sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = (14f * m).sp,
        lineHeight = (20f * m).sp,
      ),
    bodySmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Normal,
        fontSize = (12f * m).sp,
        lineHeight = (16f * m).sp,
      ),
    labelLarge =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.SemiBold,
        fontSize = (14f * m).sp,
        lineHeight = (20f * m).sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = (12f * m).sp,
        lineHeight = (16f * m).sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = family,
        fontWeight = FontWeight.Medium,
        fontSize = (11f * m).sp,
        lineHeight = (14f * m).sp,
      ),
  )
}
