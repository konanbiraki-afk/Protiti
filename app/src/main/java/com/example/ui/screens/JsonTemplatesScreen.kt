package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.JsonImportResult
import com.example.model.ImportedPackMeta
import com.example.model.JsonTemplateSpec
import kotlinx.coroutines.launch

@Composable
fun JsonTemplatesScreen(
  templates: List<JsonTemplateSpec>,
  importedPacks: List<ImportedPackMeta>,
  onImportJson: suspend (String) -> JsonImportResult,
  onSaveTemplate: suspend (String, String) -> Result<Unit>,
  onRemovePack: (String) -> Unit,
  onShowMessage: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  var jsonDraft by remember { mutableStateOf(templates.firstOrNull()?.jsonContent.orEmpty()) }
  var newTemplateName by remember { mutableStateOf("") }
  var lastImportResult by remember { mutableStateOf<JsonImportResult?>(null) }
  var isProcessing by remember { mutableStateOf(false) }

  val openDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        try {
          val text =
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
              it.readText()
            }.orEmpty()
          if (text.isBlank()) {
            lastImportResult = JsonImportResult.Failure(listOf("Selected file is empty or unreadable."))
          } else {
            jsonDraft = text
            scope.launch {
              isProcessing = true
              lastImportResult = onImportJson(text)
              isProcessing = false
            }
          }
        } catch (e: Exception) {
          lastImportResult =
            JsonImportResult.Failure(listOf("Could not read file: ${e.localizedMessage ?: "Unknown error"}"))
        }
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp).testTag("json_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "JSON Templates & Import",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "Add study packs without changing code. Existing databases stay intact.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Import File / Paste JSON Card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "Import New JSON Database",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Select a .json file from device storage or paste JSON below. Categories are auto-detected (পরিভাষা, প্রবাদ, এক কথায় প্রকাশ, বাগধারা, or new custom section).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
              onClick = {
                openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_json_file_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(AppIcons.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Choose .json File & Import")
            }

            OutlinedTextField(
              value = jsonDraft,
              onValueChange = { jsonDraft = it },
              label = { Text("JSON Content (Standard Template v1)") },
              textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
              minLines = 7,
              maxLines = 14,
              modifier = Modifier.fillMaxWidth().testTag("json_editor_input"),
            )

            Button(
              onClick = {
                scope.launch {
                  isProcessing = true
                  lastImportResult = onImportJson(jsonDraft)
                  isProcessing = false
                }
              },
              enabled = !isProcessing && jsonDraft.isNotBlank(),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("validate_and_import_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(AppIcons.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text(if (isProcessing) "Validating..." else "Validate & Import JSON")
            }

            lastImportResult?.let { res ->
              when (res) {
                is JsonImportResult.Success -> {
                  Card(
                    colors =
                      CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                      ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("json_import_success_card"),
                  ) {
                    Column(
                      modifier = Modifier.padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Icon(
                          Icons.Rounded.CheckCircle,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.tertiary,
                          modifier = Modifier.size(18.dp),
                        )
                        Text(
                          text = "Imported '${res.meta.templateName}'",
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                        )
                      }
                      Text(
                        text = "Detected sections: ${res.detectedSections.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                      )
                      Text(
                        text = "Added ${res.importedCount} study items & ${res.mcqCount} MCQs.",
                        style = MaterialTheme.typography.bodySmall,
                      )
                      res.warnings.forEach { w ->
                        Text(
                          text = "Note: $w",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }

                is JsonImportResult.Failure -> {
                  Card(
                    colors =
                      CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                      ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("json_import_error_card"),
                  ) {
                    Column(
                      modifier = Modifier.padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Icon(
                          AppIcons.ErrorOutline,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.error,
                          modifier = Modifier.size(18.dp),
                        )
                        Text(
                          text = "Validation Failed",
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.Bold,
                        )
                      }
                      res.errors.take(6).forEach { err ->
                        Text(
                          text = "• $err",
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onErrorContainer,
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

      // Save Current Editor JSON as Reusable Custom Template
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Save as Reusable Template",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = newTemplateName,
                onValueChange = { newTemplateName = it },
                label = { Text("Template Name") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("new_template_name_input"),
              )
              OutlinedButton(
                onClick = {
                  scope.launch {
                    val res = onSaveTemplate(newTemplateName, jsonDraft)
                    if (res.isSuccess) {
                      newTemplateName = ""
                    } else {
                      onShowMessage(
                        res.exceptionOrNull()?.localizedMessage ?: "Invalid JSON template format.",
                      )
                    }
                  }
                },
                enabled = jsonDraft.isNotBlank(),
                modifier = Modifier.height(52.dp).testTag("save_template_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(AppIcons.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
                Text("Save")
              }
            }
          }
        }
      }

      // Reusable Templates List (Copy / Load)
      item {
        Text(
          text = "Reusable JSON Templates (${templates.size})",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      items(templates, key = { it.id }) { tpl ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = tpl.name,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = tpl.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = if (tpl.isBuiltIn) "Standard" else "Custom",
                  style = MaterialTheme.typography.labelSmall,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  clipboard.setText(AnnotatedString(tpl.jsonContent))
                  onShowMessage("Copied '${tpl.name}' template JSON.")
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("copy_template_${tpl.id}"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(AppIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Copy JSON")
              }
              OutlinedButton(
                onClick = {
                  jsonDraft = tpl.jsonContent
                  onShowMessage("Loaded '${tpl.name}' into editor.")
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("load_template_${tpl.id}"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(AppIcons.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Load in Editor")
              }
            }
          }
        }
      }

      // Imported Packs History
      item {
        Text(
          text = "Imported JSON Packs (${importedPacks.size})",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      if (importedPacks.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "No extra JSON packs imported yet. Built-in databases remain active.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(importedPacks, key = { it.packId }) { pack ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "${pack.templateName} (v${pack.version})",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${pack.categoryNames.joinToString(", ")} · ${pack.itemCount} items, ${pack.mcqCount} MCQs",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                onClick = { onRemovePack(pack.packId) },
                modifier = Modifier.size(48.dp).testTag("remove_pack_${pack.packId}"),
              ) {
                Icon(
                  AppIcons.DeleteOutline,
                  contentDescription = "Remove imported pack ${pack.templateName}",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }
    }
  }
}
