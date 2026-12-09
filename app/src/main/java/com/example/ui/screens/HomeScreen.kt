package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SpacedRepetitionEngine
import com.example.model.StudyMode
import com.example.model.StudySectionIds
import com.example.ui.components.DailyGoalRing
import com.example.ui.components.MetricTileCard
import com.example.ui.components.WeeklyActivityChart
import com.example.ui.viewmodel.DashboardMetrics
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
  displayName: String,
  metrics: DashboardMetrics?,
  onStartMode: (StudyMode, String?) -> Unit,
  onNavigateToLearn: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (metrics == null) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
    return
  }

  val localDateLabel = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d"))
  val firstName = displayName.substringBefore(" ").ifBlank { "Scholar" }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header + Level Pill
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = localDateLabel,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Welcome back, $firstName",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(50),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = AppIcons.Bolt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Lv.${metrics.level} · ${metrics.totalXp} XP",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }
      }

      // Today's Progress + Daily Target + XP Bar
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              DailyGoalRing(studied = metrics.todayStudied, target = metrics.dailyTarget)
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "Today's Study Progress",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                val remaining = (metrics.dailyTarget - metrics.todayStudied).coerceAtLeast(0)
                Text(
                  text =
                    if (remaining == 0) "Daily target complete! Keep momentum going."
                    else "$remaining more items to hit today's target.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "Level ${metrics.level} XP",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text = "${metrics.xpInLevel} / ${metrics.xpForNextLevel}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  LinearProgressIndicator(
                    progress = {
                      (metrics.xpInLevel.toFloat() / metrics.xpForNextLevel.coerceAtLeast(1L).toFloat())
                        .coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                  )
                }
              }
            }

            // Quick Action Buttons
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  if (metrics.revisionDueCount > 0) {
                    onStartMode(StudyMode.DAILY_REVISION, null)
                  } else {
                    onNavigateToLearn()
                  }
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("home_primary_study_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                  text = if (metrics.revisionDueCount > 0) "Review (${metrics.revisionDueCount})" else "Learn Now",
                  maxLines = 1,
                )
              }
              FilledTonalButton(
                onClick = {
                  if (metrics.mistakeCount > 0) {
                    onStartMode(StudyMode.MISTAKE_REVISION, null)
                  } else {
                    onStartMode(StudyMode.MCQ, StudySectionIds.BAGDHARA)
                  }
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("home_secondary_practice_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text(
                  text = if (metrics.mistakeCount > 0) "Mistakes (${metrics.mistakeCount})" else "Quick MCQ",
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      // 2x2 Summary Stat Grid
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTileCard(
              title = "Streak",
              value = "${metrics.currentStreak} days",
              subtitle = "Best: ${metrics.longestStreak} days",
              icon = AppIcons.LocalFireDepartment,
              accentColor = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.weight(1f),
            )
            MetricTileCard(
              title = "Words Learned",
              value = "${metrics.wordsLearned}",
              subtitle = "of ${metrics.totalUniqueVocabulary} unique",
              icon = AppIcons.MenuBook,
              accentColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTileCard(
              title = "Revision Due",
              value = "${metrics.revisionDueCount}",
              subtitle = "${metrics.mistakeCount} active mistakes",
              icon = AppIcons.Schedule,
              accentColor = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.weight(1f),
            )
            MetricTileCard(
              title = "Accuracy",
              value = "${metrics.overallAccuracyPercent}%",
              subtitle = "${metrics.totalQuestionsAnswered} total answers",
              icon = AppIcons.TrackChanges,
              accentColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // Daily Challenge Card
      item {
        Card(
          colors =
            CardDefaults.cardColors(
              containerColor =
                if (metrics.dailyChallengeDone) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainer,
            ),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(44.dp)
                  .background(
                    (if (metrics.dailyChallengeDone) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary).copy(alpha = 0.16f),
                    RoundedCornerShape(12.dp),
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector =
                  if (metrics.dailyChallengeDone) Icons.Rounded.CheckCircle else AppIcons.EmojiEvents,
                contentDescription = null,
                tint =
                  if (metrics.dailyChallengeDone) MaterialTheme.colorScheme.tertiary
                  else MaterialTheme.colorScheme.primary,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (metrics.dailyChallengeDone) "Daily Challenge Claimed (+30 XP)" else "Daily Challenge: Hit ${metrics.dailyTarget} Items",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (metrics.dailyChallengeDone) "Streak protected for today."
                  else "Complete ${metrics.dailyTarget} active recalls today for +30 bonus XP.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Weekly Activity Chart
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Weekly Activity",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${metrics.weeklyActivity.sumOf { it.studiedCount }} items (7d)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            WeeklyActivityChart(days = metrics.weeklyActivity, dailyTarget = metrics.dailyTarget)
          }
        }
      }

      // Achievements Strip
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Achievements (${metrics.unlockedAchievements.size}/${SpacedRepetitionEngine.achievements.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(SpacedRepetitionEngine.achievements, key = { it.id }) { ach ->
              val unlocked = metrics.unlockedAchievements.contains(ach.id)
              Card(
                colors =
                  CardDefaults.cardColors(
                    containerColor =
                      if (unlocked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                      else MaterialTheme.colorScheme.surfaceContainerLow,
                  ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(width = 180.dp, height = 110.dp),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp).fillMaxSize(),
                  verticalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = if (unlocked) AppIcons.EmojiEvents else AppIcons.ErrorOutline,
                      contentDescription = null,
                      tint =
                        if (unlocked) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = ach.title,
                      style = MaterialTheme.typography.labelLarge,
                      color =
                        if (unlocked) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    text = ach.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = if (unlocked) "Unlocked · +${ach.xpBonus} XP" else "Locked · +${ach.xpBonus} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (unlocked) MaterialTheme.colorScheme.tertiary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
