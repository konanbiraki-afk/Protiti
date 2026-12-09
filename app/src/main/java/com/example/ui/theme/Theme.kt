package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeId
import com.example.model.FontSizeScale

private val LexiQuestShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun LexiQuestTheme(
  themeId: AppThemeId = AppThemeId.MIDNIGHT_CYAN,
  fontSizeScale: FontSizeScale = FontSizeScale.MEDIUM,
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = colorSchemeFor(themeId),
    typography = scaledTypography(fontSizeScale),
    shapes = LexiQuestShapes,
    content = content,
  )
}
