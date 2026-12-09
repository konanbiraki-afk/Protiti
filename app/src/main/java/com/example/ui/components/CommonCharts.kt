package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.DayActivityPoint
import kotlin.math.max

@Composable
fun DailyGoalRing(
  studied: Int,
  target: Int,
  modifier: Modifier = Modifier,
) {
  val safeTarget = target.coerceAtLeast(1)
  val progress = (studied.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f)
  val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
  val primaryColor = MaterialTheme.colorScheme.primary
  val completedColor = MaterialTheme.colorScheme.tertiary
  val arcColor = if (studied >= safeTarget) completedColor else primaryColor

  Box(modifier = modifier.size(88.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.size(88.dp)) {
      val stroke = 9.dp.toPx()
      val pad = stroke / 2f
      val arcSize = Size(size.width - stroke, size.height - stroke)
      drawArc(
        color = trackColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(pad, pad),
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
      drawArc(
        color = arcColor,
        startAngle = -90f,
        sweepAngle = 360f * progress,
        useCenter = false,
        topLeft = Offset(pad, pad),
        size = arcSize,
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = "$studied",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "/ $safeTarget",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun WeeklyActivityChart(
  days: List<DayActivityPoint>,
  dailyTarget: Int,
  modifier: Modifier = Modifier,
) {
  val maxVal = max(dailyTarget, days.maxOfOrNull { it.studiedCount } ?: 10).coerceAtLeast(5)
  val barColor = MaterialTheme.colorScheme.primary
  val targetHitColor = MaterialTheme.colorScheme.tertiary
  val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

  Column(modifier = modifier.fillMaxWidth()) {
    Canvas(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(116.dp)
          .padding(horizontal = 4.dp),
    ) {
      val count = days.size.coerceAtLeast(1)
      val slotWidth = size.width / count
      val barWidth = (slotWidth * 0.44f).coerceAtMost(28.dp.toPx())
      val chartHeight = size.height - 8.dp.toPx()

      days.forEachIndexed { idx, day ->
        val x = idx * slotWidth + (slotWidth - barWidth) / 2f
        drawRoundRect(
          color = trackColor,
          topLeft = Offset(x, 4.dp.toPx()),
          size = Size(barWidth, chartHeight),
          cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        val fraction = (day.studiedCount.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
        val fillHeight = (chartHeight * fraction).coerceAtLeast(if (day.studiedCount > 0) 6.dp.toPx() else 0f)
        if (fillHeight > 0f) {
          drawRoundRect(
            color = if (day.studiedCount >= dailyTarget) targetHitColor else barColor,
            topLeft = Offset(x, 4.dp.toPx() + (chartHeight - fillHeight)),
            size = Size(barWidth, fillHeight),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
          )
        }
      }
    }
    Spacer(Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      days.forEach { day ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "${day.studiedCount}",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (day.studiedCount > 0) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = day.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun MetricTileCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = RoundedCornerShape(16.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier =
            Modifier
              .size(32.dp)
              .background(accentColor.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp),
          )
        }
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
