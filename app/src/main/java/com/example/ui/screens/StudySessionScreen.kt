package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import com.example.ui.icons.AppIcons
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SpacedRepetitionEngine
import com.example.model.DifficultyLevel
import com.example.model.ItemProgress
import com.example.model.StudyMode
import com.example.ui.viewmodel.StudySessionState

@Composable
fun StudySessionScreen(
  session: StudySessionState,
  progressMap: Map<String, ItemProgress>,
  preferTypingRecall: Boolean,
  hapticsEnabled: Boolean,
  onClose: () -> Unit,
  onRevealFlashcard: () -> Unit,
  onSelectMcq: (String) -> Unit,
  onAdvanceFromMcq: () -> Unit,
  onTypedInputChange: (String) -> Unit,
  onCheckReverseRecall: () -> Unit,
  onMatchingTileClick: (Boolean, String) -> Unit,
  onRecordRecallAndAdvance: (Boolean) -> Unit,
) {
  BackHandler { onClose() }
  val haptics = LocalHapticFeedback.current

  Surface(
    modifier = Modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Session Bar
      Row(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.size(48.dp).testTag("study_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Exit session",
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text =
              if (!session.sectionTitle.isNullOrBlank()) "${session.sectionTitle} · ${session.mode.label}"
              else session.mode.label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (!session.isCompleted && session.queue.isNotEmpty()) {
            Text(
              text = "${(session.currentIndex + 1).coerceAtMost(session.queue.size)} / ${session.queue.size} · +${session.xpEarned} XP",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Spacer(Modifier.size(48.dp))
      }

      if (!session.isCompleted && session.queue.isNotEmpty()) {
        val progress =
          ((session.currentIndex.toFloat()) / session.queue.size.coerceAtLeast(1).toFloat())
            .coerceIn(0f, 1f)
        LinearProgressIndicator(
          progress = { progress },
          modifier =
            Modifier
              .widthIn(max = 720.dp)
              .fillMaxWidth()
              .padding(vertical = 8.dp)
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
        )
      }

      if (session.isCompleted) {
        SessionSummaryView(session = session, onDone = onClose)
        return@Column
      }

      val item = session.currentItem
      if (item == null) {
        SessionSummaryView(session = session, onDone = onClose)
        return@Column
      }

      val itemDifficulty = SpacedRepetitionEngine.classifyDifficulty(progressMap[item.id])

      Column(
        modifier =
          Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Metadata + Automatic Difficulty Indicator Strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          AssistChip(onClick = {}, label = { Text(item.sectionTitle) })
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            DifficultyPill(level = itemDifficulty)
            Text(
              text = if (item.hasSourceSerial) "#${item.serial}" else "Entry #${item.serial}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        when {
          session.mode == StudyMode.MATCHING && session.matchingRound != null -> {
            MatchingBoard(
              session = session,
              onTileClick = { isLeft, id ->
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onMatchingTileClick(isLeft, id)
              },
            )
          }

          session.currentMcqOptions.isNotEmpty() -> {
            McqQuestionView(
              session = session,
              onSelect = { key ->
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onSelectMcq(key)
              },
              onAdvance = onAdvanceFromMcq,
            )
          }

          session.mode == StudyMode.REVERSE_RECALL -> {
            ReverseRecallView(
              session = session,
              preferTyping = preferTypingRecall,
              onTypedChange = onTypedInputChange,
              onCheck = {
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onCheckReverseRecall()
              },
              onRecordAndAdvance = onRecordRecallAndAdvance,
            )
          }

          else -> {
            FlashcardView(
              session = session,
              onReveal = {
                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onRevealFlashcard()
              },
              onRecordAndAdvance = onRecordRecallAndAdvance,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DifficultyPill(level: DifficultyLevel) {
  val (bg, fg) =
    when (level) {
      DifficultyLevel.HIGH ->
        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
      DifficultyLevel.MEDIUM ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
      DifficultyLevel.LOW ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
      DifficultyLevel.NORMAL, DifficultyLevel.NEW ->
        MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
  Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
    Text(
      text = level.label,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun FlashcardView(
  session: StudySessionState,
  onReveal: () -> Unit,
  onRecordAndAdvance: (Boolean) -> Unit,
) {
  val item = session.currentItem ?: return
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = RoundedCornerShape(24.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(enabled = !session.isRevealed, onClick = onReveal)
        .testTag("flashcard_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "ACTIVE RECALL",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = item.promptPrimary,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
      )

      if (!session.isRevealed) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
          onClick = onReveal,
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("reveal_flashcard_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(AppIcons.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text("Tap to Reveal Meaning")
        }
      }

      AnimatedVisibility(visible = session.isRevealed) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = item.meaningPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              if (item.meaningAlternatives.size > 1) {
                Text(
                  text = "Alternatives: ${item.meaningAlternatives.joinToString(" · ")}",
                  style = MaterialTheme.typography.bodySmall,
                  textAlign = TextAlign.Center,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          if (!item.explanation.isNullOrBlank()) {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = item.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }
      }
    }
  }

  if (session.isRevealed) {
    AutoDifficultyOutcomeBar(
      enabled = !session.isSaving,
      highlightGotIt = false,
      onOutcome = onRecordAndAdvance,
    )
  }
}

@Composable
private fun McqQuestionView(
  session: StudySessionState,
  onSelect: (String) -> Unit,
  onAdvance: () -> Unit,
) {
  val item = session.currentItem ?: return
  val isLastQuestion = session.currentIndex >= session.queue.lastIndex

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = RoundedCornerShape(22.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = item.promptPrimary,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    session.currentMcqOptions.forEach { option ->
      val selected = session.selectedMcqKey == option.key
      val isCorrect = session.currentMcqCorrectKey == option.key
      val answered = session.selectedMcqKey != null

      val containerColor =
        when {
          !answered -> MaterialTheme.colorScheme.surfaceContainer
          isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
          selected && !isCorrect -> MaterialTheme.colorScheme.errorContainer
          else -> MaterialTheme.colorScheme.surfaceContainerLow
        }

      val borderColor =
        when {
          !answered -> MaterialTheme.colorScheme.outlineVariant
          isCorrect -> MaterialTheme.colorScheme.tertiary
          selected && !isCorrect -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.outlineVariant
        }

      Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.5.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable(enabled = !answered) { onSelect(option.key) }
            .testTag("mcq_option_${option.key}"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(8.dp),
          ) {
            Text(
              text = option.key,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
          Text(
            text = option.text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }

  AnimatedVisibility(visible = session.selectedMcqKey != null) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      val gotRight = session.selectedMcqKey == session.currentMcqCorrectKey
      Card(
        colors =
          CardDefaults.cardColors(
            containerColor =
              if (gotRight) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
              else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
          ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text =
              if (gotRight) "Correct! Progress updated & difficulty lowered automatically."
              else "Incorrect — Correct answer: ${session.currentMcqCorrectKey}. Added to high-priority review.",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          if (!item.explanation.isNullOrBlank()) {
            Text(
              text = item.explanation,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
      Button(
        onClick = onAdvance,
        enabled = !session.isSaving,
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("mcq_next_button"),
        shape = RoundedCornerShape(14.dp),
      ) {
        Text(if (isLastQuestion) "Finish Session" else "Next Question")
        Spacer(Modifier.size(8.dp))
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
      }
    }
  }
}

@Composable
private fun ReverseRecallView(
  session: StudySessionState,
  preferTyping: Boolean,
  onTypedChange: (String) -> Unit,
  onCheck: () -> Unit,
  onRecordAndAdvance: (Boolean) -> Unit,
) {
  val item = session.currentItem ?: return
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    shape = RoundedCornerShape(22.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "REVERSE RECALL · MEANING → TERM",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
      )
      Text(
        text = item.meaningPrimary,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurface,
      )

      if (preferTyping && !session.isRevealed) {
        OutlinedTextField(
          value = session.typedRecallInput,
          onValueChange = onTypedChange,
          label = { Text("Type word / expression (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("reverse_recall_input"),
        )
      }

      if (!session.isRevealed) {
        Button(
          onClick = onCheck,
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("reverse_recall_check_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(AppIcons.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text(if (session.typedRecallInput.isNotBlank()) "Check Answer" else "Reveal Answer")
        }
      }

      AnimatedVisibility(visible = session.isRevealed) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          session.reverseRecallMatches?.let { matched ->
            Text(
              text = if (matched) "Exact/Close Match!" else "Compare with original:",
              style = MaterialTheme.typography.labelLarge,
              color = if (matched) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = item.promptPrimary,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(16.dp),
            )
          }
          if (!item.explanation.isNullOrBlank()) {
            Text(
              text = item.explanation,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (session.isRevealed) {
    AutoDifficultyOutcomeBar(
      enabled = !session.isSaving,
      highlightGotIt = session.reverseRecallMatches == true,
      onOutcome = onRecordAndAdvance,
    )
  }
}

@Composable
private fun AutoDifficultyOutcomeBar(
  enabled: Boolean,
  highlightGotIt: Boolean,
  onOutcome: (Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = "Automatic Difficulty Tracker — Did you recall it?",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = { onOutcome(false) },
        enabled = enabled,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(54.dp).testTag("recall_missed_button"),
      ) {
        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text("Missed It", fontWeight = FontWeight.SemiBold)
      }
      Button(
        onClick = { onOutcome(true) },
        enabled = enabled,
        colors =
          ButtonDefaults.buttonColors(
            containerColor =
              if (highlightGotIt) MaterialTheme.colorScheme.tertiaryContainer
              else MaterialTheme.colorScheme.primaryContainer,
            contentColor =
              if (highlightGotIt) MaterialTheme.colorScheme.onTertiaryContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).height(54.dp).testTag("recall_got_it_button"),
      ) {
        Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text("Got It", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun MatchingBoard(
  session: StudySessionState,
  onTileClick: (Boolean, String) -> Unit,
) {
  val round = session.matchingRound ?: return
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = "Tap a term on the left, then tap its Bengali meaning on the right.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (round.mismatchFeedback != null) {
      Text(
        text = round.mismatchFeedback,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.error,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        round.leftTiles.forEach { tile ->
          val selected = round.selectedLeftId == tile.pairId
          MatchTileCard(
            text = tile.text,
            isMatched = tile.isMatched,
            isSelected = selected,
            onClick = { onTileClick(true, tile.pairId) },
            modifier = Modifier.testTag("match_left_${tile.pairId}"),
          )
        }
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        round.rightTiles.forEach { tile ->
          val selected = round.selectedRightId == tile.pairId
          MatchTileCard(
            text = tile.text,
            isMatched = tile.isMatched,
            isSelected = selected,
            onClick = { onTileClick(false, tile.pairId) },
            modifier = Modifier.testTag("match_right_${tile.pairId}"),
          )
        }
      }
    }
  }
}

@Composable
private fun MatchTileCard(
  text: String,
  isMatched: Boolean,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val container =
    when {
      isMatched -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
      isSelected -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.surfaceContainer
    }
  val border =
    when {
      isMatched -> MaterialTheme.colorScheme.tertiary
      isSelected -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outlineVariant
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = container),
    border = BorderStroke(1.5.dp, border),
    shape = RoundedCornerShape(14.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .height(82.dp)
        .clickable(enabled = !isMatched, onClick = onClick),
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        color =
          if (isMatched) MaterialTheme.colorScheme.onSurfaceVariant
          else MaterialTheme.colorScheme.onSurface,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SessionSummaryView(
  session: StudySessionState,
  onDone: () -> Unit,
) {
  val accuracy =
    if (session.itemsPracticed > 0) (session.correctCount * 100) / session.itemsPracticed else 0

  Box(
    modifier = Modifier.widthIn(max = 500.dp).fillMaxSize(),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
      shape = RoundedCornerShape(24.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(24.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Icon(
          imageVector = AppIcons.EmojiEvents,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.size(54.dp),
        )
        Text(
          text = "Session Complete!",
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          SummaryPill(label = "Practiced", value = "${session.itemsPracticed}")
          SummaryPill(label = "Accuracy", value = "$accuracy%")
          SummaryPill(label = "Earned", value = "+${session.xpEarned} XP")
        }
        Button(
          onClick = onDone,
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("session_done_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text("Done")
        }
      }
    }
  }
}

@Composable
private fun SummaryPill(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
