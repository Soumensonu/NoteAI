package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.AiConfigSnapshot
import com.example.data.local.AiResponseLanguage
import com.example.data.local.SecuritySettingsSnapshot
import com.example.data.model.AppLanguage
import com.example.data.model.AppTextScale
import com.example.data.model.AppThemeMode
import com.example.data.model.CategoryItem
import com.example.data.model.PaperTemplate
import com.example.data.model.TagItem
import com.example.data.remote.GeminiConnectionTestResult
import com.example.data.sync.DriveSyncStatus
import com.example.data.update.UpdateCheckResult
import com.example.ui.components.CategoryBadgeIcon
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.parseHexColor
import com.example.ui.theme.FontManager
import com.example.ui.theme.FontPack
import com.example.ui.theme.LocalNoteAiVisuals
import com.example.ui.theme.NotebookThemePreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsSubPageScaffold(
  title: String,
  onBack: () -> Unit,
  content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("settings_subpage_back"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = stringResource(R.string.action_back),
          tint = MaterialTheme.colorScheme.onBackground,
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      content = content,
    )
  }
}

@Composable
internal fun SettingsGlassCard(
  title: String,
  content: @Composable () -> Unit,
) {
  GlassSurfaceCard(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    elevated = false,
    elevation = 3.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      content()
    }
  }
}

// ---- 1. Appearance & Theme Studio ----
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceSubScreen(
  themeMode: AppThemeMode,
  themePreset: NotebookThemePreset,
  fontPack: FontPack,
  uiTextScale: AppTextScale,
  defaultPaperTemplate: PaperTemplate,
  onThemeModeChange: (AppThemeMode) -> Unit,
  onThemePresetChange: (NotebookThemePreset) -> Unit,
  onFontPackChange: (FontPack) -> Unit,
  onUiTextScaleChange: (AppTextScale) -> Unit,
  onDefaultTemplateChange: (PaperTemplate) -> Unit,
  onBack: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current

  SettingsSubPageScaffold(
    title = stringResource(R.string.settings_appearance_title),
    onBack = onBack,
  ) {
    item(key = "mode_card") {
      SettingsGlassCard(title = "Light & Dark Mode") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AppThemeMode.entries.forEach { mode ->
            val selected = themeMode == mode
            val icon =
              when (mode) {
                AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                AppThemeMode.DARK -> Icons.Outlined.DarkMode
                AppThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
              }
            Surface(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { onThemeModeChange(mode) }
                  .testTag("theme_chip_${mode.name.lowercase()}"),
              shape = RoundedCornerShape(14.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              border =
                BorderStroke(
                  1.dp,
                  if (selected) Color.White.copy(alpha = 0.28f) else visuals.glassBorderBottom,
                ),
            ) {
              Column(
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint =
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = mode.displayName,
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }

    item(key = "theme_studio") {
      SettingsGlassCard(title = "Theme Studio") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          NotebookThemePreset.entries.forEach { preset ->
            val selected = themePreset == preset
            val gradStart = if (visuals.isDark) preset.previewDarkStart else preset.previewLightStart
            val gradEnd = if (visuals.isDark) preset.previewDarkEnd else preset.previewLightEnd

            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { onThemePresetChange(preset) }
                  .testTag("theme_preset_${preset.name.lowercase()}"),
              shape = RoundedCornerShape(16.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
              border =
                BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) preset.previewAccent else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                // Split Dark/Light swatch preview
                Box(
                  modifier =
                    Modifier
                      .size(48.dp)
                      .clip(RoundedCornerShape(13.dp))
                      .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(16.dp)
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(preset.previewAccent)
                  )
                }

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = preset.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                if (selected) {
                  Box(
                    modifier =
                      Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(preset.previewAccent),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Selected",
                      tint = Color.Black,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    item(key = "font_gallery") {
      SettingsGlassCard(title = "Font Gallery") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FontPack.entries.forEach { pack ->
            val selected = fontPack == pack
            val sampleFamily = FontManager.previewHeadingFamily(pack)

            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { onFontPackChange(pack) }
                  .testTag("font_pack_${pack.name.lowercase()}"),
              shape = RoundedCornerShape(16.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
              border =
                BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(
                    text = pack.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = pack.sampleText,
                    fontFamily = sampleFamily,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = pack.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (selected) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
      }
    }

    item(key = "text_scale") {
      SettingsGlassCard(title = stringResource(R.string.settings_text_scale_title)) {
        Text(
          text = stringResource(R.string.settings_text_scale_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AppTextScale.entries.forEach { scale ->
            FilterChip(
              selected = uiTextScale == scale,
              onClick = { onUiTextScaleChange(scale) },
              label = { Text(scale.displayName) },
              modifier = Modifier.testTag("text_scale_${scale.name.lowercase()}"),
            )
          }
        }
      }
    }

    item(key = "paper_template") {
      SettingsGlassCard(title = "Default Paper Template") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          PaperTemplate.entries.forEach { template ->
            FilterChip(
              selected = defaultPaperTemplate == template,
              onClick = { onDefaultTemplateChange(template) },
              label = { Text(template.displayName) },
            )
          }
        }
      }
    }
  }
}

// ---- 2. Gemini AI & Models ----
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GeminiAiSubScreen(
  aiConfig: AiConfigSnapshot,
  isTestingConnection: Boolean,
  connectionTestResult: GeminiConnectionTestResult?,
  isRefreshingModels: Boolean,
  modelsRefreshMessage: String?,
  onSaveApiKey: (String) -> Boolean,
  onClearApiKey: () -> Unit,
  onTestConnection: (String?) -> Unit,
  onRefreshModels: () -> Unit,
  onFastModelChange: (String) -> Unit,
  onChatModelChange: (String) -> Unit,
  onResponseLanguageChange: (AiResponseLanguage) -> Unit,
  onResetTokenUsage: () -> Unit,
  onBack: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val focusManager = LocalFocusManager.current
  var apiKeyInput by remember { mutableStateOf("") }
  var showApiKeyPlaintext by remember { mutableStateOf(false) }
  var keyStatusMessage by remember { mutableStateOf<String?>(null) }
  var showClearKeyConfirm by remember { mutableStateOf(false) }
  var showFastModelMenu by remember { mutableStateOf(false) }
  var showChatModelMenu by remember { mutableStateOf(false) }

  SettingsSubPageScaffold(
    title = stringResource(R.string.settings_gemini_title),
    onBack = onBack,
  ) {
    item(key = "ai_key") {
      SettingsGlassCard(title = "Gemini API Key") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (aiConfig.hasApiKey) visuals.syncedBg else MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = if (aiConfig.hasApiKey) visuals.syncedFg else MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(10.dp).size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (aiConfig.hasApiKey) "Connected & Encrypted" else "Not Connected Yet",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "Powered by Gemini API — encrypted privately on this device and sent over HTTPS.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        OutlinedTextField(
          value = apiKeyInput,
          onValueChange = {
            apiKeyInput = it
            keyStatusMessage = null
          },
          label = { Text(if (aiConfig.hasApiKey) "Replace Gemini API key" else "Enter Gemini API key") },
          placeholder = { Text("AIza…") },
          singleLine = true,
          visualTransformation =
            if (showApiKeyPlaintext) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showApiKeyPlaintext = !showApiKeyPlaintext }) {
              Icon(
                imageVector =
                  if (showApiKeyPlaintext) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (showApiKeyPlaintext) "Hide key" else "Show key",
              )
            }
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("settings_api_key_input"),
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = {
              val ok = onSaveApiKey(apiKeyInput)
              if (ok) {
                apiKeyInput = ""
                showApiKeyPlaintext = false
                keyStatusMessage = "API key saved privately on this device."
                focusManager.clearFocus()
              } else {
                keyStatusMessage = "Enter a valid API key."
              }
            },
            enabled = apiKeyInput.isNotBlank(),
            modifier = Modifier.testTag("settings_save_api_key_button"),
          ) { Text("Save Key") }

          OutlinedButton(
            onClick = { onTestConnection(apiKeyInput.trim().ifEmpty { null }) },
            enabled = !isTestingConnection && (aiConfig.hasApiKey || apiKeyInput.isNotBlank()),
            modifier = Modifier.testTag("settings_test_connection_button"),
          ) {
            if (isTestingConnection) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp).padding(end = 4.dp), strokeWidth = 2.dp)
            }
            Text("Test Connection")
          }

          if (aiConfig.hasApiKey) {
            TextButton(
              onClick = { showClearKeyConfirm = true },
              modifier = Modifier.testTag("settings_clear_api_key_button"),
            ) {
              Text("Clear", color = MaterialTheme.colorScheme.error)
            }
          }
        }

        keyStatusMessage?.let { msg ->
          Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        connectionTestResult?.let { result ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (result.isSuccess) visuals.syncedBg else MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = result.message,
              style = MaterialTheme.typography.bodySmall,
              color = if (result.isSuccess) visuals.syncedFg else MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }
    }

    item(key = "ai_models") {
      SettingsGlassCard(title = "Models") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Choose active Gemini models", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          TextButton(
            onClick = onRefreshModels,
            enabled = !isRefreshingModels && aiConfig.hasApiKey,
            modifier = Modifier.testTag("settings_refresh_models_button"),
          ) {
            if (isRefreshingModels) {
              CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(" Refresh")
          }
        }
        ModelSelectorRow(
          label = "Fast Model (OCR, Summary, Auto-Tag)",
          selectedModel = aiConfig.fastModel,
          models = aiConfig.availableModels,
          expanded = showFastModelMenu,
          onToggleExpanded = { showFastModelMenu = it },
          onSelectModel = onFastModelChange,
          testTag = "settings_fast_model_selector",
        )
        ModelSelectorRow(
          label = "Chat Model (Ask My Notebook & Audio)",
          selectedModel = aiConfig.chatModel,
          models = aiConfig.availableModels,
          expanded = showChatModelMenu,
          onToggleExpanded = { showChatModelMenu = it },
          onSelectModel = onChatModelChange,
          testTag = "settings_chat_model_selector",
        )
        modelsRefreshMessage?.let { msg ->
          Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }

    item(key = "ai_lang") {
      SettingsGlassCard(title = "AI Response Language") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AiResponseLanguage.entries.forEach { lang ->
            FilterChip(
              selected = aiConfig.responseLanguage == lang,
              onClick = { onResponseLanguageChange(lang) },
              label = { Text(lang.displayLabel) },
              modifier = Modifier.testTag("settings_lang_chip_${lang.code}"),
            )
          }
        }
      }
    }

    item(key = "ai_tokens") {
      SettingsGlassCard(title = "Token Usage") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          TokenStatColumn("Prompt", aiConfig.tokenUsage.promptTokens)
          TokenStatColumn("Output", aiConfig.tokenUsage.outputTokens)
          TokenStatColumn("Thought", aiConfig.tokenUsage.thoughtTokens)
          TokenStatColumn("Total", aiConfig.tokenUsage.totalTokens)
        }
        TextButton(
          onClick = onResetTokenUsage,
          modifier = Modifier.testTag("settings_reset_tokens_button"),
        ) {
          Text("Reset Counter")
        }
      }
    }
  }

  if (showClearKeyConfirm) {
    AlertDialog(
      onDismissRequest = { showClearKeyConfirm = false },
      title = { Text("Clear Gemini API key?") },
      text = { Text("Remove your saved API key from this device? Your notes and ink remain untouched.") },
      confirmButton = {
        TextButton(
          onClick = {
            onClearApiKey()
            apiKeyInput = ""
            keyStatusMessage = "API key removed from this device."
            showClearKeyConfirm = false
          },
          modifier = Modifier.testTag("confirm_clear_api_key_button"),
        ) { Text("Clear Key", color = MaterialTheme.colorScheme.error) }
      },
      dismissButton = {
        TextButton(onClick = { showClearKeyConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
      },
    )
  }
}

// ---- 3. Language & Region (English + 22 Eighth Schedule Indian Languages) ----
@Composable
internal fun LanguageSubScreen(
  selectedLanguageCode: String,
  onSelectLanguage: (AppLanguage) -> Unit,
  onBack: () -> Unit,
) {
  val visuals = com.example.ui.theme.LocalNoteAiVisuals.current
  var query by remember { mutableStateOf("") }
  val filteredLanguages =
    remember(query) {
      val q = query.trim().lowercase()
      if (q.isEmpty()) AppLanguage.entries
      else AppLanguage.entries.filter { lang ->
        lang.nativeName.lowercase().contains(q) ||
          lang.englishName.lowercase().contains(q) ||
          lang.code.lowercase().contains(q)
      }
    }
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)

  SettingsSubPageScaffold(
    title = stringResource(R.string.settings_language_title),
    onBack = onBack,
  ) {
    item(key = "lang_hint") {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.lang_picker_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(stringResource(R.string.lang_search_hint)) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
            )
          },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { query = "" }) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.action_cancel),
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("language_search_input"),
        )
      }
    }

    item(key = "lang_list") {
      SettingsGlassCard(
        title = "${stringResource(R.string.lang_picker_title)} (${filteredLanguages.size})",
      ) {
        if (filteredLanguages.isEmpty()) {
          Text(
            text = stringResource(R.string.lang_no_matches, query.trim()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp),
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filteredLanguages.forEachIndexed { idx, lang ->
              val selected = selectedLanguageCode.equals(lang.code, ignoreCase = true)
              Surface(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectLanguage(lang) }
                    .testTag("app_language_row_${lang.code}"),
                shape = RoundedCornerShape(14.dp),
                color =
                  if (selected) {
                    if (visuals.isDark) Color(0xFF152946)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                  } else {
                    Color.Transparent
                  },
                border =
                  if (selected) {
                    BorderStroke(
                      1.2.dp,
                      if (visuals.isDark) Brush.horizontalGradient(listOf(cyan, violet))
                      else Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)),
                    )
                  } else {
                    null
                  },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = lang.displayPair,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      if (lang.isRtl) {
                        Surface(
                          shape = RoundedCornerShape(50),
                          color = if (visuals.isDark) cyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer,
                          border = BorderStroke(0.8.dp, if (visuals.isDark) cyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                        ) {
                          Text(
                            text = stringResource(R.string.lang_rtl_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                          )
                        }
                      }
                    }
                    Text(
                      text = "${lang.code} • ${lang.speechLocale}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  if (selected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Selected",
                      tint = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
              if (idx != filteredLanguages.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
              }
            }
          }
        }
      }
    }
  }
}

// ---- 4. Backup & Cloud Sync ----
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackupAndSyncSubScreen(
  securitySettings: SecuritySettingsSnapshot,
  driveSyncStatus: DriveSyncStatus,
  isBackupBusy: Boolean,
  backupStatusMessage: String?,
  onExportBackupClick: () -> Unit,
  onRestoreBackupClick: () -> Unit,
  onClearBackupStatus: () -> Unit,
  onDriveConnectClick: () -> Unit,
  onDriveSyncNow: () -> Unit,
  onDriveRestoreClick: () -> Unit,
  onDriveDisconnectClick: () -> Unit,
  onClearDriveMessage: () -> Unit,
  onBack: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val lastBackupLabel =
    remember(securitySettings.lastBackupTimestamp) {
      if (securitySettings.lastBackupTimestamp <= 0L) "No local backup yet"
      else "Last backup: ${formatTimestamp(securitySettings.lastBackupTimestamp)}"
    }
  val lastSyncedLabel =
    remember(driveSyncStatus.lastSyncedTimestamp) {
      if (driveSyncStatus.lastSyncedTimestamp <= 0L) "Not synced yet"
      else "Last synced: ${formatTimestamp(driveSyncStatus.lastSyncedTimestamp)}"
    }
  val isDriveBusy = driveSyncStatus.isSyncing || driveSyncStatus.isRestoring

  SettingsSubPageScaffold(
    title = stringResource(R.string.settings_backup_title),
    onBack = onBack,
  ) {
    item(key = "drive_sync") {
      SettingsGlassCard(title = "Google Drive Cloud Sync") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color =
              if (driveSyncStatus.isConnected) visuals.syncedBg
              else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          ) {
            Icon(
              imageVector = Icons.Outlined.CloudSync,
              contentDescription = null,
              tint = if (driveSyncStatus.isConnected) visuals.syncedFg else MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(10.dp).size(22.dp),
            )
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text =
                if (driveSyncStatus.isConnected) {
                  driveSyncStatus.connectedEmail ?: "Connected"
                } else {
                  "Not connected"
                },
              style = MaterialTheme.typography.titleSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (driveSyncStatus.isConnected) lastSyncedLabel
                else "Sign in with Gmail to back up notes privately",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Text(
          text = "Backs up all notes, ink strokes, sections, tags, tapes, PDFs, audio clips, and AI chats into your private Google Drive app folder. Your Gemini API key and App Lock PIN are never uploaded.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!driveSyncStatus.isConnected) {
          Button(
            onClick = onDriveConnectClick,
            enabled = !isDriveBusy,
            modifier = Modifier.testTag("settings_drive_connect_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.CloudSync,
              contentDescription = null,
              modifier = Modifier.padding(end = 6.dp).size(18.dp),
            )
            Text("Connect Google Drive")
          }
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onDriveSyncNow,
              enabled = !isDriveBusy,
              modifier = Modifier.testTag("settings_drive_sync_now"),
            ) {
              if (driveSyncStatus.isSyncing) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp).padding(end = 6.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
              Text(if (driveSyncStatus.isSyncing) "Syncing…" else stringResource(R.string.action_sync_now))
            }

            OutlinedButton(
              onClick = onDriveRestoreClick,
              enabled = !isDriveBusy,
              modifier = Modifier.testTag("settings_drive_restore_button"),
            ) {
              if (driveSyncStatus.isRestoring) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp).padding(end = 6.dp),
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(
                  imageVector = Icons.Outlined.Restore,
                  contentDescription = null,
                  modifier = Modifier.padding(end = 6.dp).size(18.dp),
                )
              }
              Text(if (driveSyncStatus.isRestoring) "Loading…" else "Restore from Drive")
            }

            TextButton(
              onClick = onDriveDisconnectClick,
              enabled = !isDriveBusy,
              modifier = Modifier.testTag("settings_drive_disconnect_button"),
            ) {
              Text("Disconnect", color = MaterialTheme.colorScheme.error)
            }
          }
        }

        driveSyncStatus.lastMessage?.let { msg ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color =
              if (driveSyncStatus.isError) MaterialTheme.colorScheme.errorContainer
              else MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color =
                  if (driveSyncStatus.isError) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = onClearDriveMessage) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }
    }

    item(key = "zip_backup") {
      SettingsGlassCard(title = "Local ZIP Backup & Restore") {
        Text(lastBackupLabel, style = MaterialTheme.typography.titleSmall)
        Text(
          text = "Save all notes, drawings, sections, tags, tapes, PDFs, audio clips, and AI chats into one portable ZIP file.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onExportBackupClick,
            enabled = !isBackupBusy,
            modifier = Modifier.testTag("settings_export_backup_button"),
          ) {
            if (isBackupBusy) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp).padding(end = 6.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
              Icon(Icons.Outlined.Archive, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
            }
            Text("Export ZIP")
          }
          OutlinedButton(
            onClick = onRestoreBackupClick,
            enabled = !isBackupBusy,
            modifier = Modifier.testTag("settings_restore_backup_button"),
          ) {
            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
            Text("Restore ZIP")
          }
        }
        backupStatusMessage?.let { msg ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              IconButton(onClick = onClearBackupStatus) {
                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }
    }
  }
}

// ---- 5. Security & App Lock ----
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SecuritySubScreen(
  securitySettings: SecuritySettingsSnapshot,
  vaultItemCount: Int = 0,
  deviceSupportsBiometric: Boolean,
  onOpenSecretVault: () -> Unit = {},
  onToggleLock: (Boolean) -> Unit,
  onSetOrChangePin: () -> Unit,
  onRemovePin: () -> Unit,
  onSetBiometricEnabled: (Boolean) -> Unit,
  onBack: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current

  SettingsSubPageScaffold(
    title = stringResource(R.string.settings_security_title),
    onBack = onBack,
  ) {
    item(key = "pin_card") {
      SettingsGlassCard(title = "App Lock (PIN)") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (securitySettings.isAppLockEnabled) visuals.syncedBg else MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Icon(
              imageVector = Icons.Outlined.Lock,
              contentDescription = null,
              tint = if (securitySettings.isAppLockEnabled) visuals.syncedFg else MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(10.dp).size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("PIN Protection", style = MaterialTheme.typography.titleSmall)
            Text(
              text =
                if (securitySettings.isAppLockEnabled)
                  "Active • locks after 30 seconds in background"
                else "Off • add a 4 or 6 digit PIN to lock NoteAI",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = securitySettings.isAppLockEnabled,
            onCheckedChange = onToggleLock,
            modifier = Modifier.testTag("settings_app_lock_switch"),
          )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onSetOrChangePin,
            modifier = Modifier.testTag("settings_set_pin_button"),
          ) { Text(if (securitySettings.hasPin) "Change PIN" else "Set PIN") }
          if (securitySettings.hasPin) {
            TextButton(
              onClick = onRemovePin,
              modifier = Modifier.testTag("settings_remove_pin_button"),
            ) { Text("Remove PIN", color = MaterialTheme.colorScheme.error) }
          }
        }
      }
    }

    item(key = "biometric_card") {
      SettingsGlassCard(title = "Biometric Unlock") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Fingerprint,
            contentDescription = null,
            tint = if (deviceSupportsBiometric && securitySettings.hasPin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("Fingerprint / Face Unlock", style = MaterialTheme.typography.titleSmall)
            Text(
              text =
                when {
                  !deviceSupportsBiometric -> "No biometric sensor enrolled on this device."
                  !securitySettings.hasPin -> "Set a PIN first to turn on biometric unlock."
                  else -> "Unlock quickly alongside your PIN."
                },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = securitySettings.isBiometricEnabled && securitySettings.hasPin && deviceSupportsBiometric,
            enabled = securitySettings.hasPin && deviceSupportsBiometric,
            onCheckedChange = onSetBiometricEnabled,
            modifier = Modifier.testTag("settings_biometric_switch"),
          )
        }
      }
    }

    item(key = "vault_card") {
      SettingsGlassCard(title = stringResource(R.string.settings_vault_title)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF0EA5E9).copy(alpha = if (visuals.isDark) 0.22f else 0.14f),
          ) {
            Icon(
              imageVector = Icons.Outlined.Shield,
              contentDescription = null,
              tint = if (visuals.isDark) Color(0xFF67E8F9) else Color(0xFF0284C7),
              modifier = Modifier.padding(10.dp).size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (vaultItemCount > 0) stringResource(R.string.vault_hub_subtitle_count, vaultItemCount)
              else stringResource(R.string.vault_hub_subtitle_empty),
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = stringResource(R.string.vault_auto_lock_hint),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Button(
          onClick = onOpenSecretVault,
          modifier = Modifier.testTag("settings_open_vault_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = null,
            modifier = Modifier.padding(end = 6.dp).size(18.dp),
          )
          Text(stringResource(R.string.vault_open_button))
        }
      }
    }
  }
}

// ---- 6. Organization Managers ----
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrganizationSubScreen(
  categories: List<CategoryItem>,
  tags: List<TagItem>,
  onCreateCategory: () -> Unit,
  onEditCategory: (CategoryItem) -> Unit,
  onDeleteCategory: (CategoryItem) -> Unit,
  onCreateTag: (String) -> Unit,
  onRequestDeleteTag: (TagItem) -> Unit,
  onBack: () -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var newTagName by remember { mutableStateOf("") }

  SettingsSubPageScaffold(
    title = stringResource(R.string.settings_organization_title),
    onBack = onBack,
  ) {
    item(key = "org_categories") {
      SettingsGlassCard(title = "Sections (${categories.size})") {
        if (categories.isEmpty()) {
          Text("No sections created yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEachIndexed { idx, cat ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CategoryBadgeIcon(
                  iconKey = cat.icon,
                  accentColor = parseHexColor(cat.colorHex),
                  boxSize = 32.dp,
                  cornerRadius = 9.dp,
                )
                Text(cat.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                IconButton(onClick = { onEditCategory(cat) }) {
                  Icon(Icons.Outlined.Edit, contentDescription = "Edit ${cat.name}", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onDeleteCategory(cat) }) {
                  Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${cat.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
              }
              if (idx != categories.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
              }
            }
          }
        }
        TextButton(onClick = onCreateCategory) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Text(" Add section")
        }
      }
    }

    item(key = "org_tags") {
      SettingsGlassCard(title = "Tags (${tags.size})") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newTagName,
            onValueChange = { newTagName = it },
            placeholder = { Text("Create new tag…") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("settings_new_tag_input"),
          )
          IconButton(
            onClick = {
              val trimmed = newTagName.trim()
              if (trimmed.isNotEmpty()) {
                onCreateTag(trimmed)
                newTagName = ""
                focusManager.clearFocus()
              }
            },
            modifier = Modifier.testTag("settings_add_tag_button"),
          ) { Icon(Icons.Rounded.Add, contentDescription = "Add tag") }
        }
        if (tags.isEmpty()) {
          Text("No tags yet. Try Important, Exam, Idea, or To-Do.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            tags.forEach { tag ->
              InputChip(
                selected = false,
                onClick = { onRequestDeleteTag(tag) },
                label = { Text("#${tag.name}") },
                trailingIcon = {
                  Icon(Icons.Outlined.Close, contentDescription = "Delete tag ${tag.name}", modifier = Modifier.size(15.dp))
                },
              )
            }
          }
        }
      }
    }
  }
}

// ---- 7. About & Updates ----
@Composable
internal fun AboutSubScreen(
  noteCount: Int,
  categoryCount: Int,
  tagCount: Int,
  linkCount: Int,
  isCheckingUpdate: Boolean,
  autoCheckUpdates: Boolean,
  updateResult: UpdateCheckResult?,
  onToggleAutoCheckUpdates: (Boolean) -> Unit,
  onCheckForUpdates: () -> Unit,
  onClearUpdateResult: () -> Unit,
  onBack: () -> Unit,
) {
  SettingsSubPageScaffold(
    title = stringResource(R.string.settings_about_title),
    onBack = onBack,
  ) {
    item(key = "about_brand") {
      SettingsGlassCard(title = "NoteAI") {
        Text(
          text = "Version ${BuildConfig.VERSION_NAME}",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "A calm, tactile digital notebook for handwriting, active recall study, PDFs, voice notes, and grounded AI answers.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Button(
          onClick = onCheckForUpdates,
          enabled = !isCheckingUpdate,
          modifier = Modifier.testTag("settings_check_updates_button"),
        ) {
          if (isCheckingUpdate) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp).padding(end = 6.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          } else {
            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
          }
          Text(if (isCheckingUpdate) "Checking…" else "Check for Updates")
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Check on startup", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "Automatically look for new releases when NoteAI opens.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = autoCheckUpdates,
            onCheckedChange = onToggleAutoCheckUpdates,
            modifier = Modifier.testTag("settings_auto_check_updates_switch"),
          )
        }
      }
    }

    item(key = "about_storage") {
      SettingsGlassCard(title = "Device Storage Overview") {
        Text(
          text = "All your notebooks and attachments are saved privately on this device.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          TokenStatColumn("Notes", noteCount.toLong())
          TokenStatColumn("Sections", categoryCount.toLong())
          TokenStatColumn("Tags", tagCount.toLong())
          TokenStatColumn("Links", linkCount.toLong())
        }
      }
    }
  }

  updateResult?.let { result ->
    when (result) {
      is UpdateCheckResult.UpdateAvailable -> Unit // Shown globally by UpdateAvailableDialog
      is UpdateCheckResult.UpToDate -> {
        AlertDialog(
          onDismissRequest = onClearUpdateResult,
          shape = RoundedCornerShape(24.dp),
          title = { Text("You're up to date") },
          text = { Text("NoteAI v${result.currentVersion} is the latest version available.") },
          confirmButton = { TextButton(onClick = onClearUpdateResult) { Text("OK") } },
        )
      }
      is UpdateCheckResult.Error -> {
        AlertDialog(
          onDismissRequest = onClearUpdateResult,
          shape = RoundedCornerShape(24.dp),
          title = { Text("Update check unavailable") },
          text = { Text(result.message) },
          confirmButton = { TextButton(onClick = onClearUpdateResult) { Text("OK") } },
        )
      }
    }
  }
}

@Composable
private fun ModelSelectorRow(
  label: String,
  selectedModel: String,
  models: List<String>,
  expanded: Boolean,
  onToggleExpanded: (Boolean) -> Unit,
  onSelectModel: (String) -> Unit,
  testTag: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Box(modifier = Modifier.fillMaxWidth()) {
      Surface(
        onClick = { onToggleExpanded(true) },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(selectedModel, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
          Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Choose model", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      DropdownMenu(expanded = expanded, onDismissRequest = { onToggleExpanded(false) }) {
        models.forEach { modelId ->
          DropdownMenuItem(
            text = { Text(modelId) },
            onClick = {
              onSelectModel(modelId)
              onToggleExpanded(false)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun TokenStatColumn(label: String, count: Long) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(count.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

private fun formatTimestamp(ts: Long): String =
  SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(ts))
