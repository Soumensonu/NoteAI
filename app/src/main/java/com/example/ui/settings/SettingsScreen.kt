package com.example.ui.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.backup.BackupPreview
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
import com.example.ui.components.SettingsHubTile
import com.example.ui.security.PinSetupDialog
import com.example.ui.security.VerifyPinDialog
import com.example.ui.security.canUseDeviceBiometric
import com.example.ui.theme.FontPack
import com.example.ui.theme.NotebookThemePreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SettingsPage {
  HUB,
  APPEARANCE,
  GEMINI_AI,
  LANGUAGE,
  BACKUP_SYNC,
  SECURITY,
  ORGANIZATION,
  ABOUT,
}

/**
 * Folder-style categorized Settings Hub routing cleanly to dedicated sub-pages
 * with step-by-step Back navigation.
 */
@Composable
fun SettingsScreen(
  themeMode: AppThemeMode,
  themePreset: NotebookThemePreset,
  fontPack: FontPack,
  uiTextScale: AppTextScale = AppTextScale.NORMAL,
  appLanguageCode: String,
  defaultPaperTemplate: PaperTemplate,
  noteCount: Int,
  trashCount: Int = 0,
  vaultItemCount: Int = 0,
  categories: List<CategoryItem>,
  tags: List<TagItem>,
  linkCount: Int,
  aiConfig: AiConfigSnapshot,
  isTestingConnection: Boolean,
  connectionTestResult: GeminiConnectionTestResult?,
  isRefreshingModels: Boolean,
  modelsRefreshMessage: String?,
  securitySettings: SecuritySettingsSnapshot,
  driveSyncStatus: DriveSyncStatus,
  isBackupBusy: Boolean,
  backupStatusMessage: String?,
  pendingBackupPreview: BackupPreview?,
  pendingDriveRestorePreview: Pair<BackupPreview, String?>?,
  isCheckingUpdate: Boolean,
  autoCheckUpdates: Boolean,
  updateCheckResult: UpdateCheckResult?,
  onSaveApiKey: (String) -> Boolean,
  onClearApiKey: () -> Unit,
  onTestConnection: (String?) -> Unit,
  onRefreshModels: () -> Unit,
  onFastModelChange: (String) -> Unit,
  onChatModelChange: (String) -> Unit,
  onResponseLanguageChange: (AiResponseLanguage) -> Unit,
  onResetTokenUsage: () -> Unit,
  onThemeModeChange: (AppThemeMode) -> Unit,
  onThemePresetChange: (NotebookThemePreset) -> Unit,
  onFontPackChange: (FontPack) -> Unit,
  onUiTextScaleChange: (AppTextScale) -> Unit = {},
  onAppLanguageChange: (AppLanguage) -> Unit,
  onDefaultTemplateChange: (PaperTemplate) -> Unit,
  onOpenRecycleBin: () -> Unit = {},
  onOpenSecretVault: () -> Unit = {},
  onCreateCategory: () -> Unit,
  onEditCategory: (CategoryItem) -> Unit,
  onDeleteCategory: (CategoryItem) -> Unit,
  onCreateTag: (String) -> Unit,
  onDeleteTag: (TagItem) -> Unit,
  onSetPin: (String) -> Boolean,
  onVerifyPin: (String) -> Boolean,
  onSetAppLockEnabled: (Boolean) -> Unit,
  onDisableAndClearPin: () -> Unit,
  onSetBiometricEnabled: (Boolean) -> Unit,
  onExportBackupUri: (Uri) -> Unit,
  onInspectBackupUri: (Uri) -> Unit,
  onConfirmRestoreUri: (Uri) -> Unit,
  onClearBackupPreview: () -> Unit,
  onClearBackupStatus: () -> Unit,
  onDriveConnectClick: () -> Unit,
  onDriveSyncNow: () -> Unit,
  onDriveRestoreClick: () -> Unit,
  onDriveDisconnectClick: () -> Unit,
  onConfirmDriveRestore: () -> Unit,
  onCancelDriveRestore: () -> Unit,
  onClearDriveMessage: () -> Unit,
  onToggleAutoCheckUpdates: (Boolean) -> Unit,
  onCheckForUpdates: () -> Unit,
  onClearUpdateResult: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val deviceSupportsBiometric = remember(context) { canUseDeviceBiometric(context) }

  var activePage by remember { mutableStateOf(SettingsPage.HUB) }
  var pendingDeleteTag by remember { mutableStateOf<TagItem?>(null) }
  var showPinSetupDialog by remember { mutableStateOf(false) }
  var pinSetupTitle by remember { mutableStateOf("Set App Lock PIN") }
  var showDisablePinVerifyDialog by remember { mutableStateOf(false) }
  var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

  BackHandler(enabled = activePage != SettingsPage.HUB) {
    activePage = SettingsPage.HUB
  }

  val exportBackupLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
      if (uri != null) onExportBackupUri(uri)
    }

  val importBackupLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
      if (uri != null) {
        pendingRestoreUri = uri
        onInspectBackupUri(uri)
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    AnimatedContent(
      targetState = activePage,
      transitionSpec = {
        if (targetState != SettingsPage.HUB) {
          (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
            (slideOutHorizontally { -it / 6 } + fadeOut())
        } else {
          (slideInHorizontally { -it / 6 } + fadeIn()) togetherWith
            (slideOutHorizontally { it / 4 } + fadeOut())
        }
      },
      label = "settings_page_nav",
    ) { page ->
      when (page) {
        SettingsPage.HUB -> {
          val activeLang = AppLanguage.fromCode(appLanguageCode)
          LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item(key = "hub_header") {
              Column(
                modifier = Modifier.padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = stringResource(R.string.settings_title),
                  style = MaterialTheme.typography.headlineMedium,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Customize appearance, AI, language, backups, and security.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            item(key = "tile_appearance") {
              SettingsHubTile(
                title = stringResource(R.string.settings_appearance_title),
                subtitle = "${themePreset.displayName} • ${themeMode.displayName} • ${fontPack.displayName}",
                icon = Icons.Outlined.Palette,
                accentColor = Color(0xFF7B61FF),
                testTag = "settings_hub_appearance",
                onClick = { activePage = SettingsPage.APPEARANCE },
              )
            }

            item(key = "tile_gemini") {
              SettingsHubTile(
                title = stringResource(R.string.settings_gemini_title),
                subtitle =
                  if (aiConfig.hasApiKey) "NoteAI Assistant • Powered by Gemini API (${aiConfig.chatModel})"
                  else "Powered by Gemini API — add your key",
                icon = Icons.Rounded.AutoAwesome,
                accentColor = Color(0xFFD99632),
                testTag = "settings_hub_gemini",
                onClick = { activePage = SettingsPage.GEMINI_AI },
              )
            }

            item(key = "tile_language") {
              SettingsHubTile(
                title = stringResource(R.string.settings_language_title),
                subtitle = "${activeLang.nativeName} (${activeLang.englishName})",
                icon = Icons.Outlined.Language,
                accentColor = Color(0xFF1E88E5),
                testTag = "settings_hub_language",
                onClick = { activePage = SettingsPage.LANGUAGE },
              )
            }

            item(key = "tile_backup") {
              val backupSummary =
                when {
                  driveSyncStatus.isConnected ->
                    "Connected • ${driveSyncStatus.connectedEmail ?: "Google Drive"}"
                  securitySettings.lastBackupTimestamp > 0L ->
                    "Local backup saved • Connect Drive"
                  else -> "Local ZIP backup & Google Drive"
                }
              SettingsHubTile(
                title = stringResource(R.string.settings_backup_title),
                subtitle = backupSummary,
                icon = Icons.Outlined.CloudSync,
                accentColor = Color(0xFF2B8A67),
                testTag = "settings_hub_backup",
                onClick = { activePage = SettingsPage.BACKUP_SYNC },
              )
            }

            item(key = "tile_security") {
              SettingsHubTile(
                title = stringResource(R.string.settings_security_title),
                subtitle =
                  if (securitySettings.isAppLockEnabled) "PIN Lock enabled"
                  else "Off • Optional PIN & biometrics",
                icon = Icons.Outlined.Lock,
                accentColor = Color(0xFFC4553F),
                testTag = "settings_hub_security",
                onClick = { activePage = SettingsPage.SECURITY },
              )
            }

            item(key = "tile_vault") {
              SettingsHubTile(
                title = stringResource(R.string.settings_vault_title),
                subtitle =
                  if (vaultItemCount > 0) stringResource(R.string.vault_hub_subtitle_count, vaultItemCount)
                  else stringResource(R.string.vault_hub_subtitle_empty),
                icon = Icons.Outlined.Shield,
                accentColor = Color(0xFF0EA5E9),
                testTag = "settings_hub_vault",
                onClick = onOpenSecretVault,
              )
            }

            item(key = "tile_org") {
              SettingsHubTile(
                title = stringResource(R.string.settings_organization_title),
                subtitle = "${categories.size} sections • ${tags.size} tags",
                icon = Icons.Outlined.FolderCopy,
                accentColor = Color(0xFF00838F),
                testTag = "settings_hub_organization",
                onClick = { activePage = SettingsPage.ORGANIZATION },
              )
            }

            item(key = "tile_trash") {
              SettingsHubTile(
                title = stringResource(R.string.settings_trash_title),
                subtitle =
                  if (trashCount > 0) "$trashCount items in Recycle Bin"
                  else stringResource(R.string.settings_trash_subtitle),
                icon = Icons.Outlined.DeleteOutline,
                accentColor = Color(0xFFE05A47),
                testTag = "settings_hub_trash",
                onClick = onOpenRecycleBin,
              )
            }

            item(key = "tile_about") {
              SettingsHubTile(
                title = stringResource(R.string.settings_about_title),
                subtitle = "NoteAI v${BuildConfig.VERSION_NAME} • $noteCount notes saved",
                icon = Icons.Outlined.Info,
                accentColor = Color(0xFF5C6BC0),
                testTag = "settings_hub_about",
                onClick = { activePage = SettingsPage.ABOUT },
              )
            }
          }
        }

        SettingsPage.APPEARANCE ->
          AppearanceSubScreen(
            themeMode = themeMode,
            themePreset = themePreset,
            fontPack = fontPack,
            uiTextScale = uiTextScale,
            defaultPaperTemplate = defaultPaperTemplate,
            onThemeModeChange = onThemeModeChange,
            onThemePresetChange = onThemePresetChange,
            onFontPackChange = onFontPackChange,
            onUiTextScaleChange = onUiTextScaleChange,
            onDefaultTemplateChange = onDefaultTemplateChange,
            onBack = { activePage = SettingsPage.HUB },
          )

        SettingsPage.GEMINI_AI ->
          GeminiAiSubScreen(
            aiConfig = aiConfig,
            isTestingConnection = isTestingConnection,
            connectionTestResult = connectionTestResult,
            isRefreshingModels = isRefreshingModels,
            modelsRefreshMessage = modelsRefreshMessage,
            onSaveApiKey = onSaveApiKey,
            onClearApiKey = onClearApiKey,
            onTestConnection = onTestConnection,
            onRefreshModels = onRefreshModels,
            onFastModelChange = onFastModelChange,
            onChatModelChange = onChatModelChange,
            onResponseLanguageChange = onResponseLanguageChange,
            onResetTokenUsage = onResetTokenUsage,
            onBack = { activePage = SettingsPage.HUB },
          )

        SettingsPage.LANGUAGE ->
          LanguageSubScreen(
            selectedLanguageCode = appLanguageCode,
            onSelectLanguage = onAppLanguageChange,
            onBack = { activePage = SettingsPage.HUB },
          )

        SettingsPage.BACKUP_SYNC ->
          BackupAndSyncSubScreen(
            securitySettings = securitySettings,
            driveSyncStatus = driveSyncStatus,
            isBackupBusy = isBackupBusy,
            backupStatusMessage = backupStatusMessage,
            onExportBackupClick = {
              val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
              exportBackupLauncher.launch("noteai_backup_$dateStamp.zip")
            },
            onRestoreBackupClick = {
              onClearBackupStatus()
              importBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
            },
            onClearBackupStatus = onClearBackupStatus,
            onDriveConnectClick = onDriveConnectClick,
            onDriveSyncNow = onDriveSyncNow,
            onDriveRestoreClick = onDriveRestoreClick,
            onDriveDisconnectClick = onDriveDisconnectClick,
            onClearDriveMessage = onClearDriveMessage,
            onBack = { activePage = SettingsPage.HUB },
          )

        SettingsPage.SECURITY ->
          SecuritySubScreen(
            securitySettings = securitySettings,
            vaultItemCount = vaultItemCount,
            deviceSupportsBiometric = deviceSupportsBiometric,
            onOpenSecretVault = onOpenSecretVault,
            onToggleLock = { enable ->
              if (enable) {
                if (securitySettings.hasPin) onSetAppLockEnabled(true)
                else {
                  pinSetupTitle = "Set App Lock PIN"
                  showPinSetupDialog = true
                }
              } else {
                if (securitySettings.hasPin) showDisablePinVerifyDialog = true
                else onSetAppLockEnabled(false)
              }
            },
            onSetOrChangePin = {
              pinSetupTitle = if (securitySettings.hasPin) "Change App Lock PIN" else "Set App Lock PIN"
              showPinSetupDialog = true
            },
            onRemovePin = { showDisablePinVerifyDialog = true },
            onSetBiometricEnabled = onSetBiometricEnabled,
            onBack = { activePage = SettingsPage.HUB },
          )

        SettingsPage.ORGANIZATION ->
          OrganizationSubScreen(
            categories = categories,
            tags = tags,
            onCreateCategory = onCreateCategory,
            onEditCategory = onEditCategory,
            onDeleteCategory = onDeleteCategory,
            onCreateTag = onCreateTag,
            onRequestDeleteTag = { pendingDeleteTag = it },
            onBack = { activePage = SettingsPage.HUB },
          )

        SettingsPage.ABOUT ->
          AboutSubScreen(
            noteCount = noteCount,
            categoryCount = categories.size,
            tagCount = tags.size,
            linkCount = linkCount,
            isCheckingUpdate = isCheckingUpdate,
            autoCheckUpdates = autoCheckUpdates,
            updateResult = updateCheckResult,
            onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
            onCheckForUpdates = onCheckForUpdates,
            onClearUpdateResult = onClearUpdateResult,
            onBack = { activePage = SettingsPage.HUB },
          )
      }
    }
  }

  pendingDeleteTag?.let { tag ->
    AlertDialog(
      onDismissRequest = { pendingDeleteTag = null },
      title = { Text("Delete tag?") },
      text = { Text("Remove \"#${tag.name}\" from all notes? Your notes and drawings stay safe.") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteTag(tag)
            pendingDeleteTag = null
          },
          modifier = Modifier.testTag("confirm_delete_tag_button"),
        ) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteTag = null }) { Text(stringResource(R.string.action_cancel)) }
      },
    )
  }

  if (showPinSetupDialog) {
    PinSetupDialog(
      title = pinSetupTitle,
      onDismiss = { showPinSetupDialog = false },
      onPinConfirmed = { newPin ->
        onSetPin(newPin)
        showPinSetupDialog = false
      },
    )
  }

  if (showDisablePinVerifyDialog) {
    VerifyPinDialog(
      title = "Verify current PIN",
      pinLength = securitySettings.pinLength,
      onVerify = onVerifyPin,
      onSuccess = {
        onDisableAndClearPin()
        showDisablePinVerifyDialog = false
      },
      onDismiss = { showDisablePinVerifyDialog = false },
    )
  }

  pendingBackupPreview?.let { preview ->
    val exportedLabel =
      remember(preview.exportedAt) {
        if (preview.exportedAt <= 0L) "Unknown date"
        else SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(preview.exportedAt))
      }
    AlertDialog(
      onDismissRequest = {
        pendingRestoreUri = null
        onClearBackupPreview()
      },
      shape = RoundedCornerShape(24.dp),
      title = { Text("Restore this backup?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Backup created: $exportedLabel. Restoring replaces current local notes and sections.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("${preview.noteCount} notes • ${preview.pageCount} pages", style = MaterialTheme.typography.labelMedium)
              Text("${preview.categoryCount} sections • ${preview.tagCount} tags", style = MaterialTheme.typography.labelMedium)
              Text("${preview.tapeCount} recall tapes • ${preview.audioCount} audio clips", style = MaterialTheme.typography.labelMedium)
              Text("${preview.messageCount} AI chat messages", style = MaterialTheme.typography.labelMedium)
            }
          }
          Text(
            text = "Your Gemini API key and App Lock PIN remain untouched.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val uri = pendingRestoreUri
            pendingRestoreUri = null
            if (uri != null) onConfirmRestoreUri(uri) else onClearBackupPreview()
          },
          modifier = Modifier.testTag("confirm_restore_backup_button"),
        ) { Text("Restore Backup") }
      },
      dismissButton = {
        TextButton(
          onClick = {
            pendingRestoreUri = null
            onClearBackupPreview()
          }
        ) { Text(stringResource(R.string.action_cancel)) }
      },
    )
  }

  pendingDriveRestorePreview?.let { (preview, _) ->
    val exportedLabel =
      remember(preview.exportedAt) {
        if (preview.exportedAt <= 0L) "Unknown date"
        else SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(preview.exportedAt))
      }
    AlertDialog(
      onDismissRequest = onCancelDriveRestore,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Restore from Google Drive?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Cloud backup saved: $exportedLabel. Restoring replaces your current local notes and sections.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("${preview.noteCount} notes • ${preview.pageCount} pages", style = MaterialTheme.typography.labelMedium)
              Text("${preview.categoryCount} sections • ${preview.tagCount} tags", style = MaterialTheme.typography.labelMedium)
              Text("${preview.tapeCount} recall tapes • ${preview.audioCount} audio clips", style = MaterialTheme.typography.labelMedium)
              Text("${preview.messageCount} AI chat messages", style = MaterialTheme.typography.labelMedium)
            }
          }
          Text(
            text = "Your Gemini API key and App Lock PIN remain untouched.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = onConfirmDriveRestore,
          modifier = Modifier.testTag("confirm_drive_restore_button"),
        ) { Text("Restore") }
      },
      dismissButton = {
        TextButton(onClick = onCancelDriveRestore) { Text(stringResource(R.string.action_cancel)) }
      },
    )
  }
}
