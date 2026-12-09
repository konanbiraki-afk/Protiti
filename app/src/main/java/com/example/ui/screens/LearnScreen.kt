package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import com.example.ui.icons.AppIcons
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SpacedRepetitionEngine
import com.example.model.DifficultyLevel
import com.example.model.ItemProgress
import com.example.model.StudyMode
import com.example.model.VocabularyCatalog
import com.example.ui.viewmodel.CategoryPerformance

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnScreen(
  catalog: VocabularyCatalog?,
  selectedSectionId: String,
  categoryPerformance: List<CategoryPerformance>,
  progressMap: Map<String, ItemProgress>,
  onSelectSection: (String) -> Unit,
  onOpenDrawer: () -> Unit,
  onOpenJsonManager: () -> Unit,
  onStartSectionSession: (String, StudyMode, Int, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (catalog == null || catalog.sections.isEmpty()) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
    return
  }

  val activeSection =
    catalog.sections.firstOrNull { it.id == selectedSectionId } ?: catalog.sections.first()
  val sectionPerf = categoryPerformance.firstOrNull { it.sectionId == activeSection.id }

  var selectedSessionSize by remember { mutableIntStateOf(15) }
  var skipDuplicates by remember { mutableStateOf(true) }
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Study & MCQs, 1 = Browse Items
  var searchQuery by remember(activeSection.id) { mutableStateOf("") }
  var browseMcqs by remember(activeSection.id) { mutableStateOf(activeSection.studyItems.isEmpty()) }

  val filteredBrowseItems =
    remember(activeSection.id, searchQuery, browseMcqs, catalog) {
      val sourceList =
        if (browseMcqs && activeSection.mcqItems.isNotEmpty()) activeSection.mcqItems
        else if (activeSection.studyItems.isNotEmpty()) activeSection.studyItems
        else activeSection.mcqItems
      val q = searchQuery.trim().lowercase()
      if (q.isBlank()) sourceList.take(100)
      else {
        sourceList.filter {
          it.promptPrimary.lowercase().contains(q) ||
            it.meaningPrimary.lowercase().contains(q) ||
            (it.explanation?.lowercase()?.contains(q) == true) ||
            it.serial.toString() == q
        }.take(100)
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Quick Section Switcher Row (synced with Hamburger Drawer)
      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          item {
            AssistChip(
              onClick = onOpenDrawer,
              leadingIcon = { Icon(Icons.Rounded.Menu, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text("Sections") },
              modifier = Modifier.testTag("section_drawer_chip"),
            )
          }
          items(catalog.sections, key = { it.id }) { sec ->
            FilterChip(
              selected = sec.id == activeSection.id,
              onClick = { onSelectSection(sec.id) },
              label = { Text(sec.shortTitle, maxLines = 1) },
              modifier = Modifier.testTag("section_chip_${sec.id}"),
            )
          }
        }
      }

      // Dedicated Section Header Card
      item {
        val totalUnique = sectionPerf?.totalUnique ?: activeSection.totalActiveCount
        val learnedCount = sectionPerf?.learnedCount ?: 0
        val fraction = if (totalUnique > 0) (learnedCount.toFloat() / totalUnique.toFloat()).coerceIn(0f, 1f) else 0f

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(20.dp),
          modifier = Modifier.fillMaxWidth().testTag("active_section_header"),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = activeSection.title,
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = activeSection.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SectionStatBadge(
                label = "Study Items",
                value = "${activeSection.studyItems.count { !it.isDuplicate }}",
                modifier = Modifier.weight(1f),
              )
              SectionStatBadge(
                label = "MCQs",
                value =
                  if (activeSection.mcqItems.isNotEmpty()) "${activeSection.mcqItems.size}"
                  else "${activeSection.studyItems.count { !it.isDuplicate }} auto",
                modifier = Modifier.weight(1f),
              )
              SectionStatBadge(
                label = "High Priority",
                value = "${sectionPerf?.highDifficultyCount ?: 0}",
                modifier = Modifier.weight(1f),
              )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "$learnedCount / $totalUnique learned",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "${sectionPerf?.accuracyPercent ?: 0}% accuracy",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
              )
            }
          }
        }
      }

      // Dedicated Switcher: Study & MCQs vs Browse & Difficulty List
      item {
        TabRow(selectedTabIndex = selectedTab) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Study & MCQ") },
            modifier = Modifier.testTag("tab_section_study"),
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("Browse (${activeSection.totalActiveCount})") },
            modifier = Modifier.testTag("tab_section_browse"),
          )
        }
      }

      if (selectedTab == 0) {
        // Integrated Section MCQ Practice Card (inside every section)
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(AppIcons.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                  text = "${activeSection.shortTitle} · MCQ Practice",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text =
                  if (activeSection.mcqItems.isNotEmpty()) {
                    "Instant answer checking, short explanations, and automatic difficulty priority across ${activeSection.mcqItems.size} MCQs."
                  } else {
                    "4-option MCQ practice built directly from ${activeSection.shortTitle} entries with instant feedback & automatic difficulty tracking."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = {
                  onStartSectionSession(
                    activeSection.id,
                    StudyMode.MCQ,
                    selectedSessionSize,
                    skipDuplicates,
                  )
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_section_mcq_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Start ${activeSection.shortTitle} MCQ Practice")
              }
            }
          }
        }

        // Study Methods Card inside Section
        if (activeSection.studyItems.isNotEmpty()) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
              shape = RoundedCornerShape(18.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                  text = "Study Methods",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Missed items automatically gain higher difficulty priority and appear sooner in revision.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      onStartSectionSession(
                        activeSection.id,
                        StudyMode.FLASHCARD,
                        selectedSessionSize,
                        skipDuplicates,
                      )
                    },
                    modifier = Modifier.height(48.dp).testTag("start_section_flashcards"),
                    shape = RoundedCornerShape(12.dp),
                  ) {
                    Icon(AppIcons.AutoAwesomeMotion, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Flashcards")
                  }

                  OutlinedButton(
                    onClick = {
                      onStartSectionSession(
                        activeSection.id,
                        StudyMode.MATCHING,
                        selectedSessionSize,
                        skipDuplicates,
                      )
                    },
                    modifier = Modifier.height(48.dp).testTag("start_section_matching"),
                    shape = RoundedCornerShape(12.dp),
                  ) {
                    Icon(AppIcons.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Matching")
                  }

                  OutlinedButton(
                    onClick = {
                      onStartSectionSession(
                        activeSection.id,
                        StudyMode.REVERSE_RECALL,
                        selectedSessionSize,
                        skipDuplicates,
                      )
                    },
                    modifier = Modifier.height(48.dp).testTag("start_section_reverse"),
                    shape = RoundedCornerShape(12.dp),
                  ) {
                    Icon(AppIcons.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Reverse Recall")
                  }
                }
              }
            }
          }
        }

        // Session Length, Deduplicate & JSON Pack Action
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Questions / Cards per Session",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  listOf(10, 15, 25).forEach { size ->
                    FilterChip(
                      selected = selectedSessionSize == size,
                      onClick = { selectedSessionSize = size },
                      label = { Text("$size") },
                      modifier = Modifier.testTag("session_size_$size"),
                    )
                  }
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Skip repeated questions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "${catalog.summary.totalDuplicates} cross-file/internal repeats tagged",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = skipDuplicates,
                  onCheckedChange = { skipDuplicates = it },
                  modifier = Modifier.testTag("deduplicate_switch"),
                )
              }
              OutlinedButton(
                onClick = onOpenJsonManager,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_json_import_from_learn"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(AppIcons.DataObject, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Import JSON Pack or Copy Templates")
              }
            }
          }
        }
      } else {
        // Browse & Automatic Difficulty Inspector
        if (activeSection.studyItems.isNotEmpty() && activeSection.mcqItems.isNotEmpty()) {
          item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = !browseMcqs,
                onClick = { browseMcqs = false },
                label = { Text("Terms (${activeSection.studyItems.size})") },
              )
              FilterChip(
                selected = browseMcqs,
                onClick = { browseMcqs = true },
                label = { Text("MCQs (${activeSection.mcqItems.size})") },
              )
            }
          }
        }

        item {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            label = { Text("Search ${activeSection.shortTitle}...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("section_search_input"),
          )
        }

        items(filteredBrowseItems, key = { "browse_${it.id}" }) { item ->
          val prog = progressMap[item.id]
          val diff = SpacedRepetitionEngine.classifyDifficulty(prog)
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = if (item.hasSourceSerial) "#${item.serial}" else "Entry #${item.serial}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (item.isDuplicate) {
                    Surface(
                      color = MaterialTheme.colorScheme.surfaceContainerHighest,
                      shape = RoundedCornerShape(6.dp),
                    ) {
                      Text(
                        text = "Repeat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                  BrowseDifficultyChip(diff)
                }
              }
              Text(
                text = item.promptPrimary,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = item.meaningPrimary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
              )
              if (!item.explanation.isNullOrBlank()) {
                Text(
                  text = item.explanation,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 3,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (prog != null && (prog.correctCount > 0L || prog.wrongCount > 0L)) {
                Text(
                  text = "Correct: ${prog.correctCount} · Missed: ${prog.wrongCount}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SectionStatBadge(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun BrowseDifficultyChip(level: DifficultyLevel) {
  val (bg, fg) =
    when (level) {
      DifficultyLevel.HIGH ->
        MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
      DifficultyLevel.MEDIUM ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
      DifficultyLevel.LOW ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
      DifficultyLevel.NORMAL, DifficultyLevel.NEW ->
        MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }
  Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
    Text(
      text = level.label,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
    )
  }
}
